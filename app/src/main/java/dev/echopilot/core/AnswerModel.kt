package dev.echopilot.core

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.io.Closeable
import java.io.File
import java.nio.LongBuffer

/** English cased WordPiece tokens carry offsets so answers always quote the actual input. */
class AnswerModel(model: File, vocabulary: List<String>) : Closeable {
    private val env = OrtEnvironment.getEnvironment()
    private val session = OrtSession.SessionOptions().use {
        it.setIntraOpNumThreads(2)
        it.setInterOpNumThreads(1)
        env.createSession(model.absolutePath, it)
    }
    private val vocab = vocabulary.withIndex().associate { it.value to it.index.toLong() }
    private data class Piece(val id: Long, val from: Int, val end: Int)
    private val words = Regex("""[\p{L}\p{M}\p{N}]+|[^\s\p{Z}\p{C}]""")
    private fun pieces(input: String): List<Piece> {
        val out = ArrayList<Piece>()
        for (w in words.findAll(input)) {
            val token = w.value
            val offset = w.range.first
            var i = 0
            val start = out.size
            while (i < token.length) {
                var j = if (token.length > 100) i else token.length
                var id: Long? = null
                while (j > i) {
                    id = vocab[(if (i > 0) "##" else "") + token.substring(i,j)]
                    if (id != null) break
                    j--
                }
                if (id == null) {
                    while (out.size > start) out.removeAt(out.lastIndex)
                    out.add(Piece(100,offset,offset + token.length))
                    break
                }
                out.add(Piece(id,offset+i,offset+j))
                i = j
            }
        }
        return out
    }

    // Select a nearby passage when a long screen exceeds the transformer's context.
    fun answer(question: String, source: String): String? {
        val q = pieces(question.take(240)).take(56)
        val context = pieces(source.take(12000))
        if (context.isEmpty() || q.isEmpty()) return null
        val keys = q.filter { it.end - it.from > 3 }.map { it.id }.toSet()
        val passage = if(context.size <= 380) context else
            context.windowed(380,255,true).maxBy { group -> group.map { it.id }.toSet().intersect(keys).size }
        val ids = (listOf(101L) + q.map { it.id } + 102L + passage.map { it.id } + 102L).toLongArray()
        val shape = longArrayOf(1,ids.size.toLong())
        OnnxTensor.createTensor(env,LongBuffer.wrap(ids),shape).use { input ->
            OnnxTensor.createTensor(env,LongBuffer.wrap(LongArray(ids.size){1L}),shape).use { mask ->
                session.run(mapOf("input_ids" to input,"attention_mask" to mask)).use { output ->
                    fun scores(name: String) = (output.get(name).get().value as Array<*>)[0] as FloatArray
                    val starts = scores("start_logits")
                    val ends = scores("end_logits")
                    val base = q.size+2
                    var best = Float.NEGATIVE_INFINITY
                    var quote: String? = null
                    for(i in passage.indices) for(j in i..minOf(i+33,passage.lastIndex)) {
                        val score = starts[base+i]+ends[base+j]
                        if (score > best) {
                            best = score
                            quote = source.substring(passage[i].from,passage[j].end)
                        }
                    }
                    return quote?.trim()?.takeIf { it.any(Char::isLetterOrDigit) && best > 0f }
                }
            }
        }
    }
    override fun close() = session.close()
}
