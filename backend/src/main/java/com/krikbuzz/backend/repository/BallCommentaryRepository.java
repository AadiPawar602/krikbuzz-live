
package com.krikbuzz.backend.repository;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.krikbuzz.backend.entity.BallCommentary;

public interface BallCommentaryRepository
        extends JpaRepository<BallCommentary, Long> {

    List<BallCommentary> findByBall_IdIn(List<Long> ballIds);

    @EntityGraph(attributePaths = { "ball" })
    List<BallCommentary> findTop50ByBall_Match_IdOrderByBall_SeqDesc(
            Long matchId);

    @Query(value = """
            SELECT MIN(b.id)
            FROM balls b
            LEFT JOIN ball_commentaries bc
                ON bc.ball_id = b.id
            LEFT JOIN (
                SELECT
                    match_id,
                    cycle_number,
                    innings,
                    SUM(CASE WHEN legal_delivery = 1
                        THEN 1 ELSE 0 END) AS legal_balls,
                    SUM(CASE WHEN wicket = 1
                        THEN 1 ELSE 0 END) AS total_wickets
                FROM balls
                GROUP BY
                    match_id,
                    cycle_number,
                    innings
            ) innings_stats
                ON innings_stats.match_id = b.match_id
                AND innings_stats.cycle_number = b.cycle_number
                AND innings_stats.innings = b.innings
            GROUP BY
                b.match_id,
                b.cycle_number,
                b.innings,
                b.over_number
            HAVING
                (
                    SUM(CASE WHEN b.legal_delivery = 1
                        THEN 1 ELSE 0 END) >= 6
                    OR MAX(innings_stats.legal_balls) >= 120
                    OR MAX(innings_stats.total_wickets) >= 10
                )
                AND COUNT(bc.id) < COUNT(b.id)
            ORDER BY MIN(b.seq) ASC
            """, nativeQuery = true)
    List<Long> findCompletedOversMissingCommentary(
            Pageable pageable);
}
