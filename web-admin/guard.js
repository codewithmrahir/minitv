(function () {
  "use strict";

  var isLocked = false;
  var overlayEl = null;

  function isEditableTarget(target) {
    if (!target) return false;
    var tag = (target.tagName || "").toUpperCase();
    return tag === "INPUT" || tag === "TEXTAREA" || tag === "SELECT" || target.isContentEditable === true;
  }

  function ensureOverlay() {
    if (overlayEl && document.body && document.body.contains(overlayEl)) {
      return overlayEl;
    }
    overlayEl = document.getElementById("inspectBlockedOverlay");
    if (!overlayEl && document.body) {
      overlayEl = document.createElement("div");
      overlayEl.id = "inspectBlockedOverlay";
      overlayEl.className = "inspect-blocked-overlay hidden";
      overlayEl.innerHTML =
        '<div class="inspect-blocked-card">' +
        '<div class="inspect-blocked-icon">&#128274;</div>' +
        "<h2>Inspect Mode Blocked</h2>" +
        "<p>Developer Tools and inspection are disabled on the MiniTV Admin Panel. Close DevTools to continue.</p>" +
        '<button type="button" id="btnReloadAfterInspect" class="btn btn-crimson-outline">Reload Panel</button>' +
        "</div>";
      document.body.appendChild(overlayEl);
      var reloadBtn = document.getElementById("btnReloadAfterInspect");
      if (reloadBtn) {
        reloadBtn.addEventListener("click", function () {
          window.location.reload();
        });
      }
    }
    return overlayEl;
  }

  function engageLockout() {
    if (!document.body) return;
    isLocked = true;
    var overlay = ensureOverlay();
    if (overlay) {
      overlay.classList.remove("hidden");
    }
    document.documentElement.classList.add("inspect-locked");
    var authScreen = document.getElementById("authScreen");
    var adminShell = document.getElementById("adminShell");
    if (authScreen) authScreen.style.visibility = "hidden";
    if (adminShell) adminShell.style.visibility = "hidden";
  }

  function releaseLockout() {
    if (!isLocked) return;
    isLocked = false;
    if (overlayEl) {
      overlayEl.classList.add("hidden");
    }
    document.documentElement.classList.remove("inspect-locked");
    var authScreen = document.getElementById("authScreen");
    var adminShell = document.getElementById("adminShell");
    if (authScreen) authScreen.style.visibility = "";
    if (adminShell) adminShell.style.visibility = "";
  }

  // 1. Block Right-Click Context Menu everywhere
  window.addEventListener(
    "contextmenu",
    function (e) {
      e.preventDefault();
      e.stopPropagation();
      return false;
    },
    true
  );

  // 2. Block Selection & Dragging outside form fields
  window.addEventListener(
    "selectstart",
    function (e) {
      if (!isEditableTarget(e.target)) {
        e.preventDefault();
      }
    },
    true
  );

  window.addEventListener(
    "dragstart",
    function (e) {
      e.preventDefault();
    },
    true
  );

  // 3. Block Copy / Cut outside editable inputs
  window.addEventListener(
    "copy",
    function (e) {
      if (!isEditableTarget(e.target)) {
        e.preventDefault();
      }
    },
    true
  );

  // 4. Block all DevTools, View-Source, Save-Page keyboard shortcuts
  window.addEventListener(
    "keydown",
    function (e) {
      var key = (e.key || "").toUpperCase();
      var code = e.keyCode || e.which || 0;
      var ctrlOrMeta = e.ctrlKey || e.metaKey;

      var isF12 = key === "F12" || code === 123;
      var isInspectCombo =
        ctrlOrMeta &&
        e.shiftKey &&
        (key === "I" || key === "J" || key === "C" || key === "K" || key === "M" || key === "E" || key === "P");
      var isMacInspectCombo =
        e.metaKey && e.altKey && (key === "I" || key === "J" || key === "C" || key === "K" || key === "U");
      var isViewSourceOrSave = ctrlOrMeta && (key === "U" || key === "S");

      if (isF12 || isInspectCombo || isMacInspectCombo || isViewSourceOrSave) {
        e.preventDefault();
        e.stopImmediatePropagation();
        return false;
      }
    },
    true
  );

  // 5. Silence browser console methods so internal state is never leaked
  try {
    var noop = function () {};
    var origDebug = console.debug ? console.debug.bind(console) : noop;
    var methods = ["log", "info", "warn", "error", "debug", "table", "dir", "trace", "group", "groupCollapsed"];
    for (var i = 0; i < methods.length; i++) {
      try {
        console[methods[i]] = noop;
      } catch (_) {}
    }

    // 6. Active DevTools Detection (Docked Window Size + Debugger Timing + Console Getter)
    var isTouchMobile =
      /Android|iPhone|iPad|iPod|Mobile/i.test(navigator.userAgent || "") ||
      (window.matchMedia && window.matchMedia("(pointer: coarse)").matches);

    function isDockedDevToolsOpen() {
      if (isTouchMobile) return false;
      if (window.top !== window.self) return false;
      var widthDiff = Math.abs((window.outerWidth || 0) - (window.innerWidth || 0));
      var heightDiff = Math.abs((window.outerHeight || 0) - (window.innerHeight || 0));
      return widthDiff > 180 || heightDiff > 180;
    }

    function checkConsoleGetter() {
      var detected = false;
      try {
        var bait = document.createElement("div");
        Object.defineProperty(bait, "id", {
          get: function () {
            detected = true;
            return "blocked";
          }
        });
        origDebug("%c", bait);
      } catch (_) {}
      return detected;
    }

    function checkDebuggerTrap() {
      var start = performance.now();
      // eslint-disable-next-line no-new-func
      Function("debugger")();
      return performance.now() - start > 100;
    }

    function runDetection() {
      if (document.visibilityState === "hidden") return;
      var detected = isDockedDevToolsOpen() || checkConsoleGetter() || checkDebuggerTrap();
      if (detected) {
        engageLockout();
      } else if (isLocked) {
        releaseLockout();
      }
    }

    window.addEventListener("resize", function () {
      if (isDockedDevToolsOpen()) {
        engageLockout();
      }
    });

    if (document.readyState === "loading") {
      document.addEventListener("DOMContentLoaded", function () {
        ensureOverlay();
        runDetection();
      });
    } else {
      ensureOverlay();
      runDetection();
    }

    setInterval(runDetection, 800);
  } catch (_) {}
})();
