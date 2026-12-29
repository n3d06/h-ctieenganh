package vn.vantu.app

import android.util.AtomicFile
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.util.concurrent.Executors
import kotlin.math.ceil

/** Số ngày chờ trước lần ôn kế tiếp, theo mức nhớ 0..7. */
private val GAP = intArrayOf(0, 1, 2, 4, 8, 16, 30, 60)
const val KNOWN_BOX = 6
const val FIRM_BOX = 4

class Mark(val box: Int, val due: Long, val updated: Long)
class DayLog(val fresh: Int = 0, val reviewed: Int = 0)
data class Settings(
    val target: Int = 10_000, val days: Int = 30, val start: String = "", val rate: Float = 0.9f,
    val autoSpeak: Boolean = true, val typing: Boolean = true, val vibrate: Boolean = true, val theme: String = "auto", val updated: Long = 0,
)
class Plan(val day: Int, val over: Boolean, val done: Int, val today: Int, val quota: Int) {
    val need get() = maxOf(0, quota - today)
}

/** Tiến độ học. Cùng định dạng JSON với mã sao lưu của trang web. */
class Store(private val dict: Dictionary, file: File, private val today: () -> LocalDate = LocalDate::now) {
    private val disk = AtomicFile(file)
    private val io = Executors.newSingleThreadExecutor()
    private val marks = HashMap<String, Mark>()
    private val logs = HashMap<String, DayLog>()

    /** Tăng sau mỗi thay đổi để giao diện vẽ lại. */
    var version by mutableIntStateOf(0); private set
    var settings by mutableStateOf(Settings()); private set
    private var savedVersion = 0

    init {
        if (file.exists()) runCatching { merge(JSONObject(disk.readFully().decodeToString())) }
        savedVersion = version
    }

    private fun now() = System.currentTimeMillis() / 1000
    fun mark(w: Word): Mark? { version; return marks[w.text] }
    fun learned(w: Word) = (mark(w)?.box ?: 0) >= 1
    fun countLearned(list: List<Word>) = list.count(::learned)
    fun countFirm() = dict.words.count { (mark(it)?.box ?: 0) >= FIRM_BOX }
    fun fresh(list: List<Word>) = list.filter { mark(it) == null }
    fun due(list: List<Word> = dict.words): List<Word> {
        val d = today().toEpochDay()
        return list.filter { w -> mark(w)?.let { it.due <= d } == true }.sortedBy { mark(it)!!.box }
    }
    fun isDue(w: Word) = mark(w)?.let { it.due <= today().toEpochDay() } == true
    fun log(day: LocalDate = today()): DayLog { version; return logs[day.toString()] ?: DayLog() }

    fun set(w: Word, box: Int, reviewed: Boolean = false) {
        val firstTime = box >= 1 && !learned(w)
        marks[w.text] = Mark(box, today().toEpochDay() + GAP[box], now())
        val l = log()
        logs[today().toString()] = DayLog(l.fresh + if (firstTime) 1 else 0, l.reviewed + if (reviewed) 1 else 0)
        if (settings.start.isEmpty()) settings = settings.copy(start = today().toString(), updated = now())
        changed()
    }

    fun countReview() {
        val l = log()
        logs[today().toString()] = DayLog(l.fresh, l.reviewed + 1)
        changed()
    }

    fun forget(w: Word) { // vẫn tính là đã học, chỉ ôn lại từ đầu
        marks[w.text] = Mark(minOf(mark(w)?.box ?: 0, 1), today().toEpochDay(), now())
        changed()
    }

    fun update(change: (Settings) -> Settings) { settings = change(settings).copy(updated = now()); changed() }

    fun plan(): Plan {
        val s = settings
        val done = countLearned(dict.words.take(s.target))
        val day = if (s.start.isEmpty()) 0 else maxOf(0, (today().toEpochDay() - LocalDate.parse(s.start).toEpochDay()).toInt())
        val n = log().fresh
        val left = maxOf(0, s.target - maxOf(0, done - n))
        val quota = if (day >= s.days) ceil(s.target / s.days.toDouble()) else ceil(left / (s.days - day).toDouble())
        return Plan(day, day >= s.days, done, n, minOf(left, quota.toInt()))
    }

    fun streak(): Int {
        fun active(d: LocalDate) = log(d).run { fresh + reviewed > 0 }
        var d = today()
        if (!active(d)) d = d.minusDays(1)
        var n = 0
        while (active(d)) { n++; d = d.minusDays(1) }
        return n
    }

    // ---- Lưu và sao lưu
    private fun changed() { version++ }

    fun export(): String = JSONObject().apply {
        put("w", JSONObject().also { o -> marks.forEach { (k, m) -> o.put(k, JSONArray(listOf(m.box, m.due, m.updated))) } })
        put("log", JSONObject().also { o -> logs.forEach { (k, l) -> o.put(k, JSONObject().put("n", l.fresh).put("r", l.reviewed)) } })
        val s = settings
        put("meta", JSONObject().put("target", s.target).put("days", s.days).put("start", s.start).put("rate", Math.round(s.rate * 100) / 100.0)
            .put("auto", s.autoSpeak).put("typing", s.typing).put("vib", s.vibrate).put("theme", s.theme).put("upd", s.updated))
    }.toString()

    /** Trả về false nếu mã không đúng. Từ nào sửa sau thì giữ. */
    fun import(code: String): Boolean {
        val o = runCatching { JSONObject(code.trim()) }.getOrNull()?.takeIf { it.optJSONObject("w") != null } ?: return false
        merge(o)
        return true
    }

    private fun merge(o: JSONObject) {
        o.optJSONObject("w")?.let { w ->
            for (k in w.keys()) {
                val a = w.optJSONArray(k) ?: continue
                if (a.length() != 3 || k !in dict.byText) continue
                val m = Mark(a.optInt(0).coerceIn(0, 7), a.optLong(1), a.optLong(2))
                if (m.updated > (marks[k]?.updated ?: -1)) marks[k] = m
            }
        }
        o.optJSONObject("log")?.let { l ->
            for (k in l.keys()) {
                if (runCatching { LocalDate.parse(k) }.isFailure) continue
                val d = l.optJSONObject(k) ?: continue
                val old = logs[k] ?: DayLog()
                logs[k] = DayLog(maxOf(old.fresh, d.optInt("n")), maxOf(old.reviewed, d.optInt("r")))
            }
        }
        o.optJSONObject("meta")?.let { m ->
            if (m.optLong("upd") > settings.updated) settings = Settings(
                target = m.optInt("target").takeIf { it in TARGETS } ?: 10_000,
                days = m.optInt("days").takeIf { it in 7..365 } ?: 30,
                start = m.optString("start").takeIf { runCatching { LocalDate.parse(it) }.isSuccess } ?: "",
                rate = m.optDouble("rate", 0.9).toFloat().coerceIn(0.5f, 1.2f),
                autoSpeak = m.optBoolean("auto", true), typing = m.optBoolean("typing", true), vibrate = m.optBoolean("vib", true),
                theme = m.optString("theme").takeIf { it == "light" || it == "dark" } ?: "auto", updated = m.optLong("upd"),
            )
        }
        changed()
    }

    fun reset() {
        marks.clear(); logs.clear()
        settings = Settings(updated = now())
        changed()
    }

    /** Ghi ra đĩa nếu có thay đổi; ghi ở luồng nền. */
    fun save() {
        if (savedVersion == version) return
        savedVersion = version
        val text = export()
        io.execute {
            val out = disk.startWrite()
            try { out.write(text.toByteArray()); disk.finishWrite(out) } catch (e: java.io.IOException) { disk.failWrite(out) }
        }
    }

    companion object { val TARGETS = listOf(1000, 3000, 5000, 10_000) }
}
