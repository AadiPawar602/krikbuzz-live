import { useEffect, useState } from "react";
import { API_URL } from "../config/apiConfig";

const REFRESH_INTERVAL_MS = 3000;

export default function LeaderboardPanel({
    matchCode = "demo"
}) {
    const [leaderboard, setLeaderboard] = useState([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState(null);

    useEffect(() => {
        let cancelled = false;
        let inFlight = false;

        const controller = new AbortController();

        setLeaderboard([]);
        setLoading(true);
        setError(null);

        async function fetchLeaderboard() {
            if (cancelled || inFlight) return;

            inFlight = true;

            try {
                const response = await fetch(
                    `${API_URL}/matches/${encodeURIComponent(matchCode)}/leaderboard`,
                    {
                        signal: controller.signal
                    }
                );

                if (!response.ok) {
                    throw new Error(
                        "Failed to fetch leaderboard"
                    );
                }

                const data = await response.json();

                if (!Array.isArray(data)) {
                    throw new Error(
                        "Invalid leaderboard response"
                    );
                }

                if (cancelled) return;

                const sortedLeaderboard = [...data].sort(
                    (a, b) =>
                        a.rank - b.rank ||
                        b.totalPoints - a.totalPoints
                );

                setLeaderboard(sortedLeaderboard);
                setError(null);

            } catch (err) {
                if (!cancelled && err.name !== "AbortError") {
                    setError(err.message);
                }

            } finally {
                inFlight = false;

                if (!cancelled) {
                    setLoading(false);
                }
            }
        }

        fetchLeaderboard();

        const intervalId = setInterval(
            fetchLeaderboard,
            REFRESH_INTERVAL_MS
        );

        return () => {
            cancelled = true;
            clearInterval(intervalId);
            controller.abort();
        };

    }, [matchCode]);

    function getInitials(name) {
        return (name || "Fan")
            .trim()
            .split(/\s+/)
            .filter(Boolean)
            .slice(0, 2)
            .map((part) => part[0].toUpperCase())
            .join("") || "F";
    }

    function getRankClass(rank) {
        switch (Number(rank)) {
            case 1:
                return "rank-gold";
            case 2:
                return "rank-silver";
            case 3:
                return "rank-bronze";
            default:
                return "rank-standard";
        }
    }

    function getAccuracy(fan) {
        const total = Number(fan.totalPredictions);
        const correct = Number(fan.correctPredictions);

        return total > 0
            ? Math.round((correct / total) * 100)
            : 0;
    }

    return (
        <section
            className="leaderboard-card"
            aria-labelledby="leaderboard-heading"
        >
            <header className="leaderboard-header">
                <div>
                    <span className="leaderboard-eyebrow">
                        FAN COMPETITION
                    </span>

                    <h3 id="leaderboard-heading">
                        Live Leaderboard
                    </h3>

                    <p>
                        Predict. Earn points. Climb the ranks.
                    </p>
                </div>

                <span
                    className="leaderboard-trophy"
                    aria-hidden="true"
                >
                    🏆
                </span>
            </header>

            <div className="leaderboard-meta">
                <span>
                    {leaderboard.length}{" "}
                    {leaderboard.length === 1
                        ? "participant"
                        : "participants"}
                </span>

                <span className="leaderboard-refresh">
                    <span
                        className="leaderboard-live-dot"
                        aria-hidden="true"
                    />
                    {error ? "Retrying" : "Auto-refresh"}
                </span>
            </div>

            {loading && (
                <div
                    className="leaderboard-state"
                    role="status"
                >
                    Loading leaderboard...
                </div>
            )}

            {error && (
                <div
                    className="leaderboard-error"
                    role="alert"
                >
                    {error}. Retrying automatically.

                    {leaderboard.length > 0 &&
                        " Showing last available results."}
                </div>
            )}

            {!loading &&
                !error &&
                leaderboard.length === 0 && (
                    <div
                        className="leaderboard-state"
                        role="status"
                    >
                        <span aria-hidden="true">🏆</span>

                        <strong>No predictions yet</strong>

                        <p>
                            Make your first prediction and
                            start earning points.
                        </p>
                    </div>
                )}

            {leaderboard.length > 0 && (
                <div
                    className="leaderboard-table-wrapper"
                    tabIndex={0}
                    role="region"
                    aria-label="Leaderboard rankings"
                >
                    <table
                        className="leaderboard-table"
                        aria-label="Fan prediction leaderboard"
                    >
                        <thead>
                            <tr>
                                <th scope="col">Rank</th>
                                <th scope="col">Fan</th>
                                <th scope="col">Correct</th>
                                <th scope="col">Points</th>
                            </tr>
                        </thead>

                        <tbody>
                            {leaderboard.map((fan) => (
                                <tr
                                    key={fan.userId}
                                    className={
                                        Number(fan.rank) === 1
                                            ? "leaderboard-first"
                                            : ""
                                    }
                                >
                                    <td>
                                        <span
                                            className={
                                                `leaderboard-rank ${getRankClass(fan.rank)}`
                                            }
                                            aria-label={`Rank ${fan.rank}`}
                                        >
                                            {fan.rank}
                                        </span>
                                    </td>

                                    <td>
                                        <div className="leaderboard-fan">
                                            <span
                                                className="leaderboard-avatar"
                                                aria-hidden="true"
                                            >
                                                {getInitials(fan.name)}
                                            </span>

                                            <span className="leaderboard-name">
                                                {fan.name}
                                            </span>
                                        </div>
                                    </td>

                                    <td>
                                        <div className="leaderboard-accuracy">
                                            <strong>
                                                {fan.correctPredictions}/
                                                {fan.totalPredictions}
                                            </strong>

                                            <small>
                                                {getAccuracy(fan)}%
                                            </small>
                                        </div>
                                    </td>

                                    <td>
                                        <span className="leaderboard-points">
                                            {fan.totalPoints}
                                        </span>
                                    </td>
                                </tr>
                            ))}
                        </tbody>
                    </table>
                </div>
            )}

            <footer className="leaderboard-footer">
                <span>
                    <strong>+10</strong> Correct prediction
                </span>

                <span>
                    <strong>+3</strong> Adjacent bucket
                </span>
            </footer>
        </section>
    );
}