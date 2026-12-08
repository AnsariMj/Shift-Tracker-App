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

function validSettingsPayload(uid, now = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    currencySymbol: "£",
    hourlyRate: 12.0,
    overtimeEnabled: false,
    overtimeMode: "PER_SHIFT",
    overtimeThresholdHours: 8.0,
    overtimeMultiplier: 1.5,
    use24HourTime: false,
    themeMode: "SYSTEM",
    displayName: "Alice",
    email: "alice@example.com",
    createdAt: now,
    updatedAt: now,
  };
}

function validJobPayload(uid, jobId = 1, name = "Main Job", now = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    jobId,
    name,
    hourlyRate: 12.0,
    colorHex: 0xFF4F46E5,
    defaultJob: true,
    createdAt: now,
    updatedAt: now,
  };
}

function validShiftPayload(uid, shiftId = 101, jobId = 1, now = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    shiftId,
    dateIso: "2026-12-08",
    startMinutes: 1350, // 10:30 PM
    endMinutes: 30, // 12:30 AM (+1d)
    breakMinutes: 0,
    note: "Overnight",
    jobId,
    jobDocId: `job_${jobId}`,
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated user cannot read or write any user settings, jobs, or shifts", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validSettingsPayload(ALICE_UID)));
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("jobs").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("jobs").doc("job_1").set(validJobPayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("shifts").get()
  );
});

test("User settings: owner can create and partially update; cross-user and ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const userRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(userRef.set(validSettingsPayload(ALICE_UID)));
  await assertSucceeds(userRef.get());

  // Partial update of themeMode & hourlyRate succeeds
  await assertSucceeds(
    userRef.update({
      themeMode: "DARK",
      hourlyRate: 15.5,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Rejects immutable createdAt mutation
  await assertFails(
    userRef.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Rejects future timestamp
  await assertFails(
    userRef.update({
      hourlyRate: 20.0,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Rejects ghost field
  await assertFails(
    userRef.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Rejects cross-user read, list, and write
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      hourlyRate: 999,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Jobs & Shifts: owner CRUD, batch creation, reassignment, and negative checks", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const aliceUser = aliceDb.collection("users").doc(ALICE_UID);
  const job1Ref = aliceUser.collection("jobs").doc("job_1");
  const job2Ref = aliceUser.collection("jobs").doc("job_2");
  const shift1Ref = aliceUser.collection("shifts").doc("shift_101");
  const shift2Ref = aliceUser.collection("shifts").doc("shift_102");

  // Orphaned shift before parent job exists MUST FAIL
  await assertFails(shift1Ref.set(validShiftPayload(ALICE_UID, 101, 1)));

  // Batch create Job 1 + Shift 1 atomically MUST SUCCEED (existsAfter)
  const batch = aliceDb.batch();
  batch.set(job1Ref, validJobPayload(ALICE_UID, 1, "Main Job"));
  batch.set(shift1Ref, validShiftPayload(ALICE_UID, 101, 1));
  await assertSucceeds(batch.commit());

  // Create Job 2 and Shift 2 referencing Job 2
  await assertSucceeds(job2Ref.set(validJobPayload(ALICE_UID, 2, "Freelance")));
  await assertSucceeds(shift2Ref.set(validShiftPayload(ALICE_UID, 102, 2)));

  // List subcollections allowed for owner (and works on empty/non-empty collections)
  await assertSucceeds(aliceUser.collection("jobs").get());
  await assertSucceeds(aliceUser.collection("shifts").get());

  // Partial update of job and shift
  await assertSucceeds(
    job2Ref.update({
      hourlyRate: 25.0,
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertSucceeds(
    shift2Ref.update({
      jobId: 1,
      jobDocId: "job_1",
      note: "Reassigned",
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Rejects @DocumentId `id` injection on create
  await assertFails(
    aliceUser.collection("shifts").doc("shift_999").set({
      ...validShiftPayload(ALICE_UID, 999, 1),
      id: "shift_999",
    })
  );

  // Rejects mismatched jobDocId vs jobId
  await assertFails(
    aliceUser.collection("shifts").doc("shift_998").set({
      ...validShiftPayload(ALICE_UID, 998, 1),
      jobDocId: "job_2",
    })
  );

  // Rejects equal startMinutes and endMinutes
  await assertFails(
    aliceUser.collection("shifts").doc("shift_997").set({
      ...validShiftPayload(ALICE_UID, 997, 1),
      startMinutes: 540,
      endMinutes: 540,
    })
  );

  // Rejects immutable jobId update on Job
  await assertFails(
    job1Ref.update({
      jobId: 99,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Rejects cross-user list/read/write/delete
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("jobs").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("shifts").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("shifts").doc("shift_101").delete()
  );

  // Owner can delete shift and job
  await assertSucceeds(shift2Ref.delete());
  await assertSucceeds(job2Ref.delete());
});
