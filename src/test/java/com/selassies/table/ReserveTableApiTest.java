package com.selassies.table;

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
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// The reserve-a-table route over HTTP, with a new key for every request. The time is fixed at noon on 10 December 2026.
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class ReserveTableApiTest {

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
    void reservesATable() throws Exception {
        reserve(3, "2026-12-24", "19:30", 4)
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/api/reservations/3")))
                .andExpect(jsonPath("$.id").value(3))
                .andExpect(jsonPath("$.tableId").value(3))
                .andExpect(jsonPath("$.partySize").value(4))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.createdAt").value("2026-12-10T12:00:00Z"));

        mockMvc.perform(get("/api/reservations/3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.guestName").value("Yaa Boateng"));
        mockMvc.perform(get("/api/reservations/3/history"))
                .andExpect(jsonPath("$[0].type").value("CREATED"))
                .andExpect(jsonPath("$[0].source").value("RESERVE_API"));
    }

    @Test
    void refusesATakenTableWithoutSayingWhoHasIt() throws Exception {
        reserve(2, "2026-12-12", "19:00", 2)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TABLE_ALREADY_BOOKED"))
                .andExpect(jsonPath("$.message")
                        .value("Table 2 is already booked from 2026-12-12 19:00 until 2026-12-12 21:00"))
                .andExpect(content().string(not(containsString("Ama Owusu"))))
                .andExpect(content().string(not(containsString("0244000111"))));
        reservationCountIs(2);
    }

    // Table 2 is booked from 19:00 to 21:00.
    @ParameterizedTest
    @CsvSource({"17:00,201", "17:01,409", "20:59,409", "21:00,201"})
    void sittingsClashOnlyWhenTheyOverlap(String time, int expected) throws Exception {
        reserve(2, "2026-12-12", time, 2).andExpect(status().is(expected));
    }

    @Test
    void aSittingPastMidnightClashesWithTheNextDay() throws Exception {
        reserve(3, "2026-12-24", "23:00", 2).andExpect(status().isCreated());
        reserve(3, "2026-12-25", "00:30", 2).andExpect(status().isConflict());
        reserve(3, "2026-12-25", "01:00", 2).andExpect(status().isCreated());
    }

    @Test
    void anotherTableIsFreeAtTheSameTime() throws Exception {
        reserve(3, "2026-12-12", "19:00", 2).andExpect(status().isCreated());
    }

    @Test
    void cancellingFreesTheSlot() throws Exception {
        reserve(2, "2026-12-12", "19:00", 2).andExpect(status().isConflict());
        mockMvc.perform(delete("/api/reservations/1")).andExpect(status().isNoContent());
        reserve(2, "2026-12-12", "19:00", 2).andExpect(status().isCreated());
    }

    @Test
    void aBookingMadeThroughTheOriginalRouteHoldsItsSlot() throws Exception {
        mockMvc.perform(post("/api/reservations").contentType(MediaType.APPLICATION_JSON).content("""
                        {"tableId":3,"date":"2026-12-24","time":"19:30","partySize":3,
                         "guestName":"Kojo Asante","phone":"0209988776"}
                        """))
                .andExpect(status().isCreated());
        reserve(3, "2026-12-24", "20:00", 2).andExpect(status().isConflict());
    }

    @Test
    void refusesAPartyTheTableCannotSeat() throws Exception {
        reserve(1, "2026-12-24", "19:30", 3)
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.code").value("PARTY_TOO_LARGE"));
        reservationCountIs(2);
    }

    @Test
    void refusesAnUnknownTable() throws Exception {
        reserve(99, "2026-12-24", "19:30", 2)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TABLE_NOT_FOUND"));
    }

    // The current moment itself is no longer in the future.
    @ParameterizedTest
    @CsvSource({"2026-12-09,19:30,date", "2026-12-10,11:59,time", "2026-12-10,12:00,time"})
    void refusesATimeThatHasPassed(String date, String time, String field) throws Exception {
        reserve(3, date, time, 2)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fields." + field).value("must be in the future"));
        reservationCountIs(2);
    }

    @Test
    void acceptsATimeLaterToday() throws Exception {
        reserve(3, "2026-12-10", "12:01", 2).andExpect(status().isCreated());
    }

    @Test
    void reportsEveryMissingField() throws Exception {
        send("3", "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fields.date").exists())
                .andExpect(jsonPath("$.fields.time").exists())
                .andExpect(jsonPath("$.fields.partySize").exists())
                .andExpect(jsonPath("$.fields.guestName").exists())
                .andExpect(jsonPath("$.fields.phone").exists());
    }

    @ParameterizedTest
    @CsvSource({"3,0,partySize", "3,21,partySize", "Yaa Boateng,' ',guestName", "0209988776,call me,phone",
            "0209988776,020998,phone", "0209988776,+1234567890123456,phone", "0209988776,(020) 998 8776,phone",
            "0209988776,020  998 8776,phone", "0209988776,'020 998 8776 ',phone"})
    void reportsAnInvalidField(String valid, String invalid, String field) throws Exception {
        String body = body("2026-12-24", "19:30", 3)
                .replace("\"" + field + "\":" + valid, "\"" + field + "\":" + invalid)
                .replace("\"" + field + "\":\"" + valid + "\"", "\"" + field + "\":\"" + invalid + "\"");
        send("3", body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.length()").value(1))
                .andExpect(jsonPath("$.fields." + field).exists());
    }

    // Stored in one canonical form, so the same number always looks the same in lists and history.
    @Test
    void storesThePhoneAndNameWithoutPadding() throws Exception {
        send("3", body("2026-12-24", "19:30", 2).replace("\"0209988776\"", "\"+233 20-998 8776\"")
                        .replace("\"Yaa Boateng\"", "\"  Yaa Boateng \""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.phone").value("+233209988776"))
                .andExpect(jsonPath("$.guestName").value("Yaa Boateng"));
    }

    @Test
    void namesTheFieldThatCannotBeRead() throws Exception {
        reserve(3, "tomorrow", "19:30", 2)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fields.date").value("has the wrong format"));
        send("three", body("2026-12-24", "19:30", 2))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.tableId").value("has the wrong format"));
    }

    @Test
    void refusesABodyThatIsNotJson() throws Exception {
        send("3", "{not json")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void originalRoutesKeepTheirResponseToAnUnreadableBody() throws Exception {
        mockMvc.perform(post("/api/reservations").contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(""));
    }

    private ResultActions reserve(int tableId, String date, String time, int partySize) throws Exception {
        return send(String.valueOf(tableId), body(date, time, partySize));
    }

    private ResultActions send(String tableId, String body) throws Exception {
        return mockMvc.perform(post("/api/tables/" + tableId + "/reservations")
                .header("Idempotency-Key", UUID.randomUUID())
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static String body(String date, String time, int partySize) {
        return """
                {"date":"%s","time":"%s","partySize":%d,"guestName":"Yaa Boateng","phone":"0209988776"}
                """.formatted(date, time, partySize);
    }

    private void reservationCountIs(int expected) throws Exception {
        mockMvc.perform(get("/api/reservations")).andExpect(jsonPath("$.length()").value(expected));
    }
}
