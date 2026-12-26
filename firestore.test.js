import { readFileSync } from "node:fs";
import test, { before, after, beforeEach } from "node:test";
import {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} from "@firebase/rules-unit-testing";
import {
  doc,
  getDoc,
  getDocs,
  setDoc,
  updateDoc,
  deleteDoc,
  collection,
  serverTimestamp,
} from "firebase/firestore";

const DATABASE_ID = "ai-studio-android-planner-55d2e5bd-70b2-47eb-945c-19e75aa6d16b";
const PROJECT_ID = "planner-rules-test";

let testEnv;

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      databaseId: DATABASE_ID,
      rules: readFileSync("firestore.rules", "utf8"),
      host: "127.0.0.1",
      port: 8085,
    },
  });
});

after(async () => {
  await testEnv.cleanup();
});

beforeEach(async () => {
  await testEnv.clearFirestore();
});

function ownerDb(uid = "alice") {
  return testEnv
    .authenticatedContext(uid, {
      email_verified: true,
      firebase: { sign_in_provider: "google.com" },
    })
    .firestore(DATABASE_ID);
}

test("non-Google or unverified auth providers are denied", async () => {
  const nonGoogle = testEnv
    .authenticatedContext("alice", {
      email_verified: false,
      firebase: { sign_in_provider: "anonymous" },
    })
    .firestore(DATABASE_ID);
  await assertFails(getDocs(collection(nonGoogle, "users/alice/routines")));
});

test("unauthenticated users cannot read or write routine collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore(DATABASE_ID);
  await assertFails(getDocs(collection(unauth, "users/alice/routines")));
  await assertFails(
    setDoc(doc(unauth, "users/alice/routines/r1"), {
      userId: "alice",
      name: "Ler",
      dailyGoal: 1,
      weeklyGoal: 7,
      negative: false,
      eligibleDays: [1, 2, 3, 4, 5, 6, 7],
      categoryId: "saude",
      order: 0,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
});

test("owner can create, update, list, and delete routine category", async () => {
  const db = ownerDb("alice");
  const ref = doc(db, "users/alice/routine_categories/saude");
  await assertSucceeds(
    setDoc(ref, {
      userId: "alice",
      name: "Saúde",
      colorKey: "mint",
      iconKey: "favorite",
      order: 0,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(getDoc(ref));
  await assertSucceeds(getDocs(collection(db, "users/alice/routine_categories")));
  await assertSucceeds(
    updateDoc(ref, {
      name: "Saúde & Energia",
      colorKey: "sky",
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(deleteDoc(ref));
});

test("other users cannot read or modify alice's data", async () => {
  const alice = ownerDb("alice");
  const bob = ownerDb("bob");
  await assertSucceeds(
    setDoc(doc(alice, "users/alice/routines/r1"), {
      userId: "alice",
      name: "Alongar-se",
      dailyGoal: 1,
      weeklyGoal: 7,
      negative: false,
      eligibleDays: [1, 2, 3, 4, 5, 6, 7],
      categoryId: "saude",
      order: 0,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(getDoc(doc(bob, "users/alice/routines/r1")));
  await assertFails(getDocs(collection(bob, "users/alice/routines")));
  await assertFails(
    updateDoc(doc(bob, "users/alice/routines/r1"), {
      name: "Hacked",
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(deleteDoc(doc(bob, "users/alice/routines/r1")));
});

test("rejects invalid routine fields and immutable userId changes", async () => {
  const db = ownerDb("alice");
  await assertFails(
    setDoc(doc(db, "users/alice/routine_categories/bad"), {
      userId: "alice",
      name: "Test",
      colorKey: "neon-invalid",
      iconKey: "star",
      order: 0,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  const logRef = doc(db, "users/alice/routine_logs/2026-12-25__r1");
  await assertSucceeds(
    setDoc(logRef, {
      userId: "alice",
      dateStr: "2026-12-25",
      routineId: "r1",
      routineName: "Água",
      count: 3,
      comment: "Ótimo dia",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    updateDoc(logRef, {
      userId: "bob",
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    updateDoc(logRef, {
      dateStr: "2026-12-26",
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    updateDoc(logRef, {
      count: 4,
      comment: "Meta batida",
      updatedAt: serverTimestamp(),
    })
  );
});

test("verified user can submit & view own feedback; admin manages all", async () => {
  const alice = testEnv
    .authenticatedContext("alice", {
      email: "alice@gmail.com",
      email_verified: true,
      firebase: { sign_in_provider: "google.com" },
    })
    .firestore(DATABASE_ID);
  const bob = testEnv
    .authenticatedContext("bob", {
      email: "bob@gmail.com",
      email_verified: true,
      firebase: { sign_in_provider: "google.com" },
    })
    .firestore(DATABASE_ID);
  const admin = testEnv
    .authenticatedContext("adminUid", {
      email: "RafaelCruz2102@gmail.com",
      email_verified: true,
      firebase: { sign_in_provider: "google.com" },
    })
    .firestore(DATABASE_ID);

  const fbRef = doc(alice, "feedback/fb_12345");
  await assertSucceeds(
    setDoc(fbRef, {
      userId: "alice",
      userEmail: "alice@gmail.com",
      protocol: "FB-AB12",
      rating: 5,
      topics: ["o_que_gostei", "sugestao_recurso"],
      message: "Muito prático usar no computador!",
      page: "routines",
      allowContact: true,
      deviceInfo: "Desktop · 1440px",
      status: "novo",
      adminNote: "",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(getDoc(doc(bob, "feedback/fb_12345")));
  await assertFails(getDocs(collection(alice, "feedback")));
  await assertFails(updateDoc(fbRef, { status: "concluido", updatedAt: serverTimestamp() }));
  await assertFails(deleteDoc(fbRef));
  await assertSucceeds(getDocs(collection(admin, "feedback")));
  await assertSucceeds(
    updateDoc(doc(admin, "feedback/fb_12345"), {
      status: "em_analise",
      adminNote: "Ótima ideia, vou avaliar!",
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(deleteDoc(doc(admin, "feedback/fb_12345")));
});

test("owner can manage own notes; cross-user and invalid payloads are denied", async () => {
  const alice = ownerDb("alice");
  const bob = ownerDb("bob");
  const noteRef = doc(alice, "users/alice/notes/note_1");

  await assertSucceeds(
    setDoc(noteRef, {
      userId: "alice",
      title: "Ideias da semana",
      blocks: [
        { id: "b1", type: "text", text: "Resumo", checked: false },
        { id: "b2", type: "check", text: "Revisar metas", checked: true },
      ],
      plainText: "Resumo\nRevisar metas",
      pinned: true,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  await assertSucceeds(getDoc(noteRef));
  await assertSucceeds(getDocs(collection(alice, "users/alice/notes")));
  await assertFails(getDoc(doc(bob, "users/alice/notes/note_1")));
  await assertFails(getDocs(collection(bob, "users/alice/notes")));
  await assertFails(
    updateDoc(doc(bob, "users/alice/notes/note_1"), {
      title: "Invadido",
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(deleteDoc(doc(bob, "users/alice/notes/note_1")));
  await assertFails(
    updateDoc(noteRef, {
      userId: "bob",
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    setDoc(doc(alice, "users/alice/notes/bad_empty"), {
      userId: "alice",
      title: "Sem blocos",
      blocks: [],
      plainText: "",
      pinned: false,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    updateDoc(noteRef, {
      title: "Ideias atualizadas",
      pinned: false,
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(deleteDoc(noteRef));
});

