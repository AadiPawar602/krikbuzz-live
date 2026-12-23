
package com.krikbuzz.backend.service;

public class ChatModerationRejectedException extends RuntimeException {

    public ChatModerationRejectedException(String message) {
        super(message);
    }
}
