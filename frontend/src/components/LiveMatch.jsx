
import { useCallback, useEffect, useRef, useState } from "react";
import { useLiveBalls } from "../hooks/useLiveBalls";
import ChatPanel from "./ChatPanel";

export default function LiveMatch({ token, user }) {
    const [scoreboard, setScoreboard] = useState(null);
    const [scoreboardError, setScoreboardError] = useState(null);

    const latestRequestRef = useRef(0);

    // Fetch the latest scoreboard from the backend.
    const fetchScoreboard = useCallback(async () => {
        const requestId = ++latestRequestRef.current;

        try {
            const response = await fetch(
                "http://localhost:8080/api/matches/demo/scoreboard"
            );

            if (!response.ok) {
                throw new Error("Failed to fetch scoreboard");
            }

            const data = await response.json();

            // Ignore outdated responses.
            if (requestId !== latestRequestRef.current) {
                return;
            }

            // Never replace a newer scoreboard with older data.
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
            if (requestId === latestRequestRef.current) {
                setScoreboardError(err.message);
            }
        }
    }, []);

    // Every new WebSocket ball triggers a scoreboard refresh.
    const {
        balls,
        connected,
        loading,
        error
    } = useLiveBalls("demo", fetchScoreboard);

    // Load the initial scoreboard once.
    useEffect(() => {
        fetchScoreboard();

        return () => {
            // Invalidate any pending request on unmount.
            latestRequestRef.current++;
        };
    }, [fetchScoreboard]);

    if (!scoreboard && scoreboardError) {
        return (
            <main style={{ padding: "20px" }}>
                <h2>Unable to load match</h2>
                <p role="alert">{scoreboardError}</p>
                <button onClick={fetchScoreboard}>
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

    // Show deliveries from the current innings and over cycle.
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
            <ChatPanel
                token={token}
                user={user}
            />
        </main>
    );
}
