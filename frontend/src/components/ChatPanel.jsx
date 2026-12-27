import { useCallback, useEffect, useRef, useState } from "react";
import { API_BASE_URL, CHAT_WS_URL } from "../config/apiConfig";

const MATCH_ID = "demo";
const RECONNECT_DELAY_MS = 3000;

export default function ChatPanel({ token, user }) {
    const [messages, setMessages] = useState([]);
    const [text, setText] = useState("");
    const [loading, setLoading] = useState(true);
    const [sending, setSending] = useState(false);
    const [connected, setConnected] = useState(false);

    const [historyError, setHistoryError] = useState("");
    const [connectionError, setConnectionError] = useState("");
    const [sendError, setSendError] = useState("");

    const socketRef = useRef(null);
    const messageListRef = useRef(null);

    const addMessage = useCallback((message) => {
        if (!message || message.id == null) return;

        setMessages((previous) => {
            if (previous.some(
                (item) => item.id === message.id
            )) {
                return previous;
            }

            return [...previous, message].sort(
                (a, b) => Number(a.id) - Number(b.id)
            );
        });
    }, []);

    // Load persisted chat history.
    useEffect(() => {
        let active = true;

        const controller = new AbortController();

        async function loadHistory() {
            try {
                const response = await fetch(
                    `${API_BASE_URL}/api/matches/${MATCH_ID}/chat`,
                    {
                        headers: {
                            Authorization: `Bearer ${token}`
                        },
                        signal: controller.signal
                    }
                );

                if (!response.ok) {
                    throw new Error(
                        "Unable to load chat history."
                    );
                }

                const history = await response.json();

                if (!Array.isArray(history)) {
                    throw new Error(
                        "Invalid chat history response."
                    );
                }

                if (active) {
                    history.forEach(addMessage);
                    setHistoryError("");
                }

            } catch (err) {
                if (active && err.name !== "AbortError") {
                    setHistoryError(err.message);
                }

            } finally {
                if (active) {
                    setLoading(false);
                }
            }
        }

        loadHistory();

        return () => {
            active = false;
            controller.abort();
        };

    }, [token, addMessage]);

    // Connect and automatically reconnect to live chat.
    useEffect(() => {
        let active = true;
        let reconnectTimer = null;

        function connect() {
            if (!active) return;

            const socket = new WebSocket(
                `${CHAT_WS_URL}?matchId=${encodeURIComponent(MATCH_ID)}`
            );

            socketRef.current = socket;

            socket.onopen = () => {
                if (!active) return;

                setConnected(true);
                setConnectionError("");
            };

            socket.onmessage = (event) => {
                if (!active) return;

                try {
                    const payload = JSON.parse(event.data);

                    if (
                        payload.type === "chat" &&
                        payload.message
                    ) {
                        addMessage(payload.message);
                    }

                } catch {
                    setConnectionError(
                        "Received an invalid chat message."
                    );
                }
            };

            socket.onerror = () => {
                if (!active) return;

                setConnected(false);
                setConnectionError(
                    "Chat connection interrupted."
                );
            };

            socket.onclose = () => {
                if (socketRef.current === socket) {
                    socketRef.current = null;
                }

                if (!active) return;

                setConnected(false);

                reconnectTimer = setTimeout(
                    connect,
                    RECONNECT_DELAY_MS
                );
            };
        }

        connect();

        return () => {
            active = false;

            clearTimeout(reconnectTimer);

            const socket = socketRef.current;

            socketRef.current = null;

            if (socket) {
                socket.close();
            }
        };

    }, [addMessage]);

    // Scroll only inside the chat message container.
    useEffect(() => {
        const container = messageListRef.current;

        if (container) {
            container.scrollTop = container.scrollHeight;
        }
    }, [messages]);

    async function sendMessage(event) {
        event.preventDefault();

        const messageText = text.trim();

        if (!messageText || sending || !token) {
            return;
        }

        setSending(true);
        setSendError("");

        try {
            const response = await fetch(
                `${API_BASE_URL}/api/matches/${MATCH_ID}/chat`,
                {
                    method: "POST",
                    headers: {
                        "Content-Type": "application/json",
                        Authorization: `Bearer ${token}`
                    },
                    body: JSON.stringify({
                        text: messageText
                    })
                }
            );

            const data = await response.json()
                .catch(() => null);

            if (!response.ok) {
                if (response.status === 422) {
                    throw new Error(
                        data?.message ||
                        "Your message was rejected by AI moderation."
                    );
                }

                if (response.status === 429) {
                    throw new Error(
                        "Too many messages. Please wait a few seconds."
                    );
                }

                if (
                    response.status === 401 ||
                    response.status === 403
                ) {
                    throw new Error(
                        "Please sign in as a fan again."
                    );
                }

                throw new Error(
                    data?.message ||
                    "Unable to send message. Please try again."
                );
            }

            if (!data || data.id == null) {
                throw new Error(
                    "Unable to confirm the sent message."
                );
            }

            addMessage(data);
            setText("");

        } catch (err) {
            setSendError(err.message);

        } finally {
            setSending(false);
        }
    }

    function getInitials(name) {
        return (name || "Fan")
            .trim()
            .split(/\s+/)
            .slice(0, 2)
            .map((part) => part.charAt(0).toUpperCase())
            .join("");
    }

    function formatTime(value) {
        if (!value) return "";

        const date = new Date(value);

        if (Number.isNaN(date.getTime())) {
            return "";
        }

        return date.toLocaleTimeString([], {
            hour: "2-digit",
            minute: "2-digit"
        });
    }

    return (
        <section
            className="fan-chat-panel"
            aria-labelledby="fan-chat-heading"
        >
            <div className="fan-chat-header">
                <div>
                    <span className="fan-chat-eyebrow">
                        FAN COMMUNITY
                    </span>

                    <h2 id="fan-chat-heading">
                        Fan Chat
                    </h2>

                    <p>
                        Share the excitement with cricket fans.
                    </p>
                </div>

                <span
                    className="fan-chat-header-icon"
                    aria-hidden="true"
                >
                    💬
                </span>
            </div>

            <div className="fan-chat-toolbar">
                <div className="fan-chat-profile">
                    <span className="fan-chat-avatar">
                        {getInitials(user?.name)}
                    </span>

                    <div>
                        <small>Chatting as</small>

                        <strong>
                            {user?.name || "Fan"}
                        </strong>
                    </div>
                </div>

                <span
                    role="status"
                    className={
                        `fan-chat-status ${
                            connected
                                ? "is-connected"
                                : "is-disconnected"
                        }`
                    }
                >
                    <span
                        className="fan-chat-status-dot"
                        aria-hidden="true"
                    />

                    {connected
                        ? "Live"
                        : "Connecting"}
                </span>
            </div>

            {historyError && (
                <p
                    className="fan-chat-error"
                    role="alert"
                >
                    {historyError}
                </p>
            )}

            {connectionError && (
                <p
                    className="fan-chat-warning"
                    role="status"
                >
                    {connectionError}
                    {!connected &&
                        " Reconnecting automatically."}
                </p>
            )}

            <div
                ref={messageListRef}
                className="fan-chat-messages"
                role="log"
                aria-label="Live fan messages"
                aria-live="polite"
                aria-relevant="additions"
                tabIndex={0}
            >
                {loading && (
                    <p
                        className="fan-chat-empty"
                        role="status"
                    >
                        Loading chat history...
                    </p>
                )}

                {!loading && messages.length === 0 && (
                    <div className="fan-chat-empty">
                        <span aria-hidden="true">💬</span>

                        <strong>
                            Start the conversation
                        </strong>

                        <p>
                            Be the first to share your
                            thoughts about the match.
                        </p>
                    </div>
                )}

                {messages.map((message) => {
                    const isOwnMessage =
                        user?.id != null &&
                        message.userId != null &&
                        String(message.userId) ===
                        String(user.id);

                    return (
                        <article
                            key={message.id}
                            className={
                                `fan-chat-message ${
                                    isOwnMessage
                                        ? "is-own-message"
                                        : ""
                                }`
                            }
                        >
                            <span
                                className="fan-chat-avatar"
                                aria-hidden="true"
                            >
                                {getInitials(
                                    message.userName
                                )}
                            </span>

                            <div className="fan-chat-message-content">
                                <div className="fan-chat-message-meta">
                                    <strong>
                                        {isOwnMessage
                                            ? "You"
                                            : message.userName}
                                    </strong>

                                    <small>
                                        {formatTime(
                                            message.createdAt
                                        )}
                                    </small>
                                </div>

                                <div className="fan-chat-bubble">
                                    {message.text}
                                </div>
                            </div>
                        </article>
                    );
                })}
            </div>

            {sendError && (
                <p
                    className="fan-chat-error"
                    role="alert"
                >
                    {sendError}
                </p>
            )}

            <form
                className="fan-chat-form"
                onSubmit={sendMessage}
            >
                <label htmlFor="chat-message">
                    Your message
                </label>

                <div className="fan-chat-input-row">
                    <input
                        id="chat-message"
                        type="text"
                        value={text}
                        onChange={(event) =>
                            setText(event.target.value)
                        }
                        maxLength={1000}
                        placeholder="Share your thoughts..."
                        disabled={sending}
                        required
                    />

                    <button
                        type="submit"
                        disabled={
                            sending || !text.trim()
                        }
                        className="fan-chat-send-button"
                    >
                        {sending ? "Sending..." : "Send"}
                        {!sending && (
                            <span aria-hidden="true">
                                {" "}➤
                            </span>
                        )}
                    </button>
                </div>

                <div className="fan-chat-input-footer">
                    <span>
                        Keep it friendly. Enjoy the game.
                    </span>

                    <span>
                        {text.length}/1000
                    </span>
                </div>
            </form>

            <div className="fan-chat-safety">
                <span aria-hidden="true">🛡</span>

                <div>
                    <strong>AI-moderated community</strong>

                    <p>
                        Abusive messages are blocked.
                        Maximum 5 messages per 10 seconds.
                    </p>
                </div>
            </div>
        </section>
    );
}