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

test("Cafe/bakery/restaurant types, shop codes, staff join, products, append-only stock movements, and sales", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_outsider_3").firestore();
  const now = new Date(Date.now() - 5000);

  // Owner creates a CAFE organisation
  await assertSucceeds(
    aliceDb.collection("orgs").doc(ORG_ID).set({
      ...orgPayload(ALICE_UID, now),
      businessType: "CAFE",
      businessName: "Roast & Crumb Cafe",
    })
  );

  // Owner creates a valid shop code; outsider cannot list or create for owner's org
  const code = "K7M4P9";
  await assertSucceeds(
    aliceDb.collection("shop_codes").doc(code).set({
      code,
      orgId: ORG_ID,
      ownerUid: ALICE_UID,
      orgName: "Roast & Crumb Cafe",
      defaultRole: "CASHIER",
      active: true,
      expiresAtMs: Date.now() + 86400000,
      createdAt: now,
    })
  );
  await assertFails(bobDb.collection("shop_codes").get());
  await assertSucceeds(bobDb.collection("shop_codes").doc(code).get());
  await assertFails(
    bobDb.collection("shop_codes").doc("BAD999").set({
      code: "BAD999",
      orgId: ORG_ID,
      ownerUid: BOB_UID,
      orgName: "Hijack",
      defaultRole: "CASHIER",
      active: true,
      expiresAtMs: 0,
      createdAt: now,
    })
  );

  // Staff cannot read products before joining
  await assertFails(bobDb.collection("orgs").doc(ORG_ID).collection("products").doc("prod_1").get());

  // Staff cannot join with an invalid/missing shop code
  await assertFails(
    bobDb.collection("orgs").doc(ORG_ID).update({
      memberUids: [ALICE_UID, BOB_UID],
      joinCode: "ZZZZZZ",
      updatedAt: now,
    })
  );

  // Staff cannot remove owner while joining
  await assertFails(
    bobDb.collection("orgs").doc(ORG_ID).update({
      memberUids: [BOB_UID],
      joinCode: code,
      updatedAt: now,
    })
  );

  // Staff self-join succeeds with valid active shop code
  await assertSucceeds(
    bobDb.collection("orgs").doc(ORG_ID).update({
      memberUids: [ALICE_UID, BOB_UID],
      joinCode: code,
      updatedAt: now,
    })
  );

  // Staff can create/update product; outsider cannot
  const productPayload = {
    orgId: ORG_ID,
    name: "Cold Brew Latte",
    sku: "CBL-01",
    barcode: "8901234567890",
    categoryName: "Beverages",
    brandName: "",
    description: "Iced coffee",
    purchasePrice: 40,
    sellingPrice: 120,
    wholesalePrice: 100,
    mrp: 120,
    taxRatePercent: 5,
    hsnCode: "",
    unit: "CUP",
    minStock: 5,
    maxStock: 100,
    stockQty: 20,
    sellByWeight: false,
    hasVariants: false,
    variantSummary: "",
    tags: "cold,coffee",
    status: "ACTIVE",
    createdAtMs: Date.now() - 5000,
    updatedAtMs: Date.now() - 1000,
    updatedByUid: BOB_UID,
    updatedAt: now,
  };
  await assertSucceeds(
    bobDb.collection("orgs").doc(ORG_ID).collection("products").doc("prod_1").set(productPayload)
  );
  await assertFails(
    charlieDb.collection("orgs").doc(ORG_ID).collection("products").doc("prod_1").get()
  );

  // Append-only stock movements: create succeeds for member, update always fails
  const movePayload = {
    orgId: ORG_ID,
    idempotencyKey: "sale_s1_prod_1",
    branchId: BRANCH_ID,
    productId: "prod_1",
    productName: "Cold Brew Latte",
    variantId: "",
    variantName: "",
    batchNumber: "",
    refType: "SALE",
    refId: "sale_1",
    qtyDelta: -2,
    balanceAfter: 18,
    unitCost: 40,
    note: "POS order",
    employeeId: "emp_bob",
    employeeName: "Bob",
    createdAtMs: Date.now() - 1000,
    createdByUid: BOB_UID,
    createdAt: now,
  };
  await assertSucceeds(
    bobDb.collection("orgs").doc(ORG_ID).collection("stock_movements").doc("mv_1").set(movePayload)
  );
  await assertFails(
    bobDb.collection("orgs").doc(ORG_ID).collection("stock_movements").doc("mv_1").update({
      qtyDelta: -1,
    })
  );
  await assertFails(
    aliceDb.collection("orgs").doc(ORG_ID).collection("stock_movements").doc("mv_1").update({
      qtyDelta: 0,
    })
  );

  // Atomic sales bundle with embedded itemsJson and paymentsJson
  const salePayload = {
    orgId: ORG_ID,
    branchId: BRANCH_ID,
    invoiceNo: "INV-1001",
    docType: "INVOICE",
    status: "COMPLETED",
    customerId: "",
    customerName: "Walk-in",
    cashierId: "emp_bob",
    cashierName: "Bob",
    taxInclusive: false,
    subtotal: 240,
    discountTotal: 0,
    invoiceDiscountType: "FIXED",
    invoiceDiscountValue: 0,
    taxTotal: 12,
    grandTotal: 252,
    costTotal: 80,
    paidTotal: 252,
    creditTotal: 0,
    paymentSummary: "UPI: 252",
    notes: "",
    refSaleId: "",
    docstatus: 1,
    amendedFrom: "",
    amendmentSeq: 0,
    appliedPricingRuleSummary: "",
    itemsJson: "[]",
    paymentsJson: "[]",
    createdAtMs: Date.now() - 1000,
    updatedAtMs: Date.now() - 1000,
    updatedByUid: BOB_UID,
    updatedAt: now,
  };
  await assertSucceeds(
    bobDb.collection("orgs").doc(ORG_ID).collection("sales").doc("sale_1").set(salePayload)
  );
  await assertSucceeds(
    aliceDb.collection("orgs").doc(ORG_ID).collection("sales").doc("sale_1").get()
  );
  await assertFails(
    bobDb.collection("orgs").doc(ORG_ID).collection("sales").doc("sale_1").delete()
  );
  await assertSucceeds(
    aliceDb.collection("orgs").doc(ORG_ID).collection("sales").doc("sale_1").delete()
  );
});

test("Customers, append-only khata ledger, and expenses enforce member access and owner-only delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_outsider_3").firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("orgs").doc(ORG_ID).set({
      ...orgPayload(ALICE_UID, now),
      memberUids: [ALICE_UID, BOB_UID],
    })
  );

  // Customers: member create/update/read, outsider denied, owner-only delete
  const customerPayload = {
    orgId: ORG_ID,
    customerCode: "CUST-001",
    name: "Priya Mehta",
    phone: "9876543210",
    email: "priya@example.com",
    address: "CG Road",
    gstin: "",
    dobText: "",
    segment: "REGULAR",
    creditLimit: 5000,
    defaultDiscountPercent: 5,
    defaultDueDays: 15,
    reminderConsent: true,
    overdueChargeEnabled: true,
    autoCreditSmsEnabled: true,
    creditSmsPresetId: "",
    notes: "Prefers oat milk",
    status: "ACTIVE",
    createdAtMs: Date.now() - 5000,
    updatedAtMs: Date.now() - 1000,
    updatedByUid: BOB_UID,
    updatedAt: now,
  };
  await assertSucceeds(
    bobDb.collection("orgs").doc(ORG_ID).collection("customers").doc("cust_1").set(customerPayload)
  );
  await assertFails(
    charlieDb.collection("orgs").doc(ORG_ID).collection("customers").doc("cust_1").get()
  );
  await assertFails(
    bobDb.collection("orgs").doc(ORG_ID).collection("customers").doc("cust_1").delete()
  );
  await assertSucceeds(
    aliceDb.collection("orgs").doc(ORG_ID).collection("customers").doc("cust_1").delete()
  );

  // Khata credit_ledger: strict append-only (update denied for everyone including owner)
  const ledgerPayload = {
    orgId: ORG_ID,
    idempotencyKey: "khata_sale_1",
    branchId: BRANCH_ID,
    customerId: "cust_1",
    customerName: "Priya Mehta",
    entryType: "SALE_CREDIT",
    refId: "sale_1",
    debit: 450,
    credit: 0,
    paymentMode: "",
    dueDateMs: Date.now() + 86400000,
    note: "Morning coffee tab",
    billSaleId: "sale_1",
    billInvoiceNo: "INV-101",
    employeeId: "emp_bob",
    employeeName: "Bob",
    createdAtMs: Date.now() - 1000,
    createdByUid: BOB_UID,
    createdAt: now,
  };
  await assertSucceeds(
    bobDb.collection("orgs").doc(ORG_ID).collection("credit_ledger").doc("cl_1").set(ledgerPayload)
  );
  await assertFails(
    charlieDb.collection("orgs").doc(ORG_ID).collection("credit_ledger").doc("cl_1").get()
  );
  await assertFails(
    bobDb.collection("orgs").doc(ORG_ID).collection("credit_ledger").doc("cl_1").update({
      debit: 100,
    })
  );
  await assertFails(
    aliceDb.collection("orgs").doc(ORG_ID).collection("credit_ledger").doc("cl_1").update({
      debit: 0,
    })
  );
  await assertFails(
    bobDb.collection("orgs").doc(ORG_ID).collection("credit_ledger").doc("cl_1").delete()
  );
  await assertSucceeds(
    aliceDb.collection("orgs").doc(ORG_ID).collection("credit_ledger").doc("cl_1").delete()
  );

  // Expenses: member create (deleted:false only), staff cannot soft-delete/delete, owner can soft-delete
  const expensePayload = {
    orgId: ORG_ID,
    branchId: BRANCH_ID,
    category: "SUPPLIES",
    title: "Fresh Milk Crates",
    amount: 640,
    paymentMode: "CASH",
    vendorName: "Dairy Co",
    referenceNo: "BILL-12",
    note: "Morning delivery",
    employeeId: "emp_bob",
    employeeName: "Bob",
    incurredAtMs: Date.now() - 1000,
    createdAtMs: Date.now() - 1000,
    deleted: false,
    createdByUid: BOB_UID,
    updatedAt: now,
  };
  await assertFails(
    bobDb.collection("orgs").doc(ORG_ID).collection("expenses").doc("exp_bad").set({
      ...expensePayload,
      deleted: true,
    })
  );
  await assertSucceeds(
    bobDb.collection("orgs").doc(ORG_ID).collection("expenses").doc("exp_1").set(expensePayload)
  );
  await assertFails(
    charlieDb.collection("orgs").doc(ORG_ID).collection("expenses").doc("exp_1").get()
  );
  await assertFails(
    bobDb.collection("orgs").doc(ORG_ID).collection("expenses").doc("exp_1").update({
      deleted: true,
      updatedAt: now,
    })
  );
  await assertFails(
    bobDb.collection("orgs").doc(ORG_ID).collection("expenses").doc("exp_1").delete()
  );
  await assertSucceeds(
    aliceDb.collection("orgs").doc(ORG_ID).collection("expenses").doc("exp_1").update({
      deleted: true,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("orgs").doc(ORG_ID).collection("expenses").doc("exp_1").delete()
  );
});

test("Shared branch held bills support member sync, delta query, tombstones, and owner-only delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_outsider_3").firestore();
  const now = new Date(Date.now() - 5000);
  const older = new Date(Date.now() - 60000);

  await assertSucceeds(
    aliceDb.collection("orgs").doc(ORG_ID).set({
      ...orgPayload(ALICE_UID, now),
      memberUids: [ALICE_UID, BOB_UID],
    })
  );

  const heldBillPayload = {
    orgId: ORG_ID,
    branchId: BRANCH_ID,
    label: "Table 4 - Priya",
    customerId: "cust_1",
    customerName: "Priya Mehta",
    cartJson: "[]",
    discountType: "FIXED",
    discountValue: 0,
    taxInclusive: false,
    notes: "Extra napkins",
    cashierName: "Bob",
    status: "ACTIVE",
    createdAtMs: Date.now() - 5000,
    updatedAtMs: Date.now() - 5000,
    updatedByUid: BOB_UID,
    updatedAt: now,
  };

  // Member can park a held bill; outsider denied
  await assertSucceeds(
    bobDb.collection("orgs").doc(ORG_ID).collection("held_bills").doc("hold_1").set(heldBillPayload)
  );
  await assertFails(
    charlieDb.collection("orgs").doc(ORG_ID).collection("held_bills").doc("hold_1").get()
  );

  // Invalid status rejected
  await assertFails(
    bobDb.collection("orgs").doc(ORG_ID).collection("held_bills").doc("hold_bad").set({
      ...heldBillPayload,
      status: "DELETED",
    })
  );

  // Member can run delta query using updatedAt watermark
  await assertSucceeds(
    aliceDb.collection("orgs").doc(ORG_ID).collection("held_bills")
      .where("updatedAt", ">", older)
      .get()
  );

  // Counter 1 (Alice) resumes bill by writing RESUMED tombstone
  await assertSucceeds(
    aliceDb.collection("orgs").doc(ORG_ID).collection("held_bills").doc("hold_1").update({
      status: "RESUMED",
      updatedAtMs: Date.now() - 1000,
      updatedByUid: ALICE_UID,
      updatedAt: now,
    })
  );

  // Staff cannot hard delete; owner can purge expired tombstones
  await assertFails(
    bobDb.collection("orgs").doc(ORG_ID).collection("held_bills").doc("hold_1").delete()
  );
  await assertSucceeds(
    aliceDb.collection("orgs").doc(ORG_ID).collection("held_bills").doc("hold_1").delete()
  );
});

test("Hardened rules block expired shop codes, third-party joins, shadow fields, spoofed actor UIDs, and owner spoofing", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_outsider_3").firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(aliceDb.collection("orgs").doc(ORG_ID).set(orgPayload(ALICE_UID, now)));

  // Expired shop code cannot be redeemed
  const expiredCode = "EXP999";
  await assertSucceeds(
    aliceDb.collection("shop_codes").doc(expiredCode).set({
      code: expiredCode,
      orgId: ORG_ID,
      ownerUid: ALICE_UID,
      orgName: "FreshMart Retail",
      defaultRole: "CASHIER",
      active: true,
      expiresAtMs: Date.now() - 60000,
      createdAt: now,
    })
  );
  await assertFails(
    bobDb.collection("orgs").doc(ORG_ID).update({
      memberUids: [ALICE_UID, BOB_UID],
      joinCode: expiredCode,
      updatedAt: now,
    })
  );

  // Active code allows self-join, then blocks already-joined member from adding another UID
  const activeCode = "ACT777";
  await assertSucceeds(
    aliceDb.collection("shop_codes").doc(activeCode).set({
      code: activeCode,
      orgId: ORG_ID,
      ownerUid: ALICE_UID,
      orgName: "FreshMart Retail",
      defaultRole: "CASHIER",
      active: true,
      expiresAtMs: Date.now() + 86400000,
      createdAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("orgs").doc(ORG_ID).update({
      memberUids: [ALICE_UID, BOB_UID],
      joinCode: activeCode,
      updatedAt: now,
    })
  );
  await assertFails(
    bobDb.collection("orgs").doc(ORG_ID).update({
      memberUids: [ALICE_UID, BOB_UID, "charlie_outsider_3"],
      joinCode: activeCode,
      updatedAt: now,
    })
  );
  // Outsider cannot add someone else either
  await assertFails(
    charlieDb.collection("orgs").doc(ORG_ID).update({
      memberUids: [ALICE_UID, BOB_UID, "dave_intruder_4"],
      joinCode: activeCode,
      updatedAt: now,
    })
  );

  // Staff cannot spoof ownerUid on audit_logs create
  await assertFails(
    bobDb.collection("orgs").doc(ORG_ID).collection("audit_logs").doc("log_spoof").set({
      orgId: ORG_ID,
      ownerUid: BOB_UID,
      memberUids: [BOB_UID],
      branchId: BRANCH_ID,
      employeeId: "emp_bob",
      employeeName: "Bob",
      action: "TEST",
      entityType: "SALE",
      details: "Spoofed owner",
      createdAt: now,
    })
  );

  // Shadow fields & spoofed updatedByUid blocked on products
  const validProduct = {
    orgId: ORG_ID,
    name: "Espresso",
    sku: "ESP-1",
    purchasePrice: 30,
    sellingPrice: 90,
    wholesalePrice: 80,
    mrp: 90,
    taxRatePercent: 5,
    minStock: 2,
    maxStock: 50,
    stockQty: 10,
    sellByWeight: false,
    hasVariants: false,
    status: "ACTIVE",
    createdAtMs: 1000,
    updatedAtMs: 2000,
    updatedByUid: BOB_UID,
    updatedAt: now,
  };
  await assertFails(
    bobDb.collection("orgs").doc(ORG_ID).collection("products").doc("p_shadow").set({
      ...validProduct,
      extraHack: true,
    })
  );
  await assertFails(
    bobDb.collection("orgs").doc(ORG_ID).collection("products").doc("p_spoof").set({
      ...validProduct,
      updatedByUid: ALICE_UID,
    })
  );
  await assertSucceeds(
    bobDb.collection("orgs").doc(ORG_ID).collection("products").doc("p_valid").set(validProduct)
  );
  // Mutating createdAtMs on update is rejected
  await assertFails(
    bobDb.collection("orgs").doc(ORG_ID).collection("products").doc("p_valid").update({
      createdAtMs: 9999,
      updatedAtMs: 3000,
      updatedByUid: BOB_UID,
      updatedAt: now,
    })
  );
});
