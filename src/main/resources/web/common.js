// The session token is kept per tab, so an admin tab and a client tab can be open together.
async function api(path, form) {
    const options = { headers: { "X-Session": sessionStorage.getItem("token") || "" } };
    if (form) {
        options.method = "POST";
        options.body = new URLSearchParams(form);
    }
    const response = await fetch("/api/" + path, options);
    if (response.status === 401) {
        location.href = "login.html";
        throw new Error("Not logged in");
    }
    return { ok: response.ok, data: await response.json() };
}

function showNotice(message, ok) {
    const notice = document.getElementById("notice");
    notice.textContent = message;
    notice.className = "notice " + (ok ? "success" : "failure");
}

function fillList(list, items) {
    list.replaceChildren(...items.map(text => {
        const li = document.createElement("li");
        li.textContent = text;
        return li;
    }));
}

async function logout() {
    await api("logout", {});
    sessionStorage.removeItem("token");
    location.href = "login.html";
}
