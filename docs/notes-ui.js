import {
  MAX_BLOCK_TEXT_LEN,
  MAX_NOTE_BLOCKS,
  MAX_NOTE_TITLE_LEN,
  blocksToPlainText,
  computeNumberOrdinals,
  countCheckpoints,
  createBlock,
  createEmptyNoteDraft,
  filterAndSortNotes,
  getEffectiveNoteTitle,
  handleBackspaceOnEmptyBlock,
  handleEnterOnBlock,
  normalizeBlocks,
} from "./notes-model.js";
import {
  LocalWhisperVoice,
  WHISPER_MODEL_OPTIONS,
  normalizeWhisperModelKey,
} from "./notes-voice.js";

const WHISPER_MODEL_STORAGE_KEY = "planner_whisper_model";

function getDefaultWhisperModel() {
  try {
    return typeof window !== "undefined" && window.innerWidth >= 760 ? "small" : "base";
  } catch {
    return "base";
  }
}

function loadPreferredWhisperModel() {
  try {
    const saved = localStorage.getItem(WHISPER_MODEL_STORAGE_KEY);
    if (saved === "base" || saved === "small") return saved;
  } catch {
    // ignore storage errors
  }
  return getDefaultWhisperModel();
}

function savePreferredWhisperModel(key) {
  try {
    localStorage.setItem(WHISPER_MODEL_STORAGE_KEY, normalizeWhisperModelKey(key));
  } catch {
    // ignore storage errors
  }
}

let activeVoiceController = null;
let saveTimer = null;

function esc(value) {
  return String(value ?? "")
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;")
    .replaceAll("'", "&#39;");
}

function formatNoteDate(note) {
  const ts = note?.updatedAt?.toDate
    ? note.updatedAt.toDate()
    : note?.createdAt?.toDate
      ? note.createdAt.toDate()
      : null;
  if (!ts) return "Agora";
  return ts.toLocaleString("pt-BR", {
    day: "2-digit",
    month: "short",
    hour: "2-digit",
    minute: "2-digit",
  });
}

function buildPreviewText(note) {
  const blocks = Array.isArray(note?.blocks) ? note.blocks : [];
  const lines = [];
  let num = 0;
  for (const b of blocks) {
    const text = String(b?.text || "").trim();
    if (!text) {
      if (b?.type !== "number") num = 0;
      continue;
    }
    if (b.type === "bullet") {
      num = 0;
      lines.push(`• ${text}`);
    } else if (b.type === "number") {
      num++;
      lines.push(`${num}. ${text}`);
    } else if (b.type === "check") {
      num = 0;
      lines.push(`${b.checked ? "☑" : "☐"} ${text}`);
    } else {
      num = 0;
      lines.push(text);
    }
    if (lines.length >= 4) break;
  }
  return lines.length ? lines.join("\n") : "Nota vazia";
}

function formatTimer(secs) {
  const m = String(Math.floor(secs / 60)).padStart(2, "0");
  const s = String(secs % 60).padStart(2, "0");
  return `${m}:${s}`;
}

export function renderNotesTab({
  container,
  notes,
  searchQuery,
  onSearchChange,
  onNewNote,
  onOpenNote,
  onTogglePin,
  onDeleteNote,
}) {
  const filtered = filterAndSortNotes(notes, searchQuery);
  const pinned = filtered.filter((n) => n.pinned);
  const recent = filtered.filter((n) => !n.pinned);

  const renderCard = (note) => {
    const { done, total } = countCheckpoints(note.blocks);
    const title = getEffectiveNoteTitle(note);
    const preview = buildPreviewText(note);
    return `
      <article class="note-card ${note.pinned ? "pinned" : ""}" data-note-open="${esc(note.id)}">
        <div class="note-card-head">
          <div class="note-card-title">${esc(title)}</div>
          <div class="note-card-actions">
            <button type="button" class="note-icon-btn ${note.pinned ? "active" : ""}" data-note-pin="${esc(note.id)}" title="${note.pinned ? "Desafixar" : "Fixar no topo"}" aria-label="${note.pinned ? "Desafixar" : "Fixar no topo"}">
              ${note.pinned ? "📌" : "📍"}
            </button>
            <button type="button" class="note-icon-btn" data-note-del="${esc(note.id)}" title="Excluir nota" aria-label="Excluir nota">
              🗑️
            </button>
          </div>
        </div>
        <div class="note-card-preview">${esc(preview)}</div>
        <div class="note-card-foot">
          <span>${esc(formatNoteDate(note))}</span>
          ${
            total > 0
              ? `<span class="note-check-badge ${done === total ? "done" : ""}">☑ ${done}/${total}</span>`
              : ""
          }
        </div>
      </article>
    `;
  };

  container.innerHTML = `
    <div class="section-head">
      <div>
        <h2>Notas</h2>
        <p class="muted" style="margin:2px 0 0;font-size:0.86rem;">
          Textos simples, listas e checkpoints sincronizados na sua conta Google · <span class="note-privacy-tag">🔒 Voz 100% local</span>
        </p>
      </div>
      <button type="button" class="btn btn-primary btn-sm" id="newNoteBtn">+ Nova nota</button>
    </div>

    <div class="notes-toolbar-top">
      <div class="notes-search-wrap">
        <span class="notes-search-icon">🔍</span>
        <input
          id="notesSearchInput"
          class="notes-search-input"
          type="search"
          placeholder="Buscar por título ou conteúdo..."
          value="${esc(searchQuery)}"
        />
        ${searchQuery ? `<button type="button" id="notesSearchClear" class="notes-search-clear" aria-label="Limpar busca">✕</button>` : ""}
      </div>
    </div>

    ${
      filtered.length === 0
        ? `
        <div class="card" style="text-align:center;padding:34px 20px;">
          <div style="font-size:2rem;margin-bottom:8px;">📝</div>
          <h3 style="margin:0 0 6px;">${searchQuery ? `Nenhuma nota para "${esc(searchQuery)}"` : "Nenhuma nota ainda"}</h3>
          <p class="muted" style="max-width:420px;margin:0 auto 16px;font-size:0.9rem;">
            ${
              searchQuery
                ? "Tente buscar por outra palavra ou limpe o filtro."
                : "Anote ideias rápidas, crie listas numeradas, bullets, checkpoints ou dite por voz sem enviar o áudio para fora."
            }
          </p>
          ${!searchQuery ? `<button type="button" class="btn btn-primary" id="emptyNewNoteBtn">+ Criar primeira nota</button>` : ""}
        </div>
      `
        : `
        ${
          pinned.length
            ? `<div class="notes-section-label">Fixadas</div><div class="notes-grid">${pinned.map(renderCard).join("")}</div>`
            : ""
        }
        ${
          recent.length
            ? `<div class="notes-section-label muted">${pinned.length ? "Recentes" : "Suas notas"}</div><div class="notes-grid">${recent.map(renderCard).join("")}</div>`
            : ""
        }
      `
    }
  `;

  document.getElementById("newNoteBtn")?.addEventListener("click", onNewNote);
  document.getElementById("emptyNewNoteBtn")?.addEventListener("click", onNewNote);

  const searchInput = document.getElementById("notesSearchInput");
  if (searchInput) {
    searchInput.addEventListener("input", (e) => {
      const val = e.target.value;
      const pos = e.target.selectionStart;
      onSearchChange(val);
      const refocused = document.getElementById("notesSearchInput");
      if (refocused) {
        refocused.focus();
        try {
          refocused.setSelectionRange(pos, pos);
        } catch {
          // ignore
        }
      }
    });
  }

  document.getElementById("notesSearchClear")?.addEventListener("click", () => {
    onSearchChange("");
  });

  container.querySelectorAll("[data-note-open]").forEach((card) => {
    card.addEventListener("click", (e) => {
      if (e.target.closest("[data-note-pin]") || e.target.closest("[data-note-del]")) return;
      const id = card.getAttribute("data-note-open");
      const note = notes.find((n) => n.id === id);
      if (note) onOpenNote(note);
    });
  });

  container.querySelectorAll("[data-note-pin]").forEach((btn) => {
    btn.addEventListener("click", (e) => {
      e.stopPropagation();
      const id = btn.getAttribute("data-note-pin");
      const note = notes.find((n) => n.id === id);
      if (note) onTogglePin(note);
    });
  });

  container.querySelectorAll("[data-note-del]").forEach((btn) => {
    btn.addEventListener("click", (e) => {
      e.stopPropagation();
      const id = btn.getAttribute("data-note-del");
      const note = notes.find((n) => n.id === id);
      if (note) onDeleteNote(note);
    });
  });
}

export function openNoteEditorModal({
  modalRoot,
  initialNote,
  isExisting,
  onSave,
  onDelete,
  onToast,
}) {
  if (activeVoiceController) {
    activeVoiceController.dispose();
    activeVoiceController = null;
  }
  if (saveTimer) {
    clearTimeout(saveTimer);
    saveTimer = null;
  }

  const draft = initialNote
    ? {
        id: initialNote.id,
        title: String(initialNote.title || ""),
        blocks: normalizeBlocks(initialNote.blocks).map((b) => ({ ...b })),
        pinned: Boolean(initialNote.pinned),
      }
    : createEmptyNoteDraft();

  let hasPersisted = Boolean(isExisting);
  let isDirty = false;
  let saveStateText = isExisting ? "Salvo" : "Novo rascunho";
  let saveIsError = false;
  let focusedIndex = 0;
  let selectedModelKey = loadPreferredWhisperModel();
  let voiceState = { phase: "idle", progress: 0, message: "", secs: 0 };

  const isEmpty = () => !draft.title.trim() && draft.blocks.every((b) => !b.text.trim());

  const persistNow = async () => {
    if (!isDirty && hasPersisted) return;
    if (isEmpty() && !hasPersisted) return;
    saveStateText = "Salvando…";
    saveIsError = false;
    updateHeaderStatus();
    try {
      await onSave({
        id: draft.id,
        title: draft.title.trim().slice(0, MAX_NOTE_TITLE_LEN),
        blocks: draft.blocks,
        plainText: blocksToPlainText(draft.blocks),
        pinned: draft.pinned,
      });
      hasPersisted = true;
      isDirty = false;
      saveStateText = "Salvo";
      saveIsError = false;
    } catch (err) {
      saveStateText = "Erro ao salvar";
      saveIsError = true;
      onToast?.(`Erro ao salvar nota: ${err?.message || err}`);
    }
    updateHeaderStatus();
  };

  const scheduleSave = () => {
    isDirty = true;
    saveStateText = "Alterações pendentes…";
    saveIsError = false;
    updateHeaderStatus();
    if (saveTimer) clearTimeout(saveTimer);
    saveTimer = setTimeout(() => {
      persistNow();
    }, 600);
  };

  const updateHeaderStatus = () => {
    const el = modalRoot.querySelector("#noteSaveStatus");
    if (!el) return;
    el.textContent = saveStateText;
    el.classList.toggle("error", saveIsError);
  };

  const autoResizeTextarea = (ta) => {
    ta.style.height = "auto";
    ta.style.height = `${ta.scrollHeight}px`;
  };

  const voice = new LocalWhisperVoice({
    modelKey: selectedModelKey,
    onStatus: (st) => {
      voiceState = { ...voiceState, ...st };
      renderVoiceArea();
      renderVoiceButton();
    },
    onTimer: (secs) => {
      voiceState.secs = secs;
      renderVoiceArea();
    },
    onText: (spoken) => {
      if (!spoken) {
        onToast?.("Nenhuma fala detectada.");
        return;
      }
      const target = draft.blocks[focusedIndex] || draft.blocks[draft.blocks.length - 1];
      if (target) {
        const sep = !target.text.trim() || target.text.endsWith(" ") ? "" : " ";
        target.text = (target.text + sep + spoken).slice(0, MAX_BLOCK_TEXT_LEN);
      } else {
        draft.blocks.push(createBlock("text", spoken));
      }
      renderBlocks(focusedIndex);
      scheduleSave();
      onToast?.("Texto inserido localmente!");
    },
  });
  activeVoiceController = voice;

  const closeModal = async () => {
    if (saveTimer) {
      clearTimeout(saveTimer);
      saveTimer = null;
    }
    if (activeVoiceController) {
      activeVoiceController.dispose();
      activeVoiceController = null;
    }
    await persistNow();
    modalRoot.classList.add("hidden");
    modalRoot.innerHTML = "";
  };

  modalRoot.innerHTML = `
    <div class="modal-card wide note-editor-modal" role="dialog" aria-modal="true" aria-label="Editor de nota">
      <div class="note-editor-header">
        <span id="noteSaveStatus" class="note-save-status">${esc(saveStateText)}</span>
        <div style="display:flex;align-items:center;gap:4px;">
          <button type="button" id="editorPinBtn" class="note-icon-btn ${draft.pinned ? "active" : ""}" title="Fixar no topo">${draft.pinned ? "📌" : "📍"}</button>
          <button type="button" id="editorDeleteBtn" class="note-icon-btn" title="Excluir nota" ${!hasPersisted ? "style='display:none;'" : ""}>🗑️</button>
          <button type="button" id="editorCloseBtn" class="btn btn-tonal btn-sm">Concluir</button>
        </div>
      </div>

      <div id="noteVoiceBannerWrap"></div>

      <input
        id="noteTitleInput"
        class="note-title-input"
        type="text"
        maxlength="${MAX_NOTE_TITLE_LEN}"
        placeholder="Título (opcional)"
        value="${esc(draft.title)}"
      />

      <div id="noteBlocksScroll" class="note-blocks-scroll"></div>

      <div class="note-editor-toolbar">
        <div class="note-format-group">
          <button type="button" class="note-tool-btn" data-fmt="text" title="Texto simples">T</button>
          <button type="button" class="note-tool-btn" data-fmt="bullet" title="Lista com bullets">•</button>
          <button type="button" class="note-tool-btn" data-fmt="number" title="Lista numerada">1.</button>
          <button type="button" class="note-tool-btn" data-fmt="check" title="Checkpoint">☑</button>
          <button type="button" class="note-tool-btn" id="noteAddLineBtn" title="Adicionar linha">+</button>
        </div>
        <button type="button" id="noteVoiceBtn" class="note-voice-btn" title="Gravar e transcrever localmente com Whisper">
          🎤 Voz local
        </button>
      </div>
      <div class="note-voice-meta">
        <label class="note-model-label" for="noteWhisperModelSelect">
          Modelo local
          <select id="noteWhisperModelSelect" class="note-model-select" aria-label="Modelo Whisper local">
            ${WHISPER_MODEL_OPTIONS.map(
              (opt) =>
                `<option value="${opt.key}" ${opt.key === selectedModelKey ? "selected" : ""}>${esc(opt.label)} · ${esc(opt.sizeHint)}</option>`
            ).join("")}
          </select>
        </label>
        <div class="note-privacy-tag">
          🔒 100% local (áudio não sai do aparelho). Na 1ª vez o modelo é salvo no navegador. No celular, o <strong>app Android</strong> usa reconhecimento offline nativo em PT-BR (mais rápido e fiel).
        </div>
      </div>
    </div>
  `;
  modalRoot.classList.remove("hidden");

  const renderVoiceButton = () => {
    const btn = modalRoot.querySelector("#noteVoiceBtn");
    const sel = modalRoot.querySelector("#noteWhisperModelSelect");
    const isBusy =
      voiceState.phase === "recording" ||
      voiceState.phase === "transcribing" ||
      voiceState.phase === "loading";
    if (sel) sel.disabled = isBusy;
    if (!btn) return;
    if (voiceState.phase === "recording") {
      btn.classList.add("recording");
      btn.textContent = `⏹ Parar (${formatTimer(voiceState.secs || 0)})`;
    } else {
      btn.classList.remove("recording");
      btn.textContent = voiceState.phase === "transcribing" || voiceState.phase === "loading" ? "⏳ Processando…" : "🎤 Voz local";
    }
  };

  const renderVoiceArea = () => {
    const wrap = modalRoot.querySelector("#noteVoiceBannerWrap");
    if (!wrap) return;
    if (voiceState.phase === "idle" || voiceState.phase === "ready") {
      wrap.innerHTML = "";
      return;
    }
    const isErr = voiceState.phase === "error";
    const showProgress = voiceState.phase === "loading";
    const canCancel = voiceState.phase === "loading" || voiceState.phase === "transcribing";
    wrap.innerHTML = `
      <div class="note-voice-banner ${isErr ? "error" : ""}">
        <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;">
          <span>${esc(voiceState.message || "Processando localmente…")}${voiceState.phase === "recording" ? ` (${formatTimer(voiceState.secs || 0)})` : ""}</span>
          ${
            isErr
              ? `<button type="button" id="closeVoiceErrBtn" class="note-icon-btn" style="width:28px;height:28px;" aria-label="Fechar aviso">✕</button>`
              : canCancel
                ? `<button type="button" id="cancelVoiceBtn" class="btn btn-tonal btn-sm" style="min-height:28px;padding:0 10px;">Cancelar</button>`
                : ""
          }
        </div>
        ${
          showProgress
            ? `<div class="note-voice-progress"><span style="width:${Math.max(4, Math.min(100, voiceState.progress || 0))}%;"></span></div>`
            : ""
        }
      </div>
    `;
    wrap.querySelector("#closeVoiceErrBtn")?.addEventListener("click", () => {
      voiceState = { phase: "idle", progress: 0, message: "", secs: 0 };
      renderVoiceArea();
    });
    wrap.querySelector("#cancelVoiceBtn")?.addEventListener("click", () => {
      voice.cancel();
      voiceState = { phase: "idle", progress: 0, message: "", secs: 0 };
      renderVoiceArea();
      renderVoiceButton();
    });
  };

  const updateToolbarActive = () => {
    const activeType = draft.blocks[focusedIndex]?.type || "text";
    modalRoot.querySelectorAll("[data-fmt]").forEach((btn) => {
      btn.classList.toggle("active", btn.getAttribute("data-fmt") === activeType);
    });
  };

  const renderBlocks = (focusIdx = null) => {
    const scroll = modalRoot.querySelector("#noteBlocksScroll");
    if (!scroll) return;
    const ordinals = computeNumberOrdinals(draft.blocks);
    scroll.innerHTML = draft.blocks
      .map((b, idx) => {
        const prefix =
          b.type === "bullet"
            ? `<span class="note-block-prefix">•</span>`
            : b.type === "number"
              ? `<span class="note-block-prefix">${ordinals.get(b.id) || idx + 1}.</span>`
              : b.type === "check"
                ? `<input type="checkbox" class="note-block-check" data-chk-idx="${idx}" ${b.checked ? "checked" : ""} aria-label="Marcar checkpoint" />`
                : "";
        return `
          <div class="note-block-row">
            ${prefix}
            <textarea
              class="note-block-input ${b.type === "check" && b.checked ? "checked" : ""}"
              rows="1"
              data-block-idx="${idx}"
              maxlength="${MAX_BLOCK_TEXT_LEN}"
              placeholder="${idx === 0 ? "Escreva sua nota aqui…" : "Item..."}"
            >${esc(b.text)}</textarea>
            ${
              draft.blocks.length > 1
                ? `<button type="button" class="note-icon-btn" data-rm-idx="${idx}" title="Remover linha" style="width:28px;height:28px;opacity:0.5;">✕</button>`
                : ""
            }
          </div>
        `;
      })
      .join("");

    scroll.querySelectorAll("[data-block-idx]").forEach((ta) => {
      const idx = Number(ta.getAttribute("data-block-idx"));
      autoResizeTextarea(ta);
      ta.addEventListener("focus", () => {
        focusedIndex = idx;
        updateToolbarActive();
      });
      ta.addEventListener("input", () => {
        draft.blocks[idx].text = ta.value.slice(0, MAX_BLOCK_TEXT_LEN);
        autoResizeTextarea(ta);
        scheduleSave();
      });
      ta.addEventListener("keydown", (e) => {
        if (e.key === "Enter" && !e.shiftKey) {
          e.preventDefault();
          const res = handleEnterOnBlock(draft.blocks, idx);
          draft.blocks = res.blocks;
          focusedIndex = res.focusIndex;
          renderBlocks(focusedIndex);
          scheduleSave();
        } else if (e.key === "Backspace" && ta.value === "" && draft.blocks.length > 1) {
          e.preventDefault();
          const res = handleBackspaceOnEmptyBlock(draft.blocks, idx);
          draft.blocks = res.blocks;
          focusedIndex = res.focusIndex;
          renderBlocks(focusedIndex);
          scheduleSave();
        }
      });
    });

    scroll.querySelectorAll("[data-chk-idx]").forEach((chk) => {
      const idx = Number(chk.getAttribute("data-chk-idx"));
      chk.addEventListener("change", () => {
        draft.blocks[idx].checked = chk.checked;
        const ta = scroll.querySelector(`[data-block-idx="${idx}"]`);
        if (ta) ta.classList.toggle("checked", chk.checked);
        scheduleSave();
      });
    });

    scroll.querySelectorAll("[data-rm-idx]").forEach((rm) => {
      const idx = Number(rm.getAttribute("data-rm-idx"));
      rm.addEventListener("click", () => {
        if (draft.blocks.length <= 1) return;
        draft.blocks.splice(idx, 1);
        focusedIndex = Math.max(0, Math.min(idx, draft.blocks.length - 1));
        renderBlocks(focusedIndex);
        scheduleSave();
      });
    });

    if (focusIdx !== null) {
      const targetTa = scroll.querySelector(`[data-block-idx="${focusIdx}"]`);
      if (targetTa) {
        targetTa.focus();
        try {
          targetTa.setSelectionRange(targetTa.value.length, targetTa.value.length);
        } catch {
          // ignore
        }
      }
    }
    updateToolbarActive();
  };

  renderBlocks(null);
  renderVoiceButton();

  modalRoot.querySelector("#noteTitleInput").addEventListener("input", (e) => {
    draft.title = e.target.value.slice(0, MAX_NOTE_TITLE_LEN);
    scheduleSave();
  });

  modalRoot.querySelector("#editorPinBtn").addEventListener("click", (e) => {
    draft.pinned = !draft.pinned;
    e.currentTarget.classList.toggle("active", draft.pinned);
    e.currentTarget.textContent = draft.pinned ? "📌" : "📍";
    scheduleSave();
  });

  modalRoot.querySelector("#editorDeleteBtn").addEventListener("click", async () => {
    if (!confirm("Excluir esta nota da sua conta Google?")) return;
    if (saveTimer) clearTimeout(saveTimer);
    if (activeVoiceController) {
      activeVoiceController.dispose();
      activeVoiceController = null;
    }
    await onDelete(draft.id);
    modalRoot.classList.add("hidden");
    modalRoot.innerHTML = "";
  });

  modalRoot.querySelector("#editorCloseBtn").addEventListener("click", closeModal);
  modalRoot.onclick = (e) => {
    if (e.target === modalRoot) closeModal();
  };

  modalRoot.querySelectorAll("[data-fmt]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const fmt = btn.getAttribute("data-fmt");
      const target = draft.blocks[focusedIndex] || draft.blocks[0];
      if (!target) return;
      target.type = fmt;
      if (fmt !== "check") target.checked = false;
      renderBlocks(focusedIndex);
      scheduleSave();
    });
  });

  modalRoot.querySelector("#noteAddLineBtn").addEventListener("click", () => {
    if (draft.blocks.length >= MAX_NOTE_BLOCKS) return;
    const type = draft.blocks[focusedIndex]?.type || "text";
    draft.blocks.push(createBlock(type, ""));
    focusedIndex = draft.blocks.length - 1;
    renderBlocks(focusedIndex);
    scheduleSave();
  });

  modalRoot.querySelector("#noteWhisperModelSelect")?.addEventListener("change", (e) => {
    selectedModelKey = normalizeWhisperModelKey(e.target.value);
    savePreferredWhisperModel(selectedModelKey);
    voice.setModel(selectedModelKey);
    const chosen = WHISPER_MODEL_OPTIONS.find((opt) => opt.key === selectedModelKey);
    onToast?.(
      `Modelo ajustado para Whisper ${chosen?.label || selectedModelKey} (download único ao gravar).`
    );
  });

  modalRoot.querySelector("#noteVoiceBtn").addEventListener("click", () => {
    if (voiceState.phase === "recording") {
      voice.stopRecording();
    } else if (voiceState.phase !== "transcribing" && voiceState.phase !== "loading") {
      voice.startRecording();
    }
  });
}
