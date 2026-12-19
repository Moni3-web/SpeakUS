package com.speakus

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat

private val BG = Color(0xFF0B0F1A)
private val CARD = Color(0xFF151B2B)
private val SUB = Color(0xFF9AA4B8)

enum class Screen { HOME, SOUNDS, SETTINGS, DEV }

@Composable
fun SpeakApp() {
    val ctx = LocalContext.current
    val app = ctx.applicationContext
    val voice = remember { VoiceEngine(app) }
    val prefs = remember { Prefs(app) }
    val tracker = remember { Tracker(app) }
    val topics = remember { Repo.loadTopics(app) }
    val lessons = remember { Repo.loadSounds(app) }
    val session = remember { Session(app, voice, topics, prefs, tracker) }
    var screen by remember { mutableStateOf(Screen.HOME) }

    DisposableEffect(Unit) {
        onDispose {
            session.stop()
            voice.shutdown()
        }
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) session.micTap() else session.notice = "Microphone permission is needed to practice speaking."
    }
    val onMic: () -> Unit = {
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            session.micTap()
        } else {
            launcher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    when (screen) {
        Screen.HOME -> HomeScreen(
            s = session,
            onMic = onMic,
            onSounds = { session.stop(); screen = Screen.SOUNDS },
            onSettings = { session.stop(); screen = Screen.SETTINGS }
        )
        Screen.SOUNDS -> SoundsScreen(lessons, voice) { screen = Screen.HOME }
        Screen.SETTINGS -> SettingsScreen(prefs, onBack = { screen = Screen.HOME }, onDev = { screen = Screen.DEV })
        Screen.DEV -> DevScreen(tracker, prefs) { screen = Screen.SETTINGS }
    }
}

// ---------------------------------------------------------------- Home

@Composable
fun HomeScreen(s: Session, onMic: () -> Unit, onSounds: () -> Unit, onSettings: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(BG).statusBarsPadding().padding(16.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("SpeakUS", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Row {
                TextButton(onClick = onSounds) { Text("Sounds · ধ্বনি") }
                TextButton(onClick = onSettings) { Text("Settings") }
            }
        }
        val t = s.topic
        Text(
            if (t != null) "${t.emoji} ${t.title} · ${t.titleBn}" else "Choose a topic",
            color = SUB, fontSize = 14.sp
        )

        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(12.dp))
            Orb(s.convo, s.rms)
            Spacer(Modifier.height(12.dp))
            Text(
                s.botText.ifEmpty { "Tap the mic and say what you want to talk about." },
                color = Color.White, fontSize = 18.sp, textAlign = TextAlign.Center
            )
            if (s.heardText.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text("You: ${s.heardText}", color = SUB, fontSize = 14.sp, textAlign = TextAlign.Center)
            }
            if (s.feedback.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(CARD).padding(12.dp)
                ) {
                    for (line in s.feedback) {
                        Text(line, color = Color.White, fontSize = 14.sp)
                        Spacer(Modifier.height(4.dp))
                    }
                }
            }
            if (s.chips.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                for (c in s.chips) {
                    OutlinedButton(onClick = { s.pickTopic(c) }, modifier = Modifier.fillMaxWidth()) {
                        Text("${c.emoji} ${c.title} · ${c.titleBn}")
                    }
                }
                if (s.chips.size < s.topics.size) {
                    TextButton(onClick = { s.showAllTopics() }) { Text("Show all topics") }
                }
            }
            if (s.options.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text("Tap a sentence to hear it, then say it:", color = SUB, fontSize = 13.sp)
                for (o in s.options) {
                    OutlinedButton(onClick = { s.hear(o) }, modifier = Modifier.fillMaxWidth()) {
                        Text(o.say, textAlign = TextAlign.Start, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }

        if (s.notice.isNotEmpty()) {
            Text(s.notice, color = Color(0xFFFBBC05), fontSize = 12.sp, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp))
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = { s.changeTopic() }) { Text("Topics") }
            FloatingActionButton(onClick = onMic) {
                Text(if (s.convo == ConvoState.LISTENING) "■" else "🎤", fontSize = 24.sp)
            }
            TextButton(onClick = { s.start() }) { Text("Restart") }
        }
        AdSlot(Modifier.padding(top = 8.dp))
    }
}

@Composable
fun Orb(state: ConvoState, rms: Float) {
    val transition = rememberInfiniteTransition(label = "orb")
    val speed = if (state == ConvoState.IDLE) 3000 else 900
    val pulse by transition.animateFloat(
        initialValue = 0.85f, targetValue = 1.05f,
        animationSpec = infiniteRepeatable(tween(speed, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse"
    )
    val level by animateFloatAsState(
        targetValue = if (state == ConvoState.LISTENING) ((rms + 2f) / 12f).coerceIn(0f, 1f) else 0f,
        label = "level"
    )
    val (c1, c2) = when (state) {
        ConvoState.IDLE -> Color(0xFF4285F4) to Color(0xFF1A237E)
        ConvoState.SPEAKING -> Color(0xFF34A853) to Color(0xFF0B6B3A)
        ConvoState.LISTENING -> Color(0xFFFBBC05) to Color(0xFFE65100)
        ConvoState.THINKING -> Color(0xFFAB47BC) to Color(0xFF4A148C)
    }
    Canvas(Modifier.size(180.dp)) {
        val r = size.minDimension / 2 * (pulse + level * 0.15f)
        drawCircle(brush = Brush.radialGradient(listOf(c1, c2), radius = r), radius = r)
    }
}

// ---------------------------------------------------------------- Sounds

@Composable
fun SoundsScreen(lessons: List<SoundLesson>, voice: VoiceEngine, onBack: () -> Unit) {
    var selected by remember { mutableStateOf<SoundLesson?>(null) }
    BackHandler { if (selected != null) selected = null else onBack() }
    val sel = selected

    Column(
        Modifier.fillMaxSize().background(BG).statusBarsPadding().padding(16.dp).verticalScroll(rememberScrollState())
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { if (sel != null) selected = null else onBack() }) { Text("← Back") }
            Text(
                if (sel == null) "Hard sounds · কঠিন ধ্বনি" else "${sel.symbol}  ${sel.title}",
                color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.height(8.dp))
        if (sel == null) {
            for (l in lessons) {
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(14.dp)).background(CARD)
                        .clickable { selected = l }.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(l.symbol, color = Color(0xFF8AB4F8), fontSize = 24.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.size(72.dp))
                    Text(l.title, color = Color.White, fontSize = 16.sp)
                }
            }
        } else {
            LessonSection("বাংলার সঙ্গে তুলনা", sel.bnCompare)
            LessonSection("কীভাবে বলবেন", sel.howTo)
            LessonSection("সাধারণ ভুল", sel.mistake)
            Text("Practice words (tap to hear)", color = SUB, fontSize = 13.sp)
            for (w in sel.words) {
                OutlinedButton(onClick = { voice.speak(w) {} }, modifier = Modifier.fillMaxWidth()) { Text("🔊  $w") }
            }
            if (sel.pairs.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text("Say them differently (tap to hear both)", color = SUB, fontSize = 13.sp)
                for ((a, b) in sel.pairs) {
                    OutlinedButton(
                        onClick = { voice.speak(a) { voice.speak(b) {} } },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("🔊  $a   ≠   $b") }
                }
            }
        }
    }
}

@Composable
private fun LessonSection(title: String, body: String) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(14.dp)).background(CARD).padding(14.dp)
    ) {
        Text(title, color = Color(0xFF8AB4F8), fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(body, color = Color.White, fontSize = 15.sp)
    }
}

// ---------------------------------------------------------------- Settings

@Composable
fun SettingsScreen(prefs: Prefs, onBack: () -> Unit, onDev: () -> Unit) {
    BackHandler { onBack() }
    var key by remember { mutableStateOf(prefs.apiKey) }
    var model by remember { mutableStateOf(prefs.model) }
    var useAi by remember { mutableStateOf(prefs.useGemini) }
    var share by remember { mutableStateOf(prefs.shareStats) }
    var taps by remember { mutableIntStateOf(0) }

    Column(
        Modifier.fillMaxSize().background(BG).statusBarsPadding().padding(16.dp).verticalScroll(rememberScrollState())
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("← Back") }
            Text("Settings", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(12.dp))
        Text("Online AI conversation (optional)", color = Color(0xFF8AB4F8), fontWeight = FontWeight.Bold)
        Text(
            "The app works fully offline. If you add your own free Gemini API key (from Google AI Studio), " +
                "the app uses Gemini for open conversation whenever the internet is on, and switches back to offline practice by itself when it is not. " +
                "On the free tier Google may use what you send to improve its products.",
            color = SUB, fontSize = 13.sp
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Use Gemini when online", color = Color.White, modifier = Modifier.weight(1f))
            Switch(checked = useAi, onCheckedChange = { useAi = it })
        }
        OutlinedTextField(
            value = key, onValueChange = { key = it }, label = { Text("Gemini API key") },
            visualTransformation = PasswordVisualTransformation(), singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = model, onValueChange = { model = it }, label = { Text("Model name") },
            singleLine = true, modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(20.dp))
        Text("Help improve SpeakUS (optional)", color = Color(0xFF8AB4F8), fontWeight = FontWeight.Bold)
        Text(
            "SpeakUS remembers on your phone which sounds are hard for you, to make your practice better. " +
                "If you turn this on, the app can also send these counts anonymously so we can improve lessons for everyone. " +
                "We never send your voice, what you said, your name, phone number or location. Off by default.",
            color = SUB, fontSize = 13.sp
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Share anonymous statistics", color = Color.White, modifier = Modifier.weight(1f))
            Switch(checked = share, onCheckedChange = { share = it })
        }

        Spacer(Modifier.height(16.dp))
        Button(
            onClick = {
                prefs.apiKey = key.trim()
                prefs.model = model.trim().ifEmpty { "gemini-flash-latest" }
                prefs.useGemini = useAi
                prefs.shareStats = share
                onBack()
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Save") }

        Spacer(Modifier.height(24.dp))
        Text(
            "SpeakUS v0.1",
            color = SUB, fontSize = 12.sp,
            modifier = Modifier.clickable {
                taps++
                if (taps >= 7) {
                    taps = 0
                    onDev()
                }
            }
        )
    }
}

// ---------------------------------------------------------------- Developer view (hidden: tap the version text 7 times)

@Composable
fun DevScreen(tracker: Tracker, prefs: Prefs, onBack: () -> Unit) {
    BackHandler { onBack() }
    var text by remember { mutableStateOf(tracker.snapshot().toString(2)) }
    Column(
        Modifier.fillMaxSize().background(BG).statusBarsPadding().padding(16.dp).verticalScroll(rememberScrollState())
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("← Back") }
            Text("Developer stats (this phone)", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        Text("Sharing is ${if (prefs.shareStats) "ON" else "OFF"}. Upload address is ${if (Uploader.ENDPOINT.isBlank()) "not set" else "set"}.",
            color = SUB, fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))
        Text(text, color = Color(0xFF81C995), fontSize = 13.sp)
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = { tracker.clear(); text = tracker.snapshot().toString(2) }) { Text("Clear stats on this phone") }
    }
}
