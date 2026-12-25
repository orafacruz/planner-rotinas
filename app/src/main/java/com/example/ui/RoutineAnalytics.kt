package com.example.ui

import com.example.data.RoutineCategory
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class RoutineStreakStats(
    val currentStreak: Int = 0,
    val bestStreak: Int = 0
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

    fun computeRoutineStreaks(
        routines: List<String>,
        routineCounts: Map<String, Int>,
        routineGoals: Map<String, Int>,
        routineNegativeStatus: Map<String, Boolean>,
        routineEligibleDays: Map<String, Set<Int>>,
        historyIndex: HistoryIndex,
        todayStr: String = SimpleDateFormat("yyyy-MM-dd", Locale("pt", "BR")).format(Date())
    ): Map<String, RoutineStreakStats> {
        if (routines.isEmpty()) return emptyMap()
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val todayDate = try {
            sdf.parse(todayStr)
        } catch (_: Exception) {
            null
        } ?: return routines.associateWith { RoutineStreakStats() }

        val cal = Calendar.getInstance()
        val dayKeyList = ArrayList<Pair<String, Int>>()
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
            dayKeyList.add(sdf.format(cal.time) to cal.get(Calendar.DAY_OF_WEEK))
            cal.add(Calendar.DAY_OF_YEAR, 1)
            safety++
        }
        if (dayKeyList.isEmpty() || dayKeyList.last().first != todayStr) {
            cal.time = todayDate
            dayKeyList.add(todayStr to cal.get(Calendar.DAY_OF_WEEK))
        }

        val countsMap = historyIndex.countsByDateAndRoutine
        return routines.associateWith { routine ->
            val goal = routineGoals[routine] ?: 1
            val isNegative = routineNegativeStatus[routine] ?: false
            val eligibleDays = routineEligibleDays[routine] ?: defaultEligibleDays
            val minDate = historyIndex.minDateByRoutine[routine] ?: todayStr

            var running = 0
            var best = 0
            for ((dateStr, dayOfWeek) in dayKeyList) {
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
                val (dateStr, dayOfWeek) = dayKeyList[i]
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

            RoutineStreakStats(currentStreak = current, bestStreak = best)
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
