/* QuickRead front-end.
 * NOTE: login/registration here is a client-side demo (localStorage). It does not protect
 * the server endpoints. Passwords are at least hashed (SHA-256) instead of stored in plain text.
 */

const USER_KEY = "quickreadUser";
const SESSION_KEY = "quickreadSession";

/* ---------- helpers ---------- */

function $(id) {
  return document.getElementById(id);
}

function readUser() {
  try {
    return JSON.parse(localStorage.getItem(USER_KEY));
  } catch (e) {
    return null;
  }
}

async function hashPassword(password) {
  // crypto.subtle only exists on https/localhost; fall back so the demo still works elsewhere.
  if (window.crypto && crypto.subtle) {
    const data = new TextEncoder().encode(password);
    const buf = await crypto.subtle.digest("SHA-256", data);
    return Array.from(new Uint8Array(buf)).map(b => b.toString(16).padStart(2, "0")).join("");
  }
  return "plain:" + password;
}

function showError(message) {
  const err = $("error-msg");
  if (!err) return;
  err.textContent = message;
  err.classList.remove("hidden");
}

function hideAll() {
  document.querySelectorAll(".page").forEach(page => page.classList.add("hidden"));
  const err = $("error-msg");
  if (err) err.classList.add("hidden");
}

function show(pageId) {
  hideAll();
  const page = $(pageId);
  if (page) page.classList.remove("hidden");
}

/* ---------- navigation ---------- */

function showLogin() { show("login-page"); }
function showRegister() { show("register-page"); }
function goHome() { show("landing-page"); }

function showDashboard(name = "User") {
  show("dashboard-page");
  const info = $("user-info");
  if (info) info.innerText = `Welcome, ${name}`;
  showSection("text-summary");
}

function showSection(sectionId) {
  document.querySelectorAll(".dashboard-section").forEach(sec => sec.classList.add("hidden"));
  const target = $(sectionId);
  if (target) target.classList.remove("hidden");
}

/* ---------- auth (demo) ---------- */

async function handleRegister() {
  const name = $("regName").value.trim();
  const email = $("regEmail").value.trim().toLowerCase();
  const pass = $("regPass").value;

  if (!name || !email || !pass) return showError("Please fill all fields.");
  if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) return showError("Please enter a valid email address.");
  if (pass.length < 6) return showError("Password must be at least 6 characters.");

  const user = { name, email, passHash: await hashPassword(pass) };
  localStorage.setItem(USER_KEY, JSON.stringify(user));

  alert("Account created successfully! Please sign in.");
  showLogin();
}

async function handleLogin() {
  const email = $("loginEmail").value.trim().toLowerCase();
  const pass = $("loginPass").value;
  const saved = readUser();

  if (!saved) {
    alert("No account found. Please create one first.");
    return showRegister();
  }
  if (email === saved.email && (await hashPassword(pass)) === saved.passHash) {
    sessionStorage.setItem(SESSION_KEY, "true");   // survives the summary page, ends with the tab
    showDashboard(saved.name);
  } else {
    alert("Invalid credentials. Please try again.");
  }
}

function logout() {
  sessionStorage.removeItem(SESSION_KEY);
  goHome();
}

/* ---------- coming back from the summary page ---------- */

function goToDashboard() {
  localStorage.setItem("showDashboard", "true");   // set BEFORE navigating (it was set after in the old code)
  window.location.href = "/";
}

/* ---------- start-up (one handler; the old code had three that overrode each other) ---------- */

document.addEventListener("DOMContentLoaded", () => {
  if (!$("landing-page")) return;                  // script is also loaded by the summary page

  const wantsDashboard = localStorage.getItem("showDashboard") === "true";
  localStorage.removeItem("showDashboard");
  const user = readUser();

  if (wantsDashboard || sessionStorage.getItem(SESSION_KEY) === "true") {
    if (user && sessionStorage.getItem(SESSION_KEY) === "true") {
      showDashboard(user.name);
    } else if (wantsDashboard) {
      showLogin();
    } else {
      goHome();
    }
  } else {
    goHome();
  }
});

/* ---------- summary page actions ---------- */

function summaryText() {
  const el = $("temp");
  return el ? el.innerText.trim() : "";
}

function downloadSummary() {
  const blob = new Blob([summaryText()], { type: "text/plain;charset=utf-8" });
  const link = document.createElement("a");
  link.href = URL.createObjectURL(blob);
  link.download = "summary.txt";
  link.click();
  URL.revokeObjectURL(link.href);
}

async function copySummary(button) {
  const original = button.textContent;
  try {
    await navigator.clipboard.writeText(summaryText());
    button.textContent = "Copied!";
  } catch (e) {
    button.textContent = "Copy failed";
  }
  setTimeout(() => { button.textContent = original; }, 1500);
}
