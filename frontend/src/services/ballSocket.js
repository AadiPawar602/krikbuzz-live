const WS_URL = "ws://localhost:8080/ws";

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
            `${WS_URL}?matchId=${encodeURIComponent(matchId)}` +
            `&since=${encodeURIComponent(since)}`;

        socket = new WebSocket(url);

        window.krikbuzzSocket = socket;

        socket.onopen = () => {
            if (stopped) return;
            onConnected?.();
            console.log("Native WebSocket connected:", url);
        };

        socket.onmessage = (event) => {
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
            onError?.(error);
        };

        socket.onclose = () => {
            if (stopped) return;

            onDisconnected?.();

            console.log("WebSocket disconnected. Reconnecting in 3 seconds...");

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