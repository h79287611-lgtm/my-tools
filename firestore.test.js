const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_saudi_123";
const BOB_UID = "bob_saudi_456";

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

function validSettings(uid, now = new Date(Date.now() - 5000)) {
  return {
    userId: uid,
    basicSalary: 1050,
    otherAllowance: 350,
    convRate: 74.0,
    otMultiplier: 1.5,
    gosiPercent: 0.0,
    otherDeduction: 0.0,
    bonus: 0.0,
    createdAt: now,
    updatedAt: now,
  };
}

function validAttendance(uid, dateKey = "2026-11-16", now = new Date(Date.now() - 5000)) {
  const [y, m, d] = dateKey.split("-");
  return {
    userId: uid,
    dateKey,
    monthKey: `${y}-${m}`,
    day: parseInt(d, 10),
    status: "present",
    otHours: 2.5,
    note: "Site shift",
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated users cannot read or write settings or attendance", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("profile").doc("settings").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("profile").doc("settings").set(validSettings(ALICE_UID)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("attendance").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("attendance").doc("2026-11-16").set(validAttendance(ALICE_UID)));
});

test("Owner can create, read, and partially update salary settings", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("profile").doc("settings");
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(ref.set(validSettings(ALICE_UID, created)));
  await assertSucceeds(ref.get());
  await assertSucceeds(ref.update({
    basicSalary: 1200,
    otherAllowance: 400,
    updatedAt: new Date(Date.now() - 1000),
  }));

  // Immutable createdAt mutation must fail
  await assertFails(ref.update({
    createdAt: new Date(Date.now() - 500),
    updatedAt: new Date(Date.now() - 500),
  }));

  // Ghost field injection must fail
  await assertFails(ref.update({
    isAdmin: true,
    updatedAt: new Date(Date.now() - 500),
  }));

  // Future timestamp must fail
  await assertFails(ref.update({
    basicSalary: 1500,
    updatedAt: new Date(Date.now() + 60000),
  }));

  // Negative salary must fail
  await assertFails(ref.update({
    basicSalary: -10,
    updatedAt: new Date(Date.now() - 500),
  }));

  // Zero exchange rate must fail
  await assertFails(ref.update({
    convRate: 0,
    updatedAt: new Date(Date.now() - 500),
  }));
});

test("Owner can manage attendance records and list their own subcollection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("attendance");
  const ref = col.doc("2026-11-16");
  const created = new Date(Date.now() - 10000);

  // Empty list query succeeds without undefined property error
  await assertSucceeds(col.get());

  // Valid create
  await assertSucceeds(ref.set(validAttendance(ALICE_UID, "2026-11-16", created)));

  // Valid partial update
  await assertSucceeds(ref.update({
    status: "present",
    otHours: 4.0,
    note: "Extended shift",
    updatedAt: new Date(Date.now() - 1000),
  }));

  // Invalid OT > 24 hours rejected
  await assertFails(ref.update({
    otHours: 25,
    updatedAt: new Date(Date.now() - 500),
  }));

  // Invalid status rejected
  await assertFails(ref.update({
    status: "vacation_invalid",
    updatedAt: new Date(Date.now() - 500),
  }));

  // Mismatched monthKey vs dateKey rejected
  await assertFails(col.doc("2026-12-05").set({
    ...validAttendance(ALICE_UID, "2026-12-05", created),
    monthKey: "2026-11",
  }));

  // Valid filtered query by monthKey
  await assertSucceeds(col.where("monthKey", "==", "2026-11").get());

  // Delete succeeds
  await assertSucceeds(ref.delete());
});

test("Cross-user access to settings and attendance is strictly denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).collection("profile").doc("settings").set(validSettings(BOB_UID));
    await db.collection("users").doc(BOB_UID).collection("attendance").doc("2026-11-16").set(validAttendance(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("profile").doc("settings").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("profile").doc("settings").update({
    basicSalary: 9999,
    updatedAt: new Date(Date.now() - 500),
  }));
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("attendance").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("attendance").doc("2026-11-16").delete());
});
