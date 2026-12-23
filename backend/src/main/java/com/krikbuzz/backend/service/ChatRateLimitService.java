
package com.krikbuzz.backend.service;

import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Service
public class ChatRateLimitService {

    private static final int MAX_MESSAGES = 5;

    private static final long WINDOW_SECONDS = 10;

    private final ConcurrentMap<Long, Deque<Instant>> userMessages = new ConcurrentHashMap<>();

    public void checkRateLimit(Long userId) {

        Deque<Instant> timestamps = userMessages.computeIfAbsent(
                userId,
                ignored -> new ArrayDeque<>());

        synchronized (timestamps) {

            Instant now = Instant.now();

            Instant windowStart = now.minusSeconds(WINDOW_SECONDS);

            while (!timestamps.isEmpty()
                    && !timestamps.peekFirst().isAfter(windowStart)) {

                timestamps.removeFirst();
            }

            if (timestamps.size() >= MAX_MESSAGES) {

                throw new ChatRateLimitExceededException(
                        "Chat limit exceeded. Maximum 5 messages per 10 seconds.");
            }

            timestamps.addLast(now);
        }
    }
}
