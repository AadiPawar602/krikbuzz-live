
package com.krikbuzz.backend.repository;

import com.krikbuzz.backend.entity.ChatMessage;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ChatMessageRepository
        extends JpaRepository<ChatMessage, Long> {

    @EntityGraph(attributePaths = { "match", "user" })
    List<ChatMessage> findTop100ByMatch_IdOrderByCreatedAtDescIdDesc(
            Long matchId);
}
