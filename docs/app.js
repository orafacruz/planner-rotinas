import {
  buildLogLookup,
  computeCategoryRankings,
  computeCategoryTodaySummary,
  computeMonthlyHeatmap,
  computePendingEligibleToday,
  computePeriodRate,
  computeRoutineStreaks,
  computeWeeklyProgress,
  getYesterdayDateStr,
  isRoutineEligibleOnDate,
  toLocalDateStr,
} from "./analytics.js";
import { DEFAULT_FIREBASE_CONFIG } from "./firebase-config.js";
import {
  PlannerCloud,
  isAdminUser,
  shortIdSuffix,
  slugifyId,
} from "./firebase-sync.js";
import { openNoteEditorModal, renderNotesTab } from "./notes-ui.js";

const COLOR_OPTIONS = [
  { key: "mint", label: "Menta" },
  { key: "amber", label: "Âmbar" },
  { key: "indigo", label: "Índigo" },
  { key: "sky", label: "Azul" },
  { key: "lavender", label: "Lavanda" },
  { key: "rose", label: "Rosa" },
];

const ICON_MAP = {
  favorite: "❤️",
  home: "🏠",
  work: "💼",
  fitness: "💪",
  run: "🏃",
  spa: "🧘",
  book: "📚",
  school: "🎓",
  money: "💰",
  cafe: "☕",
  games: "🎮",
  dice: "🎲",
  shopping: "🛍️",
  star: "⭐",
};

const ICON_OPTIONS = [
  { key: "favorite", label: "Saúde" },
  { key: "home", label: "Casa" },
  { key: "work", label: "Trabalho" },
  { key: "fitness", label: "Treino" },
  { key: "run", label: "Movimento" },
  { key: "spa", label: "Mente" },
  { key: "book", label: "Leitura" },
  { key: "school", label: "Estudo" },
  { key: "money", label: "Finanças" },
  { key: "cafe", label: "Pausa" },
  { key: "games", label: "Lazer" },
  { key: "dice", label: "Jogos" },
  { key: "shopping", label: "Rotina" },
  { key: "star", label: "Geral" },
];

const DAY_LABELS = [
  { id: 1, short: "Dom" },
  { id: 2, short: "Seg" },
  { id: 3, short: "Ter" },
  { id: 4, short: "Qua" },
  { id: 5, short: "Qui" },
  { id: 6, short: "Sex" },
  { id: 7, short: "Sáb" },
];

const state = {
  cloud: null,
  user: null,
  unsub: null,
  tab: "routines",
  selectedCategoryId: null,
  dayMode: "today", // "today" | "yesterday"
  onlyEligibleDay: false,
  pendingCollapsed: localStorage.getItem("planner_pending_collapsed") === "true",
  pendingGroupMode: localStorage.getItem("planner_pending_group_mode") === "category" ? "category" : "free",
  pendingReorderMode: false,
  categoryReorderMode: false,
  insightsDays: 7,
  heatmapYear: new Date().getFullYear(),
  heatmapMonth: new Date().getMonth(),
  heatmapCategoryId: "all",
  heatmapSelectedDate: toLocalDateStr(),
  categories: [],
  routines: [],
  logs: [],
  notes: [],
  notesSearchQuery: "",
  syncStatus: "offline",
  syncText: "Aguardando login",
  deferredPrompt: null,
};

const FEEDBACK_TOPICS = [
  { key: "o_que_gostei", label: "✨ O que gostei" },
  { key: "o_que_pode_melhorar", label: "🛠️ O que pode melhorar" },
  { key: "encontrei_erro", label: "🐞 Encontrei um erro" },
  { key: "sugestao_recurso", label: "💡 Sugestão de recurso" },
  { key: "visual_usabilidade", label: "🎨 Visual e usabilidade" },
];

const FEEDBACK_TOPIC_MAP = Object.fromEntries(FEEDBACK_TOPICS.map((t) => [t.key, t.label]));

const FEEDBACK_RATINGS = [
  { value: 1, emoji: "😞", label: "Precisa melhorar muito" },
  { value: 2, emoji: "🙁", label: "Abaixo do esperado" },
  { value: 3, emoji: "😐", label: "Está ok" },
  { value: 4, emoji: "🙂", label: "Estou gostando" },
  { value: 5, emoji: "🤩", label: "Adorando o Planner!" },
];

const FEEDBACK_STATUS_META = {
  novo: { label: "Novo", cls: "status-novo" },
  em_analise: { label: "Em análise", cls: "status-em_analise" },
  concluido: { label: "Concluído", cls: "status-concluido" },
  arquivado: { label: "Arquivado", cls: "status-arquivado" },
};

const PAGE_LABELS = {
  routines: "Rotinas",
  insights: "Insights",
  categories: "Categorias",
  notes: "Notas",
  account: "Conta",
};

const TOPIC_PLACEHOLDERS = {
  encontrei_erro: "Conte o que aconteceu, em qual tela você estava e como repetir o erro...",
  sugestao_recurso: "Qual funcionalidade facilitaria sua rotina? Conte como você imagina ela...",
  visual_usabilidade: "O que ficou confuso, apertado ou poderia ficar mais bonito e rápido?",
  o_que_pode_melhorar: "O que poderia ser mais simples ou funcionar melhor para você?",
  o_que_gostei: "Que bom saber! O que mais tem funcionado bem no seu dia a dia?",
};

const FEEDBACK_COOLDOWN_MS = 15000;
let lastFeedbackSentAt = 0;
let feedbackUnsub = null;

// DOM references
const authView = document.getElementById("authView");
const appView = document.getElementById("appView");
const subtleFooter = document.getElementById("subtleFooter");
const bottomNav = document.getElementById("bottomNav");
const desktopNav = document.getElementById("desktopNav");
const syncPill = document.getElementById("syncPill");
const syncDot = document.getElementById("syncDot");
const syncText = document.getElementById("syncText");
const modalRoot = document.getElementById("modalRoot");
const toastEl = document.getElementById("toast");
const themeToggle = document.getElementById("themeToggle");
const installBtn = document.getElementById("installBtn");

function escapeHtml(value) {
  return String(value ?? "")
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;")
    .replaceAll("'", "&#039;");
}

function showToast(msg) {
  toastEl.textContent = msg;
  toastEl.classList.remove("hidden");
  clearTimeout(showToast._timer);
  showToast._timer = setTimeout(() => toastEl.classList.add("hidden"), 2600);
}

function applyTheme(theme) {
  document.documentElement.setAttribute("data-theme", theme);
  localStorage.setItem("planner_theme", theme);
  themeToggle.textContent = theme === "dark" ? "☀️" : "🌙";
}

function initTheme() {
  const saved = localStorage.getItem("planner_theme");
  const prefersDark = window.matchMedia && window.matchMedia("(prefers-color-scheme: dark)").matches;
  applyTheme(saved || (prefersDark ? "dark" : "light"));
}

themeToggle.addEventListener("click", () => {
  const current = document.documentElement.getAttribute("data-theme");
  applyTheme(current === "dark" ? "light" : "dark");
});

window.addEventListener("beforeinstallprompt", (e) => {
  e.preventDefault();
  state.deferredPrompt = e;
  installBtn.classList.remove("hidden");
});

installBtn.addEventListener("click", async () => {
  if (!state.deferredPrompt) return;
  state.deferredPrompt.prompt();
  await state.deferredPrompt.userChoice;
  state.deferredPrompt = null;
  installBtn.classList.add("hidden");
});

function setSyncBadge(mode, text) {
  state.syncStatus = mode;
  state.syncText = text;
  syncDot.className = "sync-dot" + (mode === "online" ? " online" : mode === "error" ? " error" : "");
  syncText.textContent = text;
}

function setActiveTab(tab) {
  state.tab = tab;
  if (tab !== "routines") state.selectedCategoryId = null;
  document.querySelectorAll("[data-tab]").forEach((btn) => {
    btn.classList.toggle("active", btn.getAttribute("data-tab") === tab);
  });
  renderApp();
}

desktopNav.addEventListener("click", (e) => {
  const btn = e.target.closest("[data-tab]");
  if (btn) setActiveTab(btn.getAttribute("data-tab"));
});

bottomNav.addEventListener("click", (e) => {
  const btn = e.target.closest("[data-tab]");
  if (btn) setActiveTab(btn.getAttribute("data-tab"));
});

function showScreen(name) {
  authView.classList.toggle("hidden", name !== "auth");
  appView.classList.toggle("hidden", name !== "app");
  subtleFooter.classList.toggle("hidden", name !== "app");
  bottomNav.classList.toggle("hidden", name !== "app");
  desktopNav.classList.toggle("hidden", name !== "app");
  syncPill.classList.toggle("hidden", name !== "app");
}

function iconFor(iconKey) {
  return ICON_MAP[iconKey] || "⭐";
}

function colorClass(colorKey) {
  const valid = COLOR_OPTIONS.some((c) => c.key === colorKey);
  return `color-${valid ? colorKey : "lavender"}`;
}

function getEffectiveCategories() {
  if (state.categories.length) return state.categories;
  return [
    { id: "saude", name: "Saúde", colorKey: "mint", iconKey: "favorite", order: 0 },
    { id: "casa", name: "Casa", colorKey: "amber", iconKey: "home", order: 1 },
    { id: "trabalho", name: "Trabalho", colorKey: "indigo", iconKey: "work", order: 2 },
  ];
}

function ringSvg(ratio) {
  const r = 17;
  const c = 2 * Math.PI * r;
  const pct = Math.max(0, Math.min(1, ratio));
  const offset = c * (1 - pct);
  return `
    <svg class="cat-ring" viewBox="0 0 44 44" aria-hidden="true">
      <circle cx="22" cy="22" r="${r}" fill="none" stroke="currentColor" stroke-opacity="0.2" stroke-width="5" />
      <circle cx="22" cy="22" r="${r}" fill="none" stroke="currentColor" stroke-width="5"
        stroke-linecap="round" stroke-dasharray="${c.toFixed(1)}" stroke-dashoffset="${offset.toFixed(1)}"
        transform="rotate(-90 22 22)" />
    </svg>
  `;
}

function renderApp() {
  if (!state.user) return;
  const lookup = buildLogLookup(state.logs);
  const todayStr = toLocalDateStr();
  const streaks = computeRoutineStreaks(state.routines, lookup, todayStr);

  if (state.tab === "routines") {
    if (state.selectedCategoryId) {
      renderCategoryDetail(lookup, streaks, todayStr);
    } else {
      renderRoutinesHome(lookup, streaks, todayStr);
    }
  } else if (state.tab === "insights") {
    renderInsights(lookup, streaks, todayStr);
  } else if (state.tab === "categories") {
    renderCategoriesManager();
  } else if (state.tab === "notes") {
    renderNotesTab({
      container: appView,
      notes: state.notes,
      searchQuery: state.notesSearchQuery,
      onSearchChange: (val) => {
        state.notesSearchQuery = val;
        renderApp();
      },
      onNewNote: () => openNoteEditor(null, false),
      onOpenNote: (note) => openNoteEditor(note, true),
      onTogglePin: async (note) => {
        try {
          await state.cloud.toggleNotePin(state.user.uid, note.id, !note.pinned);
          showToast(!note.pinned ? "Nota fixada no topo." : "Nota desafixada.");
        } catch (err) {
          showToast(`Erro ao fixar nota: ${err.message || err}`);
        }
      },
      onDeleteNote: async (note) => {
        if (!confirm("Excluir esta nota da sua conta Google?")) return;
        try {
          await state.cloud.deleteNote(state.user.uid, note.id);
          showToast("Nota excluída.");
        } catch (err) {
          showToast(`Erro ao excluir nota: ${err.message || err}`);
        }
      },
    });
  } else {
    renderAccount();
  }
}

function openNoteEditor(initialNote, isExisting) {
  openNoteEditorModal({
    modalRoot,
    initialNote,
    isExisting,
    onSave: (payload) => state.cloud.upsertNote(state.user.uid, payload),
    onDelete: async (noteId) => {
      try {
        await state.cloud.deleteNote(state.user.uid, noteId);
        showToast("Nota excluída.");
      } catch (err) {
        showToast(`Erro ao excluir nota: ${err.message || err}`);
      }
    },
    onToast: showToast,
  });
}

function accentClass(colorKey) {
  const valid = COLOR_OPTIONS.some((c) => c.key === colorKey);
  return `accent-${valid ? colorKey : "lavender"}`;
}

function accentVar(colorKey) {
  const valid = COLOR_OPTIONS.some((c) => c.key === colorKey);
  return `var(--${valid ? colorKey : "lavender"}-accent)`;
}

async function persistRoutineOrder(newGlobalList, toastMsg = "Ordem salva!") {
  if (!state.user || !state.cloud) return;
  const changed = [];
  const updated = newGlobalList.map((r, idx) => {
    if ((r.order ?? idx) !== idx) {
      changed.push({ ...r, order: idx });
    }
    return { ...r, order: idx };
  });
  state.routines = updated;
  renderApp();
  if (!changed.length) return;
  try {
    await Promise.all(
      changed.map((r) => state.cloud.upsertRoutine(state.user.uid, r, r.order))
    );
    showToast(toastMsg);
  } catch (err) {
    showToast("Erro ao salvar ordem: " + (err.message || err));
  }
}

function applySubsetOrderToGlobal(orderedSubsetIds, toastMsg = "Ordem salva!") {
  const idSet = new Set(orderedSubsetIds);
  const byId = new Map(state.routines.map((r) => [r.id, r]));
  let cursor = 0;
  const newGlobal = state.routines.map((r) => {
    if (!idSet.has(r.id)) return r;
    const replacement = byId.get(orderedSubsetIds[cursor++]);
    return replacement || r;
  });
  return persistRoutineOrder(newGlobal, toastMsg);
}

function moveSubsetItem(subsetIds, id, delta) {
  const idx = subsetIds.indexOf(id);
  const target = idx + delta;
  if (idx < 0 || target < 0 || target >= subsetIds.length) return;
  const next = [...subsetIds];
  [next[idx], next[target]] = [next[target], next[idx]];
  applySubsetOrderToGlobal(next);
}

function dropSubsetItem(subsetIds, dragId, targetId) {
  if (!dragId || !targetId || dragId === targetId) return;
  const from = subsetIds.indexOf(dragId);
  const to = subsetIds.indexOf(targetId);
  if (from < 0 || to < 0) return;
  const next = [...subsetIds];
  const [moved] = next.splice(from, 1);
  next.splice(to, 0, moved);
  applySubsetOrderToGlobal(next);
}

function sortCategoryAlphabetically(catId) {
  const cats = getEffectiveCategories();
  const validCatIds = new Set(cats.map((c) => c.id));
  const fallbackId = cats[0].id;
  const inCat = state.routines.filter((r) =>
    (validCatIds.has(r.categoryId) ? r.categoryId : fallbackId) === catId
  );
  if (inCat.length <= 1) return;
  const collator = new Intl.Collator("pt-BR", { sensitivity: "base" });
  const habitsSorted = inCat.filter((r) => !r.negative).sort((a, b) => collator.compare(a.name, b.name));
  const avoidsSorted = inCat.filter((r) => r.negative).sort((a, b) => collator.compare(a.name, b.name));
  const sortedIds = [...habitsSorted, ...avoidsSorted].map((r) => r.id);
  applySubsetOrderToGlobal(sortedIds, "Ordenado de A–Z!");
}

function bindDragReorder(containerSelector, cardAttr, getSubsetIds) {
  let draggingId = null;
  appView.querySelectorAll(`${containerSelector} [${cardAttr}]`).forEach((card) => {
    card.addEventListener("dragstart", (e) => {
      draggingId = card.getAttribute(cardAttr);
      card.classList.add("dragging");
      try {
        e.dataTransfer.effectAllowed = "move";
        e.dataTransfer.setData("text/plain", draggingId);
      } catch {}
    });
    card.addEventListener("dragend", () => {
      draggingId = null;
      appView.querySelectorAll(".dragging, .drag-over").forEach((el) => {
        el.classList.remove("dragging", "drag-over");
      });
    });
    card.addEventListener("dragover", (e) => {
      e.preventDefault();
      const targetId = card.getAttribute(cardAttr);
      if (draggingId && draggingId !== targetId) {
        card.classList.add("drag-over");
      }
    });
    card.addEventListener("dragleave", () => {
      card.classList.remove("drag-over");
    });
    card.addEventListener("drop", (e) => {
      e.preventDefault();
      card.classList.remove("drag-over");
      const targetId = card.getAttribute(cardAttr);
      const sourceId = draggingId || e.dataTransfer?.getData("text/plain");
      if (sourceId && targetId && sourceId !== targetId) {
        dropSubsetItem(getSubsetIds(), sourceId, targetId);
      }
    });
  });
}

function renderRoutinesHome(lookup, streaks, todayStr) {
  const cats = getEffectiveCategories();
  const validCatIds = new Set(cats.map((c) => c.id));
  const fallbackId = cats[0].id;
  const catById = new Map(cats.map((c) => [c.id, c]));

  const pendingList = computePendingEligibleToday(state.routines, lookup, todayStr);
  const pendingIds = pendingList.map((r) => r.id);

  const resolveCat = (r) => catById.get(validCatIds.has(r.categoryId) ? r.categoryId : fallbackId) || cats[0];

  const renderPendingCard = (r, idx, listIds, allowReorder) => {
    const cat = resolveCat(r);
    const count = lookup.byDateAndRoutine.get(`${todayStr}|${r.id}`) || 0;
    const goal = r.negative ? Math.max(0, r.dailyGoal) : Math.max(1, r.dailyGoal);
    const weekly = computeWeeklyProgress(r, lookup, todayStr);
    const streakObj = streaks.get(r.id) || { currentStreak: 0, isWeeklyStreak: false };
    const streakUnit = streakObj.isWeeklyStreak ? " sem" : "d";
    const weeklyLabel = weekly.bonusDays > 0
      ? `Sem ${weekly.daysDone}/${weekly.weeklyGoal} (+${weekly.bonusDays})`
      : `Sem ${weekly.daysDone}/${weekly.weeklyGoal}`;

    return `
      <div class="pending-card ${r.negative ? "avoid" : ""}" draggable="${allowReorder ? "true" : "false"}" data-pending-card="${escapeHtml(r.id)}">
        <div class="pending-accent ${accentClass(cat.colorKey)}"></div>
        <div class="pending-body">
          ${allowReorder ? `<span class="drag-handle" title="Arraste para reordenar" aria-hidden="true">⋮⋮</span>` : ""}
          <div class="routine-info">
            <p class="routine-name">${escapeHtml(r.name)}</p>
            <div class="badges">
              <span class="pill ${colorClass(cat.colorKey)}">${iconFor(cat.iconKey)} ${escapeHtml(cat.name)}</span>
              <span class="pill ${r.negative ? "avoid" : ""}">${r.negative ? `Limite ${goal}` : `Meta ${goal}`}</span>
              <span class="pill ${weekly.bonusDays > 0 ? "bonus" : ""}">${weeklyLabel}</span>
              ${streakObj.currentStreak > 0 ? `<span class="pill streak">🔥 ${streakObj.currentStreak}${streakUnit}</span>` : ""}
            </div>
          </div>
          ${allowReorder && state.pendingReorderMode ? `
            <div class="reorder-arrows">
              <button class="icon-btn" type="button" data-pmove-up="${escapeHtml(r.id)}" ${idx === 0 ? "disabled" : ""} aria-label="Mover para cima">↑</button>
              <button class="icon-btn" type="button" data-pmove-down="${escapeHtml(r.id)}" ${idx === listIds.length - 1 ? "disabled" : ""} aria-label="Mover para baixo">↓</button>
            </div>
          ` : `
            <div class="stepper">
              <button class="step-btn" type="button" data-dec="${escapeHtml(r.id)}" aria-label="Diminuir">−</button>
              <span class="step-count">${count}</span>
              <button class="step-btn plus" type="button" data-inc="${escapeHtml(r.id)}" aria-label="Aumentar">+</button>
            </div>
          `}
        </div>
      </div>
    `;
  };

  let pendingBodyHtml = "";
  if (!state.pendingCollapsed) {
    if (pendingList.length === 0) {
      pendingBodyHtml = `<div class="pending-empty">✓ Tudo em dia hoje — nenhuma rotina pendente!</div>`;
    } else if (state.pendingGroupMode === "category") {
      pendingBodyHtml = cats
        .map((cat) => {
          const items = pendingList.filter((r) => resolveCat(r).id === cat.id);
          if (!items.length) return "";
          const ids = items.map((r) => r.id);
          return `
            <div class="pending-group">
              <div class="pending-group-title">
                <span class="pending-dot" style="background:${accentVar(cat.colorKey)}"></span>
                <span>${iconFor(cat.iconKey)} ${escapeHtml(cat.name)} (${items.length})</span>
              </div>
              <div class="pending-grid">
                ${items.map((r, i) => renderPendingCard(r, i, ids, false)).join("")}
              </div>
            </div>
          `;
        })
        .join("");
    } else {
      pendingBodyHtml = `
        <div class="pending-grid" id="pendingFreeGrid">
          ${pendingList.map((r, i) => renderPendingCard(r, i, pendingIds, true)).join("")}
        </div>
        ${pendingList.length > 1 ? `<p class="pending-hint">Arraste pelo ícone ⋮⋮ ou toque em <strong>Reordenar</strong> para usar setas ↑/↓ — a ordem fica salva na nuvem.</p>` : ""}
      `;
    }
  }

  const previewDots = pendingList
    .slice(0, 6)
    .map((r) => `<span class="pending-dot" style="background:${accentVar(resolveCat(r).colorKey)}"></span>`)
    .join("");

  const cardsHtml = cats
    .map((cat) => {
      const catRoutines = state.routines.filter((r) =>
        (validCatIds.has(r.categoryId) ? r.categoryId : fallbackId) === cat.id
      );
      const habits = catRoutines.filter((r) => !r.negative);
      const avoids = catRoutines.filter((r) => r.negative);
      const todaySummary = computeCategoryTodaySummary(catRoutines, lookup, todayStr);
      const metaText = todaySummary.totalRoutines === 0
        ? "0 rotinas cadastradas"
        : todaySummary.eligibleCount === 0
        ? `Descanso hoje · ${todaySummary.offCount} em folga`
        : `${todaySummary.metCount}/${todaySummary.eligibleCount} metas hoje${todaySummary.offCount ? ` · ${todaySummary.offCount} folga` : ""} · ${habits.length} hábito(s) · ${avoids.length} evitar`;
      return `
        <button type="button" class="cat-card ${colorClass(cat.colorKey)}" data-open-cat="${escapeHtml(cat.id)}">
          <div class="cat-top">
            <div class="cat-icon">${iconFor(cat.iconKey)}</div>
            ${ringSvg(todaySummary.ratio)}
          </div>
          <div>
            <h3 class="cat-title">${escapeHtml(cat.name)}</h3>
            <p class="cat-meta">${metaText}</p>
          </div>
        </button>
      `;
    })
    .join("");

  appView.innerHTML = `
    <div class="section-header">
      <div>
        <h2>Rotinas</h2>
        <p class="muted">Escolha uma categoria para registrar ou acompanhar seus hábitos.</p>
      </div>
      <div style="display:flex;gap:8px;">
        <button id="newRoutineBtn" class="btn btn-primary btn-sm" type="button">+ Nova rotina</button>
      </div>
    </div>

    ${state.routines.length > 0 ? `
      <section class="pending-panel ${state.pendingCollapsed ? "collapsed" : ""}">
        <div class="pending-header">
          <button id="pendingToggleBtn" class="pending-toggle-btn" type="button" aria-expanded="${!state.pendingCollapsed}">
            <span>${state.pendingCollapsed ? "▸" : "▾"}</span>
            <h3>Pendentes de hoje</h3>
            <span class="pending-count">${pendingList.length}</span>
            ${state.pendingCollapsed && pendingList.length > 0 ? `<span class="pending-dots">${previewDots}</span>` : ""}
          </button>
          ${!state.pendingCollapsed && pendingList.length > 0 ? `
            <div class="pending-actions">
              <div class="segmented">
                <button type="button" data-pgroup="free" class="${state.pendingGroupMode === "free" ? "active" : ""}">Ordem livre</button>
                <button type="button" data-pgroup="category" class="${state.pendingGroupMode === "category" ? "active" : ""}">Por categoria</button>
              </div>
              ${state.pendingGroupMode === "free" && pendingList.length > 1 ? `
                <button id="pendingReorderToggleBtn" class="btn ${state.pendingReorderMode ? "btn-tonal" : "btn-outlined"} btn-sm" type="button">
                  ${state.pendingReorderMode ? "Concluir" : "Reordenar"}
                </button>
              ` : ""}
            </div>
          ` : ""}
        </div>
        ${pendingBodyHtml}
      </section>
    ` : `
      <div class="card" style="margin-bottom:16px;">
        <p class="muted">Nenhuma rotina encontrada na nuvem ainda. Crie sua primeira rotina acima ou abra o app Android conectado nesta mesma conta Google para enviar automaticamente seus dados.</p>
      </div>
    `}

    <div class="bento-grid">${cardsHtml}</div>
  `;

  document.getElementById("pendingToggleBtn")?.addEventListener("click", () => {
    state.pendingCollapsed = !state.pendingCollapsed;
    localStorage.setItem("planner_pending_collapsed", String(state.pendingCollapsed));
    renderApp();
  });
  appView.querySelectorAll("[data-pgroup]").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.pendingGroupMode = btn.getAttribute("data-pgroup");
      if (state.pendingGroupMode !== "free") state.pendingReorderMode = false;
      localStorage.setItem("planner_pending_group_mode", state.pendingGroupMode);
      renderApp();
    });
  });
  document.getElementById("pendingReorderToggleBtn")?.addEventListener("click", () => {
    state.pendingReorderMode = !state.pendingReorderMode;
    renderApp();
  });
  appView.querySelectorAll("[data-pmove-up]").forEach((btn) => {
    btn.addEventListener("click", () => moveSubsetItem(pendingIds, btn.getAttribute("data-pmove-up"), -1));
  });
  appView.querySelectorAll("[data-pmove-down]").forEach((btn) => {
    btn.addEventListener("click", () => moveSubsetItem(pendingIds, btn.getAttribute("data-pmove-down"), 1));
  });
  if (!state.pendingCollapsed && state.pendingGroupMode === "free" && pendingList.length > 1) {
    bindDragReorder("#pendingFreeGrid", "data-pending-card", () => pendingIds);
  }
  appView.querySelectorAll("[data-inc]").forEach((btn) => {
    btn.addEventListener("click", () => adjustRoutineCount(btn.getAttribute("data-inc"), todayStr, 1));
  });
  appView.querySelectorAll("[data-dec]").forEach((btn) => {
    btn.addEventListener("click", () => adjustRoutineCount(btn.getAttribute("data-dec"), todayStr, -1));
  });
  appView.querySelectorAll("[data-open-cat]").forEach((el) => {
    el.addEventListener("click", () => {
      state.selectedCategoryId = el.getAttribute("data-open-cat");
      state.categoryReorderMode = false;
      renderApp();
    });
  });
  document.getElementById("newRoutineBtn")?.addEventListener("click", () => openRoutineModal(null));
}

function renderCategoryDetail(lookup, streaks, todayStr) {
  const cats = getEffectiveCategories();
  const cat = cats.find((c) => c.id === state.selectedCategoryId) || cats[0];
  const validCatIds = new Set(cats.map((c) => c.id));
  const fallbackId = cats[0].id;
  const activeDate = state.dayMode === "yesterday" ? getYesterdayDateStr() : todayStr;
  const dateLabel = state.dayMode === "yesterday" ? "Ontem" : "Hoje";

  const catRoutines = state.routines.filter((r) =>
    (validCatIds.has(r.categoryId) ? r.categoryId : fallbackId) === cat.id
  );
  const visibleRoutines = state.onlyEligibleDay
    ? catRoutines.filter((r) => isRoutineEligibleOnDate(r, activeDate))
    : catRoutines;
  const habits = visibleRoutines.filter((r) => !r.negative);
  const avoids = visibleRoutines.filter((r) => r.negative);
  const habitIds = habits.map((r) => r.id);
  const avoidIds = avoids.map((r) => r.id);
  const offCount = catRoutines.filter((r) => !isRoutineEligibleOnDate(r, activeDate)).length;
  const allowReorder = !state.onlyEligibleDay;

  const renderCard = (r, idx, listIds, kind) => {
    const count = lookup.byDateAndRoutine.get(`${activeDate}|${r.id}`) || 0;
    const goal = r.negative ? Math.max(0, r.dailyGoal) : Math.max(1, r.dailyGoal);
    const ok = r.negative ? count <= goal : count >= goal;
    const isEligible = isRoutineEligibleOnDate(r, activeDate);
    const weekly = computeWeeklyProgress(r, lookup, todayStr);
    const streakObj = streaks.get(r.id) || { currentStreak: 0, bestStreak: 0, isWeeklyStreak: false };
    const streak = streakObj.currentStreak || 0;
    const streakUnit = streakObj.isWeeklyStreak ? " sem" : "d";
    const comment = lookup.commentsByDateAndRoutine.get(`${activeDate}|${r.id}`) || "";
    const pct = r.negative
      ? (count <= goal ? 100 : Math.min(100, (count / Math.max(1, goal)) * 100))
      : Math.min(100, (count / Math.max(1, goal)) * 100);
    const cardCls = [
      "routine-card",
      r.negative ? "avoid" : "",
      !isEligible ? "rest-day" : "",
    ].filter(Boolean).join(" ");
    const weeklyLabel = weekly.bonusDays > 0
      ? `Semana ${weekly.daysDone}/${weekly.weeklyGoal} (+${weekly.bonusDays} bônus)`
      : `Semana ${weekly.daysDone}/${weekly.weeklyGoal}`;

    return `
      <div class="${cardCls}" draggable="${allowReorder && listIds.length > 1 ? "true" : "false"}" data-cat-card="${escapeHtml(r.id)}" data-cat-kind="${kind}">
        <div class="routine-row">
          ${allowReorder && listIds.length > 1 ? `<span class="drag-handle" title="Arraste para reordenar" aria-hidden="true">⋮⋮</span>` : ""}
          <div class="routine-info">
            <p class="routine-name">${escapeHtml(r.name)}</p>
            <div class="badges">
              ${!isEligible ? `<span class="pill rest">${state.dayMode === "yesterday" ? "Folga ontem" : "Descanso hoje"}</span>` : ""}
              <span class="pill ${ok && isEligible ? "success" : (r.negative && isEligible ? "avoid" : "")}">
                ${r.negative ? `Limite ${goal}` : `Meta ${goal}`}
              </span>
              <span class="pill ${weekly.bonusDays > 0 ? "bonus" : ""}">${weeklyLabel}</span>
              ${streak > 0 ? `<span class="pill streak">🔥 ${streak}${streakUnit}</span>` : ""}
            </div>
          </div>
          ${state.categoryReorderMode && allowReorder ? `
            <div class="reorder-arrows">
              <button class="icon-btn" type="button" data-cmove-up="${escapeHtml(r.id)}" data-cmove-kind="${kind}" ${idx === 0 ? "disabled" : ""} aria-label="Mover para cima">↑</button>
              <button class="icon-btn" type="button" data-cmove-down="${escapeHtml(r.id)}" data-cmove-kind="${kind}" ${idx === listIds.length - 1 ? "disabled" : ""} aria-label="Mover para baixo">↓</button>
            </div>
          ` : `
            <div class="stepper">
              <button class="step-btn" type="button" data-dec="${escapeHtml(r.id)}" aria-label="Diminuir">−</button>
              <span class="step-count">${count}</span>
              <button class="step-btn plus" type="button" data-inc="${escapeHtml(r.id)}" aria-label="Aumentar">+</button>
            </div>
          `}
        </div>
        <div class="progress-track">
          <div class="progress-fill" style="width:${pct.toFixed(0)}%;background:${r.negative && !ok ? "var(--danger)" : (ok && isEligible ? "var(--success)" : "var(--primary)")};"></div>
        </div>
        <div class="routine-footer">
          <button class="btn btn-outlined btn-sm" type="button" data-note="${escapeHtml(r.id)}">
            ${comment ? "📝 Ver/editar nota" : "＋ Nota"}
          </button>
          <button class="btn btn-outlined btn-sm" type="button" data-edit="${escapeHtml(r.id)}">Editar</button>
        </div>
      </div>
    `;
  };

  appView.innerHTML = `
    <div class="section-header">
      <div style="display:flex;align-items:center;gap:10px;">
        <button id="backToCatsBtn" class="icon-btn" type="button" aria-label="Voltar">←</button>
        <div>
          <h2>${iconFor(cat.iconKey)} ${escapeHtml(cat.name)}</h2>
          <p class="muted">Exibindo registros de <strong>${dateLabel}</strong> (${activeDate})${offCount ? ` · ${offCount} em folga` : ""}</p>
        </div>
      </div>
      <div style="display:flex;flex-wrap:wrap;gap:8px;align-items:center;">
        <div class="segmented">
          <button type="button" data-daymode="today" class="${state.dayMode === "today" ? "active" : ""}">Hoje</button>
          <button type="button" data-daymode="yesterday" class="${state.dayMode === "yesterday" ? "active" : ""}">Ontem</button>
        </div>
        <div class="segmented">
          <button type="button" data-eligfilter="all" class="${!state.onlyEligibleDay ? "active" : ""}">Todas</button>
          <button type="button" data-eligfilter="only" class="${state.onlyEligibleDay ? "active" : ""}">Só do dia</button>
        </div>
        ${catRoutines.length > 1 ? `
          <button id="catSortAZBtn" class="btn btn-outlined btn-sm" type="button" title="Ordenar em ordem alfabética (salva na nuvem)">A–Z</button>
          <button id="catReorderBtn" class="btn ${state.categoryReorderMode ? "btn-tonal" : "btn-outlined"} btn-sm" type="button" ${state.onlyEligibleDay ? "disabled" : ""}>
            ${state.categoryReorderMode ? "Concluir" : "Reordenar"}
          </button>
        ` : ""}
        <button id="newRoutineInCatBtn" class="btn btn-primary btn-sm" type="button">+ Nova</button>
      </div>
    </div>

    ${catRoutines.length === 0 ? `<div class="card"><p class="muted">Nenhuma rotina nesta categoria ainda.</p></div>` : ""}
    ${catRoutines.length > 0 && visibleRoutines.length === 0 ? `<div class="card"><p class="muted">Nenhuma rotina agendada para ${dateLabel.toLowerCase()}. Toque em <strong>Todas</strong> para ver as demais ou registrar um dia bônus.</p></div>` : ""}
    ${habits.length ? `<div class="group-title">Hábitos (${habits.length})</div><div class="routine-list routines-grid" id="catHabitsGrid">${habits.map((r, i) => renderCard(r, i, habitIds, "habit")).join("")}</div>` : ""}
    ${avoids.length ? `<div class="group-title">Evitar (${avoids.length})</div><div class="routine-list routines-grid" id="catAvoidsGrid">${avoids.map((r, i) => renderCard(r, i, avoidIds, "avoid")).join("")}</div>` : ""}
  `;

  document.getElementById("backToCatsBtn")?.addEventListener("click", () => {
    state.selectedCategoryId = null;
    state.categoryReorderMode = false;
    renderApp();
  });
  document.getElementById("newRoutineInCatBtn")?.addEventListener("click", () => openRoutineModal(null, cat.id));
  document.getElementById("catSortAZBtn")?.addEventListener("click", () => sortCategoryAlphabetically(cat.id));
  document.getElementById("catReorderBtn")?.addEventListener("click", () => {
    state.categoryReorderMode = !state.categoryReorderMode;
    renderApp();
  });
  appView.querySelectorAll("[data-daymode]").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.dayMode = btn.getAttribute("data-daymode");
      renderApp();
    });
  });
  appView.querySelectorAll("[data-eligfilter]").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.onlyEligibleDay = btn.getAttribute("data-eligfilter") === "only";
      if (state.onlyEligibleDay) state.categoryReorderMode = false;
      renderApp();
    });
  });
  appView.querySelectorAll("[data-cmove-up]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const list = btn.getAttribute("data-cmove-kind") === "avoid" ? avoidIds : habitIds;
      moveSubsetItem(list, btn.getAttribute("data-cmove-up"), -1);
    });
  });
  appView.querySelectorAll("[data-cmove-down]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const list = btn.getAttribute("data-cmove-kind") === "avoid" ? avoidIds : habitIds;
      moveSubsetItem(list, btn.getAttribute("data-cmove-down"), 1);
    });
  });
  if (allowReorder && habitIds.length > 1) {
    bindDragReorder("#catHabitsGrid", "data-cat-card", () => habitIds);
  }
  if (allowReorder && avoidIds.length > 1) {
    bindDragReorder("#catAvoidsGrid", "data-cat-card", () => avoidIds);
  }
  appView.querySelectorAll("[data-inc]").forEach((btn) => {
    btn.addEventListener("click", () => adjustRoutineCount(btn.getAttribute("data-inc"), activeDate, 1));
  });
  appView.querySelectorAll("[data-dec]").forEach((btn) => {
    btn.addEventListener("click", () => adjustRoutineCount(btn.getAttribute("data-dec"), activeDate, -1));
  });
  appView.querySelectorAll("[data-note]").forEach((btn) => {
    btn.addEventListener("click", () => openNoteModal(btn.getAttribute("data-note"), activeDate));
  });
  appView.querySelectorAll("[data-edit]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const r = state.routines.find((x) => x.id === btn.getAttribute("data-edit"));
      if (r) openRoutineModal(r);
    });
  });
}

async function adjustRoutineCount(routineId, dateStr, delta) {
  const routine = state.routines.find((r) => r.id === routineId);
  if (!routine || !state.user || !state.cloud) return;
  const lookup = buildLogLookup(state.logs);
  const current = lookup.byDateAndRoutine.get(`${dateStr}|${routineId}`) || 0;
  const next = Math.max(0, current + delta);
  if (next === current) return;
  const comment = lookup.commentsByDateAndRoutine.get(`${dateStr}|${routineId}`) || "";
  try {
    await state.cloud.upsertLog(state.user.uid, dateStr, routine.id, routine.name, next, comment);
  } catch (err) {
    showToast("Erro ao salvar: " + (err.message || err));
  }
}

function renderInsights(lookup, streaks, todayStr) {
  const cats = getEffectiveCategories();
  const ratesById = new Map();
  let totalMetDays = 0;
  let totalStreakSum = 0;
  let bestGlobalStreak = 0;

  for (const r of state.routines) {
    const rate = computePeriodRate(r, lookup, state.insightsDays, todayStr);
    if (rate !== null) ratesById.set(r.id, rate);
    const st = streaks.get(r.id) || { currentStreak: 0, bestStreak: 0 };
    totalStreakSum += st.currentStreak;
    if (st.bestStreak > bestGlobalStreak) bestGlobalStreak = st.bestStreak;
    if (rate !== null) totalMetDays += rate;
  }

  const avgRate = ratesById.size ? Math.round((totalMetDays / ratesById.size) * 100) : 0;
  const rankings = computeCategoryRankings(cats, state.routines, ratesById, streaks);

  // Heatmap filtering
  const filteredRoutines = state.heatmapCategoryId === "all"
    ? state.routines
    : state.routines.filter((r) => r.categoryId === state.heatmapCategoryId);
  const heatCells = computeMonthlyHeatmap(
    state.heatmapYear,
    state.heatmapMonth,
    filteredRoutines,
    lookup,
    todayStr
  );
  const firstDow = new Date(state.heatmapYear, state.heatmapMonth, 1).getDay(); // 0=Sun
  const monthLabel = new Date(state.heatmapYear, state.heatmapMonth, 1).toLocaleDateString("pt-BR", {
    month: "long",
    year: "numeric",
  });

  const selectedDayInfo = heatCells.find((c) => c.dateStr === state.heatmapSelectedDate) || null;
  const selectedDayRows = state.heatmapSelectedDate
    ? filteredRoutines.map((r) => {
        const key = `${state.heatmapSelectedDate}|${r.id}`;
        const count = lookup.byDateAndRoutine.get(key) || 0;
        const note = lookup.commentsByDateAndRoutine.get(key) || "";
        return { routine: r, count, note };
      })
    : [];

  const streakSorted = [...state.routines].sort(
    (a, b) => (streaks.get(b.id)?.currentStreak || 0) - (streaks.get(a.id)?.currentStreak || 0)
  );

  appView.innerHTML = `
    <div class="section-header">
      <div>
        <h2>Insights de Rotinas</h2>
        <p class="muted">Consistência, ranking por categoria, mapa de calor e recordes.</p>
      </div>
      <div class="segmented">
        ${[7, 14, 30, 90].map((d) => `
          <button type="button" data-window="${d}" class="${state.insightsDays === d ? "active" : ""}">${d}d</button>
        `).join("")}
      </div>
    </div>

    <div class="kpi-grid">
      <div class="kpi-card">
        <p class="kpi-value">${avgRate}%</p>
        <p class="kpi-label">Taxa média (${state.insightsDays} dias)</p>
      </div>
      <div class="kpi-card">
        <p class="kpi-value">${state.routines.length}</p>
        <p class="kpi-label">Rotinas ativas</p>
      </div>
      <div class="kpi-card">
        <p class="kpi-value">🔥 ${bestGlobalStreak}d</p>
        <p class="kpi-label">Recorde pessoal</p>
      </div>
    </div>

    <div class="insights-grid">
      <div class="card">
        <h3 style="margin:0 0 12px;">Ranking por Categoria</h3>
        ${rankings.map((item) => {
          const pct = Math.round(item.completionRate * 100);
          return `
            <div class="rank-item">
              <div class="rank-top">
                <span>${iconFor(item.category.iconKey)} ${escapeHtml(item.category.name)}</span>
                <span>${pct}%</span>
              </div>
              <div class="progress-track">
                <div class="progress-fill" style="width:${pct}%;"></div>
              </div>
              <span class="muted" style="font-size:0.76rem;">
                ${item.totalRoutines} rotina(s) · média 🔥 ${item.avgCurrentStreak.toFixed(1)} · recorde ${item.bestStreak}
              </span>
            </div>
          `;
        }).join("")}
      </div>

      <div class="card">
        <h3 style="margin:0 0 8px;">Sequências & Recordes</h3>
        ${streakSorted.length === 0 ? `<p class="muted">Sem rotinas cadastradas.</p>` : streakSorted.map((r) => {
          const st = streaks.get(r.id) || { currentStreak: 0, bestStreak: 0, isWeeklyStreak: false };
          const unit = st.isWeeklyStreak ? " sem" : "d";
          const modeLabel = st.isWeeklyStreak ? "Semanal" : "Diário";
          return `
            <div class="streak-row">
              <div>
                <strong>${escapeHtml(r.name)}</strong>
                <div class="muted" style="font-size:0.76rem;">${r.negative ? "Evitar" : "Hábito"} · ${modeLabel}</div>
              </div>
              <div style="text-align:right;">
                <span class="pill streak">🔥 ${st.currentStreak}${unit}</span>
                <span class="pill">Rec. ${st.bestStreak}${unit}</span>
              </div>
            </div>
          `;
        }).join("")}
      </div>
    </div>

    <div class="card" style="margin-top:16px;">
      <div class="heatmap-header">
        <h3 style="margin:0;text-transform:capitalize;">Mapa de Calor — ${escapeHtml(monthLabel)}</h3>
        <div style="display:flex;gap:6px;">
          <button id="prevMonthBtn" class="icon-btn" type="button" aria-label="Mês anterior">‹</button>
          <button id="nextMonthBtn" class="icon-btn" type="button" aria-label="Próximo mês">›</button>
        </div>
      </div>

      <div class="chips-row">
        <button type="button" class="chip ${state.heatmapCategoryId === "all" ? "active" : ""}" data-hcat="all">Todas</button>
        ${cats.map((c) => `
          <button type="button" class="chip ${state.heatmapCategoryId === c.id ? "active" : ""}" data-hcat="${escapeHtml(c.id)}">
            ${iconFor(c.iconKey)} ${escapeHtml(c.name)}
          </button>
        `).join("")}
      </div>

      <div class="heatmap-weekdays">
        <div>Dom</div><div>Seg</div><div>Ter</div><div>Qua</div><div>Qui</div><div>Sex</div><div>Sáb</div>
      </div>
      <div class="heatmap-grid" style="margin-top:6px;">
        ${Array.from({ length: firstDow }).map(() => `<div class="heat-cell empty"></div>`).join("")}
        ${heatCells.map((cell) => {
          let lvl = "";
          if (!cell.isFuture && cell.ratio >= 0) {
            if (cell.ratio >= 0.99) lvl = "lvl-4";
            else if (cell.ratio >= 0.6) lvl = "lvl-3";
            else if (cell.ratio >= 0.25) lvl = "lvl-2";
            else lvl = "lvl-1";
          }
          const cls = [
            "heat-cell",
            lvl,
            cell.isFuture ? "future" : "",
            cell.isToday ? "today" : "",
            cell.dateStr === state.heatmapSelectedDate ? "selected" : "",
          ].filter(Boolean).join(" ");
          return `
            <button type="button" class="${cls}" data-hdate="${cell.dateStr}" title="${cell.dateStr}">
              <span>${cell.dayOfMonth}</span>
              ${cell.hasComment ? `<span class="heat-dot"></span>` : ""}
            </button>
          `;
        }).join("")}
      </div>

      <div class="heat-legend">
        <span>Menor</span>
        <span class="heat-swatch" style="background:var(--heat-1)"></span>
        <span class="heat-swatch" style="background:var(--heat-2)"></span>
        <span class="heat-swatch" style="background:var(--heat-3)"></span>
        <span class="heat-swatch" style="background:var(--heat-4)"></span>
        <span>100% · • com nota</span>
      </div>

      ${selectedDayInfo ? `
        <div style="margin-top:16px;border-top:1px solid var(--outline);padding-top:14px;">
          <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px;">
            <strong>Detalhes de ${selectedDayInfo.dateStr}</strong>
            <span class="pill">${selectedDayInfo.totalCount ? `${selectedDayInfo.metCount}/${selectedDayInfo.totalCount} metas` : "Sem metas elegíveis"}</span>
          </div>
          ${selectedDayRows.map(({ routine, count, note }) => `
            <div class="streak-row">
              <div>
                <strong>${escapeHtml(routine.name)}</strong>
                ${note ? `<div class="muted" style="font-size:0.8rem;">📝 ${escapeHtml(note)}</div>` : ""}
              </div>
              <div style="display:flex;align-items:center;gap:6px;">
                <span class="pill">${count}</span>
                <button class="btn btn-outlined btn-sm" type="button" data-hnote="${escapeHtml(routine.id)}">Nota</button>
              </div>
            </div>
          `).join("")}
        </div>
      ` : ""}
    </div>
  `;

  appView.querySelectorAll("[data-window]").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.insightsDays = Number(btn.getAttribute("data-window"));
      renderApp();
    });
  });
  document.getElementById("prevMonthBtn")?.addEventListener("click", () => {
    state.heatmapMonth--;
    if (state.heatmapMonth < 0) {
      state.heatmapMonth = 11;
      state.heatmapYear--;
    }
    renderApp();
  });
  document.getElementById("nextMonthBtn")?.addEventListener("click", () => {
    state.heatmapMonth++;
    if (state.heatmapMonth > 11) {
      state.heatmapMonth = 0;
      state.heatmapYear++;
    }
    renderApp();
  });
  appView.querySelectorAll("[data-hcat]").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.heatmapCategoryId = btn.getAttribute("data-hcat");
      renderApp();
    });
  });
  appView.querySelectorAll("[data-hdate]").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.heatmapSelectedDate = btn.getAttribute("data-hdate");
      renderApp();
    });
  });
  appView.querySelectorAll("[data-hnote]").forEach((btn) => {
    btn.addEventListener("click", () => openNoteModal(btn.getAttribute("data-hnote"), state.heatmapSelectedDate));
  });
}

function renderCategoriesManager() {
  const cats = getEffectiveCategories();
  appView.innerHTML = `
    <div class="section-header">
      <div>
        <h2>Categorias de Rotinas</h2>
        <p class="muted">Organize cores, ícones e a ordem dos cards exibidos no Android e na Web.</p>
      </div>
      <button id="newCatBtn" class="btn btn-primary btn-sm" type="button">+ Nova categoria</button>
    </div>
    <div class="routine-list">
      ${cats.map((cat, idx) => `
        <div class="cat-manage-card">
          <div style="display:flex;align-items:center;gap:12px;">
            <div class="cat-icon ${colorClass(cat.colorKey)}">${iconFor(cat.iconKey)}</div>
            <div>
              <strong>${escapeHtml(cat.name)}</strong>
              <div class="muted" style="font-size:0.78rem;">
                ${state.routines.filter((r) => r.categoryId === cat.id).length} rotina(s)
              </div>
            </div>
          </div>
          <div class="cat-manage-actions">
            <button class="icon-btn" type="button" data-move-up="${idx}" ${idx === 0 ? "disabled" : ""} aria-label="Mover para cima">↑</button>
            <button class="icon-btn" type="button" data-move-down="${idx}" ${idx === cats.length - 1 ? "disabled" : ""} aria-label="Mover para baixo">↓</button>
            <button class="btn btn-outlined btn-sm" type="button" data-edit-cat="${escapeHtml(cat.id)}">Editar</button>
            ${cats.length > 1 ? `<button class="btn btn-danger btn-sm" type="button" data-del-cat="${escapeHtml(cat.id)}">Excluir</button>` : ""}
          </div>
        </div>
      `).join("")}
    </div>
  `;

  document.getElementById("newCatBtn")?.addEventListener("click", () => openCategoryModal(null));
  appView.querySelectorAll("[data-edit-cat]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const cat = cats.find((c) => c.id === btn.getAttribute("data-edit-cat"));
      if (cat) openCategoryModal(cat);
    });
  });
  appView.querySelectorAll("[data-del-cat]").forEach((btn) => {
    btn.addEventListener("click", () => deleteCategoryWithReassign(btn.getAttribute("data-del-cat")));
  });
  appView.querySelectorAll("[data-move-up]").forEach((btn) => {
    btn.addEventListener("click", () => moveCategory(Number(btn.getAttribute("data-move-up")), -1));
  });
  appView.querySelectorAll("[data-move-down]").forEach((btn) => {
    btn.addEventListener("click", () => moveCategory(Number(btn.getAttribute("data-move-down")), 1));
  });
}

async function moveCategory(index, delta) {
  const cats = [...getEffectiveCategories()];
  const target = index + delta;
  if (target < 0 || target >= cats.length) return;
  [cats[index], cats[target]] = [cats[target], cats[index]];
  try {
    await Promise.all(cats.map((c, idx) => state.cloud.upsertCategory(state.user.uid, c, idx)));
    showToast("Ordem atualizada!");
  } catch (err) {
    showToast("Erro ao reordenar: " + (err.message || err));
  }
}

async function deleteCategoryWithReassign(categoryId) {
  const cats = getEffectiveCategories();
  if (cats.length <= 1) return;
  const target = cats.find((c) => c.id === categoryId);
  if (!confirm(`Excluir a categoria "${target?.name || categoryId}"? As rotinas dela irão para a primeira categoria restante.`)) return;
  const fallback = cats.find((c) => c.id !== categoryId);
  try {
    const affected = state.routines.filter((r) => r.categoryId === categoryId);
    for (const r of affected) {
      await state.cloud.upsertRoutine(state.user.uid, { ...r, categoryId: fallback.id }, r.order ?? 0);
    }
    await state.cloud.deleteCategory(state.user.uid, categoryId);
    showToast("Categoria removida.");
  } catch (err) {
    showToast("Erro ao excluir: " + (err.message || err));
  }
}

function renderAccount() {
  const u = state.user;
  appView.innerHTML = `
    <div class="section-header">
      <div>
        <h2>Conta & Sincronização</h2>
        <p class="muted">Cada conta Google possui dados completamente isolados e protegidos pelas regras do Firestore.</p>
      </div>
    </div>
    <div class="card" style="display:grid;gap:14px;max-width:560px;">
      <div>
        <strong>${escapeHtml(u.displayName || "Usuário Google")}</strong>
        <div class="muted">${escapeHtml(u.email || "")}</div>
      </div>
      <div class="pill ${state.syncStatus === "online" ? "success" : ""}" style="width:fit-content;">
        ${escapeHtml(state.syncText)}
      </div>
      <p class="muted" style="font-size:0.82rem;">
        Você pode instalar este site como atalho no notebook (Chrome/Edge → ícone de instalar na barra de endereço)
        ou no celular (menu do navegador → "Adicionar à tela inicial").
      </p>
      <div style="display:flex;flex-wrap:wrap;gap:10px;">
        <button id="signOutBtn" class="btn btn-outlined" type="button">Sair da conta Google</button>
      </div>
      <div style="border-top:1px solid var(--outline);padding-top:12px;display:flex;flex-wrap:wrap;align-items:center;gap:8px;font-size:0.8rem;color:var(--on-muted);">
        <button id="openFeedbackAccountBtn" class="subtle-link-btn" type="button">Enviar feedback</button>
        <span>·</span>
        <a href="./privacidade.html" style="color:inherit;text-decoration:none;">Política de Privacidade</a>
        <span>·</span>
        <a href="./termos.html" style="color:inherit;text-decoration:none;">Termos de Uso</a>
      </div>
    </div>
  `;

  document.getElementById("openFeedbackAccountBtn")?.addEventListener("click", openFeedbackModal);
  document.getElementById("signOutBtn")?.addEventListener("click", async () => {
    if (state.unsub) state.unsub();
    state.unsub = null;
    await state.cloud.signOutUser();
  });
}

function closeModal() {
  if (feedbackUnsub) {
    feedbackUnsub();
    feedbackUnsub = null;
  }
  modalRoot.classList.add("hidden");
  modalRoot.innerHTML = "";
}

modalRoot.addEventListener("click", (e) => {
  if (e.target === modalRoot) closeModal();
});

function openRoutineModal(existing, defaultCatId = null) {
  const cats = getEffectiveCategories();
  const isEdit = Boolean(existing);
  const selectedDays = new Set(
    existing?.eligibleDays?.length ? existing.eligibleDays : [1, 2, 3, 4, 5, 6, 7]
  );
  const initialWeekly = Math.max(1, Math.min(existing ? Number(existing.weeklyGoal) || 7 : 7, selectedDays.size));

  modalRoot.innerHTML = `
    <div class="modal-card">
      <h3 style="margin:0;">${isEdit ? "Editar rotina" : "Nova rotina"}</h3>
      <div class="field">
        <label>Nome</label>
        <input id="rName" type="text" maxlength="120" value="${escapeHtml(existing?.name || "")}" placeholder="Ex: Beber água" />
      </div>
      <div class="field">
        <label>Tipo</label>
        <select id="rNeg">
          <option value="false" ${!existing?.negative ? "selected" : ""}>Hábito (atingir meta)</option>
          <option value="true" ${existing?.negative ? "selected" : ""}>Evitar (ficar até o limite)</option>
        </select>
      </div>
      <div style="display:grid;grid-template-columns:1fr 1fr;gap:10px;">
        <div class="field">
          <label>Meta / Limite diário</label>
          <input id="rDaily" type="number" min="0" max="999" value="${existing ? existing.dailyGoal : 1}" />
        </div>
        <div class="field">
          <label>Meta semanal (dias)</label>
          <input id="rWeekly" type="number" min="1" max="${selectedDays.size}" value="${initialWeekly}" />
        </div>
      </div>
      <div class="field">
        <label>Categoria</label>
        <select id="rCat">
          ${cats.map((c) => `
            <option value="${escapeHtml(c.id)}" ${(existing?.categoryId || defaultCatId || cats[0].id) === c.id ? "selected" : ""}>
              ${escapeHtml(c.name)}
            </option>
          `).join("")}
        </select>
      </div>
      <div class="field">
        <label>Dias da semana elegíveis</label>
        <div class="day-presets">
          <button type="button" class="chip" data-daypreset="all">Todos</button>
          <button type="button" class="chip" data-daypreset="weekdays">Seg–Sex</button>
          <button type="button" class="chip" data-daypreset="weekend">Fim de semana</button>
        </div>
        <div class="day-picker" id="rDays">
          ${DAY_LABELS.map((d) => `
            <button type="button" data-day="${d.id}" class="${selectedDays.has(d.id) ? "active" : ""}">${d.short}</button>
          `).join("")}
        </div>
        <div id="rRuleHint" class="rule-hint"></div>
      </div>
      <div style="display:flex;justify-content:space-between;gap:8px;flex-wrap:wrap;">
        ${isEdit ? `<button id="rDeleteBtn" class="btn btn-danger btn-sm" type="button">Excluir</button>` : `<span></span>`}
        <div style="display:flex;gap:8px;">
          <button id="rCancelBtn" class="btn btn-outlined btn-sm" type="button">Cancelar</button>
          <button id="rSaveBtn" class="btn btn-primary btn-sm" type="button">Salvar</button>
        </div>
      </div>
    </div>
  `;
  modalRoot.classList.remove("hidden");

  const weeklyInput = document.getElementById("rWeekly");
  const negSelect = document.getElementById("rNeg");
  const hintEl = document.getElementById("rRuleHint");

  function syncWeeklyAndHint() {
    const maxDays = Math.max(1, selectedDays.size);
    weeklyInput.max = String(maxDays);
    let val = Math.trunc(Number(weeklyInput.value) || 1);
    if (val < 1) val = 1;
    if (val > maxDays) val = maxDays;
    weeklyInput.value = String(val);

    const isNeg = negSelect.value === "true";
    const isFlexible = val < maxDays;
    const modeText = isFlexible
      ? `Meta flexível: ${val} de ${maxDays} dias possíveis · Streak semanal (🔥 sem)`
      : `Meta fixa: todos os ${maxDays} dias marcados · Streak diário (🔥 d)`;
    const bonusText = isNeg
      ? " · Dias de folga não geram penalidade nem bônus."
      : " · Dias de folga não penalizam e podem somar bônus se cumpridos.";
    hintEl.textContent = modeText + bonusText;

    modalRoot.querySelectorAll("[data-day]").forEach((b) => {
      b.classList.toggle("active", selectedDays.has(Number(b.getAttribute("data-day"))));
    });
  }

  syncWeeklyAndHint();

  modalRoot.querySelectorAll("[data-daypreset]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const preset = btn.getAttribute("data-daypreset");
      selectedDays.clear();
      const ids = preset === "weekdays"
        ? [2, 3, 4, 5, 6]
        : preset === "weekend"
        ? [1, 7]
        : [1, 2, 3, 4, 5, 6, 7];
      ids.forEach((id) => selectedDays.add(id));
      syncWeeklyAndHint();
    });
  });

  modalRoot.querySelectorAll("[data-day]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const id = Number(btn.getAttribute("data-day"));
      if (selectedDays.has(id) && selectedDays.size > 1) {
        selectedDays.delete(id);
      } else {
        selectedDays.add(id);
      }
      syncWeeklyAndHint();
    });
  });

  weeklyInput.addEventListener("input", syncWeeklyAndHint);
  negSelect.addEventListener("change", syncWeeklyAndHint);

  document.getElementById("rCancelBtn")?.addEventListener("click", closeModal);
  document.getElementById("rDeleteBtn")?.addEventListener("click", async () => {
    if (!confirm(`Excluir a rotina "${existing.name}"?`)) return;
    try {
      await state.cloud.deleteRoutine(state.user.uid, existing.id);
      closeModal();
      showToast("Rotina removida.");
    } catch (err) {
      showToast("Erro: " + (err.message || err));
    }
  });
  document.getElementById("rSaveBtn")?.addEventListener("click", async () => {
    const name = document.getElementById("rName").value.trim();
    if (!name) {
      showToast("Informe o nome da rotina.");
      return;
    }
    const negative = negSelect.value === "true";
    const dailyGoal = Number(document.getElementById("rDaily").value);
    const weeklyGoal = Math.max(1, Math.min(Number(weeklyInput.value) || 1, selectedDays.size));
    const categoryId = document.getElementById("rCat").value;
    const id = existing?.id || `${slugifyId(name, 36)}_${shortIdSuffix()}`;
    const order = existing?.order ?? state.routines.length;
    try {
      await state.cloud.upsertRoutine(
        state.user.uid,
        { id, name, dailyGoal, weeklyGoal, negative, eligibleDays: [...selectedDays], categoryId, order },
        order
      );
      closeModal();
      showToast(isEdit ? "Rotina atualizada!" : "Rotina criada!");
    } catch (err) {
      showToast("Erro ao salvar: " + (err.message || err));
    }
  });
}

function openCategoryModal(existing) {
  let colorKey = existing?.colorKey || "lavender";
  let iconKey = existing?.iconKey || "star";
  const isEdit = Boolean(existing);

  modalRoot.innerHTML = `
    <div class="modal-card">
      <h3 style="margin:0;">${isEdit ? "Editar categoria" : "Nova categoria"}</h3>
      <div class="field">
        <label>Nome</label>
        <input id="cName" type="text" maxlength="60" value="${escapeHtml(existing?.name || "")}" placeholder="Ex: Estudos" />
      </div>
      <div class="field">
        <label>Cor</label>
        <div class="swatch-grid" id="cColors">
          ${COLOR_OPTIONS.map((c) => `
            <button type="button" class="swatch-btn ${colorClass(c.key)} ${colorKey === c.key ? "active" : ""}" data-color="${c.key}">
              ${c.label}
            </button>
          `).join("")}
        </div>
      </div>
      <div class="field">
        <label>Ícone</label>
        <div class="swatch-grid" id="cIcons">
          ${ICON_OPTIONS.map((ic) => `
            <button type="button" class="chip ${iconKey === ic.key ? "active" : ""}" data-icon="${ic.key}">
              ${iconFor(ic.key)} ${ic.label}
            </button>
          `).join("")}
        </div>
      </div>
      <div style="display:flex;justify-content:flex-end;gap:8px;">
        <button id="cCancelBtn" class="btn btn-outlined btn-sm" type="button">Cancelar</button>
        <button id="cSaveBtn" class="btn btn-primary btn-sm" type="button">Salvar</button>
      </div>
    </div>
  `;
  modalRoot.classList.remove("hidden");

  modalRoot.querySelectorAll("[data-color]").forEach((btn) => {
    btn.addEventListener("click", () => {
      colorKey = btn.getAttribute("data-color");
      modalRoot.querySelectorAll("[data-color]").forEach((b) => b.classList.toggle("active", b === btn));
    });
  });
  modalRoot.querySelectorAll("[data-icon]").forEach((btn) => {
    btn.addEventListener("click", () => {
      iconKey = btn.getAttribute("data-icon");
      modalRoot.querySelectorAll("[data-icon]").forEach((b) => b.classList.toggle("active", b === btn));
    });
  });
  document.getElementById("cCancelBtn")?.addEventListener("click", closeModal);
  document.getElementById("cSaveBtn")?.addEventListener("click", async () => {
    const name = document.getElementById("cName").value.trim();
    if (!name) {
      showToast("Informe o nome da categoria.");
      return;
    }
    const id = existing?.id || `${slugifyId(name, 36)}_${shortIdSuffix()}`;
    const order = existing?.order ?? getEffectiveCategories().length;
    try {
      await state.cloud.upsertCategory(state.user.uid, { id, name, colorKey, iconKey }, order);
      closeModal();
      showToast(isEdit ? "Categoria atualizada!" : "Categoria criada!");
    } catch (err) {
      showToast("Erro ao salvar: " + (err.message || err));
    }
  });
}

function openNoteModal(routineId, dateStr) {
  const routine = state.routines.find((r) => r.id === routineId);
  if (!routine) return;
  const lookup = buildLogLookup(state.logs);
  const currentCount = lookup.byDateAndRoutine.get(`${dateStr}|${routineId}`) || 0;
  const currentComment = lookup.commentsByDateAndRoutine.get(`${dateStr}|${routineId}`) || "";

  modalRoot.innerHTML = `
    <div class="modal-card">
      <h3 style="margin:0;">Nota — ${escapeHtml(routine.name)}</h3>
      <p class="muted">${dateStr} · Contagem atual: <strong>${currentCount}</strong></p>
      <div class="field">
        <label>Anotação</label>
        <textarea id="nText" rows="4" maxlength="2000" placeholder="Como foi o dia?">${escapeHtml(currentComment)}</textarea>
      </div>
      <div style="display:flex;justify-content:flex-end;gap:8px;">
        <button id="nCancelBtn" class="btn btn-outlined btn-sm" type="button">Cancelar</button>
        <button id="nSaveBtn" class="btn btn-primary btn-sm" type="button">Salvar nota</button>
      </div>
    </div>
  `;
  modalRoot.classList.remove("hidden");

  document.getElementById("nCancelBtn")?.addEventListener("click", closeModal);
  document.getElementById("nSaveBtn")?.addEventListener("click", async () => {
    const comment = document.getElementById("nText").value.trim();
    try {
      await state.cloud.upsertLog(state.user.uid, dateStr, routine.id, routine.name, currentCount, comment);
      closeModal();
      showToast("Nota salva!");
    } catch (err) {
      showToast("Erro ao salvar nota: " + (err.message || err));
    }
  });
}

function bootWithConfig(config) {
  state.cloud = new PlannerCloud(config);
  state.cloud.listenAuth((user) => {
    if (state.unsub) {
      state.unsub();
      state.unsub = null;
    }
    state.user = user;
    if (!user) {
      state.categories = [];
      state.routines = [];
      state.logs = [];
      state.notes = [];
      showScreen("auth");
      return;
    }
    showScreen("app");
    setSyncBadge("online", "Sincronizando...");
    renderApp();
    state.unsub = state.cloud.subscribeAll(user.uid, {
      onCategories: (items, fromCache) => {
        state.categories = items;
        setSyncBadge("online", fromCache ? "Cache offline" : "Tempo real");
        renderApp();
      },
      onRoutines: (items, fromCache) => {
        state.routines = items;
        setSyncBadge("online", fromCache ? "Cache offline" : "Tempo real");
        renderApp();
      },
      onLogs: (items, fromCache) => {
        state.logs = items;
        setSyncBadge("online", fromCache ? "Cache offline" : "Tempo real");
        renderApp();
      },
      onNotes: (items, fromCache) => {
        state.notes = items;
        setSyncBadge("online", fromCache ? "Cache offline" : "Tempo real");
        if (state.tab === "notes") renderApp();
      },
      onError: (err, scope) => {
        console.error("Firestore error in", scope, err);
        setSyncBadge("error", `Erro (${scope})`);
        showToast(`Erro ao sincronizar ${scope}: ${err.message || err.code}`);
      },
    });
  });
}

document.getElementById("googleSignInBtn").addEventListener("click", async () => {
  const errBox = document.getElementById("authError");
  errBox.classList.add("hidden");
  try {
    await state.cloud.signInGoogle();
  } catch (err) {
    if (err?.code === "auth/popup-closed-by-user" || err?.code === "auth/cancelled-popup-request") {
      return;
    }
    errBox.textContent = err.message || "Falha ao entrar com Google.";
    errBox.classList.remove("hidden");
  }
});

function formatFeedbackDate(ts) {
  if (!ts?.toDate) return "agora";
  try {
    return ts.toDate().toLocaleString("pt-BR", {
      day: "2-digit",
      month: "2-digit",
      year: "2-digit",
      hour: "2-digit",
      minute: "2-digit",
    });
  } catch {
    return "agora";
  }
}

function csvSafeCell(value) {
  let str = String(value ?? "").replace(/\r?\n/g, " ");
  if (/^[=+\-@\t\r]/.test(str)) {
    str = "'" + str;
  }
  return `"${str.replaceAll('"', '""')}"`;
}

function exportFeedbackCsv(items) {
  const header = [
    "Protocolo",
    "Status",
    "Avaliacao",
    "Topicos",
    "Mensagem",
    "Email",
    "PodeContatar",
    "Pagina",
    "Dispositivo",
    "Data",
    "RespostaAdmin",
  ];
  const rows = items.map((item) => [
    item.protocol || item.id,
    FEEDBACK_STATUS_META[item.status]?.label || item.status || "Novo",
    item.rating ? `${item.rating}/5` : "",
    (item.topics || []).map((t) => FEEDBACK_TOPIC_MAP[t] || t).join(" | "),
    item.message || "",
    item.userEmail || "",
    item.allowContact ? "Sim" : "Não",
    PAGE_LABELS[item.page] || item.page || "",
    item.deviceInfo || "",
    formatFeedbackDate(item.createdAt),
    item.adminNote || "",
  ]);
  const csv = "\uFEFF" + [header, ...rows].map((r) => r.map(csvSafeCell).join(";")).join("\n");
  const blob = new Blob([csv], { type: "text/csv;charset=utf-8;" });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = `planner-feedback-${toLocalDateStr()}.csv`;
  document.body.appendChild(a);
  a.click();
  a.remove();
  URL.revokeObjectURL(url);
  showToast("CSV exportado!");
}

function ratingEmoji(rating) {
  const found = FEEDBACK_RATINGS.find((r) => r.value === rating);
  return found ? `${found.emoji} ${rating}/5` : "";
}

function statusBadgeHtml(status) {
  const meta = FEEDBACK_STATUS_META[status] || FEEDBACK_STATUS_META.novo;
  return `<span class="status-badge ${meta.cls}">${escapeHtml(meta.label)}</span>`;
}

function openFeedbackModal(initialTab = "new") {
  if (!state.user || !state.cloud) return;
  if (feedbackUnsub) {
    feedbackUnsub();
    feedbackUnsub = null;
  }

  const isAdmin = isAdminUser(state.user);
  const safeInitialTab =
    typeof initialTab === "string" && ["new", "mine", "admin"].includes(initialTab)
      ? initialTab
      : "new";
  const fm = {
    activeTab: safeInitialTab === "admin" && !isAdmin ? "new" : safeInitialTab,
    rating: 0,
    topics: new Set(),
    message: "",
    allowContact: true,
    error: "",
    sending: false,
    success: null, // { protocol, rating, topics }
    myItems: [],
    myLoaded: false,
    myError: "",
    adminItems: [],
    adminLoaded: false,
    adminError: "",
    adminFilter: "all",
    adminSearch: "",
  };

  function getDynamicPlaceholder() {
    for (const key of ["encontrei_erro", "sugestao_recurso", "visual_usabilidade", "o_que_pode_melhorar", "o_que_gostei"]) {
      if (fm.topics.has(key)) return TOPIC_PLACEHOLDERS[key];
    }
    return "Conte o que gostou, o que pode melhorar ou alguma ideia que sentiu falta...";
  }

  function filteredAdminItems() {
    const q = fm.adminSearch.trim().toLowerCase();
    return fm.adminItems.filter((item) => {
      const st = item.status || "novo";
      if (fm.adminFilter !== "all" && st !== fm.adminFilter) return false;
      if (!q) return true;
      const hay = [
        item.protocol,
        item.userEmail,
        item.message,
        item.adminNote,
        ...(item.topics || []).map((t) => FEEDBACK_TOPIC_MAP[t] || t),
      ]
        .join(" ")
        .toLowerCase();
      return hay.includes(q);
    });
  }

  function renderTabsHeader() {
    const newAdminCount = fm.adminItems.filter((i) => (i.status || "novo") === "novo").length;
    return `
      <div class="fb-tabs" role="tablist">
        <button type="button" role="tab" class="fb-tab-btn ${fm.activeTab === "new" ? "active" : ""}" data-fb-tab="new">
          ✍️ Novo envio
        </button>
        <button type="button" role="tab" class="fb-tab-btn ${fm.activeTab === "mine" ? "active" : ""}" data-fb-tab="mine">
          📬 Meus envios ${fm.myItems.length ? `<span class="fb-tab-count">${fm.myItems.length}</span>` : ""}
        </button>
        ${isAdmin ? `
          <button type="button" role="tab" class="fb-tab-btn ${fm.activeTab === "admin" ? "active" : ""}" data-fb-tab="admin">
            🛠️ Gerenciar ${newAdminCount ? `<span class="fb-tab-count">${newAdminCount}</span>` : ""}
          </button>
        ` : ""}
      </div>
    `;
  }

  function renderNewTab() {
    if (fm.success) {
      const topicLabels = fm.success.topics.map((t) => FEEDBACK_TOPIC_MAP[t] || t);
      return `
        <div class="fb-success">
          <div class="fb-success-icon">✓</div>
          <h4 style="margin:0;font-size:1.15rem;">Obrigado pelo feedback!</h4>
          <p class="muted" style="font-size:0.86rem;max-width:360px;">
            Recebemos seu comentário com sucesso. Você pode acompanhar o status e qualquer resposta na aba <strong>Meus envios</strong>.
          </p>
          <div class="fb-protocol-box">
            <span id="fbProtocolText">#${escapeHtml(fm.success.protocol)}</span>
            <button id="fbCopyProtocolBtn" class="btn btn-tonal btn-sm" type="button">Copiar</button>
          </div>
          <div class="badges" style="justify-content:center;">
            ${fm.success.rating ? `<span class="pill">${escapeHtml(ratingEmoji(fm.success.rating))}</span>` : ""}
            ${topicLabels.map((l) => `<span class="pill">${escapeHtml(l)}</span>`).join("")}
          </div>
          <div style="display:flex;flex-wrap:wrap;justify-content:center;gap:8px;margin-top:6px;">
            <button id="fbGoMineBtn" class="btn btn-primary btn-sm" type="button">Ver meus envios</button>
            <button id="fbSendAnotherBtn" class="btn btn-outlined btn-sm" type="button">Enviar outro</button>
            <button id="fbDoneCloseBtn" class="btn btn-outlined btn-sm" type="button">Fechar</button>
          </div>
        </div>
      `;
    }

    const activeRating = FEEDBACK_RATINGS.find((r) => r.value === fm.rating);
    return `
      <div class="field">
        <label>Como está sua experiência? <span class="muted" style="font-weight:500;">(opcional)</span></label>
        <div class="rating-row" id="fbRatings">
          ${FEEDBACK_RATINGS.map((r) => `
            <button
              type="button"
              class="rating-btn ${fm.rating === r.value ? "active" : ""}"
              data-fb-rating="${r.value}"
              aria-label="${escapeHtml(r.label)}"
              title="${escapeHtml(r.label)}"
            >${r.emoji}</button>
          `).join("")}
        </div>
        <div id="fbRatingCaption" class="rating-caption">${activeRating ? `${activeRating.value}/5 — ${escapeHtml(activeRating.label)}` : ""}</div>
      </div>

      <div class="field">
        <label>Sobre o que é? <span class="muted" style="font-weight:500;">(opcional)</span></label>
        <div class="chips-row" style="margin-bottom:0;" id="fbTopics">
          ${FEEDBACK_TOPICS.map((t) => `
            <button type="button" class="chip ${fm.topics.has(t.key) ? "active" : ""}" data-fb-topic="${t.key}">
              ${escapeHtml(t.label)}
            </button>
          `).join("")}
        </div>
      </div>

      <div class="field">
        <label for="fbMessage">Mensagem</label>
        <textarea
          id="fbMessage"
          rows="4"
          maxlength="2000"
          placeholder="${escapeHtml(getDynamicPlaceholder())}"
        >${escapeHtml(fm.message)}</textarea>
        <div id="fbCount" class="char-counter">${fm.message.length} / 2000</div>
      </div>

      <label class="fb-check">
        <input id="fbAllowContact" type="checkbox" ${fm.allowContact ? "checked" : ""} />
        <span>Permitir contato por e-mail sobre este feedback</span>
      </label>

      <div id="fbError" class="error-box ${fm.error ? "" : "hidden"}">${escapeHtml(fm.error)}</div>

      <div style="display:flex;justify-content:flex-end;gap:8px;">
        <button id="fbCancelBtn" class="btn btn-outlined btn-sm" type="button">Cancelar</button>
        <button id="fbSendBtn" class="btn btn-primary btn-sm" type="button" ${fm.sending ? "disabled" : ""}>
          ${fm.sending ? "Enviando..." : "Enviar feedback"}
        </button>
      </div>
    `;
  }

  function renderMineTab() {
    if (fm.myError) {
      return `<div class="error-box">Não foi possível carregar seus envios: ${escapeHtml(fm.myError)}</div>`;
    }
    if (!fm.myLoaded) {
      return `<div class="fb-empty"><span>Carregando seus feedbacks...</span></div>`;
    }
    if (!fm.myItems.length) {
      return `
        <div class="fb-empty">
          <div style="font-size:1.8rem;">💬</div>
          <div>Você ainda não enviou nenhum feedback.</div>
          <button id="fbEmptyNewBtn" class="btn btn-primary btn-sm" type="button">Escrever primeiro feedback</button>
        </div>
      `;
    }

    return `
      <div class="fb-list">
        ${fm.myItems.map((item) => `
          <article class="fb-item">
            <div class="fb-item-head">
              <div class="fb-item-meta">
                <span class="fb-code">#${escapeHtml(item.protocol || item.id.slice(-6).toUpperCase())}</span>
                ${statusBadgeHtml(item.status || "novo")}
                ${item.rating ? `<span class="pill">${escapeHtml(ratingEmoji(item.rating))}</span>` : ""}
              </div>
              <span class="fb-item-meta">${escapeHtml(formatFeedbackDate(item.createdAt))}</span>
            </div>
            ${item.topics?.length ? `
              <div class="badges" style="margin-top:0;">
                ${item.topics.map((t) => `<span class="pill">${escapeHtml(FEEDBACK_TOPIC_MAP[t] || t)}</span>`).join("")}
              </div>
            ` : ""}
            <p class="fb-message">${escapeHtml(item.message)}</p>
            ${item.adminNote ? `
              <div class="fb-reply-box">
                <strong>Resposta do desenvolvedor</strong>
                ${escapeHtml(item.adminNote)}
              </div>
            ` : ""}
          </article>
        `).join("")}
      </div>
    `;
  }

  function renderAdminTab() {
    if (fm.adminError) {
      return `<div class="error-box">Erro ao carregar gestão: ${escapeHtml(fm.adminError)}</div>`;
    }
    if (!fm.adminLoaded) {
      return `<div class="fb-empty"><span>Carregando feedbacks recebidos...</span></div>`;
    }

    const total = fm.adminItems.length;
    const countNovo = fm.adminItems.filter((i) => (i.status || "novo") === "novo").length;
    const countAnalise = fm.adminItems.filter((i) => i.status === "em_analise").length;
    const countConcluido = fm.adminItems.filter((i) => i.status === "concluido").length;
    const list = filteredAdminItems();

    return `
      <div class="fb-stats">
        <button type="button" class="fb-stat ${fm.adminFilter === "all" ? "active" : ""}" data-fb-filter="all">
          <strong>${total}</strong><span>Total</span>
        </button>
        <button type="button" class="fb-stat ${fm.adminFilter === "novo" ? "active" : ""}" data-fb-filter="novo">
          <strong>${countNovo}</strong><span>Novos</span>
        </button>
        <button type="button" class="fb-stat ${fm.adminFilter === "em_analise" ? "active" : ""}" data-fb-filter="em_analise">
          <strong>${countAnalise}</strong><span>Em análise</span>
        </button>
        <button type="button" class="fb-stat ${fm.adminFilter === "concluido" ? "active" : ""}" data-fb-filter="concluido">
          <strong>${countConcluido}</strong><span>Concluídos</span>
        </button>
      </div>

      <div class="fb-toolbar">
        <input
          id="fbAdminSearch"
          class="fb-search"
          type="search"
          placeholder="Buscar por protocolo, e-mail, texto..."
          value="${escapeHtml(fm.adminSearch)}"
        />
        <button type="button" class="btn btn-outlined btn-sm ${fm.adminFilter === "arquivado" ? "btn-tonal" : ""}" data-fb-filter="arquivado">
          Arquivados
        </button>
        <button type="button" id="fbExportCsvBtn" class="btn btn-tonal btn-sm" ${list.length ? "" : "disabled"}>
          Exportar CSV
        </button>
      </div>

      ${list.length === 0 ? `
        <div class="fb-empty">
          <span>Nenhum feedback encontrado para esse filtro.</span>
        </div>
      ` : `
        <div class="fb-list">
          ${list.map((item) => {
            const st = item.status || "novo";
            return `
              <article class="fb-item" data-fb-card="${escapeHtml(item.id)}">
                <div class="fb-item-head">
                  <div class="fb-item-meta">
                    <span class="fb-code">#${escapeHtml(item.protocol || item.id.slice(-6).toUpperCase())}</span>
                    ${statusBadgeHtml(st)}
                    ${item.rating ? `<span class="pill">${escapeHtml(ratingEmoji(item.rating))}</span>` : ""}
                  </div>
                  <span class="fb-item-meta">
                    ${escapeHtml(formatFeedbackDate(item.createdAt))} · ${escapeHtml(PAGE_LABELS[item.page] || item.page || "")}
                  </span>
                </div>

                <div class="fb-item-meta">
                  <span><strong>${escapeHtml(item.userEmail || "Sem e-mail")}</strong></span>
                  <span class="pill ${item.allowContact ? "success" : ""}">
                    ${item.allowContact ? "✓ Pode contatar" : "Sem contato"}
                  </span>
                  ${item.deviceInfo ? `<span class="pill">${escapeHtml(item.deviceInfo)}</span>` : ""}
                </div>

                ${item.topics?.length ? `
                  <div class="badges" style="margin-top:0;">
                    ${item.topics.map((t) => `<span class="pill">${escapeHtml(FEEDBACK_TOPIC_MAP[t] || t)}</span>`).join("")}
                  </div>
                ` : ""}

                <p class="fb-message">${escapeHtml(item.message)}</p>

                <div class="fb-admin-controls">
                  <textarea
                    rows="2"
                    maxlength="1000"
                    placeholder="Escreva uma resposta ou nota (o usuário verá em Meus envios)..."
                    data-fb-note-for="${escapeHtml(item.id)}"
                  >${escapeHtml(item.adminNote || "")}</textarea>
                  <div class="fb-admin-row">
                    <select data-fb-status-for="${escapeHtml(item.id)}" aria-label="Status do feedback">
                      <option value="novo" ${st === "novo" ? "selected" : ""}>Novo</option>
                      <option value="em_analise" ${st === "em_analise" ? "selected" : ""}>Em análise</option>
                      <option value="concluido" ${st === "concluido" ? "selected" : ""}>Concluído</option>
                      <option value="arquivado" ${st === "arquivado" ? "selected" : ""}>Arquivado</option>
                    </select>
                    <div style="display:flex;gap:6px;">
                      <button type="button" class="btn btn-danger btn-sm" data-fb-delete="${escapeHtml(item.id)}">Excluir</button>
                      <button type="button" class="btn btn-primary btn-sm" data-fb-save="${escapeHtml(item.id)}">Salvar</button>
                    </div>
                  </div>
                </div>
              </article>
            `;
          }).join("")}
        </div>
      `}
    `;
  }

  function renderFeedbackModal() {
    const isWide = fm.activeTab === "admin" || (fm.activeTab === "mine" && fm.myItems.length > 0);
    const bodyHtml =
      fm.activeTab === "mine"
        ? renderMineTab()
        : fm.activeTab === "admin"
        ? renderAdminTab()
        : renderNewTab();

    modalRoot.innerHTML = `
      <div class="modal-card ${isWide ? "wide" : ""}">
        <div class="modal-header-row">
          <div>
            <h3 style="margin:0;">Feedback</h3>
            <p class="muted" style="margin-top:4px;font-size:0.84rem;">
              ${fm.activeTab === "admin"
                ? "Gerencie todos os envios, atualize status e responda direto pelo Planner."
                : fm.activeTab === "mine"
                ? "Acompanhe o andamento e as respostas dos feedbacks que você enviou."
                : "Rápido, simples e direto: avalie, escolha um tópico se quiser e conte sua ideia."}
            </p>
          </div>
          <button id="fbCloseTopBtn" class="modal-close-btn" type="button" aria-label="Fechar">×</button>
        </div>

        ${renderTabsHeader()}
        ${bodyHtml}
      </div>
    `;
    modalRoot.classList.remove("hidden");
    bindFeedbackEvents();
  }

  function bindFeedbackEvents() {
    document.getElementById("fbCloseTopBtn")?.addEventListener("click", closeModal);
    document.getElementById("fbCancelBtn")?.addEventListener("click", closeModal);
    document.getElementById("fbDoneCloseBtn")?.addEventListener("click", closeModal);

    modalRoot.querySelectorAll("[data-fb-tab]").forEach((btn) => {
      btn.addEventListener("click", () => {
        fm.activeTab = btn.getAttribute("data-fb-tab");
        if (fm.activeTab === "new") fm.error = "";
        renderFeedbackModal();
      });
    });

    // New tab interactions
    modalRoot.querySelectorAll("[data-fb-rating]").forEach((btn) => {
      btn.addEventListener("click", () => {
        const val = Number(btn.getAttribute("data-fb-rating"));
        fm.rating = fm.rating === val ? 0 : val;
        const caption = document.getElementById("fbRatingCaption");
        const found = FEEDBACK_RATINGS.find((r) => r.value === fm.rating);
        if (caption) caption.textContent = found ? `${found.value}/5 — ${found.label}` : "";
        modalRoot.querySelectorAll("[data-fb-rating]").forEach((b) => {
          b.classList.toggle("active", Number(b.getAttribute("data-fb-rating")) === fm.rating);
        });
      });
    });

    modalRoot.querySelectorAll("[data-fb-topic]").forEach((btn) => {
      btn.addEventListener("click", () => {
        const key = btn.getAttribute("data-fb-topic");
        if (fm.topics.has(key)) {
          fm.topics.delete(key);
          btn.classList.remove("active");
        } else {
          fm.topics.add(key);
          btn.classList.add("active");
        }
        const msgInput = document.getElementById("fbMessage");
        if (msgInput) msgInput.placeholder = getDynamicPlaceholder();
      });
    });

    const msgInput = document.getElementById("fbMessage");
    const countEl = document.getElementById("fbCount");
    if (msgInput) {
      msgInput.addEventListener("input", () => {
        fm.message = msgInput.value;
        if (countEl) countEl.textContent = `${fm.message.length} / 2000`;
      });
    }

    const allowCheck = document.getElementById("fbAllowContact");
    if (allowCheck) {
      allowCheck.addEventListener("change", () => {
        fm.allowContact = allowCheck.checked;
      });
    }

    document.getElementById("fbSendBtn")?.addEventListener("click", async () => {
      fm.error = "";
      const elapsed = Date.now() - lastFeedbackSentAt;
      if (elapsed < FEEDBACK_COOLDOWN_MS) {
        const waitSec = Math.ceil((FEEDBACK_COOLDOWN_MS - elapsed) / 1000);
        fm.error = `Aguarde ${waitSec}s antes de enviar outro feedback.`;
        renderFeedbackModal();
        return;
      }
      const message = fm.message.trim();
      if (message.length < 3) {
        fm.error = "Escreva um breve comentário (mínimo de 3 caracteres) antes de enviar.";
        renderFeedbackModal();
        return;
      }
      fm.sending = true;
      renderFeedbackModal();
      try {
        const result = await state.cloud.submitFeedback(state.user, {
          rating: fm.rating,
          topics: [...fm.topics],
          message,
          page: state.tab,
          allowContact: fm.allowContact,
        });
        lastFeedbackSentAt = Date.now();
        fm.sending = false;
        fm.success = result;
        fm.rating = 0;
        fm.topics.clear();
        fm.message = "";
        renderFeedbackModal();
      } catch (err) {
        fm.sending = false;
        fm.error = "Não foi possível enviar agora: " + (err.message || err);
        renderFeedbackModal();
      }
    });

    // Success screen actions
    document.getElementById("fbCopyProtocolBtn")?.addEventListener("click", async () => {
      const code = `#${fm.success?.protocol || ""}`;
      try {
        await navigator.clipboard.writeText(code);
        showToast(`Protocolo ${code} copiado!`);
      } catch {
        showToast(`Protocolo: ${code}`);
      }
    });
    document.getElementById("fbGoMineBtn")?.addEventListener("click", () => {
      fm.success = null;
      fm.activeTab = "mine";
      renderFeedbackModal();
    });
    document.getElementById("fbSendAnotherBtn")?.addEventListener("click", () => {
      fm.success = null;
      fm.error = "";
      renderFeedbackModal();
    });
    document.getElementById("fbEmptyNewBtn")?.addEventListener("click", () => {
      fm.activeTab = "new";
      renderFeedbackModal();
    });

    // Admin actions
    modalRoot.querySelectorAll("[data-fb-filter]").forEach((btn) => {
      btn.addEventListener("click", () => {
        const next = btn.getAttribute("data-fb-filter");
        fm.adminFilter = fm.adminFilter === next && next === "arquivado" ? "all" : next;
        renderFeedbackModal();
      });
    });

    const searchInput = document.getElementById("fbAdminSearch");
    if (searchInput) {
      searchInput.addEventListener("input", () => {
        const pos = searchInput.selectionStart;
        fm.adminSearch = searchInput.value;
        renderFeedbackModal();
        const refreshed = document.getElementById("fbAdminSearch");
        if (refreshed) {
          refreshed.focus();
          try {
            refreshed.setSelectionRange(pos, pos);
          } catch {}
        }
      });
    }

    document.getElementById("fbExportCsvBtn")?.addEventListener("click", () => {
      exportFeedbackCsv(filteredAdminItems());
    });

    modalRoot.querySelectorAll("[data-fb-save]").forEach((btn) => {
      btn.addEventListener("click", async () => {
        const id = btn.getAttribute("data-fb-save");
        const statusSel = modalRoot.querySelector(`[data-fb-status-for="${id}"]`);
        const noteEl = modalRoot.querySelector(`[data-fb-note-for="${id}"]`);
        if (!statusSel || !noteEl) return;
        btn.disabled = true;
        btn.textContent = "Salvando...";
        try {
          await state.cloud.updateFeedbackItem(id, {
            status: statusSel.value,
            adminNote: noteEl.value,
          });
          showToast("Feedback atualizado!");
        } catch (err) {
          showToast("Erro ao atualizar: " + (err.message || err));
          btn.disabled = false;
          btn.textContent = "Salvar";
        }
      });
    });

    modalRoot.querySelectorAll("[data-fb-delete]").forEach((btn) => {
      btn.addEventListener("click", async () => {
        const id = btn.getAttribute("data-fb-delete");
        if (!confirm("Excluir este feedback permanentemente?")) return;
        try {
          await state.cloud.deleteFeedbackItem(id);
          showToast("Feedback excluído.");
        } catch (err) {
          showToast("Erro ao excluir: " + (err.message || err));
        }
      });
    });
  }

  // Subscribe live to user's own feedback (and all feedback for admin)
  const unsubs = [];
  unsubs.push(
    state.cloud.subscribeMyFeedback(
      state.user.uid,
      (items) => {
        fm.myItems = items;
        fm.myLoaded = true;
        fm.myError = "";
        if (fm.activeTab === "mine" || modalRoot.querySelector(".fb-tabs")) {
          // Only re-render full modal when viewing mine, or update tab counter subtly when typing
          if (fm.activeTab === "mine") renderFeedbackModal();
          else {
            const tabBtn = modalRoot.querySelector('[data-fb-tab="mine"]');
            if (tabBtn) {
              tabBtn.innerHTML = `📬 Meus envios ${items.length ? `<span class="fb-tab-count">${items.length}</span>` : ""}`;
            }
          }
        }
      },
      (err) => {
        fm.myLoaded = true;
        fm.myError = err.message || err.code || "erro de permissão";
        if (fm.activeTab === "mine") renderFeedbackModal();
      }
    )
  );

  if (isAdmin) {
    unsubs.push(
      state.cloud.subscribeAllFeedback(
        (items) => {
          fm.adminItems = items;
          fm.adminLoaded = true;
          fm.adminError = "";
          if (fm.activeTab === "admin") {
            const activeEl = document.activeElement;
            const isEditingAdmin =
              activeEl &&
              (activeEl.id === "fbAdminSearch" ||
                activeEl.hasAttribute("data-fb-note-for") ||
                activeEl.hasAttribute("data-fb-status-for"));
            if (!isEditingAdmin) renderFeedbackModal();
          } else {
            const tabBtn = modalRoot.querySelector('[data-fb-tab="admin"]');
            const newCount = items.filter((i) => (i.status || "novo") === "novo").length;
            if (tabBtn) {
              tabBtn.innerHTML = `🛠️ Gerenciar ${newCount ? `<span class="fb-tab-count">${newCount}</span>` : ""}`;
            }
          }
        },
        (err) => {
          fm.adminLoaded = true;
          fm.adminError = err.message || err.code || "erro de permissão";
          if (fm.activeTab === "admin") renderFeedbackModal();
        }
      )
    );
  }

  feedbackUnsub = () => unsubs.forEach((fn) => fn());
  renderFeedbackModal();
}

document.getElementById("footerFeedbackBtn")?.addEventListener("click", openFeedbackModal);

// Initialize
initTheme();
if ("serviceWorker" in navigator) {
  navigator.serviceWorker.register("./sw.js").catch(() => {});
}
bootWithConfig(DEFAULT_FIREBASE_CONFIG);


