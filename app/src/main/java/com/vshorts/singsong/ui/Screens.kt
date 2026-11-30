package com.vshorts.singsong.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import android.widget.Toast
import android.view.WindowManager
import android.app.Activity
import com.vshorts.singsong.AudioData
import com.vshorts.singsong.Studio
import com.vshorts.singsong.audio.Accompaniment
import com.vshorts.singsong.audio.AudioImporter
import com.vshorts.singsong.audio.AudioRecorder
import com.vshorts.singsong.audio.ExportManager
import com.vshorts.singsong.audio.Mixer
import com.vshorts.singsong.audio.PcmPlayer
import com.vshorts.singsong.audio.Pitch
import com.vshorts.singsong.audio.VocalProcessor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

fun formatMs(ms: Long): String {
    val totalSeconds = ms / 1000L
    return "%d:%02d".format(totalSeconds / 60L, totalSeconds % 60L)
}

@Composable
fun AppScreen(title: String, onBack: (() -> Unit)? = null, content: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF0B0B12), Color(0xFF1D1435), Color(0xFF0F172A))))) {
        Column(modifier = Modifier.fillMaxSize().padding(20.dp).verticalScroll(rememberScrollState())) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (onBack != null) { TextButton(onClick = onBack) { Text("Back", color = MaterialTheme.colorScheme.secondary) }; Spacer(Modifier.width(8.dp)) }
                Text(text = title, style = MaterialTheme.typography.headlineSmall, color = Color.White)
            }
            Spacer(Modifier.height(16.dp))
            content()
        }
    }
}

@Composable fun GlassCard(content: @Composable () -> Unit) { Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = Color.White.copy(alpha = 0.06f)) { Box(modifier = Modifier.padding(16.dp)) { content() } } }
@Composable fun PrimaryButton(text: String, enabled: Boolean = true, onClick: () -> Unit) { Button(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(18.dp), colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)) { Text(text, fontWeight = FontWeight.Bold) } }

@Composable
fun SplashScreen(nav: NavController) {
    LaunchedEffect(Unit) { delay(1200); nav.navigate("home") { popUpTo("splash") { inclusive = true } } }
    Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF111827), Color(0xFF4C1D95), Color(0xFF0EA5E9)))), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = "Sing Song", style = MaterialTheme.typography.displayLarge, color = Color.White)
            Spacer(Modifier.height(8.dp))
            Text(text = "100% Automatic Film-Quality Vocals", style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.85f))
        }
    }
}

@Composable
fun HomeScreen(nav: NavController) {
    AppScreen("Sing Song") {
        GlassCard { Column { Text("Create a polished vocal track", style = MaterialTheme.typography.titleLarge, color = Color.White); Spacer(Modifier.height(8.dp)); Text("Zero manual tweaking. We handle the tuning, spatial effects, mixing, and mastering automatically.", color = Color.White.copy(alpha = 0.75f)) } }
        Spacer(Modifier.height(16.dp))
        PrimaryButton("Record Vocals") { nav.navigate("record") }
        Spacer(Modifier.height(12.dp))
        PrimaryButton("Import Audio") { nav.navigate("import") }
        val source = Studio.original
        if (source != null) { Spacer(Modifier.height(16.dp)); GlassCard { Column { Text("Current source: ${Studio.sourceName.ifBlank { "Unknown" }}", color = Color.White); Spacer(Modifier.height(12.dp)); PrimaryButton("Continue to Magic Studio") { nav.navigate("magic") } } } }
    }
}

@Composable
fun RecordScreen(nav: NavController) {
    val context = LocalContext.current
    val activity = context as? Activity
    val recorder = remember { AudioRecorder(context) }
    val player = remember { PcmPlayer() }
    var hasMic by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) }
    var state by remember { mutableStateOf(AudioRecorder.State.IDLE) }
    var recorded by remember { mutableStateOf<AudioData?>(null) }
    var playingPreview by remember { mutableStateOf(false) }
    val amp by recorder.ampFlow.collectAsState()
    val wave by recorder.waveFlow.collectAsState()
    val error by recorder.errorFlow.collectAsState()
    var elapsed by remember { mutableStateOf(0L) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> hasMic = granted }
    LaunchedEffect(state) { while (state == AudioRecorder.State.RECORDING || state == AudioRecorder.State.PAUSED) { elapsed = recorder.elapsedMs; delay(200) } }
    DisposableEffect(state) { if (state == AudioRecorder.State.RECORDING || state == AudioRecorder.State.PAUSED) { activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) } else { activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }; onDispose { activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) } }
    DisposableEffect(Unit) { onDispose { recorder.stop(); player.stop() } }
    AppScreen("Recording Studio", onBack = { nav.popBackStack() }) {
        if (!hasMic) { GlassCard { Column { Text("Microphone permission needed", style = MaterialTheme.typography.titleMedium, color = Color.White); Spacer(Modifier.height(12.dp)); PrimaryButton("Grant Microphone Access") { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) } } } }
        else {
            GlassCard { Column(horizontalAlignment = Alignment.CenterHorizontally) { Text(formatMs(elapsed), style = MaterialTheme.typography.headlineMedium, color = Color.White); Spacer(Modifier.height(8.dp)); androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxWidth().height(120.dp)) { val bars = wave; if (bars.isEmpty()) return@Canvas; val barWidth = size.width / 72f; bars.forEachIndexed { index, value -> val h = value.coerceIn(0.03f, 1f) * size.height; drawRoundRect(color = Color(0xFFA78BFA), topLeft = Offset(index * barWidth, (size.height - h) / 2f), size = Size(barWidth * 0.6f, h), cornerRadius = CornerRadius(6f, 6f)) } }; Spacer(Modifier.height(8.dp)); Text("Input level: ${(amp * 100).toInt()}%", color = Color.White.copy(alpha = 0.8f)); if (error != null) { Spacer(Modifier.height(8.dp)); Text("Recording Error: $error", color = Color(0xFFFF5252), style = MaterialTheme.typography.bodyMedium) } } }
            Spacer(Modifier.height(16.dp))
            if (state == AudioRecorder.State.IDLE) { PrimaryButton("Start Recording") { if (recorder.start()) { recorded = null; playingPreview = false; state = AudioRecorder.State.RECORDING } } }
            else { PrimaryButton("Stop") { val audio = recorder.stop(); state = AudioRecorder.State.IDLE; if (audio != null) { recorded = audio; Studio.original = audio; Studio.sourceName = "Recording ${formatMs(audio.durationMs)}" } } }
            if (state == AudioRecorder.State.RECORDING) { Spacer(Modifier.height(8.dp)); PrimaryButton("Pause") { recorder.pause(); state = AudioRecorder.State.PAUSED } }
            if (state == AudioRecorder.State.PAUSED) { Spacer(Modifier.height(8.dp)); PrimaryButton("Resume") { recorder.resume(); state = AudioRecorder.State.RECORDING } }
            if (state == AudioRecorder.State.IDLE && recorded != null) { Spacer(Modifier.height(16.dp)); GlassCard { Column { Text("Recording ready", style = MaterialTheme.typography.titleMedium, color = Color.White); Spacer(Modifier.height(12.dp)); PrimaryButton(if (playingPreview) "Stop Preview" else "Play Preview") { val data = recorded ?: return@PrimaryButton; if (playingPreview) { player.stop(); playingPreview = false } else { player.onFinished = { playingPreview = false }; player.play(data, 0L); playingPreview = true } }; Spacer(Modifier.height(8.dp)); PrimaryButton("Continue to Magic Studio") { player.stop(); nav.navigate("magic") } } } }
        }
    }
}

@Composable
fun ImportScreen(nav: NavController) {
    val context = LocalContext.current; val scope = rememberCoroutineScope(); var busy by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri == null) return@rememberLauncherForActivityResult; busy = true; scope.launch { val audio = withContext(Dispatchers.IO) { AudioImporter.decode(context, uri) }; val name = withContext(Dispatchers.IO) { AudioImporter.getDisplayName(context, uri) }; busy = false; if (audio != null) { Studio.original = audio; Studio.sourceName = name; nav.navigate("magic") } else { Toast.makeText(context, "Could not decode this audio file.", Toast.LENGTH_LONG).show() } } }
    AppScreen("Import Audio", onBack = { nav.popBackStack() }) { GlassCard { Column { Text("Choose an audio file", style = MaterialTheme.typography.titleMedium, color = Color.White); Spacer(Modifier.height(12.dp)); if (busy) { CircularProgressIndicator(); Spacer(Modifier.height(8.dp)) }; PrimaryButton("Open File Picker", enabled = !busy) { launcher.launch(arrayOf("audio/*", "application/octet-stream")) } } } }
}

@Composable
fun MagicScreen(nav: NavController) {
    val scope = rememberCoroutineScope()
    var stage by remember { mutableStateOf("Ready") }
    var progress by remember { mutableStateOf(0f) }
    var isProcessing by remember { mutableStateOf(false) }

    AppScreen("Film Master Studio", onBack = { nav.popBackStack() }) {
        GlassCard {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("One-Tap Cinematic Mastering", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                Spacer(Modifier.height(16.dp))
                Text("Your voice will be preserved 100%, while adding lush reverb, stereo width, and automatic film-grade accompaniment.", color = Color.White.copy(alpha = 0.8f), modifier = Modifier.padding(horizontal = 8.dp))
                Spacer(Modifier.height(24.dp))
                
                if (isProcessing) {
                    LinearProgressIndicator(progress = progress, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(12.dp))
                    Text(stage, color = MaterialTheme.colorScheme.secondary)
                } else {
                    PrimaryButton("Create Film Master", enabled = Studio.original != null) {
                        isProcessing = true
                        scope.launch {
                            val original = Studio.original ?: return@launch
                            
                            stage = "Analyzing Vocal DNA..."
                            progress = 0.1f
                            val analysis = withContext(Dispatchers.Default) { Pitch.analyze(original) }
                            Studio.analysis = analysis
                            
                            stage = "Transparent Tuning & Spatial FX..."
                            progress = 0.3f
                            val processed = withContext(Dispatchers.Default) { VocalProcessor.processFilmVocal(original, analysis) { p, msg -> 
                                scope.launch { progress = 0.3f + p * 0.3f; stage = msg }
                            }}
                            Studio.processed = processed
                            
                            stage = "Generating Cinematic Accompaniment..."
                            progress = 0.7f
                            val music = withContext(Dispatchers.Default) { Accompaniment.generate(original, analysis, Studio.settings) }
                            Studio.music = music
                            
                            stage = "Auto-Mixing & Mastering..."
                            progress = 0.9f
                            val mixed = withContext(Dispatchers.Default) { Mixer.mix(processed, music, Studio.settings) }
                            Studio.mixed = mixed
                            
                            progress = 1f
                            stage = "Done!"
                            delay(500)
                            isProcessing = false
                            nav.navigate("preview")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PreviewScreen(nav: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val player = remember { PcmPlayer() }
    var playing by remember { mutableStateOf(false) }
    var position by remember { mutableStateOf(0L) }
    var saveMessage by remember { mutableStateOf("") }
    val data = Studio.mixed ?: Studio.processed ?: Studio.original
    val duration = data?.durationMs ?: 0L
    LaunchedEffect(playing) { while (playing) { delay(250); position = (position + 250).coerceAtMost(duration) } }
    DisposableEffect(Unit) { onDispose { player.stop() } }
    val doSave: () -> Unit = { scope.launch { val target = Studio.mixed ?: Studio.processed ?: Studio.original; if (target == null) { saveMessage = "Nothing to save yet." } else { saveMessage = "Saving..."; try { val result = ExportManager.saveFinalSong(context, target); Studio.lastSavedUri = result.uri; Studio.savedSongs.add(result.path); saveMessage = "Saved: ${result.path}"; Toast.makeText(context, saveMessage, Toast.LENGTH_LONG).show() } catch (e: Exception) { saveMessage = "Export failed: ${e.message}"; Toast.makeText(context, saveMessage, Toast.LENGTH_LONG).show() } } } }
    AppScreen("Final Preview", onBack = { nav.popBackStack() }) {
        GlassCard {
            Column {
                Text("${formatMs(position)} / ${formatMs(duration)}", color = Color.White.copy(alpha = 0.8f))
                androidx.compose.material3.Slider(value = position.toFloat(), valueRange = 0f..duration.toFloat().coerceAtLeast(1f), onValueChange = { position = it.toLong() }, onValueChangeFinished = { val d = data; if (d != null && playing) { player.play(d, position) } })
                Spacer(Modifier.height(12.dp))
                PrimaryButton(if (playing) "Pause / Stop" else "Play") { val d = data ?: return@PrimaryButton; if (playing) { player.stop(); playing = false } else { player.onFinished = { playing = false; position = 0L }; player.play(d, position); playing = true } }
            }
        }
        Spacer(Modifier.height(16.dp))
        GlassCard {
            Column {
                Text("Save final song", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Spacer(Modifier.height(12.dp))
                PrimaryButton("SAVE SONG") { doSave() }
                if (saveMessage.isNotBlank()) { Spacer(Modifier.height(8.dp)); Text(saveMessage, color = Color.White.copy(alpha = 0.85f)) }
                Spacer(Modifier.height(8.dp))
                PrimaryButton("Share Exported Song", enabled = Studio.lastSavedUri != null) { val uri = Studio.lastSavedUri ?: return@PrimaryButton; val intent = Intent(Intent.ACTION_SEND).apply { type = "audio/wav"; putExtra(Intent.EXTRA_STREAM, uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }; context.startActivity(Intent.createChooser(intent, "Share song")) }
            }
        }
    }
}

@Composable fun LibraryScreen(nav: NavController) { AppScreen("Saved Songs", onBack = { nav.popBackStack() }) { if (Studio.savedSongs.isEmpty()) { GlassCard { Text("No saved songs yet.", color = Color.White) } } else { Studio.savedSongs.forEach { item -> GlassCard { Text(item, color = Color.White) }; Spacer(Modifier.height(8.dp)) } } } }
@Composable fun SettingsScreen(nav: NavController) { AppScreen("Settings", onBack = { nav.popBackStack() }) { GlassCard { Text("100% Automatic Mode Active. No manual adjustments required.", color = Color.White) } } }
