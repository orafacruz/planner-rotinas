package com.example.data

import android.content.Context
import android.content.SharedPreferences

class PreferencesManager(val context: Context) {
    val sharedPrefs: SharedPreferences = context.getSharedPreferences("planner_prefs", Context.MODE_PRIVATE)
    private val prefs: SharedPreferences = sharedPrefs

    var isDarkMode: Boolean
        get() = prefs.getBoolean("is_dark_mode", false)
        set(value) = prefs.edit().putBoolean("is_dark_mode", value).apply().let { }

    var categories: List<String>
        get() {
            val str = prefs.getString("categories_ordered", null)
            if (str != null) {
                return if (str.isEmpty()) emptyList() else str.split(";;;")
            }
            val set = prefs.getStringSet("categories", null)
            if (set != null) {
                return set.toList()
            }
            return listOf("Compras", "Geral", "Pessoal", "Trabalho")
        }
        set(value) {
            prefs.edit().putString("categories_ordered", value.joinToString(";;;")).putStringSet("categories", value.toSet()).apply()
        }

    var isSoundEnabled: Boolean
        get() = prefs.getBoolean("sound_enabled", true)
        set(value) = prefs.edit().putBoolean("sound_enabled", value).apply().let { }

    var isNotificationsEnabled: Boolean
        get() = prefs.getBoolean("notifications_enabled", true)
        set(value) = prefs.edit().putBoolean("notifications_enabled", value).apply().let { }

    var reminderTimeframeMinutes: Int
        get() = prefs.getInt("reminder_timeframe_minutes", 30)
        set(value) = prefs.edit().putInt("reminder_timeframe_minutes", value).apply().let { }

    var routineHistory: Set<String>
        get() = prefs.getStringSet("routine_history", emptySet()) ?: emptySet()
        set(value) {
            prefs.edit().putStringSet("routine_history", value).apply()
        }
        
    var routineComments: Map<String, String>
        get() {
            val json = prefs.getString("routine_comments", null)
            if (json == null) return emptyMap()
            return try {
                val type = object : com.google.gson.reflect.TypeToken<Map<String, String>>() {}.type
                com.google.gson.Gson().fromJson(json, type) ?: emptyMap()
            } catch (e: Exception) {
                emptyMap()
            }
        }
        set(value) {
            val json = com.google.gson.Gson().toJson(value)
            prefs.edit().putString("routine_comments", json).apply()
        }

    fun setRoutineComment(dateStr: String, routineName: String, comment: String) {
        val comments = routineComments.toMutableMap()
        val key = "$dateStr|$routineName"
        if (comment.isBlank()) {
            comments.remove(key)
        } else {
            comments[key] = comment
        }
        routineComments = comments
    }

    fun getRoutineComment(dateStr: String, routineName: String): String? {
        val key = "$dateStr|$routineName"
        return routineComments[key]
    }

    var routines: List<String>
        get() {
            val str = prefs.getString("routines_ordered", null)
            if (!str.isNullOrEmpty()) {
                return str.split(";;;")
            }
            if (str != null && str.isEmpty()) {
                return emptyList()
            }
            val set = prefs.getStringSet("routines", null)
            val initialList = if (set != null && set.isNotEmpty()) {
                set.toList()
            } else {
                listOf("Alongar-se", "Cerveja", "Esvaziar a garrafa d'água", "Exercitar-se", "Ir à praia", "Regar o jardim")
            }
            prefs.edit()
                .putString("routines_ordered", initialList.joinToString(";;;"))
                .putStringSet("routines", initialList.toSet())
                .apply()
            return initialList
        }
        set(value) {
            prefs.edit()
                .putString("routines_ordered", value.joinToString(";;;"))
                .putStringSet("routines", value.toSet())
                .apply()
        }

    var routineCountsDate: String
        get() = prefs.getString("routine_counts_date", "") ?: ""
        set(value) {
            prefs.edit().putString("routine_counts_date", value).apply()
        }

    fun getRoutineCount(routine: String): Int {
        return prefs.getInt("routine_count_$routine", 0)
    }

    fun setRoutineCount(routine: String, count: Int) {
        prefs.edit().putInt("routine_count_$routine", count).apply()
    }

    fun getRoutineGoal(routine: String): Int {
        val valInPrefs = prefs.getInt("routine_goal_$routine", -1)
        val isNeg = isRoutineNegative(routine)
        if (valInPrefs != -1) {
            if (!isNeg && valInPrefs < 1) return 1
            return valInPrefs
        }
        return 1
    }

    fun setRoutineGoal(routine: String, goal: Int) {
        prefs.edit().putInt("routine_goal_$routine", goal).apply()
    }

    fun getRoutineWeeklyGoal(routine: String): Int {
        val valInPrefs = prefs.getInt("routine_weekly_goal_$routine", -1)
        if (valInPrefs != -1) {
            return valInPrefs.coerceIn(1, 7)
        }
        return 7
    }

    fun setRoutineWeeklyGoal(routine: String, goal: Int) {
        prefs.edit().putInt("routine_weekly_goal_$routine", goal.coerceIn(1, 7)).apply()
    }

    fun isRoutineNegative(routine: String): Boolean {
        val defaultVal = routine.equals("Cerveja", ignoreCase = true)
        return prefs.getBoolean("routine_negative_$routine", defaultVal)
    }

    fun setRoutineNegative(routine: String, isNegative: Boolean) {
        prefs.edit().putBoolean("routine_negative_$routine", isNegative).apply()
    }

    fun getRoutineEligibleDays(routine: String): Set<Int> {
        val str = prefs.getString("routine_eligible_days_$routine", null)
        if (str.isNullOrEmpty()) {
            return setOf(1, 2, 3, 4, 5, 6, 7)
        }
        return str.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
    }

    fun setRoutineEligibleDays(routine: String, days: Set<Int>) {
        val str = days.sorted().joinToString(",")
        prefs.edit().putString("routine_eligible_days_$routine", str).apply()
    }

    var routineCategories: List<RoutineCategory>
        get() {
            val json = prefs.getString("routine_categories_v1", null)
            val parsed = if (!json.isNullOrBlank()) {
                try {
                    val type = object : com.google.gson.reflect.TypeToken<List<RoutineCategory>>() {}.type
                    com.google.gson.Gson().fromJson<List<RoutineCategory>>(json, type)
                } catch (e: Exception) {
                    null
                }
            } else {
                null
            }
            if (!parsed.isNullOrEmpty()) {
                return parsed
            }
            val defaults = RoutineCategory.defaultCategories()
            val defaultJson = com.google.gson.Gson().toJson(defaults)
            prefs.edit().putString("routine_categories_v1", defaultJson).apply()
            return defaults
        }
        set(value) {
            val toSave = if (value.isEmpty()) RoutineCategory.defaultCategories() else value
            val json = com.google.gson.Gson().toJson(toSave)
            prefs.edit().putString("routine_categories_v1", json).apply()
        }

    var routineCategoryMap: Map<String, String>
        get() {
            val json = prefs.getString("routine_category_map_v1", null) ?: return emptyMap()
            return try {
                val type = object : com.google.gson.reflect.TypeToken<Map<String, String>>() {}.type
                com.google.gson.Gson().fromJson<Map<String, String>>(json, type) ?: emptyMap()
            } catch (e: Exception) {
                emptyMap()
            }
        }
        set(value) {
            val json = com.google.gson.Gson().toJson(value)
            prefs.edit().putString("routine_category_map_v1", json).apply()
        }

    fun getRoutineCategoryId(routine: String): String {
        val cats = routineCategories
        val validIds = cats.map { it.id }.toSet()
        val fallbackId = cats.first().id
        val mapped = routineCategoryMap[routine]
        if (mapped != null && mapped in validIds) {
            return mapped
        }
        val defaultId = RoutineCategory.defaultCategoryForRoutine(routine, fallbackId)
        return if (defaultId in validIds) defaultId else fallbackId
    }

    fun setRoutineCategory(routine: String, categoryId: String) {
        val updated = routineCategoryMap.toMutableMap()
        updated[routine] = categoryId
        routineCategoryMap = updated
    }

    fun removeRoutineCategory(categoryId: String) {
        val current = routineCategories
        if (current.size <= 1) return
        val remaining = current.filterNot { it.id == categoryId }
        if (remaining.isEmpty()) return
        val fallbackId = remaining.first().id
        routineCategories = remaining
        val updatedMap = routineCategoryMap.mapValues { (_, catId) ->
            if (catId == categoryId) fallbackId else catId
        }
        routineCategoryMap = updatedMap
    }

    fun renameRoutine(oldName: String, newName: String) {
        val currentRoutines = routines.toMutableList()
        val index = currentRoutines.indexOf(oldName)
        if (index != -1) {
            currentRoutines[index] = newName
            routines = currentRoutines
        }

        val editor = prefs.edit()
        if (prefs.contains("routine_count_$oldName")) {
            val count = prefs.getInt("routine_count_$oldName", 0)
            editor.putInt("routine_count_$newName", count)
            editor.remove("routine_count_$oldName")
        }
        if (prefs.contains("routine_goal_$oldName")) {
            val goal = prefs.getInt("routine_goal_$oldName", 1)
            editor.putInt("routine_goal_$newName", goal)
            editor.remove("routine_goal_$oldName")
        }
        if (prefs.contains("routine_weekly_goal_$oldName")) {
            val weeklyGoal = prefs.getInt("routine_weekly_goal_$oldName", 7)
            editor.putInt("routine_weekly_goal_$newName", weeklyGoal)
            editor.remove("routine_weekly_goal_$oldName")
        }
        if (prefs.contains("routine_negative_$oldName")) {
            val isNeg = prefs.getBoolean("routine_negative_$oldName", false)
            editor.putBoolean("routine_negative_$newName", isNeg)
            editor.remove("routine_negative_$oldName")
        }
        if (prefs.contains("routine_eligible_days_$oldName")) {
            val daysStr = prefs.getString("routine_eligible_days_$oldName", "1,2,3,4,5,6,7")
            editor.putString("routine_eligible_days_$newName", daysStr)
            editor.remove("routine_eligible_days_$oldName")
        }

        val updatedHistory = routineHistory.map { entry ->
            val parts = entry.split("|")
            if (parts.size >= 3 && parts[1] == oldName) {
                "${parts[0]}|$newName|${parts[2]}"
            } else {
                entry
            }
        }.toSet()
        editor.putStringSet("routine_history", updatedHistory)

        val updatedComments = routineComments.mapKeys { (key, _) ->
            val parts = key.split("|")
            if (parts.size >= 2 && parts[1] == oldName) {
                "${parts[0]}|$newName"
            } else {
                key
            }
        }
        val jsonComments = com.google.gson.Gson().toJson(updatedComments)
        editor.putString("routine_comments", jsonComments)

        val currentCatMap = routineCategoryMap.toMutableMap()
        val mappedCategory = currentCatMap.remove(oldName)
        if (mappedCategory != null) {
            currentCatMap[newName] = mappedCategory
            editor.putString("routine_category_map_v1", com.google.gson.Gson().toJson(currentCatMap))
        }

        editor.apply()
    }

    fun resetRoutineCounts() {
        val editor = prefs.edit()
        routines.forEach {
            editor.remove("routine_count_$it")
        }
        editor.apply()
    }

    var isRoutineDataMigratedToRoom: Boolean
        get() = prefs.getBoolean("routine_data_migrated_to_room_v1", false)
        set(value) {
            prefs.edit().putBoolean("routine_data_migrated_to_room_v1", value).apply()
        }

    fun checkAndResetRoutinesReturningEntries(): List<RoutineHistoryEntity> {
        val todayStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale("pt", "BR")).format(java.util.Date())
        val lastDate = routineCountsDate
        val archived = mutableListOf<RoutineHistoryEntity>()
        if (lastDate.isNotEmpty() && lastDate != todayStr) {
            val history = routineHistory.toMutableSet()
            routines.forEach { r ->
                val count = getRoutineCount(r)
                history.add("$lastDate|$r|$count")
                if (count > 0) {
                    archived.add(RoutineHistoryEntity(dateStr = lastDate, routineName = r, count = count))
                }
            }
            routineHistory = history

            resetRoutineCounts()
            routineCountsDate = todayStr
        } else if (lastDate.isEmpty()) {
            routineCountsDate = todayStr
        }
        return archived
    }

    fun checkAndResetRoutines() {
        checkAndResetRoutinesReturningEntries()
    }

    var routineIdMap: Map<String, String>
        get() {
            val json = prefs.getString("routine_id_map_v1", null) ?: return emptyMap()
            return try {
                val type = object : com.google.gson.reflect.TypeToken<Map<String, String>>() {}.type
                com.google.gson.Gson().fromJson<Map<String, String>>(json, type) ?: emptyMap()
            } catch (_: Exception) {
                emptyMap()
            }
        }
        set(value) {
            val json = com.google.gson.Gson().toJson(value)
            prefs.edit().putString("routine_id_map_v1", json).apply()
        }

    fun getOrCreateRoutineId(routineName: String): String {
        val current = routineIdMap
        val existing = current[routineName]
        if (!existing.isNullOrBlank()) return existing
        val generated = RoutineSyncIds.stableRoutineId(routineName)
        routineIdMap = current + (routineName to generated)
        return generated
    }

    fun bindRoutineId(routineName: String, routineId: String) {
        if (routineName.isBlank() || routineId.isBlank()) return
        val updated = routineIdMap.toMutableMap()
        updated[routineName] = routineId
        routineIdMap = updated
    }

    fun renameRoutineIdMapping(oldName: String, newName: String) {
        val updated = routineIdMap.toMutableMap()
        val existingId = updated.remove(oldName) ?: RoutineSyncIds.stableRoutineId(oldName)
        updated[newName] = existingId
        routineIdMap = updated
    }

    fun removeRoutineIdMapping(routineName: String) {
        val updated = routineIdMap.toMutableMap()
        if (updated.remove(routineName) != null) {
            routineIdMap = updated
        }
    }
}

