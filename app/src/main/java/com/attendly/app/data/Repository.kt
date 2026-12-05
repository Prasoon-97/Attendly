package com.attendly.app.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.util.UUID

/**
 * All data lives on the phone: a small JSON file for events/attendance/notes,
 * and the docs folder (filesDir/docs/<eventId>/) for uploaded files.
 */
class Repository private constructor(private val context: Context) {

    private val dataFile = File(context.filesDir, "attendly.json")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeLock = Mutex()

    private val _events = MutableStateFlow(load())
    val events: StateFlow<List<Event>> = _events.asStateFlow()

    fun event(id: String): Event? = _events.value.firstOrNull { it.id == id }

    // ---------- events ----------

    fun createEvent(name: String, emoji: String, colorIndex: Int): String {
        val id = UUID.randomUUID().toString()
        val event = Event(
            id = id,
            name = name.trim(),
            emoji = emoji,
            colorIndex = colorIndex,
            createdAt = System.currentTimeMillis(),
        )
        update { it + event }
        return id
    }

    fun updateEvent(id: String, name: String, emoji: String, colorIndex: Int) =
        editEvent(id) { it.copy(name = name.trim(), emoji = emoji, colorIndex = colorIndex) }

    fun deleteEvent(id: String) {
        update { list -> list.filterNot { it.id == id } }
        scope.launch { File(context.filesDir, "docs/$id").deleteRecursively() }
    }

    // ---------- attendance & notes ----------

    fun mark(eventId: String, date: LocalDate) = editDay(eventId, date) { it.copy(marked = true) }

    fun unmark(eventId: String, date: LocalDate) = editDay(eventId, date) { it.copy(marked = false) }

    fun setNote(eventId: String, date: LocalDate, note: String?) = editDay(eventId, date) {
        it.copy(note = note?.trim()?.takeIf { s -> s.isNotEmpty() })
    }

    // ---------- docs ----------

    fun docsDir(eventId: String): File = File(context.filesDir, "docs/$eventId").apply { mkdirs() }

    fun docFile(eventId: String, doc: DocItem): File = File(docsDir(eventId), doc.fileName)

    fun addDocs(eventId: String, docs: List<DocItem>) = editEvent(eventId) { it.copy(docs = it.docs + docs) }

    fun deleteDoc(eventId: String, doc: DocItem) {
        val file = docFile(eventId, doc)
        editEvent(eventId) { e -> e.copy(docs = e.docs.filterNot { it.id == doc.id }) }
        scope.launch { file.delete() }
    }

    // ---------- internals ----------

    private fun editDay(eventId: String, date: LocalDate, transform: (DayEntry) -> DayEntry) =
        editEvent(eventId) { e ->
            val updated = transform(e.days[date] ?: DayEntry())
            val days = if (updated.isEmpty) e.days - date else e.days + (date to updated)
            e.copy(days = days)
        }

    private fun editEvent(id: String, transform: (Event) -> Event) =
        update { list -> list.map { if (it.id == id) transform(it) else it } }

    private fun update(transform: (List<Event>) -> List<Event>) {
        _events.update(transform)
        scope.launch {
            // Always write the newest state, so out-of-order saves can never lose data.
            writeLock.withLock { save(_events.value) }
        }
    }

    private fun save(list: List<Event>) {
        val root = JSONObject()
        root.put("version", 1)
        val arr = JSONArray()
        list.forEach { e ->
            val days = JSONObject()
            e.days.forEach { (date, entry) ->
                val d = JSONObject()
                d.put("m", entry.marked)
                entry.note?.let { d.put("n", it) }
                days.put(date.toString(), d)
            }
            val docs = JSONArray()
            e.docs.forEach { doc ->
                docs.put(
                    JSONObject()
                        .put("id", doc.id)
                        .put("name", doc.name)
                        .put("file", doc.fileName)
                        .put("mime", doc.mime)
                        .put("size", doc.size)
                        .put("addedAt", doc.addedAt)
                )
            }
            arr.put(
                JSONObject()
                    .put("id", e.id)
                    .put("name", e.name)
                    .put("emoji", e.emoji)
                    .put("color", e.colorIndex)
                    .put("createdAt", e.createdAt)
                    .put("days", days)
                    .put("docs", docs)
            )
        }
        root.put("events", arr)

        val text = root.toString()
        val tmp = File(context.filesDir, "attendly.json.tmp")
        tmp.writeText(text)
        if (!tmp.renameTo(dataFile)) {
            dataFile.writeText(text)
            tmp.delete()
        }
    }

    private fun load(): List<Event> {
        if (!dataFile.exists()) return emptyList()
        return try {
            val root = JSONObject(dataFile.readText())
            val arr = root.optJSONArray("events") ?: return emptyList()
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val days = mutableMapOf<LocalDate, DayEntry>()
                o.optJSONObject("days")?.let { dj ->
                    for (key in dj.keys()) {
                        val d = dj.getJSONObject(key)
                        val entry = DayEntry(
                            marked = d.optBoolean("m", false),
                            note = if (d.has("n")) d.getString("n") else null,
                        )
                        runCatching { LocalDate.parse(key) }.getOrNull()?.let { date ->
                            if (!entry.isEmpty) days[date] = entry
                        }
                    }
                }
                val docs = mutableListOf<DocItem>()
                o.optJSONArray("docs")?.let { dj ->
                    for (j in 0 until dj.length()) {
                        val d = dj.getJSONObject(j)
                        docs += DocItem(
                            id = d.getString("id"),
                            name = d.optString("name", "File"),
                            fileName = d.getString("file"),
                            mime = d.optString("mime", "application/octet-stream"),
                            size = d.optLong("size", 0L),
                            addedAt = d.optLong("addedAt", 0L),
                        )
                    }
                }
                Event(
                    id = o.getString("id"),
                    name = o.optString("name", "Event"),
                    emoji = o.optString("emoji", "✨"),
                    colorIndex = o.optInt("color", 0),
                    createdAt = o.optLong("createdAt", 0L),
                    days = days,
                    docs = docs,
                )
            }
        } catch (t: Throwable) {
            // Keep a copy of an unreadable file instead of silently overwriting it.
            runCatching {
                dataFile.copyTo(
                    File(context.filesDir, "attendly.unreadable.${System.currentTimeMillis()}.json"),
                    overwrite = true,
                )
            }
            emptyList()
        }
    }

    companion object {
        @Volatile
        private var instance: Repository? = null

        fun get(context: Context): Repository =
            instance ?: synchronized(this) {
                instance ?: Repository(context.applicationContext).also { instance = it }
            }
    }
}
