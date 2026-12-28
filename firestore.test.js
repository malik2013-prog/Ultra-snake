const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_host_1";
const BOB_UID = "bob_guest_2";
const ADMIN_UID = "admin_debug_1";
const ADMIN_EMAIL = "malikumarov987@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function makePlayerEntry(name, overrides = {}) {
  return {
    displayName: name,
    score: 0,
    length: 4,
    alive: true,
    headX: 8,
    headY: 12,
    dir: "RIGHT",
    skinId: "jade_royal",
    ready: true,
    ...overrides,
  };
}

function makeRoomPayload(hostUid, roomCode, created) {
  return {
    hostId: hostUid,
    roomCode,
    mode: "classic",
    status: "WAITING",
    memberUids: [hostUid],
    maxPlayers: 4,
    players: {
      [hostUid]: makePlayerEntry("Alice"),
    },
    activeEventType: "NONE",
    activeEventSeq: 0,
    activeEventLabel: "",
    activeEventBy: "",
    winnerUid: "",
    createdAt: created,
    updatedAt: created,
  };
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

test("Unauthenticated user cannot read or write users or rooms", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("rooms").doc("SNK101").set(makeRoomPayload(ALICE_UID, "SNK101", now)));
  await assertFails(unauthDb.collection("rooms").where("memberUids", "array-contains", ALICE_UID).get());
});

test("User profile is strictly isolated to its owner", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      wins: 0,
      matchesPlayed: 0,
      bestMpScore: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update allowed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      wins: 1,
      matchesPlayed: 1,
      bestMpScore: 420,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user access denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ wins: 99, updatedAt: new Date(Date.now() - 500) }));

  // Shadow field denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Host creates room, guest joins, members update own state only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(aliceDb.collection("rooms").doc("SNK101").set(makeRoomPayload(ALICE_UID, "SNK101", created)));

  // Filtered query succeeds; unfiltered query fails
  await assertSucceeds(aliceDb.collection("rooms").where("memberUids", "array-contains", ALICE_UID).get());
  await assertFails(aliceDb.collection("rooms").get());

  // Bob joins waiting room cleanly
  await assertSucceeds(
    bobDb.collection("rooms").doc("SNK101").update({
      memberUids: [ALICE_UID, BOB_UID],
      [`players.${BOB_UID}`]: makePlayerEntry("Bob", { skinId: "frost_basilisk" }),
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Host starts match
  await assertSucceeds(
    aliceDb.collection("rooms").doc("SNK101").update({
      status: "PLAYING",
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // Bob updates strictly his own player entry
  await assertSucceeds(
    bobDb.collection("rooms").doc("SNK101").update({
      [`players.${BOB_UID}`]: makePlayerEntry("Bob", { score: 150, length: 8, headX: 11, headY: 9, dir: "UP" }),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob CANNOT spoof Alice's score
  await assertFails(
    bobDb.collection("rooms").doc("SNK101").update({
      [`players.${ALICE_UID}`]: makePlayerEntry("Alice", { score: 0, alive: false }),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Only verified admin can trigger multiplayer admin events", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const spoofedAdminDb = testEnv.authenticatedContext(BOB_UID, { email: ADMIN_EMAIL, email_verified: false }).firestore();
  const realAdminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(aliceDb.collection("rooms").doc("EVN777").set(makeRoomPayload(ALICE_UID, "EVN777", created)));

  // Normal host cannot fire admin events
  await assertFails(
    aliceDb.collection("rooms").doc("EVN777").update({
      activeEventType: "GOLDEN_RAIN",
      activeEventSeq: 1,
      activeEventLabel: "Золотой дождь!",
      activeEventBy: "Alice",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Unverified email spoof attack MUST fail
  await assertFails(
    spoofedAdminDb.collection("rooms").doc("EVN777").update({
      activeEventType: "GOLDEN_RAIN",
      activeEventSeq: 1,
      activeEventLabel: "Золотой дождь!",
      activeEventBy: "Spoofer",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Verified admin succeeds
  await assertSucceeds(
    realAdminDb.collection("rooms").doc("EVN777").update({
      activeEventType: "GOLDEN_RAIN",
      activeEventSeq: 1,
      activeEventLabel: "Золотой дождь!",
      activeEventBy: "Admin",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
