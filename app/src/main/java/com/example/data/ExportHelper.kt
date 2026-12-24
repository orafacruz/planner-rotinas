package com.example.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ExportHelper {

    fun generateCsv(
        tasks: List<Task>,
        categories: List<String> = emptyList(),
        routines: List<String>,
        routineCounts: Map<String, Int>,
        routineGoals: Map<String, Int> = emptyMap(),
        routineNegativeStatus: Map<String, Boolean> = emptyMap(),
        routineHistory: Set<String> = emptySet(),
        actionLogs: String = ""
    ): String {
        val sb = StringBuilder()
        
        // Header info
        val nowFormatted = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("pt", "BR")).format(Date())
        sb.append("# Planejador de Tarefas - Relatório Exportado em $nowFormatted\n\n")

        // Categories section
        if (categories.isNotEmpty()) {
            sb.append("=== CATEGORIAS ===\n")
            sb.append("Nome\n")
            for (cat in categories) {
                val escapedCat = escapeCsv(cat)
                sb.append("\"$escapedCat\"\n")
            }
            sb.append("\n")
        }
        
        // Tasks section
        sb.append("=== TAREFAS ===\n")
        sb.append("ID,Título,Descrição,Data,Hora,Categoria,Concluída,Sincronizado,AltaPrioridade\n")
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
        
        for (task in tasks) {
            val dateStr = dateFormat.format(Date(task.dateMillis))
            val timeStr = if (task.hasTime) timeFormat.format(Date(task.dateMillis)) else "--:--"
            val title = escapeCsv(task.title)
            val desc = escapeCsv(task.description)
            val tag = escapeCsv(task.tag)
            val completed = if (task.isCompleted) "Sim" else "Não"
            val synced = if (task.isSynced) "Sim" else "Não"
            val highPriority = if (task.isHighPriority) "Sim" else "Não"
            sb.append("${task.id},\"$title\",\"$desc\",$dateStr,$timeStr,\"$tag\",$completed,$synced,$highPriority\n")
        }
        
        // Routines section
        sb.append("\n=== ROTINAS E HÁBITOS ===\n")
        sb.append("Nome,Progresso Atual,Meta,Tipo\n")
        for (routine in routines) {
            val count = routineCounts[routine] ?: 0
            val goal = routineGoals[routine] ?: 1
            val isNegative = routineNegativeStatus[routine] ?: false
            val typeStr = if (isNegative) "Evitar" else "Cultivar"
            val escapedRoutine = escapeCsv(routine)
            sb.append("\"$escapedRoutine\",$count,$goal,\"$typeStr\"\n")
        }

        // Routine History section
        sb.append("\n=== HISTÓRICO DE ROTINAS ===\n")
        sb.append("Data,Nome,Contagem\n")
        val sortedHistory = routineHistory.toList().sorted()
        for (entry in sortedHistory) {
            val parts = entry.split("|")
            if (parts.size >= 3) {
                val dateStr = parts[0]
                val routineName = escapeCsv(parts[1])
                val count = parts[2]
                sb.append("$dateStr,\"$routineName\",$count\n")
            }
        }
        
        // Action Logs section
        if (actionLogs.isNotBlank()) {
            sb.append("\n=== LOGS DE AÇÕES ===\n")
            sb.append(actionLogs)
            if (!actionLogs.endsWith("\n")) {
                sb.append("\n")
            }
        }
        
        return sb.toString()
    }

    private fun escapeCsv(value: String): String {
        return value.replace("\"", "\"\"")
    }

    fun saveCsvLocally(context: Context, csvData: String, filename: String = "planejador_export.csv"): String {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val contentValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
                    put(MediaStore.MediaColumns.MIME_TYPE, "text/csv")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
                if (uri != null) {
                    context.contentResolver.openOutputStream(uri)?.use { os ->
                        os.write(csvData.toByteArray(Charsets.UTF_8))
                    }
                    "Salvo com sucesso em Downloads/$filename"
                } else {
                    saveFallbackFile(context, csvData, filename)
                }
            } else {
                val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                if (!downloadsDir.exists()) downloadsDir.mkdirs()
                val file = File(downloadsDir, filename)
                file.writeText(csvData, Charsets.UTF_8)
                "Salvo com sucesso em ${file.absolutePath}"
            }
        } catch (e: Exception) {
            e.printStackTrace()
            saveFallbackFile(context, csvData, filename)
        }
    }

    private fun saveFallbackFile(context: Context, csvData: String, filename: String): String {
        return try {
            val file = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), filename)
            file.writeText(csvData, Charsets.UTF_8)
            "Salvo com sucesso em ${file.name}"
        } catch (e: Exception) {
            e.printStackTrace()
            "Erro ao salvar arquivo localmente."
        }
    }

    fun shareCsv(context: Context, csvData: String, filename: String = "planejador_export.csv") {
        try {
            val cacheDir = File(context.cacheDir, "exports")
            if (!cacheDir.exists()) cacheDir.mkdirs()
            val cacheFile = File(cacheDir, filename)
            cacheFile.writeText(csvData, Charsets.UTF_8)
            
            val contentUri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                cacheFile
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra(Intent.EXTRA_SUBJECT, "Relatório do Planejador de Tarefas")
                putExtra(Intent.EXTRA_TEXT, "Segue em anexo os dados do meu Planejador de Tarefas em formato CSV.")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Compartilhar CSV via"))
        } catch (e: Exception) {
            e.printStackTrace()
            // Fallback text intent
            val textIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, csvData)
                putExtra(Intent.EXTRA_SUBJECT, "Dados do Planejador")
            }
            context.startActivity(Intent.createChooser(textIntent, "Compartilhar Dados via"))
        }
    }
}
