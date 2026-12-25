package com.krikbuzz.backend.repository;

import com.krikbuzz.backend.entity.Ball;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BallRepository extends JpaRepository<Ball, Long> {

        // All deliveries, ordered by global sequence.
        List<Ball> findByMatch_IdOrderBySeqAsc(Long matchId);

        // Deliveries after a given sequence (WebSocket replay).
        List<Ball> findByMatch_IdAndSeqGreaterThanOrderBySeqAsc(
                        Long matchId,
                        Long seq);

        // Latest delivery across all cycles.
        Optional<Ball> findTopByMatch_IdOrderBySeqDesc(Long matchId);

        List<Ball> findTop12ByMatch_IdOrderBySeqDesc(Long matchId);

        List<Ball> findByMatch_IdAndCycleNumberAndInningsAndOverNumberOrderBySeqAsc(
                        Long matchId,
                        Integer cycleNumber,
                        Integer innings,
                        Integer overNumber);

        // Legal balls in a particular cycle and innings.
        long countByMatch_IdAndCycleNumberAndInningsAndLegalDeliveryTrue(
                        Long matchId,
                        Integer cycleNumber,
                        Integer innings);

        // Wickets in a particular cycle and innings.
        long countByMatch_IdAndCycleNumberAndInningsAndWicketTrue(
                        Long matchId,
                        Integer cycleNumber,
                        Integer innings);

        long countByMatch_IdAndCycleNumberAndInningsAndOverNumber(
                        Long matchId,
                        Integer cycleNumber,
                        Integer innings,
                        Integer overNumber);

        long countByMatch_IdAndCycleNumberAndInningsAndOverNumberAndLegalDeliveryTrue(
                        Long matchId,
                        Integer cycleNumber,
                        Integer innings,
                        Integer overNumber);

        @Query("""
                        SELECT COALESCE(SUM(b.totalRuns), 0)
                        FROM Ball b
                        WHERE b.match.id = :matchId
                        AND b.cycleNumber = :cycleNumber
                        AND b.innings = :innings
                        AND b.overNumber = :overNumber
                        """)
        long getOverRuns(
                        @Param("matchId") Long matchId,
                        @Param("cycleNumber") Integer cycleNumber,
                        @Param("innings") Integer innings,
                        @Param("overNumber") Integer overNumber);

        // Total runs in a particular cycle and innings.
        @Query("""
                        SELECT COALESCE(SUM(b.totalRuns), 0)
                        FROM Ball b
                        WHERE b.match.id = :matchId
                        AND b.cycleNumber = :cycleNumber
                        AND b.innings = :innings
                        """)
        long getTotalRuns(
                        @Param("matchId") Long matchId,
                        @Param("cycleNumber") Integer cycleNumber,
                        @Param("innings") Integer innings);

        @Query("""
                        SELECT b.batterName, COALESCE(SUM(b.batterRuns), 0)
                        FROM Ball b
                        WHERE b.match.id = :matchId
                        AND b.cycleNumber = :cycleNumber
                        AND b.innings = :innings
                        AND b.batterName IS NOT NULL
                        GROUP BY b.batterName
                        ORDER BY SUM(b.batterRuns) DESC
                        """)
        List<Object[]> findBatterScores(
                        @Param("matchId") Long matchId,
                        @Param("cycleNumber") Integer cycleNumber,
                        @Param("innings") Integer innings);

        long countByMatch_IdAndCycleNumberAndInningsAndBatterNameIsNull(
                        Long matchId,
                        Integer cycleNumber,
                        Integer innings);
}