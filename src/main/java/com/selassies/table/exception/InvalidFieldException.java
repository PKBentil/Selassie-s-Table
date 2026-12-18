package com.selassies.table.exception;

// For input rules the service has to check itself. Reported like any other validation failure.
public class InvalidFieldException extends RuntimeException {

    private final String field;

    public InvalidFieldException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String getField() { return field; }
}
