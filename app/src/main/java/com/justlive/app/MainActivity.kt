package com.justlive.app

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { JustLiveHome() }
    }
}

@Composable
fun JustLiveHome() {
    var source by remember { mutableStateOf("Camera") }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var videoUri by remember { mutableStateOf<Uri?>(null) }
    var thumbnailUri by remember { mutableStateOf<Uri?>(null) }
    var notice by remember { mutableStateOf("Connect your YouTube account to prepare a broadcast.") }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            videoUri = uri
            source = "Gallery Video"
            notice = "Video selected. YouTube streaming connection is the next setup step."
        }
    }

    val thumbnailPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            thumbnailUri = uri
            notice = "Thumbnail selected."
        }
    }

    val bg = Color(0xFF10131D)
    val panel = Color(0xFF1B2030)
    val accent = Color(0xFFFF3040)

    MaterialTheme(colorScheme = darkColorScheme(primary = accent, background = bg, surface = panel)) {
        Column(
            modifier = Modifier.fillMaxSize().background(bg).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            Text("JUST LIVE", color = Color.White, fontSize = 29.sp, fontWeight = FontWeight.Black)
            Text("Your YouTube Live Studio", color = Color.LightGray)

            Card(colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("STREAM SOURCE", color = Color.LightGray, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = source == "Camera", onClick = {
                            source = "Camera"
                            notice = "Camera source selected. Camera broadcast integration is not connected yet."
                        }, label = { Text("Camera") })
                        FilterChip(selected = source == "Gallery Video", onClick = {
                            source = "Gallery Video"
                            videoPicker.launch("video/*")
                        }, label = { Text("Gallery Video") })
                    }
                    Text(
                        if (videoUri != null) "Gallery video selected" else if (source == "Camera") "Camera selected" else "Choose a video from your gallery.",
                        color = Color.Gray, fontSize = 12.sp
                    )
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("YOUTUBE CHANNEL", color = Color.LightGray, fontWeight = FontWeight.Bold)
                    OutlinedButton(onClick = {
                        notice = "Google sign-in and channel selection are being connected."
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text("Connect YouTube channel")
                    }
                    Text("Sign in to choose which channel will go live.", color = Color.Gray, fontSize = 12.sp)
                }
            }

            OutlinedTextField(
                value = title, onValueChange = { title = it },
                label = { Text("Live title") }, singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = description, onValueChange = { description = it },
                label = { Text("Live description") }, minLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedButton(
                onClick = { thumbnailPicker.launch("image/*") },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (thumbnailUri == null) "Add thumbnail" else "Change thumbnail")
            }

            Text(notice, color = Color.LightGray, fontSize = 12.sp)
            Spacer(Modifier.weight(1f))
            Button(
                onClick = { notice = "Live is not available yet. YouTube login and video broadcast integration must be completed first." },
                enabled = false,
                modifier = Modifier.fillMaxWidth().height(54.dp)
            ) {
                Text("GO LIVE", fontWeight = FontWeight.Bold)
            }
            Text(
                "Setup build: media selection is ready; YouTube sign-in and live broadcasting are still being integrated.",
                color = Color.Gray, fontSize = 11.sp
            )
        }
    }
}
