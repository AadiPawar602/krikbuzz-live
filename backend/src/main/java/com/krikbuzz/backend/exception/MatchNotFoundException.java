package com.krikbuzz.backend.exception;

public class MatchNotFoundException extends RuntimeException {

    public MatchNotFoundException(String matchIdentifier) {
        super("Match not found: " + matchIdentifier);
    }
}