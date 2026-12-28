package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AriaDao {
    // Connected Google / Gmail Accounts
    @Query("SELECT * FROM connected_google_accounts ORDER BY addedAtMillis ASC")
    fun observeConnectedGoogleAccounts(): Flow<List<ConnectedGoogleAccountEntity>>

    @Query("SELECT * FROM connected_google_accounts ORDER BY addedAtMillis ASC")
    suspend fun getConnectedGoogleAccountsSnapshot(): List<ConnectedGoogleAccountEntity>

    @Query("SELECT * FROM connected_google_accounts WHERE LOWER(email) = LOWER(:email) LIMIT 1")
    suspend fun getConnectedGoogleAccount(email: String): ConnectedGoogleAccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConnectedGoogleAccount(account: ConnectedGoogleAccountEntity)

    @Query("DELETE FROM connected_google_accounts WHERE LOWER(email) = LOWER(:email)")
    suspend fun deleteConnectedGoogleAccount(email: String)

    // Tasks
    @Query("SELECT * FROM tasks ORDER BY isCompleted ASC, dueDateIso ASC, id DESC")
    fun observeTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE isCompleted = 0 ORDER BY dueDateIso ASC, id DESC")
    suspend fun getPendingTasks(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun getTaskById(id: Long): TaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskEntity): Long

    @Update
    suspend fun updateTask(task: TaskEntity)

    @Query("UPDATE tasks SET isCompleted = :completed WHERE id = :id")
    suspend fun setTaskCompleted(id: Long, completed: Boolean)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteTaskById(id: Long)

    // Reminders
    @Query("SELECT * FROM reminders ORDER BY isDismissed ASC, dateIso ASC, time24h ASC, id DESC")
    fun observeReminders(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE id = :id")
    suspend fun getReminderById(id: Long): ReminderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReminder(reminder: ReminderEntity): Long

    @Update
    suspend fun updateReminder(reminder: ReminderEntity)

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun deleteReminderById(id: Long)

    // Calendar Events
    @Query("SELECT * FROM calendar_events ORDER BY dateIso ASC, startTime24h ASC")
    fun observeCalendarEvents(): Flow<List<CalendarEventEntity>>

    @Query("SELECT * FROM calendar_events WHERE dateIso = :dateIso ORDER BY isAllDay DESC, startTime24h ASC")
    suspend fun getEventsForDate(dateIso: String): List<CalendarEventEntity>

    @Query("SELECT * FROM calendar_events WHERE id = :id")
    suspend fun getEventById(id: Long): CalendarEventEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCalendarEvent(event: CalendarEventEntity): Long

    @Update
    suspend fun updateCalendarEvent(event: CalendarEventEntity)

    @Query("DELETE FROM calendar_events WHERE id = :id")
    suspend fun deleteCalendarEventById(id: Long)

    @Query("DELETE FROM calendar_events WHERE googleEventId = :googleEventId")
    suspend fun deleteLocalEventByGoogleId(googleEventId: String)

    // Google Calendar Events Cache
    @Query("SELECT * FROM google_calendar_events ORDER BY dateIso ASC, isAllDay DESC, startTime24h ASC")
    fun observeGoogleCalendarEvents(): Flow<List<GoogleCalendarEventEntity>>

    @Query("SELECT * FROM google_calendar_events WHERE dateIso = :dateIso ORDER BY isAllDay DESC, startTime24h ASC")
    suspend fun getGoogleEventsForDate(dateIso: String): List<GoogleCalendarEventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGoogleCalendarEvents(events: List<GoogleCalendarEventEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoogleCalendarEvent(event: GoogleCalendarEventEntity)

    @Query("DELETE FROM google_calendar_events WHERE googleEventId = :googleEventId")
    suspend fun deleteGoogleCalendarEventById(googleEventId: String)

    @Query("DELETE FROM google_calendar_events")
    suspend fun clearGoogleCalendarEvents()

    @Transaction
    suspend fun replaceAllGoogleCalendarEvents(events: List<GoogleCalendarEventEntity>) {
        clearGoogleCalendarEvents()
        if (events.isNotEmpty()) {
            insertGoogleCalendarEvents(events)
        }
    }

    // Action History
    @Query("SELECT * FROM action_history ORDER BY timestampMillis DESC, id DESC")
    fun observeHistory(): Flow<List<ActionHistoryEntity>>

    @Query("SELECT * FROM action_history WHERE undoKind IS NOT NULL AND undoConsumed = 0 ORDER BY timestampMillis DESC, id DESC LIMIT 1")
    suspend fun getLatestUndoableAction(): ActionHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(entry: ActionHistoryEntity): Long

    @Query("UPDATE action_history SET undoConsumed = 1 WHERE id = :id")
    suspend fun markUndoConsumed(id: Long)

    @Query("DELETE FROM action_history")
    suspend fun clearHistory()

    // Canvas LMS Assignments
    @Query("SELECT * FROM canvas_assignments ORDER BY submitted ASC, COALESCE(dueDateIso, '9999-12-31') ASC, COALESCE(dueTime24h, '23:59') ASC")
    fun observeCanvasAssignments(): Flow<List<CanvasAssignmentEntity>>

    @Query("SELECT * FROM canvas_assignments ORDER BY submitted ASC, COALESCE(dueDateIso, '9999-12-31') ASC, COALESCE(dueTime24h, '23:59') ASC")
    suspend fun getCanvasAssignmentsSnapshot(): List<CanvasAssignmentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCanvasAssignments(items: List<CanvasAssignmentEntity>)

    @Query("DELETE FROM canvas_assignments")
    suspend fun clearCanvasAssignments()

    @Transaction
    suspend fun replaceAllCanvasAssignments(items: List<CanvasAssignmentEntity>) {
        clearCanvasAssignments()
        if (items.isNotEmpty()) {
            insertCanvasAssignments(items)
        }
    }

    // Email Contacts, Sent History & Org Directory Cache
    @Query("SELECT * FROM email_contacts ORDER BY sentCount DESC, lastEmailedMillis DESC, displayName ASC")
    fun observeEmailContacts(): Flow<List<EmailContactEntity>>

    @Query("SELECT * FROM email_contacts ORDER BY sentCount DESC, lastEmailedMillis DESC, displayName ASC")
    suspend fun getAllEmailContacts(): List<EmailContactEntity>

    @Query("SELECT * FROM email_contacts WHERE LOWER(email) = LOWER(:email) LIMIT 1")
    suspend fun getEmailContactByEmail(email: String): EmailContactEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEmailContact(contact: EmailContactEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEmailContacts(contacts: List<EmailContactEntity>)

    @Query("DELETE FROM email_contacts WHERE LOWER(email) = LOWER(:email)")
    suspend fun deleteEmailContact(email: String)

    @Query("DELETE FROM email_contacts")
    suspend fun clearEmailContacts()

    // Account label & last-used
    @Query("UPDATE connected_google_accounts SET label = :label WHERE LOWER(email) = LOWER(:email)")
    suspend fun updateAccountLabel(email: String, label: String)

    @Query("UPDATE connected_google_accounts SET lastUsedAtMillis = :millis WHERE LOWER(email) = LOWER(:email)")
    suspend fun updateAccountLastUsed(email: String, millis: Long)

    // Follow-up Tracker
    @Query("SELECT * FROM follow_ups ORDER BY CASE status WHEN 'PENDING' THEN 0 WHEN 'NOTIFIED' THEN 1 WHEN 'REPLIED' THEN 2 ELSE 3 END, checkAfterMillis ASC")
    fun observeFollowUps(): Flow<List<FollowUpEntity>>

    @Query("SELECT * FROM follow_ups WHERE status = 'PENDING' ORDER BY checkAfterMillis ASC")
    suspend fun getPendingFollowUps(): List<FollowUpEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFollowUp(item: FollowUpEntity): Long

    @Update
    suspend fun updateFollowUp(item: FollowUpEntity)

    @Query("DELETE FROM follow_ups WHERE id = :id")
    suspend fun deleteFollowUpById(id: Long)

    // Custom Routines & Shortcuts
    @Query("SELECT * FROM routines ORDER BY lastRunMillis DESC, name ASC")
    fun observeRoutines(): Flow<List<RoutineEntity>>

    @Query("SELECT * FROM routines ORDER BY lastRunMillis DESC, name ASC")
    suspend fun getAllRoutines(): List<RoutineEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRoutine(routine: RoutineEntity): Long

    @Query("UPDATE routines SET lastRunMillis = :millis WHERE id = :id")
    suspend fun markRoutineRun(id: Long, millis: Long)

    @Query("DELETE FROM routines WHERE id = :id")
    suspend fun deleteRoutineById(id: Long)

    // Conversation Memory & Pinned Notes
    @Query("SELECT * FROM memory_notes ORDER BY isPinned DESC, createdAtMillis DESC")
    fun observeMemoryNotes(): Flow<List<MemoryNoteEntity>>

    @Query("SELECT * FROM memory_notes WHERE isPinned = 1 ORDER BY createdAtMillis DESC")
    suspend fun getPinnedMemoryNotes(): List<MemoryNoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMemoryNote(note: MemoryNoteEntity): Long

    @Query("UPDATE memory_notes SET isPinned = :pinned WHERE id = :id")
    suspend fun setMemoryNotePinned(id: Long, pinned: Boolean)

    @Query("DELETE FROM memory_notes WHERE id = :id")
    suspend fun deleteMemoryNoteById(id: Long)
}
