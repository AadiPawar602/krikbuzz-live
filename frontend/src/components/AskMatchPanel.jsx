
import { useState } from "react";
import { API_BASE_URL } from "../config/apiConfig";

const MATCH_ID = "demo";

const SUGGESTED_QUESTIONS = [
    {
        label: "Current score",
        icon: "🏏",
        question: "What is the current score?"
    },
    {
        label: "Top scorer",
        icon: "🏆",
        question: "Who is the top scorer?"
    },
    {
        label: "Wickets",
        icon: "🎯",
        question: "How many wickets have fallen?"
    },
    {
        label: "Run rate",
        icon: "📊",
        question: "What is the current run rate?"
    }
];

export default function AskMatchPanel({ token }) {
    const [question, setQuestion] = useState("");
    const [answer, setAnswer] = useState("");
    const [answeredQuestion, setAnsweredQuestion] = useState("");
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState("");

    async function askQuestion(event) {
        event.preventDefault();

        const trimmedQuestion = question.trim();

        if (!token || !trimmedQuestion || loading) {
            return;
        }

        setLoading(true);
        setError("");
        setAnswer("");
        setAnsweredQuestion("");

        try {
            const response = await fetch(
                `${API_BASE_URL}/api/matches/${MATCH_ID}/ask`,
                {
                    method: "POST",
                    headers: {
                        "Content-Type": "application/json",
                        Authorization: `Bearer ${token}`
                    },
                    body: JSON.stringify({
                        question: trimmedQuestion
                    })
                }
            );

            const data = await response.json().catch(() => null);

            if (!response.ok) {
                if (
                    response.status === 401 ||
                    response.status === 403
                ) {
                    throw new Error(
                        "Please sign in as a fan to ask questions."
                    );
                }

                throw new Error(
                    data?.message ||
                    "Unable to answer your question. Please try again."
                );
            }

            if (
                typeof data?.answer !== "string" ||
                !data.answer.trim()
            ) {
                throw new Error(
                    "No answer was received. Please try again."
                );
            }

            setAnsweredQuestion(trimmedQuestion);
            setAnswer(data.answer);

        } catch (err) {
            setError(err.message);
        } finally {
            setLoading(false);
        }
    }

    function selectQuestion(value) {
        if (loading) return;

        setQuestion(value);
        setAnswer("");
        setAnsweredQuestion("");
        setError("");
    }

    return (
        <section
            className="ask-match-panel"
            aria-labelledby="ask-match-heading"
        >
            <div className="ask-panel-header">
                <div>
                    <p className="ask-eyebrow">
                        YOUR CRICKET ASSISTANT
                    </p>

                    <h2 id="ask-match-heading">
                        Ask the Match
                    </h2>

                    <p className="ask-subtitle">
                        Curious about the game? Ask AI.
                    </p>
                </div>

                <span
                    className="ask-ai-icon"
                    aria-hidden="true"
                >
                    ✦ AI
                </span>
            </div>

            <div className="ask-suggestions">
                <p className="ask-field-label">
                    Suggested questions
                </p>

                <div className="ask-suggestion-grid">
                    {SUGGESTED_QUESTIONS.map((item) => (
                        <button
                            key={item.question}
                            type="button"
                            className={`ask-suggestion ${
                                question === item.question
                                    ? "ask-suggestion-active"
                                    : ""
                            }`}
                            onClick={() =>
                                selectQuestion(item.question)
                            }
                            disabled={loading || !token}
                            aria-pressed={
                                question === item.question
                            }
                        >
                            <span aria-hidden="true">
                                {item.icon}
                            </span>

                            <span>{item.label}</span>
                        </button>
                    ))}
                </div>
            </div>

            <form
                className="ask-form"
                onSubmit={askQuestion}
                aria-busy={loading}
            >
                <label
                    htmlFor="ask-match-question"
                    className="ask-field-label"
                >
                    Your question
                </label>

                <div className="ask-input-row">
                    <input
                        id="ask-match-question"
                        className="ask-input"
                        type="text"
                        value={question}
                        onChange={(event) => {
                            setQuestion(event.target.value);
                            setAnswer("");
                            setAnsweredQuestion("");
                            setError("");
                        }}
                        maxLength={500}
                        placeholder="Ask about the live match..."
                        disabled={loading || !token}
                        required
                    />

                    <button
                        className="ask-submit-button"
                        type="submit"
                        disabled={
                            loading ||
                            !token ||
                            !question.trim()
                        }
                    >
                        {loading ? "Thinking..." : "Ask AI"}

                        {!loading && (
                            <span aria-hidden="true"> →</span>
                        )}
                    </button>
                </div>

                <div className="ask-character-count">
                    {question.length}/500
                </div>
            </form>

            {error && (
                <div
                    className="ask-error"
                    role="alert"
                >
                    {error}
                </div>
            )}

            {loading && (
                <div
                    className="ask-loading"
                    role="status"
                >
                    <span
                        className="ask-spinner"
                        aria-hidden="true"
                    />

                    <span>Checking live match data...</span>
                </div>
            )}

            {answer && (
                <article
                    className="ask-answer"
                    aria-live="polite"
                >
                    <div className="ask-answer-header">
                        <span
                            className="ask-answer-icon"
                            aria-hidden="true"
                        >
                            ✦
                        </span>

                        <strong>Match Assistant</strong>
                    </div>

                    <p className="ask-answer-question">
                        {answeredQuestion}
                    </p>

                    <p className="ask-answer-text">
                        {answer}
                    </p>

                    <div className="ask-answer-source">
                        Based on available match data
                    </div>
                </article>
            )}

            {!loading && !answer && !error && (
                <div className="ask-empty-state">
                    <span aria-hidden="true">💬</span>

                    <p>
                        Select a suggested question or ask
                        your own to get match insights.
                    </p>
                </div>
            )}

            <div className="ask-panel-footer">
                <span
                    className="ask-source-dot"
                    aria-hidden="true"
                />

                <span>
                    Answers use stored match data.
                    Unsupported questions may be declined.
                </span>
            </div>
        </section>
    );
}
