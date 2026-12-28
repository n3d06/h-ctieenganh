package vn.vantu.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class Step { NEW, PICK_MEANING, PICK_WORD, TYPE, FLIP }
/** Thẻ rời màn hình theo hướng nào: thuộc, đã biết sẵn, hay trở lại chồng bài. */
enum class Exit { DONE, KNOWN, BACK }
enum class Phase { ASK, REVEALED, RIGHT, WRONG, END }

/** Một lượt học 20 từ mới hoặc ôn tối đa 40 từ. */
class Session private constructor(private val dict: Dictionary, private val store: Store, val pool: List<Word>, val review: Boolean) {
    private class Item(var word: Word, val step: Step)

    private val queue = ArrayDeque<Item>()
    private val spare = ArrayDeque<Word>()
    val wrong = LinkedHashSet<Word>()
    val gained = ArrayList<Word>()
    var exit = Exit.DONE; private set
    var total = 0; private set
    var done = 0; private set
    var added = 0; private set
    var known = 0; private set
    var options: List<Word> = emptyList(); private set
    var chosen = -1; private set

    /** Đổi mỗi khi sang câu mới. */
    var turn by mutableIntStateOf(0); private set
    var phase by mutableStateOf(Phase.ASK); private set

    val word get() = queue.first().word
    val step get() = queue.first().step

    private fun begin() { total = queue.size; show() }

    private fun show() {
        chosen = -1
        val item = queue.firstOrNull()
        options = when (item?.step) {
            Step.PICK_MEANING -> choices(item.word) { it.meaning }
            Step.PICK_WORD -> choices(item.word) { it.text }
            else -> emptyList()
        }
        phase = if (item == null) Phase.END else Phase.ASK
        turn++
    }

    private fun senses(w: Word) = w.meaning.split(Regex("[,;]\\s*")).toSet()

    private fun choices(w: Word, label: (Word) -> String): List<Word> {
        val near = dict.words.subList(maxOf(0, w.index - 400), minOf(dict.words.size, w.index + 400)).shuffled()
        val mine = senses(w)
        return (near.filter { it.pos == w.pos } + near).asSequence()
            .filter { it !== w && label(it) != label(w) && senses(it).none(mine::contains) }
            .distinctBy(label).take(3).toList().plus(w).shuffled()
    }

    private fun advance(ok: Boolean) {
        val item = queue.removeFirst()
        exit = if (ok) Exit.DONE else Exit.BACK
        if (ok) done++ else { wrong += item.word; queue.add(minOf(3, queue.size), item) }
        show()
    }

    fun study() { if (phase == Phase.ASK && step == Step.NEW) advance(true) }

    fun alreadyKnown() {
        if (phase != Phase.ASK || step != Step.NEW) return
        val w = word
        exit = Exit.KNOWN
        store.set(w, KNOWN_BOX)
        known++
        val next = if (known <= 60) spare.removeFirstOrNull() else null
        if (next != null) queue.forEach { if (it.word === w) it.word = next }
        else { val n = queue.size; queue.removeAll { it.word === w }; total -= n - queue.size }
        show()
    }

    fun reveal() { if (phase == Phase.ASK && step == Step.FLIP) phase = Phase.REVEALED }

    fun grade(remembered: Boolean) {
        if (phase != Phase.REVEALED) return
        val w = word
        if (remembered) store.set(w, if (w in wrong) 1 else ((store.mark(w)?.box ?: 0) + 1).coerceIn(1, 7), reviewed = true)
        else store.forget(w)
        advance(remembered)
    }

    fun choose(i: Int) { if (phase == Phase.ASK && i in options.indices) { chosen = i; settle(options[i] === word) } }

    fun type(answer: String) {
        fun norm(s: String) = s.lowercase().filter { it in 'a'..'z' }
        if (phase == Phase.ASK && step == Step.TYPE && norm(answer).isNotEmpty()) settle(norm(answer) == norm(word.text))
    }

    fun giveUp() { if (phase == Phase.ASK) settle(false) }

    private fun settle(ok: Boolean) {
        val w = word
        if (step == Step.PICK_MEANING) { if (store.mark(w) == null) store.set(w, 0) }
        else if (ok) { store.set(w, 1); added++; gained += w }
        else store.set(w, 0)
        phase = if (ok) Phase.RIGHT else Phase.WRONG
    }

    fun next() { if (phase == Phase.RIGHT) advance(true) else if (phase == Phase.WRONG) advance(false) }

    fun remaining() = if (review) store.due(pool).size else store.fresh(pool).size

    companion object {
        fun learn(dict: Dictionary, store: Store, pool: List<Word>): Session? {
            val fresh = store.fresh(pool)
            if (fresh.isEmpty()) return null
            val s = Session(dict, store, pool, false)
            val batch = fresh.take(20)
            for (g in batch.chunked(5)) {
                g.forEach { s.queue += Item(it, Step.NEW) }
                g.shuffled().forEach { s.queue += Item(it, Step.PICK_MEANING) }
            }
            batch.shuffled().forEach { s.queue += Item(it, if (store.settings.typing) Step.TYPE else Step.PICK_WORD) }
            s.spare += fresh.drop(20).take(60)
            s.begin()
            return s
        }

        fun review(dict: Dictionary, store: Store, pool: List<Word>): Session? {
            val due = store.due(pool).take(40)
            if (due.isEmpty()) return null
            return Session(dict, store, pool, true).apply { due.forEach { queue += Item(it, Step.FLIP) }; begin() }
        }
    }
}
