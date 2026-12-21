package com.selassies.table.dto;

import io.swagger.v3.oas.annotations.media.Schema;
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
        // 7 to 15 digits (the international maximum), an optional leading +, and single spaces or
        // hyphens between digit groups. It is stored without the separators: see normalisedPhone.
        @Schema(example = "024 400 0111")
        @NotNull @Pattern(regexp = "^(?=(?:\\D*\\d){7,15}\\D*$)\\+?\\d+(?:[ -]?\\d+)*$",
                message = "must be a phone number of 7 to 15 digits") String phone) {

    // The phone as it is stored and compared: digits only, with the leading + if there was one.
    public String normalisedPhone() { return phone.replaceAll("[ -]", ""); }
}
