package com.mousa.mizani.data.receipt

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import com.mousa.mizani.domain.receipt.ArabicText
import dagger.hilt.android.qualifiers.ApplicationContext
import java.nio.FloatBuffer
import javax.inject.Inject
import kotlin.math.ceil

/** Reads Arabic item names on the device with PaddleOCR's small Arabic model (ADR-011). */
class ArabicNameReader @Inject constructor(@ApplicationContext private val context: Context) {

    /** The text of each picture; empty where it could not be read. */
    fun read(pictures: List<Bitmap?>): List<String> {
        if (pictures.all { it == null }) return pictures.map { "" }
        val environment = OrtEnvironment.getEnvironment()
        val letters = context.assets.open(LETTERS).bufferedReader().use { it.readText() }.split('\n').map { it.trimEnd('\r') }
        val model = context.assets.open(MODEL).use { it.readBytes() }
        return environment.createSession(model).use { session ->
            pictures.map { picture -> picture?.let { read(it, environment, session, letters) }.orEmpty() }
        }
    }

    private fun read(picture: Bitmap, environment: OrtEnvironment, session: OrtSession, letters: List<String>): String {
        val textWidth = ceil(HEIGHT.toDouble() * picture.width / picture.height).toInt().coerceIn(1, MAX_WIDTH)
        val width = maxOf(textWidth, MIN_WIDTH)
        val shape = longArrayOf(1, CHANNELS.toLong(), HEIGHT.toLong(), width.toLong())
        return OnnxTensor.createTensor(environment, FloatBuffer.wrap(pixels(picture, textWidth, width)), shape).use { input ->
            session.run(mapOf(session.inputNames.first() to input)).use { result ->
                @Suppress("UNCHECKED_CAST")
                val steps = (result[0].value as Array<Array<FloatArray>>).first().toList()
                ArabicText.decode(steps, letters)
            }
        }
    }

    /** Blue, green and red planes from -1 to 1, as the model was trained; the right side is padded with 0. */
    private fun pixels(picture: Bitmap, textWidth: Int, width: Int): FloatArray {
        val scaled = Bitmap.createScaledBitmap(picture, textWidth, HEIGHT, true)
        val colors = IntArray(textWidth * HEIGHT)
        scaled.getPixels(colors, 0, textWidth, 0, 0, textWidth, HEIGHT)
        val plane = HEIGHT * width
        return FloatArray(CHANNELS * plane).also { values ->
            colors.forEachIndexed { index, color ->
                val position = index / textWidth * width + index % textWidth
                values[position] = Color.blue(color) / HALF_RANGE - 1f
                values[plane + position] = Color.green(color) / HALF_RANGE - 1f
                values[2 * plane + position] = Color.red(color) / HALF_RANGE - 1f
            }
        }
    }

    private companion object {
        const val MODEL = "receipt/arabic_names.onnx"
        const val LETTERS = "receipt/arabic_letters.txt"
        const val CHANNELS = 3
        const val HEIGHT = 48
        const val MIN_WIDTH = 320
        const val MAX_WIDTH = 1600
        const val HALF_RANGE = 127.5f
    }
}
