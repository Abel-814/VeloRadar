package com.example.radar

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

object LicensePlateParser {

    private val drPlateRegex = Regex("^[A-Z]{1,2}\\d{5,6}$")
    private val intlPlateRegex = Regex("^[A-Z]{2,3}\\d{3,4}[A-Z]{0,2}$")
    private val generalAlnumRegex = Regex("^[A-Z0-9]{5,8}$")

    fun extractBestPlate(rawLines: List<String>): String {
        var bestCandidate = ""
        var bestScore = 0

        for (line in rawLines) {
            val upper = line.uppercase().trim()
            if (upper.isEmpty()) continue

            // Check both individual whitespace-separated tokens and full joined line
            val candidates = buildList {
                add(upper.replace(Regex("[^A-Z0-9]"), ""))
                upper.split(Regex("\\s+")).forEach { token ->
                    add(token.replace(Regex("[^A-Z0-9]"), ""))
                }
            }

            for (clean in candidates) {
                if (clean.length !in 5..8) continue
                val letters = clean.count { it in 'A'..'Z' }
                val digits = clean.count { it in '0'..'9' }
                if (letters < 1 || digits < 2) continue

                val score = when {
                    drPlateRegex.matches(clean) -> 100 + clean.length
                    intlPlateRegex.matches(clean) -> 85 + clean.length
                    generalAlnumRegex.matches(clean) -> 50 + digits * 3
                    else -> 0
                }
                if (score > bestScore) {
                    bestScore = score
                    bestCandidate = clean
                }
            }
        }
        return bestCandidate
    }
}

class LicensePlateRecognizer {

    private var isCreated = false

    private val recognizer: TextRecognizer by lazy {
        isCreated = true
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    suspend fun recognizePlate(bitmap: Bitmap): String =
        suspendCancellableCoroutine { cont ->
            val image = InputImage.fromBitmap(bitmap, 0)
            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    val lines = visionText.textBlocks.flatMap { block ->
                        block.lines.map { it.text }
                    }
                    val plate = LicensePlateParser.extractBestPlate(lines)
                    if (cont.isActive) cont.resume(plate)
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume("")
                }
        }

    fun close() {
        if (isCreated) {
            runCatching { recognizer.close() }
        }
    }
}
