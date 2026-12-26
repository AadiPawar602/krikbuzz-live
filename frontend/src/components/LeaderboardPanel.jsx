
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

    function getRankLabel(rank) {
        switch (rank) {
            case 1:
                return "\u{1F947} 1";
            case 2:
                return "\u{1F948} 2";
            case 3:
                return "\u{1F949} 3";
            default:
                return rank;
        }
    }

    const cellStyle = {
        padding: "12px 8px",
        textAlign: "left",
        borderBottom: "1px solid #888"
    };

    return (
        <section
            aria-labelledby="leaderboard-heading"
            style={{
                border: "1px solid #888",
                borderRadius: "12px",
                padding: "16px",
                marginTop: "20px"
            }}
        >
            <h3 id="leaderboard-heading">
                {"\u{1F3C6}"} Live Leaderboard
            </h3>

            <small>
                Automatically refreshes every 3 seconds.
            </small>

            {loading && (
                <p role="status">
                    Loading leaderboard...
                </p>
            )}

            {error && (
                <p
                    role="alert"
                    style={{ color: "#ef4444" }}
                >
                    {error}. Retrying automatically.
                    {leaderboard.length > 0 &&
                        " Showing last available results."}
                </p>
            )}

            {!loading &&
                !error &&
                leaderboard.length === 0 && (
                    <p role="status">
                        No predictions yet.
                        Be the first to join the leaderboard!
                    </p>
                )}

            {leaderboard.length > 0 && (
                <div
                    tabIndex={0}
                    role="region"
                    aria-label="Leaderboard rankings"
                    style={{
                        overflowX: "auto",
                        marginTop: "12px"
                    }}
                >
                    <table
                        aria-label="Fan prediction leaderboard"
                        style={{
                            width: "100%",
                            borderCollapse: "collapse"
                        }}
                    >
                        <thead>
                            <tr>
                                <th scope="col" style={cellStyle}>
                                    Rank
                                </th>

                                <th scope="col" style={cellStyle}>
                                    Fan
                                </th>

                                <th scope="col" style={cellStyle}>
                                    Correct
                                </th>

                                <th scope="col" style={cellStyle}>
                                    Points
                                </th>
                            </tr>
                        </thead>

                        <tbody>
                            {leaderboard.map((fan) => (
                                <tr key={fan.userId}>
                                    <td style={cellStyle}>
                                        {getRankLabel(fan.rank)}
                                    </td>

                                    <td style={cellStyle}>
                                        {fan.name}
                                    </td>

                                    <td style={cellStyle}>
                                        {fan.correctPredictions}/
                                        {fan.totalPredictions}
                                    </td>

                                    <td style={cellStyle}>
                                        <strong>
                                            {fan.totalPoints}
                                        </strong>
                                    </td>
                                </tr>
                            ))}
                        </tbody>
                    </table>
                </div>
            )}
        </section>
    );
}
