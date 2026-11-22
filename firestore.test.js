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

test("Unauthenticated user: cannot read or write user profiles or messages", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      darkMode: true,
      biometricLockEnabled: false,
      floatingButtonEnabled: false,
      highThinkingEnabled: false,
      masterSecretCode: "*#007#*",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("messages").get());
});

test("Authenticated owner: valid UserProfile create and partial update succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      displayName: "Alice",
      darkMode: true,
      biometricLockEnabled: false,
      floatingButtonEnabled: false,
      highThinkingEnabled: false,
      masterSecretCode: "*#007#*",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update of preferences succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      darkMode: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      darkMode: true,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Authenticated owner: valid ChatMessageDoc create, list, and delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("messages").doc("msg_1").set({
      userId: ALICE_UID,
      sender: "USER",
      text: "Ejecutar análisis profundo de seguridad",
      hasImage: false,
      modelUsed: "gemini-3.8-flash",
      highThinking: false,
      createdAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("messages").orderBy("createdAt").get()
  );

  // Reject invalid sender enum
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("messages").doc("msg_2").set({
      userId: ALICE_UID,
      sender: "ADMIN",
      text: "Invalid sender",
      highThinking: false,
      createdAt: created,
    })
  );

  // Reject @DocumentId id key in map
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("messages").doc("msg_3").set({
      id: "msg_3",
      userId: ALICE_UID,
      sender: "GEMINI",
      text: "With forbidden id",
      highThinking: false,
      createdAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("messages").doc("msg_1").delete()
  );
});

test("Cross-user isolation: Alice cannot read or write Bob's profile or messages", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    const ts = new Date(Date.now() - 10000);
    await db.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      darkMode: true,
      biometricLockEnabled: false,
      floatingButtonEnabled: false,
      highThinkingEnabled: false,
      masterSecretCode: "*#007#*",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(BOB_UID).collection("messages").doc("bob_msg").set({
      userId: BOB_UID,
      sender: "USER",
      text: "Bob private message",
      highThinking: false,
      createdAt: ts,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).update({ darkMode: false }));
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("messages").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("messages").doc("bob_msg").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("messages").doc("bob_msg").delete());
});
