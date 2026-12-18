package com.selassies.table;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// History over HTTP: nothing is lost, and the original routes look the same as before.
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class ReservationHistoryApiTest {

    @Autowired
    private MockMvc mockMvc;

    private static final String BODY = """
            {"tableId":3,"date":"2026-12-24","time":"19:30","partySize":3,
             "guestName":"Yaa Boateng","phone":"0209988776"}
            """;

    @Test
    void recordsEveryChangeMadeThroughTheOriginalRoutes() throws Exception {
        mockMvc.perform(post("/api/reservations").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isCreated());
        mockMvc.perform(put("/api/reservations/3").contentType(MediaType.APPLICATION_JSON)
                        .content(BODY.replace("\"partySize\":3", "\"partySize\":4")))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/reservations/3")).andExpect(status().isNoContent());

        mockMvc.perform(get("/api/reservations/3/history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].type").value("CREATED"))
                .andExpect(jsonPath("$[0].source").value("LEGACY_API"))
                .andExpect(jsonPath("$[0].occurredAt").isString())
                .andExpect(jsonPath("$[0].reservation.partySize").value(3))
                .andExpect(jsonPath("$[0].reservation.status").value("CONFIRMED"))
                .andExpect(jsonPath("$[1].type").value("UPDATED"))
                .andExpect(jsonPath("$[1].reservation.partySize").value(4))
                .andExpect(jsonPath("$[2].type").value("CANCELLED"))
                .andExpect(jsonPath("$[2].reservation.status").value("CANCELLED"))
                .andExpect(jsonPath("$[2].reservation.guestName").value("Yaa Boateng"));
    }

    @Test
    void seededReservationsHaveHistory() throws Exception {
        for (int id = 1; id <= 2; id++) {
            mockMvc.perform(get("/api/reservations/" + id + "/history"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(1))
                    .andExpect(jsonPath("$[0].type").value("CREATED"))
                    .andExpect(jsonPath("$[0].source").value("SEED"));
        }
    }

    @Test
    void aCancelledReservationIsGoneFromTheOriginalRoutesButKeepsItsHistory() throws Exception {
        mockMvc.perform(delete("/api/reservations/1")).andExpect(status().isNoContent());

        mockMvc.perform(get("/api/reservations/1")).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/reservations"))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(2));
        mockMvc.perform(get("/api/reservations").param("date", "2026-12-12"))
                .andExpect(jsonPath("$.length()").value(1));
        mockMvc.perform(put("/api/reservations/1").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/reservations/1")).andExpect(status().isNotFound());

        // The two refused calls above must not have added events either.
        mockMvc.perform(get("/api/reservations/1/history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[1].type").value("CANCELLED"));
    }

    @Test
    void historyOfAReservationThatNeverExistedIsNotFound() throws Exception {
        mockMvc.perform(get("/api/reservations/99/history"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Reservation 99 not found"));
    }

    @Test
    void namesAnIdThatCannotBeRead() throws Exception {
        mockMvc.perform(get("/api/reservations/abc/history"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.id").value("has the wrong format"));
    }

    @Test
    void originalResponseBodyHasNoNewFields() throws Exception {
        mockMvc.perform(get("/api/reservations/1"))
                .andExpect(jsonPath("$.keys()").value(containsInAnyOrder(
                        "id", "tableId", "date", "time", "partySize", "guestName", "phone")));
    }
}
