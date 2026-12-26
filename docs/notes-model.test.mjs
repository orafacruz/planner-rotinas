import assert from "node:assert/strict";
import { test } from "node:test";
import {
  blocksToPlainText,
  computeNumberOrdinals,
  countCheckpoints,
  createBlock,
  filterAndSortNotes,
  getEffectiveNoteTitle,
  handleBackspaceOnEmptyBlock,
  handleEnterOnBlock,
  normalizeBlocks,
} from "./notes-model.js";

test("normalizeBlocks guarantees at least one safe block and strips checked from non-check blocks", () => {
  const empty = normalizeBlocks([]);
  assert.equal(empty.length, 1);
  assert.equal(empty[0].type, "text");

  const norm = normalizeBlocks([
    { id: "a", type: "bullet", text: "Item", checked: true },
    { id: "b", type: "invalid", text: "Texto", checked: true },
    { id: "c", type: "check", text: "Feito", checked: true },
  ]);
  assert.equal(norm[0].checked, false);
  assert.equal(norm[1].type, "text");
  assert.equal(norm[1].checked, false);
  assert.equal(norm[2].type, "check");
  assert.equal(norm[2].checked, true);
});

test("blocksToPlainText and countCheckpoints summarize structured notes accurately", () => {
  const blocks = [
    createBlock("text", "Introdução"),
    createBlock("check", "Comprar café", true),
    createBlock("check", "Estudar", false),
    createBlock("bullet", "Ligar para Ana"),
  ];
  assert.equal(blocksToPlainText(blocks), "Introdução\nComprar café\nEstudar\nLigar para Ana");
  assert.deepEqual(countCheckpoints(blocks), { done: 1, total: 2 });
});

test("computeNumberOrdinals resets counters cleanly across non-number blocks", () => {
  const b1 = createBlock("number", "Primeiro");
  const b2 = createBlock("number", "Segundo");
  const b3 = createBlock("text", "Intervalo");
  const b4 = createBlock("number", "Recomeça");
  const map = computeNumberOrdinals([b1, b2, b3, b4]);
  assert.equal(map.get(b1.id), 1);
  assert.equal(map.get(b2.id), 2);
  assert.equal(map.get(b3.id), undefined);
  assert.equal(map.get(b4.id), 1);
});

test("filterAndSortNotes supports accent-insensitive search and keeps pinned notes on top", () => {
  const notes = [
    { id: "1", title: "Anotação antiga", plainText: "Café", pinned: false, updatedAt: 100 },
    { id: "2", title: "Reunião", plainText: "Alineamento", pinned: true, updatedAt: 50 },
    { id: "3", title: "Compras", plainText: "Maçã", pinned: false, updatedAt: 300 },
  ];
  assert.deepEqual(
    filterAndSortNotes(notes).map((n) => n.id),
    ["2", "3", "1"]
  );
  assert.deepEqual(
    filterAndSortNotes(notes, "anotacao").map((n) => n.id),
    ["1"]
  );
  assert.deepEqual(
    filterAndSortNotes(notes, "maca").map((n) => n.id),
    ["3"]
  );
});

test("handleEnterOnBlock continues list types and exits on empty list item", () => {
  const list = [createBlock("bullet", "Primeiro")];
  const afterEnter = handleEnterOnBlock(list, 0);
  assert.equal(afterEnter.blocks.length, 2);
  assert.equal(afterEnter.blocks[1].type, "bullet");
  assert.equal(afterEnter.focusIndex, 1);

  const exited = handleEnterOnBlock(afterEnter.blocks, 1);
  assert.equal(exited.blocks.length, 2);
  assert.equal(exited.blocks[1].type, "text");
});

test("handleBackspaceOnEmptyBlock removes empty trailing item without dropping last block", () => {
  const list = [createBlock("text", "Base"), createBlock("check", "")];
  const after = handleBackspaceOnEmptyBlock(list, 1);
  assert.equal(after.blocks.length, 1);
  assert.equal(after.focusIndex, 0);

  const single = handleBackspaceOnEmptyBlock([createBlock("text", "")], 0);
  assert.equal(single.blocks.length, 1);
});

test("getEffectiveNoteTitle falls back to first non-empty block or Sem título", () => {
  assert.equal(getEffectiveNoteTitle({ title: "Meu Título", blocks: [] }), "Meu Título");
  assert.equal(
    getEffectiveNoteTitle({ title: "  ", blocks: [createBlock("text", "Ideia rápida")] }),
    "Ideia rápida"
  );
  assert.equal(getEffectiveNoteTitle({ title: "", blocks: [createBlock("text", "")] }), "Sem título");
});
