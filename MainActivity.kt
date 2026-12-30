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
import androidx.compose.material.icons.filled.*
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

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
    val prefs = remember { context.getSharedPreferences("video_ai_prefs", Context.MODE_PRIVATE) }
    var hfToken by remember { mutableStateOf(prefs.getString("hf_token", "") ?: "") }
    var prompt by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf("Yazıdan video") }
    var status by remember { mutableStateOf("Bir fikir yaz ve video oluşturmayı dene.") }
    var isLoading by remember { mutableStateOf(false) }
    var videoFile by remember { mutableStateOf<File?>(null) }
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        selectedImageUri = uri
        if (uri != null) status = "Fotoğraf seçildi. Şimdi hareket açıklamasını yaz."
    }

    MaterialTheme(colorScheme = darkColorScheme(background = Ink, surface = Panel, primary = Purple)) {
        Column(
            modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF17112B), Ink)))
                .verticalScroll(rememberScrollState()).padding(20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.AutoAwesome, null, tint = Purple, modifier = Modifier.size(30.dp))
                Spacer(Modifier.width(10.dp))
                Text("VIDEO AI", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
            }
            Spacer(Modifier.height(6.dp))
            Text("Hayal et. Yaz. Videoya dönüştür.", color = Muted, fontSize = 14.sp)
            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = hfToken,
                onValueChange = { hfToken = it.trim(); prefs.edit().putString("hf_token", hfToken).apply() },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                leadingIcon = { Icon(Icons.Default.Key, null, tint = Purple) },
                label = { Text("Ücretsiz Hugging Face Token (hf_...)", fontSize = 12.sp) },
                placeholder = { Text("hf_xxxxxxxxxxxx", fontSize = 13.sp) },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Purple, unfocusedBorderColor = Color(0xFF454158),
                    focusedTextColor = Color.White, unfocusedTextColor = Color.White
                )
            )
            Spacer(Modifier.height(16.dp))
            Text("Ne oluşturmak istiyorsun?", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ModeButton("Yazıdan video", mode == "Yazıdan video", Modifier.weight(1f)) { mode = "Yazıdan video" }
                ModeButton("Fotoğraftan video", mode == "Fotoğraftan video", Modifier.weight(1f)) { mode = "Fotoğraftan video" }
            }

            if (mode == "Fotoğraftan video") {
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { imagePicker.launch("image/*") },
                    modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Purple)
                ) {
                    Icon(Icons.Default.Image, null, tint = Purple)
                    Spacer(Modifier.width(8.dp))
                    Text(if (selectedImageUri != null) "Fotoğraf seçildi (Değiştir)" else "Galeriden fotoğraf seç", color = Color.White)
                }
            }

            Spacer(Modifier.height(14.dp))
            Text("Video açıklaması (Türkçe yazabilirsin)", color = Color.White, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = prompt, onValueChange = { prompt = it },
                modifier = Modifier.fillMaxWidth().height(120.dp),
                placeholder = { Text("Örnek: Gökyüzünde süzülen renkli bir kuş...") },
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Purple, unfocusedBorderColor = Color(0xFF454158),
                    focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                    focusedPlaceholderColor = Muted, unfocusedPlaceholderColor = Muted
                )
            )
            Spacer(Modifier.height(14.dp))

            Button(
                onClick = {
                    if (prompt.isBlank()) { status = "Önce videonun nasıl olacağını yaz."; return@Button }
                    isLoading = true; videoFile = null
                    scope.launch {
                        val res = generateAIVideo(context, prompt, hfToken) { status = it }
                        isLoading = false
                        if (res != null) { videoFile = res; status = "Video başarıyla oluşturuldu!" }
                    }
                },
                enabled = !isLoading, modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = Purple)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(color = Color(0xFF120D20), modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Üretiliyor...", fontWeight = FontWeight.Bold, color = Color(0xFF120D20))
                } else {
                    Icon(Icons.Default.AutoAwesome, null, tint = Color(0xFF120D20))
                    Spacer(Modifier.width(8.dp))
                    Text("Video oluştur", fontWeight = FontWeight.Bold, color = Color(0xFF120D20))
                }
            }
            Spacer(Modifier.height(14.dp))
            Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Movie, null, tint = Purple)
                        Spacer(Modifier.width(8.dp))
                        Text("Üretim durumu", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(status, color = Muted, fontSize = 14.sp)

                    videoFile?.let { file ->
                        Spacer(Modifier.height(12.dp))
                        AndroidView(
                            factory = { ctx ->
                                VideoView(ctx).apply {
                                    setMediaController(MediaController(ctx).apply { setAnchorView(this@apply) })
                                    setVideoURI(Uri.fromFile(file))
                                    setOnPreparedListener { it.isLooping = true; start() }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(230.dp).clip(RoundedCornerShape(12.dp))
                        )
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = { saveVideoToGallery(context, file) },
                            modifier = Modifier.fillMaxWidth().height(46.dp), shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF30234F))
                        ) {
                            Icon(Icons.Default.Download, null, tint = Purple)
                            Spacer(Modifier.width(8.dp))
                            Text("Videoyu Galeriye Kaydet", color = Color.White)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeButton(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick, modifier = modifier.height(50.dp), shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = if (selected) Color(0xFF30234F) else Panel, contentColor = Color.White),
        border = BorderStroke(1.dp, if (selected) Purple else Color(0xFF454158))
    ) { Text(label, fontSize = 12.sp) }
}

private suspend fun translateTrToEn(text: String): String = withContext(Dispatchers.IO) {
    try {
        val p = "https://"
        val q = URLEncoder.encode(text, "UTF-8")
        val conn = (URL(p + "https://googleapis.com").openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000; readTimeout = 8000
        }
        val arr = JSONArray(conn.inputStream.bufferedReader().readText()).getJSONArray(0)
        val sb = StringBuilder()
        for (i in 0 until arr.length()) sb.append(arr.getJSONArray(i).getString(0))
        sb.toString().trim().ifBlank { text }
    } catch (_: Exception) { text }
}

private suspend fun generateAIVideo(context: Context, trPrompt: String, token: String, onProgress: (String) -> Unit): File? = withContext(Dispatchers.IO) {
    withContext(Dispatchers.Main) { onProgress("Türkçe metin İngilizceye çevriliyor...") }
    val enPrompt = translateTrToEn(trPrompt)
    val p = "https://"

    if (token.startsWith("hf_")) {
        for (model in listOf("Wan-AI/Wan2.1-T2V-1.3B", "ali-vilab/text-to-video-ms-1.7b", "cerspense/zeroscope_v2_576w")) {
            try {
                withContext(Dispatchers.Main) { onProgress("HF Token ile video üretiliyor ($enPrompt)...") }
                val conn = (URL(p + "router.huggingface.co/hf-inference/models/$model").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"; setRequestProperty("Authorization", "Bearer $token")
                    setRequestProperty("Content-Type", "application/json"); connectTimeout = 90000; readTimeout = 90000; doOutput = true
                }
                conn.outputStream.use { it.write(JSONObject().put("inputs", enPrompt).toString().toByteArray()) }
                if (conn.responseCode in 200..299) {
                    val out = File(context.cacheDir, "ai_${System.currentTimeMillis()}.mp4")
                    conn.inputStream.use { i -> FileOutputStream(out).use { o -> i.copyTo(o) } }
                    if (out.exists() && out.length() > 2000) return@withContext out
                }
            } catch (_: Exception) {}
        }
    }

    for ((baseUrl, endpoint, count) in listOf(
        Triple(p + "wan-ai-wan2-1.hf.space", "t2v_generation_async", 6),
        Triple(p + "cerspense-zeroscope-v2-xl.hf.space", "predict", 1)
    )) {
        try {
            withContext(Dispatchers.Main) { onProgress("Sunucuda sıraya giriliyor ($enPrompt)...") }
            val arr = JSONArray().apply { put(enPrompt); if (count > 1) { put("16:9"); put("5s"); put(""); put(true); put(42) } }
            val conn = (URL("$baseUrl/gradio_api/call/$endpoint").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"; setRequestProperty("Content-Type", "application/json")
                if (token.startsWith("hf_")) setRequestProperty("Authorization", "Bearer $token")
                connectTimeout = 20000; readTimeout = 20000; doOutput = true
            }
            conn.outputStream.use { it.write(JSONObject().put("data", arr).toString().toByteArray()) }
            if (conn.responseCode !in 200..299) continue
            val eventId = JSONObject(conn.inputStream.bufferedReader().readText()).optString("event_id")
            if (eventId.isBlank()) continue

            withContext(Dispatchers.Main) { onProgress("Yapay zeka videoyu işliyor (30-90 sn sürebilir)...") }
            val sConn = (URL("$baseUrl/gradio_api/call/$endpoint/$eventId").openConnection() as HttpURLConnection).apply {
                if (token.startsWith("hf_")) setRequestProperty("Authorization", "Bearer $token")
                connectTimeout = 120000; readTimeout = 120000
            }
            var videoUrl: String? = null
            sConn.inputStream.bufferedReader().useLines { lines ->
                for (line in lines) {
                    if (line.startsWith("data:") && line.contains(".mp4")) {
                        val ext = line.substringAfter("url", "").substringAfter(":", "").trim().trimStart('"', ' ').substringBefore('"')
                        if (ext.contains(".mp4")) { videoUrl = ext; break }
                    }
                }
            }
            if (videoUrl != null) {
                val fullUrl = if (videoUrl!!.startsWith("http")) videoUrl!! else "$baseUrl/gradio_api/file=$videoUrl"
                val out = File(context.cacheDir, "ai_${System.currentTimeMillis()}.mp4")
                URL(fullUrl).openStream().use { i -> FileOutputStream(out).use { o -> i.copyTo(o) } }
                if (out.exists() && out.length() > 1000) return@withContext out
            }
        } catch (_: Exception) {}
    }

    withContext(Dispatchers.Main) {
        onProgress(if (token.isBlank()) "Ücretsiz sunucular yoğun. Üstteki kutuya ücretsiz HF Token (hf_...) girip dene!" else "Model şu an yükleniyor, 20 sn sonra tekrar dene.")
    }
    null
}

private fun saveVideoToGallery(context: Context, file: File) {
    try {
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, "VideoAI_${System.currentTimeMillis()}.mp4")
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/VideoAI")
        }
        val uri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
        if (uri != null) {
            context.contentResolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } }
            Toast.makeText(context, "Video Galeriye kaydedildi!", Toast.LENGTH_LONG).show()
        }
    } catch (e: Exception) {
        Toast.makeText(context, "Hata: ${e.message}", Toast.LENGTH_LONG).show()
    }
}
