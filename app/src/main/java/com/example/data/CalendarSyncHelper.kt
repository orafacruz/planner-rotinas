package com.example.data

import android.accounts.Account
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.UserRecoverableAuthException
import com.google.api.client.googleapis.extensions.android.gms.auth.UserRecoverableAuthIOException
import com.google.api.client.googleapis.json.GoogleJsonResponseException
import com.google.api.client.http.HttpRequestInitializer
import com.google.api.client.http.javanet.NetHttpTransport
import com.google.api.client.json.gson.GsonFactory
import com.google.api.client.util.DateTime
import com.google.api.services.calendar.Calendar
import com.google.api.services.calendar.CalendarScopes
import com.google.api.services.calendar.model.Event
import com.google.api.services.calendar.model.EventDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Date
import java.util.TimeZone

data class CalendarConflict(
    val localTask: Task,
    val calendarEventTitle: String,
    val calendarEventDateMillis: Long,
    val discrepancyDescription: String
)

data class SyncAnalysisResult(
    val isSuccess: Boolean = true,
    val authIntent: Intent? = null,
    val message: String = "",
    val tasksToCreateInCalendar: List<Task> = emptyList(),
    val tasksToUpdateInCalendar: List<Task> = emptyList(),
    val conflicts: List<CalendarConflict> = emptyList(),
    val tasksToDeleteInApp: List<Int> = emptyList() // IDs
)

class CalendarSyncHelper {

    private fun getCalendarService(context: Context, accountName: String): Pair<Calendar, String> {
        val accountObj = Account(accountName, "com.google")
        val scopes = "oauth2:${CalendarScopes.CALENDAR} ${CalendarScopes.CALENDAR_EVENTS}"
        val token = GoogleAuthUtil.getToken(context, accountObj, scopes)
        
        val credential = HttpRequestInitializer { request ->
            request.headers.authorization = "Bearer $token"
        }
        val transport = NetHttpTransport()
        val jsonFactory = GsonFactory.getDefaultInstance()
        val calendar = Calendar.Builder(transport, jsonFactory, credential)
            .setApplicationName("Planner AI Studio")
            .build()
            
        return Pair(calendar, token)
    }

    suspend fun analyzeSync(
        context: Context,
        accountName: String,
        localTasks: List<Task>
    ): SyncAnalysisResult = withContext(Dispatchers.IO) {
        var currentToken: String? = null
        try {
            val (service, token) = getCalendarService(context, accountName)
            currentToken = token
            
            val nowMillis = System.currentTimeMillis()
            val thirtyDaysMillis = 30L * 24 * 60 * 60 * 1000
            val timeMin = DateTime(nowMillis - thirtyDaysMillis)
            val timeMax = DateTime(nowMillis + thirtyDaysMillis)
            
            val eventsResult = service.events().list("primary")
                .setPrivateExtendedProperty(listOf("app=Planner"))
                .setShowDeleted(true)
                .setTimeMin(timeMin)
                .setTimeMax(timeMax)
                .execute()
                
            val items = eventsResult.items ?: emptyList()
            
            val tasksToCreate = mutableListOf<Task>()
            val tasksToUpdate = mutableListOf<Task>()
            val conflicts = mutableListOf<CalendarConflict>()
            val tasksToDeleteInApp = mutableListOf<Int>()
            
            val calendarEventsMap = items.mapNotNull { event ->
                event.extendedProperties?.private?.get("taskId")?.let { it to event }
            }.toMap()
            
            val filteredLocalTasks = localTasks.filter { task ->
                task.dateMillis in (nowMillis - thirtyDaysMillis)..(nowMillis + thirtyDaysMillis)
            }
            
            for (task in filteredLocalTasks) {
                val event = calendarEventsMap[task.id.toString()]
                if (event == null) {
                    tasksToCreate.add(task)
                } else if (event.status == "cancelled") {
                    tasksToDeleteInApp.add(task.id)
                } else {
                    // Compare fields
                    val eventStart = event.start?.dateTime?.value ?: event.start?.date?.value ?: 0L
                    val isAllDayEventInCalendar = event.start?.date != null
                    val eventTitle = event.summary ?: ""
                    
                    val titleDiffers = eventTitle != task.title
                    
                    val dateDiffers = if (task.hasTime) {
                        if (isAllDayEventInCalendar) true else eventStart != task.dateMillis
                    } else {
                        if (!isAllDayEventInCalendar) true else {
                            val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
                            val taskDateStr = sdf.format(java.util.Date(task.dateMillis))
                            val eventDateStr = event.start?.date?.toString() ?: ""
                            // Google's DateTime toString() for date-only sometimes contains extra info, so let's format eventStart just to be safe
                            val parsedEventDateStr = sdf.format(java.util.Date(eventStart))
                            taskDateStr != parsedEventDateStr
                        }
                    }
                    
                    val descDiffers = (event.description ?: "") != (task.description ?: "")
                    
                    if (titleDiffers || dateDiffers || descDiffers) {
                        val diffDesc = buildString {
                            if (titleDiffers) append("Título divergente. ")
                            if (dateDiffers) append("Data divergente. ")
                            if (descDiffers) append("Descrição divergente. ")
                        }
                        conflicts.add(
                            CalendarConflict(
                                localTask = task,
                                calendarEventTitle = eventTitle,
                                calendarEventDateMillis = eventStart,
                                discrepancyDescription = diffDesc.trim()
                            )
                        )
                    }
                }
            }
            
            if (tasksToDeleteInApp.size > 5) {
                // Safeguard against mass deletions
                tasksToDeleteInApp.clear()
            }
            
            SyncAnalysisResult(
                isSuccess = true,
                tasksToCreateInCalendar = tasksToCreate,
                tasksToUpdateInCalendar = tasksToUpdate, // Currently empty as conflicts handle the updates after approval
                conflicts = conflicts,
                tasksToDeleteInApp = tasksToDeleteInApp
            )
        } catch (e: UserRecoverableAuthException) {
            SyncAnalysisResult(isSuccess = false, authIntent = e.intent, message = "Permissão do Google Agenda necessária.")
        } catch (e: UserRecoverableAuthIOException) {
            SyncAnalysisResult(isSuccess = false, authIntent = e.intent, message = "Permissão do Google Agenda necessária.")
        } catch (e: GoogleJsonResponseException) {
            if (currentToken != null && (e.statusCode == 403 || e.statusCode == 401)) {
                try {
                    GoogleAuthUtil.clearToken(context, currentToken)
                } catch (_: Exception) {}
            }
            val detailsMsg = e.details?.message ?: e.message ?: "Acesso negado (403)"
            val userMsg = if (detailsMsg.contains("disabled", ignoreCase = true) || detailsMsg.contains("has not been used", ignoreCase = true)) {
                "A API do Google Calendar não está ativada no projeto Google Cloud. Detalhes: $detailsMsg"
            } else {
                "Permissão negada ao acessar o Google Agenda (Erro 403). O acesso foi reiniciado. Por favor, tente sincronizar novamente e conceda a permissão."
            }
            SyncAnalysisResult(isSuccess = false, message = userMsg)
        } catch (e: Exception) {
            SyncAnalysisResult(isSuccess = false, message = "Erro ao analisar o calendário: ${e.message}")
        }
    }

    suspend fun applySync(
        context: Context,
        accountName: String,
        tasksToCreate: List<Task>,
        tasksToUpdate: List<Task> // Including conflicts where app wins
    ): Boolean = withContext(Dispatchers.IO) {
        var currentToken: String? = null
        try {
            val (service, token) = getCalendarService(context, accountName)
            currentToken = token
            
            val nowMillis = System.currentTimeMillis()
            val thirtyDaysMillis = 30L * 24 * 60 * 60 * 1000
            val timeMin = DateTime(nowMillis - thirtyDaysMillis)
            val timeMax = DateTime(nowMillis + thirtyDaysMillis)
            
            // First fetch the events again to get the proper eventId for updates
            val eventsResult = service.events().list("primary")
                .setPrivateExtendedProperty(listOf("app=Planner"))
                .setTimeMin(timeMin)
                .setTimeMax(timeMax)
                .execute()
            val calendarEventsMap = eventsResult.items?.mapNotNull { event ->
                event.extendedProperties?.private?.get("taskId")?.let { it to event }
            }?.toMap() ?: emptyMap()
            
            for (task in tasksToCreate) {
                val event = buildEventFromTask(task)
                service.events().insert("primary", event).execute()
            }
            
            for (task in tasksToUpdate) {
                val existingEvent = calendarEventsMap[task.id.toString()]
                if (existingEvent != null) {
                    val event = buildEventFromTask(task)
                    service.events().update("primary", existingEvent.id, event).execute()
                } else {
                    // Fallback to create if not found
                    val event = buildEventFromTask(task)
                    service.events().insert("primary", event).execute()
                }
            }
            true
        } catch (e: GoogleJsonResponseException) {
            if (currentToken != null && (e.statusCode == 403 || e.statusCode == 401)) {
                try {
                    GoogleAuthUtil.clearToken(context, currentToken)
                } catch (_: Exception) {}
            }
            e.printStackTrace()
            false
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    private fun buildEventFromTask(task: Task): Event {
        val event = Event()
        event.summary = task.title
        event.description = task.description ?: ""
        
        if (task.hasTime) {
            val startDateTime = DateTime(task.dateMillis)
            val endDateTime = DateTime(task.dateMillis + 3600000) // 1 hour duration default
            event.start = EventDateTime().setDateTime(startDateTime).setTimeZone(TimeZone.getDefault().id)
            event.end = EventDateTime().setDateTime(endDateTime).setTimeZone(TimeZone.getDefault().id)
        } else {
            // All-day event (only date, no time)
            val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
            val dateStr = sdf.format(java.util.Date(task.dateMillis))
            val dateObj = DateTime(dateStr)
            event.start = EventDateTime().setDate(dateObj)
            event.end = EventDateTime().setDate(dateObj)
        }
        
        val extendedProps = Event.ExtendedProperties()
        extendedProps.private = mapOf("app" to "Planner", "taskId" to task.id.toString())
        event.extendedProperties = extendedProps
        
        return event
    }
}

