
package com.krikbuzz.backend.service;

import com.krikbuzz.backend.entity.Ball;

import org.springframework.stereotype.Service;

import java.util.Locale;

@Service
public class FallbackCommentaryService {

    public String generateCommentary(Ball ball) {

        String prefix = String.format(
                "Over %d, ball %d: ",
                ball.getOverNumber(),
                ball.getBallNumber());

        int batterRuns = ball.getBatterRuns();
        int extraRuns = ball.getExtraRuns();
        int totalRuns = ball.getTotalRuns();

        boolean wicket = Boolean.TRUE.equals(ball.getWicket());

        boolean legalDelivery = Boolean.TRUE.equals(ball.getLegalDelivery());

        StringBuilder commentary = new StringBuilder(prefix);

        // Explicitly identify illegal deliveries.
        if (!legalDelivery) {
            commentary.append("Illegal delivery. ");
        }

        // Include wicket information only when recorded.
        if (wicket) {

            commentary.append("WICKET!");

            String wicketType = ball.getWicketType();

            if (wicketType != null && !wicketType.isBlank()) {

                commentary.append(" ")
                        .append(wicketType.trim()
                                .replace('_', ' ')
                                .toLowerCase(Locale.ROOT))
                        .append(".");
            }

            commentary.append(" ");
        }

        // Describe batter runs using recorded values.
        if (batterRuns > 0) {

            String batterCommentary = switch (batterRuns) {

                case 1 -> "One run credited to the batter.";
                case 2 -> "Two runs credited to the batter.";
                case 3 -> "Three runs credited to the batter.";
                case 4 -> "FOUR runs credited to the batter!";
                case 6 -> "SIX runs credited to the batter!";

                default -> batterRuns
                        + " runs credited to the batter.";
            };

            commentary.append(batterCommentary)
                    .append(" ");
        }

        // Include recorded extras.
        if (extraRuns > 0) {

            commentary.append(extraRuns)
                    .append(extraRuns == 1
                            ? " extra run added. "
                            : " extra runs added. ");
        }

        // A dot ball must be a legal, non-wicket delivery.
        if (totalRuns == 0 && legalDelivery && !wicket) {

            commentary.append("Dot ball. No runs scored.");

        } else {

            commentary.append(totalRuns)
                    .append(totalRuns == 1
                            ? " total run from the delivery."
                            : " total runs from the delivery.");
        }

        return commentary.toString().trim();
    }
}
