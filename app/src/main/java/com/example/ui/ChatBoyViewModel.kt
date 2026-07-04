package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AssistantNote
import com.example.data.ChatBoyAction
import com.example.data.ChatBoyRepository
import com.example.data.ChatMessage
import com.example.data.CommandLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ChatBoyViewModel(private val repository: ChatBoyRepository) : ViewModel() {

    val messages: StateFlow<List<ChatMessage>> = repository.allMessages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notes: StateFlow<List<AssistantNote>> = repository.allNotes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val logs: StateFlow<List<CommandLog>> = repository.commandLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isTtsEnabled = MutableStateFlow(true)
    val isTtsEnabled: StateFlow<Boolean> = _isTtsEnabled.asStateFlow()

    private val _micVolume = MutableStateFlow(0f)
    val micVolume: StateFlow<Float> = _micVolume.asStateFlow()

    fun setMicVolume(vol: Float) {
        _micVolume.value = vol
    }

    fun setListening(listening: Boolean) {
        _isListening.value = listening
        if (!listening) {
            _micVolume.value = 0f
        }
    }

    fun toggleTts() {
        _isTtsEnabled.value = !_isTtsEnabled.value
    }

    fun deleteNote(id: Long) {
        viewModelScope.launch {
            repository.deleteNote(id)
            repository.insertCommandLog("Delete Note", "Removed saved note/reminder")
        }
    }

    fun addNote(title: String, content: String) {
        viewModelScope.launch {
            repository.insertNote(AssistantNote(title = title, content = content))
            repository.insertCommandLog("Create Note", "Saved note/reminder: $title")
        }
    }

    fun sendMessage(text: String, onActionDispatched: (ChatBoyAction) -> Unit, onSpeechRequested: (String) -> Unit) {
        if (text.isBlank()) return

        viewModelScope.launch {
            // Save User Message
            repository.insertMessage(ChatMessage(text = text, sender = "user"))
            _isGenerating.value = true

            // Generate Gemini Response
            val (action, responseText) = repository.generateGeminiResponse(text)

            // Save Assistant Message
            repository.insertMessage(ChatMessage(text = responseText, sender = "assistant"))
            _isGenerating.value = false

            // Trigger Speech request if TTS is enabled
            if (_isTtsEnabled.value) {
                onSpeechRequested(responseText)
            }

            // Dispatch Action if present
            if (action != null) {
                // Log Command
                val actionName = when (action) {
                    is ChatBoyAction.Camera -> "Open Camera"
                    is ChatBoyAction.Gallery -> "Open Gallery"
                    is ChatBoyAction.Calculator -> "Open Calculator"
                    is ChatBoyAction.Settings -> "Open Settings"
                    is ChatBoyAction.Contacts -> "Open Contacts"
                    is ChatBoyAction.Flashlight -> "Flashlight ${if (action.turnOn) "ON" else "OFF"}"
                    is ChatBoyAction.Map -> "Open Map"
                    is ChatBoyAction.Call -> "Phone Call"
                    is ChatBoyAction.Sms -> "Send SMS"
                    is ChatBoyAction.Weather -> "Weather Check"
                    is ChatBoyAction.Note -> "Create Note"
                }
                
                val actionDesc = when (action) {
                    is ChatBoyAction.Map -> "Searched for ${action.query}"
                    is ChatBoyAction.Call -> "Dials number ${action.phoneNumber}"
                    is ChatBoyAction.Sms -> "To ${action.phoneNumber}: ${action.message}"
                    is ChatBoyAction.Weather -> "Weather search for ${action.location}"
                    is ChatBoyAction.Note -> "Saved note: ${action.title}"
                    else -> "Executed successfully"
                }

                repository.insertCommandLog(actionName, actionDesc)
                
                // If the action is a local Note, save it automatically
                if (action is ChatBoyAction.Note) {
                    repository.insertNote(AssistantNote(title = action.title, content = action.content))
                }

                onActionDispatched(action)
            }
        }
    }

    fun clearChat() {
        viewModelScope.launch {
            repository.clearChat()
            repository.insertCommandLog("Clear Chat", "Cleared all conversations history")
        }
    }
}
