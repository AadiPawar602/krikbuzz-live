
import { useState } from "react";
import { API_BASE_URL } from "../config/apiConfig";

export default function AuthPanel({ onAuthenticated }) {
    const [mode, setMode] = useState("login");
    const [name, setName] = useState("");
    const [email, setEmail] = useState("");
    const [password, setPassword] = useState("");

    const [loading, setLoading] = useState(false);
    const [error, setError] = useState("");

    async function handleSubmit(event) {
        event.preventDefault();

        setLoading(true);
        setError("");

        const endpoint =
            mode === "signup"
                ? "/api/auth/signup"
                : "/api/auth/login";

        const payload =
            mode === "signup"
                ? { name, email, password }
                : { email, password };

        try {
            const response = await fetch(
                `${API_BASE_URL}${endpoint}`,
                {
                    method: "POST",
                    headers: {
                        "Content-Type": "application/json"
                    },
                    body: JSON.stringify(payload)
                }
            );

            const data = await response.json();

            if (!response.ok) {
                throw new Error(
                    data.message || "Authentication failed."
                );
            }

            if (!data.token || !data.user) {
                throw new Error(
                    "Invalid authentication response."
                );
            }

            onAuthenticated(data);

        } catch (err) {
            setError(err.message);
        } finally {
            setLoading(false);
        }
    }

    function switchMode() {
        setMode((previous) =>
            previous === "login" ? "signup" : "login"
        );
        setError("");
        setPassword("");
    }

    return (
        <main
            style={{
                maxWidth: "420px",
                margin: "60px auto",
                padding: "24px",
                fontFamily: "Arial, sans-serif"
            }}
        >
            <h1>Krikbuzz Live</h1>

            <h2>
                {mode === "login"
                    ? "Fan Login"
                    : "Create Fan Account"}
            </h2>

            <form onSubmit={handleSubmit}>
                {mode === "signup" && (
                    <div style={{ marginBottom: "16px" }}>
                        <label htmlFor="name">
                            Name
                        </label>

                        <input
                            id="name"
                            type="text"
                            value={name}
                            onChange={(event) =>
                                setName(event.target.value)
                            }
                            maxLength={100}
                            required
                            autoComplete="name"
                            style={inputStyle}
                        />
                    </div>
                )}

                <div style={{ marginBottom: "16px" }}>
                    <label htmlFor="email">
                        Email
                    </label>

                    <input
                        id="email"
                        type="email"
                        value={email}
                        onChange={(event) =>
                            setEmail(event.target.value)
                        }
                        maxLength={150}
                        required
                        autoComplete="email"
                        style={inputStyle}
                    />
                </div>

                <div style={{ marginBottom: "16px" }}>
                    <label htmlFor="password">
                        Password
                    </label>

                    <input
                        id="password"
                        type="password"
                        value={password}
                        onChange={(event) =>
                            setPassword(event.target.value)
                        }
                        minLength={mode === "signup" ? 8 : undefined}
                        maxLength={72}
                        required
                        autoComplete={
                            mode === "signup"
                                ? "new-password"
                                : "current-password"
                        }
                        style={inputStyle}
                    />
                </div>

                {error && (
                    <p role="alert" style={{ color: "red" }}>
                        {error}
                    </p>
                )}

                <button
                    type="submit"
                    disabled={loading}
                    style={{
                        width: "100%",
                        padding: "12px",
                        cursor: loading ? "wait" : "pointer"
                    }}
                >
                    {loading
                        ? "Please wait..."
                        : mode === "login"
                            ? "Login"
                            : "Sign Up"}
                </button>
            </form>

            <p>
                {mode === "login"
                    ? "Don't have an account?"
                    : "Already have an account?"}
                {" "}
                <button
                    type="button"
                    onClick={switchMode}
                >
                    {mode === "login" ? "Sign Up" : "Login"}
                </button>
            </p>
        </main>
    );
}

const inputStyle = {
    display: "block",
    width: "100%",
    boxSizing: "border-box",
    padding: "10px",
    marginTop: "6px"
};
