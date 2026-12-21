package com.selassies.table;

import com.selassies.table.service.ReservationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// A failure nobody planned for becomes a plain 500, while the errors Spring already answers keep
// the responses they had before.
@SpringBootTest
@AutoConfigureMockMvc
class UnexpectedErrorApiTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ReservationService service;

    @Test
    void anUnexpectedFailureIsA500ThatRevealsNothing() throws Exception {
        when(service.get(1L)).thenThrow(new IllegalStateException("connection string db://secret"));

        mockMvc.perform(get("/api/reservations/1"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.message").exists())
                .andExpect(content().string(not(containsString("secret"))))
                .andExpect(content().string(not(containsString("IllegalStateException"))));
    }

    @Test
    void errorsSpringAlreadyAnswersAreUnchanged() throws Exception {
        mockMvc.perform(patch("/api/reservations/1")).andExpect(status().isMethodNotAllowed());
        mockMvc.perform(post("/api/reservations").contentType(MediaType.TEXT_PLAIN).content("hello"))
                .andExpect(status().isUnsupportedMediaType());
        mockMvc.perform(post("/api/reservations").contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(""));
    }
}
