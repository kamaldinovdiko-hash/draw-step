package com.drawstep.app.data

import android.content.Context
import com.drawstep.app.domain.DrawingStep
import com.drawstep.app.domain.DrawingTutorial
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

object TutorialRepository {
    private const val INDEX_FILE = "tutorials_index.json"
    private const val PREFS_NAME = "drawstep_prefs"
    private const val KEY_SERVER_URL = "ai_server_url"

    fun getServerUrl(context: Context): String {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SERVER_URL, "") ?: ""
    }

    fun saveServerUrl(context: Context, url: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SERVER_URL, url.trim().trimEnd('/'))
            .apply()
    }

    fun loadAll(context: Context): List<DrawingTutorial> {
        val file = File(context.filesDir, INDEX_FILE)
        if (!file.exists()) return emptyList()
        return try {
            val arr = JSONArray(file.readText())
            val list = mutableListOf<DrawingTutorial>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val stepsArr = obj.getJSONArray("steps")
                val steps = mutableListOf<DrawingStep>()
                for (j in 0 until stepsArr.length()) {
                    val s = stepsArr.getJSONObject(j)
                    steps.add(
                        DrawingStep(
                            number = s.getInt("number"),
                            title = s.getString("title"),
                            instruction = s.getString("instruction"),
                            detail = s.getString("detail"),
                            imagePath = s.getString("imagePath")
                        )
                    )
                }
                list.add(
                    DrawingTutorial(
                        id = obj.getString("id"),
                        title = obj.getString("title"),
                        originalImagePath = obj.getString("originalImagePath"),
                        totalSteps = obj.getInt("totalSteps"),
                        detailLevelLabel = obj.getString("detailLevelLabel"),
                        createdAt = obj.getLong("createdAt"),
                        steps = steps
                    )
                )
            }
            list.filter { it.steps.isNotEmpty() }.sortedByDescending { it.createdAt }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveAll(context: Context, tutorials: List<DrawingTutorial>) {
        val arr = JSONArray()
        for (t in tutorials) {
            val stepsArr = JSONArray()
            for (s in t.steps) {
                stepsArr.put(
                    JSONObject().apply {
                        put("number", s.number)
                        put("title", s.title)
                        put("instruction", s.instruction)
                        put("detail", s.detail)
                        put("imagePath", s.imagePath)
                    }
                )
            }
            arr.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("title", t.title)
                    put("originalImagePath", t.originalImagePath)
                    put("totalSteps", t.totalSteps)
                    put("detailLevelLabel", t.detailLevelLabel)
                    put("createdAt", t.createdAt)
                    put("steps", stepsArr)
                }
            )
        }
        File(context.filesDir, INDEX_FILE).writeText(arr.toString())
    }

    fun deleteTutorial(context: Context, tutorial: DrawingTutorial, current: List<DrawingTutorial>): List<DrawingTutorial> {
        val folder = File(context.filesDir, "tutorials/${tutorial.id}")
        if (folder.exists()) {
            folder.deleteRecursively()
        }
        val updated = current.filterNot { it.id == tutorial.id }
        saveAll(context, updated)
        return updated
    }
}
