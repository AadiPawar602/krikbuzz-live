
package com.krikbuzz.backend.config;

import com.krikbuzz.backend.entity.Match;
import com.krikbuzz.backend.entity.MatchStatus;
import com.krikbuzz.backend.repository.MatchRepository;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DemoMatchInitializer {

    @Bean
    CommandLineRunner initializeDemoMatch(MatchRepository matchRepository) {

        return args -> {

            boolean demoExists = matchRepository.findByMatchCode("demo").isPresent();

            if (!demoExists) {

                Match demoMatch = new Match(
                        "demo",
                        "India vs Australia - Live Demo",
                        "India",
                        "Australia");

                demoMatch.setStatus(MatchStatus.LIVE);
                demoMatch.setCurrentInnings(1);

                matchRepository.save(demoMatch);

                System.out.println("Demo match created successfully!");
            } else {
                System.out.println("Demo match already exists!");
            }
        };
    }
}
