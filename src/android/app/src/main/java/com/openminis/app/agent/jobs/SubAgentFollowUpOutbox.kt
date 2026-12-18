package com.openminis.app.agent.jobs

import org.json.JSONObject
import java.io.File

/**
 * [T-android-subagent-followup-outbox] Durable outbox for a sub agent's
 * completion callback on its way into the parent conversation.
 *
 * A follow-up used to be delivered exactly once, fire-and-forget: if the
 * parent ViewModel had just been torn down, its provider had not resolved yet
 * (HeadlessChatRunner waits 5 s), or the parent was briefly rejecting prompts,
 * the callback was marked FAILED and lost. Each pending delivery is written
 * here before the first attempt and only removed after the parent accepted it
 * (Running / Queued). Failed attempts stay on disk so the app's next start
 * retries them.
 */
object SubAgentFollowUpOutbox {
    data class Pending(val jobId: String, val parentId: String, val text: String)

    @Volatile
    private var root: File? = null

    @Synchronized
    fun install(filesDir: File) {
        root = File(filesDir, "subagent-followup-outbox").apply { mkdirs() }
    }

    @Synchronized
    fun enqueue(jobId: String, parentId: String, text: String) {
        val dir = root ?: return
        runCatching {
            val json = JSONObject()
                .put("jobId", jobId)
                .put("parentId", parentId)
                .put("text", text)
            fileFor(dir, jobId).writeText(json.toString())
        }
    }

    @Synchronized
    fun remove(jobId: String) {
        val dir = root ?: return
        runCatching { fileFor(dir, jobId).delete() }
    }

    @Synchronized
    fun pending(): List<Pending> {
        val dir = root ?: return emptyList()
        val files = dir.listFiles() ?: return emptyList()
        return files.filter { it.isFile && it.name.endsWith(".json") }.mapNotNull { f ->
            runCatching {
                val o = JSONObject(f.readText())
                Pending(
                    jobId = o.optString("jobId", f.nameWithoutExtension),
                    parentId = o.getString("parentId"),
                    text = o.getString("text"),
                )
            }.getOrNull()
        }
    }

    private fun fileFor(dir: File, jobId: String): File {
        val safe = jobId.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "job" }
        return File(dir, "$safe.json")
    }
}