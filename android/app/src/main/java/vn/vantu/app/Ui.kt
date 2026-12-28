package vn.vantu.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale

private val Green = Color(0xFF19703F)
private val Red = Color(0xFFC0303A)
private val Light = lightColorScheme(
    primary = Color(0xFF1D5FD1), onPrimary = Color.White, background = Color.White, surface = Color.White,
    onBackground = Color(0xFF1F2328), onSurface = Color(0xFF1F2328), onSurfaceVariant = Color(0xFF59636E),
    surfaceVariant = Color(0xFFECEFF3), surfaceContainer = Color(0xFFF6F7F9), secondaryContainer = Color(0xFFDCE7FB),
    onSecondaryContainer = Color(0xFF1D5FD1), outlineVariant = Color(0xFFD9DEE5),
)
private val Dark = darkColorScheme(
    primary = Color(0xFF8AB6FF), onPrimary = Color(0xFF0B2350), background = Color(0xFF16191D), surface = Color(0xFF16191D),
    onBackground = Color(0xFFE8EBEF), onSurface = Color(0xFFE8EBEF), onSurfaceVariant = Color(0xFFA5AFBA),
    surfaceVariant = Color(0xFF2A3038), surfaceContainer = Color(0xFF1F242A), secondaryContainer = Color(0xFF263B5E),
    onSecondaryContainer = Color(0xFF8AB6FF), outlineVariant = Color(0xFF3A424C),
)

@Composable
fun AppTheme(content: @Composable () -> Unit) = MaterialTheme(if (isSystemInDarkTheme()) Dark else Light, content = content)

enum class Tab(val label: String, val icon: Int) {
    TODAY("Hôm nay", R.drawable.ic_today), TOPICS("Chủ đề", R.drawable.ic_topics), PROGRESS("Tiến độ", R.drawable.ic_progress)
}

class AppModel(val dict: Dictionary, val store: Store, private val speak: (Int, Float) -> Unit, val hush: () -> Unit, private val vibrate: (Buzz) -> Unit) {
    var tab by mutableStateOf(Tab.TODAY)
    var topic by mutableStateOf<String?>(null)
    var session by mutableStateOf<Session?>(null)
    var query by mutableStateOf("")

    fun say(w: Word) = speak(w.index, store.settings.rate)
    fun buzz(kind: Buzz) { if (store.settings.vibrate) vibrate(kind) }
    fun learn(pool: List<Word>) { buzz(Buzz.TAP); session = Session.learn(dict, store, pool) }
    fun review(pool: List<Word>) { buzz(Buzz.TAP); session = Session.review(dict, store, pool) }
    fun closeSession() { hush(); store.save(); session = null }
}

private val numbers = NumberFormat.getIntegerInstance(Locale("vi", "VN"))
private fun fmt(n: Int): String = numbers.format(n)
private fun share(a: Int, b: Int) = if (b == 0) 0f else (a.toFloat() / b).coerceIn(0f, 1f)

@Composable
fun App(m: AppModel?) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        if (m == null) {
            Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
            return@Surface
        }
        val session = m.session
        if (session != null) return@Surface StudyScreen(m, session)
        BackHandler(m.topic != null || m.tab != Tab.TODAY) { if (m.topic != null) m.topic = null else m.tab = Tab.TODAY }
        Scaffold(bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = m.tab == t, onClick = { m.tab = t; m.topic = null },
                        icon = { Icon(painterResource(t.icon), null) }, label = { Text(t.label) },
                    )
                }
            }
        }) { pad ->
            Box(Modifier.padding(pad).consumeWindowInsets(pad).fillMaxSize()) {
                val topic = m.topic
                when {
                    m.tab == Tab.TODAY -> TodayScreen(m)
                    m.tab == Tab.PROGRESS -> ProgressScreen(m)
                    topic != null -> TopicScreen(m, topic)
                    else -> TopicsScreen(m)
                }
            }
        }
    }
}

// ---------- Thành phần chung ----------
@Composable private fun Title(t: String) = Text(t, fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold)
@Composable private fun Heading(t: String) = Text(t, fontSize = 19.sp, fontWeight = FontWeight.Bold)
@Composable private fun Soft(t: String, modifier: Modifier = Modifier) = Text(t, modifier, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)

@Composable
private fun Bar(value: Float, modifier: Modifier = Modifier) = LinearProgressIndicator(
    { value }, modifier.fillMaxWidth().height(8.dp), trackColor = MaterialTheme.colorScheme.surfaceVariant,
    strokeCap = StrokeCap.Round, gapSize = 0.dp, drawStopIndicator = {},
)

@Composable
private fun BigButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, main: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    val size = modifier.heightIn(min = 54.dp)
    if (main) Button(onClick, size, enabled, shape) { Text(text, fontSize = 17.sp, textAlign = TextAlign.Center) }
    else FilledTonalButton(onClick, size, enabled, shape, ButtonDefaults.filledTonalButtonColors(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurface)) {
        Text(text, fontSize = 17.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun Speak(m: AppModel, w: Word) = IconButton({ m.say(w) }) {
    Icon(painterResource(R.drawable.ic_volume), "Nghe: ${w.text}", tint = MaterialTheme.colorScheme.primary)
}

@Composable
private fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) = Surface(
    modifier.fillMaxWidth(), RoundedCornerShape(12.dp), MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
) { Column(Modifier.padding(20.dp), Arrangement.spacedBy(12.dp), content = content) }

@Composable
private fun Page(content: @Composable ColumnScope.() -> Unit) = Box(Modifier.fillMaxSize().imePadding(), Alignment.TopCenter) {
    Column(Modifier.widthIn(max = 640.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(16.dp), content = content)
}

// ---------- Hôm nay ----------
@Composable
private fun TodayScreen(m: AppModel) = Page {
    val version = m.store.version
    val settings = m.store.settings
    val pool = remember(settings.target) { m.dict.words.take(settings.target) }
    val plan = remember(version, settings) { m.store.plan() }
    val due = remember(version) { m.store.due().size }
    val left = remember(version, settings.target) { m.store.fresh(pool).size }
    Panel {
        Title(if (plan.over) "Ngày ${plan.day + 1}" else "Ngày ${plan.day + 1} trên ${settings.days}")
        Text(
            when { plan.need > 0 -> "Còn ${fmt(plan.need)} từ mới hôm nay"; plan.done >= settings.target -> "Đã học hết danh sách"; else -> "Xong từ mới hôm nay" },
            fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
        )
        Bar(share(plan.today, plan.quota))
        Soft("Đã học ${fmt(plan.today)} trên ${fmt(plan.quota)} từ, ôn ${fmt(m.store.log().reviewed)} lượt")
        if (left > 0) BigButton("Học ${minOf(20, left)} từ tiếp theo", Modifier.fillMaxWidth()) { m.learn(pool) }
        BigButton("Ôn ${fmt(due)} từ", Modifier.fillMaxWidth(), due > 0, main = false) { m.review(m.dict.words) }
    }
    Spacer(Modifier.height(4.dp))
    Heading("Đã học ${fmt(plan.done)} trên ${fmt(settings.target)} từ")
    listOf(Triple("1.000 từ đầu", 0, 1000), Triple("Đến 3.000", 1000, 3000), Triple("Đến 6.000", 3000, 6000), Triple("Đến 10.000", 6000, 10_000))
        .filter { it.second < settings.target }.forEach { (name, from, to) ->
            val list = m.dict.words.subList(from, to)
            val n = remember(version) { m.store.countLearned(list) }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row { Text(name, Modifier.weight(1f)); Text(fmt(n)) }
                Bar(share(n, list.size))
            }
        }
    Soft("3.000 mục đầu phủ khoảng 93% số từ người ta nói trong phim, nên hãy học chắc phần này trước.")
}

// ---------- Chủ đề ----------
@Composable
private fun TopicsScreen(m: AppModel) {
    val hits = remember(m.query) { m.dict.search(m.query) }
    LazyColumn(Modifier.fillMaxSize().imePadding(), contentPadding = PaddingValues(16.dp)) {
        item {
            Title("${m.dict.byTopic.size} chủ đề")
            OutlinedTextField(m.query, { m.query = it }, Modifier.fillMaxWidth().padding(vertical = 12.dp), placeholder = { Text("Tìm từ tiếng Anh hoặc nghĩa tiếng Việt") }, singleLine = true)
        }
        if (m.query.isNotBlank()) {
            if (hits.isEmpty()) item { Soft("Không có “${m.query.trim()}” trong danh sách. Thử dạng gốc, ví dụ “go” thay cho “went”.") }
            items(hits, { it.index }) { WordRow(m, it) }
        } else GROUPS.forEach { (group, topics) ->
            item { Box(Modifier.padding(top = 16.dp, bottom = 4.dp)) { Heading(group) } }
            items(topics.entries.filter { it.key in m.dict.byTopic }, { it.key }) { (key, name) ->
                val list = m.dict.byTopic.getValue(key)
                val n = remember(m.store.version) { m.store.countLearned(list) }
                Column(Modifier.fillMaxWidth().clickable { m.topic = key }.padding(vertical = 12.dp), Arrangement.spacedBy(8.dp)) {
                    Row { Text(name, Modifier.weight(1f), fontWeight = FontWeight.Medium, fontSize = 17.sp); Soft("${fmt(n)} / ${fmt(list.size)}") }
                    Bar(share(n, list.size))
                }
            }
        }
    }
}

@Composable
private fun TopicScreen(m: AppModel, topic: String) {
    val list = m.dict.byTopic.getValue(topic)
    val version = m.store.version
    val learned = remember(version) { m.store.countLearned(list) }
    val fresh = remember(version) { m.store.fresh(list).size }
    val due = remember(version) { m.store.due(list).size }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
        item {
            IconButton({ m.topic = null }) { Icon(painterResource(R.drawable.ic_back), "Tất cả chủ đề") }
            Title(TOPICS.getValue(topic))
            Soft("Đã học ${fmt(learned)} trên ${fmt(list.size)} từ", Modifier.padding(top = 4.dp))
            Row(Modifier.padding(vertical = 14.dp), Arrangement.spacedBy(10.dp)) {
                BigButton("Học ${minOf(20, fresh)} từ", Modifier.weight(1f), fresh > 0) { m.learn(list) }
                BigButton("Ôn ${fmt(due)} từ", Modifier.weight(1f), due > 0, main = false) { m.review(list) }
            }
        }
        items(list, { it.index }) { WordRow(m, it) }
    }
}

@Composable
private fun WordRow(m: AppModel, w: Word) {
    val box = m.store.mark(w)?.box
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Speak(m, w)
        Column(Modifier.weight(1f).padding(horizontal = 6.dp)) {
            Text(w.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(w.meaning)
            Soft("${w.ipa} ${w.posName}".trim())
        }
        if (box != null) Text(
            when { box < 1 -> "Đang học"; box >= FIRM_BOX -> "Nhớ chắc"; else -> "Đã học" }, fontSize = 13.sp,
            color = if (box < 1) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
        )
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

// ---------- Tiến độ ----------
@Composable
private fun ProgressScreen(m: AppModel) = Page {
    val store = m.store
    val version = store.version
    val s = store.settings
    val clipboard = LocalClipboardManager.current
    var note by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var asking by remember { mutableStateOf(false) }
    val figures = remember(version) {
        listOf(store.countLearned(m.dict.words) to "từ đã học", store.countFirm() to "từ nhớ chắc", store.due().size to "từ cần ôn hôm nay", store.streak() to "ngày học liên tiếp")
    }
    Title("Tiến độ")
    figures.chunked(2).forEach { row ->
        Row { row.forEach { (n, t) -> Column(Modifier.weight(1f)) { Text(fmt(n), fontSize = 30.sp, fontWeight = FontWeight.Bold); Soft(t) } } }
    }
    Heading("Từ mới 7 ngày gần đây")
    val week = (0L..6L).map { LocalDate.now().minusDays(it) }
    val top = maxOf(1, week.maxOf { store.log(it).fresh })
    week.forEach { d ->
        val n = store.log(d).fresh
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${d.dayOfMonth}/${d.monthValue}", Modifier.width(72.dp), maxLines = 1)
            Bar(share(n, top), Modifier.weight(1f))
            Text(fmt(n), Modifier.width(52.dp), textAlign = TextAlign.End)
        }
    }
    Heading("Kế hoạch")
    Choice("Mục tiêu", Store.TARGETS.map { it to "${fmt(it)} từ" }, s.target) { v -> store.update { it.copy(target = v) } }
    Choice("Số ngày", listOf(30, 45, 60, 90, 180).let { if (s.days in it) it else (it + s.days).sorted() }.map { it to "$it ngày" }, s.days) { v -> store.update { it.copy(days = v) } }
    Heading("Giọng đọc và kiểm tra")
    val sample = m.dict.byText["vocabulary"] ?: m.dict.words.first()
    Choice("Tốc độ đọc", listOf(0.7f to "Chậm", 0.9f to "Vừa", 1f to "Bình thường", 1.15f to "Nhanh"), s.rate) { v -> store.update { it.copy(rate = v) }; m.say(sample) }
    BigButton("Nghe thử", Modifier.fillMaxWidth(), main = false) { m.say(sample) }
    Toggle("Tự đọc từ khi mở thẻ", s.autoSpeak) { v -> store.update { it.copy(autoSpeak = v) } }
    Toggle("Kiểm tra bằng cách gõ từ", s.typing) { v -> store.update { it.copy(typing = v) } }
    Toggle("Rung khi bấm và khi trả lời", s.vibrate) { v -> store.update { it.copy(vibrate = v) }; m.buzz(Buzz.RIGHT) }
    Heading("Sao lưu")
    Soft("Tiến độ nằm trên máy này. Sao chép mã để chuyển sang máy khác hoặc sang trang web.")
    BigButton("Sao chép mã tiến độ", Modifier.fillMaxWidth(), main = false) { clipboard.setText(AnnotatedString(store.export())); note = "Đã sao chép mã tiến độ" }
    OutlinedTextField(code, { code = it }, Modifier.fillMaxWidth(), label = { Text("Dán mã để khôi phục") }, maxLines = 3)
    BigButton("Khôi phục", Modifier.fillMaxWidth(), code.isNotBlank(), main = false) {
        note = if (store.import(code)) { code = ""; store.save(); "Đã khôi phục, hiện có ${fmt(store.countLearned(m.dict.words))} từ" } else "Mã không đúng. Hãy dán toàn bộ mã đã sao chép."
    }
    if (note.isNotEmpty()) Text(note, fontWeight = FontWeight.Medium)
    TextButton({ asking = true }) { Text("Xóa tiến độ", color = MaterialTheme.colorScheme.error) }
    Soft("Nghĩa và phiên âm: Wiktionary, qua bộ dữ liệu Langle (CC BY-SA 4.0), một phần nghĩa do AI soạn. Chủ đề: WordNet 3.1. Tần suất văn nói: SUBTLEX-US. Giọng đọc: tạo bằng Kokoro-82M (Apache 2.0).")
    if (asking) AlertDialog(
        onDismissRequest = { asking = false }, title = { Text("Xóa toàn bộ tiến độ?") }, text = { Text("Bạn sẽ học lại từ đầu. Không khôi phục được nếu chưa sao chép mã.") },
        confirmButton = { TextButton({ store.reset(); store.save(); asking = false; note = "Đã xóa tiến độ" }) { Text("Xóa") } },
        dismissButton = { TextButton({ asking = false }) { Text("Giữ lại") } },
    )
}

@Composable
private fun <T> Choice(label: String, options: List<Pair<T, String>>, value: T, onPick: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Box {
            OutlinedButton({ open = true }, shape = RoundedCornerShape(10.dp)) { Text(options.firstOrNull { it.first == value }?.second ?: "$value") }
            DropdownMenu(open, { open = false }) { options.forEach { (v, t) -> DropdownMenuItem({ Text(t) }, { open = false; onPick(v) }) } }
        }
    }
}

@Composable
private fun Toggle(label: String, value: Boolean, onChange: (Boolean) -> Unit) =
    Row(Modifier.fillMaxWidth().clickable { onChange(!value) }, verticalAlignment = Alignment.CenterVertically) { Text(label, Modifier.weight(1f)); Switch(value, onChange) }

// ---------- Phiên học ----------
@Composable
private fun StudyScreen(m: AppModel, s: Session) {
    BackHandler { m.closeSession() }
    Box(Modifier.fillMaxSize().safeDrawingPadding(), Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxSize().padding(16.dp), Arrangement.spacedBy(16.dp)) {
            val turn = s.turn
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton({ m.closeSession() }, shape = RoundedCornerShape(10.dp)) { Text("Thoát") }
                Bar(share(s.done, s.total), Modifier.weight(1f))
                Text("${s.done}/${s.total}")
            }
            key(s, turn) { if (s.phase == Phase.END) Finish(m, s) else Question(m, s) }
        }
    }
}

@Composable
private fun ColumnScope.Question(m: AppModel, s: Session) {
    val w = s.word
    val phase = s.phase
    var answer by remember { mutableStateOf("") }
    val hideWord = s.step == Step.TYPE || s.step == Step.PICK_WORD
    LaunchedEffect(Unit) { if (m.store.settings.autoSpeak && !hideWord) m.say(w) }
    LaunchedEffect(phase) {
        if (phase == Phase.RIGHT) m.buzz(Buzz.RIGHT) else if (phase == Phase.WRONG) m.buzz(Buzz.WRONG)
        if (phase == Phase.RIGHT || phase == Phase.WRONG) m.say(w)
        if (phase == Phase.RIGHT) { delay(800); s.next() }
    }
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp)) {
        Panel {
            Soft(when (s.step) { Step.NEW -> "Từ mới"; Step.PICK_MEANING -> "Chọn nghĩa đúng"; Step.PICK_WORD -> "Chọn từ tiếng Anh"; Step.TYPE -> "Gõ từ tiếng Anh"; Step.FLIP -> "Ôn lại" })
            if (hideWord) {
                Text(w.meaning, fontSize = 26.sp, lineHeight = 33.sp, fontWeight = FontWeight.Bold)
                if (s.step == Step.TYPE) {
                    val focus = remember { FocusRequester() }
                    LaunchedEffect(Unit) { focus.requestFocus() }
                    Soft("${w.posName}, gợi ý: " + w.text.split(" ").joinToString("   ") { p -> p.take(1) + p.drop(1).replace(Regex("[A-Za-z]"), " _") })
                    OutlinedTextField(
                        answer, { answer = it }, Modifier.fillMaxWidth().focusRequester(focus), readOnly = phase != Phase.ASK, singleLine = true, label = { Text("Từ tiếng Anh") },
                        keyboardOptions = KeyboardOptions(KeyboardCapitalization.None, autoCorrectEnabled = false, KeyboardType.Text, ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { if (s.phase == Phase.WRONG) s.next() else s.type(answer) }),
                    )
                }
            } else {
                Text(w.text, fontSize = 42.sp, lineHeight = 48.sp, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) { Speak(m, w); Soft("${w.ipa}  ${w.posName}".trim()) }
                if (s.step == Step.NEW || phase == Phase.REVEALED) Text(w.meaning, fontSize = 22.sp, lineHeight = 29.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.primary)
            }
            if (phase == Phase.RIGHT || phase == Phase.WRONG) Surface(color = if (phase == Phase.RIGHT) Green else Red, contentColor = Color.White, shape = RoundedCornerShape(8.dp)) {
                Text(if (phase == Phase.RIGHT) "Đúng rồi" else "Đáp án: ${w.text}, ${w.meaning}", Modifier.fillMaxWidth().padding(12.dp), fontWeight = FontWeight.Medium)
            }
        }
        s.options.forEachIndexed { i, o ->
            val color = when { phase == Phase.ASK -> null; o === w -> Green; i == s.chosen -> Red; else -> null }
            Surface(
                { s.choose(i) }, Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp), color = color ?: MaterialTheme.colorScheme.surface,
                contentColor = if (color != null) Color.White else MaterialTheme.colorScheme.onSurface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) { Text(if (s.step == Step.PICK_WORD) o.text else o.meaning, Modifier.padding(16.dp), fontSize = 17.sp) }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        val half = Modifier.weight(1f)
        when {
            phase == Phase.WRONG -> BigButton("Tiếp tục", half) { s.next() }
            phase == Phase.RIGHT -> Unit
            s.step == Step.NEW -> { BigButton("Biết rồi", half, main = false) { m.buzz(Buzz.TAP); s.alreadyKnown() }; BigButton("Học từ này", half) { m.buzz(Buzz.TAP); s.study() } }
            phase == Phase.REVEALED -> { BigButton("Quên", half, main = false) { m.buzz(Buzz.WRONG); s.grade(false) }; BigButton("Nhớ", half) { m.buzz(Buzz.RIGHT); s.grade(true) } }
            s.step == Step.FLIP -> BigButton("Xem nghĩa", half) { m.buzz(Buzz.TAP); s.reveal() }
            s.step == Step.TYPE -> { BigButton("Không nhớ", half, main = false) { s.giveUp() }; BigButton("Kiểm tra", half, answer.isNotBlank()) { s.type(answer) } }
        }
    }
}

@Composable
private fun ColumnScope.Finish(m: AppModel, s: Session) {
    val need = remember { m.store.plan().need }
    val left = remember { s.remaining() }
    LaunchedEffect(Unit) { m.store.save(); m.buzz(Buzz.DONE) }
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
        Panel {
            Title(if (s.review) "Đã ôn ${fmt(s.total)} từ" else "Thêm ${fmt(s.added + s.known)} từ")
            Text(
                if (s.review) (if (left > 0) "Còn ${fmt(left)} từ cần ôn." else "Hết từ cần ôn hôm nay.")
                else "Trong đó ${fmt(s.known)} từ bạn đã biết. " + if (need > 0) "Còn ${fmt(need)} từ nữa là đủ hôm nay." else "Bạn đã đủ số từ của hôm nay.",
            )
            if (s.wrong.isNotEmpty()) Heading("Từ hay sai")
            s.wrong.forEach { w -> Row(verticalAlignment = Alignment.CenterVertically) { Speak(m, w); Text(w.text, fontWeight = FontWeight.Bold); Spacer(Modifier.width(10.dp)); Text(w.meaning) } }
        }
    }
    if (left > 0) BigButton(if (s.review) "Ôn tiếp" else "Học tiếp", Modifier.fillMaxWidth()) { if (s.review) m.review(s.pool) else m.learn(s.pool) }
}
