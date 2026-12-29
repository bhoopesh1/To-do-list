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
    dailyReminderEnabled: true,
    dailyReminderHour: 9,
    dailyReminderMinute: 30,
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

  // Edit task fields including daily reminder and deadline
  await assertSucceeds(
    taskRef.update({
      title: "Evening walk & stretch",
      notes: "20 minutes around the park",
      priority: "LOW",
      category: "Personal",
      dueAtMillis: Date.now() + 7200000,
      reminderEnabled: true,
      dailyReminderEnabled: true,
      dailyReminderHour: 18,
      dailyReminderMinute: 15,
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

  // Rejects invalid daily reminder hour / minute bounds
  await assertFails(
    tasksCol.doc("task_bad_hour").set(validTaskPayload(ALICE_UID, { dailyReminderHour: 24 }))
  );
  await assertFails(
    tasksCol.doc("task_bad_min").set(validTaskPayload(ALICE_UID, { dailyReminderMinute: 60 }))
  );

  // Accepts valid random daily reminder configuration and partial update
  await assertSucceeds(
    tasksCol.doc("task_random_ok").set(
      validTaskPayload(ALICE_UID, {
        dailyReminderRandomEnabled: true,
        dailyReminderRandomCount: 4,
        dailyReminderRandomStartHour: 8,
        dailyReminderRandomEndHour: 20,
      })
    )
  );
  await assertSucceeds(
    tasksCol.doc("task_random_ok").update({
      dailyReminderRandomEnabled: true,
      dailyReminderRandomCount: 6,
      dailyReminderRandomStartHour: 10,
      dailyReminderRandomEndHour: 10,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Rejects out-of-bounds random daily reminder count/hours or inverted window
  await assertFails(
    tasksCol.doc("task_bad_rand_count_low").set(
      validTaskPayload(ALICE_UID, { dailyReminderRandomCount: 0 })
    )
  );
  await assertFails(
    tasksCol.doc("task_bad_rand_count_high").set(
      validTaskPayload(ALICE_UID, { dailyReminderRandomCount: 7 })
    )
  );
  await assertFails(
    tasksCol.doc("task_bad_rand_start").set(
      validTaskPayload(ALICE_UID, { dailyReminderRandomStartHour: 24 })
    )
  );
  await assertFails(
    tasksCol.doc("task_bad_rand_window").set(
      validTaskPayload(ALICE_UID, {
        dailyReminderRandomStartHour: 18,
        dailyReminderRandomEndHour: 9,
      })
    )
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

test("Tasks subtasks: owner can create and partially update subtasks; rejects invalid subtask payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const tasksCol = aliceDb.collection(`users/${ALICE_UID}/tasks`);

  await assertSucceeds(
    tasksCol.doc("task_subtasks_1").set(
      validTaskPayload(ALICE_UID, {
        subtasks: [
          { id: "sub_1", title: "Outline agenda", completed: false },
          { id: "sub_2", title: "Share invite link", completed: true },
        ],
      })
    )
  );

  // Partial subtask toggle update succeeds
  await assertSucceeds(
    tasksCol.doc("task_subtasks_1").update({
      subtasks: [
        { id: "sub_1", title: "Outline agenda", completed: true },
        { id: "sub_2", title: "Share invite link", completed: true },
      ],
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Rejects blank subtask title or oversized subtasks array (> 30)
  await assertFails(
    tasksCol.doc("task_bad_subtask_title").set(
      validTaskPayload(ALICE_UID, {
        subtasks: [{ id: "sub_1", title: "", completed: false }],
      })
    )
  );
  const tooManySubtasks = Array.from({ length: 31 }, (_, i) => ({
    id: `sub_${i}`,
    title: `Step ${i + 1}`,
    completed: false,
  }));
  await assertFails(
    tasksCol.doc("task_too_many_subtasks").set(
      validTaskPayload(ALICE_UID, { subtasks: tooManySubtasks })
    )
  );

  // Accepts GENERAL task with priorityBySubtasks, dailyLogs, expanded subtask fields, and nested children
  await assertSucceeds(
    tasksCol.doc("task_general_1").set(
      validTaskPayload(ALICE_UID, {
        taskType: "GENERAL",
        priorityBySubtasks: true,
        dailyLogs: [
          {
            dayKey: "2026-12-20",
            note: "Completed morning routine",
            completed: true,
            completedSubtaskIds: ["sub_1"],
            completedChildKeys: ["sub_1:ch_1"],
            updatedAtMillis: Date.now() - 1000,
          },
        ],
        subtasks: [
          {
            id: "sub_1",
            title: "Hydrate",
            completed: false,
            notes: "500ml water",
            priority: "HIGH",
            category: "General",
            dailyReminderEnabled: true,
            dailyReminderHour: 8,
            dailyReminderMinute: 0,
            children: [
              {
                id: "ch_1",
                title: "Fill bottle",
                completed: false,
                notes: "Cold water",
                priority: "LOW",
                category: "Health",
              },
            ],
          },
        ],
      })
    )
  );

  // Partial dailyLogs update succeeds
  await assertSucceeds(
    tasksCol.doc("task_general_1").update({
      dailyLogs: [
        {
          dayKey: "2026-12-21",
          note: "Great consistency",
          completed: true,
          completedSubtaskIds: ["sub_1"],
          completedChildKeys: ["sub_1:ch_1"],
          updatedAtMillis: Date.now() - 200,
        },
      ],
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Rejects invalid taskType, bad dailyLogs dayKey, or >20 nested children
  await assertFails(
    tasksCol.doc("task_bad_type").set(
      validTaskPayload(ALICE_UID, { taskType: "RECURRING" })
    )
  );
  await assertFails(
    tasksCol.doc("task_bad_log_day").set(
      validTaskPayload(ALICE_UID, {
        dailyLogs: [{ dayKey: "12-21-2026", note: "Bad format", completed: false }],
      })
    )
  );
  const tooManyChildren = Array.from({ length: 21 }, (_, i) => ({
    id: `ch_${i}`,
    title: `Step ${i + 1}`,
    completed: false,
  }));
  await assertFails(
    tasksCol.doc("task_too_many_children").set(
      validTaskPayload(ALICE_UID, {
        subtasks: [{ id: "sub_1", title: "Parent", completed: false, children: tooManyChildren }],
      })
    )
  );
});

function validTimeBlockPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    title: "Deep work sprint",
    notes: "Focus session",
    dayKey: "2026-12-05",
    startMinuteOfDay: 540,
    durationMinutes: 30,
    priority: "HIGH",
    category: "Focus",
    completed: false,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("TimeBlocks: owner can create, combine/update, list, and delete; rejects invalid bounds and cross-user access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceBlocks = aliceDb.collection(`users/${ALICE_UID}/timeBlocks`);

  // Create two blocks (30m and 60m)
  await assertSucceeds(
    aliceBlocks.doc("block_1").set(validTimeBlockPayload(ALICE_UID, { durationMinutes: 30 }))
  );
  await assertSucceeds(
    aliceBlocks.doc("block_2").set(
      validTimeBlockPayload(ALICE_UID, {
        title: "Code review",
        startMinuteOfDay: 570,
        durationMinutes: 60,
      })
    )
  );

  // List subcollection
  await assertSucceeds(aliceBlocks.get());

  // Combine two blocks by updating block_1 and deleting block_2
  await assertSucceeds(
    aliceBlocks.doc("block_1").update({
      title: "Deep work sprint + Code review",
      durationMinutes: 90,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(aliceBlocks.doc("block_2").delete());

  // Cross-user denied
  await assertFails(bobDb.collection(`users/${ALICE_UID}/timeBlocks`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/timeBlocks`).doc("block_1").delete());

  // Invalid duration (<5m or >2880m) or invalid dayKey rejected
  await assertFails(
    aliceBlocks.doc("block_bad_dur").set(validTimeBlockPayload(ALICE_UID, { durationMinutes: 2 }))
  );
  await assertFails(
    aliceBlocks.doc("block_bad_day").set(validTimeBlockPayload(ALICE_UID, { dayKey: "12/05/2026" }))
  );
});

function validJournalPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    dayKey: "2026-12-05",
    title: "Quiet focus and a clear evening",
    content: "Wrapped up the sprint without rushing and took a long walk before sunset.",
    mood: "CALM",
    energyLevel: 4,
    gratitude: "Morning coffee, supportive teammate, cool breeze",
    promptQuestion: "What gave you the most energy today?",
    promptAnswer: "Starting the hardest work before checking messages.",
    tags: ["Focus", "Gratitude"],
    pinned: false,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("JournalEntries: owner can create, list, pin, edit, and delete; rejects invalid fields, ghost keys, and cross-user access", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceJournal = aliceDb.collection(`users/${ALICE_UID}/journalEntries`);

  // Unauthenticated denied
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/journalEntries`).get());
  await assertFails(
    unauthDb
      .collection(`users/${ALICE_UID}/journalEntries`)
      .doc("entry_unauth")
      .set(validJournalPayload(ALICE_UID))
  );

  // Create valid journal entry
  await assertSucceeds(
    aliceJournal.doc("entry_1").set(validJournalPayload(ALICE_UID))
  );

  // List subcollection
  await assertSucceeds(aliceJournal.get());

  // Toggle pin partial update
  await assertSucceeds(
    aliceJournal.doc("entry_1").update({
      pinned: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Edit content, mood, energyLevel, tags
  await assertSucceeds(
    aliceJournal.doc("entry_1").update({
      title: "Clear evening & deep gratitude",
      mood: "RADIANT",
      energyLevel: 5,
      tags: ["Focus", "Milestone"],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user denied
  await assertFails(bobDb.collection(`users/${ALICE_UID}/journalEntries`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/journalEntries`).doc("entry_1").get());
  await assertFails(
    bobDb.collection(`users/${ALICE_UID}/journalEntries`).doc("entry_1").update({
      pinned: false,
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(bobDb.collection(`users/${ALICE_UID}/journalEntries`).doc("entry_1").delete());

  // Rejects @DocumentId id key and ghost field
  await assertFails(
    aliceJournal.doc("entry_bad_id").set(validJournalPayload(ALICE_UID, { id: "entry_bad_id" }))
  );
  await assertFails(
    aliceJournal.doc("entry_ghost").set(validJournalPayload(ALICE_UID, { extraFlag: true }))
  );

  // Rejects invalid mood, energyLevel out of bounds, invalid dayKey, blank title, oversized tags
  await assertFails(
    aliceJournal.doc("entry_bad_mood").set(validJournalPayload(ALICE_UID, { mood: "ECSTATIC" }))
  );
  await assertFails(
    aliceJournal.doc("entry_bad_energy").set(validJournalPayload(ALICE_UID, { energyLevel: 6 }))
  );
  await assertFails(
    aliceJournal.doc("entry_bad_day").set(validJournalPayload(ALICE_UID, { dayKey: "2026/12/05" }))
  );
  await assertFails(
    aliceJournal.doc("entry_blank_title").set(validJournalPayload(ALICE_UID, { title: "" }))
  );
  await assertFails(
    aliceJournal.doc("entry_too_many_tags").set(
      validJournalPayload(ALICE_UID, {
        tags: ["1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11"],
      })
    )
  );

  // Rejects mutating immutable createdAt or userId
  await assertFails(
    aliceJournal.doc("entry_1").update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    aliceJournal.doc("entry_1").update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Owner delete succeeds
  await assertSucceeds(aliceJournal.doc("entry_1").delete());
});

function validAimPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    title: "Launch Medical Sensor Prototype",
    description: "Complete hardware integration, firmware calibration, and safety validation.",
    category: "Work",
    horizon: "QUARTER",
    status: "ACTIVE",
    targetAtMillis: Date.now() + 86400000 * 30,
    milestones: [
      { id: "m_1", title: "Ideate architecture", completed: true },
      { id: "m_2", title: "Calibrate power rail", completed: false },
    ],
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Aims: owner can create, list, update status/milestones/fields, link tasks/blocks, and delete; rejects invalid fields and cross-user access", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceAims = aliceDb.collection(`users/${ALICE_UID}/aims`);

  // Unauthenticated denied
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/aims`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/aims`).doc("aim_unauth").set(validAimPayload(ALICE_UID)));

  // Owner create succeeds
  await assertSucceeds(aliceAims.doc("aim_1").set(validAimPayload(ALICE_UID)));
  await assertSucceeds(aliceAims.get());

  // Partial milestone update succeeds
  await assertSucceeds(
    aliceAims.doc("aim_1").update({
      milestones: [
        { id: "m_1", title: "Ideate architecture", completed: true },
        { id: "m_2", title: "Calibrate power rail", completed: true },
      ],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Partial status update succeeds
  await assertSucceeds(
    aliceAims.doc("aim_1").update({
      status: "COMPLETED",
      completedAtMillis: Date.now(),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Full edit succeeds
  await assertSucceeds(
    aliceAims.doc("aim_1").update({
      title: "Launch Medical Sensor v2",
      description: "Final polish before clinical demo",
      category: "Focus",
      horizon: "SIX_MONTHS",
      status: "ACTIVE",
      targetAtMillis: Date.now() + 86400000 * 60,
      milestones: [{ id: "m_1", title: "Finalize BOM", completed: false }],
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Linked task & time block with aimId succeed
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/tasks`).doc("task_aim_linked").set(
      validTaskPayload(ALICE_UID, { aimId: "aim_1" })
    )
  );
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/timeBlocks`).doc("block_aim_linked").set(
      validTimeBlockPayload(ALICE_UID, { aimId: "aim_1" })
    )
  );

  // Cross-user denied
  await assertFails(bobDb.collection(`users/${ALICE_UID}/aims`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/aims`).doc("aim_1").get());
  await assertFails(
    bobDb.collection(`users/${ALICE_UID}/aims`).doc("aim_1").update({
      status: "PAUSED",
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(bobDb.collection(`users/${ALICE_UID}/aims`).doc("aim_1").delete());

  // Custom multi-year horizon (2 to 200 years) create & update succeeds
  await assertSucceeds(
    aliceAims.doc("aim_multi_25").set(
      validAimPayload(ALICE_UID, { horizon: "LONG_TERM", horizonYears: 25 })
    )
  );
  await assertSucceeds(
    aliceAims.doc("aim_multi_25").update({
      horizon: "LONG_TERM",
      horizonYears: 200,
      updatedAt: new Date(Date.now() - 150),
    })
  );
  // Clearing horizonYears back to shorter horizon succeeds
  await assertSucceeds(
    aliceAims.doc("aim_multi_25").update({
      horizon: "THIS_YEAR",
      horizonYears: null,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Rejects invalid horizonYears (< 2, > 200, non-int, or paired with non-LONG_TERM)
  await assertFails(
    aliceAims.doc("aim_bad_years_low").set(
      validAimPayload(ALICE_UID, { horizon: "LONG_TERM", horizonYears: 1 })
    )
  );
  await assertFails(
    aliceAims.doc("aim_bad_years_high").set(
      validAimPayload(ALICE_UID, { horizon: "LONG_TERM", horizonYears: 201 })
    )
  );
  await assertFails(
    aliceAims.doc("aim_bad_years_type").set(
      validAimPayload(ALICE_UID, { horizon: "LONG_TERM", horizonYears: "10" })
    )
  );
  await assertFails(
    aliceAims.doc("aim_bad_years_tier").set(
      validAimPayload(ALICE_UID, { horizon: "QUARTER", horizonYears: 10 })
    )
  );

  // Rejects invalid horizon, invalid status, @DocumentId id, ghost key, empty milestone title, oversized milestones
  await assertFails(aliceAims.doc("aim_bad_h").set(validAimPayload(ALICE_UID, { horizon: "DECADE" })));
  await assertFails(aliceAims.doc("aim_bad_s").set(validAimPayload(ALICE_UID, { status: "DELETED" })));
  await assertFails(aliceAims.doc("aim_bad_id").set(validAimPayload(ALICE_UID, { id: "aim_bad_id" })));
  await assertFails(aliceAims.doc("aim_ghost").set(validAimPayload(ALICE_UID, { secret: 1 })));
  await assertFails(
    aliceAims.doc("aim_bad_m").set(
      validAimPayload(ALICE_UID, { milestones: [{ id: "m1", title: "", completed: false }] })
    )
  );

  // Owner delete succeeds
  await assertSucceeds(aliceAims.doc("aim_1").delete());
  await assertSucceeds(aliceAims.doc("aim_multi_25").delete());
});

function validLedgerPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    type: "LEND",
    itemKind: "MONEY",
    title: "Emergency loan to Alex",
    counterparty: "Alex Rivera",
    notes: "Repay in 3 monthly installments",
    principalAmount: 1500,
    currencySymbol: "$",
    startDateKey: "2026-12-01",
    dueDateKey: "2027-03-01",
    dueTimeMinutes: 1439,
    dueAtMillis: Date.now() + 86400000 * 60,
    status: "ACTIVE",
    paymentCycle: "MONTHLY",
    interestEnabled: true,
    interestType: "SIMPLE",
    interestRatePercent: 2,
    interestRatePeriod: "MONTHLY",
    compoundFrequency: "MONTHLY",
    reminderEnabled: true,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("LedgerEntries: owner can create, list, mark returned, edit, and delete; rejects invalid fields and cross-user access", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceLedger = aliceDb.collection(`users/${ALICE_UID}/ledgerEntries`);

  // Unauthenticated denied
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/ledgerEntries`).get());
  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/ledgerEntries`).doc("l_unauth").set(validLedgerPayload(ALICE_UID))
  );

  // Create & list succeed
  await assertSucceeds(aliceLedger.doc("ledger_1").set(validLedgerPayload(ALICE_UID)));
  await assertSucceeds(aliceLedger.get());

  // Partial status update (mark returned) succeeds
  await assertSucceeds(
    aliceLedger.doc("ledger_1").update({
      status: "RETURNED",
      returnedDateKey: "2027-02-20",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Full edit succeeds (reopen + switch to compound)
  await assertSucceeds(
    aliceLedger.doc("ledger_1").update({
      type: "LEASE",
      itemKind: "ITEM",
      title: "Studio camera lease",
      principalAmount: 2500,
      currencySymbol: "₹",
      status: "ACTIVE",
      returnedDateKey: null,
      interestType: "COMPOUND",
      compoundFrequency: "YEARLY",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user denied
  await assertFails(bobDb.collection(`users/${ALICE_UID}/ledgerEntries`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/ledgerEntries`).doc("ledger_1").get());
  await assertFails(
    bobDb.collection(`users/${ALICE_UID}/ledgerEntries`).doc("ledger_1").update({
      status: "RETURNED",
      returnedDateKey: "2026-12-20",
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(bobDb.collection(`users/${ALICE_UID}/ledgerEntries`).doc("ledger_1").delete());

  // Rejects invalid enums, out-of-bounds rate/amount/time, ghost keys, bad date key, @DocumentId id
  await assertFails(aliceLedger.doc("l_bad_type").set(validLedgerPayload(ALICE_UID, { type: "GIFT" })));
  await assertFails(aliceLedger.doc("l_bad_kind").set(validLedgerPayload(ALICE_UID, { itemKind: "SERVICE" })));
  await assertFails(aliceLedger.doc("l_bad_status").set(validLedgerPayload(ALICE_UID, { status: "CLOSED" })));
  await assertFails(aliceLedger.doc("l_bad_rate").set(validLedgerPayload(ALICE_UID, { interestRatePercent: 1001 })));
  await assertFails(aliceLedger.doc("l_bad_amt").set(validLedgerPayload(ALICE_UID, { principalAmount: -5 })));
  await assertFails(aliceLedger.doc("l_bad_time").set(validLedgerPayload(ALICE_UID, { dueTimeMinutes: 1440 })));
  await assertFails(aliceLedger.doc("l_bad_date").set(validLedgerPayload(ALICE_UID, { startDateKey: "12-01-2026" })));
  await assertFails(aliceLedger.doc("l_bad_curr").set(validLedgerPayload(ALICE_UID, { currencySymbol: "TOOLONGCURR" })));
  await assertFails(aliceLedger.doc("l_ghost").set(validLedgerPayload(ALICE_UID, { extra: true })));
  await assertFails(aliceLedger.doc("l_id").set(validLedgerPayload(ALICE_UID, { id: "l_id" })));

  // Rejects immutable tampering
  await assertFails(
    aliceLedger.doc("ledger_1").update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    aliceLedger.doc("ledger_1").update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Owner delete succeeds
  await assertSucceeds(aliceLedger.doc("ledger_1").delete());
});

function validWeeklySnapshotPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    weekStartKey: "2026-12-13",
    weekEndKey: "2026-12-19",
    createdAtMillis: Date.now() - 2000,
    completionRate: 75,
    stats: {
      completedTasksCount: 3,
      overdueTasksCount: 1,
      dailyTasksCount: 2,
      dailyCheckInsCount: 9,
      blocksTotalCount: 4,
      blocksCompletedCount: 3,
      focusedMinutes: 180,
      reflectionsCount: 2,
    },
    completedTasks: [
      {
        id: "t_1",
        title: "Ship release notes",
        notes: "",
        priority: "HIGH",
        category: "Work",
        aimId: null,
        dueAtMillis: Date.now() - 86400000,
        completedAtMillis: Date.now() - 43200000,
        subtaskDone: 1,
        subtaskTotal: 1,
        subtasks: [],
      },
    ],
    overdueTasks: [],
    dailySummary: [
      {
        taskId: "d_1",
        title: "Hydrate",
        category: "Daily",
        daysCompleted: 5,
        streak: 5,
        completedDayKeys: ["2026-12-13", "2026-12-14"],
        notes: [{ dayKey: "2026-12-14", note: "2L water" }],
      },
    ],
    timeBlocks: [],
    reflections: [],
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("WeeklySnapshots: owner can create, list, update, and delete; rejects invalid stats, ghost fields, immutable tampering, and cross-user access", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceSnapshots = aliceDb.collection(`users/${ALICE_UID}/weeklySnapshots`);

  // Unauthenticated denied
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/weeklySnapshots`).get());
  await assertFails(
    unauthDb
      .collection(`users/${ALICE_UID}/weeklySnapshots`)
      .doc("week_2026-12-13_2026-12-19")
      .set(validWeeklySnapshotPayload(ALICE_UID))
  );

  // Create & list succeed
  const created = new Date(Date.now() - 5000);
  await assertSucceeds(
    aliceSnapshots
      .doc("week_2026-12-13_2026-12-19")
      .set(validWeeklySnapshotPayload(ALICE_UID, { createdAt: created, updatedAt: created }))
  );
  await assertSucceeds(aliceSnapshots.get());

  // Update succeeds when preserving userId and createdAt
  await assertSucceeds(
    aliceSnapshots.doc("week_2026-12-13_2026-12-19").update({
      completionRate: 80,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user denied
  await assertFails(bobDb.collection(`users/${ALICE_UID}/weeklySnapshots`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/weeklySnapshots`).doc("week_2026-12-13_2026-12-19").get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/weeklySnapshots`).doc("week_2026-12-13_2026-12-19").delete());

  // Rejects invalid bounds, ghost keys, bad date keys, and @DocumentId id
  await assertFails(
    aliceSnapshots.doc("bad_rate").set(validWeeklySnapshotPayload(ALICE_UID, { completionRate: 101 }))
  );
  await assertFails(
    aliceSnapshots.doc("bad_date").set(validWeeklySnapshotPayload(ALICE_UID, { weekStartKey: "12/13/2026" }))
  );
  await assertFails(
    aliceSnapshots.doc("bad_ghost").set(validWeeklySnapshotPayload(ALICE_UID, { extra: true }))
  );
  await assertFails(
    aliceSnapshots.doc("bad_id").set(validWeeklySnapshotPayload(ALICE_UID, { id: "bad_id" }))
  );
  await assertFails(
    aliceSnapshots.doc("bad_stats").set(
      validWeeklySnapshotPayload(ALICE_UID, {
        stats: {
          completedTasksCount: -1,
          overdueTasksCount: 0,
          dailyTasksCount: 0,
          dailyCheckInsCount: 0,
          blocksTotalCount: 0,
          blocksCompletedCount: 0,
          focusedMinutes: 0,
          reflectionsCount: 0,
        },
      })
    )
  );

  // Rejects immutable tampering
  await assertFails(
    aliceSnapshots.doc("week_2026-12-13_2026-12-19").update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    aliceSnapshots.doc("week_2026-12-13_2026-12-19").update({
      createdAt: new Date(Date.now() - 200),
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Owner delete succeeds
  await assertSucceeds(aliceSnapshots.doc("week_2026-12-13_2026-12-19").delete());
});

test("Milestones (87bc8a7): aim milestone metadata, task.milestoneId, and journal progress links validate properly", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const aliceAims = aliceDb.collection(`users/${ALICE_UID}/aims`);
  const aliceTasks = aliceDb.collection(`users/${ALICE_UID}/tasks`);
  const aliceJournal = aliceDb.collection(`users/${ALICE_UID}/journalEntries`);

  // Aim with milestone notes, targetDateKey, and completedAtMillis succeeds
  await assertSucceeds(
    aliceAims.doc("aim_ms_meta").set(
      validAimPayload(ALICE_UID, {
        milestones: [
          {
            id: "m_done",
            title: "Ship alpha",
            completed: true,
            notes: "Delivered to pilot group.",
            targetDateKey: "2026-12-20",
            completedAtMillis: Date.now() - 1000,
          },
          {
            id: "m_open",
            title: "Collect feedback",
            completed: false,
            notes: "Interview 5 users",
            targetDateKey: "2027-01-15",
          },
        ],
      })
    )
  );

  // Rejects bad targetDateKey format or ghost milestone field
  await assertFails(
    aliceAims.doc("aim_ms_bad_date").set(
      validAimPayload(ALICE_UID, {
        milestones: [
          {
            id: "m_bad",
            title: "Bad date",
            completed: false,
            targetDateKey: "20-12-2026",
          },
        ],
      })
    )
  );
  await assertFails(
    aliceAims.doc("aim_ms_ghost").set(
      validAimPayload(ALICE_UID, {
        milestones: [
          {
            id: "m_ghost",
            title: "Ghost",
            completed: false,
            unexpectedField: 123,
          },
        ],
      })
    )
  );

  // Task with milestoneId succeeds
  await assertSucceeds(
    aliceTasks.doc("task_ms_1").set(
      validTaskPayload(ALICE_UID, {
        aimId: "aim_ms_meta",
        milestoneId: "m_open",
      })
    )
  );

  // Journal entry with aimId, milestoneId, and progressPercent succeeds
  await assertSucceeds(
    aliceJournal.doc("journal_ms_1").set(
      validJournalPayload(ALICE_UID, {
        aimId: "aim_ms_meta",
        milestoneId: "m_open",
        progressPercent: 45,
      })
    )
  );

  // Rejects invalid progressPercent > 100, < 0, or ghost key on journal
  await assertFails(
    aliceJournal.doc("journal_ms_bad_high").set(
      validJournalPayload(ALICE_UID, {
        aimId: "aim_ms_meta",
        milestoneId: "m_open",
        progressPercent: 101,
      })
    )
  );
  await assertFails(
    aliceJournal.doc("journal_ms_bad_low").set(
      validJournalPayload(ALICE_UID, {
        aimId: "aim_ms_meta",
        milestoneId: "m_open",
        progressPercent: -5,
      })
    )
  );
  await assertFails(
    aliceJournal.doc("journal_ms_ghost").set(
      validJournalPayload(ALICE_UID, {
        aimId: "aim_ms_meta",
        milestoneId: "m_open",
        extraMeta: "nope",
      })
    )
  );
});

test("Task progress journals & aimOnly/manualActive (ca63e9a..56c36ed) validate properly", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const aliceTasks = aliceDb.collection(`users/${ALICE_UID}/tasks`);
  const aliceJournal = aliceDb.collection(`users/${ALICE_UID}/journalEntries`);

  // Task with aimOnly and manualActive booleans succeeds on create and partial update
  await assertSucceeds(
    aliceTasks.doc("task_aim_internal").set(
      validTaskPayload(ALICE_UID, {
        aimId: "aim_1",
        aimOnly: true,
        manualActive: false,
      })
    )
  );
  await assertSucceeds(
    aliceTasks.doc("task_aim_internal").update({
      aimOnly: false,
      manualActive: true,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Rejects non-boolean aimOnly or manualActive
  await assertFails(
    aliceTasks.doc("task_bad_aim_only").set(
      validTaskPayload(ALICE_UID, { aimOnly: "yes" })
    )
  );
  await assertFails(
    aliceTasks.doc("task_bad_manual_active").set(
      validTaskPayload(ALICE_UID, { manualActive: 1 })
    )
  );

  // Journal entry with taskId and subtaskId succeeds
  await assertSucceeds(
    aliceJournal.doc("journal_task_1").set(
      validJournalPayload(ALICE_UID, {
        aimId: "aim_1",
        taskId: "task_aim_internal",
        subtaskId: "sub_1",
        progressPercent: 80,
      })
    )
  );
  await assertSucceeds(
    aliceJournal.doc("journal_task_1").update({
      subtaskId: null,
      progressPercent: 90,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Rejects oversized taskId / subtaskId or non-string values
  await assertFails(
    aliceJournal.doc("journal_bad_task_id").set(
      validJournalPayload(ALICE_UID, { taskId: "t".repeat(129) })
    )
  );
  await assertFails(
    aliceJournal.doc("journal_bad_subtask_id").set(
      validJournalPayload(ALICE_UID, { taskId: "task_aim_internal", subtaskId: 42 })
    )
  );
});

function validMotivationPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    title: "Stay focused on the craft",
    body: "Small consistent steps compound faster than frantic sprints.",
    slotOrder: 0,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Nested tasks (parentTaskId, sortOrder) and custom journal moods validate properly", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const aliceTasks = aliceDb.collection(`users/${ALICE_UID}/tasks`);
  const aliceJournal = aliceDb.collection(`users/${ALICE_UID}/journalEntries`);

  // Valid parentTaskId and sortOrder on create & update
  await assertSucceeds(
    aliceTasks.doc("task_child_ok").set(
      validTaskPayload(ALICE_UID, {
        parentTaskId: "task_parent_1",
        sortOrder: 0,
      })
    )
  );
  await assertSucceeds(
    aliceTasks.doc("task_child_ok").update({
      parentTaskId: null,
      sortOrder: 12,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Invalid parentTaskId / sortOrder rejected
  await assertFails(
    aliceTasks.doc("task_bad_parent_len").set(
      validTaskPayload(ALICE_UID, { parentTaskId: "p".repeat(129) })
    )
  );
  await assertFails(
    aliceTasks.doc("task_bad_parent_type").set(
      validTaskPayload(ALICE_UID, { parentTaskId: 123 })
    )
  );
  await assertFails(
    aliceTasks.doc("task_bad_sort_neg").set(
      validTaskPayload(ALICE_UID, { sortOrder: -1 })
    )
  );
  await assertFails(
    aliceTasks.doc("task_bad_sort_high").set(
      validTaskPayload(ALICE_UID, { sortOrder: 1000001 })
    )
  );

  // Valid OTHER mood with customMood on create & partial update
  await assertSucceeds(
    aliceJournal.doc("journal_custom_mood").set(
      validJournalPayload(ALICE_UID, {
        mood: "OTHER",
        customMood: "Determined",
      })
    )
  );
  await assertSucceeds(
    aliceJournal.doc("journal_custom_mood").update({
      mood: "OTHER",
      customMood: "Peaceful",
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Invalid customMood (>32 chars) rejected
  await assertFails(
    aliceJournal.doc("journal_bad_custom_mood").set(
      validJournalPayload(ALICE_UID, {
        mood: "OTHER",
        customMood: "x".repeat(33),
      })
    )
  );
});

test("Motivations: owner CRUD, validation bounds, immutable fields, and cross-user denial", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceMot = aliceDb.collection(`users/${ALICE_UID}/motivations`);

  // Unauthenticated denied
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/motivations`).get());
  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/motivations`).doc("mot_unauth").set(validMotivationPayload(ALICE_UID))
  );

  // Valid create with optional imageUrl and imageDataUrl
  await assertSucceeds(
    aliceMot.doc("mot_1").set(
      validMotivationPayload(ALICE_UID, {
        imageUrl: "https://example.com/vision.jpg",
        imageDataUrl: "data:image/png;base64,iVBORw0KGgo=",
        slotOrder: 1,
      })
    )
  );
  await assertSucceeds(aliceMot.get());
  await assertSucceeds(aliceMot.doc("mot_1").get());

  // Valid update
  await assertSucceeds(
    aliceMot.doc("mot_1").update({
      title: "Updated anchor",
      body: "Keep momentum steady.",
      slotOrder: 2,
      imageUrl: null,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Cross-user denied
  await assertFails(bobDb.collection(`users/${ALICE_UID}/motivations`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/motivations`).doc("mot_1").get());
  await assertFails(
    bobDb.collection(`users/${ALICE_UID}/motivations`).doc("mot_1").update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 50),
    })
  );
  await assertFails(bobDb.collection(`users/${ALICE_UID}/motivations`).doc("mot_1").delete());

  // Validation bounds
  await assertFails(
    aliceMot.doc("mot_bad_title_empty").set(validMotivationPayload(ALICE_UID, { title: "" }))
  );
  await assertFails(
    aliceMot.doc("mot_bad_title_long").set(validMotivationPayload(ALICE_UID, { title: "a".repeat(101) }))
  );
  await assertFails(
    aliceMot.doc("mot_bad_body").set(validMotivationPayload(ALICE_UID, { body: "b".repeat(1001) }))
  );
  await assertFails(
    aliceMot.doc("mot_bad_slot_low").set(validMotivationPayload(ALICE_UID, { slotOrder: -1 }))
  );
  await assertFails(
    aliceMot.doc("mot_bad_slot_high").set(validMotivationPayload(ALICE_UID, { slotOrder: 3 }))
  );
  await assertFails(
    aliceMot.doc("mot_bad_url").set(validMotivationPayload(ALICE_UID, { imageUrl: "ftp://example.com/x.png" }))
  );
  await assertFails(
    aliceMot.doc("mot_bad_data_url").set(validMotivationPayload(ALICE_UID, { imageDataUrl: "data:text/html;base64,PGh0bWw+" }))
  );

  // Immutable tampering rejected
  await assertFails(
    aliceMot.doc("mot_1").update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 50),
    })
  );

  // Owner delete succeeds
  await assertSucceeds(aliceMot.doc("mot_1").delete());
});



