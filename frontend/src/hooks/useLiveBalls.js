
import { useEffect, useRef, useState } from "react";
import { connectBallSocket } from "../services/ballSocket";
import { API_URL } from "../config/apiConfig";

export function useLiveBalls(matchCode, onBallReceived) {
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
                const matchesResponse = await fetch(`${API_URL}/matches`);

                if (!matchesResponse.ok) {
                    throw new Error("Failed to fetch matches");
                }

                const matches = await matchesResponse.json();

                const match = matches.find(
                    (item) => item.matchCode === matchCode
                );

                if (!match) {
                    throw new Error(`Match not found: ${matchCode}`);
                }

                const ballsResponse = await fetch(
                    `${API_URL}/matches/${matchCode}/balls/recent`
                );

                if (!ballsResponse.ok) {
                    throw new Error("Failed to fetch recent balls");
                }

                const recentBalls = await ballsResponse.json();

                if (cancelled) return;

                const orderedBalls = [...recentBalls].sort(
                    (a, b) => Number(a.seq) - Number(b.seq)
                );

                orderedBalls.forEach((ball) => {
                    seenSeqRef.current.add(Number(ball.seq));
                });

                lastSeqRef.current = orderedBalls.reduce(
                    (max, ball) => Math.max(max, Number(ball.seq)),
                    0
                );

                setBalls(orderedBalls);
                setLoading(false);

                disconnect = connectBallSocket({
                    matchId: matchCode,

                    lastReceivedSeq: () => lastSeqRef.current,

                    onBall: (ball) => {
                        const seq = Number(ball.seq);

                        if (!Number.isInteger(seq) || seq <= 0) return;

                        if (seenSeqRef.current.has(seq)) return;

                        seenSeqRef.current.add(seq);

                        lastSeqRef.current = Math.max(
                            lastSeqRef.current,
                            seq
                        );

                        setBalls((previousBalls) =>
                            [...previousBalls, ball]
                                .sort(
                                    (a, b) =>
                                        Number(a.seq) - Number(b.seq)
                                )
                                .slice(-50)
                        );

                        // Notify the scoreboard when a new ball arrives.
                        onBallReceived?.(ball);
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

    }, [matchCode, onBallReceived]);

    return {
        balls,
        connected,
        loading,
        error
    };
}
