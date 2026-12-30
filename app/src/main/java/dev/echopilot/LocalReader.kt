package dev.echopilot

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import dev.echopilot.core.AnswerModel
import java.io.File
import java.util.concurrent.Executors

object LocalReader {
    val worker = Executors.newSingleThreadExecutor()
    private var engine: AnswerModel? = null

    /** Called from the single inference worker. No user data is written to this directory. */
    fun answer(context: Context, question: String, text: String): String? {
        if (engine == null) {
            val path = File(context.noBackupFilesDir,"distilbert-fb134f63.onnx")
            if (path.length() != 65811627L) {
                val tmp = File(context.noBackupFilesDir,"extracting.tmp")
                context.assets.open("answers.onnx").use { src -> tmp.outputStream().use { dst -> src.copyTo(dst) } }
                check(tmp.length()==65811627L && tmp.renameTo(path))
            }
            val words = context.assets.open("vocab.txt").bufferedReader().use { it.readLines() }
            engine = AnswerModel(path,words)
        }
        return engine!!.answer(question,text)
    }

    fun decode(context: Context, uri: Uri): Bitmap {
        require(uri.scheme=="content")
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver,uri)) { decoder,info,_ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val max = maxOf(info.size.width,info.size.height)
            if (max>2400) decoder.setTargetSampleSize((max+2399)/2400)
        }
    }

    fun recognize(bitmap: Bitmap, finish: (String?) -> Unit) {
        val client = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        client.process(InputImage.fromBitmap(bitmap,0)).addOnCompleteListener { task ->
            client.close()
            val lines = if(task.isSuccessful) task.result.textBlocks.flatMap { it.lines } else emptyList()
            // Rejoin distinct columns lying on the same visual row, preserving reading order.
            val rows = mutableListOf<MutableList<com.google.mlkit.vision.text.Text.Line>>()
            lines.sortedBy { it.boundingBox?.centerY() }.forEach { line ->
                val box = line.boundingBox
                val prev = rows.lastOrNull()?.firstOrNull()?.boundingBox
                if (box!=null && prev!=null && kotlin.math.abs(box.centerY()-prev.centerY())<minOf(box.height(),prev.height())*0.55)
                    rows.last().add(line) else rows.add(mutableListOf(line))
            }
            finish(rows.joinToString("\n") { row -> row.sortedBy { it.boundingBox?.left }.joinToString(" ") { it.text } }
                .takeIf(String::isNotBlank))
        }
    }
}
