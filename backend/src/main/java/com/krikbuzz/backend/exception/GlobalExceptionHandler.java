package com.krikbuzz.backend.exception;

import com.krikbuzz.backend.service.ChatModerationRejectedException;
import com.krikbuzz.backend.service.ChatRateLimitExceededException;
import com.krikbuzz.backend.service.GeminiUnavailableException;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

        @ExceptionHandler(ChatModerationRejectedException.class)
        public ResponseEntity<Map<String, Object>> handleModerationRejected(
                        ChatModerationRejectedException exception) {

                return buildErrorResponse(
                                HttpStatus.UNPROCESSABLE_ENTITY,
                                exception.getMessage());
        }

        @ExceptionHandler(ChatRateLimitExceededException.class)
        public ResponseEntity<Map<String, Object>> handleRateLimitExceeded(
                        ChatRateLimitExceededException exception) {

                return buildErrorResponse(
                                HttpStatus.TOO_MANY_REQUESTS,
                                exception.getMessage());
        }

        @ExceptionHandler(IllegalArgumentException.class)
        public ResponseEntity<Map<String, Object>> handleIllegalArgument(
                        IllegalArgumentException exception) {

                return buildErrorResponse(
                                HttpStatus.BAD_REQUEST,
                                exception.getMessage());
        }

        @ExceptionHandler(GeminiUnavailableException.class)
        public ResponseEntity<Map<String, Object>> handleGeminiUnavailable(
                        GeminiUnavailableException exception) {

                return buildErrorResponse(
                                HttpStatus.SERVICE_UNAVAILABLE,
                                "AI service is temporarily unavailable. Please try again later.");
        }

        @ExceptionHandler(MatchNotFoundException.class)
        public ResponseEntity<Map<String, Object>> handleMatchNotFound(
                        MatchNotFoundException exception) {

                return buildErrorResponse(
                                HttpStatus.NOT_FOUND,
                                exception.getMessage());
        }

        private ResponseEntity<Map<String, Object>> buildErrorResponse(
                        HttpStatus status,
                        String message) {

                Map<String, Object> body = Map.of(
                                "timestamp", Instant.now().toString(),
                                "status", status.value(),
                                "error", status.getReasonPhrase(),
                                "message", message);

                return ResponseEntity.status(status).body(body);
        }
}