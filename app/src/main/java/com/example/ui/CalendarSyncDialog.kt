package com.example.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CalendarConflict
import com.example.data.SyncAnalysisResult

@Composable
fun CalendarSyncDialog(
    analysisResult: SyncAnalysisResult,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    val totalChanges = analysisResult.tasksToCreateInCalendar.size + analysisResult.tasksToDeleteInApp.size + analysisResult.conflicts.size
    
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Sincronização com o Calendário") },
        text = {
            if (totalChanges == 0) {
                Text("Tudo está atualizado. Nenhuma mudança necessária.")
            } else {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "O aplicativo identificou discrepâncias. A versão do aplicativo prevalecerá. Confirma a sincronização?",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    if (analysisResult.tasksToCreateInCalendar.isNotEmpty()) {
                        Text("• ${analysisResult.tasksToCreateInCalendar.size} novas tarefas para o Google Calendar", style = MaterialTheme.typography.bodySmall)
                    }
                    if (analysisResult.tasksToDeleteInApp.isNotEmpty()) {
                        Text("• ${analysisResult.tasksToDeleteInApp.size} tarefas foram excluídas no Google Calendar e serão excluídas no app", style = MaterialTheme.typography.bodySmall)
                    }
                    
                    if (analysisResult.conflicts.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Text("Divergências encontradas:", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyColumn(modifier = Modifier.heightIn(max = 200.dp)) {
                            items(analysisResult.conflicts) { conflict ->
                                Card(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                                ) {
                                    Column(modifier = Modifier.padding(8.dp)) {
                                        Text(
                                            text = "App: ${conflict.localTask.title}",
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                        Text(
                                            text = "Calendário: ${conflict.calendarEventTitle}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                        Text(
                                            text = conflict.discrepancyDescription,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f),
                                            modifier = Modifier.padding(top = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (totalChanges > 0) {
                Button(onClick = onConfirm) {
                    Text("Sobrescrever Calendário")
                }
            } else {
                Button(onClick = onCancel) {
                    Text("Fechar")
                }
            }
        },
        dismissButton = {
            if (totalChanges > 0) {
                TextButton(onClick = onCancel) {
                    Text("Cancelar")
                }
            }
        }
    )
}
