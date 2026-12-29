const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_bender";
const BOB_UID = "bob_bender";
const EVE_UID = "eve_intruder";
const ROOM_CODE = "AETH7K";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function makeBender(uid, name, overrides = {}) {
  const past = new Date(Date.now() - 2000);
  return {
    userId: uid,
    displayName: name,
    favoriteElement: "FIRE",
    fireXp: 0,
    earthXp: 0,
    waterXp: 0,
    airXp: 0,
    totalXp: 0,
    wins: 0,
    losses: 0,
    publicProfile: true,
    createdAt: past,
    updatedAt: past,
    ...overrides,
  };
}

test("Unauthenticated users cannot read or write benders or rooms", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("benders").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("benders").where("publicProfile", "==", true).get());
  await assertFails(unauthDb.collection("benders").doc(ALICE_UID).set(makeBender(ALICE_UID, "Alice")));
  await assertFails(unauthDb.collection("rooms").doc(ROOM_CODE).get());
});

test("Bender create/update/leaderboard rules enforce ownership and schema", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Valid create with zero XP
  await assertSucceeds(aliceDb.collection("benders").doc(ALICE_UID).set(makeBender(ALICE_UID, "Zuko")));

  // Reject creating with fake XP
  await assertFails(bobDb.collection("benders").doc(BOB_UID).set(makeBender(BOB_UID, "Cheater", { wins: 50 })));

  // Reject shadow field
  await assertFails(bobDb.collection("benders").doc(BOB_UID).set(makeBender(BOB_UID, "Bob", { isAdmin: true })));

  // Reject future timestamp
  await assertFails(bobDb.collection("benders").doc(BOB_UID).set(makeBender(BOB_UID, "Bob", { updatedAt: new Date(Date.now() + 60000) })));

  // Valid partial update by owner including secondaryElement, preferredArena, daily trials, streak
  await assertSucceeds(aliceDb.collection("benders").doc(ALICE_UID).update({
    fireXp: 120,
    waterXp: 50,
    totalXp: 170,
    wins: 1,
    secondaryElement: "WATER",
    preferredArena: "FROST_PEAK",
    winStreak: 1,
    bestStreak: 1,
    dailyDate: "2026-12-29",
    dailyWins: 1,
    dailyReactions: 2,
    dailyReflects: 1,
    dailyClaimedMask: 1,
    dojoTrialDone: true,
    updatedAt: new Date(Date.now() - 500),
  }));

  // Reject invalid arena or out-of-range dailyClaimedMask
  await assertFails(aliceDb.collection("benders").doc(ALICE_UID).update({
    preferredArena: "INVALID_ARENA",
    updatedAt: new Date(Date.now() - 400),
  }));
  await assertFails(aliceDb.collection("benders").doc(ALICE_UID).update({
    dailyClaimedMask: 99,
    updatedAt: new Date(Date.now() - 400),
  }));

  // Reject cross-user update
  await assertFails(bobDb.collection("benders").doc(ALICE_UID).update({
    displayName: "Hacked",
    updatedAt: new Date(Date.now() - 500),
  }));

  // Filtered leaderboard query succeeds; unfiltered query fails
  await assertSucceeds(bobDb.collection("benders").where("publicProfile", "==", true).get());
  await assertFails(bobDb.collection("benders").get());
});

test("PvP room lifecycle and live duel state isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  const past = new Date(Date.now() - 3000);

  // Host creates WAITING room with arenaId
  await assertSucceeds(aliceDb.collection("rooms").doc(ROOM_CODE).set({
    roomCode: ROOM_CODE,
    hostUid: ALICE_UID,
    hostName: "Alice",
    hostElement: "FIRE",
    arenaId: "MAGMA_FORGE",
    status: "WAITING",
    memberUids: [ALICE_UID],
    hostHp: 100,
    guestHp: 100,
    createdAt: past,
    updatedAt: past,
  }));

  // Guest joins room -> ACTIVE
  await assertSucceeds(bobDb.collection("rooms").doc(ROOM_CODE).update({
    guestUid: BOB_UID,
    guestName: "Bob",
    guestElement: "WATER",
    status: "ACTIVE",
    memberUids: [ALICE_UID, BOB_UID],
    updatedAt: new Date(Date.now() - 1000),
  }));

  // Non-member cannot list rooms unfiltered or hijack state
  await assertFails(eveDb.collection("rooms").get());
  await assertSucceeds(aliceDb.collection("rooms").where("memberUids", "array-contains", ALICE_UID).get());

  // Host writes initial duel state
  await assertSucceeds(aliceDb.collection("rooms").doc(ROOM_CODE).collection("states").doc(ALICE_UID).set({
    uid: ALICE_UID,
    roomCode: ROOM_CODE,
    memberUids: [ALICE_UID, BOB_UID],
    x: 0.0,
    y: 0.0,
    z: 10.0,
    yaw: 0.0,
    hp: 100,
    element: "FIRE",
    stance: "IDLE",
    actionSeq: 0,
    actionType: "NONE",
    actionAimX: 0.0,
    actionAimY: 0.0,
    actionAimZ: -1.0,
    updatedAt: new Date(Date.now() - 500),
  }));

  // Guest can read host state; Eve cannot
  await assertSucceeds(bobDb.collection("rooms").doc(ROOM_CODE).collection("states").doc(ALICE_UID).get());
  await assertFails(eveDb.collection("rooms").doc(ROOM_CODE).collection("states").doc(ALICE_UID).get());

  // Host swaps element & triggers BOLT mid-duel
  await assertSucceeds(aliceDb.collection("rooms").doc(ROOM_CODE).collection("states").doc(ALICE_UID).update({
    x: 1.5,
    z: 8.5,
    element: "WATER",
    actionSeq: 1,
    actionType: "BOLT",
    stance: "CAST",
    updatedAt: new Date(Date.now() - 200),
  }));

  // Finish match locks room
  await assertSucceeds(aliceDb.collection("rooms").doc(ROOM_CODE).update({
    status: "FINISHED",
    winnerUid: ALICE_UID,
    hostHp: 45,
    guestHp: 0,
    updatedAt: new Date(Date.now() - 100),
  }));
  await assertFails(bobDb.collection("rooms").doc(ROOM_CODE).update({
    hostHp: 100,
    updatedAt: new Date(Date.now() - 50),
  }));
});
