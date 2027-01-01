/* auth.js — Google OAuth 2.0 download gate for https://ansh-ai.page.gd/
   Uses official Google Identity Services (no Firebase, no client secrets).
   Every download calls GET /api/v1/download/apk with a server-verified ANSH session token. */

const AUTH_API = "https://ansh-auth-backend.vercel.app";
const GOOGLE_WEB_CLIENT_ID = "890791053834-50ak3ac80e1651un5airppvk2qigrosu.apps.googleusercontent.com";

const KEY_ACCESS = "ansh_web_access_token";
const KEY_REFRESH = "ansh_web_refresh_token";
const KEY_USER = "ansh_web_user";

const modal = document.getElementById("auth-modal");
const closeBtn = document.getElementById("auth-close");
const gsiSlot = document.getElementById("gsi-button");
const statusEl = document.getElementById("auth-status");
const errorEl = document.getElementById("auth-error");
const signedOutView = document.getElementById("auth-signed-out");
const signedInView = document.getElementById("auth-signed-in");
const userNameEl = document.getElementById("auth-user-name");
const userEmailEl = document.getElementById("auth-user-email");
const modalDownloadBtn = document.getElementById("auth-download-now");
const logoutBtn = document.getElementById("auth-logout");
const navAuthBtn = document.getElementById("nav-auth-btn");
const navLogoutBtn = document.getElementById("nav-logout-btn");

let pendingDownloadAfterSignIn = false;
let gsiInitialized = false;
let lastGsiWidth = 0;

function getGsiButtonWidth() {
  const card = gsiSlot?.closest?.(".auth-card");
  const cardWidth = card?.clientWidth || 0;
  if (cardWidth < 120) return 260;
  const style = getComputedStyle(card);
  const pad = (parseFloat(style.paddingLeft) || 0) + (parseFloat(style.paddingRight) || 0);
  return Math.round(Math.max(220, Math.min(280, cardWidth - pad)));
}

function renderGsiButton() {
  if (!gsiSlot || !window.google?.accounts?.id) return;
  const width = getGsiButtonWidth();
  if (gsiSlot.childElementCount > 0 && Math.abs(width - lastGsiWidth) < 20) return;
  lastGsiWidth = width;
  gsiSlot.innerHTML = "";
  window.google.accounts.id.renderButton(gsiSlot, {
    type: "standard",
    theme: "filled_black",
    size: "large",
    text: "continue_with",
    shape: "pill",
    logo_alignment: "left",
    width,
  });
}

function readSession() {
  let user = null;
  try {
    user = JSON.parse(localStorage.getItem(KEY_USER) || "null");
  } catch {
    user = null;
  }
  return {
    accessToken: sessionStorage.getItem(KEY_ACCESS) || "",
    refreshToken: localStorage.getItem(KEY_REFRESH) || "",
    user,
  };
}

function saveSession(data) {
  if (data.accessToken) sessionStorage.setItem(KEY_ACCESS, data.accessToken);
  if (data.refreshToken) localStorage.setItem(KEY_REFRESH, data.refreshToken);
  if (data.user) localStorage.setItem(KEY_USER, JSON.stringify(data.user));
  renderAuthState();
}

function clearSession() {
  sessionStorage.removeItem(KEY_ACCESS);
  localStorage.removeItem(KEY_REFRESH);
  localStorage.removeItem(KEY_USER);
  renderAuthState();
}

function setStatus(text, isError = false) {
  if (!statusEl || !errorEl) return;
  if (isError) {
    errorEl.textContent = text;
    errorEl.hidden = !text;
    statusEl.hidden = true;
  } else {
    statusEl.textContent = text;
    statusEl.hidden = !text;
    errorEl.hidden = true;
  }
}

function renderAuthState() {
  const { refreshToken, user } = readSession();
  const signedIn = Boolean(refreshToken && user?.id);

  if (signedOutView) signedOutView.hidden = signedIn;
  if (signedInView) signedInView.hidden = !signedIn;
  if (signedIn && user) {
    if (userNameEl) userNameEl.textContent = user.displayName || "ANSH User";
    if (userEmailEl) userEmailEl.textContent = user.email || "";
  }
  if (navAuthBtn) {
    navAuthBtn.textContent = signedIn ? (user.displayName?.split(" ")[0] || "Account") : "Sign in";
    navAuthBtn.classList.toggle("is-signed-in", signedIn);
  }
  if (navLogoutBtn) {
    navLogoutBtn.hidden = !signedIn;
  }
  document.body.classList.toggle("is-signed-in", signedIn);
}

function openModal(triggerDownloadOnSuccess = false) {
  pendingDownloadAfterSignIn = triggerDownloadOnSuccess;
  setStatus("");
  renderAuthState();
  if (modal) {
    modal.hidden = false;
    document.body.classList.add("auth-open");
  }
  initGoogleButton();
}

function closeModal() {
  if (modal) modal.hidden = true;
  document.body.classList.remove("auth-open");
  pendingDownloadAfterSignIn = false;
}

function initGoogleButton() {
  if (!gsiSlot || modal?.hidden) return;
  if (!window.google?.accounts?.id) {
    setStatus("Loading Google Sign-In...");
    setTimeout(initGoogleButton, 250);
    return;
  }
  if (!gsiInitialized) {
    gsiInitialized = true;
    window.google.accounts.id.initialize({
      client_id: GOOGLE_WEB_CLIENT_ID,
      callback: handleGoogleCredential,
      ux_mode: "popup",
      auto_select: false,
      cancel_on_tap_outside: true,
    });
  }
  setStatus("");
  renderGsiButton();
}

async function handleGoogleCredential(response) {
  const idToken = response?.credential;
  if (!idToken) {
    setStatus("Google sign-in was cancelled or returned no token.", true);
    return;
  }
  setStatus("Verifying your Google account...");
  try {
    const res = await fetch(`${AUTH_API}/api/v1/auth/google/verify`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        idToken,
        deviceLabel: "Web Browser (ansh-ai.page.gd)",
      }),
    });
    const data = await res.json().catch(() => ({}));
    if (!res.ok || !data.accessToken || !data.refreshToken) {
      setStatus(data.message || "Google verification failed. Please try again.", true);
      return;
    }
    saveSession(data);
    setStatus("Signed in!");
    if (pendingDownloadAfterSignIn) {
      pendingDownloadAfterSignIn = false;
      await requestAndStartDownload();
    }
  } catch {
    setStatus("Could not reach ANSH auth server. Check your internet connection.", true);
  }
}

let inflightRefreshPromise = null;

async function refreshSessionToken() {
  if (inflightRefreshPromise) return inflightRefreshPromise;
  const { refreshToken } = readSession();
  if (!refreshToken) return null;
  inflightRefreshPromise = (async () => {
    try {
      const res = await fetch(`${AUTH_API}/api/v1/auth/refresh`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          refreshToken,
          deviceLabel: "Web Browser (ansh-ai.page.gd)",
        }),
      });
      const data = await res.json().catch(() => ({}));
      if (!res.ok || !data.accessToken) {
        // Only clear session on explicit 401/403 (revoked/expired), never on transient 429/5xx.
        if (res.status === 401 || res.status === 403) {
          clearSession();
        }
        return null;
      }
      saveSession(data);
      return data.accessToken;
    } catch {
      return null;
    } finally {
      inflightRefreshPromise = null;
    }
  })();
  return inflightRefreshPromise;
}

async function requestAndStartDownload() {
  let { accessToken } = readSession();
  if (!accessToken) {
    accessToken = await refreshSessionToken();
  }
  if (!accessToken) {
    openModal(true);
    return;
  }

  setStatus("Preparing your verified ANSH APK download...");
  try {
    let res = await fetch(`${AUTH_API}/api/v1/download/apk`, {
      headers: { Authorization: `Bearer ${accessToken}` },
    });
    if (res.status === 401) {
      const freshToken = await refreshSessionToken();
      if (!freshToken) {
        openModal(true);
        setStatus("Session expired. Please sign in with Google again.", true);
        return;
      }
      res = await fetch(`${AUTH_API}/api/v1/download/apk`, {
        headers: { Authorization: `Bearer ${freshToken}` },
      });
    }
    const data = await res.json().catch(() => ({}));
    if (!res.ok || !data.downloadUrl) {
      openModal(false);
      setStatus(data.message || "Could not start APK download. Please retry.", true);
      return;
    }

    setStatus(`Downloading ${data.name || "ANSH APK"}...`);
    const link = document.createElement("a");
    link.href = data.downloadUrl;
    if (data.name) link.setAttribute("download", data.name);
    link.rel = "noopener";
    document.body.appendChild(link);
    link.click();
    link.remove();
  } catch {
    openModal(false);
    setStatus("Network error while requesting download. Please retry.", true);
  }
}

async function signOut() {
  if (logoutBtn) logoutBtn.disabled = true;
  if (navLogoutBtn) navLogoutBtn.disabled = true;
  try {
    let { accessToken, refreshToken } = readSession();
    if (!accessToken && refreshToken) {
      accessToken = await refreshSessionToken();
    }
    if (accessToken) {
      await fetch(`${AUTH_API}/api/v1/auth/logout`, {
        method: "POST",
        headers: { Authorization: `Bearer ${accessToken}` },
      }).catch(() => {});
    }
    clearSession();
    window.google?.accounts?.id?.disableAutoSelect?.();
    if (modal && !modal.hidden) {
      setStatus("Logged out.");
    }
  } finally {
    if (logoutBtn) logoutBtn.disabled = false;
    if (navLogoutBtn) navLogoutBtn.disabled = false;
  }
}

// Intercept every Download APK button/link on the page.
document.addEventListener("click", (e) => {
  const trigger = e.target.closest?.(".apk-dl, [data-apk-gate]");
  if (!trigger) return;
  e.preventDefault();
  const { accessToken, refreshToken, user } = readSession();
  if ((accessToken || refreshToken) && user?.id) {
    requestAndStartDownload();
  } else {
    openModal(true);
  }
});

navAuthBtn?.addEventListener("click", () => openModal(false));
closeBtn?.addEventListener("click", closeModal);
modal?.addEventListener("click", (e) => {
  if (e.target === modal) closeModal();
});
modalDownloadBtn?.addEventListener("click", requestAndStartDownload);
logoutBtn?.addEventListener("click", signOut);
navLogoutBtn?.addEventListener("click", signOut);
document.addEventListener("keydown", (e) => {
  if (e.key === "Escape" && modal && !modal.hidden) closeModal();
});
window.addEventListener("resize", () => {
  if (modal && !modal.hidden && signedOutView && !signedOutView.hidden) {
    renderGsiButton();
  }
});

renderAuthState();
