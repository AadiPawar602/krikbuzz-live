
import { useCallback, useEffect, useRef, useState } from "react";
import { useLiveBalls } from "../hooks/useLiveBalls";
import { API_BASE_URL } from "../config/apiConfig";

import ChatPanel from "./ChatPanel";
import CommentaryPanel from "./CommentaryPanel";
import AskMatchPanel from "./AskMatchPanel";
import PredictionPanel from "./PredictionPanel";
import LeaderboardPanel from "./LeaderboardPanel";

const MATCH_ID = "demo";

export default function LiveMatch({ token, user }) {
    const [scoreboard, setScoreboard] = useState(null);
    const [scoreboardError, setScoreboardError] = useState(null);

    const latestSeqRef = useRef(-1);
    const inFlightRef = useRef(false);
    const pendingRefreshRef = useRef(false);
    const mountedRef = useRef(false);

    const isFan = Boolean(token && user?.role === "FAN");

    const fetchScoreboard = useCallback(async () => {
        if (inFlightRef.current) {
            pendingRefreshRef.current = true;
            return;
        }

        inFlightRef.current = true;

        try {
            const response = await fetch(
                `${API_BASE_URL}/api/matches/${MATCH_ID}/scoreboard`
            );

            if (!response.ok) {
                throw new Error("Failed to fetch scoreboard");
            }

            const data = await response.json();

            if (!mountedRef.current) return;

            const receivedSeq = Number(data.latestSeq);

            if (
                Number.isFinite(receivedSeq) &&
                receivedSeq >= latestSeqRef.current
            ) {
                latestSeqRef.current = receivedSeq;
                setScoreboard(data);
            }

            setScoreboardError(null);

        } catch (err) {
            if (mountedRef.current) {
                setScoreboardError(err.message);
            }
        } finally {
            inFlightRef.current = false;

            if (pendingRefreshRef.current) {
                pendingRefreshRef.current = false;

                if (mountedRef.current) {
                    fetchScoreboard();
                }
            }
        }
    }, []);

    const {
        balls,
        connected,
        loading,
        error
    } = useLiveBalls(MATCH_ID, fetchScoreboard);

    useEffect(() => {
        mountedRef.current = true;
        fetchScoreboard();

        return () => {
            mountedRef.current = false;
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
                <p role="status">
                    Loading live scoreboard...
                </p>
            </main>
        );
    }

    const recentBalls = balls
        .filter(
            (ball) =>
                ball.innings === scoreboard.innings &&
                ball.cycleNumber === scoreboard.currentCycle &&
                ball.seq <= scoreboard.latestSeq
        )
        .slice(-12)
        .reverse();

    const battingTeam =
        scoreboard.innings === 1
            ? scoreboard.team1
            : scoreboard.team2;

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
                <h2>{battingTeam} batting</h2>

                <h2 style={{ fontSize: "36px" }}>
                    {scoreboard.runs}/{scoreboard.wickets}
                </h2>

                <p>
                    Overs: {scoreboard.overs} |
                    Run Rate: {scoreboard.runRate}
                </p>

                <p>Innings: {scoreboard.innings}</p>
                <p>Match status: {scoreboard.status}</p>
                <p>Latest sequence: {scoreboard.latestSeq}</p>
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
                                Over {ball.overNumber}.{ball.ballNumber}
                                {" \u2014 "}
                                {ball.wicket
                                    ? "WICKET"
                                    : `${ball.totalRuns} runs`}

                                {ball.extraRuns > 0 &&
                                    ` (Extras: ${ball.extraRuns})`}
                            </li>
                        ))}
                    </ul>
                )}
            </section>

            {isFan && (
                <PredictionPanel
                    key={user.id ?? user.email ?? token}
                    token={token}
                    scoreboard={scoreboard}
                />
            )}

            <LeaderboardPanel
                matchCode={MATCH_ID}
            />

            <CommentaryPanel />

            {isFan ? (
                <>
                    <AskMatchPanel token={token} />

                    <ChatPanel
                        token={token}
                        user={user}
                    />
                </>
            ) : (
                <section
                    aria-label="Fan features"
                    style={{
                        border: "1px solid #888",
                        borderRadius: "12px",
                        padding: "16px",
                        marginTop: "20px"
                    }}
                >
                    <h3>Fan Features</h3>

                    <p>
                        {user?.role === "ADMIN"
                            ? "Predictions, Ask Match and Fan Chat are available only to FAN accounts."
                            : "Sign in as a fan to access predictions, Ask Match and Fan Chat."}
                    </p>
                </section>
            )}
        </main>
    );
}
