package com.selassies.table.exception;

public class NotFoundException extends RuntimeException {

    private final ErrorCode code;

    private NotFoundException(ErrorCode code, String message) {
        super(message);
        this.code = code;
    }

    public static NotFoundException table(Long id) {
        return new NotFoundException(ErrorCode.TABLE_NOT_FOUND, "Table " + id + " not found");
    }

    public static NotFoundException reservation(Long id) {
        return new NotFoundException(ErrorCode.RESERVATION_NOT_FOUND, "Reservation " + id + " not found");
    }

    public ErrorCode getCode() { return code; }
}
