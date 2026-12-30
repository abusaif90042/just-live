package com.justlive.app

import android.content.Intent
import android.content.pm.ActivityInfo
import android.accounts.Account
import android.accounts.AccountManager
import android.Manifest
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.compose.ui.viewinterop.AndroidView
import com.pedro.library.view.OpenGlView
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private const val YOUTUBE_SCOPE = "https://www.googleapis.com/auth/youtube.force-ssl"

data class YoutubeChannel(val id: String, val title: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { JustLiveHome() }
    }
}

@Composable
fun JustLiveHome() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var source by remember { mutableStateOf("Camera") }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var videoUri by remember { mutableStateOf<Uri?>(null) }
    var thumbnailUri by remember { mutableStateOf<Uri?>(null) }
    var accessToken by remember { mutableStateOf<String?>(null) }
    var channels by remember { mutableStateOf<List<YoutubeChannel>>(emptyList()) }
    var selectedChannel by remember { mutableStateOf<YoutubeChannel?>(null) }
    var showChannels by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("Connect your YouTube account to load its channels.") }
    var cameraOn by remember { mutableStateOf(false) }
    var frontCamera by remember { mutableStateOf(false) }
    var previewResolution by remember { mutableStateOf("720p") }
    var landscapeMode by remember { mutableStateOf(false) }
    var showVideoSettings by remember { mutableStateOf(false) }
    var screenShareGranted by remember { mutableStateOf(false) }
    var screenProjectionData by remember { mutableStateOf<Intent?>(null) }
    var screenProjectionResultCode by remember { mutableIntStateOf(0) }
    var rtmpEndpoint by remember { mutableStateOf("") }
    var screenStreaming by remember { mutableStateOf(false) }
    var cameraGranted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        cameraGranted = granted
        notice = if (granted) "Camera permission granted." else "Camera permission denied. Settings se Camera permission allow karein."
    }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    var liveStarting by remember { mutableStateOf(false) }
    var cameraLive by remember { mutableStateOf(false) }
    var micGranted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) }
    val cameraEngine = remember {
        CameraRtmpEngine(context) { status -> mainHandler.post { notice = status } }
    }
    DisposableEffect(cameraEngine) {
        onDispose { cameraEngine.release() }
    }
    val micPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        micGranted = granted
        if (!granted) notice = "Live ke liye microphone permission zaroori hai."
    }

    val screenShareLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK && result.data != null) {
            screenShareGranted = true
            screenProjectionData = result.data
            screenProjectionResultCode = result.resultCode
            source = "Screen Share"
            cameraOn = false
            
            notice = "Screen capture ready. YouTube Live Control Room ka RTMPS URL + stream key enter karke Start screen live dabayein."
        } else notice = "Screen sharing permission cancelled."
    }

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) { videoUri = uri; source = "Gallery Video"; notice = "Gallery video selected." }
    }
    val thumbnailPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) { thumbnailUri = uri; notice = "Thumbnail selected." }
    }

    fun loadChannels(token: String) {
        busy = true
        notice = "YouTube channels loading…"
        Thread {
            try {
                val connection = (URL("https://www.googleapis.com/youtube/v3/channels?part=snippet&mine=true").openConnection() as HttpURLConnection)
                connection.requestMethod = "GET"
                connection.setRequestProperty("Authorization", "Bearer $token")
                connection.connectTimeout = 15000
                connection.readTimeout = 15000
                val response = connection.inputStream.bufferedReader().use { it.readText() }
                connection.disconnect()
                val items = JSONObject(response).optJSONArray("items")
                val result = mutableListOf<YoutubeChannel>()
                if (items != null) for (i in 0 until items.length()) {
                    val item = items.getJSONObject(i)
                    result.add(YoutubeChannel(item.optString("id"), item.getJSONObject("snippet").optString("title")))
                }
                mainHandler.post {
                    busy = false
                    accessToken = token
                    channels = result
                    if (result.isEmpty()) notice = "Is Google account par koi YouTube channel nahi mila."
                    else { selectedChannel = result.first(); notice = "${result.size} channel(s) loaded. Apna channel select karein."; showChannels = true }
                }
            } catch (e: Exception) {
                mainHandler.post { busy = false; notice = "Channel load failed: ${e.message ?: "Please try again."}" }
            }
        }.start()
    }

    val authorizationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            try {
                val authResult = Identity.getAuthorizationClient(context)
                    .getAuthorizationResultFromIntent(result.data ?: Intent())
                val token = authResult.accessToken
                if (!token.isNullOrBlank()) loadChannels(token)
                else { busy = false; notice = "YouTube permission nahi mili. Dobara connect karein." }
            } catch (e: Exception) { busy = false; notice = "Authorization failed: ${e.message}" }
        } else {
            busy = false
            notice = if (result.resultCode == android.app.Activity.RESULT_CANCELED) "Google authorization cancel hui. Consent screen par Continue/Allow karein. Agar phir bhi cancel ho, Google Cloud OAuth Android client ka package name + SHA-1 aur Test users setting check karni hogi." else "Google authorization failed (result code: ${result.resultCode}). OAuth client configuration check karein."
        }
    }

    fun connectYoutube(account: Account) {
        busy = true
        notice = "${account.name} se YouTube permission maangi ja rahi hai…"
        val request = AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(YOUTUBE_SCOPE))).setAccount(account).build()
        Identity.getAuthorizationClient(context).authorize(request)
            .addOnSuccessListener { result ->
                if (result.hasResolution() && result.pendingIntent != null) {
                    try {
                        authorizationLauncher.launch(
                            IntentSenderRequest.Builder(result.pendingIntent!!.intentSender).build()
                        )
                    } catch (e: Exception) { busy = false; notice = "Google sign-in start nahi hua: ${e.message}" }
                } else {
                    val token = result.accessToken
                    if (!token.isNullOrBlank()) loadChannels(token)
                    else { busy = false; notice = "YouTube access token nahi mila. Dobara try karein." }
                }
            }
            .addOnFailureListener { e -> busy = false; notice = "Google connection failed: ${e.message ?: "Try again."}" }
    }

    val accountPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val accountName = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
        if (result.resultCode == android.app.Activity.RESULT_OK && !accountName.isNullOrBlank()) {
            connectYoutube(Account(accountName, "com.google"))
        } else {
            busy = false
            notice = "Google account select nahi hua. Account picker se apna Gmail chunein."
        }
    }

    val bg = Color(0xFF10131D)
    val panel = Color(0xFF1B2030)
    val accent = Color(0xFFFF3040)

    MaterialTheme(colorScheme = darkColorScheme(primary = accent, background = bg, surface = panel)) {
        Column(Modifier.fillMaxSize().background(bg).verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("JUST LIVE", color = Color.White, fontSize = 29.sp, fontWeight = FontWeight.Black)
            Text("Your YouTube Live Studio", color = Color.LightGray)

            Card(colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text("STREAM SOURCE", color = Color.LightGray, fontWeight = FontWeight.Bold)

                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = source == "Camera", onClick = { source = "Camera"; if (cameraGranted) { cameraOn = true; notice = "Camera selected." } else cameraPermissionLauncher.launch(Manifest.permission.CAMERA) }, label = { Text("Camera") })
                        FilterChip(selected = source == "Gallery Video", onClick = { cameraOn = false; cameraEngine.stop(); videoPicker.launch("video/*") }, label = { Text("Gallery Video") })
                        FilterChip(selected = source == "Screen Share", onClick = {
                            cameraOn = false
                            cameraEngine.stop()
                            val manager = context.getSystemService(android.content.Context.MEDIA_PROJECTION_SERVICE) as android.media.projection.MediaProjectionManager
                            screenShareLauncher.launch(manager.createScreenCaptureIntent())
                        }, label = { Text("Screen Share") })
                    }
                    Text(when (source) { "Gallery Video" -> if (videoUri != null) "Gallery video selected" else "Choose a gallery video."; "Screen Share" -> if (screenShareGranted) "Screen capture permission granted." else "Phone screen sharing selected."; else -> "Camera selected." }, color = Color.Gray, fontSize = 12.sp)
                    if (source == "Screen Share") {
                        Text("Just Live YouTube par broadcast aur stream key automatically banayega.", color = Color.Gray, fontSize = 11.sp)
                        Button(onClick = {
                            val data = screenProjectionData
                            val token = accessToken
                            if (data == null) notice = "Pehle screen sharing permission dein."
                            else if (token.isNullOrBlank() || selectedChannel == null) notice = "Pehle YouTube account connect karke channel select karein."
                            else if (title.isBlank()) notice = "Live title likhein."
                            else if (!micGranted) micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            else if (!screenStreaming) {
                                busy = true
                                notice = "YouTube screen broadcast create ho raha hai…"
                                val liveTitle = title.trim()
                                val liveDescription = description.trim()
                                Thread {
                                    try {
                                        val ingest = YouTubeLiveApi.createBroadcastAndStream(token, liveTitle, liveDescription)
                                        val endpoint = ingest.rtmpUrl.trimEnd('/') + "/" + ingest.streamKey
                                        mainHandler.post {
                                            try {
                                                val serviceIntent = Intent(context, ScreenRtmpService::class.java).apply {
                                                    putExtra(ScreenRtmpService.EXTRA_RESULT_CODE, screenProjectionResultCode)
                                                    putExtra(ScreenRtmpService.EXTRA_DATA, data)
                                                    putExtra(ScreenRtmpService.EXTRA_ENDPOINT, endpoint)
                                                }
                                                if (android.os.Build.VERSION.SDK_INT >= 26) context.startForegroundService(serviceIntent) else context.startService(serviceIntent)
                                                screenStreaming = true
                                                busy = false
                                                notice = "Screen broadcast create ho gaya; RTMP connection establish ho raha hai."
                                            } catch (e: Exception) {
                                                busy = false
                                                notice = "Screen service start failed."
                                            }
                                        }
                                    } catch (e: Exception) {
                                        mainHandler.post { busy = false; notice = "YouTube broadcast create nahi hua. Account/API settings check karein." }
                                    }
                                }.start()
                            }
                        }, enabled = screenShareGranted && !screenStreaming && !busy, modifier = Modifier.fillMaxWidth()) { Text("START SCREEN LIVE") }
                        OutlinedButton(onClick = {
                            context.stopService(Intent(context, ScreenRtmpService::class.java))
                            screenStreaming = false
                            screenProjectionData = null
                            screenShareGranted = false
                            notice = "Screen stream stop request sent."
                        }, enabled = screenStreaming, modifier = Modifier.fillMaxWidth()) { Text("STOP SCREEN LIVE") }
                        Text("Note: RTMPS stream key is sensitive. Do not share it with anyone.", color = Color.Gray, fontSize = 11.sp)
                    }
                    if (source == "Camera") {
                        if (!cameraGranted) {
                            OutlinedButton(onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) }) {
                                Text("Allow camera access")
                            }
                        } else {
                            if (cameraOn) {
                                Box {
                                    AndroidView(
                                        factory = { viewContext -> OpenGlView(viewContext).also { cameraEngine.attach(it) } },
                                        modifier = Modifier.fillMaxWidth().aspectRatio(if (landscapeMode) 16f / 9f else 9f / 16f)
                                    )
                                    Canvas(modifier = Modifier.matchParentSize()) {
                                        val guide = Color.White.copy(alpha = 0.58f)
                                        val thirdX = size.width / 3f
                                        val thirdY = size.height / 3f
                                        for (i in 1..2) {
                                            drawLine(guide, Offset(thirdX * i, 0f), Offset(thirdX * i, size.height), strokeWidth = 1.dp.toPx())
                                            drawLine(guide, Offset(0f, thirdY * i), Offset(size.width, thirdY * i), strokeWidth = 1.dp.toPx())
                                        }
                                        drawRect(guide.copy(alpha = 0.75f), topLeft = Offset(size.width * 0.08f, size.height * 0.08f), size = androidx.compose.ui.geometry.Size(size.width * 0.84f, size.height * 0.84f), style = Stroke(width = 1.dp.toPx()))
                                    }
                                    Row(
                                        modifier = Modifier.align(androidx.compose.ui.Alignment.TopEnd).padding(8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                                    ) {
                                        Box {
                                            IconButton(onClick = { showVideoSettings = true }, modifier = Modifier.size(36.dp)) {
                                                Text("HD", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            }
                                            DropdownMenu(expanded = showVideoSettings, onDismissRequest = { showVideoSettings = false }) {
                                                DropdownMenuItem(text = { Text("480p preview") }, onClick = { previewResolution = "480p"; showVideoSettings = false })
                                                DropdownMenuItem(text = { Text("720p preview") }, onClick = { previewResolution = "720p"; showVideoSettings = false })
                                                DropdownMenuItem(text = { Text("1080p preview") }, onClick = { previewResolution = "1080p"; showVideoSettings = false })
                                                DropdownMenuItem(text = { Text("Portrait (Vertical)") }, onClick = { landscapeMode = false; (context as? ComponentActivity)?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT; showVideoSettings = false })
                                                DropdownMenuItem(text = { Text("Landscape (Horizontal)") }, onClick = { landscapeMode = true; (context as? ComponentActivity)?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE; showVideoSettings = false })
                                            }
                                        }
                                        IconButton(onClick = {
                                            frontCamera = !frontCamera
                                            cameraEngine.switchCamera()
                                            notice = if (frontCamera) "Front camera selected." else "Back camera selected."
                                        }, modifier = Modifier.size(36.dp)) { Text("↻", color = Color.White, fontSize = 22.sp) }
                                        IconButton(onClick = { cameraOn = false; cameraEngine.stop(); notice = "Camera off." }, modifier = Modifier.size(36.dp)) {
                                            Icon(Icons.Default.Close, contentDescription = "Turn camera off", tint = Color.White)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("YOUTUBE CHANNEL", color = Color.LightGray, fontWeight = FontWeight.Bold)
                    OutlinedButton(onClick = {
                        busy = true
                        val choose = AccountManager.newChooseAccountIntent(null, null, arrayOf("com.google"), null, null, null, null)
                        accountPickerLauncher.launch(choose)
                    }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                        Text(if (busy) "Connecting…" else if (accessToken == null) "Connect YouTube channel" else "Refresh channels")
                    }
                    if (selectedChannel != null) {
                        Text("Selected: ${selectedChannel!!.title}", color = Color.White, fontWeight = FontWeight.SemiBold)
                        OutlinedButton(onClick = { showChannels = true }, modifier = Modifier.fillMaxWidth()) { Text("Choose another channel") }
                    }
                    Text(notice, color = Color.Gray, fontSize = 12.sp)
                }
            }

            OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Live title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Live description") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            OutlinedButton(onClick = { thumbnailPicker.launch("image/*") }, modifier = Modifier.fillMaxWidth()) {
                Text(if (thumbnailUri == null) "Add thumbnail" else "Change thumbnail")
            }
            Button(onClick = {
                if (accessToken.isNullOrBlank() || selectedChannel == null) {
                    notice = "Pehle YouTube account connect karke channel select karein."
                } else if (title.isBlank()) {
                    notice = "Live title likhein."
                } else if (source != "Camera") {
                    notice = "Camera live ke liye Camera source select karein. Screen Share ka live flow alag se start karein."
                } else if (!cameraGranted) {
                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                } else if (!micGranted) {
                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                } else if (!cameraOn) {
                    cameraOn = true
                    notice = "Camera preview start ho raha hai. GO LIVE dobara dabayein."
                } else if (!liveStarting && !cameraLive) {
                    liveStarting = true
                    notice = "YouTube broadcast create ho raha hai…"
                    val token = accessToken!!
                    val liveTitle = title.trim()
                    val liveDescription = description.trim()
                    Thread {
                        try {
                            val ingest = YouTubeLiveApi.createBroadcastAndStream(token, liveTitle, liveDescription)
                            val fullUrl = ingest.rtmpUrl.trimEnd('/') + "/" + ingest.streamKey
                            mainHandler.post {
                                val started = cameraEngine.start(fullUrl, landscapeMode, previewResolution)
                                liveStarting = false
                                if (started) {
                                    cameraLive = true
                                    notice = "Broadcast ban gaya. YouTube RTMP connection ho raha hai…"
                                } else notice = "Camera stream start nahi hua."
                            }
                        } catch (e: Exception) {
                            mainHandler.post {
                                liveStarting = false
                                notice = "YouTube Live start failed: ${e.message ?: "Try again."}"
                            }
                        }
                    }.start()
                }
            }, enabled = !liveStarting, modifier = Modifier.fillMaxWidth().height(54.dp)) {
                Text(if (liveStarting) "STARTING…" else if (cameraLive) "LIVE START REQUESTED" else "GO LIVE", fontWeight = FontWeight.Bold)
            }
            if (cameraLive) {
                OutlinedButton(onClick = {
                    cameraEngine.stop()
                    cameraLive = false
                    notice = "Camera stream stop ki gayi. YouTube broadcast ko Studio mein end karein."
                }, modifier = Modifier.fillMaxWidth()) { Text("STOP CAMERA LIVE") }
            }
            Text("Camera live ke liye YouTube channel, camera aur microphone permission zaroori hai.", color = Color.Gray, fontSize = 11.sp)
        }

        if (showChannels) {
            AlertDialog(
                onDismissRequest = { showChannels = false },
                title = { Text("Select YouTube channel") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        channels.forEach { channel ->
                            TextButton(onClick = { selectedChannel = channel; showChannels = false; notice = "Selected: ${channel.title}" }) {
                                Text(channel.title, color = Color.White)
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { showChannels = false }) { Text("Done") } }
            )
        }
    }
}
