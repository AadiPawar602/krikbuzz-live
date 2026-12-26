
import { useCallback, useEffect, useRef, useState } from "react";
import { API_BASE_URL, CHAT_WS_URL } from "../config/apiConfig";

const MATCH_ID = "demo";

export default function ChatPanel({ token, user }) {
    const [messages, setMessages] = useState([]);
    const [text, setText] = useState("");
    const [loading, setLoading] = useState(true);
    const [sending, setSending] = useState(false);
    const [error, setError] = useState("");

    const socketRef = useRef(null);
    const lastMessageIdRef = useRef(0);
    const messagesEndRef = useRef(null);

    const addMessage = useCallback((message) => {
        setMessages((previous) => {
            if (previous.some((item) => item.id === message.id)) {
                return previous;
            }

            lastMessageIdRef.current = Math.max(
                lastMessageIdRef.current,
                message.id
            );

            return [...previous, message];
        });
    }, []);

    // Load persisted chat history.
    useEffect(() => {
        let active = true;

        async function loadHistory() {
            try {
                const response = await fetch(
                    `${API_BASE_URL}/api/matches/${MATCH_ID}/chat`,
                    {
                        headers: {
                            Authorization: `Bearer ${token}`
                        }
                    }
                );

                if (!response.ok) {
                    throw new Error("Unable to load chat history.");
                }

                const history = await response.json();

                if (active) {
                    history.forEach(addMessage);
                }
            } catch (err) {
                if (active) {
                    setError(err.message);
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
        };
    }, [token, addMessage]);

    // Connect to live chat updates.
    useEffect(() => {
        const socket = new WebSocket(
            `${CHAT_WS_URL}?matchId=${encodeURIComponent(MATCH_ID)}`
        );

        socketRef.current = socket;

        socket.onopen = () => {
            setError("");
        };

        socket.onmessage = (event) => {
            try {
                const payload = JSON.parse(event.data);

                if (payload.type === "chat" && payload.message) {
                    setError("");
                    addMessage(payload.message);
                }
            } catch {
                setError("Received an invalid chat message.");
            }
        };

        socket.onerror = () => {
            setError("Chat connection error.");
        };

        socket.onclose = () => {
            if (socketRef.current === socket) {
                socketRef.current = null;
            }
        };

        return () => {
            socket.close();

            if (socketRef.current === socket) {
                socketRef.current = null;
            }
        };
    }, [addMessage]);

    // Scroll to the newest message.
    useEffect(() => {
        messagesEndRef.current?.scrollIntoView({
            behavior: "smooth"
        });
    }, [messages]);

    async function sendMessage(event) {
        event.preventDefault();

        const messageText = text.trim();

        if (!messageText || sending) {
            return;
        }

        setSending(true);
        setError("");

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

            const data = await response.json();

            if (!response.ok) {
                throw new Error(
                    data.message ||
                    (response.status === 422
                        ? "Message rejected by moderation."
                        : "Unable to send message.")
                );
            }

            addMessage(data);
            setText("");

        } catch (err) {
            setError(err.message);
        } finally {
            setSending(false);
        }
    }

    return (
        <section
            aria-label="Fan chat"
            style={{
                border: "1px solid #ddd",
                borderRadius: "8px",
                padding: "16px",
                marginTop: "24px"
            }}
        >
            <h2>Fan Chat</h2>

            <p>
                Chatting as <strong>{user.name}</strong>
            </p>

            <div
                aria-live="polite"
                aria-relevant="additions"
                style={{
                    height: "280px",
                    overflowY: "auto",
                    border: "1px solid #eee",
                    padding: "12px",
                    marginBottom: "12px"
                }}
            >
                {loading && (
                    <p role="status">Loading chat history...</p>
                )}

                {!loading && messages.length === 0 && (
                    <p>No messages yet. Start the conversation!</p>
                )}

                {messages.map((message) => (
                    <article
                        key={message.id}
                        style={{ marginBottom: "12px" }}
                    >
                        <strong>{message.userName}</strong>
                        <p style={{ margin: "4px 0" }}>
                            {message.text}
                        </p>
                        <small>
                            {new Date(message.createdAt).toLocaleTimeString()}
                        </small>
                    </article>
                ))}

                <div ref={messagesEndRef} />
            </div>

            {error && (
                <p role="alert" style={{ color: "red" }}>
                    {error}
                </p>
            )}

            <form onSubmit={sendMessage}>
                <label htmlFor="chat-message">
                    Your message
                </label>

                <div style={{ display: "flex", gap: "8px" }}>
                    <input
                        id="chat-message"
                        type="text"
                        value={text}
                        onChange={(event) => setText(event.target.value)}
                        maxLength={1000}
                        placeholder="Write a message..."
                        required
                        style={{
                            flex: 1,
                            minWidth: 0,
                            padding: "10px"
                        }}
                    />

                    <button
                        type="submit"
                        disabled={sending || !text.trim()}
                    >
                        {sending ? "Sending..." : "Send"}
                    </button>
                </div>
            </form>
        </section>
    );
}
