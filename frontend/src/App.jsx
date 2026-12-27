
import { useState } from "react";
import LiveMatch from "./components/LiveMatch";
import AuthPanel from "./components/AuthPanel";
import "./App.css";

const AUTH_STORAGE_KEY = "krikbuzz_auth";

function readStoredAuth() {
    try {
        const stored = sessionStorage.getItem(
            AUTH_STORAGE_KEY
        );

        if (!stored) return null;

        const data = JSON.parse(stored);

        if (
            !data?.token ||
            !data?.user ||
            !["FAN", "ADMIN"].includes(data.user.role)
        ) {
            return null;
        }

        return data;

    } catch {
        return null;
    }
}

function App() {
    const [auth, setAuth] = useState(readStoredAuth);
    const [showAuth, setShowAuth] = useState(false);

    function handleAuthenticated(data) {
        if (
            !data?.token ||
            !data?.user ||
            !["FAN", "ADMIN"].includes(data.user.role)
        ) {
            alert("Invalid authentication response.");
            return;
        }

        try {
            sessionStorage.setItem(
                AUTH_STORAGE_KEY,
                JSON.stringify(data)
            );
        } catch (error) {
            console.warn(
                "Unable to persist session:",
                error
            );
        }

        setAuth(data);
        setShowAuth(false);
    }

    function handleLogout() {
        try {
            sessionStorage.removeItem(
                AUTH_STORAGE_KEY
            );
        } catch (error) {
            console.warn(
                "Unable to clear stored session:",
                error
            );
        }

        setAuth(null);
        setShowAuth(false);
    }

    const userInitial =
        auth?.user?.name?.trim()?.charAt(0)?.toUpperCase() || "U";

    return (
        <div className="app-shell">

            <header className="app-header">
                <div className="header-inner">

                    <div className="app-brand">
                        <div
                            className="brand-icon"
                            aria-hidden="true"
                        >
                            🏏
                        </div>

                        <div className="brand-copy">
                            <strong className="brand-name">
                                Krikbuzz Live
                            </strong>

                            <span className="brand-tagline">
                                Cricket. Live. Connected.
                            </span>
                        </div>
                    </div>

                    <div className="header-actions">
                        {auth ? (
                            <>
                                <div className="user-profile">

                                    <div
                                        className="user-avatar"
                                        aria-hidden="true"
                                    >
                                        {userInitial}
                                    </div>

                                    <div className="user-details">
                                        <span
                                            className="user-name"
                                            title={auth.user.name}
                                        >
                                            {auth.user.name}
                                        </span>

                                        <span className="user-role">
                                            {auth.user.role}
                                        </span>
                                    </div>

                                </div>

                                <button
                                    type="button"
                                    className="secondary-button"
                                    onClick={handleLogout}
                                >
                                    Logout
                                </button>
                            </>
                        ) : (
                            <button
                                type="button"
                                className="primary-button"
                                onClick={() =>
                                    setShowAuth(
                                        (previous) => !previous
                                    )
                                }
                                aria-expanded={showAuth}
                                aria-controls={
                                    showAuth
                                        ? "account-authentication"
                                        : undefined
                                }
                            >
                                {showAuth
                                    ? "Close Login"
                                    : "Login / Sign Up"}
                            </button>
                        )}
                    </div>

                </div>
            </header>

            {!auth && showAuth && (
                <section
                    id="account-authentication"
                    className="auth-section"
                    aria-label="Account authentication"
                >
                    <AuthPanel
                        onAuthenticated={handleAuthenticated}
                    />
                </section>
            )}

            <div className="app-content">
                <LiveMatch
                    token={auth?.token ?? null}
                    user={auth?.user ?? null}
                />
            </div>

            <footer className="app-footer">
                <p className="footer-brand">
                    Krikbuzz Live
                </p>

                <p>
                    Real-time cricket. AI-powered insights.
                    Fan engagement.
                </p>

                <p>
                    Simulated cricket match · Demonstration project
                </p>
            </footer>

        </div>
    );
}

export default App;
