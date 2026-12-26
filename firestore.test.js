const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_owner_1";
const BOB_UID = "bob_other_2";
const ORG_ID = "org_retail_001";
const BRANCH_ID = "branch_main_001";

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function orgPayload(ownerUid = ALICE_UID, now = new Date(Date.now() - 5000)) {
  return {
    ownerUid,
    memberUids: [ownerUid],
    businessName: "FreshMart Retail",
    businessType: "GROCERY",
    currencyCode: "INR",
    taxScheme: "GST",
    gstin: "24ABCDE1234F1Z5",
    phone: "9876543210",
    address: "MG Road, Ahmedabad",
    defaultLanguage: "en",
    syncVersion: 1,
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated user cannot read or write orgs, users, branches, or audit logs", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("orgs").doc(ORG_ID).get());
  await assertFails(db.collection("orgs").doc(ORG_ID).set(orgPayload()));
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("orgs").doc(ORG_ID).collection("audit_logs").doc("log_1").get());
});

test("Owner can create user link, org, branch, and append-only audit log", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("orgs").doc(ORG_ID).set(orgPayload(ALICE_UID, now))
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      orgId: ORG_ID,
      role: "OWNER",
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("orgs").doc(ORG_ID).collection("branches").doc(BRANCH_ID).set({
      orgId: ORG_ID,
      ownerUid: ALICE_UID,
      memberUids: [ALICE_UID],
      branchCode: "BR01",
      name: "Main Store",
      address: "MG Road",
      phone: "9876543210",
      active: true,
      syncVersion: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("orgs").doc(ORG_ID).collection("audit_logs").doc("log_1").set({
      orgId: ORG_ID,
      ownerUid: ALICE_UID,
      memberUids: [ALICE_UID],
      branchId: BRANCH_ID,
      employeeId: "emp_owner",
      employeeName: "Alice",
      action: "BUSINESS_SETUP",
      entityType: "ORGANISATION",
      entityId: ORG_ID,
      details: "Created main branch",
      createdAt: now,
    })
  );

  // Audit logs must be immutable against edits (append-only for updates)
  await assertFails(
    aliceDb.collection("orgs").doc(ORG_ID).collection("audit_logs").doc("log_1").update({
      details: "Tampered",
    })
  );

  // Non-owner cannot delete org, branch, or audit logs
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb.collection("orgs").doc(ORG_ID).collection("audit_logs").doc("log_1").delete()
  );
  await assertFails(
    bobDb.collection("orgs").doc(ORG_ID).collection("branches").doc(BRANCH_ID).delete()
  );
  await assertFails(bobDb.collection("orgs").doc(ORG_ID).delete());

  // Scoped queries succeed; unfiltered list fails
  await assertSucceeds(
    aliceDb.collection("orgs").where("memberUids", "array-contains", ALICE_UID).get()
  );
  await assertFails(aliceDb.collection("orgs").get());

  // Owner can delete their own business records cleanly
  await assertSucceeds(
    aliceDb.collection("orgs").doc(ORG_ID).collection("audit_logs").doc("log_1").delete()
  );
  await assertSucceeds(
    aliceDb.collection("orgs").doc(ORG_ID).collection("branches").doc(BRANCH_ID).delete()
  );
  await assertSucceeds(aliceDb.collection("orgs").doc(ORG_ID).delete());
});

test("Shadow fields, future timestamps, and cross-tenant reads/writes are blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(aliceDb.collection("orgs").doc(ORG_ID).set(orgPayload(ALICE_UID, now)));

  // Cross-tenant read & update denied
  await assertFails(bobDb.collection("orgs").doc(ORG_ID).get());
  await assertFails(
    bobDb.collection("orgs").doc(ORG_ID).update({ businessName: "Hijacked", updatedAt: now })
  );

  // Ghost shadow field rejected
  await assertFails(
    aliceDb.collection("orgs").doc("org_shadow").set({
      ...orgPayload(ALICE_UID, now),
      isVerified: true,
    })
  );

  // Tampered future timestamp rejected
  await assertFails(
    aliceDb.collection("orgs").doc("org_future").set(
      orgPayload(ALICE_UID, new Date(Date.now() + 60000))
    )
  );

  // @DocumentId `id` key inside payload rejected
  await assertFails(
    aliceDb.collection("orgs").doc("org_extra_id").set({
      ...orgPayload(ALICE_UID, now),
      id: "org_extra_id",
    })
  );

  // Partial valid update succeeds; createdAt mutation fails
  await assertSucceeds(
    aliceDb.collection("orgs").doc(ORG_ID).update({
      businessName: "FreshMart Superstore",
      syncVersion: 2,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("orgs").doc(ORG_ID).update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
