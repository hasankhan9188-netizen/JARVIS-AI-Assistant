const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_jarvis_1";
const BOB_UID = "bob_jarvis_2";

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

test("Unauthenticated user cannot read or write any Jarvis collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 1000);
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("messages").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("tasks").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("reels").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("tasks")
      .doc("t1")
      .set({
        userId: ALICE_UID,
        title: "Hack",
        category: "TASK",
        priority: "HIGH",
        completed: false,
        createdAt: past,
        updatedAt: past,
      })
  );
});

test("Owner can create, list, and delete messages; updates are forbidden", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);

  const msgRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("messages")
    .doc("msg_1");

  await assertSucceeds(
    msgRef.set({
      userId: ALICE_UID,
      role: "user",
      text: "Namaste Jarvis, aaj ka schedule kya hai?",
      language: "mixed",
      createdAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("messages").get()
  );
  await assertFails(msgRef.update({ text: "Tampered" }));
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("messages")
      .doc("msg_1")
      .get()
  );
  await assertSucceeds(msgRef.delete());
});

test("Tasks enforce schema, bounds, partial updates, and immutability", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);
  const taskRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("tasks")
    .doc("task_1");

  await assertSucceeds(
    taskRef.set({
      userId: ALICE_UID,
      title: "Record Hindi Reel",
      notes: "Focus on lighting and crisp audio",
      category: "REMINDER",
      priority: "HIGH",
      dueTimeText: "Today 7:00 PM",
      dueEpochMs: Date.now() + 3600000,
      completed: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Valid partial update
  await assertSucceeds(
    taskRef.update({
      completed: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    taskRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject shadow/ghost field and @DocumentId `id`
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("tasks")
      .doc("task_2")
      .set({
        id: "task_2",
        userId: ALICE_UID,
        title: "Bad ID payload",
        category: "TASK",
        priority: "LOW",
        completed: false,
        createdAt: past,
        updatedAt: past,
      })
  );

  // Reject tampered future timestamp
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("tasks")
      .doc("task_3")
      .set({
        userId: ALICE_UID,
        title: "Future timestamp",
        category: "TASK",
        priority: "LOW",
        completed: false,
        createdAt: new Date(Date.now() + 120000),
        updatedAt: new Date(Date.now() + 120000),
      })
  );
});

test("Reels enforce 9:16 schema and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 3000);

  const reelRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("reels")
    .doc("reel_1");

  await assertSucceeds(
    reelRef.set({
      userId: ALICE_UID,
      title: "AI Future in India",
      topic: "How AI changes daily life",
      language: "hi",
      style: "STORYTELLING",
      durationSeconds: 45,
      hook: "Kya aap jaante hain 2026 mein AI aapki life kaise badlega?",
      script: "Namaskar dosto! Aaj hum baat karenge future AI ki...",
      voiceoverPrompt: "Calm, confident, cinematic male Hindi narrator tone.",
      videoPrompt: "Vertical 9:16 futuristic neon blue studio shots.",
      caption: "AI is here. Save this reel!",
      hashtags: ["#AIIndia", "#TechHindi", "#ReelsIndia"],
      scenes: ["0-3s: Hook closeup", "3-15s: Futuristic hologram B-roll"],
      aspectRatio: "9:16",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("reels")
      .doc("reel_1")
      .get()
  );

  // Reject wrong aspect ratio
  await assertFails(
    reelRef.update({
      aspectRatio: "16:9",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
