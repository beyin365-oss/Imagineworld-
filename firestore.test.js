const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTime(msAgo = 2000) {
  return new Date(Date.now() - msAgo);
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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function validUserProfile(uid) {
  const ts = pastTime(5000);
  return {
    userId: uid,
    displayName: "SkyExplorer",
    email: "alice@example.com",
    characterColor: "#2EC4B6",
    hatStyle: "AVIATOR",
    xp: 120,
    level: 2,
    treasuresFound: 4,
    matchesPlayed: 2,
    matchesWon: 1,
    inventionsCreated: 3,
    unlockedBiomes: ["SUNSPIRE", "AMBER_CANYON"],
    unlockedHats: ["EXPLORER", "AVIATOR"],
    achievements: ["FIRST_INVENTION"],
    createdAt: ts,
    updatedAt: ts,
  };
}

function validRoom(hostId, overrides = {}) {
  const ts = pastTime(5000);
  return {
    hostId,
    roomCode: "IMAG42",
    title: "Sunspire Race",
    mode: "TREASURE_HUNT",
    biome: "SUNSPIRE",
    visibility: "PUBLIC",
    status: "WAITING",
    targetTreasures: 3,
    maxPlayers: 4,
    memberUids: [hostId],
    claimedTreasureIds: [],
    teamScore: 0,
    winnerUid: "",
    winnerName: "",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validInventionPart() {
  return {
    shape: "BOX",
    ox: 0.0,
    oy: 0.5,
    oz: 0.0,
    sx: 1.2,
    sy: 0.6,
    sz: 1.6,
    rotX: 0.0,
    rotY: 0.0,
    rotZ: 0.0,
    colorHex: "#F5A623",
    anim: "NONE",
  };
}

test("Unauthenticated users are denied across all collections", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("leaderboard").where("publicVisible", "==", true).get());
  await assertFails(db.collection("rooms").where("visibility", "==", "PUBLIC").get());
  await assertFails(db.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID)));
});

test("User profile isolates PII strictly to owner and rejects shadow fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hacked", updatedAt: pastTime(500) }));

  // Shadow/ghost field denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({ isAdmin: true, updatedAt: pastTime(500) })
  );
  // Future timestamp denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "FutureBot",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Public leaderboard allows filtered read without PII and protects ownership", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastTime(5000);

  // Checking non-existent leaderboard entry before initial create must succeed
  await assertSucceeds(aliceDb.collection("leaderboard").doc(ALICE_UID).get());

  await assertSucceeds(
    aliceDb.collection("leaderboard").doc(ALICE_UID).set({
      userId: ALICE_UID,
      publicVisible: true,
      displayName: "Alice",
      characterColor: "#F5A623",
      hatStyle: "CROWN",
      xp: 350,
      level: 3,
      treasuresFound: 9,
      matchesWon: 3,
      inventionsCreated: 5,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(bobDb.collection("leaderboard").where("publicVisible", "==", true).get());
  await assertFails(bobDb.collection("leaderboard").get()); // unfiltered denied
  await assertFails(bobDb.collection("leaderboard").doc(ALICE_UID).update({ xp: 99999, updatedAt: pastTime(500) }));
});

test("Multiplayer room lifecycle: create, join, start, claim, finish, terminal lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const roomRef = aliceDb.collection("rooms").doc("room_01");

  // Create
  await assertSucceeds(roomRef.set(validRoom(ALICE_UID)));

  // Lobby filtered query succeeds, unfiltered fails
  await assertSucceeds(bobDb.collection("rooms").where("visibility", "==", "PUBLIC").get());
  await assertFails(bobDb.collection("rooms").get());

  // Bob joins waiting room
  await assertSucceeds(
    bobDb.collection("rooms").doc("room_01").update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: pastTime(1000),
    })
  );

  // Non-host cannot start game
  await assertFails(
    bobDb.collection("rooms").doc("room_01").update({
      status: "PLAYING",
      updatedAt: pastTime(900),
    })
  );

  // Host starts game
  await assertSucceeds(
    roomRef.update({
      status: "PLAYING",
      updatedAt: pastTime(800),
    })
  );

  // Claim treasure
  await assertSucceeds(
    bobDb.collection("rooms").doc("room_01").update({
      claimedTreasureIds: ["t1"],
      teamScore: 1,
      updatedAt: pastTime(700),
    })
  );

  // Finish match
  await assertSucceeds(
    roomRef.update({
      status: "FINISHED",
      winnerUid: ALICE_UID,
      winnerName: "Alice",
      claimedTreasureIds: ["t1", "t2", "t3"],
      teamScore: 3,
      updatedAt: pastTime(600),
    })
  );

  // Terminal state lock: no updates allowed after FINISHED
  await assertFails(
    bobDb.collection("rooms").doc("room_01").update({
      winnerUid: BOB_UID,
      winnerName: "Bob",
      updatedAt: pastTime(500),
    })
  );
});

test("Room players & deployed 3D inventions enforce ownership and counter-play bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastTime(5000);

  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_02").set(validRoom(ALICE_UID))
  );

  // Checking non-existent room subcollection docs before initial create must succeed
  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_02").collection("players").doc(ALICE_UID).get()
  );
  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_02").collection("worldObjects").doc("boulder_1").get()
  );
  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_02").collection("inventions").doc("inv_1").get()
  );

  // Alice writes own player state
  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_02").collection("players").doc(ALICE_UID).set({
      userId: ALICE_UID,
      roomId: "room_02",
      displayName: "Alice",
      characterColor: "#2EC4B6",
      hatStyle: "EXPLORER",
      x: 1.5,
      y: 2.0,
      z: -3.2,
      rotationY: 45.0,
      animState: "RUN",
      activeInventionName: "SkyRotor",
      energy: 88.0,
      treasuresCount: 1,
      slowUntilMs: 0,
      visibility: "PUBLIC",
      memberUids: [ALICE_UID, BOB_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob cannot spoof Alice's position
  await assertFails(
    bobDb.collection("rooms").doc("room_02").collection("players").doc(ALICE_UID).update({
      x: 99.0,
      updatedAt: pastTime(500),
    })
  );

  // Bob can apply distractor slowdown pulse
  await assertSucceeds(
    bobDb.collection("rooms").doc("room_02").collection("players").doc(ALICE_UID).update({
      slowUntilMs: 123456789,
      updatedAt: pastTime(500),
    })
  );

  // Alice deploys AI invention
  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_02").collection("inventions").doc("inv_1").set({
      ownerId: ALICE_UID,
      ownerName: "Alice",
      roomId: "room_02",
      name: "SkyRotor Mk1",
      category: "FLYER",
      x: 2.0,
      y: 3.0,
      z: -4.0,
      rotationY: 0.0,
      scale: 1.0,
      primaryColorHex: "#F5A623",
      accentColorHex: "#2EC4B6",
      parts: [validInventionPart()],
      speedBonus: 4.5,
      liftPower: 9.0,
      carryCapacity: 1,
      bridgeSpan: 0.0,
      pushForce: 0.0,
      distractRadius: 0.0,
      energyCost: 18,
      durability: 100,
      active: true,
      visibility: "PUBLIC",
      memberUids: [ALICE_UID, BOB_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob queries room inventions with matching visibility filter
  await assertSucceeds(
    bobDb.collection("rooms").doc("room_02").collection("inventions").where("visibility", "==", "PUBLIC").get()
  );
  // Bob cannot delete Alice's invention
  await assertFails(
    bobDb.collection("rooms").doc("room_02").collection("inventions").doc("inv_1").delete()
  );
});
