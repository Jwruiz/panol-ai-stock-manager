// auth-client.js — gestión de sesión JWT, fetch autenticado y control por rol (OPERATOR / VIEWER)

const AUTH_KEYS = Object.freeze({
    token: "panol_jwt_token",
    role: "panol_user_role",
    username: "panol_user_name",
});

export function getToken() {
    return sessionStorage.getItem(AUTH_KEYS.token);
}

export function getRole() {
    return sessionStorage.getItem(AUTH_KEYS.role);
}

export function getUsername() {
    return sessionStorage.getItem(AUTH_KEYS.username);
}

export function isOperator() {
    return getRole() === "OPERATOR";
}

export function isViewer() {
    return getRole() === "VIEWER";
}

export function applyRolePermissions(role = getRole()) {
    const normalizedRole = role || "ANONYMOUS";
    const canWrite = normalizedRole === "OPERATOR";

    if (document.body) {
        document.body.dataset.role = normalizedRole;
    }

    document.querySelectorAll('[data-role-required="OPERATOR"]').forEach((el) => {
        el.hidden = !canWrite;
        if ("disabled" in el) {
            el.disabled = !canWrite;
        }
    });

    document.querySelectorAll(".role-badge").forEach((badge) => {
        badge.dataset.role = normalizedRole;
        badge.textContent = normalizedRole;
    });
}

export function saveSession({ token, role, username }) {
    if (token) {
        sessionStorage.setItem(AUTH_KEYS.token, token);
    }
    if (role) {
        sessionStorage.setItem(AUTH_KEYS.role, role);
    }
    if (username) {
        sessionStorage.setItem(AUTH_KEYS.username, username);
    }

    if (typeof window.setJwtToken === "function") {
        window.setJwtToken(token || null);
    }

    applyRolePermissions(role);
    document.dispatchEvent(
        new CustomEvent("panol:session-changed", {
            detail: {
                authenticated: Boolean(token),
                role: role || null,
                username: username || null,
            },
        })
    );
}

export function clearSession() {
    sessionStorage.removeItem(AUTH_KEYS.token);
    sessionStorage.removeItem(AUTH_KEYS.role);
    sessionStorage.removeItem(AUTH_KEYS.username);

    if (typeof window.setJwtToken === "function") {
        window.setJwtToken(null);
    }

    applyRolePermissions(null);
    document.dispatchEvent(
        new CustomEvent("panol:session-changed", {
            detail: {
                authenticated: false,
                role: null,
                username: null,
            },
        })
    );
}

export async function login(username, password) {
    const res = await fetch("/api/auth/login", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ username, password }),
    });

    const rawBody = await res.text();
    let parsedBody = null;
    if (rawBody) {
        try {
            parsedBody = JSON.parse(rawBody);
        } catch (_) {
            parsedBody = null;
        }
    }

    if (!res.ok) {
        const detalle =
            parsedBody?.mensaje ||
            parsedBody?.message ||
            parsedBody?.error ||
            rawBody ||
            "No se pudo iniciar sesión. Verifica usuario y contraseña.";
        throw new Error(detalle);
    }

    const token = parsedBody?.token ?? parsedBody?.jwtToken;
    if (!token) {
        throw new Error("El login respondió sin token JWT.");
    }

    const role = parsedBody?.role ?? null;
    const resolvedUsername = parsedBody?.username ?? username;

    saveSession({
        token,
        role,
        username: resolvedUsername,
    });

    return {
        token,
        role,
        username: resolvedUsername,
        raw: parsedBody,
    };
}

export function logout() {
    clearSession();
}

export async function apiFetch(url, options = {}) {
    const headers = new Headers(options.headers || {});
    const token = getToken();

    if (token && !headers.has("Authorization")) {
        headers.set("Authorization", `Bearer ${token}`);
    }

    if (
        options.body &&
        !(options.body instanceof FormData) &&
        !headers.has("Content-Type")
    ) {
        headers.set("Content-Type", "application/json");
    }

    const response = await fetch(url, { ...options, headers });

    if (response.status === 401) {
        clearSession();
        document.dispatchEvent(new CustomEvent("panol:unauthorized"));
    } else if (response.status === 403) {
        document.dispatchEvent(new CustomEvent("panol:forbidden", { detail: { url } }));
    }

    return response;
}

// Exposición global opcional para scripts clásicos en el HTML
window.PanolAuth = {
    getToken,
    getRole,
    getUsername,
    isOperator,
    isViewer,
    saveSession,
    clearSession,
    login,
    logout,
    apiFetch,
    applyRolePermissions,
};

// Sincroniza token y permisos en cuanto el DOM esté listo
if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", () => {
        const existingToken = getToken();
        if (existingToken && typeof window.setJwtToken === "function") {
            window.setJwtToken(existingToken);
        }
        applyRolePermissions();
    });
} else {
    const existingToken = getToken();
    if (existingToken && typeof window.setJwtToken === "function") {
        window.setJwtToken(existingToken);
    }
    applyRolePermissions();
}