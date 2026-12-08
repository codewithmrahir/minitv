const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_uid_1";
const ALICE_UID = "alice_uid_1";
const BOB_UID = "bob_uid_2";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function adminDb(email = "codewithmrahir@gmail.com") {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email,
    email_verified: true,
  }).firestore();
}

function spoofedAdminDb() {
  return testEnv.authenticatedContext("spoof_uid", {
    email: "codewithmrahir@gmail.com",
    email_verified: false,
  }).firestore();
}

function userDb(uid, email = "user@gmail.com") {
  return testEnv.authenticatedContext(uid, {
    email,
    email_verified: true,
  }).firestore();
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated requests are denied across all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("settings").doc("app_config").get());
  await assertFails(unauth.collection("playlists").where("enabled", "==", true).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("blocked_devices").doc(ALICE_UID).get());
});

test("Verified admin can write settings/app_config and playlists; spoofed unverified email cannot", async () => {
  const now = new Date(Date.now() - 1000);
  const validSettings = {
    planName: "1 Month Premium",
    planPriceInr: 100,
    planDurationDays: 30,
    upiId: "merchant@upi",
    upiMerchantName: "MiniTV",
    lockEnabled: false,
    noticeEnabled: true,
    noticeText: "Welcome to MiniTV",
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
    updateButtonText: "UPDATE NOW",
    updatedAt: now,
  };

  await assertFails(spoofedAdminDb().collection("settings").doc("app_config").set(validSettings));
  await assertFails(userDb(ALICE_UID).collection("settings").doc("app_config").set(validSettings));
  await assertFails(adminDb("maheshambaliya68@gmail.com").collection("settings").doc("app_config").set(validSettings));
  await assertFails(adminDb("firebase7248@gmail.com").collection("settings").doc("app_config").set(validSettings));
  await assertFails(adminDb("maheshambaliya72@gmail.com").collection("settings").doc("app_config").set(validSettings));
  await assertSucceeds(adminDb().collection("settings").doc("app_config").set(validSettings));
  await assertSucceeds(adminDb("codewithmrahir@gmail.com").collection("settings").doc("app_config").update({
    noticeText: "Updated notice",
    updatedAt: new Date(Date.now() - 500),
  }));

  // Signed-in user can get settings/app_config, but cannot list settings
  await assertSucceeds(userDb(ALICE_UID).collection("settings").doc("app_config").get());
  await assertFails(userDb(ALICE_UID).collection("settings").get());

  // Playlist lifecycle + filtered query alignment
  const playlistPayload = {
    name: "Sports HD",
    url: "https://example.com/sports.m3u",
    enabled: true,
    createdAt: now,
    updatedAt: now,
  };
  await assertFails(userDb(ALICE_UID).collection("playlists").doc("pl_1").set(playlistPayload));
  await assertSucceeds(adminDb().collection("playlists").doc("pl_1").set(playlistPayload));
  await assertSucceeds(adminDb().collection("playlists").doc("pl_2").set({ ...playlistPayload, enabled: false }));

  // User must query enabled == true; unfiltered query fails
  await assertSucceeds(userDb(ALICE_UID).collection("playlists").where("enabled", "==", true).get());
  await assertFails(userDb(ALICE_UID).collection("playlists").get());
});

test("User subscription: owner isolation, no IP field, no privilege escalation, valid UTR, admin activation", async () => {
  const now = new Date(Date.now() - 2000);
  const alice = userDb(ALICE_UID, "alice@gmail.com");
  const bob = userDb(BOB_UID, "bob@gmail.com");

  // User cannot create with planStatus = active
  await assertFails(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@gmail.com",
      planStatus: "active",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Ghost field ipAddress is rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@gmail.com",
      ipAddress: "203.0.113.5",
      planStatus: "free",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid initial profile creation (mirrors Kotlin AppBackendRepository.registerOrSyncUser)
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@gmail.com",
      displayName: "Alice",
      deviceId: "dev_alice_1",
      deviceModel: "Pixel 9",
      androidVersion: "15",
      appVersionCode: 1,
      appVersionName: "1.0",
      planStatus: "free",
      planName: "1 Month Premium",
      planPriceInr: 100,
      utrReference: "",
      lastActiveAt: now,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid telemetry update (no ipAddress)
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      deviceModel: "Pixel 9 Pro",
      lastActiveAt: new Date(Date.now() - 800),
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Future timestamp rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      deviceModel: "Pixel 9 Pro",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Cross-user isolation
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(bob.collection("users").get());
  await assertSucceeds(alice.collection("users").where("userId", "==", ALICE_UID).get());

  // User submits valid UTR request
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      planStatus: "pending",
      planName: "1 Month Premium",
      planPriceInr: 100,
      utrReference: "412345678901",
      lastActiveAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // User can save own cloud-synced favoriteChannels (normalized channel name keys)
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      favoriteChannels: ["stargoldhd", "zeecinemahd", "andpictures"],
      lastActiveAt: new Date(Date.now() - 400),
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // User cannot escalate planStatus alongside favoriteChannels
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      favoriteChannels: ["stargoldhd"],
      planStatus: "active",
      updatedAt: new Date(Date.now() - 350),
    })
  );

  // Another user cannot overwrite Alice's favoriteChannels
  await assertFails(
    bob.collection("users").doc(ALICE_UID).update({
      favoriteChannels: ["hacked"],
      updatedAt: new Date(Date.now() - 350),
    })
  );

  // Non-list favoriteChannels is rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      favoriteChannels: "stargoldhd",
      updatedAt: new Date(Date.now() - 350),
    })
  );

  // User cannot self-activate plan
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      planStatus: "active",
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Admin can activate Alice's plan
  const expiry = new Date(Date.now() + 30 * 86400000);
  await assertSucceeds(
    adminDb().collection("users").doc(ALICE_UID).update({
      planStatus: "active",
      planStartedAt: new Date(Date.now() - 200),
      planExpiresAt: expiry,
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Security Shield: admin manages UID/device bans (no IP bans); signed-in user checks own UID or device ID safely", async () => {
  const now = new Date(Date.now() - 1000);
  await assertSucceeds(
    adminDb().collection("blocked_devices").doc(ALICE_UID).set({
      targetValue: ALICE_UID,
      targetType: "uid",
      reason: "Abuse",
      durationDays: 0,
      bannedAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    adminDb().collection("blocked_devices").doc("dev_banned_1").set({
      targetValue: "dev_banned_1",
      targetType: "device",
      reason: "Device Abuse",
      durationDays: 0,
      bannedAt: now,
      updatedAt: now,
    })
  );

  // IP targetType is rejected
  await assertFails(
    adminDb().collection("blocked_devices").doc("203_0_113_5").set({
      targetValue: "203.0.113.5",
      targetType: "ip",
      reason: "IP Abuse",
      durationDays: 0,
      bannedAt: now,
      updatedAt: now,
    })
  );

  const alice = userDb(ALICE_UID);
  const bob = userDb(BOB_UID);

  await assertSucceeds(alice.collection("blocked_devices").doc(ALICE_UID).get());
  await assertSucceeds(alice.collection("blocked_devices").doc("dev_banned_1").get());
  await assertSucceeds(alice.collection("blocked_devices").doc("non_existent_dev_id").get());
  await assertFails(bob.collection("blocked_devices").doc(ALICE_UID).get());
  await assertFails(bob.collection("blocked_devices").get());
  await assertFails(bob.collection("blocked_devices").doc(BOB_UID).delete());
});

test("Custom Pinned Channels: admin manages custom channels; signed-in users query enabled == true only", async () => {
  const now = new Date(Date.now() - 1000);
  const unauth = testEnv.unauthenticatedContext().firestore();
  const alice = userDb(ALICE_UID, "alice@gmail.com");

  const validChannel = {
    name: "Star Sports 1 HD",
    category: "Sports",
    logoUrl: "https://example.com/logo.png",
    streamUrl: "https://example.com/live/manifest.mpd",
    drmScheme: "clearkey",
    drmLicense: "1234567890abcdef1234567890abcdef:fedcba0987654321fedcba0987654321",
    headersRaw: '{"Cookie":"__hdnea__=token"}',
    enabled: true,
    sortOrder: 1,
    createdAt: now,
    updatedAt: now,
  };

  await assertFails(unauth.collection("custom_channels").where("enabled", "==", true).get());
  await assertFails(alice.collection("custom_channels").doc("ch_1").set(validChannel));
  await assertFails(
    adminDb().collection("custom_channels").doc("ch_bad_drm").set({
      ...validChannel,
      drmScheme: "invalid_drm",
    })
  );

  await assertSucceeds(adminDb().collection("custom_channels").doc("ch_1").set(validChannel));
  await assertSucceeds(
    adminDb().collection("custom_channels").doc("ch_2").set({
      ...validChannel,
      name: "Hidden Channel",
      enabled: false,
    })
  );
  await assertSucceeds(
    adminDb().collection("custom_channels").doc("ch_1").update({
      category: "Cricket",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(alice.collection("custom_channels").where("enabled", "==", true).get());
  await assertFails(alice.collection("custom_channels").get());
  await assertFails(alice.collection("custom_channels").doc("ch_1").delete());
  await assertSucceeds(adminDb().collection("custom_channels").doc("ch_1").delete());
});
