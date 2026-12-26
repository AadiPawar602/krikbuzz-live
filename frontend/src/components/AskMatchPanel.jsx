
import { useState } from "react";
import { API_BASE_URL } from "../config/apiConfig";

const MATCH_ID = "demo";

const SUGGESTED_QUESTIONS = [
    "What is the current score?",
    "Who is the top scorer?",
    "How many wickets have fallen?",
    "What is the current run rate?"
];

export default function AskMatchPanel({ token }) {
    const [question, setQuestion] = useState("");
    const [answer, setAnswer] = useState("");
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState("");

    async function askQuestion(event) {
        event.preventDefault();

        const trimmedQuestion = question.trim();

        if (!trimmedQuestion || loading) {
            return;
        }

        setLoading(true);
        setError("");
        setAnswer("");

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

            const data = await response.json();

            if (!response.ok) {
                throw new Error(
                    data.message || "Unable to answer your question."
                );
            }

            setAnswer(data.answer || "No answer available.");

        } catch (err) {
            setError(err.message);
        } finally {
            setLoading(false);
        }
    }

    function selectQuestion(value) {
        setQuestion(value);
        setAnswer("");
        setError("");
    }

    return (
        <section
            aria-label="Ask the match"
            style={{
                border: "1px solid #ddd",
                borderRadius: "8px",
                padding: "16px",
                marginTop: "24px"
            }}
        >
            <h2>Ask the Match</h2>

            <p>
                Ask questions about the live match.
                Answers are based on available match data.
            </p>

            <div
                style={{
                    display: "flex",
                    flexWrap: "wrap",
                    gap: "8px",
                    marginBottom: "14px"
                }}
            >
                {SUGGESTED_QUESTIONS.map((item) => (
                    <button
                        key={item}
                        type="button"
                        onClick={() => selectQuestion(item)}
                        disabled={loading}
                    >
                        {item}
                    </button>
                ))}
            </div>

            <form onSubmit={askQuestion}>
                <label htmlFor="ask-match-question">
                    Your question
                </label>

                <div
                    style={{
                        display: "flex",
                        gap: "8px",
                        marginTop: "6px"
                    }}
                >
                    <input
                        id="ask-match-question"
                        type="text"
                        value={question}
                        onChange={(event) => {
                            setQuestion(event.target.value);
                            setAnswer("");
                            setError("");
                        }}
                        maxLength={500}
                        placeholder="e.g. What is the current run rate?"
                        required
                        style={{
                            flex: 1,
                            minWidth: 0,
                            padding: "10px"
                        }}
                    />

                    <button
                        type="submit"
                        disabled={loading || !question.trim()}
                    >
                        {loading ? "Thinking..." : "Ask"}
                    </button>
                </div>
            </form>

            {error && (
                <p role="alert" style={{ color: "red" }}>
                    {error}
                </p>
            )}

            {loading && (
                <p role="status">Checking live match data...</p>
            )}

            {answer && (
                <article
                    aria-live="polite"
                    style={{
                        marginTop: "16px",
                        padding: "12px",
                        borderRadius: "8px",
                        background: "#f3f4f6",
                        color: "#111"
                    }}
                >
                    <strong>Answer</strong>
                    <p>{answer}</p>
                </article>
            )}
        </section>
    );
}
