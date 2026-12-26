
import { useState } from "react";
import { API_URL } from "../config/apiConfig";

const BUCKETS = ["0-5", "6-10", "11+"];

export default function PredictionPanel({
    token,
    scoreboard
}) {
    const [selectedBucket, setSelectedBucket] = useState("");
    const [submitting, setSubmitting] = useState(false);
    const [submittedPredictions, setSubmittedPredictions] = useState({});
    const [feedback, setFeedback] = useState(null);

    const matchCode = scoreboard.matchCode;
    const cycle = scoreboard.currentCycle;
    const innings = scoreboard.innings;
    const over = scoreboard.eligiblePredictionOver;

    const predictionsOpen =
        scoreboard.predictionsOpen === true &&
        over >= 1 &&
        over <= 20;

    const predictionKey =
        `${matchCode}-${cycle}-${innings}-${over}`;

    const submittedPrediction =
        submittedPredictions[predictionKey];

    const currentFeedback =
        feedback?.key === predictionKey ? feedback : null;

    const canSubmit =
        token &&
        predictionsOpen &&
        selectedBucket &&
        !submittedPrediction &&
        !submitting;

    async function submitPrediction(event) {
        event.preventDefault();

        if (!canSubmit) return;

        setSubmitting(true);
        setFeedback(null);

        try {
            const response = await fetch(
                `${API_URL}/matches/${encodeURIComponent(matchCode)}/predictions`,
                {
                    method: "POST",
                    headers: {
                        "Content-Type": "application/json",
                        Authorization: `Bearer ${token}`
                    },
                    body: JSON.stringify({
                        innings,
                        over,
                        bucket: selectedBucket
                    })
                }
            );

            const data = await response.json().catch(() => null);

            if (!response.ok) {
                if (response.status === 401 ||
                    response.status === 403) {
                    throw new Error(
                        "Please sign in as a fan to submit predictions."
                    );
                }

                if (response.status === 400) {
                    throw new Error(
                        data?.message ||
                        "Prediction rejected. You may have already predicted or the over may have started."
                    );
                }

                throw new Error(
                    data?.message ||
                    "Unable to submit prediction. Please try again."
                );
            }

            if (!data || data.id == null) {
                throw new Error(
                    "Unable to confirm the prediction response."
                );
            }

            const savedKey =
                `${data.matchCode}-${data.cycleNumber}-${data.innings}-${data.over}`;

            setSubmittedPredictions((previous) => ({
                ...previous,
                [savedKey]: data
            }));

            setFeedback({
                key: savedKey,
                type: "success",
                message: `Prediction submitted: ${data.bucket} runs for over ${data.over}.`
            });

            setSelectedBucket("");

        } catch (err) {
            setFeedback({
                key: predictionKey,
                type: "error",
                message: err.message
            });

        } finally {
            setSubmitting(false);
        }
    }

    return (
        <section
            aria-labelledby="prediction-heading"
            style={{
                border: "1px solid #888",
                borderRadius: "12px",
                padding: "16px",
                marginTop: "20px"
            }}
        >
            <h3 id="prediction-heading">
                Predict the Next Over
            </h3>

            <p>
                Correct prediction: 10 points.
                Adjacent bucket: 3 points.
            </p>

            {!token ? (
                <p>Sign in as a fan to make predictions.</p>
            ) : !predictionsOpen ? (
                <p role="status">
                    Predictions are currently closed.
                    Wait for the next innings.
                </p>
            ) : (
                <>
                    <p>
                        Innings {innings} | Over {over}
                    </p>

                    {submittedPrediction ? (
                        <p role="status">
                            Your prediction:{" "}
                            <strong>
                                {submittedPrediction.bucket} runs
                            </strong>
                            . Waiting for the over to finish.
                        </p>
                    ) : (
                        <form onSubmit={submitPrediction}>
                            <fieldset
                                disabled={submitting}
                                style={{
                                    border: "none",
                                    padding: 0,
                                    margin: 0
                                }}
                            >
                                <legend>
                                    How many runs will be scored?
                                </legend>

                                <div
                                    style={{
                                        display: "flex",
                                        flexWrap: "wrap",
                                        gap: "12px",
                                        margin: "12px 0"
                                    }}
                                >
                                    {BUCKETS.map((bucket) => (
                                        <label
                                            key={bucket}
                                            style={{
                                                display: "flex",
                                                alignItems: "center",
                                                gap: "6px",
                                                border: "1px solid #888",
                                                borderRadius: "8px",
                                                padding: "12px",
                                                cursor: "pointer"
                                            }}
                                        >
                                            <input
                                                type="radio"
                                                name="predictionBucket"
                                                value={bucket}
                                                checked={
                                                    selectedBucket === bucket
                                                }
                                                onChange={() =>
                                                    setSelectedBucket(bucket)
                                                }
                                                required
                                            />

                                            {bucket} runs
                                        </label>
                                    ))}
                                </div>

                                <button
                                    type="submit"
                                    disabled={!canSubmit}
                                    style={{
                                        width: "100%",
                                        padding: "12px",
                                        borderRadius: "8px",
                                        cursor: canSubmit
                                            ? "pointer"
                                            : "not-allowed"
                                    }}
                                >
                                    {submitting
                                        ? "Submitting..."
                                        : "Submit Prediction"}
                                </button>
                            </fieldset>
                        </form>
                    )}
                </>
            )}

            {currentFeedback && (
                <p
                    role={
                        currentFeedback.type === "error"
                            ? "alert"
                            : "status"
                    }
                    style={{
                        color: currentFeedback.type === "error"
                            ? "#ef4444"
                            : "#16a34a"
                    }}
                >
                    {currentFeedback.message}
                </p>
            )}

            <small>
                Predictions lock when the target over starts.
                Only one prediction per fan per over is allowed.
            </small>
        </section>
    );
}
