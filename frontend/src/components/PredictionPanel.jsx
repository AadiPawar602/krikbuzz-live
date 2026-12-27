import { useState } from "react";
import { API_URL } from "../config/apiConfig";

const BUCKETS = [
    {
        value: "0-5",
        label: "Low scoring"
    },
    {
        value: "6-10",
        label: "Moderate"
    },
    {
        value: "11+",
        label: "High scoring"
    }
];

export default function PredictionPanel({
    token,
    scoreboard
}) {
    const [selection, setSelection] = useState(null);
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

    const selectedBucket =
        selection?.key === predictionKey
            ? selection.bucket
            : "";

    const submittedPrediction =
        submittedPredictions[predictionKey];

    const currentFeedback =
        feedback?.key === predictionKey
            ? feedback
            : null;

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
                if (
                    response.status === 401 ||
                    response.status === 403
                ) {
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

            setSelection(null);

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
            className="prediction-card"
            aria-labelledby="prediction-heading"
        >
            <header className="prediction-header">
                <div>
                    <span className="prediction-eyebrow">
                        FAN CHALLENGE
                    </span>

                    <h3 id="prediction-heading">
                        Predict the Next Over
                    </h3>

                    <p>
                        Read the game. Make your call.
                    </p>
                </div>

                <span
                    className="prediction-icon"
                    aria-hidden="true"
                >
                    🎯
                </span>
            </header>

            <div className="prediction-rewards">
                <div>
                    <strong>+10</strong>
                    <span>Correct prediction</span>
                </div>

                <div>
                    <strong>+3</strong>
                    <span>Adjacent bucket</span>
                </div>
            </div>

            {!token ? (
                <div
                    className="prediction-state"
                    role="status"
                >
                    Sign in as a fan to make predictions.
                </div>
            ) : !predictionsOpen ? (
                <div
                    className="prediction-state"
                    role="status"
                >
                    <span aria-hidden="true">🔒</span>

                    <strong>Predictions closed</strong>

                    <p>
                        Wait for the next eligible over.
                    </p>
                </div>
            ) : (
                <>
                    <div className="prediction-target">
                        <div>
                            <span>YOUR TARGET</span>

                            <strong>Over {over}</strong>

                            <small>
                                Innings {innings}
                            </small>
                        </div>

                        <span
                            className={
                                submittedPrediction
                                    ? "prediction-status prediction-status-submitted"
                                    : "prediction-status prediction-status-open"
                            }
                        >
                            {submittedPrediction
                                ? "Submitted"
                                : "Open"}
                        </span>
                    </div>

                    {submittedPrediction ? (
                        <div
                            className="prediction-confirmation"
                            role="status"
                        >
                            <span aria-hidden="true">✓</span>

                            <strong>
                                Prediction locked in!
                            </strong>

                            <p>
                                You predicted{" "}
                                <strong>
                                    {submittedPrediction.bucket} runs
                                </strong>
                                .
                            </p>

                            <small>
                                Waiting for the over to finish.
                            </small>
                        </div>
                    ) : (
                        <form
                            className="prediction-form"
                            onSubmit={submitPrediction}
                        >
                            <fieldset disabled={submitting}>
                                <legend>
                                    How many runs will be scored?
                                </legend>

                                <div className="prediction-buckets">
                                    {BUCKETS.map((bucket) => (
                                        <label
                                            key={bucket.value}
                                            className={
                                                `prediction-bucket ${
                                                    selectedBucket === bucket.value
                                                        ? "prediction-bucket-selected"
                                                        : ""
                                                }`
                                            }
                                        >
                                            <input
                                                type="radio"
                                                name="predictionBucket"
                                                value={bucket.value}
                                                checked={
                                                    selectedBucket === bucket.value
                                                }
                                                onChange={() =>
                                                    setSelection({
                                                        key: predictionKey,
                                                        bucket: bucket.value
                                                    })
                                                }
                                                required
                                            />

                                            <strong>
                                                {bucket.value}
                                            </strong>

                                            <span>runs</span>

                                            <small>
                                                {bucket.label}
                                            </small>
                                        </label>
                                    ))}
                                </div>

                                <button
                                    className="prediction-submit"
                                    type="submit"
                                    disabled={!canSubmit}
                                >
                                    {submitting
                                        ? "Submitting..."
                                        : "Lock in Prediction"}
                                </button>
                            </fieldset>
                        </form>
                    )}
                </>
            )}

            {currentFeedback && (
                <div
                    className={
                        `prediction-feedback prediction-feedback-${currentFeedback.type}`
                    }
                    role={
                        currentFeedback.type === "error"
                            ? "alert"
                            : "status"
                    }
                >
                    {currentFeedback.message}
                </div>
            )}

            <footer className="prediction-footer">
                <span aria-hidden="true">🔒</span>

                <small>
                    Predictions lock when the target over starts.
                    One prediction per fan per over.
                </small>
            </footer>
        </section>
    );
}