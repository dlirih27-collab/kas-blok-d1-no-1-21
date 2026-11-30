const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const LEDGER_ID = "blok-d1";
const TREASURER_UID = "treasurer_uid_1";
const BACKUP_UID = "backup_uid_1";
const BACKUP_EMAIL = "cadangan@example.com";
const WARGA_UID = "warga_uid_2";
const WARGA2_UID = "warga2_uid_4";
const OUTSIDER_UID = "outsider_uid_3";
const ADMIN_EMAIL = "dlirih27@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const DEFAULT_RESIDENTS = {
  "D1-01": "Loyo",
  "D1-02": "Wahyu",
  "D1-03": "Komar",
  "D1-04": "Ardi",
  "D1-05": "Vero",
  "D1-06": "Rahes",
  "D1-07": "Hafis",
  "D1-08": "Abdul",
  "D1-09": "Rosul",
  "D1-10": "Hendri",
  "D1-11": "Juned",
  "D1-12": "Rey",
  "D1-13": "Rasyid",
  "D1-14": "Maman",
  "D1-15": "Wito",
  "D1-16": "Abas",
  "D1-17": "Bapak Enggar",
  "D1-18": "Ayah Tasya",
  "D1-19": "Irfan",
  "D1-20": "Saroh",
  "D1-21": "Mblon",
};

const VALID_PIN_HASH = "a".repeat(64);
const VALID_PIN_SALT = "0123456789abcdef0123456789abcdef";

function pastDate(msOffset = 5000) {
  return new Date(Date.now() - msOffset);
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

test("Unauthenticated user cannot read or write any ledger, year, month, receipt, announcement, or user profile", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("ledgers").doc(LEDGER_ID).get());
  await assertFails(unauthDb.collection("ledgers").get());
  await assertFails(
    unauthDb.collection("ledgers").doc(LEDGER_ID).collection("years").doc("2026").get()
  );
  await assertFails(
    unauthDb.collection("ledgers").doc(LEDGER_ID).collection("receipts").doc("qris_main").get()
  );
  await assertFails(
    unauthDb.collection("ledgers").doc(LEDGER_ID).collection("announcements").get()
  );
  await assertFails(unauthDb.collection("users").doc(WARGA_UID).get());
});

test("Treasurer bootstrap, Warga self-join, owner-locked phone editing, and Warga read-only enforcement", async () => {
  const treasurerDb = testEnv.authenticatedContext(TREASURER_UID).firestore();
  const wargaDb = testEnv.authenticatedContext(WARGA_UID).firestore();
  const warga2Db = testEnv.authenticatedContext(WARGA2_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();

  const created = pastDate(10000);

  await assertSucceeds(
    treasurerDb
      .collection("ledgers")
      .doc(LEDGER_ID)
      .set({
        title: "Kas Warga Blok D1",
        monthlyFee: 10000,
        treasurerUid: TREASURER_UID,
        treasurerEmail: "bendahara@example.com",
        treasurerName: "Bendahara D1",
        pinHash: VALID_PIN_HASH,
        pinSalt: VALID_PIN_SALT,
        pinConfigured: true,
        memberUids: [TREASURER_UID],
        residents: DEFAULT_RESIDENTS,
        createdAt: created,
        updatedAt: created,
      })
  );

  await assertSucceeds(
    treasurerDb
      .collection("ledgers")
      .doc(LEDGER_ID)
      .collection("years")
      .doc("2026")
      .set({
        year: 2026,
        openingBalance: 0,
        duesMonths: { "D1-01": [11] },
        monthlyIncome: { "11": 10000 },
        monthlyExpense: {},
        categoryExpenses: {},
        totalDuesIncome: 10000,
        totalOtherIncome: 0,
        totalExpense: 0,
        updatedBy: TREASURER_UID,
        createdAt: created,
        updatedAt: created,
      })
  );

  await assertSucceeds(
    treasurerDb
      .collection("ledgers")
      .doc(LEDGER_ID)
      .collection("months")
      .doc("2026-11")
      .set({
        monthKey: "2026-11",
        year: 2026,
        month: 11,
        transactions: [
          {
            txId: "tx_1",
            type: "DUES",
            category: "Iuran Warga",
            amount: 10000,
            houseId: "D1-01",
            residentName: "Loyo",
            note: "Iuran Nov 2026",
            dateMillis: Date.now() - 2000,
            createdBy: TREASURER_UID,
          },
        ],
        updatedBy: TREASURER_UID,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Non-member blocked
  await assertFails(wargaDb.collection("ledgers").doc(LEDGER_ID).get());

  // Warga self-joins
  await assertSucceeds(
    wargaDb
      .collection("ledgers")
      .doc(LEDGER_ID)
      .update({
        memberUids: [TREASURER_UID, WARGA_UID],
        updatedAt: pastDate(4000),
      })
  );
  await assertSucceeds(
    warga2Db
      .collection("ledgers")
      .doc(LEDGER_ID)
      .update({
        memberUids: [TREASURER_UID, WARGA_UID, WARGA2_UID],
        updatedAt: pastDate(3500),
      })
  );

  // Warga CANNOT modify years/months/treasurerUid
  await assertFails(
    wargaDb
      .collection("ledgers")
      .doc(LEDGER_ID)
      .collection("years")
      .doc("2026")
      .update({
        totalDuesIncome: 999999,
        updatedBy: WARGA_UID,
        updatedAt: pastDate(500),
      })
  );
  await assertFails(
    wargaDb
      .collection("ledgers")
      .doc(LEDGER_ID)
      .update({
        treasurerUid: WARGA_UID,
        updatedAt: pastDate(500),
      })
  );

  // Warga claims & updates their OWN unclaimed house D1-05 phone
  await assertSucceeds(
    wargaDb
      .collection("ledgers")
      .doc(LEDGER_ID)
      .update({
        residentPhones: { "D1-05": "081234567890" },
        houseOwnerUids: { "D1-05": WARGA_UID },
        phoneEditHouseId: "D1-05",
        updatedAt: pastDate(3000),
      })
  );

  // Warga CANNOT claim D1-05 while simultaneously overwriting D1-01 phone
  await assertFails(
    wargaDb
      .collection("ledgers")
      .doc(LEDGER_ID)
      .update({
        residentPhones: { "D1-05": "081234567890", "D1-01": "08999999999" },
        houseOwnerUids: { "D1-05": WARGA_UID },
        phoneEditHouseId: "D1-05",
        updatedAt: pastDate(2500),
      })
  );

  // Another resident (WARGA2_UID) CANNOT overwrite already-claimed D1-05 phone
  await assertFails(
    warga2Db
      .collection("ledgers")
      .doc(LEDGER_ID)
      .update({
        residentPhones: { "D1-05": "080000000000" },
        houseOwnerUids: { "D1-05": WARGA2_UID },
        phoneEditHouseId: "D1-05",
        updatedAt: pastDate(2000),
      })
  );

  // Original owner WARGA_UID CAN update their own D1-05 phone again
  await assertSucceeds(
    wargaDb
      .collection("ledgers")
      .doc(LEDGER_ID)
      .update({
        residentPhones: { "D1-05": "081299998888" },
        houseOwnerUids: { "D1-05": WARGA_UID },
        phoneEditHouseId: "D1-05",
        updatedAt: pastDate(1500),
      })
  );

  // Outsider still blocked
  await assertFails(outsiderDb.collection("ledgers").doc(LEDGER_ID).get());
});

test("Backup treasurer access, receipts, and announcements enforcement", async () => {
  const treasurerDb = testEnv.authenticatedContext(TREASURER_UID).firestore();
  const backupDb = testEnv
    .authenticatedContext(BACKUP_UID, {
      email: BACKUP_EMAIL,
      email_verified: true,
    })
    .firestore();
  const wargaDb = testEnv.authenticatedContext(WARGA_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    treasurerDb
      .collection("ledgers")
      .doc(LEDGER_ID)
      .set({
        title: "Kas Warga Blok D1",
        monthlyFee: 10000,
        treasurerUid: TREASURER_UID,
        treasurerEmail: "bendahara@example.com",
        backupTreasurerEmails: [BACKUP_EMAIL],
        backupTreasurerUids: [],
        pinHash: VALID_PIN_HASH,
        pinSalt: VALID_PIN_SALT,
        pinConfigured: true,
        memberUids: [TREASURER_UID, WARGA_UID],
        residents: DEFAULT_RESIDENTS,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Backup treasurer can publish announcement and upload receipt
  await assertSucceeds(
    backupDb
      .collection("ledgers")
      .doc(LEDGER_ID)
      .collection("announcements")
      .doc("ann_1")
      .set({
        id: "ann_1",
        title: "Kerja Bakti Minggu",
        body: "Berkumpul di pos blok jam 07.30 WIB.",
        category: "Kegiatan",
        pinned: true,
        authorName: "Bendahara Cadangan",
        updatedBy: BACKUP_UID,
        createdAt: pastDate(5000),
        updatedAt: pastDate(5000),
      })
  );

  await assertSucceeds(
    backupDb
      .collection("ledgers")
      .doc(LEDGER_ID)
      .collection("receipts")
      .doc("qris_main")
      .set({
        assetId: "qris_main",
        imageBase64: "data_base64_valid_payload_1234567890",
        updatedBy: BACKUP_UID,
        createdAt: pastDate(4000),
        updatedAt: pastDate(4000),
      })
  );

  // Warga can read announcements & receipts (get only)
  await assertSucceeds(
    wargaDb.collection("ledgers").doc(LEDGER_ID).collection("announcements").get()
  );
  await assertSucceeds(
    wargaDb.collection("ledgers").doc(LEDGER_ID).collection("receipts").doc("qris_main").get()
  );

  // Warga CANNOT list receipts or create/delete announcements or receipts
  await assertFails(
    wargaDb.collection("ledgers").doc(LEDGER_ID).collection("receipts").get()
  );
  await assertFails(
    wargaDb
      .collection("ledgers")
      .doc(LEDGER_ID)
      .collection("announcements")
      .doc("ann_2")
      .set({
        id: "ann_2",
        title: "Fake Info",
        body: "Not allowed",
        category: "Info",
        pinned: false,
        authorName: "Warga",
        updatedBy: WARGA_UID,
        createdAt: pastDate(1000),
        updatedAt: pastDate(1000),
      })
  );
  await assertFails(
    wargaDb.collection("ledgers").doc(LEDGER_ID).collection("receipts").doc("qris_main").delete()
  );

  // Treasurer can update appUpdate with valid HTTPS Drive URL
  await assertSucceeds(
    backupDb
      .collection("ledgers")
      .doc(LEDGER_ID)
      .update({
        appUpdate: {
          latestVersionCode: 2,
          latestVersionName: "1.1",
          downloadUrl: "https://drive.google.com/file/d/abc123/view",
          releaseNotes: "Deteksi versi baru otomatis.",
          updatedAtMillis: Date.now(),
        },
        updatedAt: pastDate(900),
      })
  );

  // Non-HTTPS download URL blocked
  await assertFails(
    backupDb
      .collection("ledgers")
      .doc(LEDGER_ID)
      .update({
        appUpdate: {
          latestVersionCode: 2,
          latestVersionName: "1.1",
          downloadUrl: "http://insecure.example.com/app.apk",
          releaseNotes: "Bad URL",
          updatedAtMillis: Date.now(),
        },
        updatedAt: pastDate(800),
      })
  );

  // Warga CANNOT modify appUpdate
  await assertFails(
    wargaDb
      .collection("ledgers")
      .doc(LEDGER_ID)
      .update({
        appUpdate: {
          latestVersionCode: 99,
          latestVersionName: "9.9",
          downloadUrl: "https://evil.example.com/app.apk",
          releaseNotes: "Spoof",
          updatedAtMillis: Date.now(),
        },
        updatedAt: pastDate(700),
      })
  );
});

test("First-time Bendahara claim when ledger bootstrapped by Warga first", async () => {
  const wargaDb = testEnv.authenticatedContext(WARGA_UID).firestore();
  const treasurerDb = testEnv.authenticatedContext(TREASURER_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    wargaDb
      .collection("ledgers")
      .doc(LEDGER_ID)
      .set({
        title: "Kas Warga Blok D1",
        monthlyFee: 10000,
        treasurerUid: "",
        pinHash: "",
        pinSalt: "",
        pinConfigured: false,
        memberUids: [WARGA_UID],
        residents: DEFAULT_RESIDENTS,
        createdAt: created,
        updatedAt: created,
      })
  );

  await assertSucceeds(
    treasurerDb
      .collection("ledgers")
      .doc(LEDGER_ID)
      .update({
        treasurerUid: TREASURER_UID,
        treasurerEmail: "bendahara@example.com",
        pinHash: VALID_PIN_HASH,
        pinSalt: VALID_PIN_SALT,
        pinConfigured: true,
        memberUids: [WARGA_UID, TREASURER_UID],
        updatedAt: pastDate(1000),
      })
  );

  await assertFails(
    wargaDb
      .collection("ledgers")
      .doc(LEDGER_ID)
      .update({
        treasurerUid: WARGA_UID,
        pinHash: VALID_PIN_HASH,
        pinSalt: VALID_PIN_SALT,
        pinConfigured: true,
        updatedAt: pastDate(500),
      })
  );
});

test("Admin email spoofing blocked when email_verified is false; verified admin allowed", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("ledgers")
      .doc(LEDGER_ID)
      .set({
        title: "Kas Warga Blok D1",
        monthlyFee: 10000,
        treasurerUid: TREASURER_UID,
        pinHash: VALID_PIN_HASH,
        pinSalt: VALID_PIN_SALT,
        pinConfigured: true,
        memberUids: [TREASURER_UID],
        residents: DEFAULT_RESIDENTS,
        createdAt: pastDate(10000),
        updatedAt: pastDate(10000),
      });
  });

  const spoofedAdminDb = testEnv
    .authenticatedContext("spoof_uid", {
      email: ADMIN_EMAIL,
      email_verified: false,
    })
    .firestore();
  await assertFails(spoofedAdminDb.collection("ledgers").doc(LEDGER_ID).get());

  const realAdminDb = testEnv
    .authenticatedContext("real_admin_uid", {
      email: ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();
  await assertSucceeds(realAdminDb.collection("ledgers").doc(LEDGER_ID).get());
});

test("User session profile strict owner isolation and timestamp checks", async () => {
  const wargaDb = testEnv.authenticatedContext(WARGA_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();

  await assertSucceeds(
    wargaDb
      .collection("users")
      .doc(WARGA_UID)
      .set({
        userId: WARGA_UID,
        selectedRole: "warga",
        selectedHouseId: "D1-05",
        createdAt: pastDate(5000),
        updatedAt: pastDate(5000),
      })
  );

  await assertFails(
    wargaDb
      .collection("users")
      .doc(WARGA_UID)
      .update({
        selectedHouseId: "D1-06",
        updatedAt: new Date(Date.now() + 60000),
      })
  );

  await assertFails(outsiderDb.collection("users").doc(WARGA_UID).get());
});
