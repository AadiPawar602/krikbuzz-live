
package com.krikbuzz.backend.service;

public class GroqUnavailableException extends RuntimeException {

    public GroqUnavailableException(String message) {
        super(message);
    }

    public GroqUnavailableException(
            String message,
            Throwable cause) {

        super(message, cause);
    }
}
