package com.videoai.app

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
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
import kotlinx.coroutines.delay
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

    var apiKey by remember { mutableStateOf(prefs.getString("sf_key", "") ?: "") }
    var prompt by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf("Yazıdan video") }
    var imageSize by remember { mutableStateOf("1280x720") }
    var status by remember { mutableStateOf("SiliconFlow API anahtarını gir, sahneyi yaz ve gerçek hareketli videonu üret.") }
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
            Text("SiliconFlow Otomatik Video Motoru", color = Muted, fontSize = 14.sp)
            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = apiKey,
                onValueChange = { apiKey = it.trim(); prefs.edit().putString("sf_key", apiKey).apply() },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                leadingIcon = { Icon(Icons.Default.Key, null, tint = Purple) },
                label = { Text("SiliconFlow API Anahtarı", fontSize = 12.sp) },
                placeholder = { Text("pk-xxxx veya sk-xxxx", fontSize = 13.sp) },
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
            Text("Video formatı", color = Color.White, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ModeButton("Yatay (16:9)", imageSize == "1280x720", Modifier.weight(1f)) { imageSize = "1280x720" }
                ModeButton("Dikey (9:16)", imageSize == "720x1280", Modifier.weight(1f)) { imageSize = "720x1280" }
            }

            Spacer(Modifier.height(14.dp))
            Text("Video açıklaması (İstediğin her şeyi Türkçe yaz)", color = Color.White, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = prompt, onValueChange = { prompt = it },
                modifier = Modifier.fillMaxWidth().height(120.dp),
                placeholder = { Text("Örnek: Gökyüzünde kanat çırparak uçan şahin...") },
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
                    if (apiKey.length < 10) { status = "Lütfen geçerli bir SiliconFlow API anahtarı gir."; return@Button }
                    if (prompt.isBlank()) { status = "Önce videonun nasıl olacağını yaz."; return@Button }
                    if (mode == "Fotoğraftan video" && selectedImageUri == null) { status = "Lütfen önce galeriden bir fotoğraf seç."; return@Button }
                    isLoading = true; videoFile = null
                    scope.launch {
                        val res = generateSiliconFlowVideo(context, apiKey, prompt, imageSize, mode == "Fotoğraftan video", selectedImageUri) { status = it }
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
                    Text("Üretiliyor...", fontWeight = FontWeight.Bold, color = Color(0xFF120D20))
                } else {
                    Icon(Icons.Default.AutoAwesome, null, tint = Color(0xFF120D20))
                    Spacer(Modifier.width(8.dp))
                    Text("Gerçek Video Oluştur", fontWeight = FontWeight.Bold, color = Color(0xFF120D20))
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

private suspend fun generateSiliconFlowVideo(
    context: Context,
    apiKey: String,
    trPrompt: String,
    imageSize: String,
    isPhotoMode: Boolean,
    imageUri: Uri?,
    onProgress: (String) -> Unit
): File? = withContext(Dispatchers.IO) {
    try {
        withContext(Dispatchers.Main) { onProgress("Türkçe komut İngilizceye çevriliyor...") }
        val enPrompt = translateTrToEn(trPrompt)

        val sfHost = "api." + "siliconflow.com"
        val discoveredModels = mutableListOf<String>()

        try {
            withContext(Dispatchers.Main) { onProgress("Hesabındaki aktif video modelleri kontrol ediliyor...") }
            val mConn = (URL("https://$sfHost/v1/models").openConnection() as HttpURLConnection).apply {
                setRequestProperty("Authorization", "Bearer $apiKey")
                connectTimeout = 15000; readTimeout = 15000
            }
            if (mConn.responseCode in 200..299) {
                val mJson = JSONObject(mConn.inputStream.bufferedReader().readText())
                val arr = mJson.optJSONArray("data")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val id = arr.getJSONObject(i).optString("id")
                        val low = id.lowercase()
                        val isVideo = low.contains("t2v") || low.contains("i2v") || low.contains("ti2v") ||
                            low.contains("video") || low.contains("wan") || low.contains("hunyuan") ||
                            low.contains("minimax") || low.contains("mochi") || low.contains("cogvideo")
                        if (isVideo) {
                            if (isPhotoMode && (low.contains("i2v") || low.contains("ti2v"))) {
                                discoveredModels.add(id)
                            } else if (!isPhotoMode && !low.contains("-i2v")) {
                                discoveredModels.add(id)
                            }
                        }
                    }
                }
            }
        } catch (_: Exception) {}

        val fallbackModels = if (isPhotoMode) {
            listOf("Pro/Wan-AI/Wan2.2-I2V-A14B", "Wan-AI/Wan2.2-I2V-A14B", "Wan-AI/Wan2.2-TI2V-5B", "Pro/Wan-AI/Wan2.1-I2V-14B-720P")
        } else {
            listOf("Pro/Wan-AI/Wan2.2-T2V-A14B", "Wan-AI/Wan2.2-T2V-A14B", "Wan-AI/Wan2.2-TI2V-5B", "Pro/Wan-AI/Wan2.1-T2V-14B", "MiniMaxAI/MiniMax-H3")
        }

        val modelsToTry = (discoveredModels + fallbackModels).distinct()

        var imageBase64: String? = null
        if (isPhotoMode && imageUri != null) {
            withContext(Dispatchers.Main) { onProgress("Fotoğraf hazırlanıyor...") }
            val bytes = context.contentResolver.openInputStream(imageUri)?.use { it.readBytes() }
                ?: return@withContext null
            imageBase64 = "data:image/jpeg;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
        }

        var lastError = "Aktif video modeli bulunamadı"
        var requestId = ""

        for (modelName in modelsToTry) {
            val payloadObj = JSONObject().apply {
                put("model", modelName)
                put("prompt", enPrompt)
                put("image_size", imageSize)
                if (imageBase64 != null) put("image", imageBase64)
            }

            withContext(Dispatchers.Main) { onProgress("Video başlatılıyor: $modelName ($enPrompt)...") }
            val submitConn = (URL("https://$sfHost/v1/video/submit").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Authorization", "Bearer $apiKey")
                setRequestProperty("Content-Type", "application/json")
                connectTimeout = 30000; readTimeout = 30000; doOutput = true
            }
            submitConn.outputStream.use { it.write(payloadObj.toString().toByteArray(Charsets.UTF_8)) }

            val submitCode = submitConn.responseCode
            if (submitCode in 200..299) {
                val submitJson = JSONObject(submitConn.inputStream.bufferedReader().readText())
                requestId = submitJson.optString("requestId")
                if (requestId.isNotBlank()) break
            } else {
                val err = submitConn.errorStream?.bufferedReader()?.readText()?.take(140) ?: ""
                lastError = "SiliconFlow ($submitCode) [$modelName]: $err"
                if (submitCode == 401 || submitCode == 402 || submitCode == 403) break
            }
        }

        if (requestId.isBlank()) {
            withContext(Dispatchers.Main) { onProgress(lastError) }
            return@withContext null
        }

        var attempts = 0
        while (attempts < 60) {
            delay(3000)
            attempts++
            withContext(Dispatchers.Main) { onProgress("Gerçek hareketli video işleniyor (${attempts * 3} sn)...") }

            val stPayload = JSONObject().put("requestId", requestId).toString()
            val stConn = (URL("https://$sfHost/v1/video/status").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Authorization", "Bearer $apiKey")
                setRequestProperty("Content-Type", "application/json")
                connectTimeout = 20000; readTimeout = 20000; doOutput = true
            }
            stConn.outputStream.use { it.write(stPayload.toByteArray(Charsets.UTF_8)) }

            if (stConn.responseCode in 200..299) {
                val stJson = JSONObject(stConn.inputStream.bufferedReader().readText())
                val st = stJson.optString("status")
if (st == "Succeed") {
val videos = stJson.optJSONObject("results")?.optJSONArray("videos")
val videoUrl = videos?.optJSONObject(0)?.optString("url") ?: ""
if (videoUrl.isNotBlank()) {
withContext(Dispatchers.Main) { onProgress("Video indiriliyor...") }
val outFile = File(context.cacheDir, "sf_video_${System.currentTimeMillis()}.mp4")
URL(videoUrl).openStream().use { i -> FileOutputStream(outFile).use { o -> i.copyTo(o) } }
if (outFile.exists() && outFile.length() > 1000) return@withContext outFile
}
break
} else if (st == "Failed") {
withContext(Dispatchers.Main) { onProgress("Üretim başarısız: ${stJson.optString("reason")}") }
return@withContext null
}
}
}
withContext(Dispatchers.Main) { onProgress("İşlem zaman aşımına uğradı, tekrar dene.") }
null
} catch (e: Exception) {
withContext(Dispatchers.Main) { onProgress("Hata: ${e.message}") }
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
