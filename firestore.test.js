const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_uid_01";
const ADMIN_EMAIL = "khethukuthula10thabede@gmail.com";
const TEACHER_UID = "teacher_uid_01";
const TEACHER_EMAIL = "teacher1@inkabimath.org";
const STUDENT_UID = "student_uid_01";
const STUDENT_EMAIL = "student1@inkabimath.org";
const OTHER_STUDENT_UID = "student_uid_02";
const CLASS_REP_UID = "classrep_uid_01";
const CLASS_REP_EMAIL = "rep1@inkabimath.org";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function nowMinus(ms = 2000) {
  return new Date(Date.now() - ms);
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

function adminCtx() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
}

function spoofedAdminCtx() {
  return testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  });
}

function teacherCtx() {
  return testEnv.authenticatedContext(TEACHER_UID, {
    email: TEACHER_EMAIL,
    email_verified: true,
  });
}

function studentCtx() {
  return testEnv.authenticatedContext(STUDENT_UID, {
    email: STUDENT_EMAIL,
    email_verified: true,
  });
}

function otherStudentCtx() {
  return testEnv.authenticatedContext(OTHER_STUDENT_UID, {
    email: "student2@inkabimath.org",
    email_verified: true,
  });
}

function classRepCtx() {
  return testEnv.authenticatedContext(CLASS_REP_UID, {
    email: CLASS_REP_EMAIL,
    email_verified: true,
  });
}

test("Unauthenticated users cannot read or write any core collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").get());
  await assertFails(db.collection("classrooms").get());
  await assertFails(db.collection("competitions").get());
  await assertFails(db.collection("messages").get());
  await assertFails(db.collection("settings").doc("platform").get());
  await assertFails(db.collection("activity_logs").get());
});

test("Email spoofing test: unverified email matching admin is denied", async () => {
  const db = spoofedAdminCtx().firestore();
  const ts = nowMinus();
  await assertFails(
    db.collection("admins").doc("spoof_uid").set({
      uid: "spoof_uid",
      email: ADMIN_EMAIL,
      createdAt: ts,
    })
  );
  await assertFails(db.collection("users").get());
});

test("Protected bootstrap admin can register admin record, user profile, invites, and settings", async () => {
  const db = adminCtx().firestore();
  const ts = nowMinus();

  await assertSucceeds(
    db.collection("admins").doc(ADMIN_UID).set({
      uid: ADMIN_UID,
      email: ADMIN_EMAIL,
      createdAt: ts,
    })
  );

  await assertSucceeds(
    db.collection("users").doc(ADMIN_UID).set({
      uid: ADMIN_UID,
      email: ADMIN_EMAIL,
      username: "inkabi_admin",
      fullName: "Inkabi Administrator",
      role: "ADMIN",
      active: true,
      locked: false,
      failedAttempts: 0,
      registeredDeviceId: "",
      registeredDeviceName: "",
      assignedClassIds: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    db.collection("invites").doc(STUDENT_EMAIL).set({
      email: STUDENT_EMAIL,
      username: "student_23",
      fullName: "Thabo Mokoena",
      role: "STUDENT",
      assignedClassIds: ["cls_12a"],
      active: true,
      createdByUid: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    db.collection("settings").doc("platform").set({
      platformName: "INKABI MATHEMATICS 23RD",
      slogan: "Sinqobile Sisazonqoba Futhi!!!",
      motto: "Educate • Learn • Excel",
      allowStudentJoinRequests: true,
      maxFailedAttempts: 7,
      requireDeviceBinding: true,
      supportContact: ADMIN_EMAIL,
      updatedAt: ts,
    })
  );
});

test("Self role escalation and uninvited account creation are blocked", async () => {
  const ts = nowMinus();
  const studentDb = studentCtx().firestore();

  // No invite -> cannot create user doc
  await assertFails(
    studentDb.collection("users").doc(STUDENT_UID).set({
      uid: STUDENT_UID,
      email: STUDENT_EMAIL,
      username: "hacker",
      fullName: "Fake Admin",
      role: "ADMIN",
      active: true,
      locked: false,
      failedAttempts: 0,
      registeredDeviceId: "",
      registeredDeviceName: "",
      assignedClassIds: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Admin invites as STUDENT
  await adminCtx().firestore().collection("invites").doc(STUDENT_EMAIL).set({
    email: STUDENT_EMAIL,
    username: "student_23",
    fullName: "Thabo Mokoena",
    role: "STUDENT",
    assignedClassIds: ["cls_12a"],
    active: true,
    createdByUid: ADMIN_UID,
    createdAt: ts,
    updatedAt: ts,
  });

  // Attempting to register as TEACHER instead of STUDENT fails
  await assertFails(
    studentDb.collection("users").doc(STUDENT_UID).set({
      uid: STUDENT_UID,
      email: STUDENT_EMAIL,
      username: "student_23",
      fullName: "Thabo Mokoena",
      role: "TEACHER",
      active: true,
      locked: false,
      failedAttempts: 0,
      registeredDeviceId: "",
      registeredDeviceName: "",
      assignedClassIds: ["cls_12a"],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Registering with exact invited role & username succeeds
  await assertSucceeds(
    studentDb.collection("users").doc(STUDENT_UID).set({
      uid: STUDENT_UID,
      email: STUDENT_EMAIL,
      username: "student_23",
      fullName: "Thabo Mokoena",
      role: "STUDENT",
      active: true,
      locked: false,
      failedAttempts: 0,
      registeredDeviceId: "",
      registeredDeviceName: "",
      assignedClassIds: ["cls_12a"],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Shadow update with extra field or role change fails
  await assertFails(
    studentDb.collection("users").doc(STUDENT_UID).update({
      role: "ADMIN",
      updatedAt: nowMinus(500),
    })
  );
  await assertFails(
    studentDb.collection("users").doc(STUDENT_UID).update({
      isVerified: true,
      updatedAt: nowMinus(500),
    })
  );
});

test("Single active device registration and 7-attempt lockout enforcement", async () => {
  const ts = nowMinus(10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(STUDENT_UID).set({
      uid: STUDENT_UID,
      email: STUDENT_EMAIL,
      username: "student_23",
      fullName: "Thabo Mokoena",
      role: "STUDENT",
      active: true,
      locked: false,
      failedAttempts: 6,
      registeredDeviceId: "",
      registeredDeviceName: "",
      assignedClassIds: ["cls_12a"],
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const studentDb = studentCtx().firestore();

  // First device binding succeeds
  await assertSucceeds(
    studentDb.collection("users").doc(STUDENT_UID).update({
      registeredDeviceId: "device-uuid-samsung-a55",
      registeredDeviceName: "Samsung SM-A556E",
      updatedAt: nowMinus(5000),
    })
  );

  // Second device overwrite by student MUST fail
  await assertFails(
    studentDb.collection("users").doc(STUDENT_UID).update({
      registeredDeviceId: "device-uuid-other-phone",
      registeredDeviceName: "Other Device",
      updatedAt: nowMinus(4000),
    })
  );

  // 7th failed attempt locks account
  await assertSucceeds(
    studentDb.collection("users").doc(STUDENT_UID).update({
      failedAttempts: 7,
      locked: true,
      updatedAt: nowMinus(3000),
    })
  );

  // Student CANNOT unlock themselves
  await assertFails(
    studentDb.collection("users").doc(STUDENT_UID).update({
      failedAttempts: 0,
      locked: false,
      updatedAt: nowMinus(2000),
    })
  );

  // Admin CAN reset device & unlock account
  await assertSucceeds(
    adminCtx().firestore().collection("users").doc(STUDENT_UID).update({
      registeredDeviceId: "",
      registeredDeviceName: "",
      failedAttempts: 0,
      locked: false,
      updatedAt: nowMinus(1000),
    })
  );
});

test("Classroom isolation: teacher unassigned denied, students isolated from peers' marks", async () => {
  const ts = nowMinus(10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("classrooms").doc("cls_12a").set({
      name: "Grade 12 Mathematics A",
      grade: "Grade 12",
      subject: "Pure Mathematics",
      description: "Calculus & Trigonometry",
      teacherUid: TEACHER_UID,
      teacherName: "Mr. Dlamini",
      classRepUid: CLASS_REP_UID,
      classRepName: "Nomsa Khumalo",
      memberUids: [STUDENT_UID, CLASS_REP_UID],
      liveRoomUrl: "https://meet.jit.si/inkabi-math-12a",
      liveRoomTitle: "Calculus Session",
      liveActive: true,
      scheduleText: "Mon & Wed 16:00",
      createdByUid: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("classrooms").doc("cls_12a").collection("marks").doc("m_student1").set({
      assessmentId: "test_1",
      assessmentTitle: "Differential Calculus Test",
      studentUid: STUDENT_UID,
      studentName: "Thabo Mokoena",
      score: 45,
      totalMarks: 50,
      feedback: "Excellent work",
      gradedByUid: TEACHER_UID,
      teacherUid: TEACHER_UID,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("classrooms").doc("cls_12a").collection("marks").doc("m_other").set({
      assessmentId: "test_1",
      assessmentTitle: "Differential Calculus Test",
      studentUid: OTHER_STUDENT_UID,
      studentName: "Sipho Ndlovu",
      score: 30,
      totalMarks: 50,
      feedback: "Good effort",
      gradedByUid: TEACHER_UID,
      teacherUid: TEACHER_UID,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  // Enrolled student can query own classrooms & own marks
  const sDb = studentCtx().firestore();
  await assertSucceeds(sDb.collection("classrooms").where("memberUids", "array-contains", STUDENT_UID).get());
  await assertSucceeds(
    sDb.collection("classrooms").doc("cls_12a").collection("marks").where("studentUid", "==", STUDENT_UID).get()
  );

  // Student CANNOT read another student's mark or list all marks
  await assertFails(sDb.collection("classrooms").doc("cls_12a").collection("marks").doc("m_other").get());
  await assertFails(sDb.collection("classrooms").doc("cls_12a").collection("marks").get());

  // Unenrolled student CANNOT read classroom
  await assertFails(otherStudentCtx().firestore().collection("classrooms").doc("cls_12a").get());

  // Teacher can query assigned classrooms & marks
  const tDb = teacherCtx().firestore();
  await assertSucceeds(tDb.collection("classrooms").where("teacherUid", "==", TEACHER_UID).get());
  await assertSucceeds(
    tDb.collection("classrooms").doc("cls_12a").collection("marks").where("teacherUid", "==", TEACHER_UID).get()
  );

  // Whiteboard stroke valid create by class member
  await assertSucceeds(
    sDb.collection("classrooms").doc("cls_12a").collection("whiteboard_strokes").doc("s_1").set({
      authorUid: STUDENT_UID,
      authorName: "Thabo Mokoena",
      colorHex: "#0B1F3A",
      strokeWidth: 4,
      pointsEncoded: "0.10,0.20;0.30,0.40",
      teacherUid: TEACHER_UID,
      memberUids: [STUDENT_UID, CLASS_REP_UID],
      createdAt: nowMinus(1000),
    })
  );
});

test("Competitions: only Admin creates/edits; students submit own entry only", async () => {
  const ts = nowMinus(10000);
  const aDb = adminCtx().firestore();
  const sDb = studentCtx().firestore();

  // Student cannot create competition
  await assertFails(
    sDb.collection("competitions").doc("comp_1").set({
      title: "Fake Competition",
      description: "Nope",
      gradeBand: "Grade 12",
      deadlineText: "2027-01-15",
      status: "OPEN",
      entryInstructions: "Solve problems",
      createdByUid: STUDENT_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Admin creates competition
  await assertSucceeds(
    aDb.collection("competitions").doc("comp_1").set({
      title: "Inkabi Olympiad 2027",
      description: "Annual Mathematics Challenge",
      gradeBand: "Grades 10-12",
      deadlineText: "2027-02-20",
      status: "OPEN",
      entryInstructions: "Submit full proof steps.",
      createdByUid: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Student submits entry
  await assertSucceeds(
    sDb.collection("competitions").doc("comp_1").collection("entries").doc(STUDENT_UID).set({
      studentUid: STUDENT_UID,
      studentName: "Thabo Mokoena",
      solutionText: "By induction, the base case n=1 holds...",
      status: "SUBMITTED",
      score: 0,
      feedback: "",
      createdAt: nowMinus(1000),
      updatedAt: nowMinus(1000),
    })
  );

  // Student cannot self-score or read another student's entry
  await assertFails(
    sDb.collection("competitions").doc("comp_1").collection("entries").doc(STUDENT_UID).update({
      score: 100,
      status: "REVIEWED",
      updatedAt: nowMinus(500),
    })
  );
  await assertFails(
    otherStudentCtx().firestore().collection("competitions").doc("comp_1").collection("entries").doc(STUDENT_UID).get()
  );
});

test("Messages: Class Rep channel restricted to CLASS_REP or Admin", async () => {
  const ts = nowMinus(10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(CLASS_REP_UID).set({
      uid: CLASS_REP_UID,
      email: CLASS_REP_EMAIL,
      username: "rep_12a",
      fullName: "Nomsa Khumalo",
      role: "CLASS_REP",
      active: true,
      locked: false,
      failedAttempts: 0,
      registeredDeviceId: "",
      registeredDeviceName: "",
      assignedClassIds: ["cls_12a"],
      createdAt: ts,
      updatedAt: ts,
    });
  });

  // Regular student can send PRIVATE_ADMIN
  await assertSucceeds(
    studentCtx().firestore().collection("messages").doc("msg_1").set({
      channel: "PRIVATE_ADMIN",
      senderUid: STUDENT_UID,
      senderName: "Thabo Mokoena",
      senderRole: "STUDENT",
      recipientUid: "ADMIN",
      recipientName: "Admin",
      participants: [STUDENT_UID, "ADMIN"],
      subject: "Question",
      body: "Please help with class access.",
      readByRecipient: false,
      createdAt: nowMinus(1000),
    })
  );

  // Regular student CANNOT send on CLASS_REP_ADMIN
  await assertFails(
    studentCtx().firestore().collection("messages").doc("msg_2").set({
      channel: "CLASS_REP_ADMIN",
      senderUid: STUDENT_UID,
      senderName: "Thabo Mokoena",
      senderRole: "STUDENT",
      recipientUid: "ADMIN",
      recipientName: "Admin",
      participants: [STUDENT_UID, "ADMIN"],
      subject: "Rep report",
      body: "Unauthorized",
      readByRecipient: false,
      createdAt: nowMinus(1000),
    })
  );

  // Class Rep CAN send on CLASS_REP_ADMIN
  await assertSucceeds(
    classRepCtx().firestore().collection("messages").doc("msg_3").set({
      channel: "CLASS_REP_ADMIN",
      senderUid: CLASS_REP_UID,
      senderName: "Nomsa Khumalo",
      senderRole: "CLASS_REP",
      recipientUid: "ADMIN",
      recipientName: "Admin",
      participants: [CLASS_REP_UID, "ADMIN"],
      subject: "Attendance report",
      body: "Grade 12A class ready.",
      readByRecipient: false,
      createdAt: nowMinus(1000),
    })
  );
});
