package com.example.data

import android.content.Context
import android.util.Log
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

enum class SyncMode {
    TWO_WAY,
    OVERWRITE_CLOUD,
    OVERWRITE_LOCAL,
    CALENDAR_SYNC
}

data class DriveSyncResult(
    val data: PlannerDataBackup? = null,
    val isSuccess: Boolean,
    val message: String
)

class DriveSyncHelper(private val context: Context) {
    private val gson = Gson()
    private val scope = "oauth2:https://www.googleapis.com/auth/drive.file"

    suspend fun syncData(
        account: GoogleSignInAccount,
        localData: PlannerDataBackup,
        syncMode: SyncMode = SyncMode.TWO_WAY
    ): DriveSyncResult = withContext(Dispatchers.IO) {
        try {
            val accountObj = account.account ?: account.email?.let { android.accounts.Account(it, "com.google") }
            if (accountObj == null) {
                return@withContext DriveSyncResult(
                    isSuccess = false,
                    message = "Não foi possível identificar o e-mail da conta do Google para autenticação."
                )
            }

            val token = try {
                GoogleAuthUtil.getToken(context, accountObj, scope)
            } catch (authEx: Exception) {
                Log.e("DriveSync", "GoogleAuthUtil error", authEx)
                return@withContext DriveSyncResult(
                    isSuccess = false,
                    message = "Erro de Autenticação Google OAuth: Para salvar no Google Drive, o app precisa de registro SHA-1/OAuth no Google Cloud Console. Utilize a opção 'Cópia Local' para exportar se preferir."
                )
            }

            if (token.isNullOrBlank()) {
                return@withContext DriveSyncResult(
                    isSuccess = false,
                    message = "Não foi possível obter a chave de acesso do Google Drive."
                )
            }
            
            // 1. Localizar ou criar pasta 'Planner' no Google Drive
            val folderId = findOrCreatePlannerFolder(token)
            if (folderId == null) {
                return@withContext DriveSyncResult(
                    isSuccess = false,
                    message = "Não foi possível acessar ou criar a pasta 'Planner' no seu Google Drive."
                )
            }
            
            // 2. Procurar planner_backup.json na pasta 'Planner'
            val fileId = findBackupFile(token, folderId)
            
            var cloudData = PlannerDataBackup()
            if (fileId != null) {
                cloudData = downloadBackup(token, fileId)
            }
            
            // 3. Mesclar dados locais e remotos
            val finalDataToSave = when (syncMode) {
                SyncMode.OVERWRITE_CLOUD -> localData
                SyncMode.OVERWRITE_LOCAL -> cloudData
                SyncMode.CALENDAR_SYNC -> localData // Drive Sync ignores CALENDAR_SYNC, just a placeholder to compile
                SyncMode.TWO_WAY -> {
                    val mergedTasks = (localData.tasks + cloudData.tasks)
                        .distinctBy { "${it.title}_${it.dateMillis}" }
                        .map { it.copy(isSynced = true) }
                        
                    val mergedCategories = (localData.categories + cloudData.categories).distinct().filter { it.isNotBlank() }
                    val mergedRoutines = (localData.routines + cloudData.routines).distinct().filter { it.isNotBlank() }
                    val mergedCounts = cloudData.routineCounts + localData.routineCounts
                    val mergedGoals = cloudData.routineGoals + localData.routineGoals
                    val mergedNegativeStatus = cloudData.routineNegativeStatus + localData.routineNegativeStatus
                    val mergedHistory = cloudData.routineHistory + localData.routineHistory
                    val mergedRoutineCategories = (localData.routineCategories + cloudData.routineCategories)
                        .distinctBy { it.id }
                    val mergedRoutineCategoryMap = cloudData.routineCategoryMap + localData.routineCategoryMap
                    
                    val allLogs = (cloudData.actionLogs.split("\n") + localData.actionLogs.split("\n"))
                        .map { it.trim() }
                        .filter { it.isNotBlank() && it != "Data/Hora,Ação" && it != "Nenhum log registrado." }
                        .distinct()
                        .sorted()
                        .joinToString("\n")
                        
                    val finalActionLogs = if (allLogs.isNotBlank()) "Data/Hora,Ação\n$allLogs\n" else ""
                    
                    PlannerDataBackup(
                        tasks = mergedTasks,
                        categories = if (mergedCategories.isEmpty()) listOf("Geral", "Trabalho", "Pessoal", "Compras") else mergedCategories,
                        routines = mergedRoutines,
                        routineCounts = mergedCounts,
                        routineGoals = mergedGoals,
                        routineNegativeStatus = mergedNegativeStatus,
                        routineHistory = mergedHistory,
                        routineCategories = mergedRoutineCategories,
                        routineCategoryMap = mergedRoutineCategoryMap,
                        actionLogs = finalActionLogs,
                        lastUpdatedMillis = System.currentTimeMillis()
                    )
                }
            }
            
            // 4. Enviar dados atualizados para a pasta 'Planner' (only if not OVERWRITE_LOCAL, or if we want to ensure cloud is updated anyway)
            // If OVERWRITE_LOCAL, we don't necessarily need to re-upload to cloud since it's already there, 
            // but we might want to just to ensure it's saved. However, OVERWRITE_LOCAL means cloud -> local.
            val uploadSuccess = if (syncMode == SyncMode.OVERWRITE_LOCAL) {
                true // No need to upload back what we just downloaded
            } else {
                val content = gson.toJson(finalDataToSave)
                if (fileId != null) {
                    updateBackup(token, fileId, content)
                } else {
                    createBackup(token, folderId, content)
                }
            }
            
            if (uploadSuccess) {
                return@withContext DriveSyncResult(
                    data = finalDataToSave,
                    isSuccess = true,
                    message = when (syncMode) {
                        SyncMode.OVERWRITE_CLOUD -> "Backup concluído! Seus dados locais sobrescreveram a nuvem."
                        SyncMode.OVERWRITE_LOCAL -> "Restauração concluída! Os dados da nuvem sobrescreveram os locais."
                        SyncMode.TWO_WAY -> "Sincronização concluída! Dados mesclados com sucesso."
                        SyncMode.CALENDAR_SYNC -> "Calendário sincronizado."
                    }
                )
            } else {
                return@withContext DriveSyncResult(
                    isSuccess = false,
                    message = "Erro ao enviar o arquivo de backup para o Google Drive."
                )
            }
        } catch (e: Exception) {
            Log.e("DriveSync", "Error syncing data to Google Drive", e)
            return@withContext DriveSyncResult(
                isSuccess = false,
                message = "Erro de sincronização: ${e.localizedMessage}"
            )
        }
    }

    private fun findOrCreatePlannerFolder(token: String): String? {
        try {
            val urlStr = "https://www.googleapis.com/drive/v3/files?q=name%3D'Planner'+and+mimeType%3D'application%2Fvnd.google-apps.folder'+and+trashed%3Dfalse&spaces=drive"
            val conn = URL(urlStr).openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.setRequestProperty("Authorization", "Bearer $token")
            
            if (conn.responseCode == 200) {
                val response = InputStreamReader(conn.inputStream).readText()
                val mapType = object : TypeToken<Map<String, Any>>() {}.type
                val result: Map<String, Any> = gson.fromJson(response, mapType)
                val files = result["files"] as? List<Map<String, Any>>
                if (!files.isNullOrEmpty()) {
                    return files[0]["id"] as? String
                }
            }

            // Criar a pasta 'Planner'
            val createConn = URL("https://www.googleapis.com/drive/v3/files").openConnection() as HttpURLConnection
            createConn.requestMethod = "POST"
            createConn.setRequestProperty("Authorization", "Bearer $token")
            createConn.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            createConn.doOutput = true

            val folderMetadata = gson.toJson(mapOf(
                "name" to "Planner",
                "mimeType" to "application/vnd.google-apps.folder"
            ))
            
            val writer = OutputStreamWriter(createConn.outputStream)
            writer.write(folderMetadata)
            writer.flush()

            if (createConn.responseCode == 200 || createConn.responseCode == 201) {
                val response = InputStreamReader(createConn.inputStream).readText()
                val mapType = object : TypeToken<Map<String, Any>>() {}.type
                val result: Map<String, Any> = gson.fromJson(response, mapType)
                return result["id"] as? String
            }
        } catch (e: Exception) {
            Log.e("DriveSync", "Error finding/creating Planner folder", e)
        }
        return null
    }

    private fun findBackupFile(token: String, folderId: String?): String? {
        try {
            val qStr = if (folderId != null) {
                "name%3D'planner_backup.json'+and+'$folderId'+in+parents+and+trashed%3Dfalse"
            } else {
                "name%3D'planner_backup.json'+and+trashed%3Dfalse"
            }
            val url = URL("https://www.googleapis.com/drive/v3/files?q=$qStr&spaces=drive")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.setRequestProperty("Authorization", "Bearer $token")
            
            if (conn.responseCode == 200) {
                val response = InputStreamReader(conn.inputStream).readText()
                val mapType = object : TypeToken<Map<String, Any>>() {}.type
                val result: Map<String, Any> = gson.fromJson(response, mapType)
                val files = result["files"] as? List<Map<String, Any>>
                if (!files.isNullOrEmpty()) {
                    return files[0]["id"] as? String
                }
            }
        } catch (e: Exception) {
            Log.e("DriveSync", "Error finding backup file", e)
        }
        return null
    }

    private fun downloadBackup(token: String, fileId: String): PlannerDataBackup {
        try {
            val url = URL("https://www.googleapis.com/drive/v3/files/$fileId?alt=media")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.setRequestProperty("Authorization", "Bearer $token")
            
            if (conn.responseCode == 200) {
                val response = InputStreamReader(conn.inputStream).readText().trim()
                return if (response.startsWith("[")) {
                    val listType = object : TypeToken<List<Task>>() {}.type
                    val tasks: List<Task> = gson.fromJson(response, listType) ?: emptyList()
                    PlannerDataBackup(tasks = tasks)
                } else {
                    gson.fromJson(response, PlannerDataBackup::class.java) ?: PlannerDataBackup()
                }
            }
        } catch (e: Exception) {
            Log.e("DriveSync", "Error downloading backup", e)
        }
        return PlannerDataBackup()
    }

    private fun createBackup(token: String, folderId: String?, content: String): Boolean {
        try {
            val url = URL("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.setRequestProperty("Authorization", "Bearer $token")
            val boundary = "foo_bar_baz"
            conn.setRequestProperty("Content-Type", "multipart/related; boundary=$boundary")
            conn.doOutput = true
            
            val metadataMap = mutableMapOf<String, Any>("name" to "planner_backup.json")
            if (folderId != null) {
                metadataMap["parents"] = listOf(folderId)
            }
            val metadataJson = gson.toJson(metadataMap)

            val body = "--$boundary\r\n" +
                    "Content-Type: application/json; charset=UTF-8\r\n\r\n" +
                    "$metadataJson\r\n" +
                    "--$boundary\r\n" +
                    "Content-Type: application/json\r\n\r\n" +
                    content + "\r\n" +
                    "--$boundary--"
                    
            val writer = OutputStreamWriter(conn.outputStream)
            writer.write(body)
            writer.flush()
            
            return conn.responseCode == 200 || conn.responseCode == 201
        } catch (e: Exception) {
            Log.e("DriveSync", "Error creating backup file", e)
            return false
        }
    }

    private fun updateBackup(token: String, fileId: String, content: String): Boolean {
        try {
            val url = URL("https://www.googleapis.com/upload/drive/v3/files/$fileId?uploadType=media")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "PATCH"
            conn.setRequestProperty("Authorization", "Bearer $token")
            conn.setRequestProperty("Content-Type", "application/json")
            conn.doOutput = true
            
            val writer = OutputStreamWriter(conn.outputStream)
            writer.write(content)
            writer.flush()
            
            return conn.responseCode == 200 || conn.responseCode == 201
        } catch (e: Exception) {
            Log.e("DriveSync", "Error updating backup file", e)
            return false
        }
    }
}
