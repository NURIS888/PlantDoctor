package kg.plantdoc.ml

import android.content.Context
import android.graphics.Bitmap
import org.tensorflow.lite.DataType
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import kotlin.math.roundToInt

/** Result of one prediction. [probabilities] follow the order of labels.txt. */
data class Prediction(
    val label: String,
    val confidence: Float,
    val probabilities: Map<String, Float>,
    val inferenceMs: Long,
)

/**
 * Runs the TensorFlow Lite model on the phone (FR2: no internet needed).
 *
 * The input size and number format are read from the model itself, so a new model from
 * Colab (for example 224 x 224 instead of 128 x 128) can be dropped into assets/ without code changes.
 * The model contains its own rescaling layer, so it expects raw pixel values 0..255.
 */
class DiseaseClassifier(context: Context) : AutoCloseable {

    private val interpreter: Interpreter
    val labels: List<String>
    private val inputSize: Int
    private val inputType: DataType
    private val inputScale: Float
    private val inputZeroPoint: Int
    private val outputType: DataType
    private val outputScale: Float
    private val outputZeroPoint: Int

    init {
        interpreter = Interpreter(loadModel(context, "model.tflite"), Interpreter.Options().apply { setNumThreads(2) })
        labels = context.assets.open("labels.txt").bufferedReader().readLines().map { it.trim() }.filter { it.isNotEmpty() }

        val input = interpreter.getInputTensor(0)
        inputSize = input.shape()[1]
        inputType = input.dataType()
        inputScale = input.quantizationParams().scale
        inputZeroPoint = input.quantizationParams().zeroPoint

        val output = interpreter.getOutputTensor(0)
        outputType = output.dataType()
        outputScale = output.quantizationParams().scale
        outputZeroPoint = output.quantizationParams().zeroPoint
        require(output.shape()[1] == labels.size) { "Model has ${output.shape()[1]} classes but labels.txt has ${labels.size}" }
    }

    fun classify(photo: Bitmap): Prediction {
        val start = System.nanoTime()
        // The whole photo is resized to the model size, exactly as in training (no cropping).
        val scaled = Bitmap.createScaledBitmap(photo, inputSize, inputSize, true)
        val input = toInputBuffer(scaled)

        val probs = FloatArray(labels.size)
        when (outputType) {
            DataType.UINT8 -> {
                val out = Array(1) { ByteArray(labels.size) }
                interpreter.run(input, out)
                for (i in probs.indices) probs[i] = ((out[0][i].toInt() and 0xFF) - outputZeroPoint) * outputScale
            }
            DataType.INT8 -> {
                val out = Array(1) { ByteArray(labels.size) }
                interpreter.run(input, out)
                for (i in probs.indices) probs[i] = (out[0][i].toInt() - outputZeroPoint) * outputScale
            }
            else -> {
                val out = Array(1) { FloatArray(labels.size) }
                interpreter.run(input, out)
                out[0].copyInto(probs)
            }
        }
        val ms = (System.nanoTime() - start) / 1_000_000
        val best = probs.indices.maxByOrNull { probs[it] } ?: 0
        return Prediction(labels[best], probs[best], labels.zip(probs.toList()).toMap(), ms)
    }

    private fun toInputBuffer(bmp: Bitmap): ByteBuffer {
        val pixels = IntArray(inputSize * inputSize)
        bmp.getPixels(pixels, 0, inputSize, 0, 0, inputSize, inputSize)
        val bytesPerValue = if (inputType == DataType.FLOAT32) 4 else 1
        val buf = ByteBuffer.allocateDirect(inputSize * inputSize * 3 * bytesPerValue).order(ByteOrder.nativeOrder())
        for (p in pixels) {
            val rgb = intArrayOf((p shr 16) and 0xFF, (p shr 8) and 0xFF, p and 0xFF)
            for (v in rgb) {
                when (inputType) {
                    DataType.FLOAT32 -> buf.putFloat(v.toFloat())
                    DataType.UINT8 -> buf.put(quantize(v, 0, 255).toByte())
                    DataType.INT8 -> buf.put(quantize(v, -128, 127).toByte())
                    else -> error("Unsupported input type $inputType")
                }
            }
        }
        buf.rewind()
        return buf
    }

    /** Converts a pixel value 0..255 to the model's integer format: q = value / scale + zeroPoint. */
    private fun quantize(value: Int, min: Int, max: Int): Int {
        if (inputScale == 0f) return value.coerceIn(min, max)
        return ((value / inputScale).roundToInt() + inputZeroPoint).coerceIn(min, max)
    }

    private fun loadModel(context: Context, name: String): MappedByteBuffer {
        context.assets.openFd(name).use { fd ->
            FileInputStream(fd.fileDescriptor).use { stream ->
                return stream.channel.map(FileChannel.MapMode.READ_ONLY, fd.startOffset, fd.declaredLength)
            }
        }
    }

    override fun close() = interpreter.close()

    companion object {
        /** FR3: below this confidence the app asks for a new photo instead of showing a diagnosis. */
        const val CONFIDENCE_THRESHOLD = 0.6f
    }
}
