package com.example.data

import android.content.Context
import android.net.Uri
import java.io.BufferedReader
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.Calendar

data class ImportedRoutine(
    val name: String,
    val count: Int = 0,
    val goal: Int = 1,
    val isNegative: Boolean = false
)

data class ImportResult(
    val tasks: List<Task>,
    val categories: List<String> = emptyList(),
    val routines: List<ImportedRoutine>,
    val historyEntries: List<String>,
    val actionLogs: String = "",
    val message: String
)

object ImportHelper {
    fun parseCsv(context: Context, uri: Uri): ImportResult {
        val tasks = mutableListOf<Task>()
        val importedCategories = mutableListOf<String>()
        val importedRoutines = mutableListOf<ImportedRoutine>()
        val historyEntries = mutableListOf<String>()
        val actionLogsList = mutableListOf<String>()

        try {
            val inputStream = context.contentResolver.openInputStream(uri)
                ?: return ImportResult(emptyList(), emptyList(), emptyList(), emptyList(), "", "Erro: Não foi possível ler o arquivo.")

            val reader = BufferedReader(InputStreamReader(inputStream))

            var line: String?
            var section = "" // "CATEGORIES", "TASKS", "ROUTINES", "HISTORY", "LOGS"
            val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

            var taskCount = 0
            var categoryCount = 0
            var routineCount = 0
            var historyCount = 0
            var logsCount = 0

            while (reader.readLine().also { line = it } != null) {
                val currentLine = line ?: continue
                if (currentLine.contains("=== CATEGORIAS ===")) {
                    section = "CATEGORIES"
                    continue
                }
                if (currentLine.contains("=== TAREFAS ===")) {
                    section = "TASKS"
                    continue
                }
                if (currentLine.contains("=== ROTINAS E HÁBITOS ===")) {
                    section = "ROUTINES"
                    continue
                }
                if (currentLine.contains("=== HISTÓRICO DE ROTINAS ===")) {
                    section = "HISTORY"
                    continue
                }
                if (currentLine.contains("=== LOGS DE AÇÕES ===")) {
                    section = "LOGS"
                    continue
                }

                if (currentLine.isBlank()) continue

                when (section) {
                    "CATEGORIES" -> {
                        try {
                            val catName = currentLine.removeSurrounding("\"").replace("\"\"", "\"").trim()
                            if (catName.isNotBlank() && !catName.equals("Nome", ignoreCase = true)) {
                                importedCategories.add(catName)
                                categoryCount++
                            }
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }
                    "TASKS" -> {
                        try {
                            val parts = currentLine.split(",(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)".toRegex())
                            if (parts.size >= 8) {
                                val id = parts[0].toIntOrNull() ?: continue
                                val title = parts[1].removeSurrounding("\"").replace("\"\"", "\"")
                                val desc = parts[2].removeSurrounding("\"").replace("\"\"", "\"")
                                val dateStr = parts[3]
                                val timeStr = parts[4]
                                val tag = parts[5].removeSurrounding("\"").replace("\"\"", "\"")
                                val completed = parts[6].equals("Sim", ignoreCase = true)
                                val synced = parts[7].equals("Sim", ignoreCase = true)
                                val highPriority = if (parts.size > 8) parts[8].equals("Sim", ignoreCase = true) else false

                                var dateMillis = System.currentTimeMillis()
                                try {
                                    val parsedDate = dateFormat.parse(dateStr)
                                    if (parsedDate != null) {
                                        val calDate = Calendar.getInstance().apply { time = parsedDate }
                                        val calNow = Calendar.getInstance()
                                        calNow.set(Calendar.YEAR, calDate.get(Calendar.YEAR))
                                        calNow.set(Calendar.MONTH, calDate.get(Calendar.MONTH))
                                        calNow.set(Calendar.DAY_OF_MONTH, calDate.get(Calendar.DAY_OF_MONTH))

                                        if (timeStr != "--:--") {
                                            try {
                                                val parsedTime = timeFormat.parse(timeStr)
                                                if (parsedTime != null) {
                                                    val calTime = Calendar.getInstance().apply { time = parsedTime }
                                                    calNow.set(Calendar.HOUR_OF_DAY, calTime.get(Calendar.HOUR_OF_DAY))
                                                    calNow.set(Calendar.MINUTE, calTime.get(Calendar.MINUTE))
                                                    calNow.set(Calendar.SECOND, 0)
                                                    calNow.set(Calendar.MILLISECOND, 0)
                                                }
                                            } catch (e: Exception) {}
                                        } else {
                                            calNow.set(Calendar.HOUR_OF_DAY, 0)
                                            calNow.set(Calendar.MINUTE, 0)
                                            calNow.set(Calendar.SECOND, 0)
                                            calNow.set(Calendar.MILLISECOND, 0)
                                        }
                                        dateMillis = calNow.timeInMillis
                                    }
                                } catch (e: Exception) {}

                                tasks.add(
                                    Task(
                                        id = 0,
                                        title = title,
                                        description = desc,
                                        dateMillis = dateMillis,
                                        hasTime = timeStr != "--:--",
                                        isCompleted = completed,
                                        tag = tag,
                                        isHighPriority = highPriority,
                                        isSynced = synced
                                    )
                                )
                                taskCount++
                            }
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }

                    "ROUTINES" -> {
                        try {
                            val parts = currentLine.split(",(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)".toRegex())
                            if (parts.isNotEmpty()) {
                                val name = parts[0].removeSurrounding("\"").replace("\"\"", "\"")
                                if (name.equals("Nome", ignoreCase = true)) continue

                                val count = parts.getOrNull(1)?.toIntOrNull() ?: 0
                                val goal = parts.getOrNull(2)?.toIntOrNull() ?: 1
                                val typeStr = parts.getOrNull(3)?.removeSurrounding("\"") ?: ""
                                val isNegative = typeStr.equals("Evitar", ignoreCase = true)

                                importedRoutines.add(
                                    ImportedRoutine(
                                        name = name,
                                        count = count,
                                        goal = goal,
                                        isNegative = isNegative
                                    )
                                )
                                routineCount++
                            }
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }

                    "HISTORY" -> {
                        try {
                            val parts = currentLine.split(",(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)".toRegex())
                            if (parts.size >= 3) {
                                val dateStr = parts[0].trim()
                                if (dateStr.equals("Data", ignoreCase = true)) continue
                                val name = parts[1].removeSurrounding("\"").replace("\"\"", "\"")
                                val count = parts[2].toIntOrNull() ?: 0
                                historyEntries.add("$dateStr|$name|$count")
                                historyCount++
                            }
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }
                    
                    "LOGS" -> {
                        actionLogsList.add(currentLine)
                        logsCount++
                    }
                }
            }

            reader.close()
            inputStream.close()

            val totalImported = taskCount + categoryCount + routineCount + historyCount + logsCount
            if (totalImported == 0) {
                return ImportResult(emptyList(), emptyList(), emptyList(), emptyList(), "", "Nenhum dado encontrado no arquivo.")
            }

            val details = mutableListOf<String>()
            if (taskCount > 0) details.add("$taskCount tarefas")
            if (categoryCount > 0) details.add("$categoryCount categorias")
            if (routineCount > 0) details.add("$routineCount rotinas")
            if (historyCount > 0) details.add("$historyCount histórico")
            if (logsCount > 0) details.add("logs de ações recuperados")

            val msg = "Importado com sucesso: " + details.joinToString(", ")
            return ImportResult(tasks, importedCategories, importedRoutines, historyEntries, actionLogsList.joinToString("\n"), msg)

        } catch (e: Exception) {
            e.printStackTrace()
            return ImportResult(emptyList(), emptyList(), emptyList(), emptyList(), "", "Erro ao processar CSV: ${e.message}")
        }
    }
}
