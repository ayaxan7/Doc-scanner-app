package com.chirag.scanapp.data.ocr

import android.content.Context
import android.net.Uri
import android.util.Log
import com.chirag.scanapp.domain.repository.OcrEngine
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * On-device Latin text recognition. The bundled model needs no network and no
 * key, which keeps the first scan working offline.
 */
@Singleton
class MlKitOcrEngine @Inject constructor(
    @ApplicationContext private val context: Context,
) : OcrEngine {

    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    override suspend fun extractText(imagePath: String): String {
        val file = File(imagePath)
        if (!file.exists()) return ""
        val image = InputImage.fromFilePath(context, Uri.fromFile(file))
        return suspendCancellableCoroutine { continuation ->
            recognizer.process(image)
                .addOnSuccessListener { continuation.resume(it.text)
                Log.d("TAG", "extractText: ${it.text}")
                }
                .addOnFailureListener { continuation.resumeWithException(it) }
        }
    }
}
