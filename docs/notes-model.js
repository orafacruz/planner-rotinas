// Pure helpers for structured block-based Notes (shared logic parity with Android NoteModels.kt)

export const NOTE_BLOCK_TYPES = ["text", "bullet", "number", "check"];
export const MAX_NOTE_TITLE_LEN = 120;
export const MAX_NOTE_BLOCKS = 250;
export const MAX_BLOCK_TEXT_LEN = 2000;
export const MAX_PLAIN_TEXT_LEN = 12000;

export function newBlockId() {
  const rand = Math.random().toString(36).slice(2, 10);
  return `b_${rand}`;
}

export function newNoteId() {
  const rand = Math.random().toString(36).slice(2, 8);
  return `n_${Date.now()}_${rand}`;
}

export function createBlock(type = "text", text = "", checked = false) {
  const safeType = NOTE_BLOCK_TYPES.includes(type) ? type : "text";
  return {
    id: newBlockId(),
    type: safeType,
    text: String(text || "").slice(0, MAX_BLOCK_TEXT_LEN),
    checked: safeType === "check" ? Boolean(checked) : false,
  };
}

export function normalizeBlocks(blocks) {
  if (!Array.isArray(blocks) || blocks.length === 0) {
    return [createBlock("text")];
  }
  return blocks.slice(0, MAX_NOTE_BLOCKS).map((b) => {
    const safeType = NOTE_BLOCK_TYPES.includes(b?.type) ? b.type : "text";
    const id = String(b?.id || "").trim().slice(0, 40) || newBlockId();
    return {
      id,
      type: safeType,
      text: String(b?.text || "").slice(0, MAX_BLOCK_TEXT_LEN),
      checked: safeType === "check" ? Boolean(b?.checked) : false,
    };
  });
}

export function blocksToPlainText(blocks) {
  return normalizeBlocks(blocks)
    .map((b) => b.text.trim())
    .filter(Boolean)
    .join("\n")
    .slice(0, MAX_PLAIN_TEXT_LEN);
}

export function countCheckpoints(blocks) {
  let done = 0;
  let total = 0;
  for (const b of Array.isArray(blocks) ? blocks : []) {
    if (b?.type === "check") {
      total++;
      if (b.checked) done++;
    }
  }
  return { done, total };
}

export function computeNumberOrdinals(blocks) {
  const map = new Map();
  let counter = 0;
  for (const b of Array.isArray(blocks) ? blocks : []) {
    if (b?.type === "number") {
      counter++;
      map.set(b.id, counter);
    } else {
      counter = 0;
    }
  }
  return map;
}

export function normalizeSearchText(str) {
  return String(str || "")
    .toLowerCase()
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "");
}

function noteSortTimeMs(note) {
  if (note?.updatedAt?.toMillis) return note.updatedAt.toMillis();
  if (typeof note?.updatedAt === "number") return note.updatedAt;
  if (note?.createdAt?.toMillis) return note.createdAt.toMillis();
  if (typeof note?.createdAt === "number") return note.createdAt;
  return 0;
}

export function filterAndSortNotes(notes, query = "") {
  const cleanQuery = normalizeSearchText(String(query || "").trim());
  const filtered = !cleanQuery
    ? [...notes]
    : notes.filter((n) => {
        const title = normalizeSearchText(n?.title || "");
        const body = normalizeSearchText(n?.plainText || blocksToPlainText(n?.blocks));
        return title.includes(cleanQuery) || body.includes(cleanQuery);
      });

  return filtered.sort((a, b) => {
    const pinDiff = (b?.pinned ? 1 : 0) - (a?.pinned ? 1 : 0);
    if (pinDiff !== 0) return pinDiff;
    return noteSortTimeMs(b) - noteSortTimeMs(a);
  });
}

export function getEffectiveNoteTitle(note) {
  const title = String(note?.title || "").trim();
  if (title) return title;
  const firstLine = (Array.isArray(note?.blocks) ? note.blocks : [])
    .map((b) => String(b?.text || "").trim())
    .find(Boolean);
  return (firstLine || "Sem título").slice(0, 60);
}

export function createEmptyNoteDraft() {
  return {
    id: newNoteId(),
    title: "",
    blocks: [createBlock("text", "")],
    plainText: "",
    pinned: false,
    isDraft: true,
  };
}

export function handleEnterOnBlock(blocks, index) {
  const list = normalizeBlocks(blocks);
  if (index < 0 || index >= list.length || list.length >= MAX_NOTE_BLOCKS) {
    return { blocks: list, focusIndex: Math.max(0, Math.min(index, list.length - 1)) };
  }
  const current = list[index];
  // Pressing Enter on an empty list item exits back to plain text
  if (current.type !== "text" && !current.text.trim()) {
    const next = list.slice();
    next[index] = { ...current, type: "text", checked: false };
    return { blocks: next, focusIndex: index };
  }
  const created = createBlock(current.type, "");
  const next = list.slice();
  next.splice(index + 1, 0, created);
  return { blocks: next, focusIndex: index + 1 };
}

export function handleBackspaceOnEmptyBlock(blocks, index) {
  const list = normalizeBlocks(blocks);
  if (list.length <= 1 || index <= 0 || index >= list.length) {
    return { blocks: list, focusIndex: Math.max(0, index) };
  }
  if (list[index].text.length > 0) {
    return { blocks: list, focusIndex: index };
  }
  const next = list.slice();
  next.splice(index, 1);
  return { blocks: next, focusIndex: index - 1 };
}
