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
import androidx.activity.compose.setContent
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

    var serverUrl by remember { mutableStateOf(prefs.getString("colab_url", "") ?: "") }
    var prompt by remember { mutableStateOf("") }
    var durationSec by remember { mutableIntStateOf(5) }
    var status by remember { mutableStateOf("Google Colab sunucu linkini gir, sahneyi yaz ve ücretsiz videonu üret.") }
    var isLoading by remember { mutableStateOf(false) }
    var videoFile by remember { mutableStateOf<File?>(null) }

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
            Text("Ücretsiz Google Colab GPU Video Motoru", color = Muted, fontSize = 14.sp)
            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = serverUrl,
                onValueChange = { serverUrl = it.trim().trimEnd('/'); prefs.edit().putString("colab_url", serverUrl).apply() },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                leadingIcon = { Icon(Icons.Default.Cloud, null, tint = Purple) },
                label = { Text("Google Colab Sunucu Linki", fontSize = 12.sp) },
                placeholder = { Text("https://trycloudflare.com", fontSize = 13.sp) },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Purple, unfocusedBorderColor = Color(0xFF454158),
                    focusedTextColor = Color.White, unfocusedTextColor = Color.White
                )
            )
            Spacer(Modifier.height(16.dp))

            Text("Video süresi seç", color = Color.White, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(4, 8, 12).forEach { sec ->
                    ModeButton("${sec} sn", durationSec == sec, Modifier.weight(1f)) { durationSec = sec }
                }
            }

            Spacer(Modifier.height(14.dp))
            Text("Video açıklaması (İstediğin her şeyi Türkçe yaz)", color = Color.White, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = prompt, onValueChange = { prompt = it },
                modifier = Modifier.fillMaxWidth().height(120.dp),
                placeholder = { Text("Örnek: Gökyüzünde kanat çırparak uçan kartal...") },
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
                    if (!serverUrl.startsWith("http")) { status = "Lütfen önce geçerli Google Colab linkini yapıştır."; return@Button }
                    if (prompt.isBlank()) { status = "Önce videonun nasıl olacağını yaz."; return@Button }
                    isLoading = true; videoFile = null
                    scope.launch {
                        val res = generateColabVideo(context, serverUrl, prompt, durationSec) { status = it }
                        isLoading = false
                        if (res != null) { videoFile = res; status = "Gerçek hareketli video başarıyla oluşturuldu!" }
                    }
                },
                enabled = !isLoading, modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = Purple)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(color = Color(0xFF120D20), modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("GPU Video Üretiyor...", fontWeight = FontWeight.Bold, color = Color(0xFF120D20))
                } else {
                    Icon(Icons.Default.AutoAwesome, null, tint = Color(0xFF120D20))
                    Spacer(Modifier.width(8.dp))
                    Text("Gerçek Video Oluştur (${durationSec} sn)", fontWeight = FontWeight.Bold, color = Color(0xFF120D20))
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
        onClick = onClick, modifier = modifier.height(48.dp), shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = if (selected) Color(0xFF30234F) else Panel, contentColor = Color.White),
        border = BorderStroke(1.dp, if (selected) Purple else Color(0xFF454158))
    ) { Text(label, fontSize = 12.sp) }
}

private suspend fun translateTrToEn(text: String): String = withContext(Dispatchers.IO) {
    val clean = text.replace("videosu oluştur", "", ignoreCase = true)
        .replace("videosu olustur", "", ignoreCase = true)
        .replace("videosu yap", "", ignoreCase = true)
        .replace("video oluştur", "", ignoreCase = true)
        .trim().ifBlank { text }
    val q = URLEncoder.encode(clean, "UTF-8").replace("+", "%20")

    try {
        val mmHost = "api." + "mymemory.translated.net"
        val conn = (URL("https://$mmHost/get?q=$q&langpair=tr|en").openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000; readTimeout = 8000
        }
        val json = JSONObject(conn.inputStream.bufferedReader().readText())
        val translated = json.optJSONObject("responseData")?.optString("translatedText", "")?.trim() ?: ""
        if (translated.isNotBlank() && !translated.equals(clean, ignoreCase = true)) return@withContext translated
    } catch (_: Exception) {}

    try {
        val gHost = "translate." + "googleapis.com"
        val conn = (URL("https://$gHost/translate_a/single?client=gtx&sl=tr&tl=en&dt=t&q=$q").openConnection() as HttpURLConnection).apply {
            setRequestProperty("User-Agent", "Mozilla/5.0")
            connectTimeout = 8000; readTimeout = 8000
        }
        val arr = JSONArray(conn.inputStream.bufferedReader().readText()).getJSONArray(0)
        val sb = StringBuilder()
        for (i in 0 until arr.length()) sb.append(arr.getJSONArray(i).getString(0))
        val res = sb.toString().trim()
        if (res.isNotBlank()) return@withContext res
    } catch (_: Exception) {}

    clean
}

private suspend fun generateColabVideo(
    context: Context,
    serverUrl: String,
    trPrompt: String,
    durationSec: Int,
    onProgress: (String) -> Unit
): File? = withContext(Dispatchers.IO) {
    try {
        withContext(Dispatchers.Main) { onProgress("Türkçe komut İngilizceye çevriliyor...") }
        val enPrompt = translateTrToEn(trPrompt)

        withContext(Dispatchers.Main) { onProgress("Google Colab T4 GPU videoyu üretiyor ($enPrompt)...") }
        val payload = JSONObject().apply {
            put("prompt", enPrompt)
            put("seconds", durationSec)
        }.toString()

        val conn = (URL("$serverUrl/generate").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            setRequestProperty("Content-Type", "application/json")
            connectTimeout = 300000
            readTimeout = 300000
            doOutput = true
        }
        conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }

        if (conn.responseCode !in 200..299) {
            val err = conn.errorStream?.bufferedReader()?.readText()?.take(120) ?: ""
            withContext(Dispatchers.Main) { onProgress("Sunucu hatası (${conn.responseCode}): $err") }
            return@withContext null
        }

        withContext(Dispatchers.Main) { onProgress("Üretilen video telefona indiriliyor...") }
        val outFile = File(context.cacheDir, "colab_video_${System.currentTimeMillis()}.mp4")
        conn.inputStream.use { i -> FileOutputStream(outFile).use { o -> i.copyTo(o) } }
        if (outFile.exists() && outFile.length() > 1000) outFile else null
    } catch (e: Exception) {
        withContext(Dispatchers.Main) { onProgress("Bağlantı hatası: Colab sekmesinin açık olduğundan emin ol. (${e.message})") }
        null
    }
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
