package com.example.data

import com.example.BuildConfig
import com.example.data.api.Content
import com.example.data.api.GeminiApiClient
import com.example.data.api.GeminiRequest
import com.example.data.api.Part
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

sealed class ChatBoyAction {
    object Camera : ChatBoyAction()
    object Gallery : ChatBoyAction()
    object Calculator : ChatBoyAction()
    object Settings : ChatBoyAction()
    object Contacts : ChatBoyAction()
    data class Flashlight(val turnOn: Boolean) : ChatBoyAction()
    data class Map(val query: String) : ChatBoyAction()
    data class Call(val phoneNumber: String) : ChatBoyAction()
    data class Sms(val phoneNumber: String, val message: String) : ChatBoyAction()
    data class Weather(val location: String) : ChatBoyAction()
    data class Note(val title: String, val content: String) : ChatBoyAction()
}

class ChatBoyRepository(private val dao: ChatBoyDao) {

    val allMessages: Flow<List<ChatMessage>> = dao.getAllMessages()
    val allNotes: Flow<List<AssistantNote>> = dao.getAllNotes()
    val commandLogs: Flow<List<CommandLog>> = dao.getCommandLogs()

    suspend fun insertMessage(message: ChatMessage) {
        dao.insertMessage(message)
    }

    suspend fun clearChat() {
        dao.clearAllMessages()
    }

    suspend fun insertNote(note: AssistantNote) {
        dao.insertNote(note)
    }

    suspend fun deleteNote(noteId: Long) {
        dao.deleteNote(noteId)
    }

    suspend fun insertCommandLog(command: String, description: String) {
        dao.insertCommandLog(CommandLog(command = command, description = description))
    }

    suspend fun generateGeminiResponse(userPrompt: String): Pair<ChatBoyAction?, String> {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            return Pair(null, "Error: Gemini API Key is missing. Please configure it in the Secrets panel.")
        }

        // Fetch recent conversation history to provide rich context (up to 15 messages)
        val history = dao.getAllMessages().first().takeLast(15)
        val apiContents = mutableListOf<Content>()

        for (msg in history) {
            val rolePart = Part(text = msg.text)
            // Note: Direct REST endpoint does not strict-validate 'role' field unless using specific multi-turn models,
            // but we can prepend the role or construct turns for better model instruction
            val prefix = if (msg.sender == "user") "User: " else "Assistant: "
            apiContents.add(Content(parts = listOf(Part(text = "$prefix${msg.text}"))))
        }

        // Add the current prompt if not already in history context
        if (history.none { it.text == userPrompt }) {
            apiContents.add(Content(parts = listOf(Part(text = "User: $userPrompt"))))
        }

        val systemPrompt = """
            You are ChatBoy, a highly advanced, ultra-responsive AI mobile assistant running on an Android device. Your goal is to help users control their device, execute tasks, write notes, answer questions, translate, summarize, and assist them.

            You have direct access to several device actions. If the user asks you to perform an action, you MUST prepend the exact action tag at the very beginning of your response. Choose ONE relevant action tag if appropriate, and include the friendly user response immediately after the tag.

            List of supported action tags and their formats:
            1. Open Camera: [ACTION_CAMERA]
            2. Open Gallery: [ACTION_GALLERY]
            3. Open Calculator: [ACTION_CALCULATOR]
            4. Open Settings: [ACTION_SETTINGS]
            5. Open Contacts: [ACTION_CONTACTS]
            6. Control Flashlight:
               - [ACTION_FLASHLIGHT:ON] to turn on
               - [ACTION_FLASHLIGHT:OFF] to turn off
            7. Open Maps / Search Location: [ACTION_MAP:<query>] (e.g., [ACTION_MAP:Eiffel Tower Paris])
            8. Make a Phone Call: [ACTION_CALL:<phone_number>] (e.g., [ACTION_CALL:5550199])
            9. Send or Draft SMS: [ACTION_SMS:<phone_number>:<message>] (e.g., [ACTION_SMS:123456:Hello, see you soon])
            10. Open Weather: [ACTION_WEATHER:<location>] (e.g., [ACTION_WEATHER:New York])
            11. Create a Note: [ACTION_NOTE:<title>:<content>] (e.g., [ACTION_NOTE:Buy milk:Need organic whole milk and eggs])

            If no action is requested, respond normally without any tags. Do not make up other action tags. Keep your responses short, conversational, and helpful, as they might be read out loud via text-to-speech.
        """.trimIndent()

        val request = GeminiRequest(
            contents = apiContents,
            systemInstruction = Content(parts = listOf(Part(text = systemPrompt)))
        )

        return try {
            val response = GeminiApiClient.service.generateContent(apiKey, request)
            val responseText = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
                ?: "I couldn't generate a response. Please try again."
            
            parseAction(responseText)
        } catch (e: Exception) {
            Pair(null, "Error contacting Gemini: ${e.message}")
        }
    }

    private fun parseAction(text: String): Pair<ChatBoyAction?, String> {
        val regex = Regex("""^\[ACTION_([A-Z_]+)(?::([^\]]+))?\]\s*(.*)""", RegexOption.DOT_MATCHES_ALL)
        val matchResult = regex.find(text.trim())
        if (matchResult != null) {
            val actionType = matchResult.groupValues[1]
            val actionArg = matchResult.groupValues[2].takeIf { it.isNotEmpty() }
            val cleanText = matchResult.groupValues[3]
            
            val action = when (actionType) {
                "CAMERA" -> ChatBoyAction.Camera
                "GALLERY" -> ChatBoyAction.Gallery
                "CALCULATOR" -> ChatBoyAction.Calculator
                "SETTINGS" -> ChatBoyAction.Settings
                "CONTACTS" -> ChatBoyAction.Contacts
                "FLASHLIGHT" -> {
                    if (actionArg?.uppercase() == "ON") ChatBoyAction.Flashlight(true)
                    else ChatBoyAction.Flashlight(false)
                }
                "MAP" -> ChatBoyAction.Map(actionArg ?: "")
                "CALL" -> ChatBoyAction.Call(actionArg ?: "")
                "SMS" -> {
                    val parts = actionArg?.split(":", limit = 2)
                    val num = parts?.getOrNull(0) ?: ""
                    val msg = parts?.getOrNull(1) ?: ""
                    ChatBoyAction.Sms(num, msg)
                }
                "WEATHER" -> ChatBoyAction.Weather(actionArg ?: "")
                "NOTE" -> {
                    val parts = actionArg?.split(":", limit = 2)
                    val title = parts?.getOrNull(0) ?: "Note"
                    val body = parts?.getOrNull(1) ?: ""
                    ChatBoyAction.Note(title, body)
                }
                else -> null
            }
            return Pair(action, cleanText)
        }
        return Pair(null, text)
    }
}
