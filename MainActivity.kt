package com.videoai.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
    var prompt by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf("Yazıdan video") }
    var status by remember { mutableStateOf("Bir fikir yaz ve video oluşturmayı dene.") }

    MaterialTheme(colorScheme = darkColorScheme(
        background = Ink, surface = Panel, primary = Purple
    )) {
        Column(
            modifier = Modifier.fillMaxSize()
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
                ModeButton("Yazıdan video", mode == "Yazıdan video", Modifier.weight(1f)) { mode = "Yazıdan video" }
                ModeButton("Fotoğraftan video", mode == "Fotoğraftan video", Modifier.weight(1f)) { mode = "Fotoğraftan video" }
            }
            Spacer(Modifier.height(18.dp))

            Text("Video açıklaması", color = Color.White, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = prompt, onValueChange = { prompt = it },
                modifier = Modifier.fillMaxWidth().height(150.dp),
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
                    status = if (prompt.isBlank()) "Önce videonun nasıl olacağını yaz."
                    else "Arayüz hazır. Gerçek video üretimi için bir AI video servisi henüz bağlanmadı."
                },
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Purple)
            ) {
                Icon(Icons.Default.AutoAwesome, null)
                Spacer(Modifier.width(8.dp))
                Text("Video oluştur", fontWeight = FontWeight.Bold, color = Color(0xFF120D20))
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
                }
            }
            Spacer(Modifier.height(20.dp))
            Text("Video AI • İlk prototip 0.1", color = Color(0xFF777487), fontSize = 12.sp)
        }
    }
}

@Composable
private fun ModeButton(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick, modifier = modifier.height(52.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (selected) Color(0xFF30234F) else Panel,
            contentColor = Color.White
        ),
        border = androidx.compose.foundation.BorderStroke(
            1.dp, if (selected) Purple else Color(0xFF454158)
        )
    ) {
        Text(label, fontSize = 12.sp)
    }
}
