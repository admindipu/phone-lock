const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_123";
const OWNER_EMAIL = "owner@mobiworld.example";
const CUSTOMER_UID = "customer_456";
const CUSTOMER_EMAIL = "customer@example.com";
const OTHER_UID = "stranger_789";
const OTHER_EMAIL = "stranger@example.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validDevicePayload(overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    ownerUid: OWNER_UID,
    imei1: "356938035643809",
    imei2: "356938035643817",
    serialNumber: "MW-SN-9001",
    brand: "Samsung",
    model: "Galaxy A55 5G",
    customerName: "Aarav Sharma",
    customerPhone: "+919876543210",
    customerEmail: CUSTOMER_EMAIL,
    purchaseDateMillis: 1733900000000,
    emiAgreementId: "MW-EMI-2026-001",
    totalAmount: 42000,
    downPayment: 8000,
    monthlyInstallment: 2833,
    totalInstallments: 12,
    paidInstallments: 2,
    nextDueDateMillis: 1736500000000,
    paymentStatus: "CURRENT",
    enrollmentStatus: "DEMO_MODE_UNENROLLED",
    deviceLockStatus: "DEMO_PREVIEW",
    oemIntegration: "DEMO_UNAVAILABLE",
    frpPolicyActive: false,
    consentLocation: false,
    consentNotifications: true,
    lastSyncAt: now,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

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

test("Unauthenticated users are denied all reads and writes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("devices").where("ownerUid", "==", OWNER_UID).get());
  await assertFails(unauthDb.collection("devices").doc("dev_1").set(validDevicePayload()));
  await assertFails(unauthDb.collection("users").doc(OWNER_UID).get());
});

test("Shop owner can register valid device, update EMI/wallpaper, and run filtered query; unfiltered query fails", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, {
    email: OWNER_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    ownerDb.collection("devices").doc("dev_1").set(validDevicePayload())
  );

  // Filtered owner query succeeds
  await assertSucceeds(
    ownerDb.collection("devices").where("ownerUid", "==", OWNER_UID).get()
  );

  // Unfiltered query rejected
  await assertFails(ownerDb.collection("devices").get());

  // Partial update by owner succeeds
  await assertSucceeds(
    ownerDb.collection("devices").doc("dev_1").update({
      paymentStatus: "OVERDUE",
      deviceLockStatus: "LOCK_ELIGIBLE",
      wallpaperMessage: "EMI #3 due on Dec 15",
      wallpaperTheme: "OBSIDIAN_GOLD",
      wallpaperDispatchedAtMillis: 1733950000000,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable IMEI mutation and @DocumentId `id` injection
  await assertFails(
    ownerDb.collection("devices").doc("dev_1").update({
      imei1: "111111111111111",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    ownerDb.collection("devices").doc("dev_2").set(validDevicePayload({ id: "dev_2" }))
  );
});

test("Verified customer can read own financed device and update consent/wallpaper only; cannot alter EMI or lock status", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("devices").doc("dev_1").set(validDevicePayload());
  });

  const customerDb = testEnv.authenticatedContext(CUSTOMER_UID, {
    email: CUSTOMER_EMAIL,
    email_verified: true,
  }).firestore();

  // Filtered customer query succeeds
  await assertSucceeds(
    customerDb.collection("devices").where("customerEmail", "==", CUSTOMER_EMAIL).get()
  );

  // Consent & voluntary wallpaper update succeeds
  await assertSucceeds(
    customerDb.collection("devices").doc("dev_1").update({
      customerUid: CUSTOMER_UID,
      consentLocation: true,
      lastKnownCity: "Bengaluru",
      wallpaperAppliedAtMillis: 1733960000000,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Customer cannot self-settle EMI or unlock device
  await assertFails(
    customerDb.collection("devices").doc("dev_1").update({
      paymentStatus: "SETTLED",
      deviceLockStatus: "UNLOCKED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Unverified email spoof attack must fail
  const spoofDb = testEnv.authenticatedContext("spoof_uid", {
    email: CUSTOMER_EMAIL,
    email_verified: false,
  }).firestore();
  await assertFails(
    spoofDb.collection("devices").doc("dev_1").get()
  );
});

test("Third-party user cannot read or write another shop or customer device", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("devices").doc("dev_1").set(validDevicePayload());
  });

  const strangerDb = testEnv.authenticatedContext(OTHER_UID, {
    email: OTHER_EMAIL,
    email_verified: true,
  }).firestore();

  await assertFails(strangerDb.collection("devices").doc("dev_1").get());
  await assertFails(
    strangerDb.collection("devices").doc("dev_1").update({
      customerName: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Subcollections: verified installments are locked, management logs are append-only, and customer can send SUPPORT notice", async () => {
  const now = new Date(Date.now() - 2000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const fsDb = ctx.firestore();
    await fsDb.collection("devices").doc("dev_1").set(validDevicePayload());
    await fsDb.collection("devices").doc("dev_1").collection("installments").doc("inst_1").set({
      ownerUid: OWNER_UID,
      customerEmail: CUSTOMER_EMAIL,
      installmentNumber: 1,
      amount: 2833,
      dueDateMillis: 1733900000000,
      status: "VERIFIED",
      receiptNumber: "RCPT-001",
      paymentMethod: "UPI",
      paidAtMillis: 1733890000000,
      verifiedByUid: OWNER_UID,
      createdAt: now,
      updatedAt: now,
    });
  });

  const ownerDb = testEnv.authenticatedContext(OWNER_UID, {
    email: OWNER_EMAIL,
    email_verified: true,
  }).firestore();
  const customerDb = testEnv.authenticatedContext(CUSTOMER_UID, {
    email: CUSTOMER_EMAIL,
    email_verified: true,
  }).firestore();

  // Terminal state lock: VERIFIED installment cannot be modified or deleted
  await assertFails(
    ownerDb.collection("devices").doc("dev_1").collection("installments").doc("inst_1").update({
      status: "PENDING",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    ownerDb.collection("devices").doc("dev_1").collection("installments").doc("inst_1").delete()
  );

  // Management log append-only (including DEVICE_ADMIN and CLOUD_MANAGED modes)
  await assertSucceeds(
    ownerDb.collection("devices").doc("dev_1").collection("management_logs").doc("log_1").set({
      ownerUid: OWNER_UID,
      customerEmail: CUSTOMER_EMAIL,
      actorUid: OWNER_UID,
      actorEmail: OWNER_EMAIL,
      actorRole: "SHOP_OWNER",
      action: "LOCK_COMMAND_VERIFIED",
      details: "Authorized Remote Lock dispatched via Device Admin.",
      verificationToken: "VER-SHA256-98AB12CD",
      enrollmentMode: "DEVICE_ADMIN",
      createdAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    customerDb.collection("devices").doc("dev_1").update({
      customerUid: CUSTOMER_UID,
      enrollmentStatus: "DEVICE_ADMIN_ACTIVE",
      oemIntegration: "ANDROID_DEVICE_ADMIN",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(
    ownerDb.collection("devices").doc("dev_1").collection("management_logs").doc("log_1").update({
      details: "Tampered",
    })
  );

  // Customer can create SUPPORT notification only
  await assertSucceeds(
    customerDb.collection("devices").doc("dev_1").collection("notifications").doc("notif_1").set({
      ownerUid: OWNER_UID,
      customerEmail: CUSTOMER_EMAIL,
      title: "Payment Receipt Inquiry",
      message: "Please confirm receipt for installment #2.",
      category: "SUPPORT",
      read: false,
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    customerDb.collection("devices").doc("dev_1").collection("notifications").doc("notif_2").set({
      ownerUid: OWNER_UID,
      customerEmail: CUSTOMER_EMAIL,
      title: "Fake Notice",
      message: "Device unlocked.",
      category: "DEVICE_NOTICE",
      read: false,
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
