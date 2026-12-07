function showLogin() {
  hideAll();
  document.getElementById("login-page").classList.remove("hidden");
}

function showRegister() {
  hideAll();
  document.getElementById("register-page").classList.remove("hidden");
}

function handleRegister() {
  const name = document.getElementById("regName").value;
  const email = document.getElementById("regEmail").value;
  const pass = document.getElementById("regPass").value;

  if (!name || !email || !pass) {
    document.getElementById("error-msg").classList.remove("hidden");
    return;
  }

  // Save user in localStorage
  const user = { name, email, pass };
  localStorage.setItem("quickreadUser", JSON.stringify(user));

  alert("Account created successfully!");
  showLogin();
}

function handleLogin() {
  const email = document.getElementById("loginEmail").value;
  const pass = document.getElementById("loginPass").value;

  const savedUser = JSON.parse(localStorage.getItem("quickreadUser"));

  if (savedUser && email === savedUser.email && pass === savedUser.pass) {
    showDashboard(savedUser.name);
  } else {
    alert("Invalid credentials. Please try again.");
  }
}

function showDashboard(name = "User") {
  hideAll();
  document.getElementById("dashboard-page").classList.remove("hidden");
  document.getElementById("user-info").innerText = `Welcome, ${name}`;
}

function hideAll() {
  document.querySelectorAll('.page').forEach(page => page.classList.add('hidden'));
  const err = document.getElementById("error-msg");
  if (err) err.classList.add("hidden");
}

function logout() {
  hideAll();
  document.getElementById("landing-page").classList.remove("hidden");
}

function goHome() {
  hideAll();
  document.getElementById("landing-page").classList.remove("hidden");
}

document.addEventListener("DOMContentLoaded", () => {
  document.getElementById("landing-page").classList.remove("hidden");
});

function showSection(sectionId) {
  const sections = document.querySelectorAll('.dashboard-section');
  sections.forEach(sec => sec.classList.add('hidden'));

  const target = document.getElementById(sectionId);
  if (target) {
    target.classList.remove('hidden');
  }
}
window.onload = function () {
  if (localStorage.getItem("showDashboard") === "true") {
    const savedUser = JSON.parse(localStorage.getItem("quickreadUser"));
    if (savedUser) {
      showDashboard(savedUser.name);
    } else {
      showLogin();
    }
    localStorage.removeItem("showDashboard");
  } else {
    document.getElementById("landing-page").classList.remove("hidden");
  }
};
function goToDashboard() {
  window.location.href = "/"; // go back to index
  localStorage.setItem("showDashboard", "true"); // tell JS to show dashboard on load
  }
  
  function downloadSummary() {
    let summaryText = document.querySelector(".summary-box2").innerText;
    let blob = new Blob([summaryText], { type: "text/plain" });
    let link = document.createElement("a");
    link.href = URL.createObjectURL(blob);
    link.download = "summary.txt";
    link.click();
    URL.revokeObjectURL(link.href);
}
