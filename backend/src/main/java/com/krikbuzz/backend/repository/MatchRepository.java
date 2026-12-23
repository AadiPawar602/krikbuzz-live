
package com.krikbuzz.backend.repository;

import com.krikbuzz.backend.entity.Match;
import com.krikbuzz.backend.entity.MatchStatus;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MatchRepository extends JpaRepository<Match, Long> {

    Optional<Match> findByMatchCode(String matchCode);

    Optional<Match> findByName(String name);

    List<Match> findByStatus(MatchStatus status);

    // Lock a match using its database ID.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM Match m WHERE m.id = :matchId")
    Optional<Match> findByIdForUpdate(
            @Param("matchId") Long matchId);

    // Lock a match using its match code.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM Match m WHERE m.matchCode = :matchCode")
    Optional<Match> findByMatchCodeForUpdate(
            @Param("matchCode") String matchCode);
}
