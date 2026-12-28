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

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

function validBackup(userId, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId,
    fileName: "foto_liburan.jpg",
    category: "IMAGE",
    sizeBytes: 245678,
    localPath: "/storage/emulated/0/DCIM/Camera/foto_liburan.jpg",
    mimeType: "image/jpeg",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Unauthenticated users cannot read, list, or write backups", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("backups").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("backups")
      .doc("b1")
      .set(validBackup(ALICE_UID))
  );
});

test("Owner can create, read, list, update, and delete own backup metadata", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("backups");
  const ref = col.doc("b1");

  // Empty list must succeed
  await assertSucceeds(col.orderBy("updatedAt", "desc").get());

  // Create without @DocumentId 'id'
  await assertSucceeds(ref.set(validBackup(ALICE_UID)));
  await assertSucceeds(ref.get());
  await assertSucceeds(col.orderBy("updatedAt", "desc").get());

  // Partial update preserves createdAt and userId
  await assertSucceeds(
    ref.update({
      fileName: "foto_pantai.jpg",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(ref.delete());
});

test("Cross-user access is strictly denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(ALICE_UID)
      .collection("backups")
      .doc("b1")
      .set(validBackup(ALICE_UID));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceCol = bobDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("backups");
  await assertFails(aliceCol.get());
  await assertFails(aliceCol.doc("b1").get());
  await assertFails(aliceCol.doc("b1").update({ fileName: "hijack.jpg" }));
  await assertFails(aliceCol.doc("b1").delete());
  await assertFails(aliceCol.doc("b2").set(validBackup(BOB_UID)));
});

test("Validation rejects spoofed userId, extra id key, invalid category, negative size, and future timestamp", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("backups");

  await assertFails(col.doc("bad1").set(validBackup(BOB_UID)));
  await assertFails(
    col.doc("bad2").set(validBackup(ALICE_UID, { id: "bad2" }))
  );
  await assertFails(
    col.doc("bad3").set(validBackup(ALICE_UID, { category: "UNKNOWN" }))
  );
  await assertFails(
    col.doc("bad4").set(validBackup(ALICE_UID, { sizeBytes: -10 }))
  );
  await assertFails(
    col.doc("bad5").set(validBackup(ALICE_UID, { fileName: "" }))
  );
  await assertFails(
    col
      .doc("bad6")
      .set(validBackup(ALICE_UID, { updatedAt: new Date(Date.now() + 60000) }))
  );
});

test("Update rejects changing immutable userId or createdAt", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("backups")
    .doc("b1");

  await assertSucceeds(ref.set(validBackup(ALICE_UID)));
  await assertFails(ref.update({ userId: BOB_UID }));
  await assertFails(
    ref.update({ createdAt: new Date(Date.now() - 10000) })
  );
});

test("Default deny blocks unrelated collections", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("public").doc("info").get());
  await assertFails(
    aliceDb.collection("public").doc("info").set({ text: "nope" })
  );
});
