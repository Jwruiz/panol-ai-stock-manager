import {
    apiFetch,
    applyRolePermissions,
    getRole,
    getToken,
    getUsername,
    logout,
} from "./auth-client.js";

const toolsBody = document.getElementById("toolsBody");
const emptyTools = document.getElementById("emptyTools");
const historyPanel = document.getElementById("historyPanel");
const historyBody = document.getElementById("historyBody");
const emptyHistory = document.getElementById("emptyHistory");
const pageMessage = document.getElementById("pageMessage");
const authNotice = document.getElementById("authNotice");

function showMessage(message, kind = "info") {
    pageMessage.textContent = message;
    pageMessage.dataset.kind = kind;
    pageMessage.hidden = false;
}

function clearMessage() {
    pageMessage.textContent = "";
    pageMessage.hidden = true;
}

async function request(url, options = {}) {
    const response = await apiFetch(url, options);
    const text = (await response.text()).trim();

    if (!response.ok) {
        let detail = text;
        if (text) {
            try {
                const body = JSON.parse(text);
                detail = body.detail || body.message || body.error || text;
            } catch (_) {
                detail = text;
            }
        }
        throw new Error(detail || `La solicitud falló (HTTP ${response.status}).`);
    }

    return text ? JSON.parse(text) : null;
}

function idempotencyKey() {
    return crypto.randomUUID
        ? crypto.randomUUID()
        : `${Date.now()}-${Math.random().toString(16).slice(2)}`;
}

function addCell(row, value) {
    const cell = document.createElement("td");
    cell.textContent = value == null || value === "" ? "—" : String(value);
    row.appendChild(cell);
    return cell;
}

function formatDate(value) {
    if (!value) return "—";
    return new Intl.DateTimeFormat("es-AR", {
        dateStyle: "short",
        timeStyle: "short",
    }).format(new Date(value));
}

function populateToolSelects(tools) {
    document.querySelectorAll('select[name="herramientaId"]').forEach((select) => {
        const previousValue = select.value;
        select.replaceChildren();

        const placeholder = document.createElement("option");
        placeholder.value = "";
        placeholder.textContent = "Seleccionar herramienta";
        placeholder.disabled = true;
        placeholder.selected = true;
        select.appendChild(placeholder);

        for (const tool of tools) {
            const option = document.createElement("option");
            option.value = tool.id;
            option.textContent = `${tool.codigoControl} — ${tool.descripcion} (${tool.estado})`;
            select.appendChild(option);
        }

        if (previousValue && tools.some((tool) => String(tool.id) === previousValue)) {
            select.value = previousValue;
        }
    });
}

function renderTools(tools) {
    toolsBody.replaceChildren();
    emptyTools.hidden = tools.length !== 0;
    populateToolSelects(tools);

    for (const tool of tools) {
        const row = document.createElement("tr");
        addCell(row, tool.codigoControl);
        addCell(row, tool.descripcion);
        addCell(row, `${tool.marca} / ${tool.modelo}`);
        addCell(row, tool.estado);
        addCell(row, tool.servicioActual);
        addCell(row, tool.ubicacionActual);
        addCell(row, tool.supervisorActual);
        addCell(row, formatDate(tool.fechaUltimoMovimiento));

        const actionCell = document.createElement("td");
        const historyButton = document.createElement("button");
        historyButton.type = "button";
        historyButton.textContent = "Ver";
        historyButton.addEventListener("click", () => loadHistory(tool));
        actionCell.appendChild(historyButton);
        row.appendChild(actionCell);
        toolsBody.appendChild(row);
    }
}

async function loadTools() {
    if (!getToken()) return;

    clearMessage();
    try {
        const tools = await request("/api/herramientas");
        renderTools(Array.isArray(tools) ? tools : []);
    } catch (error) {
        showMessage(error.message || "No se pudieron cargar las herramientas.", "error");
    }
}

async function loadHistory(tool) {
    clearMessage();
    try {
        const movements = await request(`/api/herramientas/${tool.id}/historial`);
        document.getElementById("historyTitle").textContent =
            `Historial · ${tool.codigoControl} — ${tool.descripcion}`;
        historyBody.replaceChildren();
        emptyHistory.hidden = Array.isArray(movements) && movements.length !== 0;

        for (const movement of movements || []) {
            const row = document.createElement("tr");
            addCell(row, formatDate(movement.fechaMovimiento));
            addCell(row, movement.tipo);
            addCell(row, movement.servicio);
            addCell(row, movement.ubicacion);
            addCell(row, movement.supervisor);
            addCell(row, movement.responsableMovimiento);
            addCell(row, movement.observaciones);
            historyBody.appendChild(row);
        }
        historyPanel.hidden = false;
        historyPanel.scrollIntoView({ behavior: "smooth", block: "start" });
    } catch (error) {
        showMessage(error.message || "No se pudo cargar el historial.", "error");
    }
}

async function submitForm(form, url, makeBody, successMessage) {
    const submitButton = form.querySelector('button[type="submit"]');
    submitButton.disabled = true;
    clearMessage();

    try {
        await request(url, {
            method: "POST",
            headers: { "Idempotency-Key": idempotencyKey() },
            body: JSON.stringify(makeBody(new FormData(form))),
        });
        form.reset();
        showMessage(successMessage);
        await loadTools();
    } catch (error) {
        showMessage(error.message || "No se pudo completar la operación.", "error");
    } finally {
        submitButton.disabled = false;
    }
}

document.getElementById("createToolForm").addEventListener("submit", (event) => {
    event.preventDefault();
    submitForm(
        event.currentTarget,
        "/api/herramientas",
        (formData) => Object.fromEntries(formData.entries()),
        "Herramienta registrada."
    );
});

document.getElementById("assignForm").addEventListener("submit", (event) => {
    event.preventDefault();
    const form = event.currentTarget;
    const formData = new FormData(form);
    const toolId = formData.get("herramientaId");
    const body = Object.fromEntries(formData.entries());
    delete body.herramientaId;
    submitForm(
        form,
        `/api/herramientas/${toolId}/asignaciones`,
        () => body,
        "Asignación guardada en el historial."
    );
});

document.getElementById("returnForm").addEventListener("submit", (event) => {
    event.preventDefault();
    const form = event.currentTarget;
    const formData = new FormData(form);
    const toolId = formData.get("herramientaId");
    const body = Object.fromEntries(formData.entries());
    delete body.herramientaId;
    submitForm(
        form,
        `/api/herramientas/${toolId}/devoluciones`,
        () => body,
        "Devolución registrada."
    );
});

document.getElementById("refreshButton").addEventListener("click", loadTools);
document.getElementById("closeHistoryButton").addEventListener("click", () => {
    historyPanel.hidden = true;
});
document.getElementById("logoutButton").addEventListener("click", () => {
    logout();
    window.location.assign("/");
});

function refreshSession() {
    const token = getToken();
    const role = getRole();
    const username = getUsername();
    document.getElementById("sessionLabel").textContent =
        token && role ? `${username || "Usuario"} (${role})` : "Sin sesión";
    document.getElementById("logoutButton").hidden = !token;
    authNotice.hidden = Boolean(token);
    applyRolePermissions(role);
    if (token) loadTools();
    else renderTools([]);
}

document.addEventListener("panol:session-changed", refreshSession);
document.addEventListener("panol:unauthorized", refreshSession);
document.addEventListener("panol:forbidden", () => {
    showMessage("Tu rol no tiene permiso para realizar esa operación.", "error");
});

refreshSession();
