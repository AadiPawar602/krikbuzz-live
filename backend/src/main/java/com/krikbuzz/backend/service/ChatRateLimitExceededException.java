
package com.krikbuzz.backend.service;

public class ChatRateLimitExceededException extends RuntimeException {

    public ChatRateLimitExceededException(String message) {
        super(message);
    }
}
