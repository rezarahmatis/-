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

// --- UNAUTHENTICATED DENIALS ---

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("habits").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("dailyLogs").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("reminders").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("habits").doc("h1").set({
      userId: ALICE_UID,
      title: "مطالعه",
      category: "LEARNING",
      iconKey: "BOOK",
      colorKey: "TURQUOISE",
      targetDaysPerWeek: 7,
      archived: false,
      createdAt: now,
      updatedAt: now,
    })
  );
});

// --- USER SETTINGS ---

test("UserSettings: owner create/update succeeds; bounds, ghost fields, and cross-user fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      hydrationGoalMl: 2200,
      defaultCupMl: 250,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      hydrationGoalMl: 2500,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field on update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      hydrationGoalMl: 2500,
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject out-of-bounds goal
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      hydrationGoalMl: 50000,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read/write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      hydrationGoalMl: 1500,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

// --- HABITS ---

test("Habits: owner create, list, edit, archive, delete succeed; invalid payloads & cross-user fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  // Empty list query succeeds for owner
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("habits").get());

  // Valid create (no @DocumentId `id` field)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("habits").doc("habit_1").set({
      userId: ALICE_UID,
      title: "پیاده‌روی صبحگاهی",
      category: "FITNESS",
      iconKey: "WALK",
      colorKey: "BOTANICAL",
      targetDaysPerWeek: 6,
      archived: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial edit succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("habits").doc("habit_1").update({
      title: "پیاده‌روی ۳۰ دقیقه‌ای",
      targetDaysPerWeek: 7,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Archive toggle succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("habits").doc("habit_1").update({
      archived: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject extra `id` field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("habits").doc("habit_2").set({
      id: "habit_2",
      userId: ALICE_UID,
      title: "مدیتیشن",
      category: "MINDFULNESS",
      iconKey: "MEDITATE",
      colorKey: "PLUM",
      targetDaysPerWeek: 7,
      archived: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("habits").doc("habit_3").set({
      userId: ALICE_UID,
      title: "خواب منظم",
      category: "SLEEP",
      iconKey: "SLEEP",
      colorKey: "COBALT",
      targetDaysPerWeek: 7,
      archived: false,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject invalid enum
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("habits").doc("habit_4").set({
      userId: ALICE_UID,
      title: "Invalid",
      category: "UNKNOWN",
      iconKey: "STAR",
      colorKey: "TURQUOISE",
      targetDaysPerWeek: 5,
      archived: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cross-user access denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("habits").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("habits").doc("habit_1").delete());

  // Owner delete succeeds
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("habits").doc("habit_1").delete());
});

// --- DAILY LOGS ---

test("DailyLogs: owner create, habit check-in, hydration log, and list succeed; invalid dateKey or bounds fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const dateKey = "2026-12-26";

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("dailyLogs").get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("dailyLogs").doc(dateKey).set({
      userId: ALICE_UID,
      dateKey: dateKey,
      completedHabitIds: ["habit_1"],
      hydrationMl: 250,
      hydrationGoalMl: 2000,
      hydrationEntries: [{ amountMl: 250, label: "لیوان آب", timeLabel: "۰۹:۱۵" }],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Habit check-in partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("dailyLogs").doc(dateKey).update({
      completedHabitIds: ["habit_1", "habit_2"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Hydration partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("dailyLogs").doc(dateKey).update({
      hydrationMl: 500,
      hydrationGoalMl: 2000,
      hydrationEntries: [
        { amountMl: 250, label: "لیوان آب", timeLabel: "۰۹:۱۵" },
        { amountMl: 250, label: "لیوان آب", timeLabel: "۱۱:۰۰" },
      ],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Invalid dateKey rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("dailyLogs").doc("not-a-date").set({
      userId: ALICE_UID,
      dateKey: "not-a-date",
      completedHabitIds: [],
      hydrationMl: 0,
      hydrationGoalMl: 2000,
      hydrationEntries: [],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Negative hydration rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("dailyLogs").doc(dateKey).update({
      hydrationMl: -100,
      hydrationGoalMl: 2000,
      hydrationEntries: [],
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Cross-user rejected
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("dailyLogs").doc(dateKey).get());
});

// --- REMINDER SCHEDULES ---

test("Reminders: owner create, toggle, edit, delete succeed; invalid time or cross-user fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("reminders").get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("reminders").doc("rem_1").set({
      userId: ALICE_UID,
      title: "وقت نوشیدن یک لیوان آب خنک!",
      reminderType: "HYDRATION",
      hour: 9,
      minute: 30,
      repeatIntervalHours: 2,
      activeDays: [1, 2, 3, 4, 5, 6, 7],
      enabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Toggle enabled
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("reminders").doc("rem_1").update({
      enabled: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Edit schedule
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("reminders").doc("rem_1").update({
      title: "یادآور عصرگاهی آب",
      reminderType: "HYDRATION",
      hour: 16,
      minute: 0,
      repeatIntervalHours: 3,
      activeDays: [1, 2, 3, 4, 5],
      enabled: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Invalid hour rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("reminders").doc("rem_bad").set({
      userId: ALICE_UID,
      title: "Bad hour",
      reminderType: "HABIT",
      hour: 25,
      minute: 0,
      repeatIntervalHours: 0,
      activeDays: [1],
      enabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cross-user rejected
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("reminders").get());

  // Delete succeeds
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("reminders").doc("rem_1").delete());
});
