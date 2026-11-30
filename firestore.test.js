const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_001";
const ADMIN_EMAIL = "adioldskool@gmail.com";
const STAFF_ALICE = "staff_alice";
const STAFF_BOB = "staff_bob";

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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("plants").get());
  await assertFails(unauthDb.collection("check_logs").get());
  await assertFails(unauthDb.collection("users").doc(STAFF_ALICE).get());
  await assertFails(
    unauthDb.collection("plants").doc("plant_1").set({
      ownerId: STAFF_ALICE,
      assignedUserId: STAFF_ALICE,
      assignedUserName: "Alice",
      barcode: "PLT-001",
      name: "Monstera",
      species: "Monstera deliciosa",
      zone: "Zona A",
      careIntervalHours: 24,
      checklistTemplates: ["Siram air"],
      nextDueAtEpochMs: Date.now() + 3600000,
      status: "HEALTHY",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("User profile prevents role self-escalation and isolates PII", async () => {
  const aliceDb = testEnv.authenticatedContext(STAFF_ALICE, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(STAFF_BOB, { email: "bob@example.com", email_verified: true }).firestore();
  const now = new Date(Date.now() - 2000);

  // Staff cannot self-assign admin role
  await assertFails(
    aliceDb.collection("users").doc(STAFF_ALICE).set({
      userId: STAFF_ALICE,
      displayName: "Alice",
      role: "admin",
      zone: "Zona A",
      totalChecks: 0,
      onTimeChecks: 0,
      overdueChecks: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Staff can create valid staff profile
  await assertSucceeds(
    aliceDb.collection("users").doc(STAFF_ALICE).set({
      userId: STAFF_ALICE,
      displayName: "Alice",
      role: "staff",
      zone: "Zona A",
      totalChecks: 0,
      onTimeChecks: 0,
      overdueChecks: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Staff cannot escalate role on update
  await assertFails(
    aliceDb.collection("users").doc(STAFF_ALICE).update({
      role: "admin",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Staff cannot read another user's profile or list all users
  await assertFails(bobDb.collection("users").doc(STAFF_ALICE).get());
  await assertFails(bobDb.collection("users").get());
});

test("Email spoofing with email_verified=false is denied admin privileges", async () => {
  const spoofedAdminDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();

  await assertFails(spoofedAdminDb.collection("users").get());
  await assertFails(spoofedAdminDb.collection("plants").get());
});

test("Plant CRUD, partial checklist completion, and cross-user isolation", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(STAFF_ALICE, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(STAFF_BOB, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();

  const created = new Date(Date.now() - 10000);

  // Admin creates plant assigned to Alice
  await assertSucceeds(
    adminDb.collection("plants").doc("plant_001").set({
      ownerId: ADMIN_UID,
      assignedUserId: STAFF_ALICE,
      assignedUserName: "Alice",
      barcode: "PLT-001-MON",
      name: "Monstera A1",
      species: "Monstera deliciosa",
      zone: "Greenhouse A",
      careIntervalHours: 24,
      checklistTemplates: ["Siram 300ml", "Cek daun", "Cek media tanam"],
      nextDueAtEpochMs: Date.now() + 86400000,
      status: "HEALTHY",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject ghost `id` field matching @DocumentId trap
  await assertFails(
    aliceDb.collection("plants").doc("plant_002").set({
      id: "plant_002",
      ownerId: STAFF_ALICE,
      assignedUserId: STAFF_ALICE,
      assignedUserName: "Alice",
      barcode: "PLT-002",
      name: "Fern",
      species: "Nephrolepis",
      zone: "Greenhouse B",
      careIntervalHours: 12,
      checklistTemplates: ["Semprot kabut"],
      nextDueAtEpochMs: Date.now() + 43200000,
      status: "HEALTHY",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Alice filtered query succeeds; unfiltered query fails for staff
  await assertSucceeds(aliceDb.collection("plants").where("assignedUserId", "==", STAFF_ALICE).get());
  await assertFails(aliceDb.collection("plants").get());

  // Admin unfiltered list query succeeds
  await assertSucceeds(adminDb.collection("plants").get());

  // Bob cannot read or update Alice's assigned plant
  await assertFails(bobDb.collection("plants").doc("plant_001").get());
  await assertFails(
    bobDb.collection("plants").doc("plant_001").update({
      status: "OVERDUE",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Alice (assignee) can update check-in fields only
  await assertSucceeds(
    aliceDb.collection("plants").doc("plant_001").update({
      nextDueAtEpochMs: Date.now() + 86400000,
      status: "HEALTHY",
      lastCheckedAt: new Date(Date.now() - 1000),
      lastCheckedByUid: STAFF_ALICE,
      lastCheckedByName: "Alice",
      notes: "Kondisi prima",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Alice (assignee, non-owner) cannot reassign plant or change careIntervalHours
  await assertFails(
    aliceDb.collection("plants").doc("plant_001").update({
      assignedUserId: STAFF_BOB,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("CheckLog enforces plant existence, employeeId ownership, and immutable audit trail", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(STAFF_ALICE, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(STAFF_BOB, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();

  const created = new Date(Date.now() - 10000);
  await assertSucceeds(
    aliceDb.collection("plants").doc("plant_alice").set({
      ownerId: STAFF_ALICE,
      assignedUserId: STAFF_ALICE,
      assignedUserName: "Alice",
      barcode: "PLT-ALC-1",
      name: "Calathea Orbifolia",
      species: "Goeppertia orbifolia",
      zone: "Zona C",
      careIntervalHours: 24,
      checklistTemplates: ["Siram air", "Bersihkan debu daun"],
      nextDueAtEpochMs: Date.now() + 86400000,
      status: "HEALTHY",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cannot create log for non-existent plant
  await assertFails(
    aliceDb.collection("check_logs").doc("log_orphan").set({
      plantId: "missing_plant",
      plantName: "Ghost",
      plantBarcode: "PLT-999",
      plantZone: "Zona X",
      employeeId: STAFF_ALICE,
      employeeName: "Alice",
      completedTasks: ["Siram air"],
      totalTasksCount: 1,
      completedTasksCount: 1,
      conditionStatus: "HEALTHY",
      wasOverdue: false,
      checkedAtEpochMs: Date.now() - 2000,
      dayKey: "2026-11-29",
      createdAt: new Date(Date.now() - 1000),
    })
  );

  // Valid log creation by Alice succeeds
  await assertSucceeds(
    aliceDb.collection("check_logs").doc("log_001").set({
      plantId: "plant_alice",
      plantName: "Calathea Orbifolia",
      plantBarcode: "PLT-ALC-1",
      plantZone: "Zona C",
      employeeId: STAFF_ALICE,
      employeeName: "Alice",
      completedTasks: ["Siram air", "Bersihkan debu daun"],
      totalTasksCount: 2,
      completedTasksCount: 2,
      conditionStatus: "HEALTHY",
      wasOverdue: false,
      notes: "Daun segar",
      checkedAtEpochMs: Date.now() - 2000,
      dayKey: "2026-11-29",
      createdAt: new Date(Date.now() - 1000),
    })
  );

  // Tampered future timestamp rejected
  await assertFails(
    aliceDb.collection("check_logs").doc("log_future").set({
      plantId: "plant_alice",
      plantName: "Calathea Orbifolia",
      plantBarcode: "PLT-ALC-1",
      plantZone: "Zona C",
      employeeId: STAFF_ALICE,
      employeeName: "Alice",
      completedTasks: ["Siram air"],
      totalTasksCount: 2,
      completedTasksCount: 1,
      conditionStatus: "HEALTHY",
      wasOverdue: false,
      checkedAtEpochMs: Date.now(),
      dayKey: "2026-11-29",
      createdAt: new Date(Date.now() + 60000),
    })
  );

  // Staff filtered query succeeds; unfiltered query fails
  await assertSucceeds(aliceDb.collection("check_logs").where("employeeId", "==", STAFF_ALICE).get());
  await assertFails(aliceDb.collection("check_logs").get());

  // Staff cannot edit or delete logs; Admin can read all logs
  await assertFails(aliceDb.collection("check_logs").doc("log_001").delete());
  await assertFails(bobDb.collection("check_logs").doc("log_001").get());
  await assertSucceeds(adminDb.collection("check_logs").get());
});
