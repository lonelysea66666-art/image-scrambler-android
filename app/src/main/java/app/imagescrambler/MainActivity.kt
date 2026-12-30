package app.imagescrambler

import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private const val MAX_IMAGE_PIXELS = 8_000_000

private data class BatchImage(
    val id: Long,
    val name: String,
    val original: Bitmap,
    val current: Bitmap,
    val status: String = "等待处理"
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { MineralWaterScreen() } }
    }
}

@Composable
private fun MineralWaterScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val images = remember { mutableStateListOf<BatchImage>() }
    var busy by remember { mutableStateOf(false) }
    var keyText by remember { mutableStateOf("1.0") }
    var message by remember { mutableStateOf("可一次选择多张混淆图，批量解混淆并保存。") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                busy = true
                var loadedCount = 0
                var failedCount = 0
                for (uri in uris) {
                    try {
                        val pair = withContext(Dispatchers.IO) {
                            val name = context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
                                ?.use { c -> if (c.moveToFirst()) c.getString(0) else null } ?: "image_${System.currentTimeMillis()}.png"
                            val decoded = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                                ?: error("无法读取图片")
                            val oriented = applyExifOrientation(context, uri, decoded)
                            require(oriented.width.toLong() * oriented.height.toLong() <= MAX_IMAGE_PIXELS) {
                                "图片超过 800 万像素，为避免手机内存不足，请先使用原尺寸较小的图片"
                            }
                            name to oriented.copy(Bitmap.Config.ARGB_8888, false)
                        }
                        images.add(BatchImage(System.nanoTime(), pair.first, pair.second, pair.second))
                        loadedCount++
                    } catch (e: Exception) {
                        failedCount++
                    } catch (e: OutOfMemoryError) {
                        failedCount++
                    }
                }
                message = "导入完成：成功 $loadedCount 张，失败 $failedCount 张。"
                busy = false
            }
        }
    }

    fun parsedKey(): Double? = keyText.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 && it <= 1.618 }

    suspend fun processAll(scramble: Boolean) {
        val key = parsedKey()
        if (key == null) {
            message = "密钥范围必须大于 0 且不超过 1.618。默认值为 1.0。"
            return
        }
        if (images.isEmpty()) return
        busy = true
        var success = 0
        var failed = 0
        for (index in images.indices) {
            val item = images[index]
            try {
                val result = withContext(Dispatchers.Default) {
                    val input = item.current
                    val pixels = IntArray(input.width * input.height)
                    input.getPixels(pixels, 0, input.width, 0, 0, input.width, input.height)
                    val mapped = app.imagescrambler.algorithm.GilbertScrambler.transformPixels(
                        pixels, input.width, input.height, scramble, key
                    )
                    Bitmap.createBitmap(input.width, input.height, Bitmap.Config.ARGB_8888).apply {
                        setPixels(mapped, 0, input.width, 0, 0, input.width, input.height)
                    }
                }
                images[index] = item.copy(current = result, status = if (scramble) "混淆完成" else "解混淆完成")
                success++
            } catch (e: Exception) {
                images[index] = item.copy(status = "失败：${e.localizedMessage ?: "处理异常"}")
                failed++
            } catch (e: OutOfMemoryError) {
                images[index] = item.copy(status = "失败：内存不足，请减少批量数量")
                failed++
            }
        }
        message = "批量${if (scramble) "混淆" else "解混淆"}完成：成功 $success 张，失败 $failed 张。密钥 $key。"
        busy = false
    }

    suspend fun saveAll() {
        if (images.isEmpty()) return
        busy = true
        var savedCount = 0
        var failedCount = 0
        for (item in images) {
            try {
                val ok = withContext(Dispatchers.IO) {
                    val baseName = item.name.substringBeforeLast('.', item.name)
                        .replace(Regex("[^A-Za-z0-9_一-龥-]"), "_").take(60)
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, "矿泉水解混淆_${baseName}_${System.currentTimeMillis()}.png")
                        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                        put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/矿泉水解混淆")
                    }
                    val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    if (uri != null) {
                        context.contentResolver.openOutputStream(uri)?.use { item.current.compress(Bitmap.CompressFormat.PNG, 100, it) } ?: false
                    } else false
                }
                if (ok) savedCount++ else failedCount++
            } catch (_: Exception) { failedCount++ }
        }
        message = "保存完成：成功 $savedCount 张，失败 $failedCount 张。保存位置：Pictures/矿泉水解混淆。"
        busy = false
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text("矿泉水解混淆", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text("小番茄 Gilbert 曲线 · 本地离线 · 批量处理", style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(12.dp))
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
            Column(Modifier.padding(12.dp)) {
                Text("算法密钥", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                OutlinedTextField(
                    value = keyText,
                    onValueChange = { keyText = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("0 < key ≤ 1.618") },
                    supportingText = { Text("默认 1.0；需与生成混淆图时的密钥一致。") }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("1.0", "0.666", "0.618", "1.618").forEach { preset ->
                        OutlinedButton(onClick = { keyText = preset }, enabled = !busy) { Text(preset) }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { picker.launch("image/*") }, enabled = !busy, modifier = Modifier.weight(1f)) {
                Text("批量添加图片")
            }
            OutlinedButton(onClick = { images.clear(); message = "已清空列表。" }, enabled = images.isNotEmpty() && !busy) {
                Text("清空")
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { scope.launch { processAll(false) } }, enabled = images.isNotEmpty() && !busy, modifier = Modifier.weight(1f)) {
                Text("批量解混淆")
            }
            OutlinedButton(onClick = { scope.launch { processAll(true) } }, enabled = images.isNotEmpty() && !busy, modifier = Modifier.weight(1f)) {
                Text("批量混淆")
            }
        }
        OutlinedButton(onClick = { scope.launch { saveAll() } }, enabled = images.isNotEmpty() && !busy, modifier = Modifier.fillMaxWidth()) {
            Text("全部保存 PNG")
        }
        Spacer(Modifier.height(8.dp))
        if (busy) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CircularProgressIndicator(Modifier.size(18.dp))
                Text("正在处理，请勿关闭应用…", style = MaterialTheme.typography.bodySmall)
            }
        }
        Text(message, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(8.dp))
        Text("图片列表（${images.size}）", fontWeight = FontWeight.SemiBold)
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(images, key = { _, item -> item.id }) { index, item ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            bitmap = item.current.asImageBitmap(),
                            contentDescription = item.name,
                            modifier = Modifier.size(88.dp),
                            contentScale = ContentScale.Crop
                        )
                        Column(Modifier.weight(1f).padding(start = 10.dp)) {
                            Text(item.name, maxLines = 2, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text("${item.current.width} × ${item.current.height}", style = MaterialTheme.typography.labelSmall)
                            Text(item.status, style = MaterialTheme.typography.labelSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                OutlinedButton(onClick = {
                                    scope.launch { processOne(index, false, parsedKey(), images, { busy = it }, { message = it }) }
                                }, enabled = !busy && parsedKey() != null) { Text("解混淆") }
                                OutlinedButton(onClick = {
                                    scope.launch { processOne(index, true, parsedKey(), images, { busy = it }, { message = it }) }
                                }, enabled = !busy && parsedKey() != null) { Text("混淆") }
                            }
                        }
                    }
                }
            }
        }
        Text("说明：算法只重排像素，不是密码学加密。请尽量使用未裁剪、未缩放、未二次压缩的原始图片；JPEG 压缩可能产生噪点。", style = MaterialTheme.typography.labelSmall)
    }
}

private suspend fun processOne(
    index: Int,
    scramble: Boolean,
    key: Double?,
    images: androidx.compose.runtime.snapshots.SnapshotStateList<BatchImage>,
    setBusy: (Boolean) -> Unit,
    setMessage: (String) -> Unit
) {
    if (key == null || index !in images.indices) return
    setBusy(true)
    try {
        val item = images[index]
        val result = withContext(Dispatchers.Default) {
            val pixels = IntArray(item.current.width * item.current.height)
            item.current.getPixels(pixels, 0, item.current.width, 0, 0, item.current.width, item.current.height)
            val mapped = app.imagescrambler.algorithm.GilbertScrambler.transformPixels(
                pixels, item.current.width, item.current.height, scramble, key
            )
            Bitmap.createBitmap(item.current.width, item.current.height, Bitmap.Config.ARGB_8888).apply {
                setPixels(mapped, 0, item.current.width, 0, 0, item.current.width, item.current.height)
            }
        }
        images[index] = item.copy(current = result, status = if (scramble) "混淆完成" else "解混淆完成")
        setMessage("已处理：${item.name}")
    } catch (e: Exception) {
        setMessage("处理失败：${e.localizedMessage ?: "未知错误"}")
    } finally { setBusy(false) }
}

private fun applyExifOrientation(context: android.content.Context, uri: android.net.Uri, bitmap: Bitmap): Bitmap {
    val orientation = try {
        context.contentResolver.openInputStream(uri)?.use { ExifInterface(it).getAttributeInt(
            ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL
        ) } ?: ExifInterface.ORIENTATION_NORMAL
    } catch (_: Exception) { ExifInterface.ORIENTATION_NORMAL }

    val matrix = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
        else -> return bitmap
    }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
}
