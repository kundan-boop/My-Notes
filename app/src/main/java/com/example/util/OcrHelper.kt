package com.example.util

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File

object OcrHelper {

    fun extractTextFromFile(
        context: Context,
        filePath: String,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val file = File(filePath)
        if (!file.exists()) {
            onError("Image file not found")
            return
        }
        try {
            val image = InputImage.fromFilePath(context, Uri.fromFile(file))
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    recognizer.close()
                    val result = visionText.text.trim()
                    if (result.isBlank()) {
                        onError("No readable text detected in this image")
                    } else {
                        onSuccess(result)
                    }
                }
                .addOnFailureListener { ex ->
                    recognizer.close()
                    onError(ex.localizedMessage ?: "Text recognition failed")
                }
        } catch (e: Exception) {
            onError(e.localizedMessage ?: "Could not process image for OCR")
        }
    }
}
