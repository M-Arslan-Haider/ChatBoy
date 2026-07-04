package com.example

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.Bundle
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelProvider
import androidx.room.Room
import com.example.data.ChatBoyDatabase
import com.example.data.ChatBoyRepository
import com.example.data.ChatBoyAction
import com.example.ui.ChatBoyScreen
import com.example.ui.ChatBoyViewModel
import com.example.ui.ChatBoyViewModelFactory
import com.example.ui.theme.MyApplicationTheme
import java.util.Locale

class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {

    private lateinit var database: ChatBoyDatabase
    private lateinit var repository: ChatBoyRepository
    private lateinit var viewModel: ChatBoyViewModel

    private var speechRecognizer: SpeechRecognizer? = null
    private var recognizerIntent: Intent? = null
    private var textToSpeech: TextToSpeech? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // 1. Initialize Room Local Database & Repository
        database = Room.databaseBuilder(
            applicationContext,
            ChatBoyDatabase::class.java,
            "chatboy_database"
        ).fallbackToDestructiveMigration().build()
        repository = ChatBoyRepository(database.chatBoyDao())

        // 2. Initialize ViewModel with custom factory (simple constructor injection)
        val factory = ChatBoyViewModelFactory(repository)
        viewModel = ViewModelProvider(this, factory)[ChatBoyViewModel::class.java]

        // 3. Setup Speech to Text (STT) SpeechRecognizer
        setupSpeechRecognizer()

        // 4. Setup Text to Speech (TTS)
        textToSpeech = TextToSpeech(this, this)

        setContent {
            MyApplicationTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    ChatBoyScreen(
                        viewModel = viewModel,
                        onStartSpeechRecognizer = { startListening() },
                        onStopSpeechRecognizer = { stopListening() }
                    )
                }
            }
        }
    }

    private fun setupSpeechRecognizer() {
        if (SpeechRecognizer.isRecognitionAvailable(this)) {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)
            recognizerIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            }

            speechRecognizer?.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    viewModel.setListening(true)
                }

                override fun onBeginningOfSpeech() {}

                override fun onRmsChanged(rmsdB: Float) {
                    // Convert RMS decibels (typically -2 to 10) to a normalized scale (0.0 to 1.0) for the UI waveform
                    val normalizedVolume = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    viewModel.setMicVolume(normalizedVolume)
                }

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    viewModel.setListening(false)
                }

                override fun onError(error: Int) {
                    viewModel.setListening(false)
                    val errorMsg = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error"
                        SpeechRecognizer.ERROR_CLIENT -> "Client side error"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Permissions missing"
                        SpeechRecognizer.ERROR_NETWORK -> "Network error"
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network timeout"
                        SpeechRecognizer.ERROR_NO_MATCH -> "No speech recognized"
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech service busy"
                        SpeechRecognizer.ERROR_SERVER -> "Server error"
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Speech timeout"
                        else -> "Speech recognizer error"
                    }
                    Toast.makeText(this@MainActivity, errorMsg, Toast.LENGTH_SHORT).show()
                }

                override fun onResults(results: Bundle?) {
                    viewModel.setListening(false)
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    if (!matches.isNullOrEmpty()) {
                        val spokenText = matches[0]
                        dispatchVoiceInput(spokenText)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    if (!matches.isNullOrEmpty()) {
                        val partialText = matches[0]
                        // We could show real-time partial results here if we want, but keeping it simple
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }
    }

    private fun startListening() {
        textToSpeech?.stop() // Stop speaking if speech input starts
        speechRecognizer?.startListening(recognizerIntent)
    }

    private fun stopListening() {
        speechRecognizer?.stopListening()
        viewModel.setListening(false)
    }

    private fun dispatchVoiceInput(text: String) {
        viewModel.sendMessage(
            text = text,
            onActionDispatched = { action -> executeDeviceAction(action) },
            onSpeechRequested = { response -> speakOut(response) }
        )
    }

    // --- Local Device Actions Executor ---
    private fun executeDeviceAction(action: ChatBoyAction) {
        when (action) {
            is ChatBoyAction.Camera -> {
                val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
                safeStartActivity(intent)
            }
            is ChatBoyAction.Gallery -> {
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    type = "image/*"
                }
                safeStartActivity(intent)
            }
            is ChatBoyAction.Calculator -> {
                val intent = Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_APP_CALCULATOR)
                }
                safeStartActivity(intent)
            }
            is ChatBoyAction.Settings -> {
                val intent = Intent(Settings.ACTION_SETTINGS)
                safeStartActivity(intent)
            }
            is ChatBoyAction.Contacts -> {
                val intent = Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI)
                safeStartActivity(intent)
            }
            is ChatBoyAction.Flashlight -> {
                toggleFlashlight(action.turnOn)
            }
            is ChatBoyAction.Map -> {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=${Uri.encode(action.query)}"))
                safeStartActivity(intent)
            }
            is ChatBoyAction.Call -> {
                // ACTION_DIAL is safer and does not require dangerous CALL_PHONE permission confirmation by the user
                val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(action.phoneNumber)}"))
                safeStartActivity(intent)
            }
            is ChatBoyAction.Sms -> {
                val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(action.phoneNumber)}")).apply {
                    putExtra("sms_body", action.message)
                }
                safeStartActivity(intent)
            }
            is ChatBoyAction.Weather -> {
                // Open weather search directly in Web Browser for real weather visualizer!
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=weather+${Uri.encode(action.location)}"))
                safeStartActivity(intent)
            }
            is ChatBoyAction.Note -> {
                Toast.makeText(this, "Saved Note: ${action.title}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun safeStartActivity(intent: Intent) {
        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(this, "Required application could not be launched.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun toggleFlashlight(turnOn: Boolean) {
        val cameraManager = getSystemService(Context.CAMERA_SERVICE) as? CameraManager
        if (cameraManager == null) {
            Toast.makeText(this, "Flashlight service is unavailable.", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val cameraId = cameraManager.cameraIdList.getOrNull(0)
            if (cameraId != null) {
                cameraManager.setTorchMode(cameraId, turnOn)
            } else {
                Toast.makeText(this, "No camera with flash found.", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Toast.makeText(this, "Failed to toggle flashlight: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    // --- Text To Speech Engine (TTS) ---
    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = textToSpeech?.setLanguage(Locale.getDefault())
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                textToSpeech?.setLanguage(Locale.US)
            }
        }
    }

    private fun speakOut(text: String) {
        textToSpeech?.speak(text, TextToSpeech.QUEUE_FLUSH, null, null)
    }

    override fun onDestroy() {
        speechRecognizer?.destroy()
        textToSpeech?.stop()
        textToSpeech?.shutdown()
        super.onDestroy()
    }
}
