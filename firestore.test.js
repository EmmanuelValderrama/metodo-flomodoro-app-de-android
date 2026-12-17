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

function validSessionPayload(uid, overrides = {}) {
  const now = Date.now();
  return {
    userId: uid,
    taskTitle: "Estudiar Arquitectura",
    category: "STUDY",
    subTag: "Lectura",
    location: "Biblioteca",
    startedAtMillis: now - 1500000,
    endedAtMillis: now,
    focusSeconds: 1500,
    earnedBreakSeconds: 300,
    actualBreakSeconds: 0,
    breakRatioDivisor: 5,
    focusQuality: 4,
    distractionCount: 1,
    notes: "Repasar capítulo 2",
    manualEntry: false,
    createdAt: new Date(now - 1000),
    updatedAt: new Date(now - 1000),
    ...overrides,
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

test("Unauthenticated user: cannot read or write sessions", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("sessions").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("sessions").doc("s1").set(validSessionPayload(ALICE_UID))
  );
});

test("Authenticated owner: valid Kotlin-aligned create and partial update succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const docRef = aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("session_1");

  await assertSucceeds(docRef.set(validSessionPayload(ALICE_UID)));

  // Partial update of actualBreakSeconds after break ends
  await assertSucceeds(
    docRef.update({
      actualBreakSeconds: 300,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // List subcollection matches Kotlin Query.snapshots()
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").orderBy("endedAtMillis", "desc").get()
  );
});

test("Security bounds: rejects ghost fields, @DocumentId id field, future timestamps, and invalid category", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("sessions");

  // Rejects extra "id" field (which would break @DocumentId deserialization)
  await assertFails(col.doc("s_id").set(validSessionPayload(ALICE_UID, { id: "s_id" })));

  // Rejects ghost field
  await assertFails(col.doc("s_ghost").set(validSessionPayload(ALICE_UID, { isAdmin: true })));

  // Rejects future timestamp
  await assertFails(col.doc("s_future").set(validSessionPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) })));

  // Rejects invalid category
  await assertFails(col.doc("s_cat").set(validSessionPayload(ALICE_UID, { category: "GAMING" })));

  // Rejects immutable createdAt mutation on update
  await assertSucceeds(col.doc("s_upd").set(validSessionPayload(ALICE_UID)));
  await assertFails(
    col.doc("s_upd").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user isolation: Alice cannot read, write, list, or delete Bob's sessions", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).collection("sessions").doc("bob_s1").set(
      validSessionPayload(BOB_UID)
    );
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("sessions").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("sessions").doc("bob_s1").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("sessions").doc("bob_s1").update({
      actualBreakSeconds: 999,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("sessions").doc("bob_s1").delete());
});
