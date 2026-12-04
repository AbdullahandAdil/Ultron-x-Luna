
package com.ultone.assistant.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ultone.assistant.data.AIService
import com.ultone.assistant.data.Persona
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

private val ChatGold = Color(0xFFD9AE50)
private val ChatDark = Color(0xFF080B14)
private val ChatCard = Color(0xFF111C2C)

private data class ChatMessage(
    val text: String,
    val isUser: Boolean
)

// SAVE CHAT HISTORY

private fun saveChatHistory(
    context: Context,
    persona: Persona,
    messages: List<ChatMessage>
) {
    try {
        val jsonArray = JSONArray()

        messages.forEach { chatMessage ->
            jsonArray.put(
                JSONObject()
                    .put("text", chatMessage.text)
                    .put("isUser", chatMessage.isUser)
            )
        }

        context.getSharedPreferences(
            "ultone_chat_history",
            Context.MODE_PRIVATE
        ).edit()
            .putString(
                "chat_${persona.name}",
                jsonArray.toString()
            )
            .apply()

    } catch (e: Exception) {
        e.printStackTrace()
    }
}

// LOAD CHAT HISTORY

private fun loadChatHistory(
    context: Context,
    persona: Persona
): List<ChatMessage> {

    return try {
        val savedData = context.getSharedPreferences(
            "ultone_chat_history",
            Context.MODE_PRIVATE
        ).getString("chat_${persona.name}", null)

        if (savedData.isNullOrBlank()) {
            emptyList()
        } else {
            val jsonArray = JSONArray(savedData)
            val result = mutableListOf<ChatMessage>()

            for (i in 0 until jsonArray.length()) {
                val item = jsonArray.getJSONObject(i)

                result.add(
                    ChatMessage(
                        text = item.optString("text", ""),
                        isUser = item.optBoolean("isUser", false)
                    )
                )
            }

            result
        }

    } catch (e: Exception) {
        emptyList()
    }
}

@Composable
fun ChatScreen(
    selectedPersona: Persona,
    userName: String
) {
    val context = LocalContext.current.applicationContext

    val themeColor = when (selectedPersona) {
        Persona.ULTRON -> Color(0xFF24DFFF)
        Persona.LUNA -> Color(0xFFBD65FF)
    }

    var message by remember {
        mutableStateOf("")
    }

    var isSending by remember {
        mutableStateOf(false)
    }

    var selectedImageBytes by remember {
        mutableStateOf<ByteArray?>(null)
    }

    var selectedImageMime by remember {
        mutableStateOf("image/jpeg")
    }

    var selectedImageBitmap by remember {
        mutableStateOf<Bitmap?>(null)
    }

    val messages = remember(context, selectedPersona) {
        mutableStateListOf<ChatMessage>().apply {
            addAll(loadChatHistory(context, selectedPersona))
        }
    }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    // GALLERY

    val galleryLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.PickVisualMedia()
        ) { uri ->

            if (uri != null) {
                try {
                    val mime = context.contentResolver
                        .getType(uri) ?: "image/jpeg"

                    val allowedTypes = setOf(
                        "image/jpeg",
                        "image/png",
                        "image/webp",
                        "image/gif"
                    )

                    if (mime !in allowedTypes) {
                        throw Exception("Unsupported image format")
                    }

                    val bytes = context.contentResolver
                        .openInputStream(uri)
                        ?.use { it.readBytes() }
                        ?: throw Exception("Unable to read image")

                    if (bytes.isEmpty()) {
                        throw Exception("Image is empty")
                    }

                    if (bytes.size > 15 * 1024 * 1024) {
                        throw Exception(
                            "Image must be smaller than 15 MB"
                        )
                    }

                    val bitmap = BitmapFactory.decodeByteArray(
                        bytes, 0, bytes.size
                    ) ?: throw Exception("Invalid image")

                    selectedImageBytes = bytes
                    selectedImageMime = mime
                    selectedImageBitmap = bitmap

                } catch (error: Exception) {
                    Toast.makeText(
                        context,
                        error.message ?: "Image selection failed",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }

    // CAMERA

    val cameraLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.TakePicturePreview()
        ) { bitmap ->

            if (bitmap != null) {
                try {
                    val output = java.io.ByteArrayOutputStream()

                    bitmap.compress(
                        Bitmap.CompressFormat.JPEG,
                        90,
                        output
                    )

                    val bytes = output.toByteArray()

                    selectedImageBytes = bytes
                    selectedImageMime = "image/jpeg"
                    selectedImageBitmap = bitmap

                } catch (error: Exception) {
                    Toast.makeText(
                        context,
                        "Camera image failed",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }

    // VOICE INPUT

    val voiceLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->

            if (result.resultCode == android.app.Activity.RESULT_OK) {

                val spokenText = result.data
                    ?.getStringArrayListExtra(
                        RecognizerIntent.EXTRA_RESULTS
                    )
                    ?.firstOrNull()

                if (!spokenText.isNullOrBlank()) {
                    message = if (message.isBlank()) {
                        spokenText
                    } else {
                        "$message $spokenText"
                    }
                }
            }
        }

    // GREETING

    LaunchedEffect(selectedPersona, userName) {
        if (messages.isEmpty()) {
            messages.add(
                ChatMessage(
                    text = "Hello ${userName.ifBlank { "Boss" }}! I'm ${selectedPersona.name}. How can I help you today?",
                    isUser = false
                )
            )

            saveChatHistory(context, selectedPersona, messages)
        }
    }

    // AUTO SCROLL

    LaunchedEffect(
        messages.size,
        messages.lastOrNull()?.text,
        isSending
    ) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    // SEND MESSAGE WITH PROVIDER-SPECIFIC DISPLAY

    fun sendMessage() {

        val userMessage = message.trim()
        val imageToSend = selectedImageBytes
        val mimeToSend = selectedImageMime

        if (
            (userMessage.isEmpty() && imageToSend == null) ||
            isSending
        ) {
            return
        }

        val displayMessage = buildString {
            if (userMessage.isNotBlank()) {
                append(userMessage)
            }

            if (imageToSend != null) {
                if (isNotEmpty()) append("\n\n")
                append("📷 Image attached")
            }
        }

        messages.add(
            ChatMessage(
                text = displayMessage,
                isUser = true
            )
        )

        val aiMessageIndex = messages.size

        messages.add(
            ChatMessage(
                text = "",
                isUser = false
            )
        )

        saveChatHistory(context, selectedPersona, messages)

        message = ""
        selectedImageBytes = null
        selectedImageBitmap = null
        isSending = true

        scope.launch {

            try {

                val localMode = AIService.isLocalMode(context)

                AIService.streamReply(
                    context = context,
                    message = userMessage,
                    persona = selectedPersona,
                    imageBytes = imageToSend,
                    imageMimeType = mimeToSend
                ).collect { chunk ->

                    if (localMode) {

                        // GEMMA: DISPLAY IMMEDIATELY

                        val currentMessage =
                            messages[aiMessageIndex]

                        messages[aiMessageIndex] =
                            currentMessage.copy(
                                text = currentMessage.text + chunk
                            )

                    } else {

                        // CLOUD: DISPLAY WORD BY WORD

                        val pieces = Regex(
                            "\\S+\\s*|\\s+"
                        ).findAll(chunk).map {
                            it.value
                        }

                        for (piece in pieces) {

                            val currentMessage =
                                messages[aiMessageIndex]

                            messages[aiMessageIndex] =
                                currentMessage.copy(
                                    text = currentMessage.text + piece
                                )

                            delay(35L)
                        }
                    }
                }

                saveChatHistory(
                    context,
                    selectedPersona,
                    messages
                )

            } catch (error: Exception) {

                val errorMessage = error.message
                    ?: "Something went wrong. Please try again."

                val currentMessage =
                    messages[aiMessageIndex]

                val updatedText = if (currentMessage.text.isBlank()) {
                    "Error: $errorMessage"
                } else {
                    currentMessage.text +
                        "\n\n[Connection error: $errorMessage]"
                }

                messages[aiMessageIndex] =
                    currentMessage.copy(text = updatedText)

                saveChatHistory(
                    context,
                    selectedPersona,
                    messages
                )

            } finally {
                isSending = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ChatDark)
    ) {

        // HEADER

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = 20.dp,
                    vertical = 15.dp
                )
        ) {

            Text(
                text = "${selectedPersona.name} CHAT",
                color = ChatGold,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp
            )

            Spacer(modifier = Modifier.height(5.dp))

            Text(
                text = if (isSending)
                    "${selectedPersona.name} is responding..."
                else
                    "Your personal conversation space",
                color = themeColor,
                fontSize = 12.sp
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .height(1.dp)
                .background(Color(0xFF29384A))
        )

        // CHAT AREA

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 15.dp),
            contentPadding = PaddingValues(
                top = 20.dp,
                bottom = 20.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

            items(messages) { chatMessage ->

                AnimatedVisibility(
                    visible = true,
                    enter = fadeIn()
                ) {

                    ChatBubble(
                        text = chatMessage.text,
                        isUser = chatMessage.isUser,
                        themeColor = themeColor,
                        personaName = selectedPersona.name,
                        isStreaming = isSending &&
                            !chatMessage.isUser &&
                            chatMessage === messages.lastOrNull()
                    )
                }
            }
        }

        // IMAGE PREVIEW

        AnimatedVisibility(
            visible = selectedImageBitmap != null
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 5.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(ChatCard)
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {

                selectedImageBitmap?.let { bitmap ->
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "Selected image",
                        modifier = Modifier
                            .size(65.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        "Image attached",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )

                    Text(
                        "Ready to send",
                        color = Color.Gray,
                        fontSize = 11.sp
                    )
                }

                TextButton(
                    onClick = {
                        selectedImageBytes = null
                        selectedImageBitmap = null
                    }
                ) {
                    Text(
                        "Remove",
                        color = Color(0xFFFF6B6B)
                    )
                }
            }
        }

        // ATTACHMENT BUTTONS

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = 18.dp,
                    vertical = 5.dp
                ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            OutlinedButton(
                onClick = {
                    galleryLauncher.launch(
                        PickVisualMediaRequest(
                            ActivityResultContracts.PickVisualMedia.ImageOnly
                        )
                    )
                },
                enabled = !isSending,
                shape = RoundedCornerShape(20.dp),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    themeColor.copy(alpha = 0.5f)
                ),
                contentPadding = PaddingValues(
                    horizontal = 13.dp,
                    vertical = 7.dp
                )
            ) {
                Text("🖼 Gallery", fontSize = 12.sp)
            }

            OutlinedButton(
                onClick = {
                    cameraLauncher.launch(null)
                },
                enabled = !isSending,
                shape = RoundedCornerShape(20.dp),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    themeColor.copy(alpha = 0.5f)
                ),
                contentPadding = PaddingValues(
                    horizontal = 13.dp,
                    vertical = 7.dp
                )
            ) {
                Text("📷 Camera", fontSize = 12.sp)
            }

            OutlinedButton(
                onClick = {
                    try {
                        val intent = Intent(
                            RecognizerIntent.ACTION_RECOGNIZE_SPEECH
                        ).apply {
                            putExtra(
                                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                            )

                            putExtra(
                                RecognizerIntent.EXTRA_LANGUAGE,
                                Locale.getDefault().toLanguageTag()
                            )

                            putExtra(
                                RecognizerIntent.EXTRA_PROMPT,
                                "Speak your message"
                            )
                        }

                        voiceLauncher.launch(intent)

                    } catch (error: Exception) {
                        Toast.makeText(
                            context,
                            "Voice input is not available.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                },
                enabled = !isSending,
                shape = RoundedCornerShape(20.dp),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    themeColor.copy(alpha = 0.5f)
                ),
                contentPadding = PaddingValues(
                    horizontal = 13.dp,
                    vertical = 7.dp
                )
            ) {
                Text("🎙 Voice", fontSize = 12.sp)
            }
        }

        // MESSAGE COMPOSER

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = 14.dp,
                    vertical = 10.dp
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {

            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(25.dp))
                    .background(ChatCard)
                    .border(
                        width = 1.dp,
                        color = themeColor.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(25.dp)
                    )
                    .padding(
                        horizontal = 17.dp,
                        vertical = 15.dp
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {

                BasicTextField(
                    value = message,
                    onValueChange = {
                        message = it
                    },
                    modifier = Modifier.weight(1f),
                    textStyle = TextStyle(
                        color = Color.White,
                        fontSize = 14.sp
                    ),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(
                        themeColor
                    ),
                    maxLines = 4,
                    decorationBox = { innerTextField ->

                        Box {
                            if (message.isEmpty()) {
                                Text(
                                    "Type your message...",
                                    color = Color.Gray,
                                    fontSize = 13.sp
                                )
                            }

                            innerTextField()
                        }
                    }
                )
            }

            Button(
                onClick = {
                    sendMessage()
                },
                enabled = (
                    message.isNotBlank() ||
                    selectedImageBytes != null
                ) && !isSending,
                modifier = Modifier.size(54.dp),
                shape = CircleShape,
                contentPadding = PaddingValues(0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = themeColor,
                    contentColor = Color.Black,
                    disabledContainerColor = themeColor.copy(
                        alpha = 0.35f
                    ),
                    disabledContentColor = Color.Black.copy(
                        alpha = 0.5f
                    )
                )
            ) {
                Text(
                    "➤",
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

// CHAT BUBBLE

@Composable
private fun ChatBubble(
    text: String,
    isUser: Boolean,
    themeColor: Color,
    personaName: String,
    isStreaming: Boolean = false
) {

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) {
            Arrangement.End
        } else {
            Arrangement.Start
        }
    ) {

        Column(
            modifier = Modifier.widthIn(max = 300.dp),
            horizontalAlignment = if (isUser) {
                Alignment.End
            } else {
                Alignment.Start
            }
        ) {

            Text(
                text = if (isUser) "YOU" else personaName,
                color = if (isUser) {
                    Color(0xFFB9C6D6)
                } else {
                    themeColor
                },
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp,
                modifier = Modifier.padding(
                    horizontal = 7.dp,
                    vertical = 5.dp
                )
            )

            Surface(
                color = if (isUser) {
                    themeColor.copy(alpha = 0.13f)
                } else {
                    ChatCard
                },
                shape = RoundedCornerShape(
                    topStart = 18.dp,
                    topEnd = 18.dp,
                    bottomStart = if (isUser) 18.dp else 5.dp,
                    bottomEnd = if (isUser) 5.dp else 18.dp
                ),
                modifier = Modifier.border(
                    width = 1.dp,
                    color = themeColor.copy(
                        alpha = if (isUser) 0.35f else 0.18f
                    ),
                    shape = RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomStart = if (isUser) 18.dp else 5.dp,
                        bottomEnd = if (isUser) 5.dp else 18.dp
                    )
                )
            ) {

                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.Bottom
                ) {

                    Text(
                        text = if (text.isEmpty() && isStreaming) {
                            "..."
                        } else {
                            text
                        },
                        color = Color.White,
                        fontSize = 14.sp,
                        lineHeight = 21.sp,
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    if (isStreaming && text.isNotEmpty()) {
                        Text(
                            text = " ▍",
                            color = themeColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
