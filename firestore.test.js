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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function validProfile(uid, ts) {
  return {
    userId: uid,
    displayName: "Divyam Student",
    email: "student@example.com",
    defaultDurationMin: 25,
    alarmSoundEnabled: true,
    darkModePreference: "system",
    streakDays: 0,
    mlWeights: [0.3, -0.4, 0.2, -0.5, 0.25, -0.35],
    mlBias: 0.4,
    mlSamplesSeen: 0,
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated context: cannot read or write any user collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("subjects").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("topics").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("studySessions").get());
});

test("UserProfile: owner create/update/ML weights succeed; cross-user & ghost fields & future timestamps fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts)));

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      defaultDurationMin: 45,
      mlWeights: [0.32, -0.38, 0.21, -0.52, 0.26, -0.34],
      mlBias: 0.42,
      mlSamplesSeen: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user read/write blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ streakDays: 99 }));

  // Ghost field & future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Subjects, Topics, PlannerSlots: parent existence checks, @DocumentId ban, and updates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  const subjRef = aliceDb.collection("users").doc(ALICE_UID).collection("subjects").doc("subj_math");
  await assertSucceeds(
    subjRef.set({
      userId: ALICE_UID,
      name: "Linear Algebra",
      colorHex: "#3B3F8F",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Orphan topic (missing parent subject) rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("topics").doc("top_orphan").set({
      userId: ALICE_UID,
      subjectId: "does_not_exist",
      subjectName: "Ghost",
      title: "Orphan Topic",
      notesText: "",
      estMinutes: 30,
      status: "not_started",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid topic create & update
  const topicRef = aliceDb.collection("users").doc(ALICE_UID).collection("topics").doc("top_eigen");
  await assertSucceeds(
    topicRef.set({
      userId: ALICE_UID,
      subjectId: "subj_math",
      subjectName: "Linear Algebra",
      title: "Eigenvalues and Eigenvectors",
      notesText: "Av = lambda v; characteristic polynomial det(A - lambda I) = 0.",
      sourceFileName: "algebra_notes.txt",
      estMinutes: 45,
      status: "not_started",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Including @DocumentId "id" key must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("topics").doc("top_bad").set({
      id: "top_bad",
      userId: ALICE_UID,
      subjectId: "subj_math",
      subjectName: "Linear Algebra",
      title: "Invalid ID key",
      notesText: "",
      estMinutes: 25,
      status: "not_started",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Topic status update succeeds
  await assertSucceeds(
    topicRef.update({
      status: "completed",
      completedAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Planner slot create & list
  const slotRef = aliceDb.collection("users").doc(ALICE_UID).collection("plannerSlots").doc("slot_1");
  await assertSucceeds(
    slotRef.set({
      userId: ALICE_UID,
      topicId: "top_eigen",
      topicTitle: "Eigenvalues and Eigenvectors",
      subjectColorHex: "#3B3F8F",
      dateKey: "2026-12-13",
      startMinute: 540,
      endMinute: 600,
      reminderEnabled: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("plannerSlots").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("plannerSlots").get());
});

test("StudySessions, CoveredItems, ChatMessages: state transitions and terminal locking", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("subjects").doc("subj_1").set({
      userId: ALICE_UID,
      name: "Physics",
      colorHex: "#14B8A6",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("topics").doc("top_1").set({
      userId: ALICE_UID,
      subjectId: "subj_1",
      subjectName: "Physics",
      title: "Thermodynamics",
      notesText: "Entropy and laws of thermodynamics.",
      estMinutes: 25,
      status: "in_progress",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  const sessRef = aliceDb.collection("users").doc(ALICE_UID).collection("studySessions").doc("sess_1");
  const startAtMs = Date.now() - 1500000;
  const endAtMs = startAtMs + 25 * 60000;

  await assertSucceeds(
    sessRef.set({
      userId: ALICE_UID,
      topicId: "top_1",
      topicTitle: "Thermodynamics",
      subjectName: "Physics",
      durationMin: 25,
      startAtMs,
      endAtMs,
      status: "active",
      tabLeaveCount: 0,
      alarmStopped: false,
      note: "First and Second Law",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Active progress update
  await assertSucceeds(
    sessRef.update({
      tabLeaveCount: 1,
      note: "Covered Carnot cycle",
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Complete session
  await assertSucceeds(
    sessRef.update({
      status: "completed",
      endedAtMs: Date.now() - 1000,
      alarmStopped: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Stop alarm allowed once
  await assertSucceeds(
    sessRef.update({
      alarmStopped: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Terminal state lock: reverting completed -> active or changing tabLeaveCount after completion fails
  await assertFails(
    sessRef.update({
      status: "active",
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    sessRef.update({
      tabLeaveCount: 0,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // CoveredItem linked to session
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("coveredItems").doc("cov_1").set({
      userId: ALICE_UID,
      sessionId: "sess_1",
      topicId: "top_1",
      text: "Carnot efficiency formula",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // ChatMessage append-only
  const msgRef = aliceDb.collection("users").doc(ALICE_UID).collection("chatMessages").doc("msg_1");
  await assertSucceeds(
    msgRef.set({
      userId: ALICE_UID,
      role: "user",
      content: "How does Focus Lock work?",
      modelUsed: "gemini-4-hydrogen",
      createdAt: ts,
    })
  );
  await assertFails(msgRef.update({ content: "tampered" }));
});
