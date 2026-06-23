package com.example

import android.annotation.SuppressLint
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {

    // Global Interactive State variables populated via Javascript Bridge
    private val usernameState = mutableStateOf("Raja Awan")
    private val cityNameState = mutableStateOf("Suryalaya")
    private val levelState = mutableIntStateOf(1)
    private val goldState = mutableIntStateOf(250)
    private val energyState = mutableIntStateOf(150)
    private val activeQuestState = mutableStateOf("Bangun 1 Rumah Warga di dekat Balai Desa.")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Strictly force Landscape orientation at Device runtime
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        enableEdgeToEdge()

        setContent {
            MyApplicationTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFF02020A))
                    ) {
                        // 1. Interactive Core Game Engine WebView View Frame
                        GameWebViewFrame(
                            modifier = Modifier.fillMaxSize(),
                            onStartGame = { username, city ->
                                usernameState.value = username
                                cityNameState.value = city
                            },
                            onUpdateResources = { level, gold, energy, quest ->
                                levelState.value = level
                                goldState.value = gold
                                energyState.value = energy
                                activeQuestState.value = quest
                            }
                        )

                        // 2. Cosmic Futuristic AI Mayor Advisor Panel Overlay UI
                        AIAdvisorCompanionOverlay(
                            username = usernameState.value,
                            cityName = cityNameState.value,
                            level = levelState.value,
                            gold = goldState.value,
                            energy = energyState.value,
                            activeQuest = activeQuestState.value
                        )
                    }
                }
            }
        }
    }

    // JS Bridge class mapping internal web methods to Native container state listeners
    inner class WebAppBridge(
        private val onStartGame: (String, String) -> Unit,
        private val onUpdateResources: (Int, Int, Int, String) -> Unit
    ) {
        @JavascriptInterface
        fun startGame(username: String, cityName: String) {
            runOnUiThread {
                onStartGame(username, cityName)
            }
        }

        @JavascriptInterface
        fun updateResources(level: Int, gold: Int, energy: Int, currentQuest: String) {
            runOnUiThread {
                onUpdateResources(level, gold, energy, currentQuest)
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    @Composable
    private fun GameWebViewFrame(
        modifier: Modifier = Modifier,
        onStartGame: (String, String) -> Unit,
        onUpdateResources: (Int, Int, Int, String) -> Unit
    ) {
        val context = LocalContext.current
        AndroidView(
            modifier = modifier,
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        databaseEnabled = true
                        allowFileAccess = true
                        loadWithOverviewMode = true
                        useWideViewPort = true
                        mediaPlaybackRequiresUserGesture = false
                    }
                    webChromeClient = WebChromeClient()
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                        }
                    }

                    // Register custom JS bridge interface for event hooks
                    addJavascriptInterface(WebAppBridge(onStartGame, onUpdateResources), "AndroidBridge")
                    
                    // Base template is compiled locally under assets root
                    loadUrl("file:///android_asset/game/index.html")
                }
            }
        )
    }
}

// Data holder representing chat conversations
data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val messageText: String,
    val timeFormatted: String
)

@Composable
fun AIAdvisorCompanionOverlay(
    username: String,
    cityName: String,
    level: Int,
    gold: Int,
    energy: Int,
    activeQuest: String
) {
    var expandedChat by remember { mutableStateOf(false) }
    var chatInput by remember { mutableStateOf("") }
    val chatMessages = remember { mutableStateListOf<ChatMessage>() }
    var isAILoading by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()

    // Retrieve API keys from secrets plugin
    val apiKey = BuildConfig.GEMINI_API_KEY

    // Prepopulate starting guidance message
    LaunchedEffect(username, cityName) {
        if (chatMessages.isEmpty()) {
            val formatter = SimpleDateFormat("HH:mm", Locale.getDefault())
            chatMessages.add(
                ChatMessage(
                    isUser = false,
                    messageText = "Salam hormat, Wali Kota Agung $username! 🏙️\n\nSaya Metrobot-AI, asisten hologram taktis bertenaga kognitif Gemini 3.1 Pro. Saya siap membimbing kemajuan kota awan '$cityName' menuju kejayaan metropolit! Silakan tanyakan taktik tata kota, strategi efisiensi konstruksi, atau tips mengumpulkan koin emas melimpah.",
                    timeFormatted = formatter.format(Date())
                )
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        contentAlignment = Alignment.BottomEnd
    ) {
        // Floating action icon styled as glassmorphic orbital robot assistant
        AnimatedVisibility(
            visible = !expandedChat,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color(0xFF00F3FF), Color(0xFF9D00FF))
                        )
                    )
                    .clickable { expandedChat = true }
                    .border(1.5.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                    .padding(3.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(Color(0xFF0A0F1E)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Build,
                        contentDescription = "Hubungi Penasihat AI",
                        tint = Color(0xFF00F3FF),
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }

        // Side dialog frame overlay drawing panel
        AnimatedVisibility(
            visible = expandedChat,
            enter = slideInHorizontally { it } + fadeIn(),
            exit = slideOutHorizontally { it } + fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .width(360.dp)
                    .fillMaxHeight()
                    .padding(top = 12.dp, bottom = 12.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xE60A0F2B)) // Dark glass panel color
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFF00F3FF), Color(0xFFFF007F))
                        ),
                        shape = RoundedCornerShape(16.dp)
                    )
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    
                    // Hologram Chat Header Area
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF00F3FF).copy(alpha = 0.08f))
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "🤖 METROBOT-AI ADVISOR",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF00F3FF),
                                letterSpacing = 1.5.sp
                            )
                            Text(
                                text = "Wawasan Taktis Kota Melayang",
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = 0.6f)
                            )
                        }

                        IconButton(
                            onClick = { expandedChat = false },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Tutup",
                                tint = Color.White.copy(alpha = 0.8f)
                            )
                        }
                    }

                    // Dashboard City State info panel
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.White.copy(alpha = 0.02f))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Lvl $level | 🪙 $gold | ⚡ $energy",
                            fontSize = 11.sp,
                            color = Color(0xFF00ff7f),
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Kota: $cityName",
                            fontSize = 11.sp,
                            color = Color.White.copy(alpha = 0.5f)
                        )
                    }

                    // Chat messages scroll column
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(chatMessages) { msg ->
                            ChatBubbleItem(message = msg)
                        }

                        if (isAILoading) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        color = Color(0xFF00F3FF),
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Preset Quick Advisory Queries
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val presetText1 = if (Locale.getDefault().language == "en") "Optimal Build Guides" else "Tips Cepat Kaya"
                        val presetText2 = if (Locale.getDefault().language == "en") "Level Up Strategy" else "Saran Tata Kota"

                        val query1 = if (Locale.getDefault().language == "en") {
                            "How do I generate more gold coins and energy efficiently?"
                        } else {
                            "Bagaimana cara menghasilkan koin emas dan energi dalam jumlah melimpah secara efisien?"
                        }

                        val query2 = if (Locale.getDefault().language == "en") {
                            "Give me architectural placement ideas based on my current level."
                        } else {
                            "Beri saya saran penataan dan pembangunan arsitektur terbaik berdasarkan level kota saya saat ini."
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF9D00FF).copy(alpha = 0.15f))
                                .border(0.5.dp, Color(0xFF9D00FF).copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                .clickable(enabled = !isAILoading) {
                                    chatInput = query1
                                }
                                .padding(8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = presetText1,
                                fontSize = 10.sp,
                                color = Color.White,
                                textAlign = TextAlign.Center,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF00F3FF).copy(alpha = 0.15f))
                                .border(0.5.dp, Color(0xFF00F3FF).copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                .clickable(enabled = !isAILoading) {
                                    chatInput = query2
                                }
                                .padding(8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = presetText2,
                                fontSize = 10.sp,
                                color = Color.White,
                                textAlign = TextAlign.Center,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Bottom Interface inputs
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = chatInput,
                            onValueChange = { chatInput = it },
                            placeholder = { Text("Tanyakan taktik penataan awan...", fontSize = 12.sp, color = Color.White.copy(alpha = 0.4f)) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Color(0xFF050510),
                                unfocusedContainerColor = Color(0xFF050510),
                                focusedBorderColor = Color(0xFF00F3FF),
                                unfocusedBorderColor = Color.White.copy(alpha = 0.12f),
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            textStyle = LocalTextStyle.current.copy(fontSize = 12.sp),
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            shape = RoundedCornerShape(12.dp)
                        )

                        IconButton(
                            onClick = {
                                if (chatInput.isNotBlank() && !isAILoading) {
                                    val userText = chatInput.trim()
                                    chatInput = ""
                                    val formatter = SimpleDateFormat("HH:mm", Locale.getDefault())
                                    chatMessages.add(
                                        ChatMessage(
                                            isUser = true,
                                            messageText = userText,
                                            timeFormatted = formatter.format(Date())
                                        )
                                    )

                                    // Build highly complex systemic prompt context inject
                                    val contextPrompt = """
                                        Anda adalah asisten virtual taktis holografis bernama Metrobot-AI yang mendampingi Wali Kota Agung bernama '$username' dalam mengelola kota melayang di surga awan bernama '$cityName'.
                                        
                                        PARAMETER KOTA SAAT INI:
                                        - Nama Pimpinan Kota: $username
                                        - Nama Kota: $cityName
                                        - Level Kota: $level (Fase Pembangunan: ${if(level <= 5) "Fase Desa Awan" else if (level <= 15) "Fase Kota Melayang" else "Fase Metropolis"})
                                        - Kekayaan Koin Emas: $gold
                                        - Kapasitas Energi: $energy
                                        - Misi Aktif Pimpinan: "$activeQuest"
                                        - Developer game ini: "iboydev"
                                        
                                        ATURAN KOMUNIKASI:
                                        1. Bersikaplah sopan, antusias, cerdas, futuristik, dan mendalam.
                                        2. Gunakan bahasa Indonesia secara dominan, kecuali jika user bertanya memakai bahasa Inggris.
                                        3. Sebutkan parameter data kota pimpinan di atas dalam analisis taktik Anda agar terasa hidup dan responsif terhadap permainan nyatanya saat ini!
                                        4. Berikan taktik efisien yang taktis agar pimpinan termotivasi memajukan ekonominya.
                                    """.trimIndent()

                                    isAILoading = true
                                    coroutineScope.launch {
                                        if (apiKey.isBlank() || apiKey == "MY_GEMINI_API_KEY") {
                                            chatMessages.add(
                                                ChatMessage(
                                                    isUser = false,
                                                    messageText = "⚠️ API Key Gemini belum dikonfigurasi! Mohon masukan API Key valid Anda pada panel Secrets AI Studio dengan variabel 'GEMINI_API_KEY' untuk mengaktifkan modul kecerdasan buatan Metrobot-AI.",
                                                    timeFormatted = formatter.format(Date())
                                                )
                                            )
                                            isAILoading = false
                                        } else {
                                            executeDirectGeminiREST(
                                                apiKey = apiKey,
                                                prompt = userText,
                                                contextPrompt = contextPrompt,
                                                onSuccess = { reply ->
                                                    chatMessages.add(
                                                        ChatMessage(
                                                            isUser = false,
                                                            messageText = reply.trim(),
                                                            timeFormatted = formatter.format(Date())
                                                        )
                                                    )
                                                    isAILoading = false
                                                },
                                                onFailure = { err ->
                                                    chatMessages.add(
                                                        ChatMessage(
                                                            isUser = false,
                                                            messageText = "❌ Gangguan Koneksi Jaringan: $err.\nSilakan coba tanyakan kembali beberapa saat lagi.",
                                                            timeFormatted = formatter.format(Date())
                                                        )
                                                    )
                                                    isAILoading = false
                                                }
                                            )
                                        }
                                    }
                                }
                            },
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF00F3FF))
                        ) {
                            Icon(
                                imageVector = Icons.Default.Send,
                                contentDescription = "Kirim",
                                tint = Color(0xFF050510),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ChatBubbleItem(message: ChatMessage) {
    val align = if (message.isUser) Alignment.End else Alignment.Start
    val bg = if (message.isUser) Color(0xFF9D00FF).copy(alpha = 0.25f) else Color(0xFF22283A)
    val borderBrush = if (message.isUser) {
        Brush.linearGradient(colors = listOf(Color(0xFF9D00FF), Color(0xFFFF007F)))
    } else {
        Brush.linearGradient(colors = listOf(Color(0xFF00F3FF), Color(0xFF00F3FF).copy(alpha = 0.3f)))
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = align
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 280.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(bg)
                .border(0.8.dp, borderBrush, RoundedCornerShape(12.dp))
                .padding(10.dp)
        ) {
            Column {
                Text(
                    text = message.messageText,
                    color = Color.White,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
                
                Spacer(modifier = Modifier.height(4.dp))
                
                Text(
                    text = message.timeFormatted,
                    color = Color.White.copy(alpha = 0.5f),
                    fontSize = 9.sp,
                    modifier = Modifier.align(Alignment.End)
                )
            }
        }
    }
}

// Optimized network handler that structures parameters exactly as required by the API specification
private fun executeDirectGeminiREST(
    apiKey: String,
    prompt: String,
    contextPrompt: String,
    onSuccess: (String) -> Unit,
    onFailure: (String) -> Unit
) {
    // Generate escaped values matching strict JSON
    val escapedFullPrompt = escapeTextForJSON("$contextPrompt\n\nWali kota bertanya: $prompt")
    
    // Setting up custom Thinking Mode properties as instructed in the skill guidelines:
    // Model: gemini-3.1-pro-preview
    // config: thinkingLevel = HIGH
    val jsonPayload = """
    {
      "contents": [
        {
          "parts": [
            {
              "text": "$escapedFullPrompt"
            }
          ]
        }
      ],
      "generationConfig": {
        "thinkingConfig": {
          "thinkingLevel": "HIGH"
        }
      }
    }
    """.trimIndent()

    val client = OkHttpClient.Builder()
        .connectTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
        .writeTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
        .build()

    val mediaType = "application/json; charset=utf-8".toMediaType()
    val body = jsonPayload.toRequestBody(mediaType)
    val request = Request.Builder()
        .url("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.1-pro-preview:generateContent?key=$apiKey")
        .post(body)
        .build()

    client.newCall(request).enqueue(object : okhttp3.Callback {
        override fun onFailure(call: okhttp3.Call, e: java.io.IOException) {
            onFailure(e.message ?: "Unknown Connection Error")
        }

        override fun onResponse(call: okhttp3.Call, response: okhttp3.Response) {
            val responseString = response.body?.string() ?: ""
            if (response.isSuccessful) {
                try {
                    val root = JSONObject(responseString)
                    val candidate = root.getJSONArray("candidates").getJSONObject(0)
                    val parts = candidate.getJSONObject("content").getJSONArray("parts")
                    val textOutput = parts.getJSONObject(0).getString("text")
                    onSuccess(textOutput)
                } catch (e: Exception) {
                    onFailure("Error parsing model content response.")
                }
            } else {
                onFailure("API Returned Code ${response.code}")
            }
        }
    })
}

// Private utility making string values 100% compliant inside JSON brackets
private fun escapeTextForJSON(s: String): String {
    val sb = StringBuilder()
    for (i in s.indices) {
        val c = s[i]
        when (c) {
            '\\' -> sb.append("\\\\")
            '"' -> sb.append("\\\"")
            '\n' -> sb.append("\\n")
            '\r' -> sb.append("\\r")
            '\t' -> sb.append("\\t")
            else -> {
                if (c.code < 32 || c.code > 126) {
                    sb.append(String.format("\\u%04x", c.code))
                } else {
                    sb.append(c)
                }
            }
        }
    }
    return sb.toString()
}
