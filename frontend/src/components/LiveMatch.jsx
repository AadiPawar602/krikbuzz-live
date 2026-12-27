import { useCallback, useEffect, useRef, useState } from "react";
import { useLiveBalls } from "../hooks/useLiveBalls";
import { API_BASE_URL } from "../config/apiConfig";

import ChatPanel from "./ChatPanel";
import CommentaryPanel from "./CommentaryPanel";
import AskMatchPanel from "./AskMatchPanel";
import PredictionPanel from "./PredictionPanel";
import LeaderboardPanel from "./LeaderboardPanel";

import "./LiveMatch.css";

const MATCH_ID = "demo";

function getDeliveryClass(ball) {
    if (ball.wicket) return "delivery-wicket";
    if (!ball.legalDelivery || ball.extraRuns > 0) return "delivery-extra";
    if (ball.batterRuns === 6) return "delivery-six";
    if (ball.batterRuns === 4) return "delivery-four";
    if (ball.totalRuns === 0) return "delivery-dot";

    return "delivery-run";
}

function getDeliveryLabel(ball) {
    if (ball.wicket) return "W";
    if (!ball.legalDelivery) return `${ball.totalRuns}E`;
    if (ball.totalRuns === 0) return "•";

    return String(ball.totalRuns);
}

function getDeliveryDescription(ball) {
    const parts = [
        `Over ${ball.overNumber}, ball ${ball.ballNumber}`,
        ball.wicket
            ? `Wicket, ${ball.totalRuns} runs`
            : `${ball.totalRuns} ${ball.totalRuns === 1 ? "run" : "runs"}`
    ];

    if (ball.wicket && ball.wicketType) {
        parts.push(ball.wicketType);
    }

    if (ball.extraRuns > 0) {
        parts.push(`${ball.extraRuns} extras`);
    }

    if (!ball.legalDelivery) {
        parts.push("Illegal delivery");
    }

    return parts.join(", ");
}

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
            <main className="match-dashboard">
                <section className="match-state-card">
                    <h1>Unable to load match</h1>

                    <p role="alert">{scoreboardError}</p>

                    <button
                        type="button"
                        onClick={fetchScoreboard}
                    >
                        Retry connection
                    </button>
                </section>
            </main>
        );
    }

    if (!scoreboard) {
        return (
            <main className="match-dashboard">
                <section
                    className="match-state-card"
                    aria-busy="true"
                >
                    <div
                        className="match-loading-spinner"
                        aria-hidden="true"
                    />

                    <h1>Connecting to the match</h1>

                    <p role="status">
                        Loading live scoreboard...
                    </p>
                </section>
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

    const isLive = scoreboard.status === "LIVE";

    return (
        <main className="match-dashboard">

            <div className="match-page-heading">
                <div>
                    <p className="match-eyebrow">
                        MATCH CENTRE
                    </p>

                    <h1>{scoreboard.matchName}</h1>

                    <p className="match-subtitle">
                        T20 · Simulated cricket match
                    </p>
                </div>

                <span
                    className={
                        isLive
                            ? "match-status-badge match-status-live"
                            : "match-status-badge"
                    }
                >
                    <span
                        className="match-status-dot"
                        aria-hidden="true"
                    />

                    {scoreboard.status}
                </span>
            </div>

            <section
                className="match-score-card"
                aria-label="Live scoreboard"
            >
                <div className="match-score-top">

                    <div className="match-team-list">

                        <div
                            className={`match-team ${
                                scoreboard.innings === 1
                                    ? "match-team-active"
                                    : ""
                            }`}
                        >
                            <span
                                className="match-team-flag"
                                aria-hidden="true"
                            >
                                🇮🇳
                            </span>

                            <span>{scoreboard.team1}</span>

                            {scoreboard.innings === 1 && (
                                <span className="match-batting-label">
                                    BATTING
                                </span>
                            )}
                        </div>

                        <div
                            className={`match-team ${
                                scoreboard.innings === 2
                                    ? "match-team-active"
                                    : ""
                            }`}
                        >
                            <span
                                className="match-team-flag"
                                aria-hidden="true"
                            >
                                🇦🇺
                            </span>

                            <span>{scoreboard.team2}</span>

                            {scoreboard.innings === 2 && (
                                <span className="match-batting-label">
                                    BATTING
                                </span>
                            )}
                        </div>

                    </div>

                    <div className="match-score-display">

                        <p className="match-score-caption">
                            {battingTeam} batting
                        </p>

                        <div
                            className="match-score-value"
                            aria-label={`${scoreboard.runs} runs for ${scoreboard.wickets} wickets`}
                        >
                            {scoreboard.runs}
                            <span>/</span>
                            {scoreboard.wickets}
                        </div>

                        <p className="match-score-overs">
                            {scoreboard.overs} / 20 overs
                        </p>

                    </div>
                </div>

                <div className="match-stat-grid">

                    <div className="match-stat">
                        <span>Run rate</span>
                        <strong>
                            {Number(scoreboard.runRate).toFixed(2)}
                        </strong>
                    </div>

                    <div className="match-stat">
                        <span>Innings</span>
                        <strong>{scoreboard.innings}/2</strong>
                    </div>

                    <div className="match-stat">
                        <span>Legal balls</span>
                        <strong>
                            {scoreboard.legalBalls}/120
                        </strong>
                    </div>

                    <div className="match-stat">
                        <span>Match cycle</span>
                        <strong>{scoreboard.currentCycle}</strong>
                    </div>

                </div>

                <div className="match-score-footer">

                    <span
                        className={`match-connection ${
                            connected
                                ? "match-connection-online"
                                : "match-connection-offline"
                        }`}
                        role="status"
                    >
                        <span
                            className="match-status-dot"
                            aria-hidden="true"
                        />

                        {connected
                            ? "Live connection"
                            : "Disconnected"}
                    </span>

                    <span className="match-sequence">
                        Event #{scoreboard.latestSeq}
                    </span>

                </div>
            </section>

            {(!connected || error || scoreboardError) && (
                <div className="match-network-notice">

                    {!connected && (
                        <p role="status">
                            Live connection interrupted.
                            Displaying the last available score.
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

                    <button
                        type="button"
                        onClick={fetchScoreboard}
                    >
                        Refresh score
                    </button>

                </div>
            )}

            <section
                className="match-deliveries-card"
                aria-labelledby="recent-deliveries-title"
            >
                <div className="match-section-heading">
                    <h2 id="recent-deliveries-title">
                        Recent deliveries
                    </h2>

                    <span>Latest first</span>
                </div>

                {loading ? (
                    <p role="status">
                        Loading recent deliveries...
                    </p>
                ) : recentBalls.length === 0 ? (
                    <p>No deliveries available yet.</p>
                ) : (
                    <ul className="match-delivery-list">
                        {recentBalls.map((ball) => (
                            <li
                                key={ball.seq}
                                className="match-delivery-item"
                                title={getDeliveryDescription(ball)}
                                aria-label={getDeliveryDescription(ball)}
                            >
                                <span
                                    className={`match-delivery-circle ${getDeliveryClass(ball)}`}
                                    aria-hidden="true"
                                >
                                    {getDeliveryLabel(ball)}
                                </span>

                                <span className="match-delivery-number">
                                    {ball.overNumber}.{ball.ballNumber}
                                </span>
                            </li>
                        ))}
                    </ul>
                )}

                <div className="match-delivery-legend">
                    <span>W — Wicket</span>
                    <span>• — Dot ball</span>
                    <span>E — Illegal delivery</span>
                </div>
            </section>

            <div className="match-content-grid">

                <div className="match-primary-column">

                    <CommentaryPanel />

                    {isFan && (
                        <AskMatchPanel token={token} />
                    )}

                </div>

                <div className="match-secondary-column">

                    {isFan && (
                        <PredictionPanel
                            key={user.id ?? user.email ?? token}
                            token={token}
                            scoreboard={scoreboard}
                        />
                    )}

                    <LeaderboardPanel matchCode={MATCH_ID} />

                    {isFan ? (
                        <ChatPanel
                            token={token}
                            user={user}
                        />
                    ) : (
                        <section
                            className="match-fan-card"
                            aria-label="Fan features"
                        >
                            <p className="match-eyebrow">
                                JOIN THE ACTION
                            </p>

                            <h2>More than a scoreboard</h2>

                            <p>
                                {user?.role === "ADMIN"
                                    ? "Predictions, Ask Match and Fan Chat are available only to FAN accounts."
                                    : "Sign in as a fan to unlock interactive match features."}
                            </p>

                            <ul>
                                <li>Predict the next over</li>
                                <li>Climb the leaderboard</li>
                                <li>Ask AI about the match</li>
                                <li>Chat with cricket fans</li>
                            </ul>
                        </section>
                    )}

                </div>

            </div>
        </main>
    );
}
