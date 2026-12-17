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

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
}

test("Unauthenticated user: cannot read or write any user, transaction, or gameSession", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").get());
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("gameSessions")
      .get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Hacker",
      walletBalance: 20,
      bonusClaimed: true,
      totalWins: 0,
      totalGamesPlayed: 0,
      totalShares: 0,
      referralCode: "KHEL1234",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("UserProfile: owner can create with ₹20 welcome bonus and update profile/wallet; forged bonus or cross-user access fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  // Forged starting balance != 20 must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      walletBalance: 5000,
      bonusClaimed: true,
      totalWins: 0,
      totalGamesPlayed: 0,
      totalShares: 0,
      referralCode: "ALICE20",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid Kotlin-mirrored creation with ₹20 welcome bonus (no @DocumentId id field)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Kumar",
      email: "alice@example.com",
      phoneNumber: "",
      walletBalance: 20.0,
      bonusClaimed: true,
      totalWins: 0,
      totalGamesPlayed: 0,
      totalShares: 0,
      referralCode: "KHELALIC",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Update profile & UPI/Bank details
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      phoneNumber: "9876543210",
      savedUpiId: "alice@okaxis",
      savedAccountHolder: "Alice Kumar",
      savedAccountNumber: "123456789012",
      savedIfscCode: "HDFC0001234",
      updatedAt: pastDate(1000),
    })
  );

  // Update wallet & game stats
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      walletBalance: 120.0,
      totalWins: 1,
      totalGamesPlayed: 1,
      updatedAt: pastDate(500),
    })
  );

  // Shadow update with ghost field must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  // Immutable createdAt change must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(200),
      updatedAt: pastDate(200),
    })
  );

  // Cross-user read & write must fail
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Pwned",
      updatedAt: pastDate(200),
    })
  );

  // Listing /users must fail
  await assertFails(aliceDb.collection("users").get());
});

test("Transactions: owner can create and list immutable ledger entries; update/delete/cross-user fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(5000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_bonus_1")
      .set({
        userId: ALICE_UID,
        type: "WELCOME_BONUS",
        amount: 20.0,
        title: "First Login Welcome Bonus",
        subtitle: "Instant ₹20 joining reward",
        status: "COMPLETED",
        method: "BONUS",
        referenceId: "WELCOME20",
        createdAt: created,
        updatedAt: created,
      })
  );

  // Owner list query succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").get()
  );

  // Reject update or delete on immutable ledger
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_bonus_1")
      .update({ amount: 9999.0 })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_bonus_1")
      .delete()
  );

  // Cross-user read/write fails
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("transactions").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_spoof")
      .set({
        userId: BOB_UID,
        type: "DEPOSIT",
        amount: 100.0,
        title: "Spoof",
        status: "COMPLETED",
        method: "UPI",
        createdAt: created,
        updatedAt: created,
      })
  );
});

test("GameSessions: owner creates session, claims share reward once, cannot claim twice or tamper", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(5000);

  // Creating with sharedRewarded = true upfront must fail
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("gameSessions")
      .doc("sess_bad")
      .set({
        userId: ALICE_UID,
        gameType: "AVIATOR",
        stakeAmount: 10.0,
        payoutAmount: 25.0,
        score: 250,
        multiplier: 2.5,
        outcome: "CASHED_OUT",
        summary: "Cashed out at 2.50x",
        sharedRewarded: true,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Valid create
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("gameSessions")
      .doc("sess_1")
      .set({
        userId: ALICE_UID,
        gameType: "AVIATOR",
        stakeAmount: 10.0,
        payoutAmount: 25.0,
        score: 250,
        multiplier: 2.5,
        outcome: "CASHED_OUT",
        summary: "Cashed out at 2.50x",
        sharedRewarded: false,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Claim share reward once
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("gameSessions")
      .doc("sess_1")
      .update({
        sharedRewarded: true,
        updatedAt: pastDate(1000),
      })
  );

  // Second update or payout tamper must fail
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("gameSessions")
      .doc("sess_1")
      .update({
        sharedRewarded: false,
        updatedAt: pastDate(500),
      })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("gameSessions")
      .doc("sess_1")
      .update({
        payoutAmount: 9999.0,
        updatedAt: pastDate(500),
      })
  );

  // Owner list succeeds; cross-user fails
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("gameSessions").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("gameSessions").get()
  );
});
