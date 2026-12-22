
package com.krikbuzz.backend.repository;

import com.krikbuzz.backend.entity.Prediction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PredictionRepository
        extends JpaRepository<Prediction, Long> {

    boolean existsByMatch_IdAndUser_IdAndCycleNumberAndInningsAndOverNumber(
            Long matchId,
            Long userId,
            Integer cycleNumber,
            Integer innings,
            Integer overNumber);

    Optional<Prediction> findByMatch_IdAndUser_IdAndCycleNumberAndInningsAndOverNumber(
            Long matchId,
            Long userId,
            Integer cycleNumber,
            Integer innings,
            Integer overNumber);

    List<Prediction> findByMatch_IdAndCycleNumberAndInningsAndOverNumber(
            Long matchId,
            Integer cycleNumber,
            Integer innings,
            Integer overNumber);

    List<Prediction> findByMatch_Id(Long matchId);
}
