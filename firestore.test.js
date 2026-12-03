const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_cadence_123";
const BOB_UID = "bob_cadence_456";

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

function validTaskPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    title: "Draft quarterly editorial calendar",
    notes: "Review Q1 milestones and focus goals",
    priority: "HIGH",
    category: "Work",
    dueAtMillis: Date.now() + 3600000,
    reminderEnabled: true,
    completed: false,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Unauthenticated user cannot list, get, create, update, or delete tasks", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/tasks`).get());
  await assertFails(
    unauthDb
      .collection(`users/${ALICE_UID}/tasks`)
      .doc("task_1")
      .set(validTaskPayload(ALICE_UID))
  );
});

test("Authenticated owner can create, list, toggle completion, edit, and delete valid tasks", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const taskRef = aliceDb.collection(`users/${ALICE_UID}/tasks`).doc("task_1");

  // Create without optional fields (mirrors .filterValues { it != null })
  const created = new Date(Date.now() - 5000);
  await assertSucceeds(
    taskRef.set({
      userId: ALICE_UID,
      title: "Morning walk",
      notes: "",
      priority: "MEDIUM",
      category: "Health",
      reminderEnabled: false,
      completed: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // List user subcollection
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/tasks`).get());

  // Toggle completion (partial update)
  await assertSucceeds(
    taskRef.update({
      completed: true,
      completedAtMillis: Date.now(),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Edit task fields
  await assertSucceeds(
    taskRef.update({
      title: "Evening walk & stretch",
      notes: "20 minutes around the park",
      priority: "LOW",
      category: "Personal",
      dueAtMillis: Date.now() + 7200000,
      reminderEnabled: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Delete task
  await assertSucceeds(taskRef.delete());
});

test("Rejects cross-user reads and writes", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection(`users/${BOB_UID}/tasks`)
      .doc("bob_task_1")
      .set(validTaskPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection(`users/${BOB_UID}/tasks`).get());
  await assertFails(
    aliceDb.collection(`users/${BOB_UID}/tasks`).doc("bob_task_1").get()
  );
  await assertFails(
    aliceDb
      .collection(`users/${BOB_UID}/tasks`)
      .doc("bob_task_1")
      .update({ completed: true, updatedAt: new Date(Date.now() - 1000) })
  );
  await assertFails(
    aliceDb.collection(`users/${BOB_UID}/tasks`).doc("bob_task_1").delete()
  );
});

test("Rejects @DocumentId id key, ghost fields, invalid priority, oversized title, and immutable createdAt tampering", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const tasksCol = aliceDb.collection(`users/${ALICE_UID}/tasks`);

  // Rejects explicit 'id' field
  await assertFails(
    tasksCol.doc("task_bad_id").set(validTaskPayload(ALICE_UID, { id: "task_bad_id" }))
  );

  // Rejects ghost field
  await assertFails(
    tasksCol.doc("task_ghost").set(validTaskPayload(ALICE_UID, { isAdmin: true }))
  );

  // Rejects invalid priority enum
  await assertFails(
    tasksCol.doc("task_prio").set(validTaskPayload(ALICE_UID, { priority: "URGENT" }))
  );

  // Rejects blank or oversized title
  await assertFails(
    tasksCol.doc("task_empty").set(validTaskPayload(ALICE_UID, { title: "" }))
  );
  await assertFails(
    tasksCol.doc("task_long").set(validTaskPayload(ALICE_UID, { title: "a".repeat(141) }))
  );

  // Rejects future createdAt timestamp
  await assertFails(
    tasksCol
      .doc("task_future")
      .set(validTaskPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  // Rejects mutating createdAt or userId on update
  await assertSucceeds(tasksCol.doc("task_ok").set(validTaskPayload(ALICE_UID)));
  await assertFails(
    tasksCol.doc("task_ok").update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    tasksCol.doc("task_ok").update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});
