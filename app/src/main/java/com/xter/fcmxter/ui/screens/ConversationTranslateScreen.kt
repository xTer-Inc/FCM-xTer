package com.xter.fcmxter.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.xter.fcmxter.translate.MlKitTranslateEngine
import com.xter.fcmxter.ui.components.LiquidGlassCard
import com.xter.fcmxter.ui.components.LiquidGlassCircleBackButton
import com.xter.fcmxter.ui.components.LiquidGlassModalCard
import com.xter.fcmxter.ui.components.LiquidGlassModalDialog
import com.xter.fcmxter.ui.components.LiquidMeshBackground
import com.xter.fcmxter.ui.components.LiquidModalDefaults
import com.xter.fcmxter.ui.theme.LocalLiquidPalette
import kotlinx.coroutines.launch

@Composable
fun ConversationTranslateScreen(
    defaultTargetLang: String,
    isVietnamese: Boolean = true,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val palette = LocalLiquidPalette.current
    val scope = rememberCoroutineScope()

    var langA by remember { mutableStateOf("vi") }
    var langB by remember { mutableStateOf(if (defaultTargetLang.equals("vi", true)) "en" else defaultTargetLang) }
    var pickingFor by remember { mutableStateOf<String?>(null) }

    var textA by remember { mutableStateOf("") }
    var translatedForB by remember { mutableStateOf("") }
    var textB by remember { mutableStateOf("") }
    var translatedForA by remember { mutableStateOf("") }
    var activeMicSide by remember { mutableStateOf<String?>(null) }

    var hasMicPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPerm = granted
    }

    val recognizer = remember {
        runCatching {
            if (SpeechRecognizer.isRecognitionAvailable(context)) {
                SpeechRecognizer.createSpeechRecognizer(context)
            } else null
        }.getOrNull()
    }
    DisposableEffect(Unit) {
        onDispose { runCatching { recognizer?.destroy() } }
    }

    fun startSpeech(side: String) {
        if (!hasMicPerm) {
            micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        val sr = recognizer ?: run {
            Toast.makeText(context, "Thiết bị không hỗ trợ nhận dạng giọng nói.", Toast.LENGTH_SHORT).show()
            return
        }
        val srcLang = if (side == "A") langA else langB
        val dstLang = if (side == "A") langB else langA
        activeMicSide = side
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { activeMicSide = null }
            override fun onError(error: Int) { activeMicSide = null }
            override fun onResults(results: Bundle?) {
                activeMicSide = null
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (spoken.isNotBlank()) {
                    if (side == "A") textA = spoken else textB = spoken
                    scope.launch {
                        val res = MlKitTranslateEngine.translateAuto(spoken, dstLang, srcLang)
                        if (side == "A") translatedForB = res.translatedText else translatedForA = res.translatedText
                    }
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val p = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (p.isNotBlank()) {
                    if (side == "A") textA = p else textB = p
                }
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, srcLang)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        }
        runCatching { sr.startListening(intent) }
    }

    val topInsets = WindowInsets.statusBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Top)
    val bottomInsets = WindowInsets.ime.union(WindowInsets.navigationBars).only(WindowInsetsSides.Bottom)

    LiquidMeshBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(topInsets)
                .windowInsetsPadding(bottomInsets)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiquidGlassCircleBackButton(
                    onClick = onBack,
                    contentDescription = "Quay lại",
                    testTag = "conversation_back_button"
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Dịch cuộc hội thoại",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // Speaker B Card (Top)
            ConversationPaneCard(
                title = "Người B (${MlKitTranslateEngine.displayName(langB, isVietnamese)})",
                translatedFromOther = translatedForB,
                inputText = textB,
                isListening = activeMicSide == "B",
                onPickLanguage = { pickingFor = "B" },
                onInputChange = { textB = it },
                onMicClick = { startSpeech("B") },
                onSendClick = {
                    val clean = textB.trim()
                    if (clean.isNotEmpty()) {
                        scope.launch {
                            val res = MlKitTranslateEngine.translateAuto(clean, langA, langB)
                            translatedForA = res.translatedText
                        }
                    }
                },
                modifier = Modifier.weight(1f)
            )

            // Speaker A Card (Bottom - User)
            ConversationPaneCard(
                title = "Bạn (${MlKitTranslateEngine.displayName(langA, isVietnamese)})",
                translatedFromOther = translatedForA,
                inputText = textA,
                isListening = activeMicSide == "A",
                onPickLanguage = { pickingFor = "A" },
                onInputChange = { textA = it },
                onMicClick = { startSpeech("A") },
                onSendClick = {
                    val clean = textA.trim()
                    if (clean.isNotEmpty()) {
                        scope.launch {
                            val res = MlKitTranslateEngine.translateAuto(clean, langB, langA)
                            translatedForB = res.translatedText
                        }
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }
    }

    if (pickingFor != null) {
        val isDark = palette.isDark
        val titleColor = LiquidModalDefaults.titleColor(isDark)
        val subtitleColor = LiquidModalDefaults.subtitleColor(isDark)
        val accentColor = LiquidModalDefaults.selectedAccentColor(isDark)
        val currentCode = if (pickingFor == "A") langA else langB

        LiquidGlassModalDialog(onDismissRequest = { pickingFor = null }) {
            LiquidGlassModalCard(
                cornerRadius = 24.dp,
                borderWidth = 1.dp,
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .testTag("conversation_language_picker_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 520.dp)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (pickingFor == "A") "Ngôn ngữ của Bạn" else "Ngôn ngữ Người B",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = titleColor
                        )
                        IconButton(onClick = { pickingFor = null }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Đóng",
                                tint = subtitleColor
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MlKitTranslateEngine.SUPPORTED_LANGUAGES.forEach { opt ->
                            val selected = opt.code.equals(currentCode, ignoreCase = true)
                            val rowBg = if (selected) {
                                LiquidModalDefaults.itemSelectedSurfaceColor(isDark)
                            } else {
                                LiquidModalDefaults.itemSurfaceColor(isDark)
                            }
                            val rowBorder = if (selected) {
                                accentColor.copy(alpha = 0.85f)
                            } else {
                                LiquidModalDefaults.innerBorderColor(isDark)
                            }
                            val rowText = if (selected) {
                                LiquidModalDefaults.selectedTextColor(isDark)
                            } else {
                                LiquidModalDefaults.itemTextColor(isDark)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(rowBg)
                                    .border(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = rowBorder,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable {
                                        if (pickingFor == "A") langA = opt.code else langB = opt.code
                                        pickingFor = null
                                    }
                                    .defaultMinSize(minHeight = 48.dp)
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (isVietnamese) opt.labelVi else opt.labelEn,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = rowText
                                )
                                if (selected) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(accentColor.copy(alpha = 0.24f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Đã chọn",
                                            tint = accentColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConversationPaneCard(
    title: String,
    translatedFromOther: String,
    inputText: String,
    isListening: Boolean,
    onPickLanguage: () -> Unit,
    onInputChange: (String) -> Unit,
    onMicClick: () -> Unit,
    onSendClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLiquidPalette.current
    LiquidGlassCard(
        cornerRadius = 24.dp,
        elevated = true,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = palette.accentCyan
                )
                Text(
                    text = "Đổi ngôn ngữ",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.glassFill)
                        .border(1.dp, palette.glassBorderMid.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        .clickable(onClick = onPickLanguage)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.glassFill)
                    .padding(12.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = translatedFromOther.ifBlank { "Bản dịch sẽ xuất hiện tại đây…" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (translatedFromOther.isNotBlank()) MaterialTheme.colorScheme.onSurface else palette.subtleText
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = onInputChange,
                    placeholder = { Text("Nhập hoặc nói…", style = MaterialTheme.typography.bodySmall) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onMicClick,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            if (isListening) palette.statusRed.copy(alpha = 0.30f)
                            else palette.accentCyan.copy(alpha = 0.22f)
                        )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = "Nói",
                        tint = if (isListening) palette.statusRed else palette.accentCyan
                    )
                }
                IconButton(
                    onClick = onSendClick,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(palette.accentCyan.copy(alpha = 0.22f))
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Dịch",
                        tint = palette.accentCyan
                    )
                }
            }
        }
    }
}
