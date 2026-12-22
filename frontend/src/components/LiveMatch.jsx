
import { useEffect, useRef, useState } from "react";
import { useLiveBalls } from "../hooks/useLiveBalls";

export default function LiveMatch() {
    const [scoreboard, setScoreboard] = useState(null);

    const { balls, connected } = useLiveBalls("demo");

    const latestRequestRef = useRef(0);

    // Fetch scoreboard independently of WebSocket events.
    useEffect(() => {
        const fetchScoreboard = () => {
            const requestId = ++latestRequestRef.current;

            fetch("http://localhost:8080/api/matches/demo/scoreboard")
                .then((response) => {
                    if (!response.ok) {
                        throw new Error("Failed to fetch scoreboard");
                    }

                    return response.json();
                })
                .then((data) => {
                    // Ignore outdated HTTP responses.
                    if (requestId !== latestRequestRef.current) {
                        return;
                    }

                    // Never replace a newer scoreboard with an older one.
                    setScoreboard((previous) => {
                        if (
                            previous &&
                            data.latestSeq < previous.latestSeq
                        ) {
                            return previous;
                        }

                        return data;
                    });
                })
                .catch((error) => {
                    console.error("Scoreboard fetch error:", error);
                });
        };

        // Initial fetch.
        fetchScoreboard();

        // Refresh scoreboard every 3 seconds.
        const interval = setInterval(fetchScoreboard, 3000);

        return () => {
            clearInterval(interval);
        };
    }, []);

    if (!scoreboard) {
        return <p>Loading live scoreboard...</p>;
    }

    // Show only deliveries belonging to the current innings and cycle.
    const recentBalls = balls
        .filter(
            (ball) =>
                ball.innings === scoreboard.innings &&
                ball.cycleNumber === scoreboard.currentCycle &&
                ball.seq <= scoreboard.latestSeq
        )
        .slice(-12)
        .reverse();

    return (
        <div style={{ padding: "20px", fontFamily: "Arial" }}>
            <h1>{scoreboard.matchName}</h1>

            <h2>
                {scoreboard.team1} vs {scoreboard.team2}
            </h2>

            <h1>
                {scoreboard.runs}/{scoreboard.wickets}
            </h1>

            <p>
                Overs: {scoreboard.overs} |
                Run Rate: {scoreboard.runRate}
            </p>

            <p>Innings: {scoreboard.innings}</p>

            <p>
                WebSocket:{" "}
                {connected ? "Connected" : "Disconnected"}
            </p>

            <p>Latest sequence: {scoreboard.latestSeq}</p>

            <h3>Recent Deliveries</h3>

            <ul>
                {recentBalls.map((ball) => (
                    <li key={ball.seq}>
                        Over {ball.overNumber}.{ball.ballNumber} —

                        {ball.wicket
                            ? " WICKET"
                            : ` ${ball.totalRuns} runs`}

                        {ball.extraRuns > 0 &&
                            ` (Extras: ${ball.extraRuns})`}
                    </li>
                ))}
            </ul>
        </div>
    );
}
