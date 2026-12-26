package com.krikbuzz.backend.service;

import com.krikbuzz.backend.entity.Match;
import com.krikbuzz.backend.exception.MatchNotFoundException;
import com.krikbuzz.backend.repository.MatchRepository;

import org.springframework.stereotype.Service;

@Service
public class MatchResolverService {

    private final MatchRepository matchRepository;

    public MatchResolverService(MatchRepository matchRepository) {
        this.matchRepository = matchRepository;
    }

    public Match resolve(String matchIdentifier) {

        if (matchIdentifier == null || matchIdentifier.isBlank()) {
            throw new IllegalArgumentException(
                    "Match identifier is required");
        }

        String identifier = matchIdentifier.trim();

        // Support existing numeric database IDs.
        if (identifier.matches("[0-9]+")) {

            try {
                Long matchId = Long.parseLong(identifier);

                return matchRepository.findById(matchId)
                        .orElseThrow(() -> new MatchNotFoundException(identifier));

            } catch (NumberFormatException exception) {
                throw new MatchNotFoundException(identifier);
            }
        }

        // Support public match codes such as "demo".
        return matchRepository.findByMatchCode(identifier)
                .orElseThrow(() -> new MatchNotFoundException(identifier));
    }

    public Long resolveId(String matchIdentifier) {
        return resolve(matchIdentifier).getId();
    }
}