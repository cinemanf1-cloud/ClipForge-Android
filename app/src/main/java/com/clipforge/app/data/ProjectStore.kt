package com.clipforge.app.data

import android.content.Context
import org.json.JSONObject
import java.io.File

/** Saves projects as JSON files inside the app's private storage. */
class ProjectStore(context: Context) {
    private val dir = File(context.filesDir, "projects").apply { mkdirs() }

    fun save(p: Project) {
        val f = File(dir, "${p.id}.json")
        val tmp = File(dir, "${p.id}.json.tmp")
        tmp.writeText(ProjectJson.toJson(p).toString())
        tmp.renameTo(f)
    }

    fun load(id: String): Project? = try {
        ProjectJson.fromJson(JSONObject(File(dir, "$id.json").readText()))
    } catch (e: Exception) {
        null
    }

    fun list(): List<Project> = dir.listFiles { f -> f.name.endsWith(".json") }
        ?.mapNotNull { f -> try { ProjectJson.fromJson(JSONObject(f.readText())) } catch (e: Exception) { null } }
        ?.sortedByDescending { it.updatedAt }
        ?: emptyList()

    fun delete(id: String) {
        File(dir, "$id.json").delete()
    }
}
