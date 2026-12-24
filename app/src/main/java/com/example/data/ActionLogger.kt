package com.example.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ActionLogger {
    private val loggerScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    fun log(context: Context, action: String) {
        val appContext = context.applicationContext
        loggerScope.launch {
            try {
                val file = File(appContext.filesDir, "action_logs.csv")
                val timestamp = System.currentTimeMillis()
                val formattedDate = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale("pt", "BR")).format(Date(timestamp))
                val escapedAction = action.replace("\"", "\"\"")
                val logLine = "$formattedDate,\"$escapedAction\"\n"
                
                if (!file.exists()) {
                    file.writeText("Data/Hora,Ação\n", Charsets.UTF_8)
                }
                
                file.appendText(logLine, Charsets.UTF_8)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
    
    fun getLogs(context: Context): String {
        return try {
            val file = File(context.filesDir, "action_logs.csv")
            if (file.exists()) {
                file.readText(Charsets.UTF_8)
            } else {
                "Nenhum log registrado.\n"
            }
        } catch (e: Exception) {
            "Erro ao ler os logs.\n"
        }
    }
}
