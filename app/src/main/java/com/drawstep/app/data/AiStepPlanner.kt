package com.drawstep.app.data

import android.graphics.Bitmap
import android.util.Base64
import com.drawstep.app.domain.AiPlanResponse
import com.drawstep.app.domain.AiPlannedStep
import com.drawstep.app.domain.NormalizedBox
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

object AiStepPlanner {

    suspend fun checkHealth(serverUrl: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val cleanUrl = serverUrl.trim().trimEnd('/')
            if (cleanUrl.isBlank()) return@withContext Result.failure(IllegalArgumentException("Укажи адрес сервера"))
            val conn = (URL("$cleanUrl/health").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
            }
            val code = conn.responseCode
            val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.readText().orEmpty()
            conn.disconnect()
            if (code in 200..299) {
                Result.success("Сервер отвечает ($code)")
            } else {
                Result.failure(IllegalStateException("Ошибка сервера: $code $body"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun requestPlan(
        serverUrl: String,
        bitmap: Bitmap,
        stepCount: Int
    ): AiPlanResponse = withContext(Dispatchers.IO) {
        val cleanUrl = serverUrl.trim().trimEnd('/')
        require(cleanUrl.isNotBlank()) { "Сначала укажи URL сервера-посредника во вкладке «ИИ»" }

        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 82, baos)
        val base64Image = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)

        val payload = JSONObject().apply {
            put("imageBase64", base64Image)
            put("stepCount", stepCount.coerceIn(6, 14))
        }.toString()

        val conn = (URL("$cleanUrl/plan").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 20000
            readTimeout = 120000
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }

        conn.outputStream.use { os ->
            os.write(payload.toByteArray(Charsets.UTF_8))
        }

        val code = conn.responseCode
        val responseText = (if (code in 200..299) conn.inputStream else conn.errorStream)
            ?.bufferedReader()?.readText().orEmpty()
        conn.disconnect()

        if (code !in 200..299) {
            throw IllegalStateException("Сервер ИИ вернул ошибку $code: $responseText")
        }

        val root = JSONObject(responseText)
        val title = root.optString("title", "Урок с ИИ").ifBlank { "Урок с ИИ" }
        val arr = root.getJSONArray("steps")
        val steps = mutableListOf<AiPlannedStep>()
        for (i in 0 until arr.length()) {
            val item = arr.getJSONObject(i)
            val boxArr = item.optJSONArray("box")
            val left = (boxArr?.optDouble(0, 0.0) ?: 0.0).toFloat().coerceIn(0f, 0.95f)
            val top = (boxArr?.optDouble(1, 0.0) ?: 0.0).toFloat().coerceIn(0f, 0.95f)
            val right = (boxArr?.optDouble(2, 1.0) ?: 1.0).toFloat().coerceIn(left + 0.05f, 1f)
            val bottom = (boxArr?.optDouble(3, 1.0) ?: 1.0).toFloat().coerceIn(top + 0.05f, 1f)
            steps.add(
                AiPlannedStep(
                    title = item.optString("title", "Этап ${i + 1}"),
                    instruction = item.optString("instruction", "Нарисуй выделенную часть."),
                    detail = item.optString("detail", ""),
                    box = NormalizedBox(left, top, right, bottom)
                )
            )
        }
        if (steps.isEmpty()) {
            throw IllegalStateException("ИИ вернул пустой список этапов")
        }
        AiPlanResponse(title = title, steps = steps)
    }
}
