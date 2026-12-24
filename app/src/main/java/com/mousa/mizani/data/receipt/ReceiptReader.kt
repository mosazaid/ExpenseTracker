package com.mousa.mizani.data.receipt

import ai.onnxruntime.OrtException
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.mousa.mizani.core.storage.ReceiptStorageHelper
import com.mousa.mizani.domain.receipt.ReceiptArea
import com.mousa.mizani.domain.receipt.ReceiptItem
import com.mousa.mizani.domain.receipt.ReceiptParser
import com.mousa.mizani.domain.receipt.ReceiptWord
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** An item and the strip of the photo it was read from. */
data class ScannedItem(val item: ReceiptItem, val strip: Bitmap?)

data class ScannedReceipt(val items: List<ScannedItem>, val taxNumber: String?)

/** Reads receipt photos on the device; nothing is sent anywhere (ADR-011). */
class ReceiptReader @Inject constructor(
    @ApplicationContext private val context: Context,
    private val arabicNames: ArabicNameReader
) {

    /** Null when the photo cannot be opened. */
    suspend fun read(path: String): ScannedReceipt? = withContext(Dispatchers.Default) {
        val photo = ReceiptStorageHelper.loadReceiptBitmap(path) ?: return@withContext null
        val reading = ReceiptParser.read(words(recognize(photo)))
        val items = withArabicNames(reading.items, photo)
        ScannedReceipt(items.map { ScannedItem(it, strip(photo, it.area)) }, reading.taxNumber)
    }

    /** Fills in the names that are not Latin. Without them the receipt is still useful, so a failure is only logged. */
    private fun withArabicNames(items: List<ReceiptItem>, photo: Bitmap): List<ReceiptItem> = try {
        val names = arabicNames.read(items.map { item -> if (item.name.isBlank()) strip(photo, item.nameArea) else null })
        items.zip(names) { item, name -> if (item.name.isBlank()) item.copy(name = name) else item }
    } catch (e: OrtException) {
        Log.w("ReceiptReader", "Arabic names not read", e)
        items
    } catch (e: IOException) {
        Log.w("ReceiptReader", "Arabic model not opened", e)
        items
    }

    /** Reads a photo that belongs to no expense, without keeping a copy of it. */
    suspend fun read(uri: Uri): ScannedReceipt? {
        val path = withContext(Dispatchers.IO) { ReceiptStorageHelper.saveReceiptImage(context, uri) } ?: return null
        return try {
            read(path)
        } finally {
            ReceiptStorageHelper.deleteReceiptImage(path)
        }
    }

    private suspend fun recognize(photo: Bitmap): Text {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        return try {
            suspendCancellableCoroutine { continuation ->
                recognizer.process(InputImage.fromBitmap(photo, 0))
                    .addOnSuccessListener { if (continuation.isActive) continuation.resume(it) }
                    .addOnFailureListener { if (continuation.isActive) continuation.resumeWithException(it) }
            }
        } finally {
            recognizer.close()
        }
    }

    private fun words(text: Text): List<ReceiptWord> = text.textBlocks
        .flatMap { it.lines }
        .flatMap { it.elements }
        .mapNotNull { element ->
            element.boundingBox?.let { ReceiptWord(element.text, it.left, it.top, it.right, it.bottom) }
        }

    private fun strip(photo: Bitmap, area: ReceiptArea): Bitmap? {
        val left = area.left.coerceIn(0, photo.width)
        val top = area.top.coerceIn(0, photo.height)
        val width = area.right.coerceIn(0, photo.width) - left
        val height = area.bottom.coerceIn(0, photo.height) - top
        return if (width > 0 && height > 0) Bitmap.createBitmap(photo, left, top, width, height) else null
    }
}
