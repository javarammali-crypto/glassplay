package com.glassplay.app.data

import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

/** What was playing, so Continue Watching can show it. */
data class ResumeTitle(
    val metaId: String,
    val type: String,
    val name: String,
    val poster: String?,
    val background: String?,
    /** "S2 E5", for episodes. */
    val episodeLabel: String?,
)

/** Where playback of one movie or episode stopped. */
data class ResumePoint(val positionMs: Long, val durationMs: Long, val updatedAt: Long, val title: ResumeTitle? = null) {
    val fraction: Float get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    val remainingMs: Long get() = (durationMs - positionMs).coerceAtLeast(0)
}

/**
 * Remembers only where each video was stopped, on this phone, so Play can pick up from
 * there. Nothing else about what's been watched is kept. A video that's played to its end
 * is forgotten, so it starts from the beginning next time.
 */
class ResumePoints(private val prefs: SharedPreferences) {
    private val _points = MutableStateFlow(load())
    val points: StateFlow<Map<String, ResumePoint>> = _points

    init {
        // Earlier versions kept a full watch history; it isn't used any more.
        if (prefs.contains(OLD_ENTRIES) || prefs.contains(OLD_PROGRESS)) {
            prefs.edit().remove(OLD_ENTRIES).remove(OLD_PROGRESS).apply()
        }
    }

    fun get(videoId: String): ResumePoint? = _points.value[videoId]

    /** For Continue Watching: the latest unfinished video of each title, newest first. */
    fun continueWatching(points: Map<String, ResumePoint>): List<Pair<String, ResumePoint>> =
        points.entries.filter { it.value.title != null }
            .sortedByDescending { it.value.updatedAt }
            .distinctBy { it.value.title!!.metaId }
            .map { it.key to it.value }

    /** Takes a title off Continue Watching (every episode of it). */
    @Synchronized
    fun removeTitle(metaId: String) {
        _points.value = _points.value.filterValues { it.title?.metaId != metaId }
        persist()
    }

    @Synchronized
    fun save(videoId: String, positionMs: Long, durationMs: Long, title: ResumeTitle? = null) {
        val nearEnd = durationMs > 0 && positionMs >= durationMs - maxOf(durationMs / 20, 60_000L)
        _points.value = if (positionMs < MIN_POSITION_MS || nearEnd) {
            _points.value - videoId
        } else {
            (_points.value + (videoId to ResumePoint(positionMs, durationMs, System.currentTimeMillis(), title ?: _points.value[videoId]?.title)))
                .entries.sortedByDescending { it.value.updatedAt }.take(MAX_POINTS).associate { it.key to it.value }
        }
        persist()
    }

    @Synchronized
    fun clear(videoId: String) {
        _points.value = _points.value - videoId
        persist()
    }

    private fun persist() {
        val o = JSONObject()
        _points.value.forEach { (k, v) ->
            val j = JSONObject().put("p", v.positionMs).put("d", v.durationMs).put("t", v.updatedAt)
            v.title?.let { t ->
                j.put("m", t.metaId).put("ty", t.type).put("n", t.name)
                t.poster?.let { j.put("po", it) }
                t.background?.let { j.put("bg", it) }
                t.episodeLabel?.let { j.put("ep", it) }
            }
            o.put(k, j)
        }
        prefs.edit().putString(KEY, o.toString()).apply()
    }

    private fun load(): Map<String, ResumePoint> = try {
        val o = JSONObject(prefs.getString(KEY, "{}") ?: "{}")
        buildMap {
            o.keys().forEach { k ->
                o.optJSONObject(k)?.let { v ->
                    val title = v.str("m")?.let { m ->
                        ResumeTitle(m, v.str("ty") ?: TYPE_MOVIE, v.str("n") ?: "", v.str("po"), v.str("bg"), v.str("ep"))
                    }
                    put(k, ResumePoint(v.optLong("p"), v.optLong("d"), v.optLong("t"), title))
                }
            }
        }
    } catch (e: Exception) {
        emptyMap()
    }

    private companion object {
        const val KEY = "resume_points"
        const val OLD_ENTRIES = "watch_entries"
        const val OLD_PROGRESS = "video_progress"
        const val MIN_POSITION_MS = 30_000L
        const val MAX_POINTS = 300
    }
}

class RecentSearches(private val prefs: SharedPreferences) {
    private val _items = MutableStateFlow(load())
    val items: StateFlow<List<String>> = _items

    fun add(query: String) {
        val q = query.trim()
        if (q.length < 2) return
        _items.value = (listOf(q) + _items.value.filterNot { it.equals(q, ignoreCase = true) }).take(10)
        prefs.edit().putString(KEY, JSONArray(_items.value).toString()).apply()
    }

    fun remove(query: String) {
        _items.value = _items.value.filterNot { it == query }
        prefs.edit().putString(KEY, JSONArray(_items.value).toString()).apply()
    }

    fun clear() {
        _items.value = emptyList()
        prefs.edit().remove(KEY).apply()
    }

    private fun load(): List<String> = try {
        val arr = JSONArray(prefs.getString(KEY, "[]"))
        (0 until arr.length()).map { arr.getString(it) }
    } catch (e: Exception) {
        emptyList()
    }

    companion object {
        private const val KEY = "recent_searches"
    }
}

/** Length from runtimes like "152 min", "2h 32min", "45m" or "PT2H32M"; 0 if there's no number. */
fun parseRuntimeMs(runtime: String?): Long {
    if (runtime.isNullOrBlank()) return 0
    Regex("^PT(?:(\\d+)H)?(?:(\\d+)M)?", RegexOption.IGNORE_CASE).find(runtime.trim())?.let { m ->
        val h = m.groupValues[1].toLongOrNull() ?: 0
        val min = m.groupValues[2].toLongOrNull() ?: 0
        if (h + min > 0) return (h * 60 + min) * 60_000
    }
    val hours = Regex("(\\d+)\\s*h").find(runtime)?.groupValues?.get(1)?.toLongOrNull() ?: 0
    val minutes = Regex("(\\d+)\\s*m").find(runtime)?.groupValues?.get(1)?.toLongOrNull()
        ?: if (hours == 0L) Regex("(\\d+)").find(runtime)?.groupValues?.get(1)?.toLongOrNull() ?: 0 else 0
    return (hours * 60 + minutes) * 60_000
}
