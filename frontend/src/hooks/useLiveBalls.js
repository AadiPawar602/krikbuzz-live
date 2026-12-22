
import { useEffect, useRef, useState } from "react";
import { connectBallSocket } from "../services/ballSocket";

export function useLiveBalls(matchCode) {
    const [balls, setBalls] = useState([]);
    const [connected, setConnected] = useState(false);

    const lastSeqRef = useRef(0);
    const seenSeqRef = useRef(new Set());

    useEffect(() => {
        let cancelled = false;
        let disconnect = null;

        lastSeqRef.current = 0;
        seenSeqRef.current.clear();

        setBalls([]);
        setConnected(false);

        const initializeLiveFeed = async () => {
            try {
                // Step 1: Fetch only the latest 12 deliveries.
                const response = await fetch(
                    `http://localhost:8080/api/matches/${matchCode}/balls/recent`
                );

                if (!response.ok) {
                    throw new Error("Failed to fetch recent deliveries");
                }

                const recentBalls = await response.json();

                if (cancelled) {
                    return;
                }

                // Step 2: Sort deliveries from oldest to newest.
                const orderedBalls = [...recentBalls].sort(
                    (a, b) => a.seq - b.seq
                );

                // Step 3: Remember already-loaded sequence numbers.
                orderedBalls.forEach((ball) => {
                    seenSeqRef.current.add(Number(ball.seq));
                });

                // Step 4: Set the latest sequence watermark.
                lastSeqRef.current = orderedBalls.reduce(
                    (maximum, ball) =>
                        Math.max(maximum, Number(ball.seq)),
                    0
                );

                setBalls(orderedBalls);

                console.log(
                    "Initial deliveries loaded:",
                    orderedBalls.length
                );

                console.log(
                    "Starting WebSocket from sequence:",
                    lastSeqRef.current
                );

                // Step 5: Connect after loading recent deliveries.
                disconnect = connectBallSocket({
                    matchCode,

                    lastReceivedSeq: () => lastSeqRef.current,

                    onBall: (ball) => {
                        const seq = Number(ball.seq);

                        if (!Number.isInteger(seq) || seq <= 0) {
                            return;
                        }

                        // Ignore duplicate live/replay deliveries.
                        if (seenSeqRef.current.has(seq)) {
                            return;
                        }

                        seenSeqRef.current.add(seq);

                        lastSeqRef.current = Math.max(
                            lastSeqRef.current,
                            seq
                        );

                        // Keep the latest 50 deliveries in memory.
                        setBalls((previous) =>
                            [...previous, ball]
                                .sort((a, b) => a.seq - b.seq)
                                .slice(-50)
                        );
                    },

                    onConnected: () => {
                        setConnected(true);
                    },

                    onDisconnected: () => setConnected(false),

                    onError: () => {
                        setConnected(false);
                    }
                });

            } catch (error) {
                console.error(
                    "Live feed initialization failed:",
                    error
                );
            }
        };

        initializeLiveFeed();

        return () => {
            cancelled = true;

            disconnect?.();

            setConnected(false);
        };
    }, [matchCode]);

    return { balls, connected };
}
