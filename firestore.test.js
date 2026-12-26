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

test("Unauthenticated users cannot read or write any user data", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);
  await assertFails(unauth.doc(`users/${ALICE_UID}`).get());
  await assertFails(
    unauth.doc(`users/${ALICE_UID}`).set({
      userId: ALICE_UID,
      displayName: "Intruder",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(unauth.collection(`users/${ALICE_UID}/projects`).get());
});

test("Owner can create, update, and favorite models on UserProfile", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  await assertSucceeds(
    alice.doc(`users/${ALICE_UID}`).set({
      userId: ALICE_UID,
      displayName: "Alice Dev",
      email: "alice@example.com",
      defaultModelId: "openrouter/free",
      fallbackEnabled: true,
      themeMode: "OBSIDIAN",
      favoriteModelIds: ["openrouter/free"],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update preserves createdAt
  await assertSucceeds(
    alice.doc(`users/${ALICE_UID}`).update({
      favoriteModelIds: ["openrouter/free", "meta-llama/Llama-3.3-70B-Instruct"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field / API key injection in cloud profile
  await assertFails(
    alice.doc(`users/${ALICE_UID}`).update({
      openRouterApiKey: "sk-secret",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    alice.doc(`users/${ALICE_UID}`).update({
      displayName: "Future",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Cross-user isolation blocks Bob from reading or modifying Alice data", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    alice.doc(`users/${ALICE_UID}/conversations/conv_1`).set({
      userId: ALICE_UID,
      title: "Private chat",
      modelIds: ["openrouter/free"],
      mode: "SINGLE",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertFails(bob.doc(`users/${ALICE_UID}/conversations/conv_1`).get());
  await assertFails(bob.collection(`users/${ALICE_UID}/conversations`).get());
  await assertFails(
    bob.doc(`users/${ALICE_UID}/conversations/conv_1`).update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Conversations, messages, projects, and files honor Kotlin payloads and bounds", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  // Conversation create + list
  await assertSucceeds(
    alice.collection(`users/${ALICE_UID}/conversations`).doc("conv_1").set({
      userId: ALICE_UID,
      title: "Build dashboard",
      modelIds: ["openrouter/free", "kilo/free-coder"],
      mode: "MULTI",
      temperature: 0.7,
      maxTokens: 2048,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    alice.collection(`users/${ALICE_UID}/conversations`).get()
  );

  // Message create + reject @DocumentId `id` field
  await assertSucceeds(
    alice.collection(`users/${ALICE_UID}/conversations/conv_1/messages`).doc("msg_1").set({
      userId: ALICE_UID,
      role: "user",
      content: "Generate a responsive SaaS card",
      tokenEstimate: 7,
      fallbackUsed: false,
      demoMode: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    alice.collection(`users/${ALICE_UID}/conversations/conv_1/messages`).doc("msg_2").set({
      id: "msg_2",
      userId: ALICE_UID,
      role: "user",
      content: "Should fail",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Project + file CRUD
  await assertSucceeds(
    alice.collection(`users/${ALICE_UID}/projects`).doc("proj_1").set({
      userId: ALICE_UID,
      name: "Pulse Task Board",
      description: "Kanban task app",
      category: "Web Apps",
      techStack: "HTML, CSS, JS",
      entryFile: "index.html",
      fileCount: 1,
      lastOpenedAt: created,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    alice.collection(`users/${ALICE_UID}/projects/proj_1/files`).doc("file_index").set({
      userId: ALICE_UID,
      path: "index.html",
      language: "html",
      content: "<h1>Hello Forge</h1>",
      entryType: "FILE",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    alice.collection(`users/${ALICE_UID}/projects/proj_1/files`).doc("file_index").update({
      content: "<h1>Updated Forge</h1>",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Reject immutable createdAt modification
  await assertFails(
    alice.collection(`users/${ALICE_UID}/projects/proj_1/files`).doc("file_index").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // List on empty subcollection still succeeds
  await assertSucceeds(
    alice.collection(`users/${ALICE_UID}/projects/proj_empty/files`).get()
  );
});
