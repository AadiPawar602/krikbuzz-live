
package com.krikbuzz.backend.repository;

import com.krikbuzz.backend.entity.Ball;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BallRepository extends JpaRepository<Ball, Long> {

    List<Ball> findByMatch_IdOrderBySeqAsc(Long matchId);

    List<Ball> findByMatch_IdAndSeqGreaterThanOrderBySeqAsc(
            Long matchId,
            Long seq);

    Optional<Ball> findTopByMatch_IdOrderBySeqDesc(Long matchId);

    long countByMatch_IdAndInningsAndLegalDeliveryTrue(
            Long matchId,
            Integer innings);

    long countByMatch_IdAndInningsAndWicketTrue(
            Long matchId,
            Integer innings);
}
