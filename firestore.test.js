const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_tester_123";
const BOB_UID = "bob_tester_456";
const ADMIN_UID = "admin_owner_001";
const ADMIN_EMAIL = "kv4391329@gmail.com";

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

test("Unauthenticated user cannot read, list, or write beta_access", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("beta_access").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("beta_access").get());
  await assertFails(
    unauthDb.collection("beta_access").doc(ALICE_UID).set({
      uid: ALICE_UID,
      active: true,
      expiresAt: new Date(Date.now() + 86400000),
    })
  );
});

test("Authenticated tester can read ONLY own beta_access document and cannot list or read others", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.collection("beta_access").doc(ALICE_UID).set({
      uid: ALICE_UID,
      active: true,
      expiresAt: new Date(Date.now() + 86400000),
    });
    await adminDb.collection("beta_access").doc(BOB_UID).set({
      uid: BOB_UID,
      active: false,
      expiresAt: new Date(Date.now() + 86400000),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(aliceDb.collection("beta_access").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("beta_access").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("beta_access").get());
});

test("Authenticated tester CANNOT self-create, activate, extend, or delete own beta_access", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("beta_access").doc(ALICE_UID).set({
      uid: ALICE_UID,
      active: false,
      expiresAt: new Date(Date.now() - 10000),
      reason: "Blocked remotely",
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("beta_access").doc(ALICE_UID).update({
      active: true,
      expiresAt: new Date(Date.now() + 365 * 86400000),
    })
  );
  await assertFails(
    aliceDb.collection("beta_access").doc("new_self_doc").set({
      uid: "new_self_doc",
      active: true,
      expiresAt: new Date(Date.now() + 86400000),
    })
  );
  await assertFails(aliceDb.collection("beta_access").doc(ALICE_UID).delete());
});

test("Spoofed unverified admin email is rejected; verified admin can manage beta_access with schema validation", async () => {
  const spoofedAdminDb = testEnv
    .authenticatedContext("spoof_uid", {
      email: ADMIN_EMAIL,
      email_verified: false,
    })
    .firestore();

  await assertFails(
    spoofedAdminDb.collection("beta_access").doc(ALICE_UID).set({
      uid: ALICE_UID,
      active: true,
      expiresAt: new Date(Date.now() + 86400000),
    })
  );

  const verifiedAdminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();

  const created = new Date(Date.now() - 2000);
  await assertSucceeds(
    verifiedAdminDb.collection("beta_access").doc(ALICE_UID).set({
      uid: ALICE_UID,
      active: true,
      expiresAt: new Date(Date.now() + 86400000),
      email: "tester@example.com",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Remote revocation by admin succeeds
  await assertSucceeds(
    verifiedAdminDb.collection("beta_access").doc(ALICE_UID).update({
      active: false,
      reason: "Доступ отозван администратором",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Shadow update with unexpected field fails even for admin
  await assertFails(
    verifiedAdminDb.collection("beta_access").doc(ALICE_UID).update({
      active: true,
      ghostField: "exploit",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Tester cannot grant themselves admin privileges
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("admins").doc(ALICE_UID).set({
      createdAt: new Date(Date.now() - 1000),
    })
  );
});

test("Verified tester email can read ONLY own beta_invites doc; unverified or cross-user reads and client writes fail", async () => {
  const verifiedAdminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();

  await assertSucceeds(
    verifiedAdminDb.collection("beta_invites").doc("alice@gmail.com").set({
      active: true,
      expiresAt: new Date(Date.now() + 86400000),
      email: "alice@gmail.com",
    })
  );
  await assertSucceeds(
    verifiedAdminDb.collection("beta_invites").doc("bob@gmail.com").set({
      active: true,
      expiresAt: new Date(Date.now() + 86400000),
    })
  );

  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, {
      email: "Alice@Gmail.com",
      email_verified: true,
    })
    .firestore();

  await assertSucceeds(aliceDb.collection("beta_invites").doc("alice@gmail.com").get());
  await assertFails(aliceDb.collection("beta_invites").doc("bob@gmail.com").get());
  await assertFails(aliceDb.collection("beta_invites").get());
  await assertFails(
    aliceDb.collection("beta_invites").doc("alice@gmail.com").update({ active: false })
  );
  await assertFails(aliceDb.collection("beta_invites").doc("alice@gmail.com").delete());

  const unverifiedAliceDb = testEnv
    .authenticatedContext(ALICE_UID, {
      email: "alice@gmail.com",
      email_verified: false,
    })
    .firestore();
  await assertFails(unverifiedAliceDb.collection("beta_invites").doc("alice@gmail.com").get());
});
