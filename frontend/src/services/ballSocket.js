
import { BALL_WS_URL } from "../config/apiConfig";

const RECONNECT_DELAY_MS = 3000;
const STALE_TIMEOUT_MS = 15000;
const WATCHDOG_INTERVAL_MS = 2000;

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
    let watchdogTimer = null;
    let stopped = false;
    let lastActivityAt = 0;

    function clearReconnectTimer() {
        if (reconnectTimer !== null) {
            clearTimeout(reconnectTimer);
            reconnectTimer = null;
        }
    }

    function clearWatchdog() {
        if (watchdogTimer !== null) {
            clearInterval(watchdogTimer);
            watchdogTimer = null;
        }
    }

    function isCurrentSocket(candidate) {
        return !stopped && socket === candidate;
    }

    function closeCurrentSocket() {
        clearWatchdog();

        const currentSocket = socket;

        socket = null;

        if (!currentSocket) return;

        currentSocket.onopen = null;
        currentSocket.onmessage = null;
        currentSocket.onerror = null;
        currentSocket.onclose = null;

        if (
            currentSocket.readyState === WebSocket.OPEN ||
            currentSocket.readyState === WebSocket.CONNECTING
        ) {
            currentSocket.close();
        }
    }

    function scheduleReconnect() {
        if (
            stopped ||
            !navigator.onLine ||
            reconnectTimer !== null
        ) {
            return;
        }

        reconnectTimer = setTimeout(() => {
            reconnectTimer = null;
            connect();
        }, RECONNECT_DELAY_MS);
    }

    function startWatchdog(candidate) {
        clearWatchdog();

        watchdogTimer = setInterval(() => {
            if (!isCurrentSocket(candidate)) return;

            const inactiveFor =
                performance.now() - lastActivityAt;

            if (inactiveFor >= STALE_TIMEOUT_MS) {
                console.warn(
                    "WebSocket inactive. Reconnecting..."
                );

                closeCurrentSocket();
                onDisconnected?.();
                scheduleReconnect();
            }
        }, WATCHDOG_INTERVAL_MS);
    }

    function connect() {
        if (stopped || !navigator.onLine) {
            return;
        }

        if (
            socket &&
            (
                socket.readyState === WebSocket.OPEN ||
                socket.readyState === WebSocket.CONNECTING
            )
        ) {
            return;
        }

        clearReconnectTimer();
        closeCurrentSocket();

        const since = lastReceivedSeq();

        const url =
            `${BALL_WS_URL}?matchId=${encodeURIComponent(matchId)}` +
            `&since=${encodeURIComponent(since)}`;

        let candidate;

        try {
            candidate = new WebSocket(url);
        } catch (error) {
            onError?.(error);
            onDisconnected?.();
            scheduleReconnect();
            return;
        }

        socket = candidate;

        lastActivityAt = performance.now();

        if (import.meta.env.DEV) {
            window.krikbuzzSocket = candidate;
        }

        candidate.onopen = () => {
            if (!isCurrentSocket(candidate)) return;

            lastActivityAt = performance.now();

            onConnected?.();

            console.log(
                "Native WebSocket connected:",
                url
            );
        };

        candidate.onmessage = (event) => {
            if (!isCurrentSocket(candidate)) return;

            try {
                const message = JSON.parse(event.data);

                if (message.type === "ball") {
                    lastActivityAt = performance.now();

                    onBall?.(message);
                }
            } catch (error) {
                console.error(
                    "Invalid WebSocket message:",
                    error
                );

                onError?.(error);
            }
        };

        candidate.onerror = (error) => {
            if (!isCurrentSocket(candidate)) return;

            onError?.(error);

            closeCurrentSocket();
            onDisconnected?.();
            scheduleReconnect();
        };

        candidate.onclose = () => {
            if (!isCurrentSocket(candidate)) return;

            closeCurrentSocket();

            onDisconnected?.();

            console.log(
                "WebSocket disconnected. Reconnecting in 3 seconds..."
            );

            scheduleReconnect();
        };

        startWatchdog(candidate);
    }

    function handleOffline() {
        if (stopped) return;

        console.log("Browser network offline");

        clearReconnectTimer();
        closeCurrentSocket();

        onDisconnected?.();
    }

    function handleOnline() {
        if (stopped) return;

        console.log("Browser network restored");

        clearReconnectTimer();
        closeCurrentSocket();

        onDisconnected?.();

        connect();
    }

    window.addEventListener("offline", handleOffline);
    window.addEventListener("online", handleOnline);

    if (navigator.onLine) {
        connect();
    } else {
        onDisconnected?.();
    }

    return () => {
        stopped = true;

        window.removeEventListener(
            "offline",
            handleOffline
        );

        window.removeEventListener(
            "online",
            handleOnline
        );

        clearReconnectTimer();
        closeCurrentSocket();

        if (import.meta.env.DEV) {
            delete window.krikbuzzSocket;
        }

        onDisconnected?.();
    };
}
