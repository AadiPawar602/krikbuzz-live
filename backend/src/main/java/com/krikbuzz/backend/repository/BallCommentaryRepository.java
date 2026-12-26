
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
            LEFT JOIN ball_commentaries bc ON bc.ball_id = b.id
            GROUP BY
                b.match_id,
                b.cycle_number,
                b.innings,
                b.over_number
            HAVING
                (
                    SUM(CASE WHEN b.legal_delivery = 1 THEN 1 ELSE 0 END) >= 6
                    OR EXISTS (
                        SELECT 1
                        FROM balls innings_balls
                        WHERE innings_balls.match_id = b.match_id
                          AND innings_balls.cycle_number = b.cycle_number
                          AND innings_balls.innings = b.innings
                        GROUP BY
                            innings_balls.match_id,
                            innings_balls.cycle_number,
                            innings_balls.innings
                        HAVING
                            SUM(CASE WHEN innings_balls.legal_delivery = 1
                                THEN 1 ELSE 0 END) >= 120
                            OR SUM(CASE WHEN innings_balls.wicket = 1
                                THEN 1 ELSE 0 END) >= 10
                    )
                )
                AND COUNT(bc.id) < COUNT(b.id)
            ORDER BY MIN(b.seq) ASC
            """, nativeQuery = true)
    List<Long> findCompletedOversMissingCommentary(
            Pageable pageable);
}
