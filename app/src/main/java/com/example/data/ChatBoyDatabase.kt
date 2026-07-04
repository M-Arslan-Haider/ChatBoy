package com.example.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "chat_messages")
data class ChatMessage(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    val sender: String, // "user" or "assistant"
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "assistant_notes")
data class AssistantNote(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val content: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "command_logs")
data class CommandLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val command: String,
    val description: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Dao
interface ChatBoyDao {
    @Query("SELECT * FROM chat_messages ORDER BY timestamp ASC")
    fun getAllMessages(): Flow<List<ChatMessage>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessage)

    @Query("DELETE FROM chat_messages")
    suspend fun clearAllMessages()

    @Query("SELECT * FROM assistant_notes ORDER BY timestamp DESC")
    fun getAllNotes(): Flow<List<AssistantNote>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: AssistantNote)

    @Query("DELETE FROM assistant_notes WHERE id = :noteId")
    suspend fun deleteNote(noteId: Long)

    @Query("SELECT * FROM command_logs ORDER BY timestamp DESC LIMIT 50")
    fun getCommandLogs(): Flow<List<CommandLog>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCommandLog(log: CommandLog)
}

@Database(entities = [ChatMessage::class, AssistantNote::class, CommandLog::class], version = 1, exportSchema = false)
abstract class ChatBoyDatabase : RoomDatabase() {
    abstract fun chatBoyDao(): ChatBoyDao
}
