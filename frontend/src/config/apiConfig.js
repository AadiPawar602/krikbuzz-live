
const configuredBaseUrl =
    import.meta.env.VITE_API_BASE_URL?.trim();

export const API_BASE_URL = (
    configuredBaseUrl || "http://localhost:8080"
).replace(/\/+$/, "");

export const API_URL = `${API_BASE_URL}/api`;

export const WS_BASE_URL = API_BASE_URL.replace(
    /^http(s?):/,
    "ws$1:"
);

export const BALL_WS_URL = `${WS_BASE_URL}/ws`;

export const CHAT_WS_URL = `${WS_BASE_URL}/ws/chat`;
