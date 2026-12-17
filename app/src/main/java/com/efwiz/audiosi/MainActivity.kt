package com.efwiz.audiosi

import android.content.Intent
import android.net.Uri
import android.media.MediaPlayer
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        setContent { AudiosiTheme { EditorScreen() } }
    }
}

data class EditorState(
    val title: String = "Новый проект",
    val uri: Uri? = null,
    val durationMs: Int = 0,
    val positionMs: Int = 0,
    val zoom: Float = 1f,
    val gain: Float = 1f,
    val isPlaying: Boolean = false,
    val message: String = "Импортируй аудио, чтобы начать монтаж",
    val selectionStart: Int = 0,
    val selectionEnd: Int = 0
)

class EditorViewModel : ViewModel() {
    var state by mutableStateOf(EditorState())
        private set
    private var player: MediaPlayer? = null
    fun import(uri: Uri, name: String, duration: Int) {
        state = EditorState(title = name, uri = uri, durationMs = duration.coerceAtLeast(1),
            selectionEnd = duration, message = "Файл готов к редактированию")
    }
    fun setMessage(value: String) { state = state.copy(message = value) }
    fun setZoom(value: Float) { state = state.copy(zoom = value.coerceIn(0.5f, 8f)) }
    fun setGain(value: Float) { state = state.copy(gain = value.coerceIn(0f, 2f)) }
    fun select(a: Int, b: Int) { state = state.copy(selectionStart = minOf(a,b), selectionEnd = maxOf(a,b)) }
    fun play(context: android.content.Context) {
        val uri = state.uri ?: return
        try {
            if (state.isPlaying) { player?.pause(); state = state.copy(isPlaying = false); return }
            if (player == null) player = MediaPlayer().apply {
                setDataSource(context, uri)
                setOnCompletionListener { state = state.copy(isPlaying = false, positionMs = 0) }
                prepare()
            }
            player?.start()
            state = state.copy(isPlaying = true)
        } catch (e: Exception) { state = state.copy(message = "Не удалось воспроизвести: ${e.localizedMessage}") }
    }
    fun stop() { player?.release(); player = null; state = state.copy(isPlaying = false, positionMs = 0) }
    override fun onCleared() { stop() }
}

@Composable
fun AudiosiTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val scheme = if (android.os.Build.VERSION.SDK_INT >= 31) dynamicDarkColorScheme(context) else darkColorScheme()
    MaterialTheme(colorScheme = scheme, content = content)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(vm: EditorViewModel = androidx.lifecycle.viewmodel.compose.viewModel()) {
    val context = LocalContext.current
    val s = vm.state
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            val name = uri.lastPathSegment?.substringAfterLast('/') ?: "Аудиофайл"
            viewModelImport(context, vm, uri, name)
        }
    }
    Scaffold(
        topBar = { TopAppBar(title = { Column { Text("audiosi", fontWeight = FontWeight.Bold); Text(s.title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) } },
            actions = { IconButton(onClick = { picker.launch(arrayOf("audio/*", "video/*")) }) { Icon(Icons.Default.FileOpen, "Импорт") } }) },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(selected = true, onClick = {}, icon = { Icon(Icons.Default.GraphicEq, null) }, label = { Text("Монтаж") })
                NavigationBarItem(selected = false, onClick = { vm.setMessage("Эффекты: импортируй файл, чтобы открыть параметры обработки.") }, icon = { Icon(Icons.Default.Tune, null) }, label = { Text("Эффекты") })
                NavigationBarItem(selected = false, onClick = { vm.setMessage("Экспорт: выбери исходный файл и формат.") }, icon = { Icon(Icons.Default.IosShare, null) }, label = { Text("Экспорт") })
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column { Text("Рабочая область", style = MaterialTheme.typography.titleLarge); Text(s.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                FilledTonalIconButton(onClick = { picker.launch(arrayOf("audio/*", "video/*")) }) { Icon(Icons.Default.Add, "Добавить аудио") }
            }
            Card(shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.GraphicEq, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Дорожка 01", fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.weight(1f))
                        Text(if (s.durationMs > 0) formatTime(s.durationMs) else "00:00", style = MaterialTheme.typography.labelMedium)
                    }
                    Waveform(s.zoom, s.selectionStart, s.selectionEnd, s.durationMs, Modifier.fillMaxWidth().height(170.dp)) { a,b -> vm.select(a,b) }
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text(formatTime(s.selectionStart), style = MaterialTheme.typography.labelSmall)
                        Text("Выделение", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Text(formatTime(s.selectionEnd), style = MaterialTheme.typography.labelSmall)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { vm.play(context) }, enabled = s.uri != null) { Icon(if (s.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, "Воспроизвести", modifier = Modifier.size(34.dp)) }
                        IconButton(onClick = { vm.stop() }) { Icon(Icons.Default.Stop, "Стоп") }
                        Spacer(Modifier.weight(1f))
                        Text("Зум", style = MaterialTheme.typography.labelMedium)
                        Slider(value = s.zoom, onValueChange = vm::setZoom, valueRange = .5f..8f, modifier = Modifier.width(120.dp))
                    }
                }
            }
            Text("Быстрые инструменты", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolChip("Обрезать", Icons.Default.ContentCut) { vm.setMessage("Пока доступно выделение фрагмента и предпрослушивание исходника.") }
                ToolChip("Разрезать", Icons.Default.CallSplit) { vm.setMessage("Маркер выделения задаёт предполагаемую точку разреза.") }
                ToolChip("Нормализация", Icons.Default.Equalizer) { vm.setMessage("Пиковая нормализация пока не реализована.") }
            }
            Card(shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) { Text("Громкость", style = MaterialTheme.typography.titleMedium); Spacer(Modifier.weight(1f)); Text("${(s.gain*100).toInt()}%") }
                    Slider(value = s.gain, onValueChange = vm::setGain, valueRange = 0f..2f)
                }
            }
            Spacer(Modifier.weight(1f))
            FilledTonalButton(onClick = { picker.launch(arrayOf("audio/*", "video/*")) }, modifier = Modifier.fillMaxWidth().height(54.dp)) {
                Icon(Icons.Default.LibraryMusic, null); Spacer(Modifier.width(8.dp)); Text("Импортировать аудио")
            }
        }
    }
}

@Composable
fun ToolChip(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, action: () -> Unit) {
    FilledTonalButton(onClick = action, contentPadding = PaddingValues(horizontal = 12.dp)) { Icon(icon, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(5.dp)); Text(label, style = MaterialTheme.typography.labelMedium) }
}

@Composable
fun Waveform(zoom: Float, start: Int, end: Int, duration: Int, modifier: Modifier, onSelect: (Int,Int) -> Unit) {
    val color = MaterialTheme.colorScheme.primary
    val selected = MaterialTheme.colorScheme.tertiary
    var dragX by remember { mutableFloatStateOf(0f) }
    Canvas(modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(20.dp))
        .pointerInput(duration, zoom) { detectDragGestures { change, _ -> dragX = change.position.x; if (duration > 0) { val t = (dragX / size.width).coerceIn(0f,1f); onSelect((t*duration).toInt(), ((t+.15f).coerceAtMost(1f)*duration).toInt()) } } }
        .pointerInput(Unit) { detectTransformGestures { _,_,scale,_ -> } }) {
        val mid = size.height / 2f
        val count = (size.width / 5f).toInt().coerceAtLeast(1)
        val seed = 17
        for (i in 0 until count) {
            val x = i * size.width / count
            val wave = kotlin.math.abs(kotlin.math.sin((i+seed)*.37) * kotlin.math.cos(i*.11)).toFloat()
            val h = (size.height*.08f + wave*size.height*.34f) * (1f + (zoom-1f)*.03f)
            val t = if (duration > 0) i.toFloat() / count * duration.toFloat() else 0f
            val active = t >= start.toFloat() && t <= end.toFloat() && end > start
            drawLine(if (active) selected else color, Offset(x,mid-h), Offset(x,mid+h), strokeWidth=2.2f, cap=StrokeCap.Round)
        }
        drawLine(color.copy(alpha=.35f), Offset(0f,mid), Offset(size.width,mid), 1f)
    }
}

fun viewModelImport(context: android.content.Context, vm: EditorViewModel, uri: Uri, name: String) {
    vm.viewModelScope.launch {
        val duration = withContext(Dispatchers.IO) {
            try { val p = MediaPlayer(); p.setDataSource(context, uri); p.prepare(); val d=p.duration; p.release(); d } catch (_: Exception) { 0 }
        }
        vm.import(uri, name, duration)
    }
}
fun formatTime(ms: Int): String {
    val seconds = (ms.coerceAtLeast(0) / 1000)
    return "%02d:%02d.%02d".format(seconds/60, seconds%60, (ms/10)%100)
}
