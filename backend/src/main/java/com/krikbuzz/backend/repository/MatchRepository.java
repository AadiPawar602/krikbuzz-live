
package com.krikbuzz.backend.repository;

import com.krikbuzz.backend.entity.Match;
import com.krikbuzz.backend.entity.MatchStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MatchRepository extends JpaRepository<Match, Long> {

    Optional<Match> findByMatchCode(String matchCode);

    Optional<Match> findByName(String name);

    List<Match> findByStatus(MatchStatus status);
}
