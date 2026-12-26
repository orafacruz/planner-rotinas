import { initializeApp, getApps } from "https://www.gstatic.com/firebasejs/11.10.0/firebase-app.js";
import {
  getAuth,
  GoogleAuthProvider,
  signInWithPopup,
  signOut,
  onAuthStateChanged,
} from "https://www.gstatic.com/firebasejs/11.10.0/firebase-auth.js";
import {
  getFirestore,
  collection,
  doc,
  query,
  where,
  onSnapshot,
  setDoc,
  updateDoc,
  deleteDoc,
  serverTimestamp,
} from "https://www.gstatic.com/firebasejs/11.10.0/firebase-firestore.js";

// IMPORTANT: Named database shared with the Android app
export const FIRESTORE_DATABASE_ID = "ai-studio-android-planner-55d2e5bd-70b2-47eb-945c-19e75aa6d16b";
export const ADMIN_EMAIL = "rafaelcruz2102@gmail.com";

export function isAdminUser(user) {
  return Boolean(user?.email && String(user.email).trim().toLowerCase() === ADMIN_EMAIL);
}

function generateProtocolCode() {
  const alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
  let code = "";
  if (globalThis.crypto?.getRandomValues) {
    const bytes = new Uint8Array(6);
    globalThis.crypto.getRandomValues(bytes);
    for (const b of bytes) {
      code += alphabet[b % alphabet.length];
    }
  } else {
    for (let i = 0; i < 6; i++) {
      code += alphabet[Math.floor(Math.random() * alphabet.length)];
    }
  }
  return `FB-${code}`;
}

function getDeviceInfoLabel() {
  const width = typeof window !== "undefined" ? window.innerWidth : 0;
  const kind = width && width < 760 ? "Mobile" : "Desktop";
  return `${kind} · ${width}px`.slice(0, 120);
}

function sortByCreatedDesc(items) {
  return items.sort((a, b) => {
    const aMs = a.createdAt?.toMillis ? a.createdAt.toMillis() : 0;
    const bMs = b.createdAt?.toMillis ? b.createdAt.toMillis() : 0;
    return bMs - aMs;
  });
}

export function slugifyId(input, maxLen = 40) {
  return String(input || "")
    .trim()
    .toLowerCase()
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .replace(/[^a-z0-9]+/g, "_")
    .replace(/^_+|_+$/g, "")
    .slice(0, maxLen)
    .replace(/^_+|_+$/g, "") || "item";
}

export function shortIdSuffix() {
  return Math.random().toString(36).slice(2, 8);
}

export function logDocId(dateStr, routineId) {
  const cleanDate = String(dateStr).replace(/[^0-9-]/g, "");
  const cleanRoutine = String(routineId).replace(/[^a-zA-Z0-9_-]/g, "_");
  return `${cleanDate}__${cleanRoutine}`.slice(0, 128);
}

export class PlannerCloud {
  constructor(firebaseConfig) {
    this.app = getApps().length ? getApps()[0] : initializeApp(firebaseConfig);
    this.auth = getAuth(this.app);
    this.db = getFirestore(this.app, FIRESTORE_DATABASE_ID);
    this.knownCategoryIds = new Set();
    this.knownRoutineIds = new Set();
    this.knownLogIds = new Set();
    this.knownNoteIds = new Set();
  }

  listenAuth(callback) {
    return onAuthStateChanged(this.auth, callback);
  }

  async signInGoogle() {
    const provider = new GoogleAuthProvider();
    provider.setCustomParameters({ prompt: "select_account" });
    return signInWithPopup(this.auth, provider);
  }

  async signOutUser() {
    this.knownCategoryIds.clear();
    this.knownRoutineIds.clear();
    this.knownLogIds.clear();
    this.knownNoteIds.clear();
    return signOut(this.auth);
  }

  subscribeAll(uid, { onCategories, onRoutines, onLogs, onNotes, onError }) {
    const unsubs = [];

    unsubs.push(
      onSnapshot(
        collection(this.db, "users", uid, "routine_categories"),
        { includeMetadataChanges: true },
        (snap) => {
          const items = snap.docs
            .map((d) => ({ id: d.id, ...d.data() }))
            .sort((a, b) => (a.order ?? 0) - (b.order ?? 0));
          this.knownCategoryIds = new Set(items.map((i) => i.id));
          onCategories(items, snap.metadata.fromCache);
        },
        (err) => onError(err, "categorias")
      )
    );

    unsubs.push(
      onSnapshot(
        collection(this.db, "users", uid, "routines"),
        { includeMetadataChanges: true },
        (snap) => {
          const items = snap.docs
            .map((d) => ({ id: d.id, ...d.data() }))
            .sort((a, b) => (a.order ?? 0) - (b.order ?? 0));
          this.knownRoutineIds = new Set(items.map((i) => i.id));
          onRoutines(items, snap.metadata.fromCache);
        },
        (err) => onError(err, "rotinas")
      )
    );

    unsubs.push(
      onSnapshot(
        collection(this.db, "users", uid, "routine_logs"),
        { includeMetadataChanges: true },
        (snap) => {
          const items = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
          this.knownLogIds = new Set(items.map((i) => i.id));
          onLogs(items, snap.metadata.fromCache);
        },
        (err) => onError(err, "histórico")
      )
    );

    if (typeof onNotes === "function") {
      unsubs.push(
        onSnapshot(
          collection(this.db, "users", uid, "notes"),
          { includeMetadataChanges: true },
          (snap) => {
            const items = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
            this.knownNoteIds = new Set(items.map((i) => i.id));
            onNotes(items, snap.metadata.fromCache);
          },
          (err) => onError(err, "notas")
        )
      );
    }

    return () => unsubs.forEach((fn) => fn());
  }

  async upsertCategory(uid, cat, order) {
    const ref = doc(this.db, "users", uid, "routine_categories", cat.id);
    const cleanName = String(cat.name || "").trim().slice(0, 60) || "Categoria";
    const allowedColors = new Set(["mint", "amber", "indigo", "sky", "lavender", "rose"]);
    const colorKey = allowedColors.has(cat.colorKey) ? cat.colorKey : "lavender";
    const iconKey = String(cat.iconKey || "star").trim().slice(0, 40) || "star";
    const safeOrder = Math.max(0, Math.min(10000, Math.trunc(order ?? 0)));

    if (this.knownCategoryIds.has(cat.id)) {
      await updateDoc(ref, {
        name: cleanName,
        colorKey,
        iconKey,
        order: safeOrder,
        updatedAt: serverTimestamp(),
      });
    } else {
      await setDoc(ref, {
        userId: uid,
        name: cleanName,
        colorKey,
        iconKey,
        order: safeOrder,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      this.knownCategoryIds.add(cat.id);
    }
  }

  async deleteCategory(uid, categoryId) {
    await deleteDoc(doc(this.db, "users", uid, "routine_categories", categoryId));
    this.knownCategoryIds.delete(categoryId);
  }

  async upsertRoutine(uid, routine, order) {
    const ref = doc(this.db, "users", uid, "routines", routine.id);
    const cleanName = String(routine.name || "").trim().slice(0, 120) || "Rotina";
    const dailyGoal = Math.max(0, Math.min(999, Math.trunc(Number(routine.dailyGoal) || 0)));
    const weeklyGoal = Math.max(1, Math.min(7, Math.trunc(Number(routine.weeklyGoal) || 7)));
    const negative = Boolean(routine.negative);
    const eligibleDays = Array.isArray(routine.eligibleDays)
      ? [...new Set(routine.eligibleDays.map(Number).filter((d) => d >= 1 && d <= 7))].sort((a, b) => a - b)
      : [1, 2, 3, 4, 5, 6, 7];
    const finalDays = eligibleDays.length ? eligibleDays : [1, 2, 3, 4, 5, 6, 7];
    const categoryId = String(routine.categoryId || "saude").trim().slice(0, 64) || "saude";
    const safeOrder = Math.max(0, Math.min(10000, Math.trunc(order ?? routine.order ?? 0)));

    if (this.knownRoutineIds.has(routine.id)) {
      await updateDoc(ref, {
        name: cleanName,
        dailyGoal,
        weeklyGoal,
        negative,
        eligibleDays: finalDays,
        categoryId,
        order: safeOrder,
        updatedAt: serverTimestamp(),
      });
    } else {
      await setDoc(ref, {
        userId: uid,
        name: cleanName,
        dailyGoal,
        weeklyGoal,
        negative,
        eligibleDays: finalDays,
        categoryId,
        order: safeOrder,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      this.knownRoutineIds.add(routine.id);
    }
  }

  async deleteRoutine(uid, routineId) {
    await deleteDoc(doc(this.db, "users", uid, "routines", routineId));
    this.knownRoutineIds.delete(routineId);
  }

  async upsertLog(uid, dateStr, routineId, routineName, count, comment = "") {
    const id = logDocId(dateStr, routineId);
    const ref = doc(this.db, "users", uid, "routine_logs", id);
    const cleanName = String(routineName || "").trim().slice(0, 120) || "Rotina";
    const cleanCount = Math.max(0, Math.min(9999, Math.trunc(Number(count) || 0)));
    const cleanComment = String(comment || "").slice(0, 2000);

    if (this.knownLogIds.has(id)) {
      await updateDoc(ref, {
        routineName: cleanName,
        count: cleanCount,
        comment: cleanComment,
        updatedAt: serverTimestamp(),
      });
    } else {
      await setDoc(ref, {
        userId: uid,
        dateStr,
        routineId,
        routineName: cleanName,
        count: cleanCount,
        comment: cleanComment,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      this.knownLogIds.add(id);
    }
  }

  async upsertNote(uid, note) {
    const cleanId = String(note.id || "")
      .replace(/[^a-zA-Z0-9_-]/g, "_")
      .slice(0, 128);
    if (!cleanId) throw new Error("ID de nota inválido.");
    const ref = doc(this.db, "users", uid, "notes", cleanId);
    const cleanTitle = String(note.title || "").trim().slice(0, 120);
    const allowedTypes = new Set(["text", "bullet", "number", "check"]);
    const rawBlocks = Array.isArray(note.blocks) && note.blocks.length ? note.blocks : [{ id: "b_init", type: "text", text: "", checked: false }];
    const cleanBlocks = rawBlocks.slice(0, 250).map((b, i) => {
      const type = allowedTypes.has(b?.type) ? b.type : "text";
      return {
        id: String(b?.id || `b_${i}`).trim().slice(0, 40) || `b_${i}`,
        type,
        text: String(b?.text || "").slice(0, 2000),
        checked: type === "check" ? Boolean(b?.checked) : false,
      };
    });
    const plainText = cleanBlocks
      .map((b) => b.text.trim())
      .filter(Boolean)
      .join("\n")
      .slice(0, 12000);
    const pinned = Boolean(note.pinned);

    if (this.knownNoteIds.has(cleanId)) {
      await updateDoc(ref, {
        title: cleanTitle,
        blocks: cleanBlocks,
        plainText,
        pinned,
        updatedAt: serverTimestamp(),
      });
    } else {
      await setDoc(ref, {
        userId: uid,
        title: cleanTitle,
        blocks: cleanBlocks,
        plainText,
        pinned,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      this.knownNoteIds.add(cleanId);
    }
  }

  async toggleNotePin(uid, noteId, nextPinned) {
    const ref = doc(this.db, "users", uid, "notes", noteId);
    await updateDoc(ref, {
      pinned: Boolean(nextPinned),
      updatedAt: serverTimestamp(),
    });
  }

  async deleteNote(uid, noteId) {
    await deleteDoc(doc(this.db, "users", uid, "notes", noteId));
    this.knownNoteIds.delete(noteId);
  }

  async submitFeedback(user, { rating = 0, topics = [], message = "", page = "routines", allowContact = true }) {
    const allowedTopics = new Set([
      "o_que_gostei",
      "o_que_pode_melhorar",
      "encontrei_erro",
      "sugestao_recurso",
      "visual_usabilidade",
    ]);
    const allowedPages = new Set(["routines", "insights", "categories", "notes", "account"]);
    const cleanRating = Math.max(0, Math.min(5, Math.trunc(Number(rating) || 0)));
    const cleanTopics = Array.isArray(topics)
      ? [...new Set(topics.filter((t) => allowedTopics.has(t)))].slice(0, 5)
      : [];
    const cleanMessage = String(message || "").trim().slice(0, 2000);
    if (cleanMessage.length < 3) {
      throw new Error("Escreva pelo menos 3 caracteres no seu comentário.");
    }
    const cleanPage = allowedPages.has(page) ? page : "routines";
    const protocol = generateProtocolCode();
    const id = `fb_${Date.now()}_${shortIdSuffix()}`;
    await setDoc(doc(this.db, "feedback", id), {
      userId: user.uid,
      userEmail: String(user.email || "").slice(0, 160),
      protocol,
      rating: cleanRating,
      topics: cleanTopics,
      message: cleanMessage,
      page: cleanPage,
      allowContact: Boolean(allowContact),
      deviceInfo: getDeviceInfoLabel(),
      status: "novo",
      adminNote: "",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
    return { id, protocol, rating: cleanRating, topics: cleanTopics };
  }

  subscribeMyFeedback(uid, onItems, onError) {
    // Sort client-side to avoid requiring a composite Firestore index
    const q = query(collection(this.db, "feedback"), where("userId", "==", uid));
    return onSnapshot(
      q,
      (snap) => {
        const items = sortByCreatedDesc(snap.docs.map((d) => ({ id: d.id, ...d.data() })));
        onItems(items);
      },
      (err) => onError?.(err)
    );
  }

  subscribeAllFeedback(onItems, onError) {
    return onSnapshot(
      collection(this.db, "feedback"),
      (snap) => {
        const items = sortByCreatedDesc(snap.docs.map((d) => ({ id: d.id, ...d.data() })));
        onItems(items);
      },
      (err) => onError?.(err)
    );
  }

  async updateFeedbackItem(id, { status, adminNote }) {
    const allowedStatuses = new Set(["novo", "em_analise", "concluido", "arquivado"]);
    if (!allowedStatuses.has(status)) {
      throw new Error("Status inválido.");
    }
    const cleanNote = String(adminNote ?? "").trim().slice(0, 1000);
    await updateDoc(doc(this.db, "feedback", id), {
      status,
      adminNote: cleanNote,
      updatedAt: serverTimestamp(),
    });
  }

  async deleteFeedbackItem(id) {
    await deleteDoc(doc(this.db, "feedback", id));
  }
}
