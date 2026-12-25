package com.example.ui

import com.example.data.RoutineCategory
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class RoutineStreakStats(
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val isWeeklyStreak: Boolean = false
)

data class WeeklyProgressStats(
    val daysDone: Int = 0,
    val eligibleDone: Int = 0,
    val bonusDays: Int = 0,
    val weeklyGoal: Int = 7,
    val isWeeklyStreak: Boolean = false,
    val rate: Float = 0f
)

data class CategoryInsightStats(
    val category: RoutineCategory,
    val habitsCount: Int,
    val limitsCount: Int,
    val totalRoutines: Int,
    val completionRate: Float,
    val avgCurrentStreak: Float,
    val bestStreak: Int
)

data class HeatmapDayStatus(
    val dateStr: String,
    val dayOfMonth: Int,
    val metCount: Int,
    val totalCount: Int,
    val ratio: Float, // -1f if no eligible routines on this day
    val hasComment: Boolean,
    val isToday: Boolean,
    val isFuture: Boolean
)

data class HistoryIndex(
    val countsByDateAndRoutine: Map<String, Int>,
    val minDateByRoutine: Map<String, String>,
    val allDates: Set<String>
)

object RoutineAnalytics {
    private val defaultEligibleDays = setOf(1, 2, 3, 4, 5, 6, 7)

    fun isRoutineDaySuccessful(count: Int, goal: Int, isNegative: Boolean): Boolean {
        val effectiveGoal = if (isNegative) goal.coerceAtLeast(0) else maxOf(1, goal)
        return if (isNegative) count <= effectiveGoal else count >= effectiveGoal
    }

    fun computeHistoryIndex(history: Set<String>): HistoryIndex {
        if (history.isEmpty()) {
            return HistoryIndex(emptyMap(), emptyMap(), emptySet())
        }
        val counts = HashMap<String, Int>(history.size)
        val minDates = HashMap<String, String>()
        val dates = HashSet<String>()
        for (entry in history) {
            val parts = entry.split("|")
            if (parts.size >= 3) {
                val date = parts[0]
                val name = parts[1]
                val count = parts[2].toIntOrNull() ?: 0
                counts["$date|$name"] = count
                dates.add(date)
                val currentMin = minDates[name]
                if (currentMin == null || date < currentMin) {
                    minDates[name] = date
                }
            }
        }
        return HistoryIndex(counts, minDates, dates)
    }

    private fun normalizeEligibleDays(raw: Set<Int>?): Set<Int> {
        val clean = raw?.filter { it in 1..7 }?.toSet().orEmpty()
        return if (clean.isEmpty()) defaultEligibleDays else clean
    }

    private fun mondayOfWeek(date: Date): Date {
        val cal = Calendar.getInstance()
        cal.time = date
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val dow = cal.get(Calendar.DAY_OF_WEEK) // 1=Sun..7=Sat
        val daysToMonday = if (dow == Calendar.SUNDAY) 6 else dow - Calendar.MONDAY
        cal.add(Calendar.DAY_OF_YEAR, -daysToMonday)
        return cal.time
    }

    fun getEffectiveWeeklyGoal(weeklyGoal: Int, eligibleDays: Set<Int>?): Int {
        val normalized = normalizeEligibleDays(eligibleDays)
        val base = if (weeklyGoal >= 1) weeklyGoal else 7
        return minOf(base, normalized.size).coerceAtLeast(1)
    }

    fun isRoutineEligibleOnDate(
        eligibleDays: Set<Int>?,
        dateStr: String
    ): Boolean {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val parsed = try { sdf.parse(dateStr) } catch (_: Exception) { null } ?: return true
        val cal = Calendar.getInstance()
        cal.time = parsed
        return cal.get(Calendar.DAY_OF_WEEK) in normalizeEligibleDays(eligibleDays)
    }

    fun computeWeeklyProgress(
        routine: String,
        dailyGoal: Int,
        weeklyGoal: Int,
        isNegative: Boolean,
        eligibleDays: Set<Int>?,
        todayCount: Int,
        historyIndex: HistoryIndex,
        todayStr: String = SimpleDateFormat("yyyy-MM-dd", Locale("pt", "BR")).format(Date())
    ): WeeklyProgressStats {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val todayDate = try { sdf.parse(todayStr) } catch (_: Exception) { Date() } ?: Date()
        val monday = mondayOfWeek(todayDate)
        val normalizedEligible = normalizeEligibleDays(eligibleDays)
        val minDate = historyIndex.minDateByRoutine[routine] ?: todayStr
        val cal = Calendar.getInstance()
        cal.time = monday

        var eligibleDone = 0
        var bonusDays = 0
        for (i in 0..6) {
            val dStr = sdf.format(cal.time)
            val dow = cal.get(Calendar.DAY_OF_WEEK)
            if (dStr >= minDate && dStr <= todayStr) {
                val count = if (dStr == todayStr) todayCount else (historyIndex.countsByDateAndRoutine["$dStr|$routine"] ?: 0)
                if (dow in normalizedEligible) {
                    if (isRoutineDaySuccessful(count, dailyGoal, isNegative)) {
                        eligibleDone++
                    }
                } else if (!isNegative && isRoutineDaySuccessful(count, dailyGoal, false)) {
                    // Bonus off-days apply ONLY to positive habits, never to avoidance limits
                    bonusDays++
                }
            }
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }

        val effectiveGoal = getEffectiveWeeklyGoal(weeklyGoal, normalizedEligible)
        val daysDone = eligibleDone + bonusDays
        return WeeklyProgressStats(
            daysDone = daysDone,
            eligibleDone = eligibleDone,
            bonusDays = bonusDays,
            weeklyGoal = effectiveGoal,
            isWeeklyStreak = effectiveGoal < normalizedEligible.size,
            rate = (daysDone.toFloat() / effectiveGoal.toFloat()).coerceIn(0f, 1f)
        )
    }

    fun computeRoutineStreaks(
        routines: List<String>,
        routineCounts: Map<String, Int>,
        routineGoals: Map<String, Int>,
        routineNegativeStatus: Map<String, Boolean>,
        routineEligibleDays: Map<String, Set<Int>>,
        historyIndex: HistoryIndex,
        todayStr: String = SimpleDateFormat("yyyy-MM-dd", Locale("pt", "BR")).format(Date()),
        routineWeeklyGoals: Map<String, Int> = emptyMap()
    ): Map<String, RoutineStreakStats> {
        if (routines.isEmpty()) return emptyMap()
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val todayDate = try {
            sdf.parse(todayStr)
        } catch (_: Exception) {
            null
        } ?: return routines.associateWith { RoutineStreakStats() }

        val cal = Calendar.getInstance()
        val dayKeyList = ArrayList<Triple<String, Int, Date>>()
        val globalMinDate = historyIndex.minDateByRoutine.values.minOrNull() ?: todayStr
        val startStr = if (globalMinDate <= todayStr) globalMinDate else todayStr
        val startDate = try {
            sdf.parse(startStr)
        } catch (_: Exception) {
            todayDate
        } ?: todayDate

        cal.time = startDate
        // Guard against malformed very old dates (> 3 years)
        val maxDays = 1095
        var safety = 0
        while (!cal.time.after(todayDate) && safety < maxDays) {
            dayKeyList.add(Triple(sdf.format(cal.time), cal.get(Calendar.DAY_OF_WEEK), cal.time))
            cal.add(Calendar.DAY_OF_YEAR, 1)
            safety++
        }
        if (dayKeyList.isEmpty() || dayKeyList.last().first != todayStr) {
            cal.time = todayDate
            dayKeyList.add(Triple(todayStr, cal.get(Calendar.DAY_OF_WEEK), todayDate))
        }

        val countsMap = historyIndex.countsByDateAndRoutine
        return routines.associateWith { routine ->
            val goal = routineGoals[routine] ?: 1
            val isNegative = routineNegativeStatus[routine] ?: false
            val eligibleDays = normalizeEligibleDays(routineEligibleDays[routine])
            val rawWeekly = routineWeeklyGoals[routine] ?: 7
            val effectiveWeeklyGoal = getEffectiveWeeklyGoal(rawWeekly, eligibleDays)
            val isWeeklyMode = effectiveWeeklyGoal < eligibleDays.size
            val minDate = historyIndex.minDateByRoutine[routine] ?: todayStr

            if (isWeeklyMode) {
                val weekTotals = LinkedHashMap<String, Int>()
                val minDateObj = try { sdf.parse(minDate) } catch (_: Exception) { todayDate } ?: todayDate
                val firstMonday = mondayOfWeek(minDateObj)
                val currentMonday = mondayOfWeek(todayDate)
                val wc = Calendar.getInstance()
                wc.time = firstMonday
                val weekKeys = ArrayList<String>()
                var wSafety = 0
                while (!wc.time.after(currentMonday) && wSafety < 200) {
                    val key = sdf.format(wc.time)
                    weekKeys.add(key)
                    weekTotals[key] = 0
                    wc.add(Calendar.DAY_OF_YEAR, 7)
                    wSafety++
                }

                for ((dateStr, dayOfWeek, dateObj) in dayKeyList) {
                    if (dateStr < minDate) continue
                    val isEligible = dayOfWeek in eligibleDays
                    if (!isEligible && isNegative) continue
                    val count = if (dateStr == todayStr) {
                        routineCounts[routine] ?: 0
                    } else {
                        countsMap["$dateStr|$routine"] ?: 0
                    }
                    if (isRoutineDaySuccessful(count, goal, isNegative)) {
                        val wKey = sdf.format(mondayOfWeek(dateObj))
                        if (wKey in weekTotals) {
                            weekTotals[wKey] = (weekTotals[wKey] ?: 0) + 1
                        }
                    }
                }

                var running = 0
                var best = 0
                for (wKey in weekKeys) {
                    if ((weekTotals[wKey] ?: 0) >= effectiveWeeklyGoal) {
                        running++
                        if (running > best) best = running
                    } else {
                        running = 0
                    }
                }

                val lastIdx = weekKeys.lastIndex
                val lastWeekDone = if (lastIdx >= 0) weekTotals[weekKeys[lastIdx]] ?: 0 else 0
                val startWeekIdx = if (lastIdx >= 0 && lastWeekDone < effectiveWeeklyGoal) lastIdx - 1 else lastIdx
                var current = 0
                for (i in startWeekIdx downTo 0) {
                    if ((weekTotals[weekKeys[i]] ?: 0) >= effectiveWeeklyGoal) {
                        current++
                    } else {
                        break
                    }
                }

                return@associateWith RoutineStreakStats(
                    currentStreak = current,
                    bestStreak = best,
                    isWeeklyStreak = true
                )
            }

            var running = 0
            var best = 0
            for ((dateStr, dayOfWeek, _) in dayKeyList) {
                if (dateStr < minDate || dayOfWeek !in eligibleDays) continue
                val count = if (dateStr == todayStr) {
                    routineCounts[routine] ?: 0
                } else {
                    countsMap["$dateStr|$routine"] ?: 0
                }
                if (isRoutineDaySuccessful(count, goal, isNegative)) {
                    running++
                    if (running > best) best = running
                } else {
                    running = 0
                }
            }

            // Current streak: count backwards from today; for habits not yet met today,
            // gracefully start from yesterday so morning progress doesn't look broken.
            var current = 0
            val todayPair = dayKeyList.last()
            val isTodayEligible = todayPair.second in eligibleDays && todayStr >= minDate
            val todayCount = routineCounts[routine] ?: 0
            val todaySuccess = isRoutineDaySuccessful(todayCount, goal, isNegative)
            val startIndex = if (isTodayEligible && !todaySuccess && !isNegative) {
                dayKeyList.lastIndex - 1
            } else {
                dayKeyList.lastIndex
            }
            for (i in startIndex downTo 0) {
                val (dateStr, dayOfWeek, _) = dayKeyList[i]
                if (dateStr < minDate) break
                if (dayOfWeek !in eligibleDays) continue
                val count = if (dateStr == todayStr) {
                    todayCount
                } else {
                    countsMap["$dateStr|$routine"] ?: 0
                }
                if (isRoutineDaySuccessful(count, goal, isNegative)) {
                    current++
                } else {
                    break
                }
            }

            RoutineStreakStats(currentStreak = current, bestStreak = best, isWeeklyStreak = false)
        }
    }

    fun computeCategoryRankings(
        categories: List<RoutineCategory>,
        routines: List<String>,
        routineCategoryMap: Map<String, String>,
        routineNegativeStatus: Map<String, Boolean>,
        routineRates: Map<String, Float>,
        routineStreaks: Map<String, RoutineStreakStats>
    ): List<CategoryInsightStats> {
        if (categories.isEmpty()) return emptyList()
        val validIds = categories.map { it.id }.toSet()
        val fallbackId = categories.first().id

        val grouped = categories.associate { it.id to mutableListOf<String>() }
        for (routine in routines) {
            val mapped = routineCategoryMap[routine]
            val catId = if (mapped != null && mapped in validIds) mapped else fallbackId
            grouped[catId]?.add(routine)
        }

        return categories.map { cat ->
            val catRoutines = grouped[cat.id].orEmpty()
            val habitsCount = catRoutines.count { !(routineNegativeStatus[it] ?: false) }
            val limitsCount = catRoutines.count { routineNegativeStatus[it] ?: false }
            val rate = if (catRoutines.isEmpty()) 0f else {
                catRoutines.map { routineRates[it] ?: 0f }.average().toFloat()
            }
            val avgStreak = if (catRoutines.isEmpty()) 0f else {
                catRoutines.map { routineStreaks[it]?.currentStreak ?: 0 }.average().toFloat()
            }
            val bestStreak = catRoutines.maxOfOrNull { routineStreaks[it]?.bestStreak ?: 0 } ?: 0

            CategoryInsightStats(
                category = cat,
                habitsCount = habitsCount,
                limitsCount = limitsCount,
                totalRoutines = catRoutines.size,
                completionRate = rate,
                avgCurrentStreak = avgStreak,
                bestStreak = bestStreak
            )
        }.sortedWith(
            compareByDescending<CategoryInsightStats> { it.totalRoutines > 0 }
                .thenByDescending { it.completionRate }
                .thenByDescending { it.avgCurrentStreak }
        )
    }

    fun computeMonthlyHeatmap(
        year: Int,
        month0Based: Int,
        routines: List<String>,
        routineCounts: Map<String, Int>,
        routineGoals: Map<String, Int>,
        routineNegativeStatus: Map<String, Boolean>,
        routineEligibleDays: Map<String, Set<Int>>,
        historyIndex: HistoryIndex,
        commentDatesAndRoutines: Set<String>,
        todayStr: String = SimpleDateFormat("yyyy-MM-dd", Locale("pt", "BR")).format(Date())
    ): List<HeatmapDayStatus> {
        val cal = Calendar.getInstance()
        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.MONTH, month0Based)
        cal.set(Calendar.DAY_OF_MONTH, 1)
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val countsMap = historyIndex.countsByDateAndRoutine

        val result = ArrayList<HeatmapDayStatus>(daysInMonth)
        for (day in 1..daysInMonth) {
            cal.set(Calendar.DAY_OF_MONTH, day)
            val dateStr = String.format(Locale.US, "%04d-%02d-%02d", year, month0Based + 1, day)
            val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
            val isFuture = dateStr > todayStr
            val isToday = dateStr == todayStr

            var met = 0
            var total = 0
            var hasComment = false

            if (!isFuture) {
                for (routine in routines) {
                    val eligibleDays = routineEligibleDays[routine] ?: defaultEligibleDays
                    val minDate = historyIndex.minDateByRoutine[routine] ?: todayStr
                    if ("$dateStr|$routine" in commentDatesAndRoutines) {
                        hasComment = true
                    }
                    if (dayOfWeek in eligibleDays && dateStr >= minDate) {
                        total++
                        val count = if (isToday) {
                            routineCounts[routine] ?: 0
                        } else {
                            countsMap["$dateStr|$routine"] ?: 0
                        }
                        val goal = routineGoals[routine] ?: 1
                        val isNeg = routineNegativeStatus[routine] ?: false
                        if (isRoutineDaySuccessful(count, goal, isNeg)) {
                            met++
                        }
                    }
                }
            }

            val ratio = if (total == 0 || isFuture) -1f else met.toFloat() / total.toFloat()
            result.add(
                HeatmapDayStatus(
                    dateStr = dateStr,
                    dayOfMonth = day,
                    metCount = met,
                    totalCount = total,
                    ratio = ratio,
                    hasComment = hasComment,
                    isToday = isToday,
                    isFuture = isFuture
                )
            )
        }
        return result
    }
}
