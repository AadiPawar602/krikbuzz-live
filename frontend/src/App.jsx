
import { useState } from "react";
import LiveMatch from "./components/LiveMatch";
import AuthPanel from "./components/AuthPanel";

function App() {
    const [auth, setAuth] = useState(null);

    function handleAuthenticated(data) {
        if (data.user.role !== "FAN") {
            alert("Only FAN accounts can access the fan application.");
            return;
        }

        setAuth(data);
    }

    function handleLogout() {
        setAuth(null);
    }

    if (!auth) {
        return (
            <AuthPanel
                onAuthenticated={handleAuthenticated}
            />
        );
    }

    return (
        <div>
            <header
                style={{
                    display: "flex",
                    justifyContent: "space-between",
                    alignItems: "center",
                    padding: "12px 20px",
                    borderBottom: "1px solid #ddd"
                }}
            >
                <span>
                    Welcome, {auth.user.name}
                </span>

                <button onClick={handleLogout}>
                    Logout
                </button>
            </header>

            <LiveMatch
                token={auth.token}
                user={auth.user}
            />
        </div>
    );
}

export default App;
