package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AssistantNote
import com.example.data.ChatMessage
import com.example.data.CommandLog
import com.example.data.ChatBoyAction
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalPermissionsApi::class)
@Composable
fun ChatBoyScreen(
    viewModel: ChatBoyViewModel,
    onStartSpeechRecognizer: () -> Unit,
    onStopSpeechRecognizer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val logs by viewModel.logs.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isGenerating.collectAsStateWithLifecycle()
    val isListening by viewModel.isListening.collectAsStateWithLifecycle()
    val isTtsEnabled by viewModel.isTtsEnabled.collectAsStateWithLifecycle()
    val micVolume by viewModel.micVolume.collectAsStateWithLifecycle()

    var activeTab by remember { mutableStateOf(0) }
    var inputText by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current

    // Dialog for adding notes manually if user wants
    var showAddNoteDialog by remember { mutableStateOf(false) }
    var newNoteTitle by remember { mutableStateOf("") }
    var newNoteBody by remember { mutableStateOf("") }

    // Dynamic gradient background matching "Luxury Dark Cosmic Slate" theme
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0F172A), // Slate 900
                        Color(0xFF1E293B), // Slate 800
                        Color(0xFF0F172A)  // Slate 900
                    )
                )
            )
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                CenterAlignedTopAppBar(
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = Color(0xFF0F172A).copy(alpha = 0.85f),
                        titleContentColor = Color.White,
                        actionIconContentColor = Color.White,
                        navigationIconContentColor = Color.White
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.SmartToy,
                                contentDescription = "ChatBoy robot logo",
                                tint = Color(0xFF818CF8), // Indigo 400
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "ChatBoy",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.5.sp
                                )
                            )
                        }
                    },
                    actions = {
                        // Sound feedback toggler
                        IconButton(
                            onClick = { viewModel.toggleTts() },
                            modifier = Modifier.testTag("tts_toggle")
                        ) {
                            Icon(
                                imageVector = if (isTtsEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                                contentDescription = "Toggle TTS Voice Out",
                                tint = if (isTtsEnabled) Color(0xFF38BDF8) else Color.LightGray
                            )
                        }
                        
                        // Clear Chat Action
                        IconButton(
                            onClick = { viewModel.clearChat() },
                            modifier = Modifier.testTag("clear_chat_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteSweep,
                                contentDescription = "Clear all messages",
                                tint = Color(0xFFF87171) // Red 400
                            )
                        }
                    }
                )
            },
            bottomBar = {
                NavigationBar(
                    containerColor = Color(0xFF0F172A).copy(alpha = 0.9f),
                    tonalElevation = 8.dp
                ) {
                    NavigationBarItem(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        label = { Text("AI Assistant") },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color.White,
                            unselectedIconColor = Color.LightGray,
                            selectedTextColor = Color(0xFF818CF8),
                            unselectedTextColor = Color.LightGray,
                            indicatorColor = Color(0xFF818CF8).copy(alpha = 0.3f)
                        ),
                        icon = {
                            Icon(
                                imageVector = if (activeTab == 0) Icons.Filled.Chat else Icons.Outlined.Chat,
                                contentDescription = "AI chat page tab"
                            )
                        },
                        modifier = Modifier.testTag("nav_tab_chat")
                    )

                    NavigationBarItem(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        label = { Text("Device Hub") },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color.White,
                            unselectedIconColor = Color.LightGray,
                            selectedTextColor = Color(0xFF818CF8),
                            unselectedTextColor = Color.LightGray,
                            indicatorColor = Color(0xFF818CF8).copy(alpha = 0.3f)
                        ),
                        icon = {
                            Icon(
                                imageVector = if (activeTab == 1) Icons.Filled.Dashboard else Icons.Outlined.Dashboard,
                                contentDescription = "Smart controls shortcut tab"
                            )
                        },
                        modifier = Modifier.testTag("nav_tab_shortcuts")
                    )

                    NavigationBarItem(
                        selected = activeTab == 2,
                        onClick = { activeTab = 2 },
                        label = { Text("Memory & Logs") },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color.White,
                            unselectedIconColor = Color.LightGray,
                            selectedTextColor = Color(0xFF818CF8),
                            unselectedTextColor = Color.LightGray,
                            indicatorColor = Color(0xFF818CF8).copy(alpha = 0.3f)
                        ),
                        icon = {
                            Icon(
                                imageVector = if (activeTab == 2) Icons.Filled.History else Icons.Outlined.History,
                                contentDescription = "Notes and audit logs tab"
                            )
                        },
                        modifier = Modifier.testTag("nav_tab_logs")
                    )
                }
            }
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                when (activeTab) {
                    0 -> {
                        // AI Assistant Page (Chat window + Voice interaction)
                        Column(
                            modifier = Modifier.fillMaxSize()
                        ) {
                            // Audio Waveform Visualizer (Top of page)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(100.dp)
                                    .background(Color(0xFF1E293B).copy(alpha = 0.4f)),
                                contentAlignment = Alignment.Center
                            ) {
                                AudioWaveform(
                                    volume = micVolume,
                                    isListening = isListening,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(70.dp)
                                )
                                Text(
                                    text = if (isListening) "Listening to Voice..." else if (isGenerating) "ChatBoy is Thinking..." else "Tap Mic and Speak",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        color = if (isListening) Color(0xFF38BDF8) else Color.LightGray,
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 1.sp
                                    ),
                                    modifier = Modifier.offset(y = 28.dp)
                                )
                            }

                            // Chat Messages List
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            ) {
                                if (messages.isEmpty()) {
                                    EmptyAssistantState()
                                } else {
                                    LazyColumn(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 16.dp),
                                        contentPadding = PaddingValues(vertical = 12.dp),
                                        reverseLayout = false
                                    ) {
                                        items(messages) { msg ->
                                            ChatBubble(message = msg)
                                            Spacer(modifier = Modifier.height(8.dp))
                                        }
                                    }
                                }
                            }

                            // Input Control Deck
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                color = Color(0xFF0F172A).copy(alpha = 0.95f),
                                tonalElevation = 4.dp
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Audio Mic Button (Floating look)
                                    val micScale by animateFloatAsState(
                                        targetValue = if (isListening) 1.25f else 1.0f,
                                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                                    )
                                    val recordAudioPermission = rememberPermissionState(
                                        permission = android.Manifest.permission.RECORD_AUDIO
                                    )

                                    Box(
                                        modifier = Modifier
                                            .size(54.dp)
                                            .shadow(4.dp, CircleShape)
                                            .background(
                                                if (isListening) Color(0xFFEF4444) else Color(0xFF6366F1),
                                                CircleShape
                                            )
                                            .clickable {
                                                if (recordAudioPermission.status.isGranted) {
                                                    if (isListening) {
                                                        onStopSpeechRecognizer()
                                                    } else {
                                                        onStartSpeechRecognizer()
                                                    }
                                                } else {
                                                    recordAudioPermission.launchPermissionRequest()
                                                }
                                            }
                                            .testTag("mic_button")
                                            .wrapContentSize(Alignment.Center)
                                    ) {
                                        Icon(
                                            imageVector = if (isListening) Icons.Default.MicOff else Icons.Default.Mic,
                                            contentDescription = "Trigger Speech Input Voice",
                                            tint = Color.White,
                                            modifier = Modifier
                                                .size(28.dp)
                                                .offset(x = 0.dp)
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(12.dp))

                                    // Text Field Input
                                    TextField(
                                        value = inputText,
                                        onValueChange = { inputText = it },
                                        placeholder = { Text("Ask ChatBoy to do anything...", color = Color.Gray) },
                                        colors = TextFieldDefaults.colors(
                                            focusedContainerColor = Color(0xFF1E293B),
                                            unfocusedContainerColor = Color(0xFF1E293B),
                                            focusedTextColor = Color.White,
                                            unfocusedTextColor = Color.White,
                                            focusedIndicatorColor = Color.Transparent,
                                            unfocusedIndicatorColor = Color.Transparent
                                        ),
                                        shape = RoundedCornerShape(24.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(max = 100.dp)
                                            .testTag("chat_input_text"),
                                        trailingIcon = {
                                            IconButton(
                                                onClick = {
                                                    if (inputText.isNotBlank()) {
                                                        viewModel.sendMessage(
                                                            inputText,
                                                            onActionDispatched = {},
                                                            onSpeechRequested = {}
                                                        )
                                                        inputText = ""
                                                        focusManager.clearFocus()
                                                    }
                                                },
                                                enabled = inputText.isNotBlank(),
                                                modifier = Modifier.testTag("send_message_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Send,
                                                    contentDescription = "Send text prompt to AI",
                                                    tint = if (inputText.isNotBlank()) Color(0xFF38BDF8) else Color.Gray
                                                )
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                    1 -> {
                        // Device Hub (Shortcuts)
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            item {
                                Text(
                                    text = "Device Action Shortcuts",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp
                                    )
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Tap any command to trigger the physical device action instantly. You can also invoke these by speaking naturally with the assistant.",
                                    style = MaterialTheme.typography.bodySmall.copy(color = Color.LightGray)
                                )
                            }

                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        ShortcutCard(
                                            title = "Camera",
                                            icon = Icons.Default.PhotoCamera,
                                            color = Color(0xFFF43F5E), // Rose 500
                                            description = "Launch System Camera",
                                            onClick = {
                                                viewModel.sendMessage("Open the camera", {}, {})
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                        ShortcutCard(
                                            title = "Calculator",
                                            icon = Icons.Default.Calculate,
                                            color = Color(0xFF10B981), // Emerald 500
                                            description = "Open Math Calculator",
                                            onClick = {
                                                viewModel.sendMessage("Open the calculator", {}, {})
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        ShortcutCard(
                                            title = "Maps Search",
                                            icon = Icons.Default.Map,
                                            color = Color(0xFF3B82F6), // Blue 500
                                            description = "Find Places Offline",
                                            onClick = {
                                                viewModel.sendMessage("Open the maps", {}, {})
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                        ShortcutCard(
                                            title = "Flashlight Toggle",
                                            icon = Icons.Default.Highlight,
                                            color = Color(0xFFEAB308), // Yellow 500
                                            description = "Toggle Flash Light",
                                            onClick = {
                                                viewModel.sendMessage("Turn on the flashlight", {}, {})
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        ShortcutCard(
                                            title = "Settings",
                                            icon = Icons.Default.Settings,
                                            color = Color(0xFF8B5CF6), // Purple 500
                                            description = "Configure Android",
                                            onClick = {
                                                viewModel.sendMessage("Open settings", {}, {})
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                        ShortcutCard(
                                            title = "Contacts",
                                            icon = Icons.Default.ContactPhone,
                                            color = Color(0xFFEC4899), // Pink 500
                                            description = "View Local Contacts",
                                            onClick = {
                                                viewModel.sendMessage("Open my contacts", {}, {})
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        ShortcutCard(
                                            title = "Gallery",
                                            icon = Icons.Default.Collections,
                                            color = Color(0xFF14B8A6), // Teal 500
                                            description = "Browse Images",
                                            onClick = {
                                                viewModel.sendMessage("Open the gallery", {}, {})
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                        ShortcutCard(
                                            title = "Phone Dial",
                                            icon = Icons.Default.Phone,
                                            color = Color(0xFF6366F1), // Indigo 500
                                            description = "Place Call",
                                            onClick = {
                                                viewModel.sendMessage("Call 123456789", {}, {})
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    2 -> {
                        // Offline memory (Notes and Action audit history)
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Saved Notes & Reminders",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                    IconButton(
                                        onClick = { showAddNoteDialog = true },
                                        modifier = Modifier.background(Color(0xFF3B82F6).copy(alpha = 0.2f), CircleShape)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = "Create personal memo",
                                            tint = Color(0xFF60A5FA)
                                        )
                                    }
                                }
                            }

                            if (notes.isEmpty()) {
                                item {
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B).copy(alpha = 0.5f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(16.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.NoteAlt,
                                                contentDescription = "No notes",
                                                tint = Color.Gray,
                                                modifier = Modifier.size(36.dp)
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text(
                                                text = "No saved notes or reminders.",
                                                style = MaterialTheme.typography.bodyMedium.copy(color = Color.LightGray)
                                            )
                                            Text(
                                                text = "Ask: 'Save a note: Shopping List: Buy milk'",
                                                style = MaterialTheme.typography.bodySmall.copy(color = Color.Gray),
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            } else {
                                items(notes) { note ->
                                    NoteItemCard(
                                        note = note,
                                        onDelete = { viewModel.deleteNote(note.id) }
                                    )
                                }
                            }

                            item {
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "Local Device Command Log",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }

                            if (logs.isEmpty()) {
                                item {
                                    Text(
                                        text = "No actions executed yet in this session.",
                                        style = MaterialTheme.typography.bodySmall.copy(color = Color.Gray)
                                    )
                                }
                            } else {
                                items(logs) { log ->
                                    LogItemCard(log = log)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Modal dialog to add manual notes
    if (showAddNoteDialog) {
        AlertDialog(
            onDismissRequest = { showAddNoteDialog = false },
            containerColor = Color(0xFF1E293B),
            titleContentColor = Color.White,
            textContentColor = Color.White,
            title = { Text("Add Notes / Reminder", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextField(
                        value = newNoteTitle,
                        onValueChange = { newNoteTitle = it },
                        label = { Text("Title") },
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color(0xFF0F172A),
                            unfocusedContainerColor = Color(0xFF0F172A),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    TextField(
                        value = newNoteBody,
                        onValueChange = { newNoteBody = it },
                        label = { Text("Content / Details") },
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color(0xFF0F172A),
                            unfocusedContainerColor = Color(0xFF0F172A),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newNoteTitle.isNotBlank()) {
                            viewModel.addNote(newNoteTitle, newNoteBody)
                            newNoteTitle = ""
                            newNoteBody = ""
                            showAddNoteDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6366F1))
                ) {
                    Text("Save Note")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddNoteDialog = false }) {
                    Text("Cancel", color = Color.LightGray)
                }
            }
        )
    }
}

@Composable
fun AudioWaveform(
    volume: Float,
    isListening: Boolean,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "waveform")
    val waveOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 2f * Math.PI.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "offset"
    )

    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val centerY = height / 2f
        val maxAmplitude = if (isListening) (centerY * 0.7f) * (0.3f + volume * 0.7f) else 8.dp.toPx()

        val points1 = mutableListOf<Offset>()
        val points2 = mutableListOf<Offset>()

        val step = 4f
        for (x in 0..width.toInt() step step.toInt()) {
            val normalizedX = x.toFloat() / width
            // Double dynamic sine wave curves bound to frame
            val angle1 = normalizedX * 3f * Math.PI.toFloat() + waveOffset
            val y1 = centerY + Math.sin(angle1.toDouble()).toFloat() * maxAmplitude * Math.sin(normalizedX * Math.PI).toFloat()
            points1.add(Offset(x.toFloat(), y1))

            val angle2 = normalizedX * 2.5f * Math.PI.toFloat() - waveOffset
            val y2 = centerY + Math.cos(angle2.toDouble()).toFloat() * (maxAmplitude * 0.6f) * Math.sin(normalizedX * Math.PI).toFloat()
            points2.add(Offset(x.toFloat(), y2))
        }

        // Draw waves smoothly with a glowing neon shader style
        for (i in 0 until points1.size - 1) {
            drawLine(
                color = Color(0xFF6366F1).copy(alpha = 0.8f), // Indigo neon
                start = points1[i],
                end = points1[i + 1],
                strokeWidth = 3.dp.toPx()
            )
        }
        for (i in 0 until points2.size - 1) {
            drawLine(
                color = Color(0xFF38BDF8).copy(alpha = 0.5f), // Sky cyan
                start = points2[i],
                end = points2[i + 1],
                strokeWidth = 2.dp.toPx()
            )
        }
    }
}

@Composable
fun EmptyAssistantState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(90.dp)
                .background(Color(0xFF6366F1).copy(alpha = 0.15f), CircleShape)
                .wrapContentSize(Alignment.Center)
        ) {
            Icon(
                imageVector = Icons.Default.SmartToy,
                contentDescription = "Robot assistant buddy icon",
                tint = Color(0xFF818CF8),
                modifier = Modifier.size(54.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Meet ChatBoy Assistant",
            style = MaterialTheme.typography.titleLarge.copy(
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp
            )
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Your AI companion that automates your Android. Speak naturally or type instructions.",
            style = MaterialTheme.typography.bodyMedium.copy(
                color = Color.LightGray,
                lineHeight = 20.sp
            ),
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(24.dp))
        
        Text(
            text = "Try saying these commands:",
            style = MaterialTheme.typography.labelLarge.copy(color = Color(0xFF38BDF8), fontWeight = FontWeight.Bold)
        )
        Spacer(modifier = Modifier.height(8.dp))
        val tips = listOf(
            "\"Open the camera\"",
            "\"Toggle the flashlight\"",
            "\"Call 911 or any contacts\"",
            "\"Draft SMS to 1234: I am on my way\"",
            "\"What is the weather in Tokyo?\""
        )
        tips.forEach { tip ->
            Text(
                text = tip,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = Color.LightGray.copy(alpha = 0.8f),
                    fontFamily = FontFamily.Monospace
                ),
                modifier = Modifier.padding(vertical = 2.dp)
            )
        }
    }
}

@Composable
fun ChatBubble(message: ChatMessage) {
    val isUser = message.sender == "user"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        if (!isUser) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(Color(0xFF818CF8).copy(alpha = 0.2f), CircleShape)
                    .wrapContentSize(Alignment.Center)
            ) {
                Icon(
                    imageVector = Icons.Default.SmartToy,
                    contentDescription = "ChatBoy robot",
                    tint = Color(0xFF818CF8),
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
        }

        Surface(
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isUser) 16.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 16.dp
            ),
            color = if (isUser) Color(0xFF6366F1) else Color(0xFF1E293B),
            contentColor = Color.White,
            tonalElevation = 2.dp,
            modifier = Modifier
                .widthIn(max = 280.dp)
                .shadow(1.dp, shape = RoundedCornerShape(16.dp))
        ) {
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            )
        }

        if (isUser) {
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(Color(0xFF38BDF8).copy(alpha = 0.2f), CircleShape)
                    .wrapContentSize(Alignment.Center)
            ) {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = "Human User",
                    tint = Color(0xFF38BDF8),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun ShortcutCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .height(115.dp)
            .clickable { onClick() }
            .shadow(4.dp, RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B).copy(alpha = 0.7f)),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(color.copy(alpha = 0.15f), RoundedCornerShape(10.dp))
                        .wrapContentSize(Alignment.Center)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = "$title shortcut button",
                        tint = color,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Icon(
                    imageVector = Icons.Default.ArrowOutward,
                    contentDescription = "Trigger action",
                    tint = Color.Gray.copy(alpha = 0.7f),
                    modifier = Modifier.size(16.dp)
                )
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = Color.LightGray.copy(alpha = 0.7f),
                        fontSize = 11.sp
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun NoteItemCard(
    note: AssistantNote,
    onDelete: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B).copy(alpha = 0.8f)),
        modifier = Modifier
            .fillMaxWidth()
            .shadow(2.dp, RoundedCornerShape(14.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(Color(0xFF3B82F6).copy(alpha = 0.15f), CircleShape)
                    .wrapContentSize(Alignment.Center)
            ) {
                Icon(
                    imageVector = Icons.Default.StickyNote2,
                    contentDescription = "Sticky Memo",
                    tint = Color(0xFF60A5FA),
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = note.title,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = note.content,
                    style = MaterialTheme.typography.bodyMedium.copy(color = Color.LightGray),
                    maxLines = 3
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Delete memo note",
                    tint = Color(0xFFF87171)
                )
            }
        }
    }
}

@Composable
fun LogItemCard(log: CommandLog) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Terminal,
            contentDescription = "Command audit icon",
            tint = Color(0xFF10B981), // Emerald indicator
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "[${log.command}]",
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF10B981)
            )
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = log.description,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = FontFamily.Monospace,
                color = Color.LightGray
            ),
            maxLines = 1
        )
    }
}
