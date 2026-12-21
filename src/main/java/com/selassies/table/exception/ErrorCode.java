package com.selassies.table.exception;

// Stable names for each kind of failure, so a client can branch on the code
// instead of reading the message. Several codes can share one HTTP status.
public enum ErrorCode {
    VALIDATION_FAILED,
    TABLE_NOT_FOUND,
    RESERVATION_NOT_FOUND,
    TABLE_ALREADY_BOOKED,
    PARTY_TOO_LARGE,
    IDEMPOTENCY_KEY_REQUIRED,
    IDEMPOTENCY_KEY_INVALID,
    IDEMPOTENCY_KEY_REUSED,
    INTERNAL_ERROR
}
