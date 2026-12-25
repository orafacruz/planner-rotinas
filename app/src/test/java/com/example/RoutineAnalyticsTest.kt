package com.example

import com.example.data.RoutineCategory
import com.example.ui.RoutineAnalytics
import com.example.ui.RoutineStreakStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class RoutineAnalyticsTest {

    @Test
    fun isRoutineDaySuccessful_respectsHabitsAndAvoidance() {
        // Habits require at least max(1, goal)
        assertFalse(RoutineAnalytics.isRoutineDaySuccessful(count = 0, goal = 0, isNegative = false))
        assertTrue(RoutineAnalytics.isRoutineDaySuccessful(count = 1, goal = 0, isNegative = false))
        assertFalse(RoutineAnalytics.isRoutineDaySuccessful(count = 2, goal = 3, isNegative = false))
        assertTrue(RoutineAnalytics.isRoutineDaySuccessful(count = 3, goal = 3, isNegative = false))

        // Avoidance requires count <= max(0, goal)
        assertTrue(RoutineAnalytics.isRoutineDaySuccessful(count = 0, goal = 0, isNegative = true))
        assertFalse(RoutineAnalytics.isRoutineDaySuccessful(count = 1, goal = 0, isNegative = true))
        assertTrue(RoutineAnalytics.isRoutineDaySuccessful(count = 2, goal = 2, isNegative = true))
        assertFalse(RoutineAnalytics.isRoutineDaySuccessful(count = 3, goal = 2, isNegative = true))
    }

    @Test
    fun computeRoutineStreaks_handlesEligibleDaysMorningToleranceAndAvoidance() {
        // Mon 2026-10-05 through Fri 2026-10-09
        val history = setOf(
            "2026-10-05|Treino|1", // Mon ok
            "2026-10-06|Treino|1", // Tue ok
            "2026-10-07|Treino|1", // Wed ok
            // Thu 2026-10-08 skipped (not eligible for Treino)
            "2026-10-05|Cerveja|0", // Mon ok (limit 1)
            "2026-10-06|Cerveja|2", // Tue exceeded -> breaks streak
            "2026-10-07|Cerveja|1", // Wed ok
            "2026-10-08|Cerveja|0"  // Thu ok
        )
        val index = RoutineAnalytics.computeHistoryIndex(history)
        val eligible = mapOf(
            "Treino" to setOf(Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.FRIDAY),
            "Cerveja" to setOf(1, 2, 3, 4, 5, 6, 7)
        )
        val stats = RoutineAnalytics.computeRoutineStreaks(
            routines = listOf("Treino", "Cerveja"),
            routineCounts = mapOf("Treino" to 0, "Cerveja" to 0), // Friday morning
            routineGoals = mapOf("Treino" to 1, "Cerveja" to 1),
            routineNegativeStatus = mapOf("Treino" to false, "Cerveja" to true),
            routineEligibleDays = eligible,
            historyIndex = index,
            todayStr = "2026-10-09"
        )

        // Treino not yet done on Friday morning keeps Mon-Tue-Wed streak alive (3)
        assertEquals(3, stats["Treino"]?.currentStreak)
        assertEquals(3, stats["Treino"]?.bestStreak)

        // Cerveja broke on Tue, ok on Wed, Thu, Fri = 3
        assertEquals(3, stats["Cerveja"]?.currentStreak)
        assertEquals(3, stats["Cerveja"]?.bestStreak)
    }

    @Test
    fun computeCategoryRankings_ordersByCompletionRateThenStreak() {
        val health = RoutineCategory("health", "Saúde", "mint", "favorite")
        val home = RoutineCategory("home", "Casa", "amber", "home")
        val rankings = RoutineAnalytics.computeCategoryRankings(
            categories = listOf(home, health),
            routines = listOf("Água", "Regar", "Cerveja"),
            routineCategoryMap = mapOf("Água" to "health", "Cerveja" to "health", "Regar" to "home"),
            routineNegativeStatus = mapOf("Água" to false, "Cerveja" to true, "Regar" to false),
            routineRates = mapOf("Água" to 1.0f, "Cerveja" to 0.5f, "Regar" to 0.5f),
            routineStreaks = mapOf(
                "Água" to RoutineStreakStats(currentStreak = 5, bestStreak = 10),
                "Cerveja" to RoutineStreakStats(currentStreak = 1, bestStreak = 4),
                "Regar" to RoutineStreakStats(currentStreak = 2, bestStreak = 3)
            )
        )

        assertEquals("health", rankings.first().category.id)
        assertEquals(1, rankings.first().habitsCount)
        assertEquals(1, rankings.first().limitsCount)
        assertEquals(0.75f, rankings.first().completionRate, 0.001f)
        assertEquals(10, rankings.first().bestStreak)
        assertEquals("home", rankings[1].category.id)
    }

    @Test
    fun computeMonthlyHeatmap_marksRatiosFutureAndComments() {
        val history = setOf(
            "2026-10-01|Água|2", // met
            "2026-10-01|Cerveja|2", // exceeded (limit 0) -> 1/2 = 0.5f
            "2026-10-02|Água|2" // met; Cerveja missing = 0 <= 0 met -> 2/2 = 1.0f
        )
        val index = RoutineAnalytics.computeHistoryIndex(history)
        val days = RoutineAnalytics.computeMonthlyHeatmap(
            year = 2026,
            month0Based = Calendar.OCTOBER,
            routines = listOf("Água", "Cerveja"),
            routineCounts = mapOf("Água" to 0, "Cerveja" to 0),
            routineGoals = mapOf("Água" to 2, "Cerveja" to 0),
            routineNegativeStatus = mapOf("Água" to false, "Cerveja" to true),
            routineEligibleDays = emptyMap(),
            historyIndex = index,
            commentDatesAndRoutines = setOf("2026-10-01|Água"),
            todayStr = "2026-10-03"
        )

        assertEquals(31, days.size)
        val day1 = days[0]
        assertEquals(1, day1.metCount)
        assertEquals(2, day1.totalCount)
        assertEquals(0.5f, day1.ratio, 0.001f)
        assertTrue(day1.hasComment)

        val day2 = days[1]
        assertEquals(2, day2.metCount)
        assertEquals(2, day2.totalCount)
        assertEquals(1.0f, day2.ratio, 0.001f)
        assertFalse(day2.hasComment)

        val day4 = days[3]
        assertTrue(day4.isFuture)
        assertEquals(-1f, day4.ratio, 0.001f)
    }

    @Test
    fun getEffectiveWeeklyGoal_clampsToEligibleDaysCount() {
        assertEquals(2, RoutineAnalytics.getEffectiveWeeklyGoal(weeklyGoal = 7, eligibleDays = setOf(Calendar.TUESDAY, Calendar.THURSDAY)))
        assertEquals(3, RoutineAnalytics.getEffectiveWeeklyGoal(weeklyGoal = 3, eligibleDays = setOf(2, 3, 4, 5, 6)))
        assertEquals(3, RoutineAnalytics.getEffectiveWeeklyGoal(weeklyGoal = 0, eligibleDays = setOf(Calendar.MONDAY, Calendar.WEDNESDAY, Calendar.FRIDAY)))
        assertEquals(5, RoutineAnalytics.getEffectiveWeeklyGoal(weeklyGoal = 5, eligibleDays = emptySet()))
    }

    @Test
    fun computeWeeklyProgress_grantsBonusOffDaysOnlyToHabits() {
        val history = setOf(
            "2026-10-05|Corrida|1", // Mon
            "2026-10-07|Corrida|1", // Wed
            "2026-10-10|Corrida|1", // Sat bonus!
            "2026-10-05|Doce|0"     // Mon limit 0 ok; weekend missing must NOT count as bonus
        )
        val index = RoutineAnalytics.computeHistoryIndex(history)
        val weekdays = setOf(
            Calendar.MONDAY,
            Calendar.TUESDAY,
            Calendar.WEDNESDAY,
            Calendar.THURSDAY,
            Calendar.FRIDAY
        )

        val habit = RoutineAnalytics.computeWeeklyProgress(
            routine = "Corrida",
            dailyGoal = 1,
            weeklyGoal = 3,
            isNegative = false,
            eligibleDays = weekdays,
            todayCount = 0, // Sunday
            historyIndex = index,
            todayStr = "2026-10-11"
        )
        assertEquals(2, habit.eligibleDone)
        assertEquals(1, habit.bonusDays)
        assertEquals(3, habit.daysDone)
        assertEquals(3, habit.weeklyGoal)
        assertEquals(1f, habit.rate, 0.001f)
        assertTrue(habit.isWeeklyStreak)

        val avoid = RoutineAnalytics.computeWeeklyProgress(
            routine = "Doce",
            dailyGoal = 0,
            weeklyGoal = 3,
            isNegative = true,
            eligibleDays = weekdays,
            todayCount = 0,
            historyIndex = index,
            todayStr = "2026-10-11"
        )
        assertEquals(0, avoid.bonusDays)
        assertEquals(5, avoid.eligibleDone)
        assertEquals(5, avoid.daysDone)
    }

    @Test
    fun computeRoutineStreaks_usesWeeklyModeWithGraceWeekForFlexibleRoutines() {
        val history = setOf(
            "2026-09-28|Academia|1", // W1 Mon
            "2026-09-30|Academia|1", // W1 Wed
            "2026-10-02|Academia|1", // W1 Fri (3/3)
            "2026-10-05|Academia|1", // W2 Mon
            "2026-10-07|Academia|1", // W2 Wed
            "2026-10-10|Academia|1"  // W2 Sat bonus (3/3)
        )
        val index = RoutineAnalytics.computeHistoryIndex(history)
        val weekdays = setOf(
            Calendar.MONDAY,
            Calendar.TUESDAY,
            Calendar.WEDNESDAY,
            Calendar.THURSDAY,
            Calendar.FRIDAY
        )
        val stats = RoutineAnalytics.computeRoutineStreaks(
            routines = listOf("Academia"),
            routineCounts = mapOf("Academia" to 0), // W3 Tuesday morning
            routineGoals = mapOf("Academia" to 1),
            routineNegativeStatus = mapOf("Academia" to false),
            routineEligibleDays = mapOf("Academia" to weekdays),
            historyIndex = index,
            todayStr = "2026-10-13",
            routineWeeklyGoals = mapOf("Academia" to 3)
        )["Academia"]!!

        assertTrue(stats.isWeeklyStreak)
        assertEquals(2, stats.currentStreak)
        assertEquals(2, stats.bestStreak)
    }
}
