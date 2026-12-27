
package com.krikbuzz.backend.repository;

import com.krikbuzz.backend.entity.Match;
import com.krikbuzz.backend.entity.MatchStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MatchRepository extends JpaRepository<Match, Long> {

        Optional<Match> findByMatchCode(String matchCode);

        Optional<Match> findByName(String name);

        List<Match> findByStatus(MatchStatus status);

        // Lock a match using its database ID.
        // Compatible with MySQL and TiDB.
        @Query(value = """
                        SELECT *
                        FROM matches
                        WHERE id = :matchId
                        FOR UPDATE
                        """, nativeQuery = true)
        Optional<Match> findByIdForUpdate(
                        @Param("matchId") Long matchId);

        // Lock a match using its match code.
        // Compatible with MySQL and TiDB.
        @Query(value = """
                        SELECT *
                        FROM matches
                        WHERE match_code = :matchCode
                        FOR UPDATE
                        """, nativeQuery = true)
        Optional<Match> findByMatchCodeForUpdate(
                        @Param("matchCode") String matchCode);
}
