import { Client } from "@stomp/stompjs";

const WS_URL = "ws://localhost:8080/ws";

export function connectBallSocket({
    matchCode,
    lastReceivedSeq,
    onBall,
    onConnected,
    onDisconnected,
    onError
}) {
    const client = new Client({
        brokerURL: WS_URL,

        reconnectDelay: 3000,

        debug: (message) => {
            console.log("[STOMP]", message);
        },

        onConnect: () => {
            console.log("WebSocket connected successfully!");

            // First subscribe to live updates.
            client.subscribe(
                `/topic/matches/${matchCode}/balls`,
                (message) => {
                    const ball = JSON.parse(message.body);

                    console.log("Live ball received:", ball.seq);

                    onBall(ball);
                }
            );

            // Then request any missed deliveries.
            client.subscribe(
                `/app/matches/${matchCode}/replay`,
                (message) => {
                    const missedBalls = JSON.parse(message.body);

                    console.log(
                        "WebSocket replay received:",
                        missedBalls.length
                    );

                    if (missedBalls.length > 0) {
                        console.log(
                            "Replay sequence range:",
                            missedBalls[0].seq,
                            "to",
                            missedBalls[missedBalls.length - 1].seq
                        );
                    }

                    missedBalls.forEach((ball) => {
                        onBall(ball);
                    });
                },
                {
                    since: String(lastReceivedSeq())
                }
            );

            onConnected?.();
        },

        onDisconnect: () => {
            console.log("WebSocket disconnected.");
            onDisconnected?.();
        },

        onStompError: (frame) => {
            console.error(
                "STOMP error:",
                frame.headers["message"]
            );

            onError?.(frame);
        },

        onWebSocketError: (error) => {
            console.error("WebSocket error:", error);

            onError?.(error);
        },

        onWebSocketClose: () => {
            console.log("WebSocket connection closed.");
            onDisconnected?.();
        }
    });

    window.krikbuzzSocket = client;
    client.activate();
    return () => {
        client.deactivate();
    };
}