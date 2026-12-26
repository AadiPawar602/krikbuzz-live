
import { BALL_WS_URL } from "../config/apiConfig";

export function connectBallSocket({
    matchId,
    lastReceivedSeq,
    onBall,
    onConnected,
    onDisconnected,
    onError
}) {
    let socket = null;
    let reconnectTimer = null;
    let stopped = false;

    function connect() {
        if (stopped) return;

        const since = lastReceivedSeq();

        const url =
            `${BALL_WS_URL}?matchId=${encodeURIComponent(matchId)}` +
            `&since=${encodeURIComponent(since)}`;

        socket = new WebSocket(url);

        if (import.meta.env.DEV) {
            window.krikbuzzSocket = socket;
        }

        socket.onopen = () => {
            if (stopped) return;
            onConnected?.();
            console.log("Native WebSocket connected:", url);
        };

        socket.onmessage = (event) => {
            if (stopped) return;

            try {
                const message = JSON.parse(event.data);

                if (message.type === "ball") {
                    onBall?.(message);
                }
            } catch (error) {
                console.error("Invalid WebSocket message:", error);
                onError?.(error);
            }
        };

        socket.onerror = (error) => {
            if (stopped) return;

            onError?.(error);
        };

        socket.onclose = () => {
            if (stopped) return;

            onDisconnected?.();

            console.log(
                "WebSocket disconnected. Reconnecting in 3 seconds..."
            );

            reconnectTimer = setTimeout(() => {
                connect();
            }, 3000);
        };
    }

    connect();

    return () => {
        stopped = true;

        if (reconnectTimer) {
            clearTimeout(reconnectTimer);
        }

        if (socket) {
            socket.close();
        }

        onDisconnected?.();
    };
}
