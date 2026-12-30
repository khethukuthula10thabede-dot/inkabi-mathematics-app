import { initializeApp } from "https://www.gstatic.com/firebasejs/11.6.0/firebase-app.js";
import {
  getAuth,
  GoogleAuthProvider,
  signInWithPopup,
  signInWithRedirect,
  getRedirectResult,
  signOut,
  onAuthStateChanged
} from "https://www.gstatic.com/firebasejs/11.6.0/firebase-auth.js";
import {
  getFirestore,
  doc,
  getDoc,
  setDoc,
  updateDoc,
  deleteDoc,
  collection,
  query,
  where,
  onSnapshot,
  serverTimestamp,
  writeBatch
} from "https://www.gstatic.com/firebasejs/11.6.0/firebase-firestore.js";

import {
  FIREBASE_CONFIG,
  FIRESTORE_DATABASE_ID,
  BOOTSTRAP_ADMIN_EMAIL,
  PLATFORM_NAME,
  PLATFORM_SLOGAN,
  PLATFORM_MOTTO,
  MAX_FAILED_ATTEMPTS,
  isWebConfigReady
} from "./firebase-config.js";
import { openFormModal, openConfirmModal } from "./modal.js";

// --- Service Worker & Android Home-Screen Install ---
let deferredInstallPrompt = null;
const installBanner = document.getElementById("install-banner");
const installBtn = document.getElementById("install-btn");
const installHint = document.getElementById("install-hint");
const installHintText = document.getElementById("install-hint-text");
const installHintClose = document.getElementById("install-hint-close");

function isStandaloneMode() {
  return window.matchMedia?.("(display-mode: standalone)").matches || window.navigator.standalone === true;
}

function maybeShowManualInstallHint() {
  if (!installHint || isStandaloneMode() || deferredInstallPrompt) return;
  if (localStorage.getItem("inkabi_install_hint_dismissed") === "1") return;
  const ua = navigator.userAgent || "";
  if (/iPhone|iPad|iPod/i.test(ua)) {
    installHintText.textContent = "Install app: tap Share (↑) → Add to Home Screen.";
    installHint.classList.remove("hidden");
  } else if (/SamsungBrowser/i.test(ua)) {
    installHintText.textContent = "Install app: tap Menu (≡) → Add page to → Home screen.";
    installHint.classList.remove("hidden");
  } else if (/Android/i.test(ua)) {
    installHintText.textContent = "Install app: tap browser menu (⋮) → Install app / Add to Home screen.";
    installHint.classList.remove("hidden");
  }
}

if (installHintClose) {
  installHintClose.addEventListener("click", () => {
    installHint.classList.add("hidden");
    localStorage.setItem("inkabi_install_hint_dismissed", "1");
  });
}

if ("serviceWorker" in navigator) {
  window.addEventListener("load", () => {
    navigator.serviceWorker.register("./sw.js").catch(() => {});
    setTimeout(maybeShowManualInstallHint, 2200);
  });
}

window.addEventListener("beforeinstallprompt", (event) => {
  event.preventDefault();
  deferredInstallPrompt = event;
  installHint?.classList.add("hidden");
  installBanner.classList.remove("hidden");
});

installBtn.addEventListener("click", async () => {
  if (!deferredInstallPrompt) return;
  deferredInstallPrompt.prompt();
  await deferredInstallPrompt.userChoice;
  deferredInstallPrompt = null;
  installBanner.classList.add("hidden");
});

window.addEventListener("appinstalled", () => {
  installBanner.classList.add("hidden");
  installHint?.classList.add("hidden");
  showToast("INKABI MATHEMATICS 23RD installed!");
});

// --- Safe DOM Helper (no unsafe innerHTML) ---
function el(tag, attrs = {}, children = []) {
  const node = document.createElement(tag);
  for (const [key, val] of Object.entries(attrs)) {
    if (key === "className") node.className = val;
    else if (key === "text") node.textContent = val;
    else if (key === "style") node.setAttribute("style", val);
    else if (key.startsWith("on") && typeof val === "function") {
      node.addEventListener(key.slice(2).toLowerCase(), val);
    } else if (val !== false && val !== null && val !== undefined) {
      node.setAttribute(key, String(val));
    }
  }
  const list = Array.isArray(children) ? children : [children];
  for (const child of list) {
    if (child === null || child === undefined || child === false) continue;
    node.appendChild(typeof child === "string" ? document.createTextNode(child) : child);
  }
  return node;
}

function showToast(message) {
  const t = document.getElementById("toast");
  t.textContent = message;
  t.classList.remove("hidden");
  clearTimeout(showToast._timer);
  showToast._timer = setTimeout(() => t.classList.add("hidden"), 3200);
}

function openSafeUrl(url) {
  const clean = String(url || "").trim();
  if (!clean.startsWith("https://")) {
    showToast("Only secure https:// links can be opened.");
    return;
  }
  window.open(clean, "_blank", "noopener,noreferrer");
}

function getDeviceIdentity() {
  const key = "inkabi_registered_device_id";
  let id = localStorage.getItem(key);
  if (!id || id.length < 8) {
    id = "web-" + (crypto.randomUUID ? crypto.randomUUID() : Math.random().toString(36).slice(2) + Date.now());
    localStorage.setItem(key, id);
  }
  const ua = navigator.userAgent || "Android Browser";
  const label = /Android/i.test(ua) ? "Android PWA Browser" : /iPhone|iPad/i.test(ua) ? "iOS Browser" : "Desktop Browser";
  return { id, name: label };
}

// --- Application State ---
const root = document.getElementById("app");
const state = {
  ready: isWebConfigReady(),
  selectedRole: null,
  emailInput: "",
  usernameInput: "",
  authError: "",
  loading: false,
  firebaseUser: null,
  account: null,
  tab: "overview",
  activeClass: null,
  classTab: "overview",
  unsubs: [],
  classUnsubs: [],
  classrooms: [],
  users: [],
  invites: [],
  competitions: [],
  messages: [],
  logs: [],
  settings: {
    platformName: PLATFORM_NAME,
    slogan: PLATFORM_SLOGAN,
    motto: PLATFORM_MOTTO,
    allowStudentJoinRequests: true,
    maxFailedAttempts: 7,
    requireDeviceBinding: true,
    supportContact: BOOTSTRAP_ADMIN_EMAIL
  },
  classMaterials: [],
  classAssessments: [],
  classMarks: [],
  classAnnouncements: [],
  classAttendance: [],
  classStrokes: [],
  wbColor: "#0B2244",
  wbWidth: 4,
  msgChannel: "PRIVATE_ADMIN",
  compEntries: {},
  expandedCompId: null
};

let auth = null;
let db = null;

function clearSubs(arr) {
  while (arr.length) {
    const u = arr.pop();
    try { u(); } catch (_) {}
  }
}

if (state.ready) {
  const app = initializeApp(FIREBASE_CONFIG);
  auth = getAuth(app);
  db = getFirestore(app, FIRESTORE_DATABASE_ID);
  getRedirectResult(auth).catch(() => {});
  onAuthStateChanged(auth, async (user) => {
    state.firebaseUser = user;
    if (!user) {
      clearSubs(state.classUnsubs);
      clearSubs(state.unsubs);
      state.account = null;
      state.activeClass = null;
    } else if (!state.emailInput && user.email) {
      state.emailInput = user.email;
    }
    render();
  });
}

// --- Auth Verification (Exact Parity with Android AuthViewModel + firestore.rules) ---
async function verifyAndEnter() {
  if (!auth || !db) return;
  state.authError = "";
  state.loading = true;
  render();

  try {
    let user = auth.currentUser;
    if (!user) {
      const provider = new GoogleAuthProvider();
      try {
        const res = await signInWithPopup(auth, provider);
        user = res.user;
      } catch (err) {
        if (err && (err.code === "auth/popup-blocked" || err.code === "auth/operation-not-supported-in-this-environment")) {
          await signInWithRedirect(auth, provider);
          return;
        }
        throw err;
      }
    }

    const authEmail = (user.email || "").trim().toLowerCase();
    const enteredEmail = state.emailInput.trim().toLowerCase();
    const enteredUsername = state.usernameInput.trim();
    if (enteredEmail && enteredEmail !== authEmail) {
      await signOut(auth);
      throw new Error(`Entered email does not match your signed-in Google account (${authEmail}).`);
    }

    const userRef = doc(db, "users", user.uid);
    const snap = await getDoc(userRef);
    let account = snap.exists() ? { id: snap.id, ...snap.data() } : null;

    if (account) {
      if (account.locked) throw new Error(`Account locked after ${MAX_FAILED_ATTEMPTS} failed login attempts. Ask Admin to unlock.`);
      if (!account.active) throw new Error("This account has been deactivated by the Admin.");

      const roleOk =
        (state.selectedRole === "ADMIN" && account.role === "ADMIN") ||
        (state.selectedRole === "TEACHER" && account.role === "TEACHER") ||
        (state.selectedRole === "STUDENT" && (account.role === "STUDENT" || account.role === "CLASS_REP"));
      const usernameOk = !enteredUsername || account.username.toLowerCase() === enteredUsername.toLowerCase();

      if (!roleOk || !usernameOk) {
        const next = Math.min(100, Number(account.failedAttempts || 0) + 1);
        const locked = next >= MAX_FAILED_ATTEMPTS;
        await updateDoc(userRef, { failedAttempts: next, locked, updatedAt: serverTimestamp() });
        const left = Math.max(0, MAX_FAILED_ATTEMPTS - next);
        throw new Error(locked
          ? `Account locked after ${MAX_FAILED_ATTEMPTS} failed attempts. Contact Admin.`
          : `${!roleOk ? `Unauthorized role. Registered role is ${account.role}.` : "Username does not match."} (${left} attempts left)`);
      }

      if (Number(account.failedAttempts || 0) > 0) {
        await updateDoc(userRef, { failedAttempts: 0, updatedAt: serverTimestamp() });
      }
    } else if (authEmail === BOOTSTRAP_ADMIN_EMAIL.toLowerCase()) {
      if (state.selectedRole !== "ADMIN") {
        throw new Error("This protected account is registered as Admin. Please select Admin.");
      }
      const adminRef = doc(db, "admins", user.uid);
      if (!(await getDoc(adminRef)).exists()) {
        await setDoc(adminRef, { uid: user.uid, email: authEmail, createdAt: serverTimestamp() });
      }
      await setDoc(userRef, {
        uid: user.uid,
        email: authEmail,
        username: enteredUsername || "inkabi_admin",
        fullName: user.displayName || "Inkabi Administrator",
        role: "ADMIN",
        active: true,
        locked: false,
        failedAttempts: 0,
        registeredDeviceId: "",
        registeredDeviceName: "",
        assignedClassIds: [],
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp()
      });
      const settingsRef = doc(db, "settings", "platform");
      if (!(await getDoc(settingsRef)).exists()) {
        await setDoc(settingsRef, {
          platformName: PLATFORM_NAME,
          slogan: PLATFORM_SLOGAN,
          motto: PLATFORM_MOTTO,
          allowStudentJoinRequests: true,
          maxFailedAttempts: MAX_FAILED_ATTEMPTS,
          requireDeviceBinding: true,
          supportContact: authEmail,
          updatedAt: serverTimestamp()
        });
      }
      account = { id: user.uid, ...(await getDoc(userRef)).data() };
    } else {
      const invSnap = await getDoc(doc(db, "invites", authEmail));
      if (!invSnap.exists() || !invSnap.data().active) {
        throw new Error(`No authorized account invite for ${authEmail}. Contact INKABI MATHEMATICS 23RD Admin.`);
      }
      const inv = invSnap.data();
      const roleOk =
        (state.selectedRole === "TEACHER" && inv.role === "TEACHER") ||
        (state.selectedRole === "STUDENT" && (inv.role === "STUDENT" || inv.role === "CLASS_REP"));
      if (!roleOk) throw new Error(`Role mismatch: your invite is for ${inv.role}.`);
      if (enteredUsername && inv.username.toLowerCase() !== enteredUsername.toLowerCase()) {
        throw new Error("Username does not match your Admin-issued invite.");
      }
      await setDoc(userRef, {
        uid: user.uid,
        email: authEmail,
        username: inv.username,
        fullName: inv.fullName,
        role: inv.role,
        active: true,
        locked: false,
        failedAttempts: 0,
        registeredDeviceId: "",
        registeredDeviceName: "",
        assignedClassIds: inv.assignedClassIds || [],
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp()
      });
      account = { id: user.uid, ...(await getDoc(userRef)).data() };
    }

    // Single active device check for Students / Class Reps
    if (account.role === "STUDENT" || account.role === "CLASS_REP") {
      const dev = getDeviceIdentity();
      if (!account.registeredDeviceId) {
        await updateDoc(userRef, {
          registeredDeviceId: dev.id,
          registeredDeviceName: dev.name,
          updatedAt: serverTimestamp()
        });
        account.registeredDeviceId = dev.id;
        account.registeredDeviceName = dev.name;
      } else if (account.registeredDeviceId !== dev.id) {
        throw new Error(`Device lock: This account is bound to ${account.registeredDeviceName || "another device"}. Ask Admin for a Device Reset.`);
      }
    }

    state.account = account;
    const hashTab = (window.location.hash || "").replace("#", "");
    const allowedHash = hashTab === "classes" || hashTab === "competitions";
    state.tab = allowedHash ? hashTab : (account.role === "ADMIN" ? "overview" : "classes");
    subscribeForRole(account);
    logAction("LOGIN_SUCCESS", `PWA login verified as ${account.role}`);
  } catch (err) {
    state.authError = err?.message || "Sign-in verification failed.";
  } finally {
    state.loading = false;
    render();
  }
}

function logAction(action, details) {
  if (!db || !state.account) return;
  const ref = doc(collection(db, "activity_logs"));
  setDoc(ref, {
    actorUid: state.account.uid,
    actorName: state.account.fullName,
    actorRole: state.account.role,
    action,
    details,
    createdAt: serverTimestamp()
  }).catch(() => {});
}

function subscribeForRole(account) {
  clearSubs(state.unsubs);
  const uid = account.uid;
  const role = account.role;

  const classQuery = role === "ADMIN"
    ? collection(db, "classrooms")
    : role === "TEACHER"
      ? query(collection(db, "classrooms"), where("teacherUid", "==", uid))
      : query(collection(db, "classrooms"), where("memberUids", "array-contains", uid));

  state.unsubs.push(onSnapshot(classQuery, (snap) => {
    state.classrooms = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
    if (state.activeClass) {
      const fresh = state.classrooms.find((c) => c.id === state.activeClass.id);
      if (fresh) state.activeClass = fresh;
    }
    render();
  }));

  state.unsubs.push(onSnapshot(collection(db, "competitions"), (snap) => {
    state.competitions = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
    render();
  }));

  const msgQuery = role === "ADMIN"
    ? collection(db, "messages")
    : query(collection(db, "messages"), where("participants", "array-contains", uid));
  state.unsubs.push(onSnapshot(msgQuery, (snap) => {
    state.messages = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
    render();
  }));

  state.unsubs.push(onSnapshot(doc(db, "settings", "platform"), (snap) => {
    if (snap.exists()) state.settings = snap.data();
    render();
  }));

  if (role === "ADMIN") {
    state.unsubs.push(onSnapshot(collection(db, "users"), (snap) => {
      state.users = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
      render();
    }));
    state.unsubs.push(onSnapshot(collection(db, "invites"), (snap) => {
      state.invites = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
      render();
    }));
    state.unsubs.push(onSnapshot(collection(db, "activity_logs"), (snap) => {
      state.logs = snap.docs.map((d) => ({ id: d.id, ...d.data() })).slice(0, 20);
      render();
    }));
  }
}

function openClassroom(cls) {
  clearSubs(state.classUnsubs);
  state.activeClass = cls;
  state.classTab = "overview";
  const uid = state.account.uid;
  const role = state.account.role;

  const scoped = (sub) => {
    const col = collection(db, "classrooms", cls.id, sub);
    if (role === "ADMIN") return col;
    if (role === "TEACHER") return query(col, where("teacherUid", "==", uid));
    return query(col, where("memberUids", "array-contains", uid));
  };
  const privScoped = (sub) => {
    const col = collection(db, "classrooms", cls.id, sub);
    if (role === "ADMIN") return col;
    if (role === "TEACHER") return query(col, where("teacherUid", "==", uid));
    return query(col, where("studentUid", "==", uid));
  };

  state.classUnsubs.push(onSnapshot(scoped("materials"), (s) => { state.classMaterials = s.docs.map((d) => ({ id: d.id, ...d.data() })); render(); }));
  state.classUnsubs.push(onSnapshot(scoped("assessments"), (s) => { state.classAssessments = s.docs.map((d) => ({ id: d.id, ...d.data() })); render(); }));
  state.classUnsubs.push(onSnapshot(privScoped("marks"), (s) => { state.classMarks = s.docs.map((d) => ({ id: d.id, ...d.data() })); render(); }));
  state.classUnsubs.push(onSnapshot(scoped("announcements"), (s) => { state.classAnnouncements = s.docs.map((d) => ({ id: d.id, ...d.data() })); render(); }));
  state.classUnsubs.push(onSnapshot(privScoped("attendance"), (s) => { state.classAttendance = s.docs.map((d) => ({ id: d.id, ...d.data() })); render(); }));
  state.classUnsubs.push(onSnapshot(scoped("whiteboard_strokes"), (s) => { state.classStrokes = s.docs.map((d) => ({ id: d.id, ...d.data() })); drawWhiteboard(); }));
  render();
}

// --- Rendering ---
function render() {
  root.replaceChildren();
  if (!state.account) {
    document.body.classList.add("inkabi-dark");
    root.appendChild(renderAuth());
    return;
  }
  document.body.classList.remove("inkabi-dark");
  if (state.activeClass) {
    root.appendChild(renderClassroom());
    return;
  }
  root.appendChild(renderHeader());
  root.appendChild(renderMainContainer());
  root.appendChild(renderBottomNav());
}

function renderAuth() {
  const card = el("div", { className: "auth-card" });

  if (!state.ready) {
    card.append(
      el("h2", { text: "Finish Free Firebase Web Setup", style: "margin:0 0 8px;color:#061326;" }),
      el("div", { className: "alert alert-warn", text: "Open firebase-config.js and paste the free Web app apiKey and appId from Firebase Console (project gen-lang-client-0196461667). See DEPLOY_GUIDE.md for the 2-minute steps." }),
      el("p", { className: "muted", text: "Your Firestore database, Security Rules, and Android app are already live and shared with this PWA." })
    );
  } else if (!state.selectedRole) {
    card.append(
      el("h2", { text: "Select Your Role", style: "margin:0 0 4px;text-align:center;color:#061326;" }),
      el("p", { className: "muted", text: "Verified strictly against Firestore Security Rules.", style: "text-align:center;margin:0 0 16px;" }),
      roleButton("A", "Admin", "Protected platform administration", () => { state.selectedRole = "ADMIN"; render(); }),
      roleButton("T", "Teacher", "Assigned classrooms, live lessons & marks", () => { state.selectedRole = "TEACHER"; render(); }),
      roleButton("S", "Student", "Classes, whiteboard, results & Class Reps", () => { state.selectedRole = "STUDENT"; render(); }),
      el("p", { className: "muted", text: "7-attempt lockout • 1 active device per student", style: "text-align:center;margin:12px 0 0;font-size:12px;" })
    );
  } else {
    const emailInput = el("input", { type: "email", value: state.emailInput, placeholder: "name@example.com", oninput: (e) => { state.emailInput = e.target.value; } });
    const userInput = el("input", { type: "text", value: state.usernameInput, placeholder: "Username issued by Admin", oninput: (e) => { state.usernameInput = e.target.value; } });
    card.append(
      el("div", { className: "row space-between", style: "margin-bottom:10px;" }, [
        el("h2", { text: `${state.selectedRole} Sign-In`, style: "margin:0;color:#061326;" }),
        el("button", { className: "btn btn-outline", style: "min-height:36px;padding:4px 10px;", text: "Change", onclick: () => { state.selectedRole = null; state.authError = ""; render(); } })
      ]),
      el("div", { className: "field" }, [el("label", { text: "Authorized Email" }), emailInput]),
      el("div", { className: "field" }, [el("label", { text: "Username" }), userInput]),
      el("div", { className: "alert alert-info", text: "Verified via Google Sign-In — zero plaintext passwords stored. Email, username, role & device ID are checked against Firestore." }),
      state.authError ? el("div", { className: "alert alert-danger", text: state.authError }) : null,
      el("button", {
        className: "btn btn-primary btn-block",
        disabled: state.loading,
        text: state.loading ? "Verifying..." : "Sign in with Google",
        onclick: verifyAndEnter
      })
    );
  }

  return el("main", { className: "auth-shell" }, [
    el("img", { src: "./icons/inkabi-logo.png", alt: "INKABI MATHEMATICS 23RD Logo", className: "hero-logo" }),
    el("h1", { className: "brand-title", text: PLATFORM_NAME }),
    el("p", { className: "brand-motto", text: PLATFORM_MOTTO }),
    el("p", { className: "slogan-pill", text: PLATFORM_SLOGAN }),
    card
  ]);
}

function roleButton(letter, title, subtitle, onclick) {
  return el("button", { className: "role-card", type: "button", onclick }, [
    el("span", { className: "role-icon", text: letter }),
    el("span", {}, [
      el("div", { text: title, style: "font-weight:800;font-size:15px;" }),
      el("div", { text: subtitle, className: "muted" })
    ])
  ]);
}

function renderHeader() {
  const a = state.account;
  return el("header", { className: "app-header" }, [
    el("div", { className: "header-row" }, [
      el("img", { src: "./icons/inkabi-logo.png", alt: "Logo", className: "header-logo" }),
      el("div", { style: "flex:1;min-width:0;" }, [
        el("div", { text: PLATFORM_NAME, style: "font-size:10px;letter-spacing:1.1px;color:#E3B139;font-weight:800;" }),
        el("div", { text: a.fullName || a.username, style: "font-size:17px;font-weight:800;" }),
        el("div", { className: "row", style: "margin-top:4px;" }, [
          el("span", { className: "badge", text: a.role.replace("_", " ") }),
          el("span", { text: PLATFORM_SLOGAN, style: "font-size:11px;color:#E3B139;" })
        ])
      ]),
      el("button", {
        className: "btn btn-outline",
        style: "min-height:38px;padding:6px 12px;font-size:12px;",
        text: "Sign Out",
        onclick: async () => { await signOut(auth); }
      })
    ])
  ]);
}

function renderBottomNav() {
  const isAdmin = state.account.role === "ADMIN";
  const items = isAdmin
    ? [["overview", "Overview"], ["classes", "Classes"], ["users", "Users"], ["competitions", "Compete"], ["messages", "Inbox"]]
    : [["classes", "Classes"], ["competitions", "Compete"], ["messages", "Messages"], ["profile", "Profile"]];
  return el("nav", { className: "bottom-nav" }, items.map(([id, label]) =>
    el("button", {
      type: "button",
      className: `nav-btn ${state.tab === id ? "active" : ""}`,
      text: label,
      onclick: () => { state.tab = id; render(); }
    })
  ));
}

function renderMainContainer() {
  const box = el("main", { className: "container" });
  if (state.tab === "overview") renderOverview(box);
  else if (state.tab === "classes") renderClassesTab(box);
  else if (state.tab === "users") renderUsersTab(box);
  else if (state.tab === "competitions") renderCompetitionsTab(box);
  else if (state.tab === "messages") renderMessagesTab(box);
  else if (state.tab === "profile") renderProfileTab(box);
  return box;
}

function renderOverview(box) {
  box.append(
    el("div", { className: "stats-grid" }, [
      statCard("Classes", state.classrooms.length),
      statCard("Users", state.users.length),
      statCard("Competitions", state.competitions.length),
      statCard("Locked", state.users.filter((u) => u.locked).length)
    ]),
    el("div", { className: "card" }, [
      el("div", { className: "row space-between" }, [
        el("div", {}, [
          el("h3", { text: "System Settings", style: "margin:0;color:#061326;" }),
          el("div", { className: "muted", text: `Device lock: ${state.settings.requireDeviceBinding ? "ON" : "OFF"} • Lockout: ${state.settings.maxFailedAttempts || 7} attempts` })
        ]),
        el("button", { className: "btn btn-outline mini-btn", text: "Edit Settings", onclick: openSettingsModal })
      ]),
      el("div", { className: "muted", style: "margin-top:6px;", text: `Support: ${state.settings.supportContact || BOOTSTRAP_ADMIN_EMAIL} • Join Requests: ${state.settings.allowStudentJoinRequests ? "Allowed" : "Closed"}` })
    ]),
    el("h3", { text: "Recent User Activity" })
  );
  if (!state.logs.length) {
    box.append(el("div", { className: "card muted", text: "No activity logged yet." }));
  } else {
    state.logs.forEach((l) => box.append(el("div", { className: "card" }, [
      el("div", { text: `${l.action}: ${l.details}`, style: "font-weight:700;font-size:13px;" }),
      el("div", { text: `By ${l.actorName} (${l.actorRole})`, className: "muted" })
    ])));
  }
}

async function openSettingsModal() {
  const s = state.settings;
  const res = await openFormModal({
    title: "Platform Settings",
    subtitle: "Stored securely in Firestore (Admin write only).",
    submitLabel: "Save Settings",
    fields: [
      { name: "supportContact", label: "Support Contact Email", type: "email", value: s.supportContact || BOOTSTRAP_ADMIN_EMAIL },
      { name: "maxFailedAttempts", label: "Max Failed Attempts (3–20)", type: "number", value: s.maxFailedAttempts || 7, min: 3, max: 20, required: true },
      { name: "requireDeviceBinding", label: "Require 1 active device per student", type: "checkbox", value: Boolean(s.requireDeviceBinding), hint: "Prevents account sharing across multiple devices." },
      { name: "allowStudentJoinRequests", label: "Allow student join requests", type: "checkbox", value: Boolean(s.allowStudentJoinRequests) }
    ],
    onValidate: (v) => (v.maxFailedAttempts < 3 || v.maxFailedAttempts > 20 ? "Max attempts must be between 3 and 20." : null)
  });
  if (!res) return;
  try {
    await setDoc(doc(db, "settings", "platform"), {
      platformName: PLATFORM_NAME,
      slogan: PLATFORM_SLOGAN,
      motto: PLATFORM_MOTTO,
      supportContact: res.supportContact.slice(0, 120),
      maxFailedAttempts: res.maxFailedAttempts,
      requireDeviceBinding: res.requireDeviceBinding,
      allowStudentJoinRequests: res.allowStudentJoinRequests,
      updatedAt: serverTimestamp()
    });
    logAction("SETTINGS_UPDATED", `Device lock=${res.requireDeviceBinding}, Max fails=${res.maxFailedAttempts}`);
    showToast("Platform settings saved.");
  } catch (err) {
    showToast(err?.message || "Could not save settings.");
  }
}

function statCard(label, val) {
  return el("div", { className: "card" }, [
    el("div", { className: "stat-value", text: String(val) }),
    el("div", { className: "muted", text: label })
  ]);
}

function renderClassesTab(box) {
  const isAdmin = state.account.role === "ADMIN";
  box.append(el("div", { className: "row space-between", style: "margin-bottom:10px;" }, [
    el("h3", { text: isAdmin ? "Manage Classrooms" : "My Classrooms", style: "margin:0;" }),
    isAdmin ? el("button", { className: "btn btn-gold", text: "+ Class", onclick: () => openClassModal(null) }) : null
  ]));
  if (!state.classrooms.length) {
    box.append(el("div", { className: "card muted", text: "No classrooms available yet." }));
    return;
  }
  state.classrooms.forEach((cls) => {
    box.append(el("div", { className: "card" }, [
      el("div", { className: "row space-between" }, [
        el("div", {}, [
          el("div", { text: cls.name, style: "font-weight:800;font-size:16px;color:#061326;" }),
          el("div", { text: `${cls.grade} • ${cls.subject}`, style: "font-size:12px;color:#C48F17;font-weight:700;" })
        ]),
        cls.liveActive ? el("span", { className: "badge badge-live", text: "LIVE" }) : null
      ]),
      el("div", { className: "muted", text: `Teacher: ${cls.teacherName || "Unassigned"} • Students: ${(cls.memberUids || []).length}` }),
      cls.classRepName ? el("div", { className: "muted", text: `Class Rep: ${cls.classRepName}` }) : null,
      el("div", { className: "row", style: "margin-top:10px;" }, [
        el("button", { className: "btn btn-primary mini-btn", text: "Open Class", onclick: () => openClassroom(cls) }),
        cls.liveRoomUrl && cls.liveRoomUrl.startsWith("https://")
          ? el("button", { className: "btn btn-outline mini-btn", text: "Join Live", onclick: () => openSafeUrl(cls.liveRoomUrl) })
          : null,
        isAdmin ? el("button", { className: "btn btn-outline mini-btn", text: "Edit", onclick: () => openClassModal(cls) }) : null,
        isAdmin ? el("button", { className: "btn btn-danger mini-btn", text: "Delete", onclick: async () => {
          if (!(await openConfirmModal({ title: "Delete Classroom", message: `Delete "${cls.name}"? This cannot be undone.`, confirmLabel: "Delete", danger: true }))) return;
          await deleteDoc(doc(db, "classrooms", cls.id));
          logAction("CLASS_DELETED", cls.name);
          showToast("Class deleted.");
        } }) : null
      ])
    ]));
  });
}

async function openClassModal(existingCls) {
  const teachers = state.users.filter((u) => u.role === "TEACHER");
  const teacherOptions = [{ value: "", label: "— Unassigned —" }].concat(
    teachers.map((t) => ({ value: t.uid || t.id, label: `${t.fullName} (${t.username})` }))
  );
  const res = await openFormModal({
    title: existingCls ? "Edit Classroom" : "Create Classroom",
    subtitle: "Use a free https://meet.jit.si/... room for live video lessons.",
    submitLabel: existingCls ? "Save Changes" : "Create Class",
    fields: [
      { name: "name", label: "Class Name", value: existingCls?.name || "", placeholder: "Grade 12 Mathematics A", required: true },
      { name: "grade", label: "Grade", value: existingCls?.grade || "Grade 12", required: true },
      { name: "subject", label: "Subject", value: existingCls?.subject || "Pure Mathematics", required: true },
      { name: "scheduleText", label: "Schedule", value: existingCls?.scheduleText || "Mon & Wed 16:00" },
      { name: "description", label: "Description", type: "textarea", value: existingCls?.description || "", rows: 2 },
      { name: "teacherUid", label: "Assigned Teacher", type: "select", value: existingCls?.teacherUid || "", options: teacherOptions },
      { name: "liveRoomTitle", label: "Live Session Title", value: existingCls?.liveRoomTitle || "Live Mathematics Session" },
      { name: "liveRoomUrl", label: "Live Room URL (https://)", type: "url", value: existingCls?.liveRoomUrl || `https://meet.jit.si/inkabi-${Date.now()}`, placeholder: "https://meet.jit.si/..." }
    ]
  });
  if (!res) return;
  const chosenTeacher = teachers.find((t) => (t.uid || t.id) === res.teacherUid);
  const payload = {
    name: res.name.slice(0, 100),
    grade: res.grade.slice(0, 40),
    subject: res.subject.slice(0, 80),
    description: res.description.slice(0, 600),
    teacherUid: chosenTeacher ? (chosenTeacher.uid || chosenTeacher.id) : "",
    teacherName: chosenTeacher ? chosenTeacher.fullName.slice(0, 100) : "",
    scheduleText: res.scheduleText.slice(0, 120),
    liveRoomTitle: res.liveRoomTitle.slice(0, 120),
    liveRoomUrl: res.liveRoomUrl.slice(0, 500),
    updatedAt: serverTimestamp()
  };
  try {
    if (existingCls) {
      await updateDoc(doc(db, "classrooms", existingCls.id), payload);
      logAction("CLASS_UPDATED", payload.name);
      showToast("Classroom updated.");
    } else {
      await setDoc(doc(collection(db, "classrooms")), {
        ...payload,
        classRepUid: "",
        classRepName: "",
        memberUids: [],
        liveActive: false,
        createdByUid: state.account.uid,
        createdAt: serverTimestamp()
      });
      logAction("CLASS_CREATED", payload.name);
      showToast("Classroom created.");
    }
  } catch (err) {
    showToast(err?.message || "Failed to save classroom.");
  }
}

function renderUsersTab(box) {
  box.append(el("div", { className: "row space-between", style: "margin-bottom:10px;" }, [
    el("h3", { text: "Users & Device Locks", style: "margin:0;" }),
    el("button", { className: "btn btn-gold", text: "+ Invite", onclick: createInviteModal })
  ]));
  state.users.forEach((u) => {
    const uid = u.uid || u.id;
    const isStudentRole = u.role === "STUDENT" || u.role === "CLASS_REP";
    const isSelf = uid === state.account.uid;
    box.append(el("div", { className: "card" }, [
      el("div", { className: "row space-between" }, [
        el("div", {}, [
          el("div", { text: u.fullName, style: "font-weight:800;" }),
          el("div", { className: "muted", text: `${u.username} • ${u.email}` })
        ]),
        el("span", { className: `badge ${u.active ? "" : "badge-danger"}`, text: u.active ? u.role.replace("_", " ") : "DISABLED" })
      ]),
      isStudentRole
        ? el("div", { className: "muted", text: `Device: ${u.registeredDeviceName || "Not registered"}`, style: "margin-top:4px;" })
        : null,
      u.locked ? el("div", { className: "badge badge-danger", text: `LOCKED (${u.failedAttempts})`, style: "margin-top:6px;" }) : null,
      el("div", { className: "row", style: "margin-top:8px;" }, [
        isStudentRole
          ? el("button", { className: "btn btn-outline mini-btn", text: "Reset Device", onclick: async () => {
              await updateDoc(doc(db, "users", uid), { registeredDeviceId: "", registeredDeviceName: "", updatedAt: serverTimestamp() });
              logAction("DEVICE_RESET", u.email);
              showToast("Device reset.");
            } })
          : null,
        isStudentRole
          ? el("button", { className: "btn btn-outline mini-btn", text: u.role === "CLASS_REP" ? "Make Student" : "Make Class Rep", onclick: async () => {
              const nextRole = u.role === "CLASS_REP" ? "STUDENT" : "CLASS_REP";
              await updateDoc(doc(db, "users", uid), { role: nextRole, updatedAt: serverTimestamp() });
              logAction("ROLE_UPDATED", `${u.email} -> ${nextRole}`);
              showToast(`Updated role to ${nextRole}.`);
            } })
          : null,
        !isSelf && u.role !== "ADMIN"
          ? el("button", { className: "btn btn-outline mini-btn", text: u.active ? "Deactivate" : "Activate", onclick: async () => {
              await updateDoc(doc(db, "users", uid), { active: !u.active, updatedAt: serverTimestamp() });
              logAction("USER_STATUS", `${u.email} active=${!u.active}`);
              showToast(u.active ? "Account deactivated." : "Account activated.");
            } })
          : null,
        u.locked
          ? el("button", { className: "btn btn-gold mini-btn", text: "Unlock", onclick: async () => {
              await updateDoc(doc(db, "users", uid), { locked: false, failedAttempts: 0, updatedAt: serverTimestamp() });
              logAction("ACCOUNT_UNLOCKED", u.email);
              showToast("Account unlocked.");
            } })
          : null
      ])
    ]));
  });
  if (state.invites.length) {
    box.append(el("h3", { text: "Pending Invites" }));
    state.invites.forEach((inv) => {
      const key = (inv.email || inv.id).toLowerCase();
      box.append(el("div", { className: "card row space-between" }, [
        el("div", {}, [
          el("div", { text: `${inv.fullName} (${inv.role})`, style: "font-weight:700;" }),
          el("div", { className: "muted", text: `${inv.username} • ${inv.email}` })
        ]),
        el("button", { className: "btn btn-danger mini-btn", text: "Delete", onclick: async () => {
          if (!(await openConfirmModal({ title: "Remove Invite", message: `Remove invite for ${inv.email}?`, confirmLabel: "Delete", danger: true }))) return;
          await deleteDoc(doc(db, "invites", key));
          showToast("Invite removed.");
        } })
      ]));
    });
  }
}

async function createInviteModal() {
  const res = await openFormModal({
    title: "Authorize New User Invite",
    subtitle: "User signs in with this Google account to activate their role.",
    submitLabel: "Save Invite",
    fields: [
      { name: "email", label: "Google Email", type: "email", placeholder: "student@gmail.com", required: true },
      { name: "fullName", label: "Full Name", required: true },
      { name: "username", label: "Assigned Username", required: true },
      { name: "role", label: "Role", type: "select", value: "STUDENT", options: [
        { value: "STUDENT", label: "Student" },
        { value: "CLASS_REP", label: "Class Representative" },
        { value: "TEACHER", label: "Teacher" }
      ] }
    ]
  });
  if (!res) return;
  const email = res.email.toLowerCase();
  if (!email.includes("@")) { showToast("Enter a valid email address."); return; }
  try {
    await setDoc(doc(db, "invites", email), {
      email,
      username: res.username.slice(0, 60),
      fullName: res.fullName.slice(0, 100),
      role: res.role,
      assignedClassIds: [],
      active: true,
      createdByUid: state.account.uid,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    });
    logAction("INVITE_CREATED", `${email} (${res.role})`);
    showToast(`Invite saved for ${email}.`);
  } catch (err) {
    showToast(err?.message || "Could not create invite.");
  }
}

function renderCompetitionsTab(box) {
  const isAdmin = state.account.role === "ADMIN";
  const isStudent = state.account.role === "STUDENT" || state.account.role === "CLASS_REP";
  box.append(el("div", { className: "row space-between", style: "margin-bottom:10px;" }, [
    el("h3", { text: "Mathematics Competitions", style: "margin:0;" }),
    isAdmin ? el("button", { className: "btn btn-gold", text: "+ Competition", onclick: () => openCompetitionModal(null) }) : null
  ]));
  if (!state.competitions.length) {
    box.append(el("div", { className: "card muted", text: "No competitions posted yet." }));
    return;
  }
  state.competitions.forEach((c) => {
    const entries = state.compEntries[c.id] || [];
    const expanded = state.expandedCompId === c.id;
    const card = el("div", { className: "card" }, [
      el("div", { className: "row space-between" }, [
        el("div", { text: c.title, style: "font-weight:800;font-size:16px;" }),
        el("span", { className: `badge ${c.status === "OPEN" ? "badge-live" : ""}`, text: c.status })
      ]),
      el("div", { className: "muted", text: `${c.gradeBand} • Due: ${c.deadlineText}` }),
      el("p", { text: c.description, style: "margin:8px 0;" }),
      c.entryInstructions ? el("div", { className: "muted", text: `Instructions: ${c.entryInstructions}`, style: "margin-bottom:8px;" }) : null,
      el("div", { className: "row" }, [
        isStudent && c.status === "OPEN"
          ? el("button", { className: "btn btn-primary mini-btn", text: "Submit / Edit Entry", onclick: () => submitCompetitionEntry(c) })
          : null,
        isAdmin ? el("button", { className: "btn btn-outline mini-btn", text: expanded ? "Hide Entries" : "View Entries", onclick: () => toggleCompetitionEntries(c.id) }) : null,
        isAdmin ? el("button", { className: "btn btn-outline mini-btn", text: "Edit", onclick: () => openCompetitionModal(c) }) : null,
        isAdmin ? el("button", { className: "btn btn-danger mini-btn", text: "Remove", onclick: async () => {
          if (!(await openConfirmModal({ title: "Remove Competition", message: `Remove "${c.title}"?`, confirmLabel: "Remove", danger: true }))) return;
          await deleteDoc(doc(db, "competitions", c.id));
          showToast("Competition removed.");
        } }) : null
      ])
    ]);
    if (isAdmin && expanded) {
      if (!entries.length) {
        card.appendChild(el("div", { className: "entry-box muted", text: "No student submissions yet." }));
      } else {
        entries.forEach((en) => {
          card.appendChild(el("div", { className: "entry-box" }, [
            el("div", { className: "row space-between" }, [
              el("strong", { text: en.studentName }),
              el("span", { className: `badge ${en.status === "REVIEWED" ? "badge-live" : ""}`, text: en.status === "REVIEWED" ? `${en.score} pts` : "SUBMITTED" })
            ]),
            el("p", { text: en.solutionText, style: "margin:6px 0;font-size:13px;" }),
            en.feedback ? el("div", { className: "muted", text: `Feedback: ${en.feedback}` }) : null,
            el("div", { className: "row", style: "margin-top:6px;" }, [
              el("button", { className: "btn btn-gold mini-btn", text: en.status === "REVIEWED" ? "Update Score" : "Review & Score", onclick: () => reviewEntryModal(c.id, en) })
            ])
          ]));
        });
      }
    }
    box.append(card);
  });
}

async function submitCompetitionEntry(comp) {
  const entryRef = doc(db, "competitions", comp.id, "entries", state.account.uid);
  const prevSnap = await getDoc(entryRef).catch(() => null);
  const prev = prevSnap?.exists() ? prevSnap.data() : null;
  if (prev && prev.status === "REVIEWED") {
    showToast(`Already reviewed (${prev.score} pts). Feedback: ${prev.feedback || "Well done"}`);
    return;
  }
  const res = await openFormModal({
    title: comp.title,
    subtitle: comp.entryInstructions || "Show full mathematical working.",
    submitLabel: prev ? "Update Solution" : "Submit Entry",
    fields: [
      { name: "solutionText", label: "Your Mathematical Solution", type: "textarea", rows: 5, value: prev?.solutionText || "", required: true }
    ]
  });
  if (!res) return;
  try {
    if (prev) {
      await updateDoc(entryRef, {
        solutionText: res.solutionText.slice(0, 3000),
        updatedAt: serverTimestamp()
      });
    } else {
      await setDoc(entryRef, {
        studentUid: state.account.uid,
        studentName: state.account.fullName,
        solutionText: res.solutionText.slice(0, 3000),
        status: "SUBMITTED",
        score: 0,
        feedback: "",
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp()
      });
    }
    showToast("Competition entry saved!");
  } catch (err) {
    showToast(err?.message || "Could not submit entry.");
  }
}

async function toggleCompetitionEntries(compId) {
  if (state.expandedCompId === compId) {
    state.expandedCompId = null;
    render();
    return;
  }
  state.expandedCompId = compId;
  const { getDocs } = await import("https://www.gstatic.com/firebasejs/11.6.0/firebase-firestore.js");
  const snap = await getDocs(collection(db, "competitions", compId, "entries"));
  state.compEntries[compId] = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
  render();
}

async function reviewEntryModal(compId, entry) {
  const res = await openFormModal({
    title: `Review: ${entry.studentName}`,
    subtitle: "Assign a score and constructive feedback.",
    submitLabel: "Save Review",
    fields: [
      { name: "score", label: "Score (0–1000)", type: "number", value: entry.score || 0, min: 0, max: 1000, required: true },
      { name: "feedback", label: "Feedback", type: "textarea", rows: 3, value: entry.feedback || "" }
    ]
  });
  if (!res) return;
  try {
    await updateDoc(doc(db, "competitions", compId, "entries", entry.studentUid || entry.id), {
      status: "REVIEWED",
      score: Math.max(0, Math.min(1000, res.score)),
      feedback: res.feedback.slice(0, 500),
      updatedAt: serverTimestamp()
    });
    entry.status = "REVIEWED";
    entry.score = res.score;
    entry.feedback = res.feedback;
    showToast("Entry reviewed.");
    render();
  } catch (err) {
    showToast(err?.message || "Could not update review.");
  }
}

async function openCompetitionModal(existingComp) {
  const res = await openFormModal({
    title: existingComp ? "Edit Competition" : "Create Competition",
    submitLabel: existingComp ? "Save Changes" : "Create Competition",
    fields: [
      { name: "title", label: "Title", value: existingComp?.title || "", required: true },
      { name: "description", label: "Challenge / Overview", type: "textarea", rows: 3, value: existingComp?.description || "", required: true },
      { name: "gradeBand", label: "Grade Band", value: existingComp?.gradeBand || "Grades 8–12", required: true },
      { name: "deadlineText", label: "Deadline", value: existingComp?.deadlineText || "2027-03-31", required: true },
      { name: "entryInstructions", label: "Entry Instructions", type: "textarea", rows: 2, value: existingComp?.entryInstructions || "Show full mathematical working." },
      { name: "status", label: "Status", type: "select", value: existingComp?.status || "OPEN", options: [
        { value: "OPEN", label: "OPEN" },
        { value: "CLOSED", label: "CLOSED" }
      ] }
    ]
  });
  if (!res) return;
  const payload = {
    title: res.title.slice(0, 120),
    description: res.description.slice(0, 1500),
    gradeBand: res.gradeBand.slice(0, 60),
    deadlineText: res.deadlineText.slice(0, 80),
    entryInstructions: res.entryInstructions.slice(0, 1000),
    status: res.status,
    updatedAt: serverTimestamp()
  };
  try {
    if (existingComp) {
      await updateDoc(doc(db, "competitions", existingComp.id), payload);
      showToast("Competition updated.");
    } else {
      await setDoc(doc(collection(db, "competitions")), {
        ...payload,
        createdByUid: state.account.uid,
        createdAt: serverTimestamp()
      });
      showToast("Competition created.");
    }
  } catch (err) {
    showToast(err?.message || "Could not save competition.");
  }
}

function renderMessagesTab(box) {
  const isAdmin = state.account.role === "ADMIN";
  const canRep = isAdmin || state.account.role === "CLASS_REP";
  if (canRep) {
    box.append(el("div", { className: "tab-strip" }, [
      el("button", { className: `tab-chip ${state.msgChannel === "PRIVATE_ADMIN" ? "active" : ""}`, text: "Private Admin", onclick: () => { state.msgChannel = "PRIVATE_ADMIN"; render(); } }),
      el("button", { className: `tab-chip ${state.msgChannel === "CLASS_REP_ADMIN" ? "active" : ""}`, text: "Class Rep Channel", onclick: () => { state.msgChannel = "CLASS_REP_ADMIN"; render(); } })
    ]));
  }
  const recipientPool = state.msgChannel === "CLASS_REP_ADMIN"
    ? state.users.filter((u) => u.role === "CLASS_REP")
    : state.users.filter((u) => (u.uid || u.id) !== state.account.uid);
  const recipientSelect = isAdmin ? el("select", {}, recipientPool.length
    ? recipientPool.map((u) => el("option", { value: u.uid || u.id, text: `${u.fullName} (${u.role})` }))
    : [el("option", { value: "", text: "No eligible recipients yet" })]) : null;
  const subj = el("input", { type: "text", placeholder: "Subject" });
  const body = el("textarea", { rows: 3, placeholder: "Write your message..." });
  box.append(el("div", { className: "card" }, [
    isAdmin ? el("div", { className: "field" }, [el("label", { text: "Recipient" }), recipientSelect]) : null,
    el("div", { className: "field" }, [el("label", { text: "Subject" }), subj]),
    el("div", { className: "field" }, [el("label", { text: "Message" }), body]),
    el("button", { className: "btn btn-primary btn-block", text: "Send Message", onclick: async () => {
      if (!subj.value.trim() || !body.value.trim()) { showToast("Enter subject and message."); return; }
      let recipientUid = "ADMIN";
      let recipientName = "Admin";
      if (isAdmin) {
        const chosen = recipientPool.find((u) => (u.uid || u.id) === recipientSelect.value);
        if (!chosen) { showToast("Select a recipient first."); return; }
        recipientUid = chosen.uid || chosen.id;
        recipientName = chosen.fullName;
      }
      await setDoc(doc(collection(db, "messages")), {
        channel: state.msgChannel,
        senderUid: state.account.uid,
        senderName: state.account.fullName,
        senderRole: state.account.role,
        recipientUid,
        recipientName,
        participants: [state.account.uid, recipientUid],
        subject: subj.value.trim().slice(0, 120),
        body: body.value.trim().slice(0, 2000),
        readByRecipient: false,
        createdAt: serverTimestamp()
      });
      subj.value = "";
      body.value = "";
      showToast("Message sent.");
    } })
  ]));
  const thread = state.messages.filter((m) => m.channel === state.msgChannel);
  if (!thread.length) {
    box.append(el("div", { className: "card muted", text: "No messages in this channel yet." }));
    return;
  }
  thread.forEach((m) => {
    const canMarkRead = !m.readByRecipient && m.senderUid !== state.account.uid;
    box.append(el("div", { className: "card" }, [
      el("div", { className: "row space-between" }, [
        el("div", { text: m.subject, style: "font-weight:800;" }),
        el("span", { className: `badge ${m.readByRecipient ? "badge-live" : "badge-unread"}`, text: m.readByRecipient ? "READ" : "NEW" })
      ]),
      el("div", { className: "muted", text: `${m.senderName} (${m.senderRole}) → ${m.recipientName}` }),
      el("p", { text: m.body, style: "margin:6px 0;" }),
      canMarkRead ? el("button", { className: "btn btn-outline mini-btn", text: "Mark as Read", onclick: async () => {
        await updateDoc(doc(db, "messages", m.id), { readByRecipient: true });
        showToast("Marked as read.");
      } }) : null
    ]));
  });
}

function renderProfileTab(box) {
  const a = state.account;
  box.append(el("div", { className: "card" }, [
    el("h3", { text: a.fullName, style: "margin:0 0 4px;" }),
    el("div", { className: "badge", text: a.role.replace("_", " ") }),
    el("p", { text: `Username: ${a.username}` }),
    el("p", { text: `Email: ${a.email}` }),
    el("div", { className: "alert alert-warn", text: `Registered Device: ${a.registeredDeviceName || "Active Browser"}. Only one active device is allowed per student — contact Admin to reset.` }),
    el("button", { className: "btn btn-outline mini-btn", text: "Update Display Name", onclick: async () => {
      const res = await openFormModal({
        title: "Update Display Name",
        submitLabel: "Save Name",
        fields: [{ name: "fullName", label: "Full Name", value: a.fullName, required: true }]
      });
      if (!res) return;
      await updateDoc(doc(db, "users", a.uid), { fullName: res.fullName.slice(0, 100), updatedAt: serverTimestamp() });
      state.account.fullName = res.fullName.slice(0, 100);
      showToast("Name updated.");
      render();
    } })
  ]));
}

// --- Classroom View + Full Teacher/Admin Tools + Real-Time Whiteboard ---
function renderClassroom() {
  const cls = state.activeClass;
  const isAdmin = state.account.role === "ADMIN";
  const canManage = isAdmin || cls.teacherUid === state.account.uid;
  const wrap = el("div");
  wrap.append(el("header", { className: "app-header" }, [
    el("div", { className: "header-row" }, [
      el("button", { className: "btn btn-outline mini-btn", text: "← Back", onclick: () => { clearSubs(state.classUnsubs); state.activeClass = null; render(); } }),
      el("div", { style: "flex:1;" }, [
        el("div", { text: cls.name, style: "font-weight:800;font-size:16px;" }),
        el("div", { text: `${cls.grade} • ${cls.subject}`, style: "font-size:12px;color:#E3B139;" })
      ]),
      cls.liveActive ? el("span", { className: "badge badge-live", text: "LIVE" }) : null
    ])
  ]));

  const body = el("main", { className: "container" });
  const tabs = [["overview", "Overview"], ["whiteboard", "Whiteboard"], ["materials", "Materials"], ["tests", "Tests & Marks"], ["notices", "Notices"], ["attendance", "Attendance"], ["roster", "Students"]];
  body.append(el("div", { className: "tab-strip" }, tabs.map(([id, label]) =>
    el("button", { className: `tab-chip ${state.classTab === id ? "active" : ""}`, text: label, onclick: () => { state.classTab = id; render(); } })
  )));

  if (state.classTab === "overview") {
    body.append(el("div", { className: "card" }, [
      el("div", { className: "row space-between", style: "margin-bottom:6px;" }, [
        el("h3", { text: "Live Video Classroom", style: "margin:0;" }),
        cls.liveActive ? el("span", { className: "badge badge-live", text: "LIVE NOW" }) : el("span", { className: "badge", text: "OFFLINE" })
      ]),
      el("p", { className: "muted", text: cls.liveRoomTitle || "Scheduled Live Mathematics Session" }),
      el("div", { className: "row" }, [
        el("button", { className: "btn btn-gold", style: "flex:1;", text: "Join Live Lesson", onclick: () => openSafeUrl(cls.liveRoomUrl || `https://meet.jit.si/inkabi-math-${cls.id.slice(0, 12)}`) }),
        canManage ? el("button", { className: cls.liveActive ? "btn btn-danger mini-btn" : "btn btn-primary mini-btn", text: cls.liveActive ? "End Live" : "Go Live", onclick: async () => {
          await updateDoc(doc(db, "classrooms", cls.id), { liveActive: !cls.liveActive, updatedAt: serverTimestamp() });
          showToast(!cls.liveActive ? "Class is now LIVE!" : "Live session ended.");
        } }) : null,
        canManage ? el("button", { className: "btn btn-outline mini-btn", text: "Edit Room", onclick: () => editLiveRoomModal(cls) }) : null
      ])
    ]));
    body.append(el("div", { className: "card" }, [
      el("h3", { text: "Teacher & Info", style: "margin:0 0 6px;" }),
      el("div", { text: `Teacher: ${cls.teacherName || "Pending"}` }),
      cls.classRepName ? el("div", { className: "muted", text: `Class Rep: ${cls.classRepName}` }) : null,
      el("div", { className: "muted", text: `Schedule: ${cls.scheduleText || "TBD"}` }),
      el("div", { className: "muted", text: `Students Enrolled: ${(cls.memberUids || []).length}` }),
      cls.description ? el("p", { text: cls.description, style: "margin:8px 0 0;" }) : null
    ]));
  } else if (state.classTab === "whiteboard") {
    const canvas = el("canvas", { id: "inkabi-wb", className: "whiteboard-canvas" });
    body.append(
      el("div", { className: "card" }, [
        el("div", { className: "row space-between", style: "margin-bottom:8px;" }, [
          el("div", { className: "row" }, ["#0B2244", "#C48F17", "#B91C1C", "#15803D"].map((hex) =>
            el("button", { type: "button", "aria-label": `Color ${hex}`, className: `swatch ${state.wbColor === hex ? "active" : ""}`, style: `background:${hex};`, onclick: () => { state.wbColor = hex; render(); } })
          )),
          el("div", { className: "row" }, [[3, "S"], [6, "M"], [11, "L"]].map(([w, lbl]) =>
            el("button", { type: "button", className: `size-pill ${state.wbWidth === w ? "active" : ""}`, text: lbl, onclick: () => { state.wbWidth = w; render(); } })
          ))
        ]),
        el("div", { className: "row space-between", style: "margin-bottom:8px;" }, [
          el("button", { className: "btn btn-outline mini-btn", text: "Undo Last Stroke", onclick: undoMyLastStroke }),
          canManage ? el("button", { className: "btn btn-danger mini-btn", text: "Clear Board", onclick: clearWb }) : null
        ]),
        canvas,
        el("p", { className: "muted", text: "Draw equations with your finger or mouse. Strokes sync live across the class.", style: "margin:8px 0 0;" })
      ])
    );
    requestAnimationFrame(() => wireWhiteboard(canvas));
  } else if (state.classTab === "materials") {
    if (canManage) {
      body.append(el("div", { className: "row space-between", style: "margin-bottom:8px;" }, [
        el("h3", { text: "Study Materials", style: "margin:0;" }),
        el("button", { className: "btn btn-gold mini-btn", text: "+ Material", onclick: () => addMaterialModal(cls) })
      ]));
    }
    if (!state.classMaterials.length) body.append(el("div", { className: "card muted", text: "No study materials yet." }));
    state.classMaterials.forEach((m) => body.append(el("div", { className: "card" }, [
      el("div", { text: m.title, style: "font-weight:800;" }),
      el("div", { className: "muted", text: `${m.category} • By ${m.uploadedByName}` }),
      m.description ? el("p", { text: m.description }) : null,
      el("div", { className: "row", style: "margin-top:8px;" }, [
        m.linkUrl && m.linkUrl.startsWith("https://") ? el("button", { className: "btn btn-outline mini-btn", text: "Open Resource", onclick: () => openSafeUrl(m.linkUrl) }) : null,
        canManage ? el("button", { className: "btn btn-danger mini-btn", text: "Delete", onclick: async () => {
          await deleteDoc(doc(db, "classrooms", cls.id, "materials", m.id));
          showToast("Material deleted.");
        } }) : null
      ])
    ])));
  } else if (state.classTab === "tests") {
    if (canManage) {
      body.append(el("div", { className: "row space-between", style: "margin-bottom:8px;" }, [
        el("h3", { text: "Tests & Examinations", style: "margin:0;" }),
        el("button", { className: "btn btn-gold mini-btn", text: "+ Test / Exam", onclick: () => addAssessmentModal(cls) })
      ]));
    }
    if (!state.classAssessments.length) body.append(el("div", { className: "card muted", text: "No tests or exams posted yet." }));
    state.classAssessments.forEach((a) => body.append(el("div", { className: "card" }, [
      el("div", { className: "row space-between" }, [
        el("div", { text: `${a.title} (${a.kind})`, style: "font-weight:800;" }),
        el("span", { className: "badge", text: `${a.totalMarks} marks` })
      ]),
      el("div", { className: "muted", text: `${a.durationMinutes} min • Due: ${a.dueDateText || "TBD"}` }),
      a.instructions ? el("p", { text: a.instructions, style: "margin:6px 0;font-size:13px;" }) : null,
      canManage ? el("div", { className: "row", style: "margin-top:6px;" }, [
        el("button", { className: "btn btn-primary mini-btn", text: "+ Enter Mark", onclick: () => addOrUpdateMarkModal(cls, a, null) })
      ]) : null
    ])));
    body.append(el("h3", { text: canManage ? "Recorded Marks" : "My Private Results" }));
    if (!state.classMarks.length) body.append(el("div", { className: "card muted", text: "No marks recorded yet." }));
    state.classMarks.forEach((mk) => body.append(el("div", { className: "card row space-between" }, [
      el("div", {}, [
        el("div", { text: mk.assessmentTitle, style: "font-weight:700;" }),
        el("div", { className: "muted", text: `${mk.studentName}${mk.feedback ? ` • ${mk.feedback}` : ""}` })
      ]),
      el("div", { className: "row" }, [
        el("span", { className: "badge badge-live", text: `${mk.score}/${mk.totalMarks}` }),
        canManage ? el("button", { className: "btn btn-outline mini-btn", text: "Edit", onclick: () => addOrUpdateMarkModal(cls, { id: mk.assessmentId, title: mk.assessmentTitle, totalMarks: mk.totalMarks }, mk) }) : null
      ])
    ])));
  } else if (state.classTab === "notices") {
    if (canManage) {
      body.append(el("div", { className: "row space-between", style: "margin-bottom:8px;" }, [
        el("h3", { text: "Announcements", style: "margin:0;" }),
        el("button", { className: "btn btn-gold mini-btn", text: "+ Notice", onclick: () => addAnnouncementModal(cls) })
      ]));
    }
    if (!state.classAnnouncements.length) body.append(el("div", { className: "card muted", text: "No announcements yet." }));
    state.classAnnouncements.forEach((n) => body.append(el("div", { className: "card" }, [
      el("div", { className: "row space-between" }, [
        el("div", { text: n.title, style: "font-weight:800;" }),
        canManage ? el("button", { className: "btn btn-danger mini-btn", text: "Delete", onclick: async () => {
          await deleteDoc(doc(db, "classrooms", cls.id, "announcements", n.id));
          showToast("Announcement deleted.");
        } }) : null
      ]),
      el("p", { text: n.body }),
      el("div", { className: "muted", text: `${n.authorName} (${n.authorRole})` })
    ])));
  } else if (state.classTab === "attendance") {
    if (canManage) {
      body.append(el("div", { className: "row space-between", style: "margin-bottom:8px;" }, [
        el("h3", { text: "Attendance Register", style: "margin:0;" }),
        el("button", { className: "btn btn-gold mini-btn", text: "+ Mark Attendance", onclick: () => markAttendanceModal(cls) })
      ]));
    }
    if (!state.classAttendance.length) body.append(el("div", { className: "card muted", text: "No attendance logs yet." }));
    state.classAttendance.forEach((att) => body.append(el("div", { className: "card row space-between" }, [
      el("div", {}, [el("div", { text: att.studentName, style: "font-weight:700;" }), el("div", { className: "muted", text: att.dateKey })]),
      el("span", { className: `badge ${att.status === "PRESENT" ? "badge-live" : att.status === "ABSENT" ? "badge-danger" : ""}`, text: att.status })
    ])));
  } else if (state.classTab === "roster") {
    const members = cls.memberUids || [];
    body.append(el("div", { className: "row space-between", style: "margin-bottom:8px;" }, [
      el("h3", { text: `Enrolled Students (${members.length})`, style: "margin:0;" }),
      isAdmin ? el("button", { className: "btn btn-gold mini-btn", text: "+ Enroll Student", onclick: () => enrollStudentModal(cls) }) : null
    ]));
    if (!members.length) {
      body.append(el("div", { className: "card muted", text: "No students enrolled in this classroom yet." }));
    } else {
      members.forEach((mUid) => {
        const knownUser = state.users.find((u) => (u.uid || u.id) === mUid);
        const label = knownUser ? knownUser.fullName : (cls.classRepUid === mUid ? cls.classRepName : `Student (${mUid.slice(0, 8)})`);
        const isRep = cls.classRepUid === mUid;
        body.append(el("div", { className: "card row space-between" }, [
          el("div", {}, [
            el("div", { text: label, style: "font-weight:700;" }),
            isRep ? el("span", { className: "badge", text: "CLASS REP" }) : null
          ]),
          el("div", { className: "row" }, [
            isAdmin && !isRep ? el("button", { className: "btn btn-outline mini-btn", text: "Set Rep", onclick: async () => {
              await updateDoc(doc(db, "classrooms", cls.id), { classRepUid: mUid, classRepName: label.slice(0, 100), updatedAt: serverTimestamp() });
              if (knownUser && knownUser.role === "STUDENT") {
                await updateDoc(doc(db, "users", mUid), { role: "CLASS_REP", updatedAt: serverTimestamp() });
              }
              showToast(`${label} assigned as Class Rep.`);
            } }) : null,
            canManage ? el("button", { className: "btn btn-danger mini-btn", text: "Remove", onclick: async () => {
              if (!(await openConfirmModal({ title: "Remove Student", message: `Remove ${label} from ${cls.name}?`, confirmLabel: "Remove", danger: true }))) return;
              const nextMembers = members.filter((id) => id !== mUid);
              const patch = { memberUids: nextMembers, updatedAt: serverTimestamp() };
              if (isAdmin && isRep) { patch.classRepUid = ""; patch.classRepName = ""; }
              await updateDoc(doc(db, "classrooms", cls.id), patch);
              showToast("Student removed from class.");
            } }) : null
          ])
        ]));
      });
    }
  }

  wrap.append(body);
  return wrap;
}

async function editLiveRoomModal(cls) {
  const res = await openFormModal({
    title: "Live Room Settings",
    subtitle: "Teachers can update the free HTTPS video room and schedule.",
    submitLabel: "Save",
    fields: [
      { name: "liveRoomTitle", label: "Live Session Title", value: cls.liveRoomTitle || "" },
      { name: "liveRoomUrl", label: "Live Video URL (https://)", type: "url", value: cls.liveRoomUrl || "" },
      { name: "scheduleText", label: "Schedule", value: cls.scheduleText || "" },
      { name: "description", label: "Class Description", type: "textarea", rows: 2, value: cls.description || "" }
    ]
  });
  if (!res) return;
  await updateDoc(doc(db, "classrooms", cls.id), {
    liveRoomTitle: res.liveRoomTitle.slice(0, 120),
    liveRoomUrl: res.liveRoomUrl.slice(0, 500),
    scheduleText: res.scheduleText.slice(0, 120),
    description: res.description.slice(0, 600),
    updatedAt: serverTimestamp()
  });
  showToast("Live room updated.");
}

async function addMaterialModal(cls) {
  const res = await openFormModal({
    title: "Add Study Material",
    subtitle: "Share notes, worksheets, or past papers via secure https:// links.",
    submitLabel: "Publish",
    fields: [
      { name: "title", label: "Title", required: true },
      { name: "category", label: "Category", type: "select", value: "NOTES", options: [
        { value: "NOTES", label: "NOTES" },
        { value: "WORKSHEET", label: "WORKSHEET" },
        { value: "PAST_PAPER", label: "PAST PAPER" },
        { value: "VIDEO", label: "VIDEO LINK" }
      ] },
      { name: "linkUrl", label: "Resource URL (https://)", type: "url", placeholder: "https://drive.google.com/..." },
      { name: "description", label: "Description", type: "textarea", rows: 2 }
    ]
  });
  if (!res) return;
  await setDoc(doc(collection(db, "classrooms", cls.id, "materials")), {
    title: res.title.slice(0, 120),
    description: res.description.slice(0, 1000),
    category: res.category,
    linkUrl: res.linkUrl.slice(0, 500),
    uploadedByUid: state.account.uid,
    uploadedByName: state.account.fullName,
    teacherUid: cls.teacherUid || "",
    memberUids: (cls.memberUids || []).slice(0, 200),
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  });
  showToast("Study material added.");
}

async function addAssessmentModal(cls) {
  const res = await openFormModal({
    title: "Create Test or Examination",
    submitLabel: "Create",
    fields: [
      { name: "title", label: "Title", required: true },
      { name: "kind", label: "Type", type: "select", value: "TEST", options: [{ value: "TEST", label: "TEST" }, { value: "EXAM", label: "EXAM" }] },
      { name: "totalMarks", label: "Total Marks", type: "number", value: 50, min: 1, max: 1000, required: true },
      { name: "durationMinutes", label: "Duration (minutes)", type: "number", value: 60, min: 5, max: 600, required: true },
      { name: "dueDateText", label: "Due Date", value: "2027-02-28" },
      { name: "instructions", label: "Instructions", type: "textarea", rows: 2 }
    ]
  });
  if (!res) return;
  await setDoc(doc(collection(db, "classrooms", cls.id, "assessments")), {
    title: res.title.slice(0, 120),
    description: "",
    kind: res.kind,
    totalMarks: Math.max(1, Math.min(1000, res.totalMarks)),
    durationMinutes: Math.max(5, Math.min(600, res.durationMinutes)),
    dueDateText: res.dueDateText.slice(0, 80),
    instructions: res.instructions.slice(0, 1500),
    teacherUid: cls.teacherUid || "",
    memberUids: (cls.memberUids || []).slice(0, 200),
    createdByUid: state.account.uid,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  });
  showToast("Assessment created.");
}

async function addOrUpdateMarkModal(cls, assessment, existingMark) {
  const members = cls.memberUids || [];
  const options = members.map((mUid) => {
    const u = state.users.find((x) => (x.uid || x.id) === mUid);
    return { value: mUid, label: u ? u.fullName : (cls.classRepUid === mUid ? cls.classRepName : `Student (${mUid.slice(0, 8)})`) };
  });
  if (!existingMark && !options.length) {
    showToast("Enroll students in this class before entering marks.");
    return;
  }
  const fields = existingMark ? [] : [
    { name: "studentUid", label: "Student", type: "select", value: options[0].value, options },
    { name: "studentName", label: "Student Name (optional override)", value: options[0].label }
  ];
  fields.push(
    { name: "score", label: `Score (0–${assessment.totalMarks})`, type: "number", value: existingMark?.score ?? 0, min: 0, max: assessment.totalMarks, required: true },
    { name: "feedback", label: "Feedback", type: "textarea", rows: 2, value: existingMark?.feedback || "" }
  );
  const res = await openFormModal({
    title: existingMark ? `Update Mark: ${existingMark.studentName}` : `Enter Mark: ${assessment.title}`,
    submitLabel: "Save Mark",
    fields,
    onValidate: (v) => (v.score < 0 || v.score > assessment.totalMarks ? `Score must be between 0 and ${assessment.totalMarks}.` : null)
  });
  if (!res) return;
  if (existingMark) {
    await updateDoc(doc(db, "classrooms", cls.id, "marks", existingMark.id), {
      score: res.score,
      feedback: res.feedback.slice(0, 500),
      gradedByUid: state.account.uid,
      updatedAt: serverTimestamp()
    });
    showToast("Mark updated.");
  } else {
    const chosen = options.find((o) => o.value === res.studentUid);
    await setDoc(doc(collection(db, "classrooms", cls.id, "marks")), {
      assessmentId: assessment.id,
      assessmentTitle: assessment.title.slice(0, 120),
      studentUid: res.studentUid,
      studentName: (res.studentName || chosen?.label || "Student").slice(0, 100),
      score: res.score,
      totalMarks: Number(assessment.totalMarks),
      feedback: res.feedback.slice(0, 500),
      gradedByUid: state.account.uid,
      teacherUid: cls.teacherUid || "",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    });
    showToast("Mark recorded.");
  }
}

async function addAnnouncementModal(cls) {
  const res = await openFormModal({
    title: "Post Announcement",
    submitLabel: "Post",
    fields: [
      { name: "title", label: "Title", required: true },
      { name: "body", label: "Message", type: "textarea", rows: 4, required: true }
    ]
  });
  if (!res) return;
  await setDoc(doc(collection(db, "classrooms", cls.id, "announcements")), {
    title: res.title.slice(0, 120),
    body: res.body.slice(0, 2000),
    authorUid: state.account.uid,
    authorName: state.account.fullName,
    authorRole: state.account.role,
    teacherUid: cls.teacherUid || "",
    memberUids: (cls.memberUids || []).slice(0, 200),
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  });
  showToast("Announcement posted.");
}

async function markAttendanceModal(cls) {
  const members = cls.memberUids || [];
  if (!members.length) { showToast("Enroll students before marking attendance."); return; }
  const today = new Date().toISOString().slice(0, 10);
  const options = members.map((mUid) => {
    const u = state.users.find((x) => (x.uid || x.id) === mUid);
    return { value: mUid, label: u ? u.fullName : (cls.classRepUid === mUid ? cls.classRepName : `Student (${mUid.slice(0, 8)})`) };
  });
  const res = await openFormModal({
    title: "Mark Attendance",
    submitLabel: "Save",
    fields: [
      { name: "dateKey", label: "Date (YYYY-MM-DD)", value: today, required: true },
      { name: "studentUid", label: "Student", type: "select", value: options[0].value, options },
      { name: "studentName", label: "Student Name (optional override)", value: options[0].label },
      { name: "status", label: "Status", type: "select", value: "PRESENT", options: [
        { value: "PRESENT", label: "PRESENT" },
        { value: "LATE", label: "LATE" },
        { value: "ABSENT", label: "ABSENT" }
      ] }
    ]
  });
  if (!res) return;
  const chosen = options.find((o) => o.value === res.studentUid);
  await setDoc(doc(collection(db, "classrooms", cls.id, "attendance")), {
    dateKey: res.dateKey.slice(0, 20),
    studentUid: res.studentUid,
    studentName: (res.studentName || chosen?.label || "Student").slice(0, 100),
    status: res.status,
    markedByUid: state.account.uid,
    teacherUid: cls.teacherUid || "",
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  });
  showToast("Attendance saved.");
}

async function enrollStudentModal(cls) {
  const existing = new Set(cls.memberUids || []);
  const eligible = state.users.filter((u) => (u.role === "STUDENT" || u.role === "CLASS_REP") && !existing.has(u.uid || u.id));
  if (!eligible.length) {
    showToast("All registered students are already enrolled (invite more in Users tab).");
    return;
  }
  const res = await openFormModal({
    title: "Enroll Student",
    subtitle: `Add a student to ${cls.name}`,
    submitLabel: "Enroll",
    fields: [
      { name: "studentUid", label: "Select Student", type: "select", value: eligible[0].uid || eligible[0].id, options: eligible.map((u) => ({ value: u.uid || u.id, label: `${u.fullName} (${u.username})` })) }
    ]
  });
  if (!res) return;
  const nextMembers = [...(cls.memberUids || []), res.studentUid];
  await updateDoc(doc(db, "classrooms", cls.id), { memberUids: nextMembers, updatedAt: serverTimestamp() });
  showToast("Student enrolled.");
}

async function undoMyLastStroke() {
  if (!state.activeClass || !state.account) return;
  const mine = state.classStrokes.filter((s) => s.authorUid === state.account.uid);
  if (!mine.length) { showToast("No strokes of yours to undo."); return; }
  mine.sort((a, b) => (b.createdAt?.seconds || 0) - (a.createdAt?.seconds || 0));
  await deleteDoc(doc(db, "classrooms", state.activeClass.id, "whiteboard_strokes", mine[0].id));
  showToast("Last stroke undone.");
}

function wireWhiteboard(canvas) {
  if (!canvas) return;
  const rect = canvas.getBoundingClientRect();
  canvas.width = Math.max(300, Math.floor(rect.width));
  canvas.height = 360;
  let drawing = false;
  let pts = [];

  const getPos = (e) => {
    const r = canvas.getBoundingClientRect();
    return { x: (e.clientX - r.left) / r.width, y: (e.clientY - r.top) / r.height };
  };

  canvas.onpointerdown = (e) => {
    drawing = true;
    pts = [getPos(e)];
    canvas.setPointerCapture(e.pointerId);
  };
  canvas.onpointermove = (e) => {
    if (!drawing || pts.length > 220) return;
    pts.push(getPos(e));
    drawWhiteboard(pts);
  };
  canvas.onpointerup = async () => {
    if (!drawing) return;
    drawing = false;
    if (pts.length >= 2 && state.activeClass && state.account) {
      const encoded = pts.map((p) => `${p.x.toFixed(3)},${p.y.toFixed(3)}`).join(";").slice(0, 3900);
      await setDoc(doc(collection(db, "classrooms", state.activeClass.id, "whiteboard_strokes")), {
        authorUid: state.account.uid,
        authorName: state.account.fullName,
        colorHex: state.wbColor,
        strokeWidth: state.wbWidth,
        pointsEncoded: encoded,
        teacherUid: state.activeClass.teacherUid || "",
        memberUids: (state.activeClass.memberUids || []).slice(0, 200),
        createdAt: serverTimestamp()
      }).catch(() => {});
    }
    pts = [];
  };
  drawWhiteboard();
}

function drawWhiteboard(localPts = null) {
  const canvas = document.getElementById("inkabi-wb");
  if (!canvas) return;
  const ctx = canvas.getContext("2d");
  const w = canvas.width;
  const h = canvas.height;
  ctx.clearRect(0, 0, w, h);

  // Math grid
  ctx.strokeStyle = "#E6ECF5";
  ctx.lineWidth = 1;
  for (let x = 36; x < w; x += 36) { ctx.beginPath(); ctx.moveTo(x, 0); ctx.lineTo(x, h); ctx.stroke(); }
  for (let y = 36; y < h; y += 36) { ctx.beginPath(); ctx.moveTo(0, y); ctx.lineTo(w, y); ctx.stroke(); }

  const drawPath = (pts, color, width) => {
    if (!pts || pts.length < 2) return;
    ctx.beginPath();
    ctx.strokeStyle = color;
    ctx.lineWidth = width;
    ctx.lineCap = "round";
    ctx.lineJoin = "round";
    ctx.moveTo(pts[0].x * w, pts[0].y * h);
    for (let i = 1; i < pts.length; i++) ctx.lineTo(pts[i].x * w, pts[i].y * h);
    ctx.stroke();
  };

  state.classStrokes.forEach((s) => {
    const pts = String(s.pointsEncoded || "").split(";").map((pair) => {
      const [xs, ys] = pair.split(",");
      return { x: Number(xs), y: Number(ys) };
    }).filter((p) => Number.isFinite(p.x) && Number.isFinite(p.y));
    drawPath(pts, s.colorHex || "#0B2244", Number(s.strokeWidth || 4));
  });
  if (localPts) drawPath(localPts, state.wbColor, state.wbWidth);
}

async function clearWb() {
  if (!state.activeClass) return;
  const batch = writeBatch(db);
  state.classStrokes.slice(0, 400).forEach((s) => {
    batch.delete(doc(db, "classrooms", state.activeClass.id, "whiteboard_strokes", s.id));
  });
  await batch.commit();
  showToast("Whiteboard cleared.");
}

render();
