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
const ADMIN_UID = "admin_uid_0";
const ADMIN_EMAIL = "dlirih27@gmail.com";
const TREASURER_UID = "treasurer_uid_1";
const TREASURER_EMAIL = "bendahara@example.com";
const BACKUP_UID = "backup_uid_1";
const BACKUP_EMAIL = "cadangan@example.com";
const WARGA_UID = "warga_uid_2";
const WARGA_EMAIL = "warga5@example.com";
const WARGA2_UID = "warga2_uid_4";
const WARGA2_EMAIL = "warga8@example.com";
const OUTSIDER_UID = "outsider_uid_3";
const OUTSIDER_EMAIL = "outsider@example.com";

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

function authedDb(uid, email, emailVerified = true) {
  return testEnv
    .authenticatedContext(uid, {
      email,
      email_verified: emailVerified,
    })
    .firestore();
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

test("Unauthenticated user cannot read or write any collection including accessRequests", async () => {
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
  await assertFails(
    unauthDb.collection("ledgers").doc(LEDGER_ID).collection("tenants").get()
  );
  await assertFails(unauthDb.collection("users").doc(WARGA_UID).get());
  await assertFails(unauthDb.collection("accessRequests").doc(WARGA_UID).get());
  await assertFails(unauthDb.collection("accessRequests").get());
});

test("Only Admin can bootstrap ledger, and non-treasurers cannot self-join or claim Bendahara", async () => {
  const adminDb = authedDb(ADMIN_UID, ADMIN_EMAIL);
  const wargaDb = authedDb(WARGA_UID, WARGA_EMAIL);
  const outsiderDb = authedDb(OUTSIDER_UID, OUTSIDER_EMAIL);
  const created = pastDate(10000);

  // Non-admin CANNOT create ledger or read uncreated ledger
  await assertFails(wargaDb.collection("ledgers").doc(LEDGER_ID).get());
  await assertFails(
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

  // Admin CAN create initial ledger
  await assertSucceeds(
    adminDb
      .collection("ledgers")
      .doc(LEDGER_ID)
      .set({
        title: "Kas Warga Blok D1",
        monthlyFee: 10000,
        treasurerUid: "",
        treasurerEmail: ADMIN_EMAIL,
        backupTreasurerEmails: [BACKUP_EMAIL],
        pinHash: "",
        pinSalt: "",
        pinConfigured: false,
        memberUids: [ADMIN_UID],
        residents: DEFAULT_RESIDENTS,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Non-treasurer CANNOT self-join memberUids
  await assertFails(
    wargaDb
      .collection("ledgers")
      .doc(LEDGER_ID)
      .update({
        memberUids: [ADMIN_UID, WARGA_UID],
        updatedAt: pastDate(4000),
      })
  );

  // Outsider CANNOT claim first-time Bendahara (Action B)
  await assertFails(
    outsiderDb
      .collection("ledgers")
      .doc(LEDGER_ID)
      .update({
        treasurerUid: OUTSIDER_UID,
        treasurerEmail: OUTSIDER_EMAIL,
        pinHash: VALID_PIN_HASH,
        pinSalt: VALID_PIN_SALT,
        pinConfigured: true,
        memberUids: [ADMIN_UID, OUTSIDER_UID],
        updatedAt: pastDate(3000),
      })
  );

  // Listed backup treasurer CAN claim first-time Bendahara
  const backupDb = authedDb(BACKUP_UID, BACKUP_EMAIL);
  await assertSucceeds(
    backupDb
      .collection("ledgers")
      .doc(LEDGER_ID)
      .update({
        treasurerUid: BACKUP_UID,
        treasurerEmail: BACKUP_EMAIL,
        pinHash: VALID_PIN_HASH,
        pinSalt: VALID_PIN_SALT,
        pinConfigured: true,
        memberUids: [ADMIN_UID, BACKUP_UID],
        updatedAt: pastDate(2000),
      })
  );
});

test("AccessRequest approval workflow, strict unapproved read block, and owner-bound phone editing", async () => {
  const adminDb = authedDb(ADMIN_UID, ADMIN_EMAIL);
  const wargaDb = authedDb(WARGA_UID, WARGA_EMAIL);
  const warga2Db = authedDb(WARGA2_UID, WARGA2_EMAIL);
  const outsiderDb = authedDb(OUTSIDER_UID, OUTSIDER_EMAIL);
  const created = pastDate(10000);

  await assertSucceeds(
    adminDb
      .collection("ledgers")
      .doc(LEDGER_ID)
      .set({
        title: "Kas Warga Blok D1",
        monthlyFee: 10000,
        treasurerUid: ADMIN_UID,
        treasurerEmail: ADMIN_EMAIL,
        treasurerName: "Bendahara D1",
        pinHash: VALID_PIN_HASH,
        pinSalt: VALID_PIN_SALT,
        pinConfigured: true,
        memberUids: [ADMIN_UID],
        residents: DEFAULT_RESIDENTS,
        createdAt: created,
        updatedAt: created,
      })
  );

  await assertSucceeds(
    adminDb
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
        updatedBy: ADMIN_UID,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Unapproved warga CANNOT read ledger, years, or list accessRequests
  await assertFails(wargaDb.collection("ledgers").doc(LEDGER_ID).get());
  await assertFails(
    wargaDb.collection("ledgers").doc(LEDGER_ID).collection("years").doc("2026").get()
  );
  await assertFails(wargaDb.collection("accessRequests").get());

  // Unapproved warga CANNOT self-approve an accessRequest or use invalid house ID
  await assertFails(
    wargaDb
      .collection("accessRequests")
      .doc(WARGA_UID)
      .set({
        userId: WARGA_UID,
        requesterEmail: WARGA_EMAIL,
        requesterName: "Vero",
        requestedHouseId: "D1-05",
        status: "approved",
        createdAt: pastDate(5000),
        updatedAt: pastDate(5000),
      })
  );
  await assertFails(
    wargaDb
      .collection("accessRequests")
      .doc(WARGA_UID)
      .set({
        userId: WARGA_UID,
        requesterEmail: WARGA_EMAIL,
        requesterName: "Vero",
        requestedHouseId: "D1-99",
        status: "pending",
        createdAt: pastDate(5000),
        updatedAt: pastDate(5000),
      })
  );

  // Resident submits valid pending access request
  await assertSucceeds(
    wargaDb
      .collection("accessRequests")
      .doc(WARGA_UID)
      .set({
        userId: WARGA_UID,
        requesterEmail: WARGA_EMAIL,
        requesterName: "Vero",
        requestedHouseId: "D1-05",
        status: "pending",
        createdAt: pastDate(5000),
        updatedAt: pastDate(5000),
      })
  );

  // Resident CANNOT read someone else's access request
  await assertFails(outsiderDb.collection("accessRequests").doc(WARGA_UID).get());

  // Resident CANNOT self-promote pending -> approved
  await assertFails(
    wargaDb
      .collection("accessRequests")
      .doc(WARGA_UID)
      .update({
        status: "approved",
        reviewedBy: WARGA_UID,
        updatedAt: pastDate(3000),
      })
  );

  // Admin/Bendahara lists requests and approves WARGA_UID for D1-05 and WARGA2_UID for D1-08
  await assertSucceeds(adminDb.collection("accessRequests").get());
  await assertSucceeds(
    adminDb
      .collection("ledgers")
      .doc(LEDGER_ID)
      .update({
        memberUids: [ADMIN_UID, WARGA_UID, WARGA2_UID],
        houseOwnerUids: { "D1-05": WARGA_UID, "D1-08": WARGA2_UID },
        houseOwnerEmails: { "D1-05": WARGA_EMAIL, "D1-08": WARGA2_EMAIL },
        updatedAt: pastDate(3500),
      })
  );
  await assertSucceeds(
    adminDb
      .collection("accessRequests")
      .doc(WARGA_UID)
      .update({
        status: "approved",
        approvedHouseId: "D1-05",
        reviewNote: "",
        reviewedBy: ADMIN_UID,
        updatedAt: pastDate(3400),
      })
  );

  // Now approved WARGA_UID CAN read ledger & year summary
  await assertSucceeds(wargaDb.collection("ledgers").doc(LEDGER_ID).get());
  await assertSucceeds(
    wargaDb.collection("ledgers").doc(LEDGER_ID).collection("years").doc("2026").get()
  );

  // Approved WARGA_UID CAN update ONLY their assigned house (D1-05) phone
  await assertSucceeds(
    wargaDb
      .collection("ledgers")
      .doc(LEDGER_ID)
      .update({
        residentPhones: { "D1-05": "081234567890" },
        phoneEditHouseId: "D1-05",
        updatedAt: pastDate(3000),
      })
  );

  // Approved WARGA_UID CANNOT edit an UNCLAIMED house (D1-01) phone!
  await assertFails(
    wargaDb
      .collection("ledgers")
      .doc(LEDGER_ID)
      .update({
        residentPhones: { "D1-05": "081234567890", "D1-01": "08999999999" },
        phoneEditHouseId: "D1-01",
        updatedAt: pastDate(2500),
      })
  );

  // Approved WARGA_UID CANNOT tamper with houseOwnerUids
  await assertFails(
    wargaDb
      .collection("ledgers")
      .doc(LEDGER_ID)
      .update({
        residentPhones: { "D1-01": "08999999999" },
        houseOwnerUids: { "D1-05": WARGA_UID, "D1-01": WARGA_UID },
        phoneEditHouseId: "D1-01",
        updatedAt: pastDate(2400),
      })
  );

  // Another approved resident (WARGA2_UID) CANNOT edit WARGA_UID's D1-05 phone
  await assertFails(
    warga2Db
      .collection("ledgers")
      .doc(LEDGER_ID)
      .update({
        residentPhones: { "D1-05": "080000000000" },
        phoneEditHouseId: "D1-05",
        updatedAt: pastDate(2000),
      })
  );

  // Approved resident CANNOT edit kas data, years, or config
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

  // Legacy UID inside memberUids WITHOUT houseOwnerUids entry is STILL blocked!
  await assertSucceeds(
    adminDb
      .collection("ledgers")
      .doc(LEDGER_ID)
      .update({
        memberUids: [ADMIN_UID, WARGA_UID, WARGA2_UID, OUTSIDER_UID],
        updatedAt: pastDate(1500),
      })
  );
  await assertFails(outsiderDb.collection("ledgers").doc(LEDGER_ID).get());
});

test("Backup treasurer access, receipts, announcements, and appUpdate enforcement", async () => {
  const adminDb = authedDb(ADMIN_UID, ADMIN_EMAIL);
  const backupDb = authedDb(BACKUP_UID, BACKUP_EMAIL);
  const wargaDb = authedDb(WARGA_UID, WARGA_EMAIL);
  const unverifiedWargaDb = authedDb(WARGA_UID, WARGA_EMAIL, false);
  const created = pastDate(10000);

  await assertSucceeds(
    adminDb
      .collection("ledgers")
      .doc(LEDGER_ID)
      .set({
        title: "Kas Warga Blok D1",
        monthlyFee: 10000,
        treasurerUid: ADMIN_UID,
        treasurerEmail: ADMIN_EMAIL,
        backupTreasurerEmails: [BACKUP_EMAIL],
        backupTreasurerUids: [],
        pinHash: VALID_PIN_HASH,
        pinSalt: VALID_PIN_SALT,
        pinConfigured: true,
        memberUids: [ADMIN_UID, WARGA_UID],
        houseOwnerUids: { "D1-05": WARGA_UID },
        houseOwnerEmails: { "D1-05": WARGA_EMAIL },
        residents: DEFAULT_RESIDENTS,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Unverified email resident blocked
  await assertFails(unverifiedWargaDb.collection("ledgers").doc(LEDGER_ID).get());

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

  // Approved warga can read announcements & receipts (get only)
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
          latestVersionCode: 3,
          latestVersionName: "1.2",
          downloadUrl: "https://drive.google.com/file/d/abc123/view",
          releaseNotes: "Login warga terverifikasi email dan persetujuan Bendahara.",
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
          latestVersionCode: 3,
          latestVersionName: "1.2",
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

  const spoofedAdminDb = authedDb("spoof_uid", ADMIN_EMAIL, false);
  await assertFails(spoofedAdminDb.collection("ledgers").doc(LEDGER_ID).get());

  const realAdminDb = authedDb("real_admin_uid", ADMIN_EMAIL, true);
  await assertSucceeds(realAdminDb.collection("ledgers").doc(LEDGER_ID).get());
});

test("User session profile strict owner isolation and timestamp checks", async () => {
  const wargaDb = authedDb(WARGA_UID, WARGA_EMAIL);
  const outsiderDb = authedDb(OUTSIDER_UID, OUTSIDER_EMAIL);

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

test("House tenant history subcollection allows member reads and treasurer-only writes with strict validation", async () => {
  const adminDb = authedDb(ADMIN_UID, ADMIN_EMAIL);
  const backupDb = authedDb(BACKUP_UID, BACKUP_EMAIL);
  const wargaDb = authedDb(WARGA_UID, WARGA_EMAIL);
  const outsiderDb = authedDb(OUTSIDER_UID, OUTSIDER_EMAIL);
  const created = pastDate(10000);

  await assertSucceeds(
    adminDb
      .collection("ledgers")
      .doc(LEDGER_ID)
      .set({
        title: "Kas Warga Blok D1",
        monthlyFee: 10000,
        treasurerUid: ADMIN_UID,
        treasurerEmail: ADMIN_EMAIL,
        backupTreasurerEmails: [BACKUP_EMAIL],
        pinHash: VALID_PIN_HASH,
        pinSalt: VALID_PIN_SALT,
        pinConfigured: true,
        memberUids: [ADMIN_UID, WARGA_UID],
        houseOwnerUids: { "D1-05": WARGA_UID },
        houseOwnerEmails: { "D1-05": WARGA_EMAIL },
        residents: DEFAULT_RESIDENTS,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Treasurer creates valid tenant history record
  await assertSucceeds(
    backupDb
      .collection("ledgers")
      .doc(LEDGER_ID)
      .collection("tenants")
      .doc("ten_1")
      .set({
        id: "ten_1",
        houseId: "D1-05",
        residentName: "Budi Lama",
        phone: "081234567890",
        previousEmail: "budi@example.com",
        periodLabel: "Jan–Sep 2026",
        status: "ended",
        movedInMillis: 0,
        movedOutMillis: Date.now() - 10000,
        note: "Pindah kerja luar kota",
        updatedBy: BACKUP_UID,
        createdAt: pastDate(5000),
        updatedAt: pastDate(5000),
      })
  );

  // Invalid houseId rejected even for treasurer
  await assertFails(
    adminDb
      .collection("ledgers")
      .doc(LEDGER_ID)
      .collection("tenants")
      .doc("ten_bad")
      .set({
        id: "ten_bad",
        houseId: "D1-99",
        residentName: "Invalid House",
        phone: "",
        previousEmail: "",
        periodLabel: "",
        status: "ended",
        movedInMillis: 0,
        movedOutMillis: Date.now(),
        note: "",
        updatedBy: ADMIN_UID,
        createdAt: pastDate(4000),
        updatedAt: pastDate(4000),
      })
  );

  // Approved warga CAN list/get tenant history, CANNOT write or delete
  await assertSucceeds(
    wargaDb.collection("ledgers").doc(LEDGER_ID).collection("tenants").get()
  );
  await assertSucceeds(
    wargaDb.collection("ledgers").doc(LEDGER_ID).collection("tenants").doc("ten_1").get()
  );
  await assertFails(
    wargaDb
      .collection("ledgers")
      .doc(LEDGER_ID)
      .collection("tenants")
      .doc("ten_warga")
      .set({
        id: "ten_warga",
        houseId: "D1-05",
        residentName: "Spoof",
        phone: "",
        previousEmail: "",
        periodLabel: "",
        status: "ended",
        movedInMillis: 0,
        movedOutMillis: Date.now(),
        note: "",
        updatedBy: WARGA_UID,
        createdAt: pastDate(2000),
        updatedAt: pastDate(2000),
      })
  );
  await assertFails(
    wargaDb.collection("ledgers").doc(LEDGER_ID).collection("tenants").doc("ten_1").delete()
  );

  // Outsider CANNOT list or read tenant history
  await assertFails(
    outsiderDb.collection("ledgers").doc(LEDGER_ID).collection("tenants").get()
  );

  // Treasurer CAN delete tenant history
  await assertSucceeds(
    adminDb.collection("ledgers").doc(LEDGER_ID).collection("tenants").doc("ten_1").delete()
  );
});

test("appMeta/notifications allows verified users to read, restricts writes to Bendahara", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const adminDb = authedDb(ADMIN_UID, ADMIN_EMAIL);
  const wargaDb = authedDb(WARGA_UID, WARGA_EMAIL);

  await assertFails(unauthDb.collection("appMeta").doc("notifications").get());
  await assertFails(adminDb.collection("appMeta").get());

  await assertFails(
    wargaDb.collection("appMeta").doc("notifications").set({
      ntfyEnabled: true,
      ntfyTopic: "kas-blok-d1-test1234",
      updatedBy: WARGA_UID,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );

  await assertSucceeds(
    adminDb.collection("appMeta").doc("notifications").set({
      ntfyEnabled: true,
      ntfyTopic: "kas-blok-d1-test1234",
      updatedBy: ADMIN_UID,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );

  await assertSucceeds(wargaDb.collection("appMeta").doc("notifications").get());
  await assertFails(adminDb.collection("appMeta").doc("notifications").delete());
});

test("appMeta/publicSummary allows unauthenticated get ONLY, writes restricted to Bendahara", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const adminDb = authedDb(ADMIN_UID, ADMIN_EMAIL);
  const wargaDb = authedDb(WARGA_UID, WARGA_EMAIL);
  const created = pastDate(5000);

  // Warga and unauth CANNOT write publicSummary
  await assertFails(
    unauthDb.collection("appMeta").doc("publicSummary").set({
      currentBalance: 1000000,
      currentYear: 2026,
      updatedBy: "anon",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    wargaDb.collection("appMeta").doc("publicSummary").set({
      currentBalance: 1000000,
      currentYear: 2026,
      updatedBy: WARGA_UID,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Admin/Bendahara CAN create and update publicSummary
  await assertSucceeds(
    adminDb.collection("appMeta").doc("publicSummary").set({
      currentBalance: 2450000,
      currentYear: 2026,
      updatedBy: ADMIN_UID,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Unauthenticated user CAN get publicSummary, CANNOT list appMeta or get notifications
  await assertSucceeds(unauthDb.collection("appMeta").doc("publicSummary").get());
  await assertFails(unauthDb.collection("appMeta").get());
  await assertFails(unauthDb.collection("appMeta").doc("notifications").get());
  await assertFails(adminDb.collection("appMeta").doc("publicSummary").delete());
});

test("houseRegistrations instant registration supports multiple emails per house, ledger read, phone edit, and Bendahara full control", async () => {
  const adminDb = authedDb(ADMIN_UID, ADMIN_EMAIL);
  const wargaDb = authedDb(WARGA_UID, WARGA_EMAIL);
  const warga2Db = authedDb(WARGA2_UID, WARGA2_EMAIL);
  const unverifiedDb = authedDb(OUTSIDER_UID, OUTSIDER_EMAIL, false);
  const created = pastDate(10000);

  await assertSucceeds(
    adminDb
      .collection("ledgers")
      .doc(LEDGER_ID)
      .set({
        title: "Kas Warga Blok D1",
        monthlyFee: 10000,
        treasurerUid: ADMIN_UID,
        treasurerEmail: ADMIN_EMAIL,
        pinHash: VALID_PIN_HASH,
        pinSalt: VALID_PIN_SALT,
        pinConfigured: true,
        memberUids: [ADMIN_UID],
        residents: DEFAULT_RESIDENTS,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Unverified email CANNOT self-register
  await assertFails(
    unverifiedDb.collection("houseRegistrations").doc(OUTSIDER_UID).set({
      userId: OUTSIDER_UID,
      email: OUTSIDER_EMAIL,
      residentName: "Unverified",
      houseId: "D1-05",
      status: "active",
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );

  // Resident CANNOT list directory or self-register with another email
  await assertFails(wargaDb.collection("houseRegistrations").get());
  await assertFails(
    wargaDb.collection("houseRegistrations").doc(WARGA_UID).set({
      userId: WARGA_UID,
      email: "spoof@example.com",
      residentName: "Vero",
      houseId: "D1-05",
      status: "active",
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );

  // Two verified Google accounts CAN both register to the same house D1-05 immediately
  await assertSucceeds(
    wargaDb.collection("houseRegistrations").doc(WARGA_UID).set({
      userId: WARGA_UID,
      email: WARGA_EMAIL,
      residentName: "Vero",
      houseId: "D1-05",
      status: "active",
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );
  await assertSucceeds(
    warga2Db.collection("houseRegistrations").doc(WARGA2_UID).set({
      userId: WARGA2_UID,
      email: WARGA2_EMAIL,
      residentName: "Keluarga Vero",
      houseId: "D1-05",
      status: "active",
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );

  // Both registered accounts can immediately read the ledger and update ONLY D1-05 phone
  await assertSucceeds(wargaDb.collection("ledgers").doc(LEDGER_ID).get());
  await assertSucceeds(warga2Db.collection("ledgers").doc(LEDGER_ID).get());
  await assertSucceeds(
    warga2Db.collection("ledgers").doc(LEDGER_ID).update({
      residentPhones: { "D1-05": "081234567890" },
      phoneEditHouseId: "D1-05",
      updatedAt: pastDate(3000),
    })
  );
  await assertFails(
    warga2Db.collection("ledgers").doc(LEDGER_ID).update({
      residentPhones: { "D1-05": "081234567890", "D1-06": "08999999999" },
      phoneEditHouseId: "D1-06",
      updatedAt: pastDate(2500),
    })
  );

  // Bendahara CAN list all registered emails and reassign house / block a user
  await assertSucceeds(adminDb.collection("houseRegistrations").get());
  await assertSucceeds(
    adminDb.collection("houseRegistrations").doc(WARGA2_UID).update({
      houseId: "D1-08",
      status: "blocked",
      note: "Akun dipindah & diblokir",
      updatedBy: ADMIN_UID,
      updatedAt: pastDate(2000),
    })
  );

  // Blocked resident CANNOT read ledger and CANNOT self-unblock
  await assertFails(warga2Db.collection("ledgers").doc(LEDGER_ID).get());
  await assertFails(
    warga2Db.collection("houseRegistrations").doc(WARGA2_UID).update({
      status: "active",
      updatedAt: pastDate(1000),
    })
  );

  // Bendahara CAN delete registration
  await assertSucceeds(adminDb.collection("houseRegistrations").doc(WARGA2_UID).delete());
});

