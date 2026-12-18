package com.selassies.table.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI openApi() {
        return new OpenAPI()
                .info(new Info().title("Selassie's Table: Reservations API").version("1.1.0").description("""
                        Lists tables and manages reservations. To book, look up free tables with \
                        GET /api/tables/availability, then reserve one with \
                        POST /api/tables/{tableId}/reservations, which is safe to retry."""))
                .servers(List.of(new Server().url("/")));
    }
}
