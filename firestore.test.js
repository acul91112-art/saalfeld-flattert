const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTimestamp(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

function futureTimestamp(msAhead = 120000) {
  return new Date(Date.now() + msAhead);
}

function validUserAccountPayload(uid, username = "SaalfeldAmsel") {
  const ts = pastTimestamp(10000);
  return {
    userId: uid,
    username,
    usernameLower: username.toLowerCase(),
    email: `${uid}@example.com`,
    avatarId: "kingfisher",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validPublicProfilePayload(uid, username = "SaalfeldAmsel") {
  const ts = pastTimestamp(10000);
  return {
    userId: uid,
    username,
    usernameLower: username.toLowerCase(),
    avatarId: "kingfisher",
    publicProfile: true,
    totalBirds: 0,
    totalSpecies: 0,
    totalPoints: 0,
    rarity1Species: 0,
    rarity2Species: 0,
    rarity3Species: 0,
    rarity4Species: 0,
    rarity5Species: 0,
    rarity1Birds: 0,
    rarity2Birds: 0,
    rarity3Birds: 0,
    rarity4Birds: 0,
    rarity5Birds: 0,
    weekKey: "2026-W51",
    weekBirds: 0,
    weekPoints: 0,
    monthKey: "2026-12",
    monthBirds: 0,
    monthPoints: 0,
    yearKey: "2026",
    yearBirds: 0,
    yearPoints: 0,
    createdAt: ts,
    updatedAt: ts,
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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user: denied all reads and writes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validUserAccountPayload(ALICE_UID))
  );
  await assertFails(
    unauthDb
      .collection("publicProfiles")
      .where("publicProfile", "==", true)
      .limit(200)
      .get()
  );
  await assertFails(
    unauthDb.collection("publicProfiles").doc(ALICE_UID).set(validPublicProfilePayload(ALICE_UID))
  );
});

test("UserAccount: owner create, partial update, and strict rejection of cross-user or ghost fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Valid create (matches BirdRepository.saveOrUpdateProfile)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validUserAccountPayload(ALICE_UID))
  );

  // Valid partial update (mutable fields only, createdAt preserved)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      username: "EisvogelSaale",
      usernameLower: "eisvogelsaale",
      email: "alice@example.com",
      avatarId: "robin",
      updatedAt: pastTimestamp(1000),
    })
  );

  // Reject changing createdAt
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastTimestamp(500),
      updatedAt: pastTimestamp(500),
    })
  );

  // Reject ghost field on fresh create (like @DocumentId docId)
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      ...validUserAccountPayload(BOB_UID, "BobSpecht"),
      docId: BOB_UID,
    })
  );

  // Reject future timestamp
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      ...validUserAccountPayload(BOB_UID, "BobSpecht"),
      createdAt: futureTimestamp(),
      updatedAt: futureTimestamp(),
    })
  );

  // Cross-user read/write blocked (protects email PII)
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      username: "Hijacked",
      updatedAt: pastTimestamp(500),
    })
  );
  await assertFails(aliceDb.collection("users").get());
});

test("PublicBirdProfile: owner create/update, filtered query alignment, and unfiltered denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("publicProfiles").doc(ALICE_UID).set(validPublicProfilePayload(ALICE_UID))
  );

  // Profile metadata update (Branch 1 of rules update)
  await assertSucceeds(
    aliceDb.collection("publicProfiles").doc(ALICE_UID).update({
      username: "ThueringenUhu",
      usernameLower: "thueringenuhu",
      avatarId: "owl",
      updatedAt: pastTimestamp(2000),
    })
  );

  // Sighting stats rollup update (Branch 2 of rules update)
  await assertSucceeds(
    aliceDb.collection("publicProfiles").doc(ALICE_UID).update({
      totalBirds: 5,
      totalSpecies: 1,
      totalPoints: 100,
      rarity1Species: 1,
      rarity2Species: 0,
      rarity3Species: 0,
      rarity4Species: 0,
      rarity5Species: 0,
      rarity1Birds: 5,
      rarity2Birds: 0,
      rarity3Birds: 0,
      rarity4Birds: 0,
      rarity5Birds: 0,
      weekKey: "2026-W51",
      weekBirds: 5,
      weekPoints: 100,
      monthKey: "2026-12",
      monthBirds: 5,
      monthPoints: 100,
      yearKey: "2026",
      yearBirds: 5,
      yearPoints: 100,
      updatedAt: pastTimestamp(1000),
    })
  );

  // Matches BirdRepository.observePublicProfiles()
  await assertSucceeds(
    bobDb.collection("publicProfiles").where("publicProfile", "==", true).limit(200).get()
  );

  // Unfiltered query must fail
  await assertFails(bobDb.collection("publicProfiles").get());

  // Cross-user tamper must fail
  await assertFails(
    bobDb.collection("publicProfiles").doc(ALICE_UID).update({
      totalBirds: 9999,
      updatedAt: pastTimestamp(500),
    })
  );

  // Oversized avatarBase64 (> 80000 chars) must fail
  await assertFails(
    bobDb.collection("publicProfiles").doc(BOB_UID).set({
      ...validPublicProfilePayload(BOB_UID, "BobSpecht"),
      avatarBase64: "a".repeat(80001),
    })
  );
});

test("SpeciesProgress & Sightings: valid writes, immutability, and bounds checks", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastTimestamp(5000);

  // SpeciesProgress create & update (matches BirdRepository.syncPendingSightings)
  const progressRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("speciesProgress")
    .doc("amsel");

  await assertSucceeds(
    progressRef.set({
      userId: ALICE_UID,
      speciesId: "amsel",
      rarity: 1,
      count: 5,
      discovered: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    progressRef.update({
      count: 8,
      discovered: true,
      updatedAt: pastTimestamp(1000),
    })
  );

  // Cannot mutate species rarity or createdAt
  await assertFails(
    progressRef.update({
      rarity: 5,
      updatedAt: pastTimestamp(500),
    })
  );

  // Sighting create (matches BirdRepository.syncPendingSightings)
  const sightingRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("sightings")
    .doc("sighting_1");

  await assertSucceeds(
    sightingRef.set({
      userId: ALICE_UID,
      speciesId: "amsel",
      germanName: "Amsel",
      rarity: 1,
      count: 5,
      pointsEarned: 100,
      source: "REGISTER",
      weekKey: "2026-W51",
      monthKey: "2026-12",
      yearKey: "2026",
      createdAt: ts,
    })
  );

  // Sighting log is append-only (no update)
  await assertFails(sightingRef.update({ count: 50 }));

  // Invalid source enum must fail
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("sightings")
      .doc("sighting_bad")
      .set({
        userId: ALICE_UID,
        speciesId: "amsel",
        germanName: "Amsel",
        rarity: 1,
        count: 1,
        pointsEarned: 60,
        source: "HACKED_SOURCE",
        weekKey: "2026-W51",
        monthKey: "2026-12",
        yearKey: "2026",
        createdAt: ts,
      })
  );

  // Cross-user subcollection read denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("speciesProgress").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("sightings").get()
  );
});

test("Friends subcollection: adding real friend succeeds, self-add & nonexistent friend fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("publicProfiles").doc(ALICE_UID).set(validPublicProfilePayload(ALICE_UID))
  );
  await assertSucceeds(
    bobDb.collection("publicProfiles").doc(BOB_UID).set(validPublicProfilePayload(BOB_UID, "BobSpecht"))
  );

  // Alice adds Bob
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("friends").doc(BOB_UID).set({
      userId: ALICE_UID,
      friendUid: BOB_UID,
      friendUsername: "BobSpecht",
      createdAt: pastTimestamp(2000),
    })
  );

  // Alice lists her friends
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("friends").get()
  );

  // Cannot add self as friend
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("friends").doc(ALICE_UID).set({
      userId: ALICE_UID,
      friendUid: ALICE_UID,
      friendUsername: "SaalfeldAmsel",
      createdAt: pastTimestamp(2000),
    })
  );

  // Cannot add nonexistent profile UID
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("friends").doc("ghost_999").set({
      userId: ALICE_UID,
      friendUid: "ghost_999",
      friendUsername: "GeistVogel",
      createdAt: pastTimestamp(2000),
    })
  );

  // Bob cannot delete or read Alice's friends
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("friends").doc(BOB_UID).get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("friends").doc(BOB_UID).delete()
  );

  // Alice can remove friend
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("friends").doc(BOB_UID).delete()
  );
});
