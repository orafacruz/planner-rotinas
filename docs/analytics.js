// Exact JS port of Android RoutineAnalytics.kt for identical streaks, rankings, and heatmap metrics

export const DEFAULT_ELIGIBLE_DAYS = [1, 2, 3, 4, 5, 6, 7]; // Calendar.DAY_OF_WEEK: 1=Sun .. 7=Sat

export function toLocalDateStr(date = new Date()) {
  const y = date.getFullYear();
  const m = String(date.getMonth() + 1).padStart(2, "0");
  const d = String(date.getDate()).padStart(2, "0");
  return `${y}-${m}-${d}`;
}

export function getYesterdayDateStr(today = new Date()) {
  const d = new Date(today.getFullYear(), today.getMonth(), today.getDate() - 1);
  return toLocalDateStr(d);
}

export function parseDateLocal(dateStr) {
  const [y, m, d] = String(dateStr).split("-").map(Number);
  if (!y || !m || !d) return null;
  return new Date(y, m - 1, d);
}

export function toCalendarDayOfWeek(dateObj) {
  // JS getDay(): 0=Sun..6=Sat -> Java Calendar.DAY_OF_WEEK: 1=Sun..7=Sat
  return dateObj.getDay() + 1;
}

export function isRoutineDaySuccessful(count, goal, negative) {
  const effectiveGoal = negative ? Math.max(0, Number(goal) || 0) : Math.max(1, Number(goal) || 1);
  return negative ? count <= effectiveGoal : count >= effectiveGoal;
}

export function buildLogLookup(logs) {
  const byDateAndRoutine = new Map();
  const minDateByRoutine = new Map();
  const commentsByDateAndRoutine = new Map();

  for (const log of logs) {
    if (!log.dateStr || !log.routineId) continue;
    const key = `${log.dateStr}|${log.routineId}`;
    byDateAndRoutine.set(key, Number(log.count) || 0);
    if (log.comment && log.comment.trim()) {
      commentsByDateAndRoutine.set(key, log.comment.trim());
    }
    const prevMin = minDateByRoutine.get(log.routineId);
    if (!prevMin || log.dateStr < prevMin) {
      minDateByRoutine.set(log.routineId, log.dateStr);
    }
  }

  return { byDateAndRoutine, minDateByRoutine, commentsByDateAndRoutine };
}

export function computeRoutineStreaks(routines, lookup, todayStr = toLocalDateStr()) {
  const result = new Map();
  if (!routines.length) return result;

  const todayDate = parseDateLocal(todayStr);
  if (!todayDate) return result;

  let globalMinDate = todayStr;
  for (const val of lookup.minDateByRoutine.values()) {
    if (val < globalMinDate) globalMinDate = val;
  }

  const startDate = parseDateLocal(globalMinDate) || todayDate;
  const dayKeyList = [];
  const cursor = new Date(startDate.getFullYear(), startDate.getMonth(), startDate.getDate());
  let safety = 0;
  while (cursor <= todayDate && safety < 1095) {
    dayKeyList.push({
      dateStr: toLocalDateStr(cursor),
      dayOfWeek: toCalendarDayOfWeek(cursor),
    });
    cursor.setDate(cursor.getDate() + 1);
    safety++;
  }
  if (!dayKeyList.length || dayKeyList[dayKeyList.length - 1].dateStr !== todayStr) {
    dayKeyList.push({ dateStr: todayStr, dayOfWeek: toCalendarDayOfWeek(todayDate) });
  }

  for (const r of routines) {
    const eligible = new Set(
      Array.isArray(r.eligibleDays) && r.eligibleDays.length ? r.eligibleDays : DEFAULT_ELIGIBLE_DAYS
    );
    const minDate = lookup.minDateByRoutine.get(r.id) || todayStr;
    const goal = r.dailyGoal;
    const negative = Boolean(r.negative);

    let running = 0;
    let best = 0;
    for (const day of dayKeyList) {
      if (day.dateStr < minDate || !eligible.has(day.dayOfWeek)) continue;
      const count = lookup.byDateAndRoutine.get(`${day.dateStr}|${r.id}`) || 0;
      if (isRoutineDaySuccessful(count, goal, negative)) {
        running++;
        if (running > best) best = running;
      } else {
        running = 0;
      }
    }

    const todayPair = dayKeyList[dayKeyList.length - 1];
    const isTodayEligible = eligible.has(todayPair.dayOfWeek) && todayStr >= minDate;
    const todayCount = lookup.byDateAndRoutine.get(`${todayStr}|${r.id}`) || 0;
    const todaySuccess = isRoutineDaySuccessful(todayCount, goal, negative);

    const startIndex = isTodayEligible && !todaySuccess && !negative
      ? dayKeyList.length - 2
      : dayKeyList.length - 1;

    let current = 0;
    for (let i = startIndex; i >= 0; i--) {
      const day = dayKeyList[i];
      if (day.dateStr < minDate) break;
      if (!eligible.has(day.dayOfWeek)) continue;
      const count = lookup.byDateAndRoutine.get(`${day.dateStr}|${r.id}`) || 0;
      if (isRoutineDaySuccessful(count, goal, negative)) {
        current++;
      } else {
        break;
      }
    }

    result.set(r.id, { currentStreak: current, bestStreak: best });
  }
  return result;
}

export function computeWeeklyProgress(routine, lookup, todayStr = toLocalDateStr()) {
  const today = parseDateLocal(todayStr) || new Date();
  const jsDay = today.getDay(); // 0=Sun..6=Sat
  const daysToMonday = jsDay === 0 ? 6 : jsDay - 1;
  const monday = new Date(today.getFullYear(), today.getMonth(), today.getDate() - daysToMonday);

  const eligible = new Set(
    Array.isArray(routine.eligibleDays) && routine.eligibleDays.length
      ? routine.eligibleDays
      : DEFAULT_ELIGIBLE_DAYS
  );
  const minDate = lookup.minDateByRoutine.get(routine.id) || todayStr;
  let daysDone = 0;

  for (let i = 0; i < 7; i++) {
    const d = new Date(monday.getFullYear(), monday.getMonth(), monday.getDate() + i);
    const dStr = toLocalDateStr(d);
    const calDow = toCalendarDayOfWeek(d);
    if (dStr >= minDate && dStr <= todayStr && eligible.has(calDow)) {
      const count = lookup.byDateAndRoutine.get(`${dStr}|${routine.id}`) || 0;
      if (isRoutineDaySuccessful(count, routine.dailyGoal, Boolean(routine.negative))) {
        daysDone++;
      }
    }
  }

  const effectiveGoal = Math.max(1, Math.min(Number(routine.weeklyGoal) || 7, eligible.size));
  return {
    daysDone,
    weeklyGoal: effectiveGoal,
    rate: Math.min(1, Math.max(0, daysDone / effectiveGoal)),
  };
}

export function computePeriodRate(routine, lookup, daysWindow, todayStr = toLocalDateStr()) {
  const today = parseDateLocal(todayStr) || new Date();
  const eligible = new Set(
    Array.isArray(routine.eligibleDays) && routine.eligibleDays.length
      ? routine.eligibleDays
      : DEFAULT_ELIGIBLE_DAYS
  );
  const minDate = lookup.minDateByRoutine.get(routine.id) || todayStr;

  let eligibleCount = 0;
  let successCount = 0;
  for (let i = 0; i < daysWindow; i++) {
    const d = new Date(today.getFullYear(), today.getMonth(), today.getDate() - i);
    const dStr = toLocalDateStr(d);
    const calDow = toCalendarDayOfWeek(d);
    if (dStr < minDate || !eligible.has(calDow)) continue;
    eligibleCount++;
    const count = lookup.byDateAndRoutine.get(`${dStr}|${routine.id}`) || 0;
    if (isRoutineDaySuccessful(count, routine.dailyGoal, Boolean(routine.negative))) {
      successCount++;
    }
  }

  if (eligibleCount === 0) return null;
  return successCount / eligibleCount;
}

export function computeCategoryRankings(categories, routines, ratesById, streaksById) {
  if (!categories.length) return [];
  const validIds = new Set(categories.map((c) => c.id));
  const fallbackId = categories[0].id;
  const grouped = new Map(categories.map((c) => [c.id, []]));

  for (const r of routines) {
    const catId = validIds.has(r.categoryId) ? r.categoryId : fallbackId;
    grouped.get(catId).push(r);
  }

  return categories
    .map((cat) => {
      const catRoutines = grouped.get(cat.id) || [];
      const habitsCount = catRoutines.filter((r) => !r.negative).length;
      const limitsCount = catRoutines.filter((r) => r.negative).length;
      const validRates = catRoutines
        .map((r) => ratesById.get(r.id))
        .filter((v) => typeof v === "number");
      const completionRate = validRates.length
        ? validRates.reduce((a, b) => a + b, 0) / validRates.length
        : 0;
      const avgCurrentStreak = catRoutines.length
        ? catRoutines.reduce((sum, r) => sum + (streaksById.get(r.id)?.currentStreak || 0), 0) /
          catRoutines.length
        : 0;
      const bestStreak = catRoutines.reduce(
        (max, r) => Math.max(max, streaksById.get(r.id)?.bestStreak || 0),
        0
      );

      return {
        category: cat,
        habitsCount,
        limitsCount,
        totalRoutines: catRoutines.length,
        completionRate,
        avgCurrentStreak,
        bestStreak,
      };
    })
    .sort((a, b) => {
      if ((a.totalRoutines > 0) !== (b.totalRoutines > 0)) return b.totalRoutines > 0 ? 1 : -1;
      if (b.completionRate !== a.completionRate) return b.completionRate - a.completionRate;
      return b.avgCurrentStreak - a.avgCurrentStreak;
    });
}

export function computeMonthlyHeatmap(year, month0Based, routines, lookup, todayStr = toLocalDateStr()) {
  const daysInMonth = new Date(year, month0Based + 1, 0).getDate();
  const cells = [];

  for (let day = 1; day <= daysInMonth; day++) {
    const dateObj = new Date(year, month0Based, day);
    const dateStr = toLocalDateStr(dateObj);
    const dayOfWeek = toCalendarDayOfWeek(dateObj);
    const isFuture = dateStr > todayStr;
    const isToday = dateStr === todayStr;

    let metCount = 0;
    let totalCount = 0;
    let hasComment = false;

    if (!isFuture) {
      for (const r of routines) {
        const eligible = new Set(
          Array.isArray(r.eligibleDays) && r.eligibleDays.length
            ? r.eligibleDays
            : DEFAULT_ELIGIBLE_DAYS
        );
        const minDate = lookup.minDateByRoutine.get(r.id) || todayStr;
        const key = `${dateStr}|${r.id}`;
        if (lookup.commentsByDateAndRoutine.has(key)) {
          hasComment = true;
        }
        if (eligible.has(dayOfWeek) && dateStr >= minDate) {
          totalCount++;
          const count = lookup.byDateAndRoutine.get(key) || 0;
          if (isRoutineDaySuccessful(count, r.dailyGoal, Boolean(r.negative))) {
            metCount++;
          }
        }
      }
    }

    const ratio = totalCount === 0 || isFuture ? -1 : metCount / totalCount;
    cells.push({
      dateStr,
      dayOfMonth: day,
      dayOfWeek,
      metCount,
      totalCount,
      ratio,
      hasComment,
      isToday,
      isFuture,
    });
  }

  return cells;
}
