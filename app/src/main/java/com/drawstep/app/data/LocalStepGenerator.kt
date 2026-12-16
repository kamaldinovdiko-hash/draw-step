package com.drawstep.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.net.Uri
import com.drawstep.app.domain.AiPlanResponse
import com.drawstep.app.domain.DrawingStep
import com.drawstep.app.domain.DrawingTutorial
import com.drawstep.app.domain.NormalizedBox
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

object LocalStepGenerator {

    suspend fun generateAiPartTutorial(
        context: Context,
        imageUri: Uri,
        serverUrl: String,
        stepCount: Int
    ): DrawingTutorial = withContext(Dispatchers.Default) {
        val sourceBitmap = decodeScaledBitmap(context, imageUri, 640)
            ?: throw IllegalStateException("Не удалось открыть изображение")

        val plan: AiPlanResponse = AiStepPlanner.requestPlan(serverUrl, sourceBitmap, stepCount)

        val tutorialId = UUID.randomUUID().toString()
        val dir = File(context.filesDir, "tutorials/$tutorialId").apply { mkdirs() }
        val originalFile = File(dir, "original.png")
        savePng(sourceBitmap, originalFile)

        val w = sourceBitmap.width
        val h = sourceBitmap.height
        val gray = toGrayscale(sourceBitmap)
        val fineEdges = sobelMagnitude(boxBlur(gray, w, h, 1), w, h)

        val total = plan.steps.size
        val steps = mutableListOf<DrawingStep>()
        val revealedBoxes = mutableListOf<NormalizedBox>()

        for (i in 0 until total) {
            val planned = plan.steps[i]
            revealedBoxes.add(planned.box)

            val stepBitmap = if (i == total - 1) {
                sourceBitmap.copy(Bitmap.Config.ARGB_8888, false)
            } else {
                renderPartByPartStep(
                    edges = fineEdges,
                    w = w,
                    h = h,
                    revealedBoxes = revealedBoxes,
                    activeBox = planned.box
                )
            }

            val stepFile = File(dir, "step_${i + 1}.png")
            savePng(stepBitmap, stepFile)
            if (stepBitmap !== sourceBitmap) stepBitmap.recycle()

            steps.add(
                DrawingStep(
                    number = i + 1,
                    title = planned.title,
                    instruction = planned.instruction,
                    detail = planned.detail,
                    imagePath = stepFile.absolutePath
                )
            )
        }

        DrawingTutorial(
            id = tutorialId,
            title = plan.title,
            originalImagePath = originalFile.absolutePath,
            totalSteps = total,
            detailLevelLabel = "ИИ по частям ($total эт.)",
            createdAt = System.currentTimeMillis(),
            steps = steps
        )
    }

    suspend fun generateLocalTutorial(
        context: Context,
        imageUri: Uri,
        title: String,
        stepCount: Int
    ): DrawingTutorial = withContext(Dispatchers.Default) {
        val clampedSteps = stepCount.coerceIn(6, 14)
        val tutorialId = UUID.randomUUID().toString()
        val dir = File(context.filesDir, "tutorials/$tutorialId").apply { mkdirs() }

        val sourceBitmap = decodeScaledBitmap(context, imageUri, 640)
            ?: throw IllegalStateException("Не удалось открыть изображение")

        val originalFile = File(dir, "original.png")
        savePng(sourceBitmap, originalFile)

        val w = sourceBitmap.width
        val h = sourceBitmap.height
        val gray = toGrayscale(sourceBitmap)

        val coarseBlur = boxBlur(gray, w, h, 4)
        val mediumBlur = boxBlur(gray, w, h, 2)
        val fineBlur = boxBlur(gray, w, h, 1)

        val coarseEdges = sobelMagnitude(coarseBlur, w, h)
        val mediumEdges = sobelMagnitude(mediumBlur, w, h)
        val fineEdges = sobelMagnitude(fineBlur, w, h)

        val steps = mutableListOf<DrawingStep>()
        for (i in 0 until clampedSteps) {
            val progress = i.toFloat() / (clampedSteps - 1).toFloat()
            val stepBitmap = when {
                i == 0 -> renderSilhouetteGuide(coarseBlur, w, h)
                i == clampedSteps - 1 -> sourceBitmap.copy(Bitmap.Config.ARGB_8888, false)
                i == clampedSteps - 2 -> renderShadedSketch(gray, fineEdges, w, h)
                progress < 0.38f -> {
                    val threshold = lerp(110f, 70f, progress / 0.38f)
                    renderSketchLines(coarseEdges, w, h, threshold, strokeGain = 1.35f, withAxes = i == 1)
                }
                progress < 0.72f -> {
                    val t = (progress - 0.38f) / 0.34f
                    val threshold = lerp(75f, 42f, t)
                    renderSketchLines(mediumEdges, w, h, threshold, strokeGain = 1.25f, withAxes = false)
                }
                else -> {
                    val t = (progress - 0.72f) / 0.28f
                    val threshold = lerp(45f, 24f, t)
                    renderSketchLines(fineEdges, w, h, threshold, strokeGain = 1.15f, withAxes = false)
                }
            }

            val stepFile = File(dir, "step_${i + 1}.png")
            savePng(stepBitmap, stepFile)
            if (stepBitmap !== sourceBitmap) {
                stepBitmap.recycle()
            }

            val (stepTitle, instruction, detail) = buildLocalStepText(i, clampedSteps)
            steps.add(
                DrawingStep(
                    number = i + 1,
                    title = stepTitle,
                    instruction = instruction,
                    detail = detail,
                    imagePath = stepFile.absolutePath
                )
            )
        }

        val label = when {
            clampedSteps <= 7 -> "Локальный ($clampedSteps эт.)"
            clampedSteps <= 11 -> "Локальный ($clampedSteps эт.)"
            else -> "Локальный ($clampedSteps эт.)"
        }

        DrawingTutorial(
            id = tutorialId,
            title = title.ifBlank { "Рисунок" },
            originalImagePath = originalFile.absolutePath,
            totalSteps = clampedSteps,
            detailLevelLabel = label,
            createdAt = System.currentTimeMillis(),
            steps = steps
        )
    }

    private fun renderPartByPartStep(
        edges: IntArray,
        w: Int,
        h: Int,
        revealedBoxes: List<NormalizedBox>,
        activeBox: NormalizedBox
    ): Bitmap {
        val out = IntArray(w * h)
        val ax0 = (activeBox.left * w).roundToInt()
        val ay0 = (activeBox.top * h).roundToInt()
        val ax1 = (activeBox.right * w).roundToInt()
        val ay1 = (activeBox.bottom * h).roundToInt()

        val prevRects = revealedBoxes.dropLast(1).map { b ->
            intArrayOf(
                (b.left * w).roundToInt(),
                (b.top * h).roundToInt(),
                (b.right * w).roundToInt(),
                (b.bottom * h).roundToInt()
            )
        }

        for (y in 0 until h) {
            for (x in 0 until w) {
                val idx = y * w + x
                val e = edges[idx]
                val inActive = x in ax0..ax1 && y in ay0..ay1
                val inPrev = if (!inActive) prevRects.any { r -> x in r[0]..r[2] && y in r[1]..r[3] } else false

                val ink = when {
                    inActive && e >= 22 -> min(240, ((e - 22) * 2.5f).roundToInt())
                    inPrev && e >= 28 -> min(125, ((e - 28) * 1.4f).roundToInt())
                    else -> 0
                }
                val r = (249 - ink).coerceIn(20, 249)
                val g = (247 - ink).coerceIn(18, 247)
                val b = (242 - ink).coerceIn(26, 242)
                out[idx] = Color.rgb(r, g, b)
            }
        }

        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bmp.setPixels(out, 0, w, 0, 0, w, h)

        val canvas = Canvas(bmp)
        val boxPaint = Paint().apply {
            color = Color.argb(190, 128, 103, 245)
            strokeWidth = max(2.5f, w / 180f)
            style = Paint.Style.STROKE
            pathEffect = DashPathEffect(floatArrayOf(12f, 8f), 0f)
        }
        canvas.drawRect(
            ax0.toFloat().coerceIn(2f, w - 2f),
            ay0.toFloat().coerceIn(2f, h - 2f),
            ax1.toFloat().coerceIn(2f, w - 2f),
            ay1.toFloat().coerceIn(2f, h - 2f),
            boxPaint
        )
        return bmp
    }

    private fun toGrayscale(bmp: Bitmap): IntArray {
        val w = bmp.width
        val h = bmp.height
        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)
        val gray = IntArray(w * h)
        for (i in pixels.indices) {
            val c = pixels[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            gray[i] = (0.299 * r + 0.587 * g + 0.114 * b).roundToInt()
        }
        return gray
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri, maxSide: Int): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, boundsOpts)
        }
        val rawW = boundsOpts.outWidth
        val rawH = boundsOpts.outHeight
        if (rawW <= 0 || rawH <= 0) return null

        var sampleSize = 1
        while (max(rawW / sampleSize, rawH / sampleSize) > maxSide * 2) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        } ?: return null

        val scale = min(1f, maxSide.toFloat() / max(decoded.width, decoded.height).toFloat())
        if (scale >= 0.99f) return decoded
        val targetW = max(1, (decoded.width * scale).roundToInt())
        val targetH = max(1, (decoded.height * scale).roundToInt())
        val scaled = Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
        if (scaled !== decoded) decoded.recycle()
        return scaled
    }

    private fun savePng(bitmap: Bitmap, file: File) {
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 92, out)
        }
    }

    private fun boxBlur(src: IntArray, w: Int, h: Int, radius: Int): IntArray {
        val tmp = IntArray(w * h)
        val dst = IntArray(w * h)
        val window = radius * 2 + 1
        for (y in 0 until h) {
            val rowOffset = y * w
            for (x in 0 until w) {
                var sum = 0
                for (dx in -radius..radius) {
                    val sx = (x + dx).coerceIn(0, w - 1)
                    sum += src[rowOffset + sx]
                }
                tmp[rowOffset + x] = sum / window
            }
        }
        for (x in 0 until w) {
            for (y in 0 until h) {
                var sum = 0
                for (dy in -radius..radius) {
                    val sy = (y + dy).coerceIn(0, h - 1)
                    sum += tmp[sy * w + x]
                }
                dst[y * w + x] = sum / window
            }
        }
        return dst
    }

    private fun sobelMagnitude(gray: IntArray, w: Int, h: Int): IntArray {
        val mag = IntArray(w * h)
        for (y in 1 until h - 1) {
            val r0 = (y - 1) * w
            val r1 = y * w
            val r2 = (y + 1) * w
            for (x in 1 until w - 1) {
                val gx = -gray[r0 + x - 1] + gray[r0 + x + 1] -
                    2 * gray[r1 + x - 1] + 2 * gray[r1 + x + 1] -
                    gray[r2 + x - 1] + gray[r2 + x + 1]
                val gy = -gray[r0 + x - 1] - 2 * gray[r0 + x] - gray[r0 + x + 1] +
                    gray[r2 + x - 1] + 2 * gray[r2 + x] + gray[r2 + x + 1]
                mag[r1 + x] = min(255, sqrt((gx * gx + gy * gy).toDouble()).toInt())
            }
        }
        return mag
    }

    private fun renderSilhouetteGuide(coarseGray: IntArray, w: Int, h: Int): Bitmap {
        val out = IntArray(w * h)
        for (i in coarseGray.indices) {
            val v = coarseGray[i]
            val tone = when {
                v < 85 -> 210
                v < 165 -> 232
                else -> 248
            }
            out[i] = Color.rgb(tone, tone - 2, tone - 6)
        }
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bmp.setPixels(out, 0, w, 0, 0, w, h)
        drawGuideAxes(bmp)
        return bmp
    }

    private fun renderSketchLines(
        edges: IntArray,
        w: Int,
        h: Int,
        threshold: Float,
        strokeGain: Float,
        withAxes: Boolean
    ): Bitmap {
        val out = IntArray(w * h)
        for (i in edges.indices) {
            val e = edges[i]
            val ink = if (e < threshold) {
                0
            } else {
                min(235, ((e - threshold) * strokeGain * 2.2f).roundToInt())
            }
            val paperR = (249 - ink).coerceIn(22, 249)
            val paperG = (247 - ink).coerceIn(20, 247)
            val paperB = (242 - ink).coerceIn(28, 242)
            out[i] = Color.rgb(paperR, paperG, paperB)
        }
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bmp.setPixels(out, 0, w, 0, 0, w, h)
        if (withAxes) drawGuideAxes(bmp)
        return bmp
    }

    private fun renderShadedSketch(gray: IntArray, edges: IntArray, w: Int, h: Int): Bitmap {
        val out = IntArray(w * h)
        for (i in gray.indices) {
            val tone = (gray[i] * 0.65f + 245 * 0.35f).roundToInt()
            val edgeDark = if (edges[i] > 28) ((edges[i] - 28) * 1.4f).roundToInt() else 0
            val v = (tone - edgeDark).coerceIn(18, 249)
            out[i] = Color.rgb(v, v, (v - 2).coerceAtLeast(18))
        }
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bmp.setPixels(out, 0, w, 0, 0, w, h)
        return bmp
    }

    private fun drawGuideAxes(bmp: Bitmap) {
        val canvas = Canvas(bmp)
        val paint = Paint().apply {
            color = Color.argb(115, 128, 103, 245)
            strokeWidth = max(1.5f, bmp.width / 240f)
            style = Paint.Style.STROKE
            pathEffect = DashPathEffect(floatArrayOf(12f, 10f), 0f)
        }
        val w = bmp.width.toFloat()
        val h = bmp.height.toFloat()
        canvas.drawLine(w / 2f, 0f, w / 2f, h, paint)
        canvas.drawLine(0f, h / 2f, w, h / 2f, paint)
        canvas.drawRect(w * 0.08f, h * 0.08f, w * 0.92f, h * 0.92f, paint)
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t.coerceIn(0f, 1f)

    private fun buildLocalStepText(index: Int, total: Int): Triple<String, String, String> {
        val progress = index.toFloat() / (total - 1).toFloat()
        return when {
            index == 0 -> Triple(
                "Общий силуэт и оси",
                "Лёгкими линиями наметь границы объекта и центральные оси.",
                "Не нажимай на карандаш: сейчас важны только общие пропорции."
            )
            index == total - 1 -> Triple(
                "Финальная сверка и цвет",
                "Сверь готовый рисунок с исходным фото и добавь финальные акценты.",
                "Убери лишние вспомогательные линии и проверь контраст."
            )
            index == total - 2 -> Triple(
                "Светотень и объём",
                "Заштрихуй теневые зоны и подчеркни самые тёмные участки.",
                "Переходи от мягкой полутени к глубоким теням, оставляя блики светлыми."
            )
            progress < 0.38f -> Triple(
                "Крупные формы",
                "Разбей силуэт на простые геометрические массы и главные линии.",
                "Сравнивай ширину и высоту частей между собой."
            )
            progress < 0.72f -> Triple(
                "Основные контуры",
                "Уточни форму ключевых элементов и их стыки.",
                "Оставь место для мелких деталей."
            )
            else -> Triple(
                "Мелкие детали",
                "Прорисуй характерные черты, текстуры и внутренние штрихи.",
                "Следи, чтобы детали не спорили с главной формой."
            )
        }
    }
}
