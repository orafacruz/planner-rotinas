import assert from "node:assert/strict";
import { test } from "node:test";
import {
  buildLogLookup,
  computeCategoryTodaySummary,
  computeMonthlyHeatmap,
  computePendingEligibleToday,
  computePeriodRate,
  computeRoutineStreaks,
  computeWeeklyProgress,
  getEffectiveWeeklyGoal,
  isRoutineDaySuccessful,
  isRoutineEligibleOnDate,
} from "./analytics.js";

test("isRoutineDaySuccessful handles habits and avoidance limits", () => {
  assert.equal(isRoutineDaySuccessful(0, 0, false), false);
  assert.equal(isRoutineDaySuccessful(1, 0, false), true);
  assert.equal(isRoutineDaySuccessful(2, 3, false), false);
  assert.equal(isRoutineDaySuccessful(3, 3, false), true);

  assert.equal(isRoutineDaySuccessful(0, 0, true), true);
  assert.equal(isRoutineDaySuccessful(1, 0, true), false);
  assert.equal(isRoutineDaySuccessful(2, 2, true), true);
  assert.equal(isRoutineDaySuccessful(3, 2, true), false);
});

test("getEffectiveWeeklyGoal clamps weeklyGoal to eligibleDays count", () => {
  assert.equal(getEffectiveWeeklyGoal({ weeklyGoal: 7, eligibleDays: [3, 5] }), 2);
  assert.equal(getEffectiveWeeklyGoal({ weeklyGoal: 3, eligibleDays: [2, 3, 4, 5, 6] }), 3);
  assert.equal(getEffectiveWeeklyGoal({ weeklyGoal: 0, eligibleDays: [2, 4, 6] }), 3);
  assert.equal(getEffectiveWeeklyGoal({ weeklyGoal: 5, eligibleDays: [] }), 5);
});

test("computeCategoryTodaySummary counts only routines eligible today (Item 1)", () => {
  // 2026-10-11 is Sunday (Calendar.DAY_OF_WEEK = 1)
  const routines = [
    { id: "agua", dailyGoal: 1, negative: false, eligibleDays: [1, 2, 3, 4, 5, 6, 7] },
    { id: "ingles", dailyGoal: 1, negative: false, eligibleDays: [2, 3, 4, 5, 6] }, // off on Sunday
    { id: "leitura", dailyGoal: 1, negative: false, eligibleDays: [1, 7] },
  ];
  const lookup = buildLogLookup([
    { dateStr: "2026-10-11", routineId: "agua", count: 1 },
    { dateStr: "2026-10-11", routineId: "leitura", count: 0 },
  ]);

  const summary = computeCategoryTodaySummary(routines, lookup, "2026-10-11");
  assert.equal(summary.totalRoutines, 3);
  assert.equal(summary.eligibleCount, 2);
  assert.equal(summary.metCount, 1);
  assert.equal(summary.offCount, 1);
  assert.equal(summary.ratio, 0.5);

  const allOff = computeCategoryTodaySummary([routines[1]], lookup, "2026-10-11");
  assert.equal(allOff.eligibleCount, 0);
  assert.equal(allOff.offCount, 1);
  assert.equal(allOff.ratio, 0);
});

test("isRoutineEligibleOnDate distinguishes active vs rest days (Item 2)", () => {
  const weekdays = { eligibleDays: [2, 3, 4, 5, 6] };
  assert.equal(isRoutineEligibleOnDate(weekdays, "2026-10-09"), true); // Friday
  assert.equal(isRoutineEligibleOnDate(weekdays, "2026-10-10"), false); // Saturday
  assert.equal(isRoutineEligibleOnDate(weekdays, "2026-10-11"), false); // Sunday
});

test("computeRoutineStreaks uses daily mode when weeklyGoal >= eligibleDays (Item 4 strict)", () => {
  const routine = {
    id: "treino",
    dailyGoal: 1,
    weeklyGoal: 4,
    negative: false,
    eligibleDays: [2, 3, 4, 6], // Mon, Tue, Wed, Fri
  };
  const lookup = buildLogLookup([
    { dateStr: "2026-10-05", routineId: "treino", count: 1 }, // Mon
    { dateStr: "2026-10-06", routineId: "treino", count: 1 }, // Tue
    { dateStr: "2026-10-07", routineId: "treino", count: 1 }, // Wed
    // Thu skipped (off-day)
  ]);

  const st = computeRoutineStreaks([routine], lookup, "2026-10-09").get("treino");
  assert.equal(st.isWeeklyStreak, false);
  assert.equal(st.currentStreak, 3); // Friday morning grace keeps streak alive
  assert.equal(st.bestStreak, 3);
});

test("computeRoutineStreaks uses weekly mode with grace week for flexible routines (Item 4 flexible)", () => {
  // Week 1: Mon 2026-09-28 .. Sun 2026-10-04 (3/3 met -> ok)
  // Week 2: Mon 2026-10-05 .. Sun 2026-10-11 (2 eligible + 1 Saturday bonus = 3/3 -> ok!)
  // Week 3: Mon 2026-10-12 .. (only 0 so far on Tuesday morning -> grace keeps 2 sem!)
  const routine = {
    id: "academia",
    dailyGoal: 1,
    weeklyGoal: 3,
    negative: false,
    eligibleDays: [2, 3, 4, 5, 6], // Seg-Sex
  };
  const lookup = buildLogLookup([
    { dateStr: "2026-09-28", routineId: "academia", count: 1 }, // W1 Mon
    { dateStr: "2026-09-30", routineId: "academia", count: 1 }, // W1 Wed
    { dateStr: "2026-10-02", routineId: "academia", count: 1 }, // W1 Fri
    { dateStr: "2026-10-05", routineId: "academia", count: 1 }, // W2 Mon
    { dateStr: "2026-10-07", routineId: "academia", count: 1 }, // W2 Wed
    { dateStr: "2026-10-10", routineId: "academia", count: 1 }, // W2 Sat bonus!
  ]);

  const st = computeRoutineStreaks([routine], lookup, "2026-10-13").get("academia");
  assert.equal(st.isWeeklyStreak, true);
  assert.equal(st.currentStreak, 2);
  assert.equal(st.bestStreak, 2);
});

test("computeWeeklyProgress grants bonus off-days only to positive habits (Item 5)", () => {
  const habit = {
    id: "corrida",
    dailyGoal: 1,
    weeklyGoal: 3,
    negative: false,
    eligibleDays: [2, 3, 4, 5, 6], // Mon-Fri
  };
  const avoid = {
    id: "doce",
    dailyGoal: 0,
    weeklyGoal: 3,
    negative: true,
    eligibleDays: [2, 3, 4, 5, 6], // Mon-Fri
  };
  const lookup = buildLogLookup([
    { dateStr: "2026-10-05", routineId: "corrida", count: 1 }, // Mon
    { dateStr: "2026-10-07", routineId: "corrida", count: 1 }, // Wed
    { dateStr: "2026-10-10", routineId: "corrida", count: 1 }, // Sat BONUS
    { dateStr: "2026-10-05", routineId: "doce", count: 0 }, // Mon ok
    // Sat/Sun missing (count 0) must NOT become bonus for avoidance!
  ]);

  const hw = computeWeeklyProgress(habit, lookup, "2026-10-11");
  assert.equal(hw.eligibleDone, 2);
  assert.equal(hw.bonusDays, 1);
  assert.equal(hw.daysDone, 3);
  assert.equal(hw.weeklyGoal, 3);
  assert.equal(hw.rate, 1);
  assert.equal(hw.isWeeklyStreak, true);

  const aw = computeWeeklyProgress(avoid, lookup, "2026-10-11");
  assert.equal(aw.bonusDays, 0);
  // Mon..Fri = 5 eligible days, all count 0 <= 0 -> 5 eligibleDone (no weekend bonus)
  assert.equal(aw.eligibleDone, 5);
  assert.equal(aw.daysDone, 5);
});

test("computePeriodRate and computeMonthlyHeatmap ignore non-eligible days in denominator", () => {
  const routine = {
    id: "estudo",
    dailyGoal: 1,
    weeklyGoal: 2,
    negative: false,
    eligibleDays: [2, 4], // Mon, Wed
  };
  const lookup = buildLogLookup([
    { dateStr: "2026-10-05", routineId: "estudo", count: 1 }, // Mon ok
    { dateStr: "2026-10-07", routineId: "estudo", count: 0 }, // Wed fail
  ]);

  // 7 days ending Sun 2026-10-11 -> only Mon and Wed are eligible from minDate 2026-10-05
  assert.equal(computePeriodRate(routine, lookup, 7, "2026-10-11"), 0.5);

  const cells = computeMonthlyHeatmap(2026, 9, [routine], lookup, "2026-10-11");
  const satCell = cells.find((c) => c.dateStr === "2026-10-10");
  assert.equal(satCell.totalCount, 0);
  assert.equal(satCell.ratio, -1);
});

test("computePendingEligibleToday keeps only eligible unfulfilled routines in order", () => {
  // 2026-10-11 is Sunday (Calendar.DAY_OF_WEEK = 1)
  const routines = [
    { id: "off_day", dailyGoal: 1, negative: false, eligibleDays: [2, 3, 4, 5, 6] }, // rest on Sunday
    { id: "done_habit", dailyGoal: 2, negative: false, eligibleDays: [1, 2, 3, 4, 5, 6, 7] },
    { id: "ok_avoid", dailyGoal: 1, negative: true, eligibleDays: [1, 2, 3, 4, 5, 6, 7] },
    { id: "todo_first", dailyGoal: 2, negative: false, eligibleDays: [1, 7] },
    { id: "alert_avoid", dailyGoal: 0, negative: true, eligibleDays: [1, 2, 3, 4, 5, 6, 7] },
    { id: "todo_second", dailyGoal: 1, negative: false, eligibleDays: [1, 2, 3, 4, 5, 6, 7] },
  ];
  const lookup = buildLogLookup([
    { dateStr: "2026-10-11", routineId: "done_habit", count: 2 },
    { dateStr: "2026-10-11", routineId: "ok_avoid", count: 1 },
    { dateStr: "2026-10-11", routineId: "todo_first", count: 1 },
    { dateStr: "2026-10-11", routineId: "alert_avoid", count: 1 },
  ]);

  const pendingIds = computePendingEligibleToday(routines, lookup, "2026-10-11").map((r) => r.id);
  assert.deepEqual(pendingIds, ["todo_first", "alert_avoid", "todo_second"]);
});

