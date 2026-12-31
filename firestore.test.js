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

  // Student and Teacher cannot delete assignments; Admin can delete assignment and graded submission midway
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
  await assertFails(alice.collection("assignments").doc("asg_1").delete());
  await assertFails(teacher.collection("assignments").doc("asg_1").delete());
  await assertFails(alice.collection("submissions").doc("sub_asg_1_alice").delete());
  await assertSucceeds(adminDb().collection("submissions").doc("sub_asg_1_alice").delete());
  await assertSucceeds(adminDb().collection("assignments").doc("asg_1").delete());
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

test("Admin can create student IDs without email and manage/suspend/delete IDs", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const now = pastDate();
  const offlineId = "stu_1734960000000_ab12cd";

  // Non-admin student cannot create another student's profile
  await assertFails(
    alice.collection("users").doc(offlineId).set({
      userId: offlineId,
      uniqueId: "NYC-2026-AB12",
      displayName: "Ravi Kumar",
      email: "",
      role: "STUDENT",
      track: "COMPUTER",
      courseOrClass: "DCA",
      batch: "Morning 8 AM",
      idStatus: "ACTIVE",
      createdByAdmin: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Student self-signup cannot bypass email requirement or mark createdByAdmin/SUSPENDED
  await assertFails(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      uniqueId: "NYC-2026-1002",
      displayName: "Alice Mondal",
      email: "",
      role: "STUDENT",
      track: "COMPUTER",
      courseOrClass: "DCA",
      batch: "Morning 8 AM",
      idStatus: "ACTIVE",
      createdByAdmin: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      uniqueId: "NYC-2026-1002",
      displayName: "Alice Mondal",
      email: "alice@example.com",
      role: "STUDENT",
      track: "COMPUTER",
      courseOrClass: "DCA",
      batch: "Morning 8 AM",
      idStatus: "SUSPENDED",
      createdByAdmin: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin creates student ID with no email
  await assertSucceeds(
    adminDb().collection("users").doc(offlineId).set({
      userId: offlineId,
      uniqueId: "NYC-2026-AB12",
      displayName: "Ravi Kumar",
      email: "",
      role: "STUDENT",
      track: "COMPUTER",
      courseOrClass: "ADCA Diploma",
      batch: "Morning 8 AM",
      phone: "9876500000",
      guardianName: "S. Kumar",
      photoLocalUri: "",
      photoBase64: "",
      idStatus: "ACTIVE",
      createdByAdmin: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin updates student's uniqueId, status (SUSPENDED), email, and photo
  await assertSucceeds(
    adminDb().collection("users").doc(offlineId).update({
      uniqueId: "CCH-2026-ZZ99",
      track: "COACHING",
      idStatus: "SUSPENDED",
      email: "ravi.parent@example.com",
      photoBase64: "c3R1ZGVudF9waG90bw==",
      updatedAt: pastDate(500),
    })
  );

  // Admin cannot delete fails for non-admin student; succeeds for admin
  await assertFails(alice.collection("users").doc(offlineId).delete());
  await assertSucceeds(adminDb().collection("users").doc(offlineId).delete());
});

test("Dual enrollment (BOTH track) is permitted for students and admin while invalid tracks fail", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const now = pastDate();
  const dualOfflineId = "stu_1734960000001_both01";

  // Invalid track is rejected on student self-signup
  await assertFails(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      uniqueId: "NYB-2026-BAD1",
      displayName: "Alice Mondal",
      email: "alice@example.com",
      role: "STUDENT",
      track: "INVALID",
      courseOrClass: "ADCA + Class 10",
      batch: "Morning 8 AM",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Student self-signup with BOTH track succeeds
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      uniqueId: "NYB-2026-1001",
      displayName: "Alice Mondal",
      email: "alice@example.com",
      role: "STUDENT",
      track: "BOTH",
      courseOrClass: "ADCA + Class 10",
      batch: "Morning 8 AM",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Student cannot update track to an invalid value
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      track: "UNKNOWN",
      updatedAt: pastDate(500),
    })
  );

  // Student can switch track between COMPUTER and BOTH
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      track: "COMPUTER",
      updatedAt: pastDate(400),
    })
  );
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      track: "BOTH",
      courseOrClass: "ADCA + Class 10",
      updatedAt: pastDate(300),
    })
  );

  // Admin creates student ID without email with BOTH track
  await assertSucceeds(
    adminDb().collection("users").doc(dualOfflineId).set({
      userId: dualOfflineId,
      uniqueId: "NYB-2026-2002",
      displayName: "Suman Das",
      email: "",
      role: "STUDENT",
      track: "BOTH",
      courseOrClass: "DCA + Class 12",
      batch: "Evening 5 PM",
      idStatus: "ACTIVE",
      createdByAdmin: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin cannot update track to an invalid value
  await assertFails(
    adminDb().collection("users").doc(dualOfflineId).update({
      track: "INVALID",
      updatedAt: pastDate(200),
    })
  );

  // Admin updates student track from COACHING back to BOTH
  await assertSucceeds(
    adminDb().collection("users").doc(dualOfflineId).update({
      track: "COACHING",
      updatedAt: pastDate(150),
    })
  );
  await assertSucceeds(
    adminDb().collection("users").doc(dualOfflineId).update({
      track: "BOTH",
      courseOrClass: "ADCA + Class 12",
      updatedAt: pastDate(100),
    })
  );

  // Admin can publish materials targeted to BOTH
  await assertSucceeds(
    adminDb().collection("materials").doc("mat_both_1").set({
      title: "Combined Orientation Guide",
      subject: "Orientation",
      track: "BOTH",
      courseOrClass: "All Courses & Classes",
      description: "Guide for dual-enrolled students",
      contentBody: "Schedule for computer and coaching batches.",
      fileName: "orientation.txt",
      authorUid: ADMIN_UID,
      authorName: "Director",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Coaching chat: restricts access to Coaching/Both students & staff, validates images & role, enforces moderation", async () => {
  const now = pastDate();
  const compStudentUid = "student_comp_only";
  const coachStudentUid = "student_coach";
  const bothStudentUid = "student_both";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(compStudentUid).set({
      userId: compStudentUid,
      uniqueId: "NYC-2026-C001",
      displayName: "Comp Only",
      email: "comp@example.com",
      role: "STUDENT",
      track: "COMPUTER",
      courseOrClass: "ADCA",
      batch: "Morning 8 AM",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(coachStudentUid).set({
      userId: coachStudentUid,
      uniqueId: "CCH-2026-H001",
      displayName: "Coach Student",
      email: "coach@example.com",
      role: "STUDENT",
      track: "COACHING",
      courseOrClass: "Class 10",
      batch: "Evening 5 PM",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(bothStudentUid).set({
      userId: bothStudentUid,
      uniqueId: "NYB-2026-B001",
      displayName: "Dual Student",
      email: "dual@example.com",
      role: "STUDENT",
      track: "BOTH",
      courseOrClass: "DCA + Class 12",
      batch: "Evening 5 PM",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("staff").doc(TEACHER_UID).set({
      userId: TEACHER_UID,
      role: "TEACHER",
      assignedBy: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    });
  });

  const unauth = testEnv.unauthenticatedContext().firestore();
  const compStudent = testEnv.authenticatedContext(compStudentUid).firestore();
  const coachStudent = testEnv.authenticatedContext(coachStudentUid).firestore();
  const bothStudent = testEnv.authenticatedContext(bothStudentUid).firestore();
  const teacher = testEnv.authenticatedContext(TEACHER_UID).firestore();

  // Unauthenticated and Computer-only students are denied
  await assertFails(unauth.collection("coachingMessages").get());
  await assertFails(compStudent.collection("coachingMessages").get());
  await assertFails(
    compStudent.collection("coachingMessages").doc("msg_comp").set({
      roomId: "coaching",
      senderUid: compStudentUid,
      senderName: "Comp Only",
      senderUniqueId: "NYC-2026-C001",
      senderRole: "STUDENT",
      text: "Hello from computer track!",
      createdAt: now,
    })
  );

  // Coaching student cannot spoof ADMIN or TEACHER role
  await assertFails(
    coachStudent.collection("coachingMessages").doc("msg_spoof").set({
      roomId: "coaching",
      senderUid: coachStudentUid,
      senderName: "Coach Student",
      senderUniqueId: "CCH-2026-H001",
      senderRole: "ADMIN",
      text: "Fake admin notice",
      createdAt: now,
    })
  );
  await assertFails(
    coachStudent.collection("coachingMessages").doc("msg_spoof_t").set({
      roomId: "coaching",
      senderUid: coachStudentUid,
      senderName: "Coach Student",
      senderUniqueId: "CCH-2026-H001",
      senderRole: "TEACHER",
      text: "Fake teacher notice",
      createdAt: now,
    })
  );

  // Empty message (neither text nor image) rejected
  await assertFails(
    coachStudent.collection("coachingMessages").doc("msg_empty").set({
      roomId: "coaching",
      senderUid: coachStudentUid,
      senderName: "Coach Student",
      senderUniqueId: "CCH-2026-H001",
      senderRole: "STUDENT",
      createdAt: now,
    })
  );

  // Oversized imageBase64 rejected (> 450000 chars)
  await assertFails(
    coachStudent.collection("coachingMessages").doc("msg_big_img").set({
      roomId: "coaching",
      senderUid: coachStudentUid,
      senderName: "Coach Student",
      senderUniqueId: "CCH-2026-H001",
      senderRole: "STUDENT",
      imageBase64: "A".repeat(450001),
      imageFileName: "huge.jpg",
      imageMimeType: "image/jpeg",
      createdAt: now,
    })
  );

  // Coaching student sends text message -> succeeds
  await assertSucceeds(
    coachStudent.collection("coachingMessages").doc("msg_1").set({
      roomId: "coaching",
      senderUid: coachStudentUid,
      senderName: "Coach Student",
      senderUniqueId: "CCH-2026-H001",
      senderRole: "STUDENT",
      senderCourse: "Class 10",
      text: "Sir, please explain question 5 from Trigonometry.",
      createdAt: now,
    })
  );

  // Dual-enrolled student sends image-only message -> succeeds
  await assertSucceeds(
    bothStudent.collection("coachingMessages").doc("msg_2").set({
      roomId: "coaching",
      senderUid: bothStudentUid,
      senderName: "Dual Student",
      senderUniqueId: "NYB-2026-B001",
      senderRole: "STUDENT",
      senderCourse: "DCA + Class 12",
      imageBase64: "aW1hZ2VfZGF0YQ==",
      imageFileName: "whiteboard.jpg",
      imageMimeType: "image/jpeg",
      createdAt: now,
    })
  );

  // Teacher and Admin can list messages and send text + image messages with staff role
  await assertSucceeds(teacher.collection("coachingMessages").get());
  await assertSucceeds(
    teacher.collection("coachingMessages").doc("msg_3").set({
      roomId: "coaching",
      senderUid: TEACHER_UID,
      senderName: "Rahim Sir",
      senderUniqueId: "TCH-2026-T001",
      senderRole: "TEACHER",
      text: "Here is the solution steps!",
      imageBase64: "c29sdXRpb25fZGF0YQ==",
      imageFileName: "solution.jpg",
      imageMimeType: "image/jpeg",
      createdAt: now,
    })
  );
  await assertSucceeds(adminDb().collection("coachingMessages").get());
  await assertSucceeds(
    adminDb().collection("coachingMessages").doc("msg_4").set({
      roomId: "coaching",
      senderUid: ADMIN_UID,
      senderName: "Director Minhaj",
      senderUniqueId: "ADM-2026-0001",
      senderRole: "ADMIN",
      text: "Tomorrow's test starts at 4 PM sharp.",
      createdAt: now,
    })
  );

  // Updates are disallowed (immutable chat log)
  await assertFails(
    coachStudent.collection("coachingMessages").doc("msg_1").update({
      text: "Edited message",
    })
  );
  await assertFails(
    adminDb().collection("coachingMessages").doc("msg_1").update({
      text: "Edited by admin",
    })
  );

  // Dual student cannot delete Coaching student's message
  await assertFails(bothStudent.collection("coachingMessages").doc("msg_1").delete());

  // Student cannot spoof an official ANNOUNCEMENT card in chat
  await assertFails(
    coachStudent.collection("coachingMessages").doc("msg_fake_ann").set({
      roomId: "coaching",
      senderUid: coachStudentUid,
      senderName: "Coach Student",
      senderUniqueId: "CCH-2026-H001",
      senderRole: "STUDENT",
      text: "Holiday tomorrow!",
      messageType: "ANNOUNCEMENT",
      announcementTitle: "Fake Holiday",
      announcementPriority: "URGENT",
      announcementCategory: "HOLIDAY",
      createdAt: now,
    })
  );

  // Invalid messageType rejected even for admin
  await assertFails(
    adminDb().collection("coachingMessages").doc("msg_bad_type").set({
      roomId: "coaching",
      senderUid: ADMIN_UID,
      senderName: "Director Minhaj",
      senderUniqueId: "ADM-2026-0001",
      senderRole: "ADMIN",
      text: "Invalid type",
      messageType: "SYSTEM",
      createdAt: now,
    })
  );

  // Admin and Teacher can post official ANNOUNCEMENT cards into Chat
  await assertSucceeds(
    adminDb().collection("coachingMessages").doc("msg_ann_admin").set({
      roomId: "coaching",
      senderUid: ADMIN_UID,
      senderName: "Director Minhaj",
      senderUniqueId: "ADM-2026-0001",
      senderRole: "ADMIN",
      text: "Classes will remain closed on Friday for annual event.",
      messageType: "ANNOUNCEMENT",
      announcementTitle: "Annual Event Holiday",
      announcementPriority: "URGENT",
      announcementCategory: "HOLIDAY",
      createdAt: now,
    })
  );
  await assertSucceeds(
    teacher.collection("coachingMessages").doc("msg_ann_teacher").set({
      roomId: "coaching",
      senderUid: TEACHER_UID,
      senderName: "Rahim Sir",
      senderUniqueId: "TCH-2026-T001",
      senderRole: "TEACHER",
      text: "Bring your geometry boxes for Monday's mock test.",
      messageType: "ANNOUNCEMENT",
      announcementTitle: "Mock Test Reminder",
      announcementPriority: "NORMAL",
      announcementCategory: "EXAM",
      createdAt: now,
    })
  );

  // Author can delete own message, and Admin can delete any message
  await assertSucceeds(coachStudent.collection("coachingMessages").doc("msg_1").delete());
  await assertSucceeds(adminDb().collection("coachingMessages").doc("msg_2").delete());
});

test("Voice messages, chatPresence, chatSettings wallpaper, and cash fee payments", async () => {
  const now = pastDate();
  const compStudentUid = "voice_comp_only";
  const coachStudentUid = "voice_coach";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(compStudentUid).set({
      userId: compStudentUid,
      uniqueId: "NYC-2026-V001",
      displayName: "Comp Only",
      email: "vcomp@example.com",
      role: "STUDENT",
      track: "COMPUTER",
      courseOrClass: "ADCA",
      batch: "Morning 8 AM",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(coachStudentUid).set({
      userId: coachStudentUid,
      uniqueId: "CCH-2026-V002",
      displayName: "Coach Voice",
      email: "vcoach@example.com",
      role: "STUDENT",
      track: "COACHING",
      courseOrClass: "Class 10",
      batch: "Evening 5 PM",
      createdAt: now,
      updatedAt: now,
    });
  });

  const compStudent = testEnv.authenticatedContext(compStudentUid).firestore();
  const coachStudent = testEnv.authenticatedContext(coachStudentUid).firestore();

  // Coaching student can send valid voice message
  await assertSucceeds(
    coachStudent.collection("coachingMessages").doc("msg_voice_1").set({
      roomId: "coaching",
      senderUid: coachStudentUid,
      senderName: "Coach Voice",
      senderUniqueId: "CCH-2026-V002",
      senderRole: "STUDENT",
      messageType: "VOICE",
      audioBase64: "AAAAIGZ0eXBNNEEg",
      audioDurationSec: 8,
      audioMimeType: "audio/mp4",
      createdAt: now,
    })
  );

  // Oversized voice note rejected (> 450000 chars)
  await assertFails(
    coachStudent.collection("coachingMessages").doc("msg_voice_big").set({
      roomId: "coaching",
      senderUid: coachStudentUid,
      senderName: "Coach Voice",
      senderUniqueId: "CCH-2026-V002",
      senderRole: "STUDENT",
      messageType: "VOICE",
      audioBase64: "A".repeat(450001),
      audioDurationSec: 30,
      audioMimeType: "audio/mp4",
      createdAt: now,
    })
  );

  // Admin can delete any user's voice message
  await assertSucceeds(adminDb().collection("coachingMessages").doc("msg_voice_1").delete());

  // chatPresence: Computer-only denied; Coaching allowed for self only
  await assertFails(compStudent.collection("chatPresence").get());
  await assertFails(
    compStudent.collection("chatPresence").doc(compStudentUid).set({
      userId: compStudentUid,
      displayName: "Comp Only",
      role: "STUDENT",
      isOnline: true,
      isTyping: false,
      lastSeenAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    coachStudent.collection("chatPresence").doc(coachStudentUid).set({
      userId: coachStudentUid,
      displayName: "Coach Voice",
      role: "STUDENT",
      photoBase64: "dGh1bWI=",
      isOnline: true,
      isTyping: true,
      lastSeenAt: now,
      updatedAt: now,
    })
  );
  // Cannot spoof another user's presence doc
  await assertFails(
    coachStudent.collection("chatPresence").doc(ADMIN_UID).set({
      userId: ADMIN_UID,
      displayName: "Fake Admin",
      role: "ADMIN",
      isOnline: true,
      isTyping: false,
      lastSeenAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(coachStudent.collection("chatPresence").get());

  // chatSettings/coaching: Admin sets background, Coaching reads, Student/Computer write denied
  await assertFails(
    coachStudent.collection("chatSettings").doc("coaching").set({
      backgroundKey: "ROYAL_NAVY",
      backgroundImageBase64: "",
      updatedByUid: coachStudentUid,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    adminDb().collection("chatSettings").doc("coaching").set({
      backgroundKey: "ROYAL_NAVY",
      backgroundImageBase64: "",
      updatedByUid: ADMIN_UID,
      updatedAt: now,
    })
  );
  await assertSucceeds(coachStudent.collection("chatSettings").doc("coaching").get());
  await assertFails(compStudent.collection("chatSettings").doc("coaching").get());

  // Cash payment flow: student submits CASH pending; Admin marks PAID (CASH) and back to DUE (Unpaid)
  await assertSucceeds(
    coachStudent.collection("fees").doc("fee_cash_jan").set({
      studentUid: coachStudentUid,
      studentUniqueId: "CCH-2026-V002",
      studentName: "Coach Voice",
      track: "COACHING",
      title: "Monthly Tuition Fee",
      monthLabel: "Jan 2026",
      amountInr: 700,
      status: "PENDING_VERIFICATION",
      paymentMethod: "CASH",
      transactionRef: "CASH-AT-COUNTER",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    adminDb().collection("fees").doc("fee_cash_jan").update({
      status: "PAID",
      paymentMethod: "CASH",
      receiptNo: "RCP-2026-9999",
      transactionRef: "CASH-RECEIVED",
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(
    adminDb().collection("fees").doc("fee_cash_jan").update({
      status: "DUE",
      paymentMethod: "NONE",
      receiptNo: "",
      transactionRef: "",
      updatedAt: pastDate(200),
    })
  );
});

test("App release metadata (appConfig/latestRelease): signed-in get, admin-only write, HTTPS check", async () => {
  const now = pastDate();
  const unauth = testEnv.unauthenticatedContext().firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();

  // Unauthenticated cannot read or list
  await assertFails(unauth.collection("appConfig").doc("latestRelease").get());
  await assertFails(alice.collection("appConfig").get());

  // Student cannot write release metadata
  await assertFails(
    alice.collection("appConfig").doc("latestRelease").set({
      versionCode: 105,
      versionName: "1.1.5",
      downloadUrl: "https://github.com/1amminhaj/Nyclm/releases/latest/download/NYCLM-Portal.apk",
      releaseNotes: "Fake update",
      isForceUpdate: false,
      updatedByUid: ALICE_UID,
      updatedAt: now,
    })
  );

  // Admin cannot publish non-HTTPS download URL
  await assertFails(
    adminDb().collection("appConfig").doc("latestRelease").set({
      versionCode: 105,
      versionName: "1.1.5",
      downloadUrl: "http://example.com/app.apk",
      releaseNotes: "Insecure URL",
      isForceUpdate: false,
      updatedByUid: ADMIN_UID,
      updatedAt: now,
    })
  );

  // Admin cannot publish release to another doc ID
  await assertFails(
    adminDb().collection("appConfig").doc("otherConfig").set({
      versionCode: 105,
      versionName: "1.1.5",
      downloadUrl: "https://github.com/1amminhaj/Nyclm/releases/latest/download/NYCLM-Portal.apk",
      releaseNotes: "Wrong doc",
      isForceUpdate: false,
      updatedByUid: ADMIN_UID,
      updatedAt: now,
    })
  );

  // Admin publishes valid release metadata
  await assertSucceeds(
    adminDb().collection("appConfig").doc("latestRelease").set({
      versionCode: 105,
      versionName: "1.1.5",
      downloadUrl: "https://github.com/1amminhaj/Nyclm/releases/latest/download/NYCLM-Portal.apk",
      releaseNotes: "Consistent update signing and in-app updater!",
      isForceUpdate: false,
      updatedByUid: ADMIN_UID,
      updatedAt: now,
    })
  );

  // Signed-in student can read latestRelease doc
  await assertSucceeds(alice.collection("appConfig").doc("latestRelease").get());

  // Admin can update release metadata
  await assertSucceeds(
    adminDb().collection("appConfig").doc("latestRelease").update({
      versionCode: 106,
      versionName: "1.1.6",
      isForceUpdate: true,
      updatedByUid: ADMIN_UID,
      updatedAt: pastDate(1000),
    })
  );
});


