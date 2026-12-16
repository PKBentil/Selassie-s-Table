package com.selassies.table.exception;

public class PartyTooLargeException extends RuntimeException {
    public PartyTooLargeException(Long tableId, int seats, int partySize) {
        super("Table " + tableId + " seats " + seats + ", which is too few for a party of " + partySize);
    }
}
