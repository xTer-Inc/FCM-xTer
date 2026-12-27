package com.xter.fcmxter.translate

import android.graphics.Bitmap
import android.graphics.Rect
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class TranslateLangOption(
    val code: String,
    val labelVi: String,
    val labelEn: String
)

data class TranslatedResult(
    val originalText: String,
    val translatedText: String,
    val detectedSourceCode: String,
    val targetCode: String
)

data class RecognizedTextLine(
    val text: String,
    val boundingBox: Rect
)

object MlKitTranslateEngine {

    val SUPPORTED_LANGUAGES: List<TranslateLangOption> = listOf(
        TranslateLangOption("vi", "Tiếng Việt", "Vietnamese"),
        TranslateLangOption("en", "Tiếng Anh", "English"),
        TranslateLangOption("zh", "Tiếng Trung", "Chinese"),
        TranslateLangOption("ja", "Tiếng Nhật", "Japanese"),
        TranslateLangOption("ko", "Tiếng Hàn", "Korean"),
        TranslateLangOption("th", "Tiếng Thái", "Thai"),
        TranslateLangOption("fr", "Tiếng Pháp", "French"),
        TranslateLangOption("de", "Tiếng Đức", "German"),
        TranslateLangOption("es", "Tiếng Tây Ban Nha", "Spanish"),
        TranslateLangOption("ru", "Tiếng Nga", "Russian")
    )

    private val textRecognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    private val languageIdentifier by lazy {
        LanguageIdentification.getClient()
    }

    private val translators = ConcurrentHashMap<String, Translator>()
    private val readyModels = ConcurrentHashMap<String, Boolean>()
    private val translationCache = ConcurrentHashMap<String, String>()

    fun displayName(code: String, isVietnamese: Boolean): String {
        val option = SUPPORTED_LANGUAGES.firstOrNull { it.code.equals(code, ignoreCase = true) }
        return if (option != null) {
            if (isVietnamese) option.labelVi else option.labelEn
        } else {
            code.uppercase()
        }
    }

    suspend fun detectLanguage(text: String): String {
        val trimmed = text.trim()
        if (trimmed.length < 2) return "en"
        return runCatching {
            val tag = languageIdentifier.identifyLanguage(trimmed).awaitResult()
            if (tag.isBlank() || tag == "und") "en" else tag.substringBefore('-').lowercase()
        }.getOrDefault("en")
    }

    private fun getOrCreateTranslator(sourceCode: String, targetCode: String): Translator? {
        val src = TranslateLanguage.fromLanguageTag(sourceCode) ?: return null
        val dst = TranslateLanguage.fromLanguageTag(targetCode) ?: return null
        val key = "${src}_$dst"
        return translators.getOrPut(key) {
            val options = TranslatorOptions.Builder()
                .setSourceLanguage(src)
                .setTargetLanguage(dst)
                .build()
            Translation.getClient(options)
        }
    }

    suspend fun ensureModelDownloaded(sourceCode: String, targetCode: String): Boolean {
        val translator = getOrCreateTranslator(sourceCode, targetCode) ?: return false
        val key = "${sourceCode.lowercase()}_${targetCode.lowercase()}"
        if (readyModels[key] == true) return true
        return runCatching {
            val conditions = DownloadConditions.Builder().build()
            translator.downloadModelIfNeeded(conditions).awaitResult()
            readyModels[key] = true
            true
        }.getOrDefault(false)
    }

    suspend fun isModelDownloaded(langCode: String): Boolean {
        val tag = TranslateLanguage.fromLanguageTag(langCode) ?: return false
        return runCatching {
            val manager = RemoteModelManager.getInstance()
            val models = manager.getDownloadedModels(TranslateRemoteModel::class.java).awaitResult()
            models.any { it.language.equals(tag, ignoreCase = true) }
        }.getOrDefault(false)
    }

    suspend fun predownloadPair(sourceCode: String, targetCode: String): Boolean =
        ensureModelDownloaded(sourceCode, targetCode)

    suspend fun translateAuto(
        text: String,
        targetCode: String,
        explicitSourceCode: String = "auto"
    ): TranslatedResult {
        val clean = text.trim()
        if (clean.isEmpty()) {
            return TranslatedResult("", "", explicitSourceCode, targetCode)
        }
        val detected = if (explicitSourceCode.isBlank() || explicitSourceCode == "auto") {
            detectLanguage(clean)
        } else {
            explicitSourceCode.lowercase()
        }
        val target = targetCode.lowercase().ifBlank { "vi" }
        if (detected == target) {
            return TranslatedResult(clean, clean, detected, target)
        }

        val cacheKey = "$detected|$target|$clean"
        translationCache[cacheKey]?.let { cached ->
            return TranslatedResult(clean, cached, detected, target)
        }

        val translator = getOrCreateTranslator(detected, target)
            ?: return TranslatedResult(clean, clean, detected, target)

        val downloaded = ensureModelDownloaded(detected, target)
        if (!downloaded) {
            return TranslatedResult(clean, clean, detected, target)
        }

        return runCatching {
            val translated = translator.translate(clean).awaitResult()
            if (translationCache.size > 400) {
                translationCache.clear()
            }
            translationCache[cacheKey] = translated
            TranslatedResult(clean, translated, detected, target)
        }.getOrElse {
            TranslatedResult(clean, clean, detected, target)
        }
    }

    suspend fun recognizeLines(bitmap: Bitmap): List<RecognizedTextLine> {
        return runCatching {
            val image = InputImage.fromBitmap(bitmap, 0)
            val result = textRecognizer.process(image).awaitResult()
            buildList {
                for (block in result.textBlocks) {
                    for (line in block.lines) {
                        val box = line.boundingBox ?: continue
                        val t = line.text.trim()
                        if (t.length >= 2 && box.width() > 8 && box.height() > 8) {
                            add(RecognizedTextLine(text = t, boundingBox = box))
                        }
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun recognizeBlocks(bitmap: Bitmap): List<RecognizedTextLine> {
        return runCatching {
            val image = InputImage.fromBitmap(bitmap, 0)
            val result = textRecognizer.process(image).awaitResult()
            buildList {
                for (block in result.textBlocks) {
                    val box = block.boundingBox ?: continue
                    val t = block.text.replace('\n', ' ').trim()
                    if (t.length >= 2 && box.width() > 10 && box.height() > 10) {
                        add(RecognizedTextLine(text = t, boundingBox = box))
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result ->
            if (cont.isActive) cont.resume(result)
        }
        addOnFailureListener { exc ->
            if (cont.isActive) cont.resumeWithException(exc)
        }
        addOnCanceledListener {
            cont.cancel()
        }
    }
}
