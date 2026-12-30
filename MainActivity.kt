package com.videoai.app

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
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
    var prompt by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf("Yazıdan video") }
    var durationSec by remember { mutableIntStateOf(10) }
    var status by remember { mutableStateOf("Aklındaki herhangi bir sahneyi Türkçe yaz ve videonu oluştur.") }
    var isLoading by remember { mutableStateOf(false) }
    var videoFile by remember { mutableStateOf<File?>(null) }
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        selectedImageUri = uri
        if (uri != null) status = "Fotoğraf seçildi. Süreyi seçip videoyu oluşturabilirsin."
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
            Text("Hayal et. Yaz. Ücretsiz videoya dönüştür.", color = Muted, fontSize = 14.sp)
            Spacer(Modifier.height(20.dp))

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
            Text("Video süresi seç", color = Color.White, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5, 10, 15, 20).forEach { sec ->
                    ModeButton("${sec} sn", durationSec == sec, Modifier.weight(1f)) { durationSec = sec }
                }
            }

            Spacer(Modifier.height(14.dp))
            Text("Video açıklaması (İstediğin her şeyi Türkçe yaz)", color = Color.White, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = prompt, onValueChange = { prompt = it },
                modifier = Modifier.fillMaxWidth().height(120.dp),
                placeholder = { Text("Aklındaki herhangi bir sahneyi detaylıca yaz...") },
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
                    if (mode == "Yazıdan video" && prompt.isBlank()) { status = "Önce videonun nasıl olacağını yaz."; return@Button }
                    if (mode == "Fotoğraftan video" && selectedImageUri == null) { status = "Lütfen önce bir fotoğraf seç."; return@Button }
                    isLoading = true; videoFile = null
                    scope.launch {
                        val res = createFreeAIVideo(context, prompt, mode == "Fotoğraftan video", selectedImageUri, durationSec) { status = it }
                        isLoading = false
                        if (res != null) { videoFile = res; status = "${durationSec} saniyelik video başarıyla oluşturuldu!" }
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
                    Text("Video oluştur (${durationSec} sn)", fontWeight = FontWeight.Bold, color = Color(0xFF120D20))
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
        border = BorderStroke(1.dp, if (selected) Purple else Color(0xFF454158)),
        contentPadding = PaddingValues(horizontal = 6.dp)
    ) { Text(label, fontSize = 12.sp, maxLines = 1) }
}

private suspend fun translateTrToEn(text: String): String = withContext(Dispatchers.IO) {
    val clean = text.replace("videosu oluştur", "", ignoreCase = true)
        .replace("videosu olustur", "", ignoreCase = true)
        .replace("videosu yap", "", ignoreCase = true)
        .replace("video oluştur", "", ignoreCase = true)
        .replace("video olustur", "", ignoreCase = true)
        .replace("video yap", "", ignoreCase = true)
        .trim().ifBlank { text }
    val q = URLEncoder.encode(clean, "UTF-8").replace("+", "%20")

    try {
        val mmHost = "api." + "mymemory.translated.net"
        val conn = (URL("https://$mmHost/get?q=$q&langpair=tr|en").openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000; readTimeout = 8000
        }
        val json = JSONObject(conn.inputStream.bufferedReader().readText())
        val translated = json.optJSONObject("responseData")?.optString("translatedText", "")?.trim() ?: ""
        if (translated.isNotBlank() && !translated.equals(clean, ignoreCase = true)) {
            return@withContext translated
        }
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

private suspend fun createFreeAIVideo(
    context: Context,
    trPrompt: String,
    isPhotoMode: Boolean,
    imageUri: Uri?,
    durationSec: Int,
    onProgress: (String) -> Unit
): File? = withContext(Dispatchers.IO) {
    try {
        val frames = mutableListOf<Bitmap>()
        if (isPhotoMode && imageUri != null) {
            withContext(Dispatchers.Main) { onProgress("Fotoğraf işleniyor...") }
            val bmp = context.contentResolver.openInputStream(imageUri)?.use { BitmapFactory.decodeStream(it) }
                ?: return@withContext null
            frames.add(bmp)
        } else {
            withContext(Dispatchers.Main) { onProgress("Yazın yapay zeka için çevriliyor...") }
            val enPrompt = translateTrToEn(trPrompt)
            val host = "image." + "pollinations.ai"
            val sceneCount = if (durationSec >= 15) 5 else if (durationSec >= 10) 4 else 3
            val cameraStyles = listOf(
                "wide establishing shot, cinematic lighting, photorealistic, 8k",
                "dynamic action angle, motion blur, cinematic film still, 8k",
                "medium tracking shot, dramatic atmosphere, hyperrealistic, 8k",
                "close up detailed perspective, rich textures, 8k",
                "epic sweeping final shot, golden lighting, masterpiece, 8k"
            )
            for (idx in 0 until sceneCount) {
                withContext(Dispatchers.Main) { onProgress("Sahne ${idx + 1}/$sceneCount çiziliyor ($enPrompt)...") }
                val style = cameraStyles[idx % cameraStyles.size]
                val scenePrompt = "$enPrompt, main focus on $enPrompt, $style"
                val q = URLEncoder.encode(scenePrompt, "UTF-8").replace("+", "%20")
                val seed = (1000..999999).random()
                val conn = (URL("https://$host/prompt/$q?width=720&height=480&nologo=true&seed=$seed").openConnection() as HttpURLConnection).apply {
                    setRequestProperty("User-Agent", "Mozilla/5.0 (Android)")
                    connectTimeout = 60000; readTimeout = 60000
                }
                if (conn.responseCode in 200..299) {
                    val bmp = conn.inputStream.use { BitmapFactory.decodeStream(it) }
                    if (bmp != null) frames.add(bmp)
                }
            }
            if (frames.isEmpty()) {
                withContext(Dispatchers.Main) { onProgress("Görsel sunucusu geçici olarak meşgul, birkaç saniye sonra tekrar dene.") }
                return@withContext null
            }
        }

        withContext(Dispatchers.Main) { onProgress("$durationSec saniyelik MP4 video oluşturuluyor...") }
        val outFile = File(context.cacheDir, "video_ai_${System.currentTimeMillis()}.mp4")
        encodeBitmapsToMp4(frames, durationSec, outFile)
        if (outFile.exists() && outFile.length() > 1000) outFile else null
    } catch (e: Exception) {
        withContext(Dispatchers.Main) { onProgress("Hata oluştu: ${e.message}") }
        null
    }
}

private fun encodeBitmapsToMp4(bitmaps: List<Bitmap>, durationSec: Int, outFile: File) {
    val width = 640
    val height = 480
    val fps = 24
    val totalFrames = durationSec * fps
    val framesPerScene = (totalFrames / bitmaps.size).coerceAtLeast(24)

    val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
        setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
        setInteger(MediaFormat.KEY_BIT_RATE, 2500000)
        setInteger(MediaFormat.KEY_FRAME_RATE, fps)
        setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
    }

    val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
    codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
    val surface = codec.createInputSurface()
    codec.start()

    val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
    var trackIndex = -1
    var muxerStarted = false
    val bufferInfo = MediaCodec.BufferInfo()
    val paint = Paint(Paint.FILTER_BITMAP_FLAG)

    for (frame in 0..totalFrames) {
        if (frame < totalFrames) {
            val sceneIdx = (frame / framesPerScene).coerceAtMost(bitmaps.size - 1)
            val localProgress = (frame % framesPerScene).toFloat() / framesPerScene.toFloat()
            val src = bitmaps[sceneIdx]

            val canvas: Canvas = surface.lockCanvas(null)
            val scale = if (sceneIdx % 2 == 0) 1.0f + (0.16f * localProgress) else 1.16f - (0.16f * localProgress)
            val scaledW = width * scale
            val scaledH = height * scale
            val dx = -(scaledW - width) * localProgress
            val dy = -(scaledH - height) * 0.5f
            paint.alpha = 255
            canvas.drawBitmap(src, null, RectF(dx, dy, dx + scaledW, dy + scaledH), paint)

            if (sceneIdx + 1 < bitmaps.size && localProgress > 0.78f) {
                val fadeAlpha = (((localProgress - 0.78f) / 0.22f) * 255).toInt().coerceIn(0, 255)
                paint.alpha = fadeAlpha
                canvas.drawBitmap(bitmaps[sceneIdx + 1], null, RectF(0f, 0f, width.toFloat(), height.toFloat()), paint)
            }
            surface.unlockCanvasAndPost(canvas)
        } else {
            codec.signalEndOfInputStream()
        }

        while (true) {
            val status = codec.dequeueOutputBuffer(bufferInfo, 10000)
if (status == MediaCodec.INFO_TRY_AGAIN_LATER) {
if (frame < totalFrames) break
} else if (status == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
trackIndex = muxer.addTrack(codec.outputFormat)
muxer.start()
muxerStarted = true
} else if (status >= 0) {
val encodedData = codec.getOutputBuffer(status) ?: continue
if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) bufferInfo.size = 0
if (bufferInfo.size > 0 && muxerStarted) {
bufferInfo.presentationTimeUs = (frame * 1_000_000L) / fps
encodedData.position(bufferInfo.offset)
encodedData.limit(bufferInfo.offset + bufferInfo.size)
muxer.writeSampleData(trackIndex, encodedData, bufferInfo)
}
codec.releaseOutputBuffer(status, false)
if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
}
}
}
codec.stop()
codec.release()
if (muxerStarted) {
muxer.stop()
muxer.release()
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
