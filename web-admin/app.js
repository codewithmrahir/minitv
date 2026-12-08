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
  collection,
  doc,
  getDoc,
  setDoc,
  updateDoc,
  deleteDoc,
  onSnapshot,
  serverTimestamp,
  Timestamp
} from "https://www.gstatic.com/firebasejs/11.6.0/firebase-firestore.js";

const firebaseConfig = {
  apiKey: "AIzaSyDO3q6K11vETfBvYI5zFNqvyAXkTdmOBdc",
  authDomain: "gen-lang-client-0259048153.firebaseapp.com",
  projectId: "gen-lang-client-0259048153",
  storageBucket: "gen-lang-client-0259048153.firebasestorage.app",
  messagingSenderId: "291524506121",
  appId: "1:291524506121:android:65180bfc847442768ebed8"
};

const FIRESTORE_DATABASE_ID = "ai-studio-android-notworki-af1a577f-55e8-4e9d-b14e-18891b9cf957";

const ADMIN_EMAILS = [
  "codewithmrahir@gmail.com"
];

const app = initializeApp(firebaseConfig);
const auth = getAuth(app);
const db = getFirestore(app, FIRESTORE_DATABASE_ID);
const googleProvider = new GoogleAuthProvider();
googleProvider.setCustomParameters({ prompt: "select_account" });

const el = {
  authScreen: document.getElementById("authScreen"),
  adminShell: document.getElementById("adminShell"),
  protocolAlert: document.getElementById("protocolAlert"),
  authErrorBox: document.getElementById("authErrorBox"),
  btnGoogleSignIn: document.getElementById("btnGoogleSignIn"),
  btnGoogleSignInLabel: document.getElementById("btnGoogleSignInLabel"),
  adminEmailLabel: document.getElementById("adminEmailLabel"),
  btnSignOut: document.getElementById("btnSignOut"),

  sidebar: document.getElementById("sidebar"),
  btnMobileMenu: document.getElementById("btnMobileMenu"),
  navItems: Array.from(document.querySelectorAll(".nav-item[data-tab]")),
  tabPanels: Array.from(document.querySelectorAll(".tab-panel")),

  kpiTotalInstalls: document.getElementById("kpiTotalInstalls"),
  kpiActivePlans: document.getElementById("kpiActivePlans"),
  kpiUpdateSummary: document.getElementById("kpiUpdateSummary"),
  kpiUpdateMeta: document.getElementById("kpiUpdateMeta"),
  kpiBlockedCount: document.getElementById("kpiBlockedCount"),
  kpiChannelCount: document.getElementById("kpiChannelCount"),
  dashRecentUsersBody: document.getElementById("dashRecentUsersBody"),
  btnDashRefreshFeed: document.getElementById("btnDashRefreshFeed"),
  btnGoUsersAll: document.getElementById("btnGoUsersAll"),

  filterPills: Array.from(document.querySelectorAll(".pill[data-filter]")),
  inputSearchUsers: document.getElementById("inputSearchUsers"),
  btnExportCsv: document.getElementById("btnExportCsv"),
  usersTableBody: document.getElementById("usersTableBody"),

  shieldBanForm: document.getElementById("shieldBanForm"),
  inputBanTarget: document.getElementById("inputBanTarget"),
  inputBanReason: document.getElementById("inputBanReason"),
  inputBanTargetType: document.getElementById("inputBanTargetType"),
  inputBanDays: document.getElementById("inputBanDays"),
  btnBanSubmit: document.getElementById("btnBanSubmit"),
  btnUnblockAll: document.getElementById("btnUnblockAll"),
  shieldTableBody: document.getElementById("shieldTableBody"),

  customChannelForm: document.getElementById("customChannelForm"),
  customChannelsCountBadge: document.getElementById("customChannelsCountBadge"),
  inputCustomChannelEditId: document.getElementById("inputCustomChannelEditId"),
  inputCustomChannelName: document.getElementById("inputCustomChannelName"),
  inputCustomChannelCategory: document.getElementById("inputCustomChannelCategory"),
  inputCustomChannelLogo: document.getElementById("inputCustomChannelLogo"),
  inputCustomChannelStreamUrl: document.getElementById("inputCustomChannelStreamUrl"),
  inputCustomChannelDrm: document.getElementById("inputCustomChannelDrm"),
  inputCustomChannelLicense: document.getElementById("inputCustomChannelLicense"),
  inputCustomChannelHeaders: document.getElementById("inputCustomChannelHeaders"),
  btnAddCustomChannel: document.getElementById("btnAddCustomChannel"),
  btnCancelCustomChannelEdit: document.getElementById("btnCancelCustomChannelEdit"),
  customChannelsListWrap: document.getElementById("customChannelsListWrap"),

  feedForm: document.getElementById("feedForm"),
  inputIncludeDefaultFeed: document.getElementById("inputIncludeDefaultFeed"),
  inputChannelFeedUrl: document.getElementById("inputChannelFeedUrl"),
  addPlaylistForm: document.getElementById("addPlaylistForm"),
  inputPlaylistName: document.getElementById("inputPlaylistName"),
  inputPlaylistUrl: document.getElementById("inputPlaylistUrl"),
  btnAddPlaylist: document.getElementById("btnAddPlaylist"),
  playlistsTableBody: document.getElementById("playlistsTableBody"),
  btnReloadChannels: document.getElementById("btnReloadChannels"),
  channelsSummaryLabel: document.getElementById("channelsSummaryLabel"),
  inputSearchChannels: document.getElementById("inputSearchChannels"),
  channelsTableBody: document.getElementById("channelsTableBody"),

  playerForm: document.getElementById("playerForm"),
  inputPlayerAutoRetry: document.getElementById("inputPlayerAutoRetry"),
  inputPlayerQuality: document.getElementById("inputPlayerQuality"),
  inputPlayerUserAgent: document.getElementById("inputPlayerUserAgent"),

  appUpdateForm: document.getElementById("appUpdateForm"),
  inputUpdateEnabled: document.getElementById("inputUpdateEnabled"),
  inputUpdateForce: document.getElementById("inputUpdateForce"),
  inputTargetVersionCode: document.getElementById("inputTargetVersionCode"),
  inputTargetVersionName: document.getElementById("inputTargetVersionName"),
  inputUpdateTitle: document.getElementById("inputUpdateTitle"),
  inputUpdateButtonText: document.getElementById("inputUpdateButtonText"),
  inputUpdateUrl: document.getElementById("inputUpdateUrl"),
  inputUpdateWhatsNew: document.getElementById("inputUpdateWhatsNew"),
  inputUpdateMessage: document.getElementById("inputUpdateMessage"),
  appUpdateStatusText: document.getElementById("appUpdateStatusText"),
  btnDisableAppUpdate: document.getElementById("btnDisableAppUpdate"),
  btnSaveAppUpdate: document.getElementById("btnSaveAppUpdate"),
  appManageTableBody: document.getElementById("appManageTableBody"),

  noticeForm: document.getElementById("noticeForm"),
  inputNoticeEnabled: document.getElementById("inputNoticeEnabled"),
  inputNoticeText: document.getElementById("inputNoticeText"),

  settingsForm: document.getElementById("settingsForm"),
  inputLockEnabled: document.getElementById("inputLockEnabled"),
  settingsStatusText: document.getElementById("settingsStatusText"),
  btnSaveSettings: document.getElementById("btnSaveSettings"),

  toast: document.getElementById("toast")
};

const DEFAULT_SETTINGS = {
  planName: "1 Month Premium",
  planPriceInr: 100,
  planDurationDays: 30,
  upiId: "",
  upiMerchantName: "MiniTV Premium",
  lockEnabled: false,
  noticeEnabled: false,
  noticeText: "",
  channelFeedUrl: "",
  includeDefaultFeed: false,
  playerAutoRetry: true,
  playerDefaultQuality: "Auto",
  playerUserAgent: "",
  updateEnabled: false,
  updateVersionCode: 1,
  updateVersionName: "1.0",
  updateForce: false,
  updateTitle: "Update Available",
  updateWhatsNew: "",
  updateMessage: "",
  updateUrl: "",
  updateButtonText: "UPDATE NOW"
};

let currentAdminUser = null;
let allUsers = [];
let blockedEntries = [];
let allPlaylists = [];
let allCustomChannels = [];
let liveChannels = [];
let feedPreviewErrors = [];
let currentFilter = "all";
let targetVersionCode = 1;
let currentSettings = { ...DEFAULT_SETTINGS };
let lastFeedSignature = "";
let toastTimer = null;
let unsubscribers = [];

if (window.location.protocol === "file:") {
  el.protocolAlert.classList.remove("hidden");
}

function showToast(msg) {
  el.toast.textContent = msg;
  el.toast.classList.remove("hidden");
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => el.toast.classList.add("hidden"), 3200);
}

function showAuthError(msg) {
  el.authErrorBox.textContent = msg;
  el.authErrorBox.classList.remove("hidden");
}

function clearAuthError() {
  el.authErrorBox.textContent = "";
  el.authErrorBox.classList.add("hidden");
}

function switchTab(tabKey) {
  el.navItems.forEach((btn) => btn.classList.toggle("active", btn.dataset.tab === tabKey));
  el.tabPanels.forEach((panel) => panel.classList.toggle("active", panel.id === `tab-${tabKey}`));
  el.sidebar.classList.remove("open");
}

function toMillis(val) {
  if (!val) return 0;
  if (typeof val === "number") return Number.isFinite(val) ? val : 0;
  if (typeof val.toMillis === "function") return val.toMillis();
  if (val instanceof Date) return val.getTime();
  if (typeof val.seconds === "number") return val.seconds * 1000;
  return 0;
}

function formatDateTime(val) {
  const ms = toMillis(val);
  if (!ms) return "—";
  return new Date(ms).toLocaleString("en-GB", {
    day: "2-digit",
    month: "short",
    year: "numeric",
    hour: "numeric",
    minute: "2-digit",
    hour12: true
  });
}

function clampInt(val, min, max, fallback) {
  const num = Math.round(Number(val));
  if (!Number.isFinite(num)) return fallback;
  return Math.max(min, Math.min(max, num));
}

function sanitizeDocId(raw) {
  return String(raw || "").trim().replace(/[^a-zA-Z0-9_-]/g, "_").slice(0, 128);
}

function isPlanActive(u) {
  if (u.planStatus !== "active") return false;
  const expMs = toMillis(u.planExpiresAt);
  return expMs === 0 || expMs > Date.now();
}

function isUserUpdated(u) {
  return Number(u.appVersionCode || 1) >= targetVersionCode;
}

function buildValidSettingsPayload(merged) {
  return {
    planName: String(merged.planName || "1 Month Premium").trim().slice(0, 64) || "1 Month Premium",
    planPriceInr: clampInt(merged.planPriceInr, 0, 100000, 100),
    planDurationDays: clampInt(merged.planDurationDays, 1, 3650, 30),
    upiId: String(merged.upiId || "").trim().slice(0, 100),
    upiMerchantName: String(merged.upiMerchantName || "MiniTV Premium").trim().slice(0, 80),
    lockEnabled: Boolean(merged.lockEnabled),
    noticeEnabled: Boolean(merged.noticeEnabled),
    noticeText: String(merged.noticeText || "").trim().slice(0, 500),
    channelFeedUrl: String(merged.channelFeedUrl || "").trim().slice(0, 400),
    includeDefaultFeed: Boolean(merged.includeDefaultFeed),
    playerAutoRetry: Boolean(merged.playerAutoRetry),
    playerDefaultQuality: String(merged.playerDefaultQuality || "Auto").trim().slice(0, 24) || "Auto",
    playerUserAgent: String(merged.playerUserAgent || "").trim().slice(0, 250),
    updateEnabled: Boolean(merged.updateEnabled),
    updateVersionCode: clampInt(merged.updateVersionCode, 1, 1000000, 1),
    updateVersionName: String(merged.updateVersionName || "1.0").trim().slice(0, 32) || "1.0",
    updateForce: Boolean(merged.updateForce),
    updateTitle: String(merged.updateTitle || "Update Available").trim().slice(0, 80),
    updateWhatsNew: String(merged.updateWhatsNew || "").trim().slice(0, 500),
    updateMessage: String(merged.updateMessage || "").trim().slice(0, 500),
    updateUrl: String(merged.updateUrl || "").trim().slice(0, 400),
    updateButtonText: String(merged.updateButtonText || "UPDATE NOW").trim().slice(0, 40),
    updatedAt: serverTimestamp()
  };
}

async function persistSettings(partial, feedbackMsg) {
  const merged = { ...currentSettings, ...partial };
  const payload = buildValidSettingsPayload(merged);
  await setDoc(doc(db, "settings", "app_config"), payload);
  showToast(feedbackMsg);
}

function stopRealtimeListeners() {
  for (const unsub of unsubscribers) {
    try {
      unsub();
    } catch {
      // ignore cleanup error
    }
  }
  unsubscribers = [];
}

function startRealtimeListeners() {
  stopRealtimeListeners();

  unsubscribers.push(
    onSnapshot(
      doc(db, "settings", "app_config"),
      (snap) => {
        if (snap.exists()) {
          currentSettings = { ...DEFAULT_SETTINGS, ...snap.data() };
        } else {
          currentSettings = { ...DEFAULT_SETTINGS };
        }
        targetVersionCode = Math.max(1, Number(currentSettings.updateVersionCode || 1));
        const activeFormFocused =
          document.activeElement &&
          ["INPUT", "TEXTAREA", "SELECT"].includes(document.activeElement.tagName);
        if (!activeFormFocused) {
          syncFormsFromSettings();
        }
        renderAll();
        maybeRefreshChannels();
      },
      (err) => showToast(`Settings sync error: ${err.message}`)
    )
  );

  unsubscribers.push(
    onSnapshot(
      collection(db, "playlists"),
      (snap) => {
        allPlaylists = snap.docs
          .map((d) => ({ id: d.id, ...d.data() }))
          .sort((a, b) => toMillis(b.createdAt) - toMillis(a.createdAt));
        renderAll();
        maybeRefreshChannels();
      },
      (err) => showToast(`Playlists sync error: ${err.message}`)
    )
  );

  unsubscribers.push(
    onSnapshot(
      collection(db, "users"),
      (snap) => {
        allUsers = snap.docs
          .map((d) => ({ userId: d.id, ...d.data() }))
          .sort(
            (a, b) =>
              toMillis(b.lastActiveAt || b.updatedAt) -
              toMillis(a.lastActiveAt || a.updatedAt)
          );
        renderAll();
      },
      (err) => showToast(`Users sync error: ${err.message}`)
    )
  );

  unsubscribers.push(
    onSnapshot(
      collection(db, "blocked_devices"),
      (snap) => {
        blockedEntries = snap.docs
          .map((d) => ({ id: d.id, ...d.data() }))
          .sort((a, b) => toMillis(b.bannedAt || b.updatedAt) - toMillis(a.bannedAt || a.updatedAt));
        renderAll();
      },
      (err) => showToast(`Security Shield sync error: ${err.message}`)
    )
  );

  unsubscribers.push(
    onSnapshot(
      collection(db, "custom_channels"),
      (snap) => {
        allCustomChannels = snap.docs
          .map((d) => ({ id: d.id, ...d.data() }))
          .sort((a, b) => {
            const orderDiff = (Number(a.sortOrder) || 0) - (Number(b.sortOrder) || 0);
            if (orderDiff !== 0) return orderDiff;
            return toMillis(b.createdAt) - toMillis(a.createdAt);
          });
        renderAll();
      },
      (err) => showToast(`Custom channels sync error: ${err.message}`)
    )
  );
}

function syncFormsFromSettings() {
  el.inputLockEnabled.checked = Boolean(currentSettings.lockEnabled);

  el.inputNoticeEnabled.checked = Boolean(currentSettings.noticeEnabled);
  el.inputNoticeText.value = currentSettings.noticeText || "";

  el.inputIncludeDefaultFeed.checked = Boolean(currentSettings.includeDefaultFeed);
  el.inputChannelFeedUrl.value = currentSettings.channelFeedUrl || "";

  el.inputPlayerAutoRetry.checked = Boolean(currentSettings.playerAutoRetry);
  el.inputPlayerQuality.value = currentSettings.playerDefaultQuality || "Auto";
  el.inputPlayerUserAgent.value = currentSettings.playerUserAgent || "";

  el.inputUpdateEnabled.checked = Boolean(currentSettings.updateEnabled);
  el.inputUpdateForce.checked = Boolean(currentSettings.updateForce);
  el.inputTargetVersionCode.value = String(currentSettings.updateVersionCode || 1);
  el.inputTargetVersionName.value = currentSettings.updateVersionName || "1.0";
  el.inputUpdateTitle.value = currentSettings.updateTitle || "";
  el.inputUpdateButtonText.value = currentSettings.updateButtonText || "UPDATE NOW";
  el.inputUpdateUrl.value = currentSettings.updateUrl || "";
  el.inputUpdateWhatsNew.value = currentSettings.updateWhatsNew || "";
  el.inputUpdateMessage.value = currentSettings.updateMessage || "";
  el.appUpdateStatusText.textContent = currentSettings.updateEnabled
    ? `Status: ACTIVE — Pushing v${currentSettings.updateVersionName || "1.0"} (Code ${currentSettings.updateVersionCode || 1})${currentSettings.updateForce ? " [FORCED]" : " [Optional]"}`
    : "Status: Update Popup Off";
}

function getActiveFeedUrls() {
  const urls = [];
  if (currentSettings.includeDefaultFeed && /^https?:\/\//i.test(currentSettings.channelFeedUrl || "")) {
    urls.push(currentSettings.channelFeedUrl.trim());
  }
  for (const pl of allPlaylists) {
    if (pl.enabled && pl.url && /^https?:\/\//i.test(pl.url.trim())) {
      const u = pl.url.trim();
      if (!urls.includes(u)) urls.push(u);
    }
  }
  return urls;
}

function maybeRefreshChannels() {
  const sig = getActiveFeedUrls().join("|");
  if (sig !== lastFeedSignature) {
    lastFeedSignature = sig;
    fetchLiveChannels();
  }
}

function parseChannelsFromText(raw) {
  const trimmed = (raw || "").trim();
  if (!trimmed) return [];
  if (trimmed.startsWith("[") || trimmed.startsWith("{")) {
    const parsed = JSON.parse(trimmed);
    const list = Array.isArray(parsed) ? parsed : (parsed.channels || parsed.data || []);
    return list
      .filter((item) => item && (item.name || item.title))
      .map((item) => ({
        name: String(item.name || item.title),
        category: String(item.category || item.group || "All"),
        serverCount: Array.isArray(item.servers) ? item.servers.length : 1,
        drm: item.drmScheme || item.drm || "None"
      }));
  }

  const lines = trimmed.split(/\r?\n/);
  const result = [];
  let pending = null;
  for (const line of lines) {
    const l = line.trim();
    if (!l) continue;
    if (l.startsWith("#EXTINF")) {
      const catMatch = l.match(/group-title="([^"]*)"/i);
      const commaIdx = l.lastIndexOf(",");
      const name = commaIdx >= 0 ? l.slice(commaIdx + 1).trim() : "Channel";
      pending = {
        name: name || "Channel",
        category: catMatch && catMatch[1] ? catMatch[1] : "All",
        serverCount: 1,
        drm: "None"
      };
    } else if (!l.startsWith("#") && pending) {
      result.push(pending);
      pending = null;
    }
  }
  return result;
}

async function fetchLiveChannels() {
  const activeUrls = getActiveFeedUrls();
  if (activeUrls.length === 0) {
    liveChannels = [];
    feedPreviewErrors = [];
    renderAll();
    return;
  }

  const channels = [];
  const errors = [];
  for (const url of activeUrls) {
    try {
      const res = await fetch(url, { cache: "no-store" });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      const text = await res.text();
      channels.push(...parseChannelsFromText(text));
    } catch (err) {
      errors.push(`${url}: ${err.message}`);
    }
  }
  liveChannels = channels;
  feedPreviewErrors = errors;
  renderAll();
}

function renderAll() {
  const total = allUsers.length;
  const activeCount = allUsers.filter((u) => isPlanActive(u)).length;
  const updatedCount = allUsers.filter((u) => isUserUpdated(u)).length;
  const outdatedCount = Math.max(0, total - updatedCount);

  el.kpiTotalInstalls.textContent = String(total);
  el.kpiActivePlans.textContent = String(activeCount);
  el.kpiUpdateSummary.textContent = `${updatedCount} / ${outdatedCount}`;
  el.kpiUpdateMeta.textContent = `Updated vs Outdated (vCode ${targetVersionCode}+)`;
  const activeCustomCount = allCustomChannels.filter((c) => c.enabled !== false).length;
  el.kpiBlockedCount.textContent = String(blockedEntries.length);
  el.kpiChannelCount.textContent = String(activeCustomCount + liveChannels.length);

  renderDashboardRecentUsers();
  renderUsersTable();
  renderShieldTable();
  renderAppManageTable();
  renderCustomChannelsList();
  renderPlaylistsTable();
  renderChannelsTable();
}

function renderDashboardRecentUsers() {
  el.dashRecentUsersBody.innerHTML = "";
  if (allUsers.length === 0) {
    const tr = document.createElement("tr");
    const td = document.createElement("td");
    td.colSpan = 4;
    td.className = "empty-cell";
    td.textContent = "No users registered yet. Users appear here automatically once they sign in with Google in MiniTV.";
    tr.appendChild(td);
    el.dashRecentUsersBody.appendChild(tr);
    return;
  }

  for (const u of allUsers.slice(0, 10)) {
    const tr = document.createElement("tr");

    const tdUser = document.createElement("td");
    const n = document.createElement("div");
    n.className = "cell-title";
    n.textContent = u.displayName || "MiniTV User";
    const idSub = document.createElement("div");
    idSub.className = "cell-sub";
    idSub.textContent = u.email || u.userId || "—";
    tdUser.append(n, idSub);

    const tdPhone = document.createElement("td");
    tdPhone.textContent = u.deviceModel || "Android Device";

    const tdDev = document.createElement("td");
    const code = document.createElement("code");
    code.textContent = u.deviceId || "—";
    tdDev.appendChild(code);

    const tdSeen = document.createElement("td");
    tdSeen.className = "cell-sub";
    tdSeen.textContent = formatDateTime(u.lastActiveAt || u.updatedAt);

    tr.append(tdUser, tdPhone, tdDev, tdSeen);
    el.dashRecentUsersBody.appendChild(tr);
  }
}

function renderUsersTable() {
  const q = el.inputSearchUsers.value.trim().toLowerCase();
  const filtered = allUsers.filter((u) => {
    const active = isPlanActive(u);
    const updated = isUserUpdated(u);
    if (currentFilter === "active" && !active) return false;
    if (currentFilter === "locked" && active) return false;
    if (currentFilter === "outdated" && updated) return false;
    if (!q) return true;
    return [u.displayName, u.email, u.userId, u.deviceId, u.deviceModel, u.appVersionName]
      .filter(Boolean)
      .join(" ")
      .toLowerCase()
      .includes(q);
  });

  el.usersTableBody.innerHTML = "";
  if (filtered.length === 0) {
    const tr = document.createElement("tr");
    const td = document.createElement("td");
    td.colSpan = 6;
    td.className = "empty-cell";
    td.textContent = allUsers.length === 0
      ? "No registered users yet. Users appear automatically after signing in with Google in MiniTV."
      : "No users match the filter/search.";
    tr.appendChild(td);
    el.usersTableBody.appendChild(tr);
    return;
  }

  for (const u of filtered) {
    const tr = document.createElement("tr");

    const tdUser = document.createElement("td");
    const nameEl = document.createElement("div");
    nameEl.className = "cell-title";
    nameEl.textContent = u.displayName || "MiniTV User";
    const emailSub = document.createElement("div");
    emailSub.className = "cell-sub";
    emailSub.textContent = u.email || u.userId || "—";
    tdUser.append(nameEl, emailSub);

    const tdDevice = document.createElement("td");
    const phoneEl = document.createElement("div");
    phoneEl.className = "cell-title";
    phoneEl.textContent = `${u.deviceModel || "Device"} • Android ${u.androidVersion || "?"}`;
    const devRow = document.createElement("div");
    devRow.className = "device-row";
    const devCode = document.createElement("code");
    devCode.textContent = u.deviceId || "Unknown";
    const copyBtn = document.createElement("button");
    copyBtn.type = "button";
    copyBtn.className = "copy-btn";
    copyBtn.textContent = "Copy ID";
    copyBtn.addEventListener("click", async () => {
      const val = u.deviceId || u.userId || "";
      try {
        await navigator.clipboard.writeText(val);
        showToast("Copied Device ID");
      } catch {
        showToast(val);
      }
    });
    devRow.append(devCode, copyBtn);
    tdDevice.append(phoneEl, devRow);

    const tdVer = document.createElement("td");
    const updated = isUserUpdated(u);
    const updBadge = document.createElement("span");
    updBadge.className = `badge ${updated ? "badge-sky" : "badge-rose"}`;
    updBadge.textContent = updated ? "Updated" : "Outdated";
    const verSub = document.createElement("div");
    verSub.className = "cell-sub";
    verSub.textContent = `v${u.appVersionName || "1.0"} (Code ${u.appVersionCode || 1})`;
    tdVer.append(updBadge, verSub);

    const tdPlan = document.createElement("td");
    const active = isPlanActive(u);
    const badge = document.createElement("span");
    if (active) {
      badge.className = "badge badge-green";
      badge.textContent = "ACTIVE";
    } else {
      badge.className = "badge badge-amber";
      badge.textContent = "LOCKED";
    }
    tdPlan.appendChild(badge);

    const tdActive = document.createElement("td");
    tdActive.className = "cell-sub";
    tdActive.textContent = formatDateTime(u.lastActiveAt || u.updatedAt);

    const tdActions = document.createElement("td");
    const grp = document.createElement("div");
    grp.className = "action-group";

    const btnActivate = document.createElement("button");
    btnActivate.type = "button";
    btnActivate.className = "btn btn-crimson-outline btn-sm";
    btnActivate.textContent = "ACTIVE";
    btnActivate.addEventListener("click", () => handleActivateUser(u, btnActivate));

    const btnLock = document.createElement("button");
    btnLock.type = "button";
    btnLock.className = "btn btn-outline btn-sm";
    btnLock.textContent = "LOCK";
    btnLock.addEventListener("click", () => handleLockUser(u, btnLock));

    const btnBan = document.createElement("button");
    btnBan.type = "button";
    btnBan.className = "btn btn-outline btn-sm";
    btnBan.textContent = "BAN";
    btnBan.addEventListener("click", () => quickBanUser(u));

    const btnRemove = document.createElement("button");
    btnRemove.type = "button";
    btnRemove.className = "btn btn-outline btn-sm";
    btnRemove.textContent = "REMOVE";
    btnRemove.addEventListener("click", () => handleDeleteUser(u, btnRemove));

    grp.append(btnActivate, btnLock, btnBan, btnRemove);
    tdActions.appendChild(grp);

    tr.append(tdUser, tdDevice, tdVer, tdPlan, tdActive, tdActions);
    el.usersTableBody.appendChild(tr);
  }
}

function renderShieldTable() {
  el.shieldTableBody.innerHTML = "";
  if (blockedEntries.length === 0) {
    const tr = document.createElement("tr");
    const td = document.createElement("td");
    td.colSpan = 6;
    td.className = "empty-cell";
    td.textContent = "No blocked accounts or devices in Security Shield.";
    tr.appendChild(td);
    el.shieldTableBody.appendChild(tr);
    return;
  }

  for (const entry of blockedEntries) {
    const tr = document.createElement("tr");

    const tdTarget = document.createElement("td");
    tdTarget.className = "cell-title";
    tdTarget.textContent = entry.targetValue || entry.id;

    const tdType = document.createElement("td");
    const typeBadge = document.createElement("span");
    typeBadge.className = "badge badge-rose";
    typeBadge.textContent = entry.targetType === "uid" ? "User UID" : "Device ID";
    tdType.appendChild(typeBadge);

    const tdReason = document.createElement("td");
    tdReason.textContent = entry.reason || "Blocked by admin";

    const tdDur = document.createElement("td");
    tdDur.className = "cell-sub";
    tdDur.textContent = entry.durationDays > 0 ? `${entry.durationDays} day(s)` : "Permanent";

    const tdExp = document.createElement("td");
    tdExp.textContent = entry.durationDays > 0 && entry.expiresAt
      ? formatDateTime(entry.expiresAt)
      : "Never";

    const tdAction = document.createElement("td");
    const btnUnblock = document.createElement("button");
    btnUnblock.type = "button";
    btnUnblock.className = "btn btn-outline btn-sm";
    btnUnblock.textContent = "Unblock";
    btnUnblock.addEventListener("click", async () => {
      btnUnblock.disabled = true;
      try {
        await deleteDoc(doc(db, "blocked_devices", entry.id));
        showToast(`Unblocked ${entry.targetValue || entry.id}`);
      } catch (err) {
        showToast(`Unblock failed: ${err.message}`);
      } finally {
        btnUnblock.disabled = false;
      }
    });
    tdAction.appendChild(btnUnblock);

    tr.append(tdTarget, tdType, tdReason, tdDur, tdExp, tdAction);
    el.shieldTableBody.appendChild(tr);
  }
}

function renderAppManageTable() {
  el.appManageTableBody.innerHTML = "";
  if (allUsers.length === 0) {
    const tr = document.createElement("tr");
    const td = document.createElement("td");
    td.colSpan = 5;
    td.className = "empty-cell";
    td.textContent = "No user telemetry recorded yet.";
    tr.appendChild(td);
    el.appManageTableBody.appendChild(tr);
    return;
  }

  for (const u of allUsers) {
    const tr = document.createElement("tr");
    const tdUser = document.createElement("td");
    tdUser.textContent = `${u.displayName || "User"} (${u.email || u.userId || "—"})`;

    const tdDev = document.createElement("td");
    const phone = document.createElement("div");
    phone.textContent = u.deviceModel || "Device";
    const code = document.createElement("code");
    code.textContent = u.deviceId || "—";
    tdDev.append(phone, code);

    const tdVer = document.createElement("td");
    tdVer.textContent = `v${u.appVersionName || "1.0"} (Code ${u.appVersionCode || 1})`;

    const tdState = document.createElement("td");
    const updated = isUserUpdated(u);
    const badge = document.createElement("span");
    badge.className = `badge ${updated ? "badge-sky" : "badge-rose"}`;
    badge.textContent = updated ? "Updated" : "Outdated";
    tdState.appendChild(badge);

    const tdSeen = document.createElement("td");
    tdSeen.className = "cell-sub";
    tdSeen.textContent = formatDateTime(u.lastActiveAt || u.updatedAt);

    tr.append(tdUser, tdDev, tdVer, tdState, tdSeen);
    el.appManageTableBody.appendChild(tr);
  }
}

function renderPlaylistsTable() {
  el.playlistsTableBody.innerHTML = "";
  if (allPlaylists.length === 0) {
    const tr = document.createElement("tr");
    const td = document.createElement("td");
    td.colSpan = 4;
    td.className = "empty-cell";
    td.textContent = "No custom playlists added yet. Add a JSON or M3U URL above.";
    tr.appendChild(td);
    el.playlistsTableBody.appendChild(tr);
    return;
  }

  for (const pl of allPlaylists) {
    const tr = document.createElement("tr");

    const tdName = document.createElement("td");
    tdName.className = "cell-title";
    tdName.textContent = pl.name || "Playlist";

    const tdUrl = document.createElement("td");
    const code = document.createElement("code");
    code.textContent = pl.url || "";
    tdUrl.appendChild(code);

    const tdStatus = document.createElement("td");
    const badge = document.createElement("span");
    badge.className = `badge ${pl.enabled ? "badge-green" : "badge-amber"}`;
    badge.textContent = pl.enabled ? "ACTIVE" : "DISABLED";
    tdStatus.appendChild(badge);

    const tdAct = document.createElement("td");
    const grp = document.createElement("div");
    grp.className = "action-group";

    const btnToggle = document.createElement("button");
    btnToggle.type = "button";
    btnToggle.className = "btn btn-outline btn-sm";
    btnToggle.textContent = pl.enabled ? "Disable" : "Enable";
    btnToggle.addEventListener("click", async () => {
      btnToggle.disabled = true;
      try {
        await updateDoc(doc(db, "playlists", pl.id), {
          enabled: !pl.enabled,
          updatedAt: serverTimestamp()
        });
        showToast(`${pl.name} ${pl.enabled ? "disabled" : "enabled"}`);
      } catch (err) {
        showToast(`Update failed: ${err.message}`);
      } finally {
        btnToggle.disabled = false;
      }
    });

    const btnRemove = document.createElement("button");
    btnRemove.type = "button";
    btnRemove.className = "btn btn-crimson-outline btn-sm";
    btnRemove.textContent = "Remove";
    btnRemove.addEventListener("click", async () => {
      btnRemove.disabled = true;
      try {
        await deleteDoc(doc(db, "playlists", pl.id));
        showToast(`Removed ${pl.name}`);
      } catch (err) {
        showToast(`Remove failed: ${err.message}`);
      } finally {
        btnRemove.disabled = false;
      }
    });

    grp.append(btnToggle, btnRemove);
    tdAct.appendChild(grp);
    tr.append(tdName, tdUrl, tdStatus, tdAct);
    el.playlistsTableBody.appendChild(tr);
  }
}

function formatDrmLabel(scheme) {
  const s = String(scheme || "").trim().toLowerCase();
  if (s === "clearkey") return "ClearKey";
  if (s === "widevine") return "Widevine";
  if (s === "playready") return "PlayReady";
  return "No DRM";
}

function resetCustomChannelForm() {
  el.inputCustomChannelEditId.value = "";
  el.inputCustomChannelName.value = "";
  el.inputCustomChannelCategory.value = "";
  el.inputCustomChannelLogo.value = "";
  el.inputCustomChannelStreamUrl.value = "";
  el.inputCustomChannelDrm.value = "";
  el.inputCustomChannelLicense.value = "";
  el.inputCustomChannelHeaders.value = "";
  el.btnAddCustomChannel.textContent = "+ Add Custom Channel";
  el.btnCancelCustomChannelEdit.classList.add("hidden");
}

function startEditCustomChannel(ch) {
  el.inputCustomChannelEditId.value = ch.id || "";
  el.inputCustomChannelName.value = ch.name || "";
  el.inputCustomChannelCategory.value = ch.category || "";
  el.inputCustomChannelLogo.value = ch.logoUrl || "";
  el.inputCustomChannelStreamUrl.value = ch.streamUrl || "";
  el.inputCustomChannelDrm.value = ch.drmScheme || "";
  el.inputCustomChannelLicense.value = ch.drmLicense || "";
  el.inputCustomChannelHeaders.value = ch.headersRaw || "";
  el.btnAddCustomChannel.textContent = "Save Custom Channel";
  el.btnCancelCustomChannelEdit.classList.remove("hidden");
  el.inputCustomChannelName.focus();
}

function renderCustomChannelsList() {
  if (!el.customChannelsListWrap || !el.customChannelsCountBadge) return;
  el.customChannelsCountBadge.textContent = `${allCustomChannels.length} custom`;
  el.customChannelsListWrap.innerHTML = "";

  if (allCustomChannels.length === 0) {
    const empty = document.createElement("div");
    empty.className = "custom-empty-box";
    empty.textContent = "No custom pinned channels added yet.";
    el.customChannelsListWrap.appendChild(empty);
    return;
  }

  const wrap = document.createElement("div");
  wrap.className = "table-wrap";
  const table = document.createElement("table");
  table.className = "data-table";
  table.innerHTML =
    "<thead><tr><th>Channel</th><th>Category</th><th>Stream &amp; DRM</th><th>Status</th><th>Action</th></tr></thead>";
  const tbody = document.createElement("tbody");

  for (const ch of allCustomChannels) {
    const tr = document.createElement("tr");

    const tdName = document.createElement("td");
    const nameWrap = document.createElement("div");
    nameWrap.className = "custom-ch-name-wrap";
    if (ch.logoUrl && /^https?:\/\//i.test(ch.logoUrl)) {
      const img = document.createElement("img");
      img.className = "custom-ch-logo";
      img.src = ch.logoUrl;
      img.alt = ch.name || "Channel";
      img.loading = "lazy";
      img.onerror = () => { img.style.display = "none"; };
      nameWrap.appendChild(img);
    }
    const titleEl = document.createElement("div");
    titleEl.className = "cell-title";
    titleEl.textContent = ch.name || "Custom Channel";
    nameWrap.appendChild(titleEl);
    tdName.appendChild(nameWrap);

    const tdCat = document.createElement("td");
    tdCat.textContent = ch.category || "Live";

    const tdStream = document.createElement("td");
    const urlCode = document.createElement("code");
    urlCode.className = "custom-ch-url";
    urlCode.textContent = ch.streamUrl || "";
    urlCode.title = ch.streamUrl || "";
    const drmMeta = document.createElement("div");
    drmMeta.className = "cell-sub";
    const hdrTag = ch.headersRaw ? " • Custom Headers" : "";
    drmMeta.textContent = `${formatDrmLabel(ch.drmScheme)}${hdrTag}`;
    tdStream.append(urlCode, drmMeta);

    const tdStatus = document.createElement("td");
    const badge = document.createElement("span");
    badge.className = `badge ${ch.enabled !== false ? "badge-green" : "badge-amber"}`;
    badge.textContent = ch.enabled !== false ? "PINNED" : "DISABLED";
    tdStatus.appendChild(badge);

    const tdAct = document.createElement("td");
    const grp = document.createElement("div");
    grp.className = "action-group";

    const btnEdit = document.createElement("button");
    btnEdit.type = "button";
    btnEdit.className = "btn btn-outline btn-sm";
    btnEdit.textContent = "Edit";
    btnEdit.addEventListener("click", () => startEditCustomChannel(ch));

    const btnToggle = document.createElement("button");
    btnToggle.type = "button";
    btnToggle.className = "btn btn-outline btn-sm";
    btnToggle.textContent = ch.enabled !== false ? "Disable" : "Enable";
    btnToggle.addEventListener("click", async () => {
      btnToggle.disabled = true;
      try {
        const nextEnabled = ch.enabled === false;
        await updateDoc(doc(db, "custom_channels", ch.id), {
          enabled: nextEnabled,
          updatedAt: serverTimestamp()
        });
        showToast(`${ch.name} ${nextEnabled ? "enabled" : "disabled"}`);
      } catch (err) {
        showToast(`Update failed: ${err.message}`);
      } finally {
        btnToggle.disabled = false;
      }
    });

    const btnDelete = document.createElement("button");
    btnDelete.type = "button";
    btnDelete.className = "btn btn-crimson-outline btn-sm";
    btnDelete.textContent = "Remove";
    btnDelete.addEventListener("click", async () => {
      btnDelete.disabled = true;
      try {
        await deleteDoc(doc(db, "custom_channels", ch.id));
        if (el.inputCustomChannelEditId.value === ch.id) {
          resetCustomChannelForm();
        }
        showToast(`Removed ${ch.name}`);
      } catch (err) {
        showToast(`Remove failed: ${err.message}`);
      } finally {
        btnDelete.disabled = false;
      }
    });

    grp.append(btnEdit, btnToggle, btnDelete);
    tdAct.appendChild(grp);

    tr.append(tdName, tdCat, tdStream, tdStatus, tdAct);
    tbody.appendChild(tr);
  }

  table.appendChild(tbody);
  wrap.appendChild(table);
  el.customChannelsListWrap.appendChild(wrap);
}

function renderChannelsTable() {
  const q = el.inputSearchChannels.value.trim().toLowerCase();
  const pinnedPreview = allCustomChannels
    .filter((c) => c.enabled !== false)
    .map((c) => ({
      name: `${c.name} (Pinned)`,
      category: c.category || "Live",
      serverCount: 1,
      drm: formatDrmLabel(c.drmScheme)
    }));
  const combinedChannels = [...pinnedPreview, ...liveChannels];
  const filtered = combinedChannels.filter((ch) => {
    if (!q) return true;
    return `${ch.name} ${ch.category}`.toLowerCase().includes(q);
  });

  if (feedPreviewErrors.length > 0) {
    el.channelsSummaryLabel.textContent = `Showing ${filtered.length} of ${combinedChannels.length} channels (Preview notices: ${feedPreviewErrors.length})`;
  } else {
    el.channelsSummaryLabel.textContent = `Showing ${filtered.length} of ${combinedChannels.length} channels`;
  }
  el.channelsTableBody.innerHTML = "";

  if (filtered.length === 0) {
    const tr = document.createElement("tr");
    const td = document.createElement("td");
    td.colSpan = 4;
    td.className = "empty-cell";
    td.textContent = combinedChannels.length === 0
      ? "No channels previewed yet. Add and enable a playlist above."
      : "No matching channels.";
    tr.appendChild(td);
    el.channelsTableBody.appendChild(tr);
    return;
  }

  for (const ch of filtered.slice(0, 200)) {
    const tr = document.createElement("tr");
    const tdName = document.createElement("td");
    tdName.className = "cell-title";
    tdName.textContent = ch.name;

    const tdCat = document.createElement("td");
    const b = document.createElement("span");
    b.className = "badge badge-rose";
    b.textContent = ch.category || "All";
    tdCat.appendChild(b);

    const tdSrv = document.createElement("td");
    tdSrv.textContent = `${ch.serverCount} server(s)`;

    const tdDrm = document.createElement("td");
    tdDrm.className = "cell-sub";
    tdDrm.textContent = ch.drm || "None";

    tr.append(tdName, tdCat, tdSrv, tdDrm);
    el.channelsTableBody.appendChild(tr);
  }
}

async function handleActivateUser(u, button) {
  button.disabled = true;
  try {
    await updateDoc(doc(db, "users", u.userId), {
      planStatus: "active",
      planStartedAt: serverTimestamp(),
      planExpiresAt: null,
      utrReference: "",
      updatedAt: serverTimestamp()
    });
    showToast(`Activated ${u.displayName || u.email || u.userId}`);
  } catch (err) {
    showToast(`Activation failed: ${err.message}`);
  } finally {
    button.disabled = false;
  }
}

async function handleLockUser(u, button) {
  button.disabled = true;
  try {
    await updateDoc(doc(db, "users", u.userId), {
      planStatus: "free",
      planStartedAt: null,
      planExpiresAt: null,
      utrReference: "",
      updatedAt: serverTimestamp()
    });
    showToast(`Locked ${u.displayName || u.email || u.userId}`);
  } catch (err) {
    showToast(`Lock failed: ${err.message}`);
  } finally {
    button.disabled = false;
  }
}

async function handleDeleteUser(u, button) {
  button.disabled = true;
  try {
    await deleteDoc(doc(db, "users", u.userId));
    showToast(`Removed ${u.displayName || u.email || u.userId}`);
  } catch (err) {
    showToast(`Remove failed: ${err.message}`);
  } finally {
    button.disabled = false;
  }
}

function quickBanUser(u) {
  switchTab("shield");
  const target = u.deviceId || u.userId || "";
  el.inputBanTarget.value = target;
  el.inputBanTargetType.value = u.deviceId ? "device" : "uid";
  el.inputBanReason.value = `Blocked user (${u.displayName || u.email || u.deviceModel || "Admin action"})`;
  el.inputBanTarget.focus();
}

function exportUsersCsv() {
  if (allUsers.length === 0) {
    showToast("No users to export");
    return;
  }
  const headers = [
    "UserName", "Email", "UserUID", "PhoneName", "DeviceID", "AndroidVersion",
    "AppVersionName", "AppVersionCode", "UpdatedStatus", "PlanStatus", "LastActiveAt"
  ];
  const esc = (v) => `"${String(v ?? "").replace(/"/g, '""')}"`;
  const rows = allUsers.map((u) => [
    u.displayName || "", u.email || "", u.userId || "", u.deviceModel || "", u.deviceId || "", u.androidVersion || "",
    u.appVersionName || "", u.appVersionCode ?? "", isUserUpdated(u) ? "Updated" : "Outdated",
    isPlanActive(u) ? "ACTIVE" : "LOCKED",
    formatDateTime(u.lastActiveAt || u.updatedAt)
  ]);
  const csv = [headers, ...rows].map((r) => r.map(esc).join(",")).join("\n");
  const blob = new Blob([csv], { type: "text/csv;charset=utf-8;" });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = `minitv-users-${new Date().toISOString().slice(0, 10)}.csv`;
  document.body.appendChild(a);
  a.click();
  document.body.removeChild(a);
  URL.revokeObjectURL(url);
}

// Navigation & UI Events
el.navItems.forEach((btn) => btn.addEventListener("click", () => switchTab(btn.dataset.tab)));
el.btnMobileMenu.addEventListener("click", () => el.sidebar.classList.toggle("open"));
el.btnGoUsersAll.addEventListener("click", () => {
  switchTab("users");
  el.filterPills.forEach((p) => p.classList.toggle("active", p.dataset.filter === "all"));
  currentFilter = "all";
  renderUsersTable();
});

el.btnDashRefreshFeed.addEventListener("click", async () => {
  await fetchLiveChannels();
  showToast("Live channels reloaded");
});

el.filterPills.forEach((pill) => {
  pill.addEventListener("click", () => {
    el.filterPills.forEach((p) => p.classList.remove("active"));
    pill.classList.add("active");
    currentFilter = pill.dataset.filter || "all";
    renderUsersTable();
  });
});
el.inputSearchUsers.addEventListener("input", renderUsersTable);
el.btnExportCsv.addEventListener("click", exportUsersCsv);

// Security Shield
el.shieldBanForm.addEventListener("submit", async (e) => {
  e.preventDefault();
  el.btnBanSubmit.disabled = true;
  try {
    const targetValue = el.inputBanTarget.value.trim().slice(0, 128);
    const banId = sanitizeDocId(targetValue);
    if (!banId) {
      throw new Error("Enter a valid Device ID or User UID.");
    }
    const reason = el.inputBanReason.value.trim().slice(0, 200) || "Blocked by admin";
    const targetType = el.inputBanTargetType.value === "uid" ? "uid" : "device";
    const durationDays = clampInt(el.inputBanDays.value, 0, 3650, 0);
    const expiresAt = durationDays > 0
      ? Timestamp.fromMillis(Date.now() + durationDays * 86400000)
      : null;

    const banRef = doc(db, "blocked_devices", banId);
    const existing = await getDoc(banRef);
    if (existing.exists()) {
      await updateDoc(banRef, {
        targetValue,
        targetType,
        reason,
        durationDays,
        expiresAt,
        updatedAt: serverTimestamp()
      });
    } else {
      await setDoc(banRef, {
        targetValue,
        targetType,
        reason,
        durationDays,
        bannedAt: serverTimestamp(),
        expiresAt,
        updatedAt: serverTimestamp()
      });
    }

    el.inputBanTarget.value = "";
    el.inputBanReason.value = "";
    el.inputBanDays.value = "0";
    showToast(`Banned ${targetValue}`);
  } catch (err) {
    showToast(`Ban failed: ${err.message}`);
  } finally {
    el.btnBanSubmit.disabled = false;
  }
});

el.btnUnblockAll.addEventListener("click", async () => {
  if (blockedEntries.length === 0) {
    showToast("No blocked entries to clear");
    return;
  }
  el.btnUnblockAll.disabled = true;
  try {
    await Promise.all(
      blockedEntries.map((entry) => deleteDoc(doc(db, "blocked_devices", entry.id)))
    );
    showToast("All Security Shield entries unblocked");
  } catch (err) {
    showToast(`Unblock failed: ${err.message}`);
  } finally {
    el.btnUnblockAll.disabled = false;
  }
});

// Custom Pinned Channels
el.customChannelForm.addEventListener("submit", async (e) => {
  e.preventDefault();
  el.btnAddCustomChannel.disabled = true;
  try {
    const editId = el.inputCustomChannelEditId.value.trim();
    const name = el.inputCustomChannelName.value.trim().slice(0, 100);
    const category = (el.inputCustomChannelCategory.value.trim() || "Live").slice(0, 64);
    const logoUrl = el.inputCustomChannelLogo.value.trim().slice(0, 500);
    const streamUrl = el.inputCustomChannelStreamUrl.value.trim().slice(0, 1500);
    const drmRaw = String(el.inputCustomChannelDrm.value || "").trim().toLowerCase();
    const drmScheme = ["", "clearkey", "widevine", "playready"].includes(drmRaw) ? drmRaw : "";
    const drmLicense = el.inputCustomChannelLicense.value.trim().slice(0, 2000);
    const headersRaw = el.inputCustomChannelHeaders.value.trim().slice(0, 2000);

    if (!name) {
      throw new Error("Channel Name is required.");
    }
    if (streamUrl.length < 8 || !/^https?:\/\//i.test(streamUrl)) {
      throw new Error("Enter a valid http(s) Stream URL (.mpd or .m3u8).");
    }

    if (editId) {
      await updateDoc(doc(db, "custom_channels", editId), {
        name,
        category,
        logoUrl,
        streamUrl,
        drmScheme,
        drmLicense,
        headersRaw,
        updatedAt: serverTimestamp()
      });
      resetCustomChannelForm();
      showToast(`Updated "${name}"`);
    } else {
      const channelId = `pch_${Date.now()}_${Math.random().toString(36).slice(2, 8)}`;
      const nextSortOrder = Math.min(1000000, allCustomChannels.length);
      await setDoc(doc(db, "custom_channels", channelId), {
        name,
        category,
        logoUrl,
        streamUrl,
        drmScheme,
        drmLicense,
        headersRaw,
        enabled: true,
        sortOrder: nextSortOrder,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp()
      });
      resetCustomChannelForm();
      showToast(`Pinned "${name}" to top of MiniTV`);
    }
  } catch (err) {
    showToast(`Save custom channel failed: ${err.message}`);
  } finally {
    el.btnAddCustomChannel.disabled = false;
  }
});

el.btnCancelCustomChannelEdit.addEventListener("click", resetCustomChannelForm);

// Channels & Playlists
el.feedForm.addEventListener("submit", async (e) => {
  e.preventDefault();
  try {
    await persistSettings(
      {
        includeDefaultFeed: el.inputIncludeDefaultFeed.checked,
        channelFeedUrl: el.inputChannelFeedUrl.value
      },
      "Primary feed settings saved"
    );
  } catch (err) {
    showToast(`Save failed: ${err.message}`);
  }
});

el.inputIncludeDefaultFeed.addEventListener("change", async () => {
  try {
    await persistSettings(
      { includeDefaultFeed: el.inputIncludeDefaultFeed.checked },
      el.inputIncludeDefaultFeed.checked ? "Primary feed enabled" : "Primary feed disabled"
    );
  } catch (err) {
    showToast(`Save failed: ${err.message}`);
  }
});

el.addPlaylistForm.addEventListener("submit", async (e) => {
  e.preventDefault();
  el.btnAddPlaylist.disabled = true;
  try {
    const name = el.inputPlaylistName.value.trim().slice(0, 80);
    const url = el.inputPlaylistUrl.value.trim().slice(0, 400);
    if (!name || url.length < 8) {
      throw new Error("Enter a valid playlist name and URL.");
    }
    const playlistId = `pl_${Date.now()}_${Math.random().toString(36).slice(2, 8)}`;
    await setDoc(doc(db, "playlists", playlistId), {
      name,
      url,
      enabled: true,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    });
    el.inputPlaylistName.value = "";
    el.inputPlaylistUrl.value = "";
    showToast("Playlist added");
  } catch (err) {
    showToast(`Add playlist failed: ${err.message}`);
  } finally {
    el.btnAddPlaylist.disabled = false;
  }
});

el.btnReloadChannels.addEventListener("click", fetchLiveChannels);
el.inputSearchChannels.addEventListener("input", renderChannelsTable);

// Player Settings
el.playerForm.addEventListener("submit", async (e) => {
  e.preventDefault();
  try {
    await persistSettings(
      {
        playerAutoRetry: el.inputPlayerAutoRetry.checked,
        playerDefaultQuality: el.inputPlayerQuality.value,
        playerUserAgent: el.inputPlayerUserAgent.value
      },
      "Player settings saved"
    );
  } catch (err) {
    showToast(`Save failed: ${err.message}`);
  }
});

// App Manage & Update Popup
el.inputTargetVersionCode.addEventListener("input", () => {
  const val = Number(el.inputTargetVersionCode.value);
  if (Number.isFinite(val) && val >= 1) {
    targetVersionCode = val;
    renderAll();
  }
});

el.appUpdateForm.addEventListener("submit", async (e) => {
  e.preventDefault();
  el.btnSaveAppUpdate.disabled = true;
  try {
    const versionCode = clampInt(el.inputTargetVersionCode.value, 1, 1000000, 1);
    el.inputUpdateEnabled.checked = true;
    await persistSettings(
      {
        updateEnabled: true,
        updateForce: el.inputUpdateForce.checked,
        updateVersionCode: versionCode,
        updateVersionName: el.inputTargetVersionName.value,
        updateTitle: el.inputUpdateTitle.value,
        updateButtonText: el.inputUpdateButtonText.value,
        updateUrl: el.inputUpdateUrl.value,
        updateWhatsNew: el.inputUpdateWhatsNew.value,
        updateMessage: el.inputUpdateMessage.value
      },
      `Update popup v${el.inputTargetVersionName.value || versionCode} saved`
    );
  } catch (err) {
    showToast(`Update save failed: ${err.message}`);
  } finally {
    el.btnSaveAppUpdate.disabled = false;
  }
});

el.btnDisableAppUpdate.addEventListener("click", async () => {
  el.btnDisableAppUpdate.disabled = true;
  try {
    await persistSettings({ updateEnabled: false }, "Update popup turned off");
  } catch (err) {
    showToast(`Failed: ${err.message}`);
  } finally {
    el.btnDisableAppUpdate.disabled = false;
  }
});

// Notices
el.noticeForm.addEventListener("submit", async (e) => {
  e.preventDefault();
  try {
    await persistSettings(
      {
        noticeEnabled: el.inputNoticeEnabled.checked,
        noticeText: el.inputNoticeText.value
      },
      "Notice updated"
    );
  } catch (err) {
    showToast(`Notice save failed: ${err.message}`);
  }
});

// Settings
el.settingsForm.addEventListener("submit", async (e) => {
  e.preventDefault();
  el.btnSaveSettings.disabled = true;
  el.settingsStatusText.textContent = "Saving...";
  try {
    await persistSettings(
      {
        lockEnabled: el.inputLockEnabled.checked
      },
      "Settings saved to Firebase"
    );
    el.settingsStatusText.textContent = "Synced live with Firebase Cloud Firestore";
  } catch (err) {
    el.settingsStatusText.textContent = "Save failed";
    showToast(`Save failed: ${err.message}`);
  } finally {
    el.btnSaveSettings.disabled = false;
  }
});

// Admin Auth (Firebase Google Sign-In)
async function isAuthorizedAdmin(user) {
  if (!user || !user.emailVerified) return false;
  const email = (user.email || "").toLowerCase();
  if (ADMIN_EMAILS.includes(email)) return true;
  try {
    const snap = await getDoc(doc(db, "admins", user.uid));
    return snap.exists();
  } catch {
    return false;
  }
}

el.btnGoogleSignIn.addEventListener("click", async () => {
  clearAuthError();
  el.btnGoogleSignIn.disabled = true;
  el.btnGoogleSignInLabel.textContent = "Signing in...";
  try {
    await signInWithPopup(auth, googleProvider);
  } catch (err) {
    if (err?.code === "auth/popup-blocked") {
      try {
        await signInWithRedirect(auth, googleProvider);
        return;
      } catch (redirectErr) {
        showAuthError(redirectErr.message || "Google Sign-In redirect failed.");
      }
    } else if (err?.code === "auth/unauthorized-domain") {
      showAuthError(
        `Domain "${window.location.hostname}" is not authorized in Firebase Authentication > Settings > Authorized domains. Run via http://localhost:8080 or add your domain.`
      );
    } else {
      showAuthError(err?.message || "Google Sign-In failed.");
    }
  } finally {
    el.btnGoogleSignIn.disabled = false;
    el.btnGoogleSignInLabel.textContent = "Sign in with Google";
  }
});

el.btnSignOut.addEventListener("click", async () => {
  stopRealtimeListeners();
  currentAdminUser = null;
  await signOut(auth);
  showToast("Signed out");
});

getRedirectResult(auth).catch((err) => {
  if (err && err.message) {
    showAuthError(err.message);
  }
});

onAuthStateChanged(auth, async (user) => {
  if (!user) {
    stopRealtimeListeners();
    currentAdminUser = null;
    allUsers = [];
    blockedEntries = [];
    allPlaylists = [];
    allCustomChannels = [];
    liveChannels = [];
    lastFeedSignature = "";
    el.authScreen.classList.remove("hidden");
    el.adminShell.classList.add("hidden");
    return;
  }

  const allowed = await isAuthorizedAdmin(user);
  if (!allowed) {
    const emailLabel = user.email || user.uid;
    stopRealtimeListeners();
    currentAdminUser = null;
    await signOut(auth);
    showAuthError(
      `Account "${emailLabel}" is not authorized to access the Admin Panel.`
    );
    return;
  }

  clearAuthError();
  currentAdminUser = user;
  el.adminEmailLabel.textContent = user.email || user.uid;
  el.authScreen.classList.add("hidden");
  el.adminShell.classList.remove("hidden");
  startRealtimeListeners();
});
