package com.selassies.table.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalTime;

// The table is not here because it is in the URI. partySize is an Integer so that
// leaving it out is reported as a missing field.
public record ReserveTableRequest(
        @NotNull LocalDate date,
        @NotNull LocalTime time,
        @NotNull @Min(1) @Max(20) Integer partySize,
        @NotBlank @Size(min = 1, max = 100) String guestName,
        @NotNull @Pattern(regexp = "^\\+?[0-9][0-9 ()-]{6,19}$", message = "must be a valid phone number") String phone) {
}
