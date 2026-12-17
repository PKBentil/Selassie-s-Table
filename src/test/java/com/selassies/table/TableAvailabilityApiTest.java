package com.selassies.table;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Starting data: T1 seats 2, T2 and T3 seat 4, T4 seats 6. On 12 December T2 is booked at 19:00
// and T1 at 20:00. The time is fixed at noon on 10 December 2026.
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class TableAvailabilityApiTest {

    @TestConfiguration
    static class FixedTime {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2026-12-10T12:00:00Z"), ZoneId.of("Africa/Accra"));
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Test
    void listsFreeTablesThatFitTheParty() throws Exception {
        available("2026-12-12", "19:00", "2")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].label").value(contains("T3", "T4")))
                .andExpect(jsonPath("$[0].keys()").value(containsInAnyOrder("id", "label", "seats", "area")));
        available("2026-12-24", "19:00", "5").andExpect(jsonPath("$[*].label").value(contains("T4")));
    }

    @Test
    void offersTheSmallestSuitableTableFirst() throws Exception {
        mockMvc.perform(post("/api/tables").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"label\":\"T5\",\"seats\":3,\"area\":\"Window\"}"))
                .andExpect(status().isCreated());
        available("2026-12-24", "19:00", "3").andExpect(jsonPath("$[*].label").value(contains("T5", "T2", "T3", "T4")));
    }

    @Test
    void returnsAnEmptyListWhenNothingFits() throws Exception {
        available("2026-12-24", "19:00", "7")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void aCancelledBookingMakesItsTableAvailableAgain() throws Exception {
        mockMvc.perform(delete("/api/reservations/1")).andExpect(status().isNoContent());
        available("2026-12-12", "19:00", "4").andExpect(jsonPath("$[*].label").value(contains("T2", "T3", "T4")));
    }

    // Availability must never disagree with booking: listed tables can be reserved, the others cannot.
    @ParameterizedTest
    @CsvSource({"17:00,2", "18:30,2", "19:00,4", "21:00,3", "21:59,1", "22:00,5"})
    void agreesWithWhatReserveAccepts(String time, int partySize) throws Exception {
        String body = available("2026-12-12", time, String.valueOf(partySize))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        List<Integer> listed = JsonPath.read(body, "$[*].id");
        for (int tableId = 1; tableId <= 4; tableId++) {
            mockMvc.perform(post("/api/tables/" + tableId + "/reservations")
                            .header("Idempotency-Key", UUID.randomUUID()).contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"date":"2026-12-12","time":"%s","partySize":%d,
                                     "guestName":"Yaa Boateng","phone":"0209988776"}
                                    """.formatted(time, partySize)))
                    .andExpect(listed.contains(tableId) ? status().isCreated() : status().is4xxClientError());
        }
    }

    @Test
    void reportsEveryMissingParameter() throws Exception {
        mockMvc.perform(get("/api/tables/availability"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fields.keys()").value(containsInAnyOrder("date", "time", "partySize")));
    }

    @ParameterizedTest
    @CsvSource({"tomorrow,19:00,2,date", "2026-12-24,evening,2,time", "2026-12-24,19:00,two,partySize"})
    void namesTheParameterThatCannotBeRead(String date, String time, String partySize, String field) throws Exception {
        available(date, time, partySize)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.length()").value(1))
                .andExpect(jsonPath("$.fields." + field).value("has the wrong format"));
    }

    @ParameterizedTest
    @CsvSource({"2026-12-24,19:00,0,partySize", "2026-12-24,19:00,21,partySize",
            "2026-12-09,19:00,2,date", "2026-12-10,11:00,2,time"})
    void refusesWhatReserveWouldRefuse(String date, String time, String partySize, String field) throws Exception {
        available(date, time, partySize)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fields." + field).exists());
    }

    @Test
    void doesNotCollideWithFetchingOneTable() throws Exception {
        available("2026-12-24", "19:00", "2").andExpect(jsonPath("$").isArray());
        mockMvc.perform(get("/api/tables/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.label").value("T1"));
    }

    private ResultActions available(String date, String time, String partySize) throws Exception {
        return mockMvc.perform(get("/api/tables/availability")
                .param("date", date).param("time", time).param("partySize", partySize));
    }
}
