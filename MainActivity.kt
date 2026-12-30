package com.videoai.app

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.widget.MediaController
import android.widget.Toast
import android.widget.VideoView
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

private val Ink = Color(0xFF0B0B14)
private val Panel = Color(0xFF171727)
private val Purple = Color(0xFF9B7CFF)
private val Muted = Color(0xFFAAA8BC)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { VideoAIApp() }
    }
}

@Composable
fun VideoAIApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var prompt by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf("Yazıdan video") }
    var status by remember { mutableStateOf("Bir fikir yaz ve video oluşturmayı dene.") }
    var isLoading by remember { mutableStateOf(false) }
    var videoFile by remember { mutableStateOf<File?>(null) }
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        selectedImageUri = uri
        if (uri != null) {
            status = "Fotoğraf seçildi. Şimdi hareket açıklamasını yazıp oluşturabilirsin."
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Ink, surface = Panel, primary = Purple
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFF17112B), Ink)))
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.AutoAwesome, null, tint = Purple, modifier = Modifier.size(30.dp))
                Spacer(Modifier.width(10.dp))
                Text("VIDEO AI", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
            }
            Spacer(Modifier.height(8.dp))
            Text("Hayal et. Yaz. Videoya dönüştür.", color = Muted, fontSize = 14.sp)
            Spacer(Modifier.height(28.dp))

            Text("Ne oluşturmak istiyorsun?", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(14.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ModeButton("Yazıdan video", mode == "Yazıdan video", Modifier.weight(1f)) {
                    mode = "Yazıdan video"
                }
                ModeButton("Fotoğraftan video", mode == "Fotoğraftan video", Modifier.weight(1f)) {
                    mode = "Fotoğraftan video"
                }
            }

            if (mode == "Fotoğraftan video") {
                Spacer(Modifier.height(14.dp))
                OutlinedButton(
                    onClick = { imagePicker.launch("image/*") },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Purple),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color(0xFF221C38),
                        contentColor = Color.White
                    )
                ) {
                    Icon(Icons.Default.Image, null, tint = Purple)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (selectedImageUri != null) "Fotoğraf seçildi (Değiştir)" else "Galeriden fotoğraf seç",
                        fontSize = 14.sp
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            Text("Video açıklaması", color = Color.White, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                modifier = Modifier.fillMaxWidth().height(140.dp),
                placeholder = { Text("Örnek: Gün batımında sahilde koşan, sinematik bir spor araba...") },
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Purple, unfocusedBorderColor = Color(0xFF454158),
                    focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                    focusedPlaceholderColor = Muted, unfocusedPlaceholderColor = Muted
                )
            )
            Spacer(Modifier.height(18.dp))

            Button(
                onClick = {
                    if (prompt.isBlank()) {
                        status = "Önce videonun nasıl olacağını yaz."
                        return@Button
                    }
                    if (mode == "Fotoğraftan video" && selectedImageUri == null) {
                        status = "Lütfen önce galeriden bir fotoğraf seç."
                        return@Button
                    }
                    isLoading = true
                    videoFile = null
                    scope.launch {
                        val result = generateFreeAIVideo(
                            context = context,
                            prompt = prompt,
                            onProgress = { msg -> status = msg }
                        )
                        isLoading = false
                        if (result != null) {
                            videoFile = result
                            status = "Video başarıyla oluşturuldu!"
                        }
                    }
                },
                enabled = !isLoading,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Purple)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = Color(0xFF120D20),
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.5.dp
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("Üretiliyor...", fontWeight = FontWeight.Bold, color = Color(0xFF120D20))
                } else {
                    Icon(Icons.Default.AutoAwesome, null, tint = Color(0xFF120D20))
                    Spacer(Modifier.width(8.dp))
                    Text("Video oluştur", fontWeight = FontWeight.Bold, color = Color(0xFF120D20))
                }
            }

            Spacer(Modifier.height(14.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Panel),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Movie, null, tint = Purple)
                        Spacer(Modifier.width(8.dp))
                        Text("Üretim durumu", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(status, color = Muted, fontSize = 14.sp)

                    videoFile?.let { file ->
                        Spacer(Modifier.height(14.dp))
                        AndroidView(
                            factory = { ctx ->
                                VideoView(ctx).apply {
                                    val mc = MediaController(ctx)
                                    mc.setAnchorView(this)
                                    setMediaController(mc)
                                    setVideoURI(Uri.fromFile(file))
                                    setOnPreparedListener { mp ->
                                        mp.isLooping = true
                                        start()
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
