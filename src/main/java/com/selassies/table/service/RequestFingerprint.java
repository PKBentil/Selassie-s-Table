package com.selassies.table.service;

import com.selassies.table.dto.ReserveTableRequest;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

// A SHA-256 hash that is equal only when two requests ask for exactly the same thing.
final class RequestFingerprint {

    private RequestFingerprint() { }

    // Uses the same normalised values that are stored, so a retry written differently
    // (extra spaces in the name, a phone with separators) still counts as the same request.
    static String ofReservation(Long tableId, ReserveTableRequest request) {
        return hash("reserve", tableId, request.date(), request.time(), request.partySize(),
                request.guestName().strip(), request.normalisedPhone());
    }

    private static String hash(Object... parts) {
        StringBuilder joined = new StringBuilder();
        for (Object part : parts) {
            String text = String.valueOf(part);
            // Length-prefixed, so neighbouring parts stay apart: "ab","c" must differ from "a","bc".
            joined.append(text.length()).append(':').append(text);
        }
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(joined.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            // Every Java platform must provide SHA-256, so this cannot happen in practice. If it
            // ever did, the unexpected-error handler logs it and answers 500.
            throw new IllegalStateException("SHA-256 is not available on this Java platform", e);
        }
    }
}
