
import { useState } from "react";
import LiveMatch from "./components/LiveMatch";
import AuthPanel from "./components/AuthPanel";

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

    return (
        <div>
            <header
                style={{
                    display: "flex",
                    justifyContent: "space-between",
                    alignItems: "center",
                    flexWrap: "wrap",
                    gap: "12px",
                    padding: "12px 20px",
                    borderBottom: "1px solid #888"
                }}
            >
                <strong style={{ fontSize: "22px" }}>
                    Krikbuzz Live
                </strong>

                {auth ? (
                    <div
                        style={{
                            display: "flex",
                            alignItems: "center",
                            flexWrap: "wrap",
                            gap: "12px"
                        }}
                    >
                        <span>
                            Welcome, {auth.user.name}
                        </span>

                        <small>
                            {auth.user.role}
                        </small>

                        <button onClick={handleLogout}>
                            Logout
                        </button>
                    </div>
                ) : (
                    <button
                        onClick={() =>
                            setShowAuth((previous) => !previous)
                        }
                        aria-expanded={showAuth}
                    >
                        {showAuth
                            ? "Close Login"
                            : "Login / Sign Up"}
                    </button>
                )}
            </header>

            {!auth && showAuth && (
                <section aria-label="Account authentication">
                    <AuthPanel
                        onAuthenticated={handleAuthenticated}
                    />
                </section>
            )}

            <LiveMatch
                token={auth?.token ?? null}
                user={auth?.user ?? null}
            />
        </div>
    );
}

export default App;
