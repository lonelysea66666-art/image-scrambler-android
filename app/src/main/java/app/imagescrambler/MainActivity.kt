package app.imagescrambler

import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { ScramblerScreen() } }
    }
}

@Composable
private fun ScramblerScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var original by remember { mutableStateOf<Bitmap?>(null) }
    var current by remember { mutableStateOf<Bitmap?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("选择一张图片开始。图片只在本机处理。") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                busy = true
                try {
                    val loaded = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                    }
                    if (loaded != null) {
                        original = loaded.copy(Bitmap.Config.ARGB_8888, false)
                        current = original
                        message = "已载入 ${loaded.width} × ${loaded.height}"
                    } else message = "无法读取这张图片。"
                } catch (e: Exception) {
                    message = "读取失败：${e.localizedMessage ?: "未知错误"}"
                } finally { busy = false }
            }
        }
    }

    suspend fun process(scramble: Boolean) {
        val input = current ?: return
        busy = true
        try {
            val result = withContext(Dispatchers.Default) {
                val pixels = IntArray(input.width * input.height)
                input.getPixels(pixels, 0, input.width, 0, 0, input.width, input.height)
                val mapped = app.imagescrambler.algorithm.GilbertScrambler.transformPixels(
                    pixels, input.width, input.height, scramble
                )
                Bitmap.createBitmap(input.width, input.height, Bitmap.Config.ARGB_8888).apply {
                    setPixels(mapped, 0, input.width, 0, 0, input.width, input.height)
                }
            }
            current = result
            message = if (scramble) "混淆完成。建议以 PNG 保存以保持无损。" else "解混淆完成。"
        } catch (e: Exception) {
            message = "处理失败：${e.localizedMessage ?: "未知错误"}"
        } finally { busy = false }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("小番茄混淆", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(6.dp))
        Text("Gilbert 曲线 · 本地离线处理", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(18.dp))
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                val preview = current
                if (preview != null) {
                    Image(
                        bitmap = preview.asImageBitmap(),
                        contentDescription = "当前图片",
                        modifier = Modifier.fillMaxWidth().height(340.dp)
                    )
                } else {
                    Column(Modifier.fillMaxWidth().height(220.dp), verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("尚未选择图片")
                        Text("支持系统相册和文件选择器", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Button(onClick = { picker.launch("image/*") }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
            Text("选择图片")
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { scope.launch { process(true) } },
                enabled = current != null && !busy,
                modifier = Modifier.weight(1f)
            ) { Text("混淆") }
            Button(
                onClick = { scope.launch { process(false) } },
                enabled = current != null && !busy,
                modifier = Modifier.weight(1f)
            ) { Text("解混淆") }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { current = original; message = "已恢复到刚导入的原图。" },
                enabled = original != null && !busy,
                modifier = Modifier.weight(1f)
            ) { Text("恢复原图") }
            OutlinedButton(
                onClick = {
                    val bitmap = current ?: return@OutlinedButton
                    scope.launch {
                        busy = true
                        val saved = withContext(Dispatchers.IO) {
                            val values = ContentValues().apply {
                                put(MediaStore.Images.Media.DISPLAY_NAME, "scrambled_${System.currentTimeMillis()}.png")
                                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/ImageScrambler")
                            }
                            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                            if (uri != null) context.contentResolver.openOutputStream(uri)?.use {
                                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                            } else false
                        }
                        message = if (saved == true) "已保存到 Pictures/ImageScrambler。" else "保存失败，请重试。"
                        busy = false
                    }
                },
                enabled = current != null && !busy,
                modifier = Modifier.weight(1f)
            ) { Text("保存 PNG") }
        }
        Spacer(Modifier.height(14.dp))
        if (busy) CircularProgressIndicator(Modifier.size(28.dp))
        Text(message, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(12.dp))
        Text(
            "提示：这是可逆像素置换，不是强加密。PNG 可保留像素；经 JPEG 压缩、缩放或裁剪后可能无法准确还原。",
            style = MaterialTheme.typography.bodySmall
        )
    }
}
