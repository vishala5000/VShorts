package com.vshorts.singsong.ui

import android.Manifest
import android.view.WindowManager
import android.app.Activity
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
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
fun AppScreen(
    title: String,
    onBack: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF0B0B12),
                        Color(0xFF1D1435),
                        Color(0xFF0F172A)
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onBack != null) {
                    TextButton(onClick = onBack) {
                        Text("Back", color = MaterialTheme.colorScheme.secondary)
                    }
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White
                )
            }
            Spacer(Modifier.height(16.dp))
            content()
        }
    }
}

@Composable
fun GlassCard(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = Color.White.copy(alpha = 0.06f)
    ) {
        Box(modifier = Modifier.padding(16.dp)) {
            content()
        }
    }
}

@Composable
fun PrimaryButton(
    text: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp),
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
    ) {
        Text(text, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun LabeledSlider(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.8f),
            style = MaterialTheme.typography.bodyMedium
        )
        Slider(
            value = value,
            onValueChange = onValueChange
        )
    }
}

@Composable
fun SplashScreen(nav: NavController) {
    LaunchedEffect(Unit) {
        delay(1200)
        nav.navigate("home") {
            popUpTo("splash") { inclusive = true }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF111827),
                        Color(0xFF4C1D95),
                        Color(0xFF0EA5E9)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Sing Song",
                style = MaterialTheme.typography.displayLarge,
                color = Color.White
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Studio vocals. Intelligent music. One tap.",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White.copy(alpha = 0.85f)
            )
        }
    }
}

@Composable
fun HomeScreen(nav: NavController) {
    AppScreen("Sing Song") {
        GlassCard {
            Column {
                Text("Create a polished vocal track", style = MaterialTheme.typography.titleLarge, color = Color.White)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Record vocals or import an existing audio file, then process, generate accompaniment, mix, and save.",
                    color = Color.White.copy(alpha = 0.75f)
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        PrimaryButton("Record Vocals") { nav.navigate("record") }
        Spacer(Modifier.height(12.dp))
        PrimaryButton("Import Audio") { nav.navigate("import") }
        Spacer(Modifier.height(12.dp))
        PrimaryButton("Library") { nav.navigate("library") }
        Spacer(Modifier.height(12.dp))
        PrimaryButton("Settings") { nav.navigate("settings") }

        val source = Studio.original
        if (source != null) {
            Spacer(Modifier.height(16.dp))
            GlassCard {
                Column {
                    Text("Current source", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    Spacer(Modifier.height(6.dp))
                    Text("Name: ${Studio.sourceName.ifBlank { "Unknown" }}", color = Color.White.copy(alpha = 0.8f))
                    Text("Duration: ${formatMs(source.durationMs)}", color = Color.White.copy(alpha = 0.8f))
                    Text("Sample rate: ${source.sampleRate} Hz", color = Color.White.copy(alpha = 0.8f))
                    Spacer(Modifier.height(12.dp))
                    PrimaryButton("Continue to Analysis") { nav.navigate("analysis") }
                }
            }
        }
    }
}

@Composable
fun RecordScreen(nav: NavController) {
    val context = LocalContext.current
    val activity = context as? Activity
    val recorder = remember { AudioRecorder(context) }
    val player = remember { PcmPlayer() }
    val scope = rememberCoroutineScope()

    var hasMic by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }

    var state by remember { mutableStateOf(AudioRecorder.State.IDLE) }
    var recorded by remember { mutableStateOf<AudioData?>(null) }
    var playingPreview by remember { mutableStateOf(false) }

    val amp by recorder.ampFlow.collectAsState()
    val error by recorder.errorFlow.collectAsState()
    val wave by recorder.waveFlow.collectAsState()
    var elapsed by remember { mutableStateOf(0L) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMic = granted
        if (!granted) {
            Toast.makeText(context, "Microphone permission is required to record vocals.", Toast.LENGTH_LONG).show()
        }
    }

    LaunchedEffect(state) {
        while (state == AudioRecorder.State.RECORDING || state == AudioRecorder.State.PAUSED) {
            elapsed = recorder.elapsedMs
            delay(200)
        }
    }

    
    DisposableEffect(state) {
        if (state == AudioRecorder.State.RECORDING || state == AudioRecorder.State.PAUSED) {
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            recorder.stop()
            player.stop()
        }
    }

    AppScreen("Recording Studio", onBack = { nav.popBackStack() }) {
        if (!hasMic) {
            GlassCard {
                Column {
                    Text("Microphone permission needed", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Sing Song uses the microphone only to record your vocals. No other sensitive permissions are required.",
                        color = Color.White.copy(alpha = 0.75f)
                    )
                    Spacer(Modifier.height(12.dp))
                    PrimaryButton("Grant Microphone Access") {
                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
            }
        } else {
            GlassCard {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(formatMs(elapsed), style = MaterialTheme.typography.headlineMedium, color = Color.White)
                    Spacer(Modifier.height(8.dp))

                    androidx.compose.foundation.Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                    ) {
                        val bars = wave
                        if (bars.isEmpty()) return@Canvas
                        val barWidth = size.width / 72f
                        bars.forEachIndexed { index, value ->
                            val h = value.coerceIn(0.03f, 1f) * size.height
                            drawRoundRect(
                                color = Color(0xFFA78BFA),
                                topLeft = Offset(index * barWidth, (size.height - h) / 2f),
                                size = Size(barWidth * 0.6f, h),
                                cornerRadius = CornerRadius(6f, 6f)
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Text("Input level: ${(amp * 100).toInt()}%", color = Color.White.copy(alpha = 0.8f))

            if (error != null) {
                Spacer(Modifier.height(8.dp))
                Text("Recording Error: $error", color = Color(0xFFFF5252), style = MaterialTheme.typography.bodyMedium)
            }

                }
            }

            Spacer(Modifier.height(16.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (state == AudioRecorder.State.IDLE) {
                    PrimaryButton("Start Recording") {
                        if (recorder.start()) {
                            recorded = null
                            playingPreview = false
                            state = AudioRecorder.State.RECORDING
                        } else {
                            Toast.makeText(context, "Recorder failed to start.", Toast.LENGTH_SHORT).show()
                        }
                    }
                } else {
                    PrimaryButton("Stop") {
                        val audio = recorder.stop()
                        state = AudioRecorder.State.IDLE
                        if (audio != null) {
                            recorded = audio
                            Studio.original = audio
                            Studio.processed = null
                            Studio.music = null
                            Studio.mixed = null
                            Studio.analysis = null
                            Studio.sourceName = "Recording ${formatMs(audio.durationMs)}"
                        }
                    }
                }
            }

            if (state == AudioRecorder.State.RECORDING) {
                Spacer(Modifier.height(8.dp))
                PrimaryButton("Pause") {
                    recorder.pause()
                    state = AudioRecorder.State.PAUSED
                }
            }

            if (state == AudioRecorder.State.PAUSED) {
                Spacer(Modifier.height(8.dp))
                PrimaryButton("Resume") {
                    recorder.resume()
                    state = AudioRecorder.State.RECORDING
                }
            }

            if (state != AudioRecorder.State.IDLE) {
                Spacer(Modifier.height(8.dp))
                PrimaryButton("Cancel Recording") {
                    recorder.stop()
                    state = AudioRecorder.State.IDLE
                    recorded = null
                    elapsed = 0L
                }
            }

            if (state == AudioRecorder.State.IDLE && recorded != null) {
                Spacer(Modifier.height(16.dp))
                GlassCard {
                    Column {
                        Text("Recording ready", style = MaterialTheme.typography.titleMedium, color = Color.White)
                        Spacer(Modifier.height(8.dp))
                        Text("Duration: ${formatMs(recorded?.durationMs ?: 0L)}", color = Color.White.copy(alpha = 0.8f))
                        Spacer(Modifier.height(12.dp))
                        PrimaryButton(if (playingPreview) "Stop Preview" else "Play Preview") {
                            val data = recorded ?: return@PrimaryButton
                            if (playingPreview) {
                                player.stop()
                                playingPreview = false
                            } else {
                                player.onFinished = { playingPreview = false }
                                player.play(data, 0L)
                                playingPreview = true
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        PrimaryButton("Continue to Analysis") {
                            player.stop()
                            nav.navigate("analysis")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ImportScreen(nav: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            val audio = withContext(Dispatchers.IO) {
                AudioImporter.decode(context, uri)
            }
            val name = withContext(Dispatchers.IO) {
                AudioImporter.getDisplayName(context, uri)
            }
            busy = false
            if (audio != null) {
                Studio.original = audio
                Studio.processed = null
                Studio.music = null
                Studio.mixed = null
                Studio.analysis = null
                Studio.sourceName = name
                nav.navigate("analysis")
            } else {
                Toast.makeText(context, "Could not decode this audio file.", Toast.LENGTH_LONG).show()
            }
        }
    }

    AppScreen("Import Audio", onBack = { nav.popBackStack() }) {
        GlassCard {
            Column {
                Text("Choose an audio file", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Supported decoding depends on Android codecs, typically MP3, AAC, M4A, OGG, Opus, FLAC, and WAV.",
                    color = Color.White.copy(alpha = 0.75f)
                )
                Spacer(Modifier.height(12.dp))
                if (busy) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(8.dp))
                }
                PrimaryButton("Open File Picker", enabled = !busy) {
                    launcher.launch(arrayOf("audio/*", "application/octet-stream"))
                }
            }
        }
    }
}

@Composable
fun AnalysisScreen(nav: NavController) {
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val original = Studio.original
        if (original != null && Studio.analysis == null) {
            busy = true
            Studio.analysis = withContext(Dispatchers.Default) {
                Pitch.analyze(original)
            }
            busy = false
        }
    }

    AppScreen("Vocal Analysis", onBack = { nav.popBackStack() }) {
        val original = Studio.original
        val analysis = Studio.analysis

        if (original == null) {
            GlassCard {
                Text("No audio loaded. Record or import audio first.", color = Color.White)
            }
            return@AppScreen
        }

        GlassCard {
            Column {
                Text("Source: ${Studio.sourceName.ifBlank { "Unknown" }}", color = Color.White.copy(alpha = 0.85f))
                Text("Duration: ${formatMs(original.durationMs)}", color = Color.White.copy(alpha = 0.85f))
                Spacer(Modifier.height(12.dp))

                if (busy) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(8.dp))
                    Text("Analyzing pitch, key, tempo, and energy...", color = Color.White.copy(alpha = 0.7f))
                } else if (analysis != null) {
                    Text("Key: ${analysis.keyName}", color = Color.White)
                    Text("Tempo: ${analysis.bpm} BPM", color = Color.White)
                    Text("Average pitch: ${analysis.avgPitchHz.toInt()} Hz", color = Color.White)
                    Text("Energy: ${(analysis.energy * 100).toInt()}%", color = Color.White)
                    Text("Mood: ${analysis.mood}", color = Color.White)
                } else {
                    Text("Analysis unavailable.", color = Color.White)
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        PrimaryButton("Continue to Auto-Tune", enabled = analysis != null && !busy) {
            nav.navigate("autotune")
        }
    }
}

@Composable
fun AutoTuneScreen(nav: NavController) {
    val scope = rememberCoroutineScope()
    val keyNames = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

    var keyIndex by remember { mutableStateOf(Studio.settings.keyIndex) }
    var scaleIndex by remember { mutableStateOf(Studio.settings.scaleIndex) }
    var correction by remember { mutableStateOf(Studio.settings.correction) }
    var aggressive by remember { mutableStateOf(Studio.settings.aggressive) }

    var running by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0f) }
    var status by remember { mutableStateOf("Ready") }

    AppScreen("Auto-Tune & Vocal FX", onBack = { nav.popBackStack() }) {
        GlassCard {
            Column {
                Text("Key: ${keyNames[keyIndex]}", color = Color.White)
                Slider(
                    value = keyIndex.toFloat(),
                    valueRange = 0f..11f,
                    steps = 10,
                    onValueChange = {
                        keyIndex = it.toInt()
                        Studio.settings = Studio.settings.copy(keyIndex = keyIndex)
                    }
                )

                Text("Scale: ${if (scaleIndex == 0) "Major" else "Minor"}", color = Color.White)
                Slider(
                    value = scaleIndex.toFloat(),
                    valueRange = 0f..1f,
                    steps = 0,
                    onValueChange = {
                        scaleIndex = it.toInt()
                        Studio.settings = Studio.settings.copy(scaleIndex = scaleIndex)
                    }
                )

                LabeledSlider("Correction strength", correction) {
                    correction = it
                    Studio.settings = Studio.settings.copy(correction = correction)
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Aggressive tuning", color = Color.White)
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = aggressive,
                        onCheckedChange = {
                            aggressive = it
                            Studio.settings = Studio.settings.copy(aggressive = aggressive)
                        }
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        if (running) {
            LinearProgressIndicator(
                progress = progress,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Text(status, color = Color.White.copy(alpha = 0.8f))
            Spacer(Modifier.height(16.dp))
        }

        PrimaryButton("Process Vocals", enabled = !running && Studio.original != null) {
            val original = Studio.original ?: return@PrimaryButton
            running = true
            progress = 0f
            status = "Starting"

            scope.launch {
                val processed = withContext(Dispatchers.Default) {
                    VocalProcessor.process(original, Studio.settings) { p, msg ->
                        scope.launch {
                            progress = p
                            status = msg
                        }
                    }
                }
                Studio.processed = processed
                running = false
                nav.navigate("music")
            }
        }
    }
}

@Composable
fun MusicScreen(nav: NavController) {
    val scope = rememberCoroutineScope()
    var running by remember { mutableStateOf(false) }
    var musicVolume by remember { mutableStateOf(Studio.settings.musicVolume) }

    AppScreen("Intelligent Accompaniment", onBack = { nav.popBackStack() }) {
        val analysis = Studio.analysis

        GlassCard {
            Column {
                if (analysis == null) {
                    Text("No analysis available. Go back and analyze audio first.", color = Color.White)
                } else {
                    Text("Generated accompaniment is based on:", color = Color.White.copy(alpha = 0.8f))
                    Spacer(Modifier.height(8.dp))
                    Text("Key: ${analysis.keyName}", color = Color.White)
                    Text("Tempo: ${analysis.bpm} BPM", color = Color.White)
                    Text("Mood: ${analysis.mood}", color = Color.White)
                    Text("Vocal envelope ducking: enabled", color = Color.White)
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        GlassCard {
            LabeledSlider("Music volume", musicVolume) {
                musicVolume = it
                Studio.settings = Studio.settings.copy(musicVolume = musicVolume)
            }
        }

        Spacer(Modifier.height(16.dp))

        if (running) {
            CircularProgressIndicator()
            Spacer(Modifier.height(8.dp))
            Text("Generating accompaniment...", color = Color.White.copy(alpha = 0.8f))
            Spacer(Modifier.height(16.dp))
        }

        PrimaryButton(
            text = if (Studio.music == null) "Generate Accompaniment" else "Regenerate Accompaniment",
            enabled = !running && Studio.original != null && analysis != null
        ) {
            val original = Studio.original ?: return@PrimaryButton
            val analysisValue = Studio.analysis ?: return@PrimaryButton
            running = true
            scope.launch {
                val music = withContext(Dispatchers.Default) {
                    Accompaniment.generate(original, analysisValue, Studio.settings)
                }
                Studio.music = music
                running = false
                nav.navigate("mix")
            }
        }
    }
}

@Composable
fun MixScreen(nav: NavController) {
    val scope = rememberCoroutineScope()
    var running by remember { mutableStateOf(false) }

    var vocalVolume by remember { mutableStateOf(Studio.settings.vocalVolume) }
    var musicVolume by remember { mutableStateOf(Studio.settings.musicVolume) }
    var width by remember { mutableStateOf(Studio.settings.width) }
    var loudness by remember { mutableStateOf(Studio.settings.loudness) }

    AppScreen("Mixing & Mastering", onBack = { nav.popBackStack() }) {
        GlassCard {
            Column {
                LabeledSlider("Vocal volume", vocalVolume) {
                    vocalVolume = it
                    Studio.settings = Studio.settings.copy(vocalVolume = vocalVolume)
                }
                LabeledSlider("Music volume", musicVolume) {
                    musicVolume = it
                    Studio.settings = Studio.settings.copy(musicVolume = musicVolume)
                }
                LabeledSlider("Stereo width", width) {
                    width = it
                    Studio.settings = Studio.settings.copy(width = width)
                }
                LabeledSlider("Final loudness", loudness) {
                    loudness = it
                    Studio.settings = Studio.settings.copy(loudness = loudness)
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        if (running) {
            CircularProgressIndicator()
            Spacer(Modifier.height(8.dp))
            Text("Mixing and mastering...", color = Color.White.copy(alpha = 0.8f))
            Spacer(Modifier.height(16.dp))
        }

        PrimaryButton("Mix & Master", enabled = !running && Studio.music != null) {
            val vocal = Studio.processed ?: Studio.original ?: return@PrimaryButton
            val music = Studio.music ?: return@PrimaryButton
            running = true
            scope.launch {
                val mixed = withContext(Dispatchers.Default) {
                    Mixer.mix(vocal, music, Studio.settings)
                }
                Studio.mixed = mixed
                running = false
                nav.navigate("preview")
            }
        }
    }
}

@Composable
fun PreviewScreen(nav: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val player = remember { PcmPlayer() }

    var selected by remember { mutableStateOf(2) }
    var playing by remember { mutableStateOf(false) }
    var position by remember { mutableStateOf(0L) }
    var saveMessage by remember { mutableStateOf("") }

    val data: AudioData? = when (selected) {
        0 -> Studio.original
        1 -> Studio.processed ?: Studio.original
        2 -> Studio.mixed ?: Studio.processed ?: Studio.original
        else -> null
    }

    val duration = data?.durationMs ?: 0L

    LaunchedEffect(playing) {
        while (playing) {
            delay(250)
            position = (position + 250).coerceAtMost(duration)
        }
    }

    
    DisposableEffect(state) {
        if (state == AudioRecorder.State.RECORDING || state == AudioRecorder.State.PAUSED) {
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            player.stop()
        }
    }

    val doSave: () -> Unit = {
        scope.launch {
            val target = Studio.mixed ?: Studio.processed ?: Studio.original
            if (target == null) {
                saveMessage = "Nothing to save yet."
            } else {
                saveMessage = "Saving..."
                try {
                    val result = ExportManager.saveFinalSong(context, target)
                    Studio.lastSavedUri = result.uri
                    Studio.savedSongs.add(result.path)
                    saveMessage = "Saved: ${result.path}"
                    Toast.makeText(context, saveMessage, Toast.LENGTH_LONG).show()
                } catch (e: Exception) {
                    saveMessage = "Export failed: ${e.message}"
                    Toast.makeText(context, saveMessage, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val storageLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            doSave()
        } else {
            saveMessage = "Storage permission denied. Export cannot write to Downloads on this Android version."
            Toast.makeText(context, saveMessage, Toast.LENGTH_LONG).show()
        }
    }

    AppScreen("Final Preview", onBack = { nav.popBackStack() }) {
        GlassCard {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = {
                        selected = 0
                        player.stop()
                        playing = false
                        position = 0L
                    }) {
                        Text("Original", color = if (selected == 0) MaterialTheme.colorScheme.primary else Color.White)
                    }
                    TextButton(onClick = {
                        selected = 1
                        player.stop()
                        playing = false
                        position = 0L
                    }) {
                        Text("Processed", color = if (selected == 1) MaterialTheme.colorScheme.primary else Color.White)
                    }
                    TextButton(onClick = {
                        selected = 2
                        player.stop()
                        playing = false
                        position = 0L
                    }) {
                        Text("Final Mix", color = if (selected == 2) MaterialTheme.colorScheme.primary else Color.White)
                    }
                }

                Spacer(Modifier.height(12.dp))

                Text("${formatMs(position)} / ${formatMs(duration)}", color = Color.White.copy(alpha = 0.8f))
                Slider(
                    value = position.toFloat(),
                    valueRange = 0f..duration.toFloat().coerceAtLeast(1f),
                    onValueChange = {
                        position = it.toLong()
                    },
                    onValueChangeFinished = {
                        val d = data
                        if (d != null && playing) {
                            player.play(d, position)
                        }
                    }
                )

                Spacer(Modifier.height(12.dp))

                PrimaryButton(if (playing) "Pause / Stop" else "Play") {
                    val d = data ?: return@PrimaryButton
                    if (playing) {
                        player.stop()
                        playing = false
                    } else {
                        player.onFinished = {
                            playing = false
                            position = 0L
                        }
                        player.play(d, position)
                        playing = true
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        GlassCard {
            Column {
                Text("Save final song", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Exports a high-quality WAV file to Downloads. MP3 is not guaranteed because Android device encoders vary.",
                    color = Color.White.copy(alpha = 0.75f)
                )
                Spacer(Modifier.height(12.dp))

                PrimaryButton("SAVE SONG") {
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.WRITE_EXTERNAL_STORAGE
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) {
                            doSave()
                        } else {
                            storageLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                        }
                    } else {
                        doSave()
                    }
                }

                if (saveMessage.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(saveMessage, color = Color.White.copy(alpha = 0.85f))
                }

                Spacer(Modifier.height(8.dp))

                PrimaryButton("Share Exported Song", enabled = Studio.lastSavedUri != null) {
                    val uri = Studio.lastSavedUri ?: return@PrimaryButton
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "audio/wav"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(intent, "Share song"))
                }
            }
        }
    }
}

@Composable
fun LibraryScreen(nav: NavController) {
    AppScreen("Saved Songs", onBack = { nav.popBackStack() }) {
        if (Studio.savedSongs.isEmpty()) {
            GlassCard {
                Text("No saved songs yet. Export a final mix from the preview screen.", color = Color.White)
            }
        } else {
            Studio.savedSongs.forEach { item ->
                GlassCard {
                    Text(item, color = Color.White)
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
fun SettingsScreen(nav: NavController) {
    var reverb by remember { mutableStateOf(Studio.settings.reverb) }
    var delay by remember { mutableStateOf(Studio.settings.delay) }
    var compression by remember { mutableStateOf(Studio.settings.compression) }
    var noiseReduction by remember { mutableStateOf(Studio.settings.noiseReduction) }
    var deEsser by remember { mutableStateOf(Studio.settings.deEsser) }

    AppScreen("Settings", onBack = { nav.popBackStack() }) {
        GlassCard {
            Column {
                LabeledSlider("Default reverb", reverb) {
                    reverb = it
                    Studio.settings = Studio.settings.copy(reverb = reverb)
                }
                LabeledSlider("Default delay", delay) {
                    delay = it
                    Studio.settings = Studio.settings.copy(delay = delay)
                }
                LabeledSlider("Default compression", compression) {
                    compression = it
                    Studio.settings = Studio.settings.copy(compression = compression)
                }
                LabeledSlider("Noise reduction", noiseReduction) {
                    noiseReduction = it
                    Studio.settings = Studio.settings.copy(noiseReduction = noiseReduction)
                }
                LabeledSlider("De-esser", deEsser) {
                    deEsser = it
                    Studio.settings = Studio.settings.copy(deEsser = deEsser)
                }
            }
        }
    }
}
