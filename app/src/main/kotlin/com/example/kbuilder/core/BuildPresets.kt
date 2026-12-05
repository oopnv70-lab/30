package com.example.kbuilder.core

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** 一套命名好的构建卡片配置，编译时可选择使用。 */
data class BuildPreset(
    val id: String,
    val name: String,
    val steps: List<BuildStep>,
)

object BuildPresets {

    private const val FILE = "build-presets.json"

    fun load(context: Context): List<BuildPreset> {
        val file = File(context.filesDir, FILE)
        if (!file.isFile) return emptyList()
        return runCatching {
            val array = JSONArray(file.readText())
            (0 until array.length()).mapNotNull { i ->
                val obj = array.optJSONObject(i) ?: return@mapNotNull null
                val id = obj.optString("id").ifBlank { return@mapNotNull null }
                val name = obj.optString("name").ifBlank { return@mapNotNull null }
                val steps = obj.optJSONArray("steps")?.let { parseSteps(it) } ?: emptyList()
                BuildPreset(id, name, steps)
            }
        }.getOrDefault(emptyList())
    }

    fun save(context: Context, presets: List<BuildPreset>) {
        val array = JSONArray()
        presets.forEach { preset ->
            val steps = JSONArray()
            preset.steps.forEach { step ->
                steps.put(
                    JSONObject().apply {
                        put("id", step.id)
                        put("label", step.label)
                        put("kind", step.kind)
                        put("scriptPath", step.scriptPath.orEmpty())
                        put("movable", step.movable)
                        put("removable", step.removable)
                    },
                )
            }
            array.put(
                JSONObject().apply {
                    put("id", preset.id)
                    put("name", preset.name)
                    put("steps", steps)
                },
            )
        }
        val file = File(context.filesDir, FILE)
        file.parentFile?.mkdirs()
        file.writeText(array.toString())
    }

    private fun parseSteps(array: JSONArray): List<BuildStep> =
        (0 until array.length()).mapNotNull { i ->
            val obj = array.optJSONObject(i) ?: return@mapNotNull null
            val id = obj.optString("id").ifBlank { return@mapNotNull null }
            BuildStep(
                id = id,
                label = obj.optString("label"),
                kind = obj.optString("kind"),
                scriptPath = obj.optString("scriptPath").ifBlank { null },
                movable = obj.optBoolean("movable", true),
                removable = obj.optBoolean("removable", true),
            )
        }
}
