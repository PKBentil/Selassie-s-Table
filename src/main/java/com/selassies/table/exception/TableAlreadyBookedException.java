package com.selassies.table.exception;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

// Says which sitting is in the way, but never whose it is.
public class TableAlreadyBookedException extends RuntimeException {

    private static final DateTimeFormatter MINUTES = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    public TableAlreadyBookedException(Long tableId, LocalDateTime from, LocalDateTime until) {
        super("Table " + tableId + " is already booked from " + from.format(MINUTES)
                + " until " + until.format(MINUTES));
    }
}
