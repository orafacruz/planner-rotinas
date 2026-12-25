import {
  buildLogLookup,
  computeCategoryRankings,
  computeMonthlyHeatmap,
  computePeriodRate,
  computeRoutineStreaks,
  computeWeeklyProgress,
  getYesterdayDateStr,
  toLocalDateStr,
} from "./analytics.js";
import { DEFAULT_FIREBASE_CONFIG } from "./firebase-config.js";
import {
  PlannerCloud,
  shortIdSuffix,
  slugifyId,
} from "./firebase-sync.js";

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
  insightsDays: 7,
  heatmapYear: new Date().getFullYear(),
  heatmapMonth: new Date().getMonth(),
  heatmapCategoryId: "all",
  heatmapSelectedDate: toLocalDateStr(),
  categories: [],
  routines: [],
  logs: [],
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

const FEEDBACK_COOLDOWN_MS = 15000;
let lastFeedbackSentAt = 0;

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
  } else {
    renderAccount();
  }
}

function renderRoutinesHome(lookup, streaks, todayStr) {
  const cats = getEffectiveCategories();
  const validCatIds = new Set(cats.map((c) => c.id));
  const fallbackId = cats[0].id;

  const cardsHtml = cats
    .map((cat) => {
      const catRoutines = state.routines.filter((r) =>
        (validCatIds.has(r.categoryId) ? r.categoryId : fallbackId) === cat.id
      );
      const habits = catRoutines.filter((r) => !r.negative);
      const avoids = catRoutines.filter((r) => r.negative);
      let metToday = 0;
      for (const r of catRoutines) {
        const count = lookup.byDateAndRoutine.get(`${todayStr}|${r.id}`) || 0;
        const goal = r.negative ? Math.max(0, r.dailyGoal) : Math.max(1, r.dailyGoal);
        const ok = r.negative ? count <= goal : count >= goal;
        if (ok) metToday++;
      }
      const ratio = catRoutines.length ? metToday / catRoutines.length : 0;
      return `
        <button type="button" class="cat-card ${colorClass(cat.colorKey)}" data-open-cat="${escapeHtml(cat.id)}">
          <div class="cat-top">
            <div class="cat-icon">${iconFor(cat.iconKey)}</div>
            ${ringSvg(ratio)}
          </div>
          <div>
            <h3 class="cat-title">${escapeHtml(cat.name)}</h3>
            <p class="cat-meta">${metToday}/${catRoutines.length} metas hoje · ${habits.length} hábito(s) · ${avoids.length} evitar</p>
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
    ${state.routines.length === 0 ? `
      <div class="card" style="margin-bottom:16px;">
        <p class="muted">Nenhuma rotina encontrada na nuvem ainda. Crie sua primeira rotina acima ou abra o app Android conectado nesta mesma conta Google para enviar automaticamente seus dados.</p>
      </div>
    ` : ""}
    <div class="bento-grid">${cardsHtml}</div>
  `;

  appView.querySelectorAll("[data-open-cat]").forEach((el) => {
    el.addEventListener("click", () => {
      state.selectedCategoryId = el.getAttribute("data-open-cat");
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
  const habits = catRoutines.filter((r) => !r.negative);
  const avoids = catRoutines.filter((r) => r.negative);

  const renderCard = (r) => {
    const count = lookup.byDateAndRoutine.get(`${activeDate}|${r.id}`) || 0;
    const goal = r.negative ? Math.max(0, r.dailyGoal) : Math.max(1, r.dailyGoal);
    const ok = r.negative ? count <= goal : count >= goal;
    const weekly = computeWeeklyProgress(r, lookup, todayStr);
    const streak = streaks.get(r.id)?.currentStreak || 0;
    const comment = lookup.commentsByDateAndRoutine.get(`${activeDate}|${r.id}`) || "";
    const pct = r.negative
      ? (count <= goal ? 100 : Math.min(100, (count / Math.max(1, goal)) * 100))
      : Math.min(100, (count / Math.max(1, goal)) * 100);

    return `
      <div class="routine-card ${r.negative ? "avoid" : ""}">
        <div class="routine-row">
          <div>
            <p class="routine-name">${escapeHtml(r.name)}</p>
            <div class="badges">
              <span class="pill ${ok ? "success" : (r.negative ? "avoid" : "")}">
                ${r.negative ? `Limite ${goal}` : `Meta ${goal}`}
              </span>
              <span class="pill">Semana ${weekly.daysDone}/${weekly.weeklyGoal}</span>
              ${streak > 0 ? `<span class="pill streak">🔥 ${streak}d</span>` : ""}
            </div>
          </div>
          <div class="stepper">
            <button class="step-btn" type="button" data-dec="${escapeHtml(r.id)}" aria-label="Diminuir">−</button>
            <span class="step-count">${count}</span>
            <button class="step-btn plus" type="button" data-inc="${escapeHtml(r.id)}" aria-label="Aumentar">+</button>
          </div>
        </div>
        <div class="progress-track">
          <div class="progress-fill" style="width:${pct.toFixed(0)}%;background:${r.negative && !ok ? "var(--danger)" : (ok ? "var(--success)" : "var(--primary)")};"></div>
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
          <p class="muted">Exibindo registros de <strong>${dateLabel}</strong> (${activeDate})</p>
        </div>
      </div>
      <div style="display:flex;flex-wrap:wrap;gap:8px;align-items:center;">
        <div class="segmented">
          <button type="button" data-daymode="today" class="${state.dayMode === "today" ? "active" : ""}">Hoje</button>
          <button type="button" data-daymode="yesterday" class="${state.dayMode === "yesterday" ? "active" : ""}">Ontem</button>
        </div>
        <button id="newRoutineInCatBtn" class="btn btn-primary btn-sm" type="button">+ Nova</button>
      </div>
    </div>

    ${catRoutines.length === 0 ? `<div class="card"><p class="muted">Nenhuma rotina nesta categoria ainda.</p></div>` : ""}
    ${habits.length ? `<div class="group-title">Hábitos (${habits.length})</div><div class="routine-list">${habits.map(renderCard).join("")}</div>` : ""}
    ${avoids.length ? `<div class="group-title">Evitar (${avoids.length})</div><div class="routine-list">${avoids.map(renderCard).join("")}</div>` : ""}
  `;

  document.getElementById("backToCatsBtn")?.addEventListener("click", () => {
    state.selectedCategoryId = null;
    renderApp();
  });
  document.getElementById("newRoutineInCatBtn")?.addEventListener("click", () => openRoutineModal(null, cat.id));
  appView.querySelectorAll("[data-daymode]").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.dayMode = btn.getAttribute("data-daymode");
      renderApp();
    });
  });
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
                ${item.totalRoutines} rotina(s) · média 🔥 ${item.avgCurrentStreak.toFixed(1)}d · recorde ${item.bestStreak}d
              </span>
            </div>
          `;
        }).join("")}
      </div>

      <div class="card">
        <h3 style="margin:0 0 8px;">Sequências & Recordes</h3>
        ${streakSorted.length === 0 ? `<p class="muted">Sem rotinas cadastradas.</p>` : streakSorted.map((r) => {
          const st = streaks.get(r.id) || { currentStreak: 0, bestStreak: 0 };
          return `
            <div class="streak-row">
              <div>
                <strong>${escapeHtml(r.name)}</strong>
                <div class="muted" style="font-size:0.76rem;">${r.negative ? "Evitar" : "Hábito"}</div>
              </div>
              <div style="text-align:right;">
                <span class="pill streak">🔥 ${st.currentStreak}d</span>
                <span class="pill">Rec. ${st.bestStreak}d</span>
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
          <input id="rWeekly" type="number" min="1" max="7" value="${existing ? existing.weeklyGoal : 7}" />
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
        <label>Dias da semana</label>
        <div class="day-picker" id="rDays">
          ${DAY_LABELS.map((d) => `
            <button type="button" data-day="${d.id}" class="${selectedDays.has(d.id) ? "active" : ""}">${d.short}</button>
          `).join("")}
        </div>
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

  modalRoot.querySelectorAll("[data-day]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const id = Number(btn.getAttribute("data-day"));
      if (selectedDays.has(id) && selectedDays.size > 1) {
        selectedDays.delete(id);
        btn.classList.remove("active");
      } else {
        selectedDays.add(id);
        btn.classList.add("active");
      }
    });
  });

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
    const negative = document.getElementById("rNeg").value === "true";
    const dailyGoal = Number(document.getElementById("rDaily").value);
    const weeklyGoal = Number(document.getElementById("rWeekly").value);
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

function openFeedbackModal() {
  if (!state.user || !state.cloud) return;
  const selectedTopics = new Set();

  modalRoot.innerHTML = `
    <div class="modal-card">
      <div>
        <h3 style="margin:0;">Enviar feedback</h3>
        <p class="muted" style="margin-top:4px;font-size:0.84rem;">
          Sua opinião ajuda a evoluir o Planner. Escolha um ou mais tópicos se quiser e escreva livremente.
        </p>
      </div>

      <div class="field">
        <label>Tópicos sugeridos (opcional)</label>
        <div class="chips-row" style="margin-bottom:0;" id="fbTopics">
          ${FEEDBACK_TOPICS.map((t) => `
            <button type="button" class="chip" data-fb-topic="${t.key}">${escapeHtml(t.label)}</button>
          `).join("")}
        </div>
      </div>

      <div class="field">
        <label for="fbMessage">Mensagem</label>
        <textarea
          id="fbMessage"
          rows="5"
          maxlength="2000"
          placeholder="Conte o que gostou, o que pode melhorar ou alguma ideia que sentiu falta..."
        ></textarea>
        <div id="fbCount" class="char-counter">0 / 2000</div>
      </div>

      <div id="fbError" class="error-box hidden"></div>

      <div style="display:flex;justify-content:flex-end;gap:8px;">
        <button id="fbCancelBtn" class="btn btn-outlined btn-sm" type="button">Cancelar</button>
        <button id="fbSendBtn" class="btn btn-primary btn-sm" type="button">Enviar</button>
      </div>
    </div>
  `;
  modalRoot.classList.remove("hidden");

  const msgInput = document.getElementById("fbMessage");
  const countEl = document.getElementById("fbCount");
  const errEl = document.getElementById("fbError");
  const sendBtn = document.getElementById("fbSendBtn");

  msgInput.addEventListener("input", () => {
    countEl.textContent = `${msgInput.value.length} / 2000`;
  });

  modalRoot.querySelectorAll("[data-fb-topic]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const key = btn.getAttribute("data-fb-topic");
      if (selectedTopics.has(key)) {
        selectedTopics.delete(key);
        btn.classList.remove("active");
      } else {
        selectedTopics.add(key);
        btn.classList.add("active");
      }
    });
  });

  document.getElementById("fbCancelBtn")?.addEventListener("click", closeModal);
  sendBtn.addEventListener("click", async () => {
    errEl.classList.add("hidden");
    const elapsed = Date.now() - lastFeedbackSentAt;
    if (elapsed < FEEDBACK_COOLDOWN_MS) {
      const waitSec = Math.ceil((FEEDBACK_COOLDOWN_MS - elapsed) / 1000);
      errEl.textContent = `Aguarde ${waitSec}s antes de enviar outro feedback.`;
      errEl.classList.remove("hidden");
      return;
    }
    const message = msgInput.value.trim();
    if (message.length < 3) {
      errEl.textContent = "Escreva um breve comentário antes de enviar.";
      errEl.classList.remove("hidden");
      return;
    }
    sendBtn.disabled = true;
    sendBtn.textContent = "Enviando...";
    try {
      await state.cloud.submitFeedback(state.user, {
        topics: [...selectedTopics],
        message,
        page: state.tab,
      });
      lastFeedbackSentAt = Date.now();
      closeModal();
      showToast("Obrigado pelo feedback! 💛");
    } catch (err) {
      errEl.textContent = "Não foi possível enviar agora: " + (err.message || err);
      errEl.classList.remove("hidden");
      sendBtn.disabled = false;
      sendBtn.textContent = "Enviar";
    }
  });
}

document.getElementById("footerFeedbackBtn")?.addEventListener("click", openFeedbackModal);

// Initialize
initTheme();
if ("serviceWorker" in navigator) {
  navigator.serviceWorker.register("./sw.js").catch(() => {});
}
bootWithConfig(DEFAULT_FIREBASE_CONFIG);


