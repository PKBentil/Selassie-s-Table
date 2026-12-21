package com.selassies.table.exception;

// The Idempotency-Key header is missing, or present but not a UUID. The two get different codes
// so a client can tell "you forgot the key" from "your key generator is wrong".
public class InvalidIdempotencyKeyException extends RuntimeException {

    private final ErrorCode code;

    private InvalidIdempotencyKeyException(ErrorCode code, String message) {
        super(message);
        this.code = code;
    }

    public static InvalidIdempotencyKeyException missing() {
        return new InvalidIdempotencyKeyException(ErrorCode.IDEMPOTENCY_KEY_REQUIRED,
                "Send an Idempotency-Key header holding a UUID. Use a new one for each booking attempt "
                        + "and the same one for every retry of that attempt");
    }

    public static InvalidIdempotencyKeyException malformed() {
        return new InvalidIdempotencyKeyException(ErrorCode.IDEMPOTENCY_KEY_INVALID,
                "The Idempotency-Key header must be a UUID, such as 3f2b8c1e-9d4a-4e6b-8f1a-2c5d7e9b0a14");
    }

    public ErrorCode getCode() { return code; }
}
