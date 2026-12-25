
import { useEffect, useState } from "react";

export default function CommentaryPanel() {
    const [commentaries, setCommentaries] = useState([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");

    useEffect(() => {
        let active = true;

        const fetchCommentary = async () => {
            try {
                const response = await fetch(
                    "http://localhost:8080/api/matches/1/commentary"
                );

                if (!response.ok) {
                    throw new Error("Unable to load AI commentary.");
                }

                const data = await response.json();
                const records = Array.isArray(data)
                    ? data
                    : data.value ?? [];

                if (active) {
                    setCommentaries(records);
                    setError("");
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
        };

        fetchCommentary();

        const intervalId = setInterval(fetchCommentary, 3000);

        return () => {
            active = false;
            clearInterval(intervalId);
        };
    }, []);

    return (
        <section aria-label="AI ball commentary">
            <h3>AI Live Commentary</h3>

            {loading && (
                <p role="status">Loading AI commentary...</p>
            )}

            {error && (
                <p role="alert">{error}</p>
            )}

            {!loading && !error && commentaries.length === 0 && (
                <p role="status">
                    AI commentary will appear after the next delivery.
                </p>
            )}

            <ol>
                {commentaries.map((item) => (
                    <li key={item.id}>
                        <strong>
                            {item.overNumber}.{item.ballNumber}
                        </strong>
                        {" — "}
                        {item.commentary}
                    </li>
                ))}
            </ol>
        </section>
    );
}
