const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_minhaj";
const ADMIN_EMAIL = "sk.minhajul.8@gmail.com";
const TEACHER_UID = "teacher_rahim";
const ALICE_UID = "student_alice";
const BOB_UID = "student_bob";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

function adminDb() {
  return testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
}

function spoofedAdminDb() {
  return testEnv
    .authenticatedContext("spoof_user", { email: ADMIN_EMAIL, email_verified: false })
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

test("Unauthenticated users are denied across all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("materials").get());
  await assertFails(unauth.collection("assignments").get());
  await assertFails(unauth.collection("announcements").get());
  await assertFails(unauth.collection("submissions").where("studentUid", "==", ALICE_UID).get());
  await assertFails(unauth.collection("fees").where("studentUid", "==", ALICE_UID).get());
});

test("User profile: prevents self-role escalation, blocks extra id field, isolates PII", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const now = pastDate();

  // Self-assigned ADMIN fails
  await assertFails(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      uniqueId: "NYC-2026-1001",
      displayName: "Alice Mondal",
      email: "alice@example.com",
      role: "ADMIN",
      track: "COMPUTER",
      courseOrClass: "ADCA Diploma",
      batch: "Morning 8 AM",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Extra @DocumentId "id" key fails
  await assertFails(
    alice.collection("users").doc(ALICE_UID).set({
      id: ALICE_UID,
      userId: ALICE_UID,
      uniqueId: "NYC-2026-1001",
      displayName: "Alice Mondal",
      email: "alice@example.com",
      role: "STUDENT",
      track: "COMPUTER",
      courseOrClass: "ADCA Diploma",
      batch: "Morning 8 AM",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid student registration succeeds
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      uniqueId: "NYC-2026-1001",
      displayName: "Alice Mondal",
      email: "alice@example.com",
      role: "STUDENT",
      track: "COMPUTER",
      courseOrClass: "ADCA Diploma",
      batch: "Morning 8 AM",
      phone: "9876543210",
      guardianName: "R. Mondal",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner updates allowed fields
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      batch: "Evening 5 PM",
      updatedAt: pastDate(1000),
    })
  );

  // Owner cannot escalate own role
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      role: "TEACHER",
      updatedAt: pastDate(500),
    })
  );

  // Future timestamp rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      batch: "Noon 12 PM",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Bob cannot read Alice's profile or list users
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(bob.collection("users").get());

  // Spoofed unverified admin email cannot read Alice's profile or list users
  await assertFails(spoofedAdminDb().collection("users").doc(ALICE_UID).get());
  await assertFails(spoofedAdminDb().collection("users").get());

  // Verified admin can list and promote Alice to TEACHER
  await assertSucceeds(adminDb().collection("users").get());
  await assertSucceeds(
    adminDb().collection("users").doc(ALICE_UID).update({
      role: "TEACHER",
      updatedAt: pastDate(200),
    })
  );
  await assertSucceeds(
    adminDb().collection("staff").doc(ALICE_UID).set({
      userId: ALICE_UID,
      role: "TEACHER",
      assignedBy: ADMIN_UID,
      createdAt: pastDate(200),
      updatedAt: pastDate(200),
    })
  );
});

test("Verification documents: owner-isolated, no self-verify, staff can verify", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate();

  // Seed teacher marker
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("staff").doc(TEACHER_UID).set({
      userId: TEACHER_UID,
      role: "TEACHER",
      assignedBy: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    });
  });
  const teacher = testEnv.authenticatedContext(TEACHER_UID).firestore();

  // Student cannot self-verify Aadhaar
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("documents").doc("AADHAAR").set({
      studentUid: ALICE_UID,
      studentUniqueId: "NYC-2026-1001",
      docType: "AADHAAR",
      maskedIdNumber: "XXXX-XXXX-4521",
      fileName: "aadhaar_front.jpg",
      mimeType: "image/jpeg",
      fileSizeBytes: 245000,
      status: "VERIFIED",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid upload as PENDING succeeds
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("documents").doc("AADHAAR").set({
      studentUid: ALICE_UID,
      studentUniqueId: "NYC-2026-1001",
      docType: "AADHAAR",
      maskedIdNumber: "XXXX-XXXX-4521",
      fileName: "aadhaar_front.jpg",
      mimeType: "image/jpeg",
      fileSizeBytes: 245000,
      notes: "Clear scan",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner can list own documents
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("documents").get());

  // Bob cannot get or list Alice's documents
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("documents").doc("AADHAAR").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("documents").get());

  // Student cannot mark own document VERIFIED
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("documents").doc("AADHAAR").update({
      status: "VERIFIED",
      updatedAt: pastDate(1000),
    })
  );

  // Teacher can verify Alice's document
  await assertSucceeds(
    teacher.collection("users").doc(ALICE_UID).collection("documents").doc("AADHAAR").update({
      status: "VERIFIED",
      reviewerRemarks: "Matches ID card",
      updatedAt: pastDate(500),
    })
  );
});

test("Materials, assignments, submissions, and grading parity", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate();

  // Student cannot publish materials or assignments
  await assertFails(
    alice.collection("materials").doc("mat_1").set({
      title: "Fake Note",
      subject: "MS Excel",
      track: "COMPUTER",
      courseOrClass: "DCA",
      description: "Desc",
      contentBody: "Content",
      fileName: "note.txt",
      authorUid: ALICE_UID,
      authorName: "Alice",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin publishes material & assignment
  await assertSucceeds(
    adminDb().collection("materials").doc("mat_1").set({
      title: "MS Excel Formulas Guide",
      subject: "Spreadsheet",
      track: "COMPUTER",
      courseOrClass: "DCA",
      description: "Complete VLOOKUP and IF guide",
      contentBody: "Use =VLOOKUP(lookup_value, table_array, col_index_num, FALSE)",
      fileName: "excel_formulas.txt",
      authorUid: ADMIN_UID,
      authorName: "Director",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    adminDb().collection("assignments").doc("asg_1").set({
      title: "Monthly Budget Sheet",
      subject: "MS Excel",
      track: "COMPUTER",
      courseOrClass: "DCA",
      instructions: "Create a budget workbook with SUM, AVERAGE, and IF formulas.",
      dueDateText: "30 Dec 2026",
      maxMarks: 50,
      authorUid: ADMIN_UID,
      authorName: "Director",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Student can read materials and assignments
  await assertSucceeds(alice.collection("materials").get());
  await assertSucceeds(alice.collection("assignments").get());

  // Student submits assignment
  await assertSucceeds(
    alice.collection("submissions").doc("sub_asg_1_alice").set({
      assignmentId: "asg_1",
      assignmentTitle: "Monthly Budget Sheet",
      track: "COMPUTER",
      studentUid: ALICE_UID,
      studentUniqueId: "NYC-2026-1001",
      studentName: "Alice Mondal",
      answerText: "Completed budget sheet with formulas attached.",
      fileName: "budget_alice.xlsx",
      mimeType: "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
      fileSizeBytes: 34200,
      status: "SUBMITTED",
      maxMarks: 50,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Student cannot query unfiltered submissions
  await assertFails(alice.collection("submissions").get());
  // Student filtered query succeeds
  await assertSucceeds(alice.collection("submissions").where("studentUid", "==", ALICE_UID).get());
  // Bob cannot view Alice's submission
  await assertFails(bob.collection("submissions").doc("sub_asg_1_alice").get());
  // Student cannot self-grade
  await assertFails(
    alice.collection("submissions").doc("sub_asg_1_alice").update({
      status: "GRADED",
      marksObtained: 50,
      updatedAt: pastDate(500),
    })
  );

  // Admin grades submission
  await assertSucceeds(
    adminDb().collection("submissions").doc("sub_asg_1_alice").update({
      status: "GRADED",
      marksObtained: 46,
      feedback: "Excellent formula structure!",
      gradedByName: "Director",
      updatedAt: pastDate(300),
    })
  );
  // Admin cannot exceed maxMarks
  await assertFails(
    adminDb().collection("submissions").doc("sub_asg_1_alice").update({
      marksObtained: 80,
      updatedAt: pastDate(100),
    })
  );
});

test("Attendance, fees, and certificates enforce ownership and admin verification", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate();

  // Admin marks attendance
  await assertSucceeds(
    adminDb().collection("attendance").doc("2026-12-20_student_alice").set({
      studentUid: ALICE_UID,
      studentUniqueId: "NYC-2026-1001",
      studentName: "Alice Mondal",
      track: "COMPUTER",
      batch: "Morning 8 AM",
      dateKey: "2026-12-20",
      status: "PRESENT",
      markedByUid: ADMIN_UID,
      markedByName: "Director",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Student reads own attendance via filtered query only
  await assertSucceeds(alice.collection("attendance").where("studentUid", "==", ALICE_UID).get());
  await assertFails(alice.collection("attendance").get());
  await assertFails(bob.collection("attendance").doc("2026-12-20_student_alice").get());

  // Student submits online fee payment reference (pending verification)
  await assertSucceeds(
    alice.collection("fees").doc("fee_dec_alice").set({
      studentUid: ALICE_UID,
      studentUniqueId: "NYC-2026-1001",
      studentName: "Alice Mondal",
      track: "COMPUTER",
      title: "Monthly Tuition Fee",
      monthLabel: "Dec 2026",
      amountInr: 800,
      status: "PENDING_VERIFICATION",
      paymentMethod: "UPI",
      transactionRef: "UTR435678901234",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Student cannot self-mark fee PAID
  await assertFails(
    alice.collection("fees").doc("fee_fake").set({
      studentUid: ALICE_UID,
      studentUniqueId: "NYC-2026-1001",
      studentName: "Alice Mondal",
      track: "COMPUTER",
      title: "Monthly Tuition Fee",
      monthLabel: "Jan 2027",
      amountInr: 800,
      status: "PAID",
      paymentMethod: "UPI",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin verifies fee payment and issues receipt number
  await assertSucceeds(
    adminDb().collection("fees").doc("fee_dec_alice").update({
      status: "PAID",
      receiptNo: "RCP-2026-0041",
      updatedAt: pastDate(500),
    })
  );

  // Student cannot issue own certificate; admin can
  await assertFails(
    alice.collection("certificates").doc("cert_alice_1").set({
      studentUid: ALICE_UID,
      studentUniqueId: "NYC-2026-1001",
      studentName: "Alice Mondal",
      track: "COMPUTER",
      courseName: "ADCA Diploma",
      duration: "12 Months",
      grade: "A+",
      percentage: 92,
      certificateNo: "NYCLM-CERT-2026-01",
      issueDate: "20 Dec 2026",
      issuedByUid: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    adminDb().collection("certificates").doc("cert_alice_1").set({
      studentUid: ALICE_UID,
      studentUniqueId: "NYC-2026-1001",
      studentName: "Alice Mondal",
      track: "COMPUTER",
      courseName: "ADCA Diploma",
      duration: "12 Months",
      grade: "A+",
      percentage: 92,
      certificateNo: "NYCLM-CERT-2026-01",
      issueDate: "20 Dec 2026",
      issuedByUid: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(alice.collection("certificates").where("studentUid", "==", ALICE_UID).get());
  await assertFails(bob.collection("certificates").doc("cert_alice_1").get());
});

test("Profile photo, material file chunks, and payment screenshot rules", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const now = pastDate();

  // Create Alice's profile with valid photoBase64
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      uniqueId: "NYC-2026-1001",
      displayName: "Alice Mondal",
      email: "alice@example.com",
      role: "STUDENT",
      track: "COMPUTER",
      courseOrClass: "ADCA Diploma",
      batch: "Morning 8 AM",
      photoBase64: "dGVzdF9waG90bw==",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Oversized photoBase64 rejected (> 140000 chars)
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      photoBase64: "A".repeat(140001),
      updatedAt: pastDate(500),
    })
  );

  // Valid photoBase64 update succeeds
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      photoBase64: "bmV3X3Bob3Rv",
      updatedAt: pastDate(300),
    })
  );

  // Admin publishes study material with attachmentCount metadata
  await assertSucceeds(
    adminDb().collection("materials").doc("mat_pdf_1").set({
      title: "Excel PDF Handbook",
      subject: "Spreadsheet",
      track: "COMPUTER",
      courseOrClass: "DCA",
      description: "Attached handbook PDF",
      contentBody: "See attached PDF file.",
      fileName: "handbook.pdf",
      attachmentCount: 1,
      attachmentSummary: "handbook.pdf",
      authorUid: ADMIN_UID,
      authorName: "Director",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Student cannot upload file chunks to study material
  await assertFails(
    alice.collection("materials").doc("mat_pdf_1").collection("files").doc("att_0_c0").set({
      materialId: "mat_pdf_1",
      groupId: "att_0",
      fileName: "fake.pdf",
      mimeType: "application/pdf",
      sizeBytes: 1200,
      chunkIndex: 0,
      chunkCount: 1,
      dataBase64: "JVBERi0xLjQ=",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin uploads valid PDF chunk
  await assertSucceeds(
    adminDb().collection("materials").doc("mat_pdf_1").collection("files").doc("att_0_c0").set({
      materialId: "mat_pdf_1",
      groupId: "att_0",
      fileName: "handbook.pdf",
      mimeType: "application/pdf",
      sizeBytes: 1200,
      chunkIndex: 0,
      chunkCount: 1,
      dataBase64: "JVBERi0xLjQ=",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Signed-in student can read/list study material file chunks
  await assertSucceeds(alice.collection("materials").doc("mat_pdf_1").collection("files").get());

  // Updating an existing chunk is denied (immutable)
  await assertFails(
    adminDb().collection("materials").doc("mat_pdf_1").collection("files").doc("att_0_c0").update({
      dataBase64: "Y2hhbmdlZA==",
      updatedAt: pastDate(100),
    })
  );

  // Admin creates DUE fee for Alice
  await assertSucceeds(
    adminDb().collection("fees").doc("fee_due_1").set({
      studentUid: ALICE_UID,
      studentUniqueId: "NYC-2026-1001",
      studentName: "Alice Mondal",
      track: "COMPUTER",
      title: "Tuition Fee",
      monthLabel: "Jan 2027",
      amountInr: 800,
      status: "DUE",
      paymentMethod: "NONE",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Student submits oversized screenshotBase64 -> denied
  await assertFails(
    alice.collection("fees").doc("fee_due_1").update({
      status: "PENDING_VERIFICATION",
      paymentMethod: "UPI",
      transactionRef: "UTR123456",
      screenshotFileName: "receipt.jpg",
      screenshotMimeType: "image/jpeg",
      screenshotBase64: "B".repeat(450001),
      updatedAt: pastDate(200),
    })
  );

  // Student submits valid payment screenshot -> succeeds
  await assertSucceeds(
    alice.collection("fees").doc("fee_due_1").update({
      status: "PENDING_VERIFICATION",
      paymentMethod: "UPI",
      transactionRef: "SCREENSHOT-ATTACHED",
      screenshotFileName: "receipt.jpg",
      screenshotMimeType: "image/jpeg",
      screenshotBase64: "cGF5bWVudF9zY3JlZW5zaG90",
      updatedAt: pastDate(100),
    })
  );
});

