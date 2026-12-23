import { useEffect, useRef, useState } from "react";
import { useLiveBalls } from "../hooks/useLiveBalls";

export default function LiveMatch() {
    const [scoreboard, setScoreboard] = useState(null);
    const [scoreboardError, setScoreboardError] = useState(null);

    const {
        balls,
        connected,
        loading,
        error
    } = useLiveBalls("demo");

    const latestRequestRef = useRef(0);

    // Fetch scoreboard independently of WebSocket events.
    useEffect(() => {
        let cancelled = false;

        const fetchScoreboard = async () => {
            const requestId = ++latestRequestRef.current;

            try {
                const response = await fetch(
                    "http://localhost:8080/api/matches/demo/scoreboard"
                );

                if (!response.ok) {
                    throw new Error("Failed to fetch scoreboard");
                }

                const data = await response.json();

                if (
                    cancelled ||
                    requestId !== latestRequestRef.current
                ) {
                    return;
                }

                setScoreboard((previous) => {
                    if (
                        previous &&
                        data.latestSeq < previous.latestSeq
                    ) {
                        return previous;
                    }

                    return data;
                });

                setScoreboardError(null);

            } catch (err) {
                if (!cancelled) {
                    setScoreboardError(err.message);
                }
            }
        };

        fetchScoreboard();

        const interval = setInterval(fetchScoreboard, 3000);

        return () => {
            cancelled = true;
            clearInterval(interval);
        };
    }, []);

    if (!scoreboard && scoreboardError) {
        return (
            <main style={{ padding: "20px" }}>
                <h2>Unable to load match</h2>
                <p role="alert">{scoreboardError}</p>
                <button onClick={() => window.location.reload()}>
                    Retry
                </button>
            </main>
        );
    }

    if (!scoreboard) {
        return (
            <main style={{ padding: "20px" }}>
                <p role="status">Loading live scoreboard...</p>
            </main>
        );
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
        <main
            style={{
                padding: "20px",
                fontFamily: "Arial",
                maxWidth: "700px",
                margin: "0 auto"
            }}
        >
            <h1>{scoreboard.matchName}</h1>

            <h2>
                {scoreboard.team1} vs {scoreboard.team2}
            </h2>

            <section aria-label="Live scoreboard">
                <h1>
                    {scoreboard.runs}/{scoreboard.wickets}
                </h1>

                <p>
                    Overs: {scoreboard.overs} |
                    Run Rate: {scoreboard.runRate}
                </p>

                <p>Innings: {scoreboard.innings}</p>

                <p>
                    Match status: {scoreboard.status}
                </p>

                <p>
                    Latest sequence: {scoreboard.latestSeq}
                </p>
            </section>

            <section aria-label="Live connection status">
                <p role="status">
                    WebSocket:{" "}
                    {connected ? "Connected" : "Disconnected"}
                </p>

                {loading && (
                    <p role="status">
                        Loading recent deliveries...
                    </p>
                )}

                {error && (
                    <p role="alert">
                        Live feed error: {error}
                    </p>
                )}

                {scoreboardError && (
                    <p role="alert">
                        Scoreboard refresh error: {scoreboardError}
                    </p>
                )}
            </section>

            <section aria-label="Recent deliveries">
                <h3>Recent Deliveries</h3>

                {recentBalls.length === 0 ? (
                    <p>No deliveries available yet.</p>
                ) : (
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
                )}
            </section>
        </main>
    );
}