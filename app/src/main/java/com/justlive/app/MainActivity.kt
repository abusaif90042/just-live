package com.justlive.app
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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

class MainActivity: ComponentActivity() {
 override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { Home() } }
}
@Composable fun Home() {
 var source by remember { mutableStateOf("Camera") }
 var title by remember { mutableStateOf("") }
 var description by remember { mutableStateOf("") }
 val bg=Color(0xFF10131D); val panel=Color(0xFF1B2030); val red=Color(0xFFFF3040)
 MaterialTheme(colorScheme=darkColorScheme(primary=red,background=bg,surface=panel)) {
  Column(Modifier.fillMaxSize().background(bg).padding(20.dp), verticalArrangement=Arrangement.spacedBy(14.dp)) {
   Text("JUST LIVE", color=Color.White,fontSize=28.sp,fontWeight=FontWeight.Black)
   Text("Your YouTube Live Studio",color=Color.LightGray)
   Card(colors=CardDefaults.cardColors(containerColor=panel),shape=RoundedCornerShape(18.dp)) {
    Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
     Text("STREAM SOURCE",color=Color.LightGray,fontWeight=FontWeight.Bold)
     Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
      FilterChip(selected=source=="Camera",onClick={source="Camera"},label={Text("Camera")})
      FilterChip(selected=source=="Gallery Video",onClick={source="Gallery Video"},label={Text("Gallery Video")})
     }
     Text("Camera/video streaming integration pending.",color=Color.Gray,fontSize=12.sp)
    }
   }
   Card(colors=CardDefaults.cardColors(containerColor=panel),shape=RoundedCornerShape(18.dp)) {
    Column(Modifier.padding(16.dp)) {
     Text("YOUTUBE CHANNEL",color=Color.LightGray,fontWeight=FontWeight.Bold)
     OutlinedButton(onClick={},modifier=Modifier.fillMaxWidth()){Text("Connect YouTube channel")}
     Text("Google sign-in and channel selection pending.",color=Color.Gray,fontSize=12.sp)
    }
   }
   OutlinedTextField(value=title,onValueChange={title=it},label={Text("Live title")},modifier=Modifier.fillMaxWidth())
   OutlinedTextField(value=description,onValueChange={description=it},label={Text("Live description")},minLines=3,modifier=Modifier.fillMaxWidth())
   OutlinedButton(onClick={},modifier=Modifier.fillMaxWidth()){Text("Add thumbnail")}
   Spacer(Modifier.weight(1f))
   Button(onClick={},modifier=Modifier.fillMaxWidth().height(54.dp)){Text("GO LIVE",fontWeight=FontWeight.Bold)}
   Text("UI starter only. YouTube login, streaming and thumbnail upload are not connected yet.",color=Color.Gray,fontSize=11.sp)
  }
 }
}
