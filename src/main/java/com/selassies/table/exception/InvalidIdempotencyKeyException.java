package com.selassies.table.exception;

public class InvalidIdempotencyKeyException extends RuntimeException {
    public InvalidIdempotencyKeyException() {
        super("Send an Idempotency-Key header holding a UUID. Use a new one for each booking attempt "
                + "and the same one for every retry of that attempt");
    }
}
