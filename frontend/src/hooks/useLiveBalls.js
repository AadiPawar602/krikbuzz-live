import { useEffect, useRef, useState } from "react";
import { connectBallSocket } from "../services/ballSocket";

const API_URL = "http://localhost:8080/api";

export function useLiveBalls(matchCode) {
    const [balls, setBalls] = useState([]);
    const [connected, setConnected] = useState(false);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState(null);

    const lastSeqRef = useRef(0);
    const seenSeqRef = useRef(new Set());

    useEffect(() => {
        let cancelled = false;
        let disconnect = null;

        lastSeqRef.current = 0;
        seenSeqRef.current.clear();

        setBalls([]);
        setConnected(false);
        setLoading(true);
        setError(null);

        const initializeLiveFeed = async () => {
            try {
                // 1. Fetch all available matches.
                const matchesResponse = await fetch(`${API_URL}/matches`);

                if (!matchesResponse.ok) {
                    throw new Error("Failed to fetch matches");
                }

                const matches = await matchesResponse.json();

                // 2. Find the match using its matchCode.
                const match = matches.find(
                    (item) => item.matchCode === matchCode
                );

                if (!match) {
                    throw new Error(`Match not found: ${matchCode}`);
                }

                // 3. Fetch the recent balls.
                const ballsResponse = await fetch(
                    `${API_URL}/matches/${matchCode}/balls/recent`
                );

                if (!ballsResponse.ok) {
                    throw new Error("Failed to fetch recent balls");
                }

                const recentBalls = await ballsResponse.json();

                if (cancelled) return;

                // 4. Sort balls by increasing sequence.
                const orderedBalls = [...recentBalls].sort(
                    (a, b) => Number(a.seq) - Number(b.seq)
                );

                // 5. Remember already loaded sequence numbers.
                orderedBalls.forEach((ball) => {
                    seenSeqRef.current.add(Number(ball.seq));
                });

                // 6. Store the latest sequence number.
                lastSeqRef.current = orderedBalls.reduce(
                    (max, ball) => Math.max(max, Number(ball.seq)),
                    0
                );

                setBalls(orderedBalls);
                setLoading(false);

                // 7. Connect using the numeric database match ID.
                disconnect = connectBallSocket({
                    matchId: match.id,

                    lastReceivedSeq: () => lastSeqRef.current,

                    onBall: (ball) => {
                        const seq = Number(ball.seq);

                        if (!Number.isInteger(seq) || seq <= 0) return;

                        // Ignore duplicate messages.
                        if (seenSeqRef.current.has(seq)) return;

                        seenSeqRef.current.add(seq);

                        lastSeqRef.current = Math.max(
                            lastSeqRef.current,
                            seq
                        );

                        // Add the new ball and retain the latest 50.
                        setBalls((previousBalls) =>
                            [...previousBalls, ball]
                                .sort(
                                    (a, b) =>
                                        Number(a.seq) - Number(b.seq)
                                )
                                .slice(-50)
                        );
                    },

                    onConnected: () => {
                        setConnected(true);
                    },

                    onDisconnected: () => {
                        setConnected(false);
                    },

                    onError: (socketError) => {
                        console.error("WebSocket error:", socketError);
                        setConnected(false);
                    }
                });

            } catch (err) {
                console.error("Live feed initialization failed:", err);

                if (!cancelled) {
                    setError(err.message);
                    setLoading(false);
                }
            }
        };

        initializeLiveFeed();

        return () => {
            cancelled = true;
            disconnect?.();
            setConnected(false);
        };

    }, [matchCode]);

    return {
        balls,
        connected,
        loading,
        error
    };
}