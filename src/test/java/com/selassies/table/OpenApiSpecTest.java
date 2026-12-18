package com.selassies.table;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Keeps docs/openapi.yaml the same as what the running API publishes.
// After changing the API on purpose: mvn test "-Dtest=OpenApiSpecTest" "-Dopenapi.update=true"
@SpringBootTest
@AutoConfigureMockMvc
class OpenApiSpecTest {

    private static final Path COMMITTED = Path.of("docs", "openapi.yaml");

    @Autowired
    private MockMvc mockMvc;

    @Test
    void committedSpecMatchesTheApi() throws Exception {
        String published = mockMvc.perform(get("/v3/api-docs.yaml"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        if (Boolean.getBoolean("openapi.update")) {
            Files.writeString(COMMITTED, published);
        }
        // Git may check the file out with Windows line endings.
        assertThat(Files.readString(COMMITTED).replace("\r\n", "\n"))
                .as("docs/openapi.yaml is out of date; see the comment on this test")
                .isEqualTo(published);
    }
}
