const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE = "alice_uid";
const BOB = "bob_uid";
const CHARLIE = "charlie_uid";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function roomPayload(hostId, memberUids = [hostId], overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    roomCode: "RH4K9P",
    hostId,
    mapId: "mansion",
    publicRoom: false,
    passwordEnabled: true,
    passwordHash: "a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4e5f6a1b2",
    phase: "LOBBY",
    roundNumber: 0,
    seekerId: "",
    firstCaughtId: "",
    nextSeekerId: "",
    winnerSide: "NONE",
    phaseEndsAtMs: 0,
    roundStartedAtMs: 0,
    maxPlayers: 12,
    memberUids,
    playerCount: memberUids.length,
    lastEventText: "Room created",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function memberPayload(uid, roomId, memberUids, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    roomId,
    displayName: "Hunter",
    colorIndex: 7,
    readyState: true,
    role: "HIDER",
    caughtState: false,
    caughtAtMs: 0,
    caughtOrder: 0,
    posX: 0.0,
    posY: 0.1,
    posZ: 7.5,
    yaw: 0.0,
    animState: "IDLE",
    hidingSpotId: "",
    micEnabled: false,
    speakingState: false,
    voiceChannel: "LIVE",
    memberUids,
    lastSeenMs: Date.now() - 1000,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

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

test("Unauthenticated users are denied all access", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("players").doc(ALICE).get());
  await assertFails(unauth.collection("rooms").where("publicRoom", "==", true).get());
});

test("Player profile is strictly owner-isolated", async () => {
  const alice = testEnv.authenticatedContext(ALICE).firestore();
  const bob = testEnv.authenticatedContext(BOB).firestore();
  const now = new Date(Date.now() - 1000);
  await assertSucceeds(
    alice.collection("players").doc(ALICE).set({
      userId: ALICE,
      displayName: "Alice",
      colorIndex: 0,
      wins: 0,
      catches: 0,
      matchesPlayed: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bob.collection("players").doc(ALICE).get());
  await assertFails(alice.collection("players").doc(ALICE).update({ colorIndex: 99, updatedAt: new Date(Date.now() - 500) }));
  // Bulk stat spoofing MUST FAIL
  await assertFails(alice.collection("players").doc(ALICE).update({ wins: 999, updatedAt: new Date(Date.now() - 500) }));
  // Legitimate +1 round win MUST SUCCEED
  await assertSucceeds(alice.collection("players").doc(ALICE).update({ wins: 1, matchesPlayed: 1, updatedAt: new Date(Date.now() - 500) }));
});

test("Room creation, atomic join with sibling memberUids sync, and room isolation", async () => {
  const alice = testEnv.authenticatedContext(ALICE).firestore();
  const bob = testEnv.authenticatedContext(BOB).firestore();
  const charlie = testEnv.authenticatedContext(CHARLIE).firestore();
  const now = new Date(Date.now() - 1000);

  // Alice creates room + member atomically
  const b1 = alice.batch();
  b1.set(alice.collection("rooms").doc("RH4K9P"), roomPayload(ALICE, [ALICE]));
  b1.set(alice.collection("rooms").doc("RH4K9P").collection("members").doc(ALICE), memberPayload(ALICE, "RH4K9P", [ALICE]));
  await assertSucceeds(b1.commit());

  // Bob joins atomically syncing memberUids on room + Alice's member doc + Bob's member doc
  const b2 = bob.batch();
  b2.update(bob.collection("rooms").doc("RH4K9P"), {
    memberUids: [ALICE, BOB],
    playerCount: 2,
    updatedAt: now,
  });
  b2.update(bob.collection("rooms").doc("RH4K9P").collection("members").doc(ALICE), {
    memberUids: [ALICE, BOB],
    updatedAt: now,
  });
  b2.set(bob.collection("rooms").doc("RH4K9P").collection("members").doc(BOB), memberPayload(BOB, "RH4K9P", [ALICE, BOB]));
  await assertSucceeds(b2.commit());

  // Kotlin aligned member list query succeeds for member Bob
  await assertSucceeds(
    bob.collection("rooms").doc("RH4K9P").collection("members").where("memberUids", "array-contains", BOB).get()
  );
  // Outsider Charlie gets denied on direct get, unfiltered list, and cross-user list; own-uid filter returns 0 docs
  await assertFails(
    charlie.collection("rooms").doc("RH4K9P").collection("members").doc(ALICE).get()
  );
  await assertFails(
    charlie.collection("rooms").doc("RH4K9P").collection("members").get()
  );
  await assertFails(
    charlie.collection("rooms").doc("RH4K9P").collection("members").where("memberUids", "array-contains", ALICE).get()
  );
  const charlieSnap = await charlie
    .collection("rooms").doc("RH4K9P").collection("members").where("memberUids", "array-contains", CHARLIE).get();
  if (charlieSnap.size !== 0) {
    throw new Error(`Expected 0 leaked member docs for outsider, got ${charlieSnap.size}`);
  }
  // Public room creation and passwordless room creation MUST FAIL
  await assertFails(
    charlie.collection("rooms").doc("PUB123").set(roomPayload(CHARLIE, [CHARLIE], { roomCode: "PUB123", publicRoom: true }))
  );
  await assertFails(
    charlie.collection("rooms").doc("NOPASS").set(roomPayload(CHARLIE, [CHARLIE], { roomCode: "NOPASS", passwordEnabled: false, passwordHash: "" }))
  );
  // Outsider browsing public rooms MUST FAIL
  await assertFails(
    charlie.collection("rooms").where("publicRoom", "==", true).where("phase", "==", "LOBBY").get()
  );
  // Weak / non-SHA-256 passwordHash MUST FAIL
  await assertFails(
    charlie.collection("rooms").doc("WEAK99").set(roomPayload(CHARLIE, [CHARLIE], { roomCode: "WEAK99", passwordHash: "short_not_sha256" }))
  );
});

test("Round lifecycle: start, hiding->seeking, catch enforces Seeker & phase, props, leave", async () => {
  const alice = testEnv.authenticatedContext(ALICE).firestore();
  const bob = testEnv.authenticatedContext(BOB).firestore();
  const charlie = testEnv.authenticatedContext(CHARLIE).firestore();
  const now = new Date(Date.now() - 1000);

  // Setup room with Alice (host) and Bob
  const b1 = alice.batch();
  b1.set(alice.collection("rooms").doc("RH4K9P"), roomPayload(ALICE, [ALICE]));
  b1.set(alice.collection("rooms").doc("RH4K9P").collection("members").doc(ALICE), memberPayload(ALICE, "RH4K9P", [ALICE]));
  await assertSucceeds(b1.commit());

  const b2 = bob.batch();
  b2.update(bob.collection("rooms").doc("RH4K9P"), { memberUids: [ALICE, BOB], playerCount: 2, updatedAt: now });
  b2.update(bob.collection("rooms").doc("RH4K9P").collection("members").doc(ALICE), { memberUids: [ALICE, BOB], updatedAt: now });
  b2.set(bob.collection("rooms").doc("RH4K9P").collection("members").doc(BOB), memberPayload(BOB, "RH4K9P", [ALICE, BOB]));
  await assertSucceeds(b2.commit());

  // Non-host Bob cannot start round
  await assertFails(
    bob.collection("rooms").doc("RH4K9P").update({ phase: "HIDING", roundNumber: 1, seekerId: ALICE, updatedAt: now })
  );

  // Host Alice starts round (HIDING, Alice is Seeker, Bob is Hider)
  const startBatch = alice.batch();
  startBatch.update(alice.collection("rooms").doc("RH4K9P"), {
    phase: "HIDING",
    roundNumber: 1,
    seekerId: ALICE,
    firstCaughtId: "",
    nextSeekerId: "",
    winnerSide: "NONE",
    roundStartedAtMs: Date.now() - 1000,
    phaseEndsAtMs: Date.now() + 29000,
    lastEventText: "30s to hide!",
    updatedAt: now,
  });
  startBatch.update(alice.collection("rooms").doc("RH4K9P").collection("members").doc(ALICE), {
    role: "SEEKER", caughtState: false, caughtAtMs: 0, caughtOrder: 0, updatedAt: now,
  });
  startBatch.update(alice.collection("rooms").doc("RH4K9P").collection("members").doc(BOB), {
    role: "HIDER", caughtState: false, caughtAtMs: 0, caughtOrder: 0, updatedAt: now,
  });
  await assertSucceeds(startBatch.commit());

  // Catch denied during HIDING phase
  await assertFails(
    alice.collection("rooms").doc("RH4K9P").collection("members").doc(BOB).update({
      role: "SPECTATOR", caughtState: true, caughtAtMs: Date.now() - 500, caughtOrder: 1,
      animState: "CAUGHT", hidingSpotId: "", voiceChannel: "SPECTATOR", updatedAt: now,
    })
  );

  // Early timer-skip attack: non-host Bob CANNOT jump HIDING -> SEEKING while 29s remain!
  await assertFails(
    bob.collection("rooms").doc("RH4K9P").update({
      phase: "SEEKING",
      phaseEndsAtMs: Date.now() + 300000,
      lastEventText: "Cheating early release!",
      updatedAt: now,
    })
  );

  // Set hiding phase timer expired (as server time passes 30s) via rules-disabled fixture
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("rooms").doc("RH4K9P").update({ phaseEndsAtMs: Date.now() - 500 });
  });

  // Legitimate advance HIDING -> SEEKING once 30s elapsed
  await assertSucceeds(
    bob.collection("rooms").doc("RH4K9P").update({
      phase: "SEEKING",
      phaseEndsAtMs: Date.now() + 300000,
      lastEventText: "Seeker released!",
      updatedAt: now,
    })
  );

  // Non-seeker Bob cannot catch Alice
  await assertFails(
    bob.collection("rooms").doc("RH4K9P").collection("members").doc(ALICE).update({
      role: "SPECTATOR", caughtState: true, caughtAtMs: Date.now() - 500, caughtOrder: 1,
      animState: "CAUGHT", hidingSpotId: "", voiceChannel: "SPECTATOR", updatedAt: now,
    })
  );

  // Interactive prop with occupiedHint: true MUST FAIL (zero Seeker hints!)
  await assertFails(
    bob.collection("rooms").doc("RH4K9P").collection("props").doc("m_wardrobe_leak").set({
      roomId: "RH4K9P",
      propKey: "m_wardrobe_leak",
      openState: true,
      rustleSeq: 1,
      lastActorId: BOB,
      occupiedHint: true,
      memberUids: [ALICE, BOB],
      updatedAt: now,
    })
  );
  // Interactive prop with occupiedHint: false allowed for member, denied for outsider
  await assertSucceeds(
    bob.collection("rooms").doc("RH4K9P").collection("props").doc("m_wardrobe_1").set({
      roomId: "RH4K9P",
      propKey: "m_wardrobe_1",
      openState: true,
      rustleSeq: 1,
      lastActorId: BOB,
      occupiedHint: false,
      memberUids: [ALICE, BOB],
      updatedAt: now,
    })
  );
  await assertFails(
    charlie.collection("rooms").doc("RH4K9P").collection("props").doc("m_wardrobe_1").get()
  );
  // Non-seeker Bob cannot spoof round victory or firstCaughtId
  await assertFails(
    bob.collection("rooms").doc("RH4K9P").update({
      phase: "RESULTS",
      winnerSide: "HIDERS",
      firstCaughtId: ALICE,
      nextSeekerId: ALICE,
      updatedAt: now,
    })
  );
  // Seeker Alice cannot self-catch
  await assertFails(
    alice.collection("rooms").doc("RH4K9P").collection("members").doc(ALICE).update({
      role: "SPECTATOR", caughtState: true, caughtAtMs: Date.now() - 500, caughtOrder: 1,
      animState: "CAUGHT", hidingSpotId: "", voiceChannel: "SPECTATOR", updatedAt: now,
    })
  );
  // Non-host Bob cannot declare HIDERS victory directly
  await assertFails(
    bob.collection("rooms").doc("RH4K9P").update({
      phase: "RESULTS", winnerSide: "HIDERS", lastEventText: "spoof", updatedAt: now,
    })
  );
  // Outsider Charlie cannot tamper with memberUids sync on member doc
  await assertFails(
    charlie.collection("rooms").doc("RH4K9P").collection("members").doc(BOB).update({
      memberUids: [ALICE, BOB], updatedAt: now,
    })
  );

  // Seeker Alice catches Bob and records firstCaughtId / nextSeekerId / RESULTS
  const catchBatch = alice.batch();
  catchBatch.update(alice.collection("rooms").doc("RH4K9P").collection("members").doc(BOB), {
    role: "SPECTATOR", caughtState: true, caughtAtMs: Date.now() - 500, caughtOrder: 1,
    animState: "CAUGHT", hidingSpotId: "", voiceChannel: "SPECTATOR", updatedAt: now,
  });
  catchBatch.update(alice.collection("rooms").doc("RH4K9P"), {
    firstCaughtId: BOB,
    nextSeekerId: BOB,
    phase: "RESULTS",
    winnerSide: "SEEKER",
    phaseEndsAtMs: Date.now() - 500,
    lastEventText: "Bob caught FIRST!",
    updatedAt: now,
  });
  await assertSucceeds(catchBatch.commit());

  // Non-host Bob cannot hijack hostId when leaving
  const hijackBatch = bob.batch();
  hijackBatch.update(bob.collection("rooms").doc("RH4K9P"), {
    memberUids: [ALICE], playerCount: 1, hostId: BOB, updatedAt: now,
  });
  hijackBatch.update(bob.collection("rooms").doc("RH4K9P").collection("members").doc(ALICE), {
    memberUids: [ALICE], updatedAt: now,
  });
  hijackBatch.delete(bob.collection("rooms").doc("RH4K9P").collection("members").doc(BOB));
  await assertFails(hijackBatch.commit());

  // Valid leave by Bob keeping Alice as host
  const leaveBatch = bob.batch();
  leaveBatch.update(bob.collection("rooms").doc("RH4K9P"), {
    memberUids: [ALICE], playerCount: 1, hostId: ALICE, updatedAt: now,
  });
  leaveBatch.update(bob.collection("rooms").doc("RH4K9P").collection("members").doc(ALICE), {
    memberUids: [ALICE], updatedAt: now,
  });
  leaveBatch.delete(bob.collection("rooms").doc("RH4K9P").collection("members").doc(BOB));
  await assertSucceeds(leaveBatch.commit());
});

test("Voice signaling is isolated to sender and receiver", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("rooms").doc("RH4K9P").set(roomPayload(ALICE, [ALICE, BOB]));
  });
  const alice = testEnv.authenticatedContext(ALICE).firestore();
  const bob = testEnv.authenticatedContext(BOB).firestore();
  const charlie = testEnv.authenticatedContext(CHARLIE).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    alice.collection("rooms").doc("RH4K9P").collection("voiceSignals").doc("sig1").set({
      roomId: "RH4K9P",
      fromUid: ALICE,
      toUid: BOB,
      signalType: "OFFER",
      payload: "v=0...",
      createdAt: now,
    })
  );
  await assertSucceeds(
    bob.collection("rooms").doc("RH4K9P").collection("voiceSignals")
      .where("toUid", "==", BOB)
      .limit(40)
      .get()
  );
  await assertSucceeds(
    alice.collection("rooms")
      .where("memberUids", "array-contains", ALICE)
      .limit(10)
      .get()
  );
  await assertFails(
    charlie.collection("rooms").doc("RH4K9P").collection("voiceSignals").doc("sig1").get()
  );
  // Voice signal to non-member outsider Charlie MUST FAIL
  await assertFails(
    alice.collection("rooms").doc("RH4K9P").collection("voiceSignals").doc("sig_bad").set({
      roomId: "RH4K9P",
      fromUid: ALICE,
      toUid: CHARLIE,
      signalType: "OFFER",
      payload: "v=0...",
      createdAt: now,
    })
  );
  // Mid-flight WebRTC signal tampering (update) MUST FAIL (immutable!)
  await assertFails(
    bob.collection("rooms").doc("RH4K9P").collection("voiceSignals").doc("sig1").update({
      payload: "evil_sdp_override",
    })
  );
});

test("Red-Team attack simulation: all 9 game-breaking & database exploits blocked", async () => {
  const alice = testEnv.authenticatedContext(ALICE).firestore();
  const bob = testEnv.authenticatedContext(BOB).firestore();
  const charlie = testEnv.authenticatedContext(CHARLIE).firestore();
  const now = new Date(Date.now() - 1000);

  // Attack 1: Create room with spoofed roundNumber = 999
  await assertFails(
    alice.collection("rooms").doc("SPOOF1").set(roomPayload(ALICE, [ALICE], { roomCode: "SPOOF1", roundNumber: 999 }))
  );

  // Setup valid room with Alice (host), Bob (Seeker), Charlie (Hider)
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("rooms").doc("SEC999").set(roomPayload(ALICE, [ALICE, BOB, CHARLIE], {
      roomCode: "SEC999",
      phase: "SEEKING",
      roundNumber: 1,
      seekerId: BOB,
      firstCaughtId: CHARLIE,
      nextSeekerId: CHARLIE,
      phaseEndsAtMs: Date.now() + 200000,
    }));
    await db.collection("rooms").doc("SEC999").collection("members").doc(ALICE).set(
      memberPayload(ALICE, "SEC999", [ALICE, BOB, CHARLIE], { role: "HIDER" })
    );
    await db.collection("rooms").doc("SEC999").collection("members").doc(BOB).set(
      memberPayload(BOB, "SEC999", [ALICE, BOB, CHARLIE], { role: "SEEKER" })
    );
    await db.collection("rooms").doc("SEC999").collection("members").doc(CHARLIE).set(
      memberPayload(CHARLIE, "SEC999", [ALICE, BOB, CHARLIE], { role: "SPECTATOR", caughtState: true, caughtOrder: 1, voiceChannel: "SPECTATOR" })
    );
    await db.collection("rooms").doc("SEC999").collection("props").doc("p1").set({
      roomId: "SEC999", propKey: "p1", openState: false, rustleSeq: 3, lastActorId: ALICE,
      occupiedHint: false, memberUids: [ALICE, BOB, CHARLIE], updatedAt: now,
    });
  });

  // Attack 2: Spoof role=SEEKER on member join create
  const badJoin = charlie.batch();
  badJoin.set(charlie.collection("rooms").doc("JOINX1"), roomPayload(CHARLIE, [CHARLIE], { roomCode: "JOINX1" }));
  badJoin.set(charlie.collection("rooms").doc("JOINX1").collection("members").doc(CHARLIE),
    memberPayload(CHARLIE, "JOINX1", [CHARLIE], { role: "SEEKER" })
  );
  await assertFails(badJoin.commit());

  // Attack 3: Seeker Bob tries to overwrite firstCaughtId & nextSeekerId from Charlie -> Alice
  await assertFails(
    bob.collection("rooms").doc("SEC999").update({
      firstCaughtId: ALICE, nextSeekerId: ALICE, lastEventText: "rigged", updatedAt: now,
    })
  );

  // Attack 4: Seeker Bob tries to jump phase backward SEEKING -> HIDING
  await assertFails(
    bob.collection("rooms").doc("SEC999").update({
      phase: "HIDING", winnerSide: "NONE", lastEventText: "rewind", updatedAt: now,
    })
  );

  // Attack 5: Double-catching already caught Charlie to alter caughtOrder
  await assertFails(
    bob.collection("rooms").doc("SEC999").collection("members").doc(CHARLIE).update({
      role: "SPECTATOR", caughtState: true, caughtAtMs: Date.now() - 100, caughtOrder: 2,
      animState: "CAUGHT", hidingSpotId: "", voiceChannel: "SPECTATOR", updatedAt: now,
    })
  );

  // Attack 6: Caught player Charlie trying to re-enter a hiding spot
  await assertFails(
    charlie.collection("rooms").doc("SEC999").collection("members").doc(CHARLIE).update({
      hidingSpotId: "m_wardrobe_1", updatedAt: now,
    })
  );

  // Attack 7: Prop rustleSeq jump attack (3 -> 9999) & rollback attack (3 -> 0)
  await assertFails(
    alice.collection("rooms").doc("SEC999").collection("props").doc("p1").update({
      openState: true, rustleSeq: 9999, lastActorId: ALICE, occupiedHint: false, updatedAt: now,
    })
  );
  await assertFails(
    alice.collection("rooms").doc("SEC999").collection("props").doc("p1").update({
      openState: true, rustleSeq: 0, lastActorId: ALICE, occupiedHint: false, updatedAt: now,
    })
  );
  // Valid +1 prop update still succeeds
  await assertSucceeds(
    alice.collection("rooms").doc("SEC999").collection("props").doc("p1").update({
      openState: true, rustleSeq: 4, lastActorId: ALICE, occupiedHint: false, updatedAt: now,
    })
  );

  // Attack 8: Host Alice tries to assign fake non-member UID as seekerId
  await assertFails(
    alice.collection("rooms").doc("SEC999").update({
      seekerId: "ghost_hacker_uid", updatedAt: now,
    })
  );

  // Attack 9: Wildcard arbitrary collection probe denied
  await assertFails(charlie.collection("admin").doc("secrets").get());
  await assertFails(charlie.collection("users").doc(ALICE).set({ hacked: true }));
});
