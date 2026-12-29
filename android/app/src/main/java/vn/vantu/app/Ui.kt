package vn.vantu.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale
import kotlin.math.ceil

// Quy chuẩn: xem CLAUDE.md. Khoảng cách 4 8 12 16 24 32 48. Bo góc: khung 16, nút và ô nhập 8, thanh và ô nhỏ 4.
private val Large = RoundedCornerShape(16.dp)
private val Medium = RoundedCornerShape(8.dp)
private val Small = RoundedCornerShape(4.dp)

val Solid = Color(0xFF1D5FD1)
private val GreenFill = Color(0xFF19703F)
private val RedFill = Color(0xFFB52A35)
private val Light = lightColorScheme(
    primary = Color(0xFF1D5FD1), onPrimary = Color.White, background = Color(0xFFF5F7FA), surface = Color.White,
    onBackground = Color(0xFF1F2328), onSurface = Color(0xFF1F2328), onSurfaceVariant = Color(0xFF56606B),
    surfaceVariant = Color(0xFFE6EAF0), surfaceContainer = Color.White, surfaceContainerHigh = Color.White, surfaceContainerHighest = Color(0xFFE6EAF0),
    primaryContainer = Color(0xFFC9DBF8), tertiary = Color(0xFF19703F), error = Color(0xFFB52A35), outline = Color(0xFF56606B), outlineVariant = Color(0xFFD5DBE3),
)
private val Dark = darkColorScheme(
    primary = Color(0xFF8AB6FF), onPrimary = Color(0xFF0B2350), background = Color(0xFF16191D), surface = Color(0xFF20252B),
    onBackground = Color(0xFFE8EBEF), onSurface = Color(0xFFE8EBEF), onSurfaceVariant = Color(0xFFA8B2BD),
    surfaceVariant = Color(0xFF2D343C), surfaceContainer = Color(0xFF20252B), surfaceContainerHigh = Color(0xFF20252B), surfaceContainerHighest = Color(0xFF2D343C),
    primaryContainer = Color(0xFF2C4570), tertiary = Color(0xFF74CF9B), error = Color(0xFFFF9A9F), outline = Color(0xFFA8B2BD), outlineVariant = Color(0xFF3A424C),
)
private val Face = FontFamily(
    Font(R.font.be_vietnam_400, FontWeight.Normal), Font(R.font.be_vietnam_500, FontWeight.Medium),
    Font(R.font.be_vietnam_600, FontWeight.SemiBold), Font(R.font.be_vietnam_700, FontWeight.Bold),
)
private fun type(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontFamily = Face, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight, letterSpacing = 0.sp, fontFeatureSettings = "tnum",
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None))
private val Huge = type(64, 64, FontWeight.Bold)
private val WordStyle = type(44, 52, FontWeight.Bold)
private val TitleStyle = type(28, 36, FontWeight.Bold)
private val HeadStyle = type(18, 24, FontWeight.SemiBold)
private val MeaningStyle = type(24, 32, FontWeight.Medium)
private val Body = type(16, 24)
private val Note = type(14, 20)
private val ButtonStyle = type(16, 24, FontWeight.SemiBold)

private val LocalDark = staticCompositionLocalOf { false }

/** [theme]: auto (theo máy), light hoặc dark. */
@Composable
fun AppTheme(theme: String = "auto", onDark: (Boolean) -> Unit = {}, content: @Composable () -> Unit) {
    val dark = when (theme) { "light" -> false; "dark" -> true; else -> isSystemInDarkTheme() }
    LaunchedEffect(dark) { onDark(dark) }
    CompositionLocalProvider(LocalDark provides dark) { Themed(dark, content) }
}

@Composable
private fun Themed(dark: Boolean, content: @Composable () -> Unit) = MaterialTheme(
    if (dark) Dark else Light, Shapes(Small, Medium, Medium, Large, Large),
    Typography(Huge, Huge, Huge, TitleStyle, TitleStyle, TitleStyle, HeadStyle, HeadStyle, HeadStyle, Body, Body, Note, ButtonStyle, Note, Note),
    content,
)

enum class Tab(val label: String, val icon: Int) {
    TODAY("Hôm nay", R.drawable.ic_today), TOPICS("Chủ đề", R.drawable.ic_topics), PROGRESS("Tiến độ", R.drawable.ic_progress)
}

class AppModel(val dict: Dictionary, val store: Store, private val speak: (Int, Float) -> Unit, val hush: () -> Unit, private val vibrate: (Buzz) -> Unit) {
    var tab by mutableStateOf(Tab.TODAY)
    var topic by mutableStateOf<String?>(null)
    var session by mutableStateOf<Session?>(null)
    var query by mutableStateOf("")

    /** Từ vừa đọc và số lần đọc, để biểu tượng loa nhịp theo. */
    var spoken by mutableStateOf(-1 to 0)

    fun say(w: Word) { spoken = w.index to spoken.second + 1; speak(w.index, store.settings.rate) }
    fun buzz(kind: Buzz) { if (store.settings.vibrate) vibrate(kind) }
    fun learn(pool: List<Word>) { buzz(Buzz.TAP); session = Session.learn(dict, store, pool) }
    fun review(pool: List<Word>) { buzz(Buzz.TAP); session = Session.review(dict, store, pool) }
    fun quiz(pool: List<Word>) { buzz(Buzz.TAP); session = Session.quiz(dict, store, pool) }
    fun closeSession() { hush(); store.save(); session = null }
}

private val numbers = NumberFormat.getIntegerInstance(Locale("vi", "VN"))
fun fmt(n: Int): String = numbers.format(n)
private fun share(a: Int, b: Int) = if (b == 0) 0f else (a.toFloat() / b).coerceIn(0f, 1f)

private data class Place(val tab: Tab, val topic: String?) { val depth get() = tab.ordinal * 2 + if (topic != null) 1 else 0 }

@Composable
fun App(m: AppModel?) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground) {
        if (m == null) {
            Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
            return@Surface
        }
        BackHandler(m.session != null || m.topic != null || m.tab != Tab.TODAY) {
            if (m.session != null) m.closeSession() else if (m.topic != null) m.topic = null else m.tab = Tab.TODAY
        }
        AnimatedContent(
            m.session, Modifier.fillMaxSize(), contentKey = { it != null }, label = "session",
            transitionSpec = {
                if (targetState != null) (slideInVertically(tween(350, easing = Swift)) { it / 8 } + fadeIn(tween(250))) togetherWith fadeOut(tween(150))
                else fadeIn(tween(250)) togetherWith (slideOutVertically(tween(250)) { it / 8 } + fadeOut(tween(200)))
            },
        ) { session -> if (session != null) StudyScreen(m, session) else Home(m) }
    }
}

/** Phần mép trên và mép dưới bị thanh trạng thái và thanh điều hướng che. */
private val LocalEdges = compositionLocalOf { PaddingValues(0.dp) }
private val BarHeight = 64.dp

@Composable
private fun pagePadding() = LocalEdges.current.let { PaddingValues(16.dp, it.calculateTopPadding() + 16.dp, 16.dp, it.calculateBottomPadding() + 24.dp) }

@Composable
private fun Home(m: AppModel) = Box(Modifier.fillMaxSize()) {
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = BarHeight + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val back = MaterialTheme.colorScheme.background
    CompositionLocalProvider(LocalEdges provides PaddingValues(top = top, bottom = bottom)) {
        AnimatedContent(
            Place(m.tab, m.topic), Modifier.fillMaxSize().edgeBlur(top + 16.dp, bottom + 32.dp), label = "page",
            transitionSpec = {
                val dir = if (targetState.depth > initialState.depth) 1 else -1
                (slideInHorizontally(tween(350, easing = Swift)) { dir * it / 5 } + fadeIn(tween(250))) togetherWith (slideOutHorizontally(tween(250)) { -dir * it / 5 } + fadeOut(tween(150)))
            },
        ) { place ->
            when {
                place.topic != null -> TopicScreen(m, place.topic)
                place.tab == Tab.TODAY -> TodayScreen(m)
                place.tab == Tab.PROGRESS -> ProgressScreen(m)
                else -> TopicsScreen(m)
            }
        }
    }
    Box(Modifier.fillMaxWidth().height(top + 16.dp).background(Brush.verticalGradient(listOf(back.copy(alpha = 0.8f), back.copy(alpha = 0f)))))
    Box(
        Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(bottom + 32.dp)
            .background(Brush.verticalGradient(0f to back.copy(alpha = 0f), 0.5f to back.copy(alpha = if (canBlur) 0.7f else 0.95f), 1f to back.copy(alpha = if (canBlur) 0.9f else 1f))),
        Alignment.TopCenter,
    ) { BottomBar(m, Modifier.padding(top = 32.dp)) }
}

/** Chỉ có biểu tượng, nổi trên nội dung mờ dần; mục đang mở có nền bo tròn trượt theo. */
@Composable
private fun BottomBar(m: AppModel, modifier: Modifier) = BoxWithConstraints(modifier.widthIn(max = 400.dp).fillMaxWidth().padding(horizontal = 24.dp).height(BarHeight)) {
    val width = maxWidth / Tab.entries.size
    val x by animateDpAsState(width * m.tab.ordinal, spring(0.7f, Spring.StiffnessMediumLow), label = "tab")
    val pill = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.12f)
    Box(Modifier.offset(x = x).width(width).fillMaxHeight(), Alignment.Center) { Box(Modifier.size(72.dp, 48.dp).background(pill, RoundedCornerShape(24.dp))) }
    Row(Modifier.fillMaxSize().selectableGroup()) {
        Tab.entries.forEach { t ->
            val on = m.tab == t
            val color by animateColorAsState(if (on) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant, label = "tint")
            val lift by animateFloatAsState(if (on) 1.1f else 1f, spring(0.4f, Spring.StiffnessMedium), label = "lift")
            Box(
                Modifier.weight(1f).fillMaxHeight().selectable(on, remember { MutableInteractionSource() }, null, role = Role.Tab) { m.buzz(Buzz.TAP); m.tab = t; m.topic = null },
                Alignment.Center,
            ) { Icon(painterResource(t.icon), t.label, Modifier.graphicsLayer { scaleX = lift; scaleY = lift }, tint = color) }
        }
    }
}

// ---------- Thành phần chung ----------
@Composable private fun Title(t: String, modifier: Modifier = Modifier) = Text(t, modifier, style = TitleStyle)
@Composable private fun Heading(t: String, modifier: Modifier = Modifier) = Text(t, modifier, style = HeadStyle)
@Composable private fun Soft(t: String, modifier: Modifier = Modifier) = Text(t, modifier, color = MaterialTheme.colorScheme.onSurfaceVariant, style = Note)

@Composable
private fun BigButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, main: Boolean = true, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val colors = if (main) ButtonDefaults.buttonColors(Solid, Color.White) else ButtonDefaults.buttonColors(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurface)
    Button(onClick, modifier.heightIn(min = 48.dp).pressable(source), enabled, Medium, colors, contentPadding = PaddingValues(12.dp), interactionSource = source) {
        Text(text, style = ButtonStyle, textAlign = TextAlign.Center)
    }
}

/** Hai kiểu ôn: lật thẻ các từ đến hạn, hoặc trắc nghiệm (hết từ đến hạn thì lấy từ đã học). */
@Composable
private fun ReviewButtons(m: AppModel, pool: List<Word>, due: Int, canQuiz: Boolean) = Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(8.dp)) {
    BigButton("Ôn ${fmt(due)} từ", Modifier.weight(1f).fillMaxHeight(), due > 0, main = false) { m.review(pool) }
    BigButton("Trắc nghiệm", Modifier.weight(1f).fillMaxHeight(), canQuiz, main = false) { m.quiz(pool) }
}

@Composable
private fun Speak(m: AppModel, w: Word, modifier: Modifier = Modifier) {
    val scale = remember { Animatable(1f) }
    val times = if (m.spoken.first == w.index) m.spoken.second else 0
    LaunchedEffect(times) { if (times > 0) { scale.snapTo(1f); scale.animateTo(1f, keyframes { durationMillis = 700; 1.3f at 150; 1f at 330; 1.2f at 500 }) } }
    IconButton({ m.say(w) }, modifier.size(48.dp)) {
        Icon(painterResource(R.drawable.ic_volume), "Nghe: ${w.text}", Modifier.graphicsLayer { scaleX = scale.value; scaleY = scale.value }, tint = MaterialTheme.colorScheme.primary)
    }
}

/** Khung nổi duy nhất trên mỗi màn hình: việc cần làm ngay. */
@Composable
private fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) = Column(
    modifier.fillMaxWidth().shadow(if (LocalDark.current) 0.dp else 6.dp, Large, ambientColor = Color(0x401F2328), spotColor = Color(0x401F2328))
        .background(MaterialTheme.colorScheme.surface, Large).padding(24.dp),
    content = content,
)

@Composable
private fun Page(content: @Composable ColumnScope.() -> Unit) = Box(Modifier.fillMaxSize().imePadding(), Alignment.TopCenter) {
    Column(Modifier.widthIn(max = 640.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(pagePadding()), Arrangement.spacedBy(32.dp), content = content)
}

/** Nghé đứng trên mép khung bên dưới, lời nói ở bên phải. Chạm vào thì Nghé nhảy. */
@Composable
private fun Guide(m: AppModel, mood: Mood, text: String, modifier: Modifier = Modifier, size: Dp = 96.dp, verdict: Boolean? = null) {
    var petted by remember { mutableIntStateOf(0) }
    var glad by remember { mutableStateOf(false) }
    LaunchedEffect(petted) { if (petted > 0) { glad = true; delay(1100); glad = false } }
    Row(modifier.fillMaxWidth().padding(start = 8.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
        Mascot(if (glad) Mood.HAPPY else mood, Modifier.align(Alignment.Bottom).clickable(remember { MutableInteractionSource() }, null, onClickLabel = "Nghé") { m.buzz(Buzz.TAP); petted++ }, size, m.spoken.second)
        key(text) {
            val edge = MaterialTheme.colorScheme.outlineVariant
            val fill = MaterialTheme.colorScheme.surface
            val color = when (verdict) { true -> MaterialTheme.colorScheme.tertiary; false -> MaterialTheme.colorScheme.error; null -> MaterialTheme.colorScheme.onSurface }
            Row(
                Modifier.padding(bottom = 8.dp).rise(0, pop = true).drawBehind {
                    val r = CornerRadius(8.dp.toPx()); val line = 1.dp.toPx(); val c = this.size.height / 2; val w = 8.dp.toPx()
                    drawRoundRect(fill, cornerRadius = r); drawRoundRect(edge, cornerRadius = r, style = Stroke(line))
                    drawPath(Path().apply { moveTo(line, c - w); lineTo(-w, c); lineTo(line, c + w); close() }, fill)
                    drawLine(edge, Offset(0f, c - w), Offset(-w, c), line); drawLine(edge, Offset(-w, c), Offset(0f, c + w), line)
                }.padding(12.dp, 8.dp),
                Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
            ) {
                if (verdict != null) DrawnMark(verdict, color)
                Text(text, color = color, fontWeight = if (verdict != null) FontWeight.SemiBold else FontWeight.Medium)
            }
        }
    }
}

// ---------- Hôm nay ----------
private fun greeting(plan: Plan, due: Int, streak: Int): Pair<Mood, String> = when {
    plan.done == 0 && plan.today == 0 -> Mood.IDLE to "Chào bạn, mình là Nghé. Bắt đầu với 20 từ nhé?"
    plan.need == 0 -> Mood.HAPPY to if (due > 0) "Đủ từ mới rồi! Còn ${fmt(due)} từ cần ôn nữa thôi." else "Đủ chỉ tiêu hôm nay rồi, nghỉ chút đi!"
    due > 0 -> Mood.THINK to "Có ${fmt(due)} từ cần ôn, ôn trước cho đỡ quên nhé."
    plan.today > 0 -> Mood.IDLE to "Hôm nay đã thêm ${fmt(plan.today)} từ, học tiếp nào!"
    streak > 1 -> Mood.IDLE to "${fmt(streak)} ngày liên tiếp rồi, giữ nhịp nhé!"
    else -> Mood.IDLE to "Hôm nay học tiếp nhé!"
}

@Composable
private fun TodayScreen(m: AppModel) = Page {
    val version = m.store.version
    val settings = m.store.settings
    val pool = remember(settings.target) { m.dict.words.take(settings.target) }
    val plan = remember(version, settings) { m.store.plan() }
    val due = remember(version) { m.store.due().size }
    val left = remember(version, settings.target) { m.store.fresh(pool).size }
    val (mood, hello) = remember(version, settings) { greeting(plan, due, m.store.streak()) }
    Column {
        Guide(m, mood, hello)
        Panel(Modifier.rise()) {
            Title(if (plan.over) "Ngày ${plan.day + 1}" else "Ngày ${plan.day + 1} trên ${settings.days}")
            Spacer(Modifier.height(24.dp))
            CountUp(if (plan.need > 0) plan.need else plan.today, Huge, MaterialTheme.colorScheme.primary)
            Text(when { plan.need > 0 -> "từ mới còn lại hôm nay"; plan.done >= settings.target -> "từ mới hôm nay, đã hết danh sách"; else -> "từ mới hôm nay, đủ chỉ tiêu rồi" }, Modifier.padding(top = 8.dp))
            Spacer(Modifier.height(24.dp))
            Bar(share(plan.today, plan.quota))
            Soft("Đã học ${fmt(plan.today)} trên ${fmt(plan.quota)} từ, ôn ${fmt(m.store.log().reviewed)} lượt", Modifier.padding(top = 8.dp))
            Spacer(Modifier.height(24.dp))
            if (left > 0) BigButton("Học ${minOf(20, left)} từ tiếp theo", Modifier.fillMaxWidth()) { m.learn(pool) }
            Spacer(Modifier.height(8.dp))
            ReviewButtons(m, m.dict.words, due, m.store.countLearned(m.dict.words) > 0)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Heading("Lịch học")
        DayGrid(m, plan)
        Soft("Ô đầy là ngày học đủ ${fmt(dayQuota(settings))} từ mới. Ô có viền là hôm nay.")
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Heading("Đã học ${fmt(plan.done)} trên ${fmt(settings.target)} từ")
        listOf(Triple("1.000 từ đầu", 0, 1000), Triple("Đến 3.000", 1000, 3000), Triple("Đến 6.000", 3000, 6000), Triple("Đến 10.000", 6000, 10_000))
            .filter { it.second < settings.target }.forEachIndexed { i, (name, from, to) ->
                val list = m.dict.words.subList(from, to)
                val n = remember(version) { m.store.countLearned(list) }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row { Text(name, Modifier.weight(1f)); Text(fmt(n)) }
                    Bar(share(n, list.size), order = i)
                }
            }
        Soft("3.000 mục đầu phủ khoảng 93% số từ người ta nói trong phim, nên hãy học chắc phần này trước.")
    }
}

private fun dayQuota(s: Settings) = ceil(s.target / s.days.toDouble()).toInt()

/** 30 ngày quanh hôm nay, mỗi ô đầy dần theo số từ mới học được trong ngày đó. */
@Composable
private fun DayGrid(m: AppModel, plan: Plan) {
    val s = m.store.settings
    val start = if (s.start.isEmpty()) LocalDate.now() else LocalDate.parse(s.start)
    val from = maxOf(0, minOf(plan.day - 14, s.days - 30))
    val count = minOf(30, maxOf(s.days, plan.day + 1) - from)
    val done = (0..plan.day).count { m.store.log(start.plusDays(it.toLong())).fresh >= dayQuota(s) }
    BoxWithConstraints(Modifier.clearAndSetSemantics { contentDescription = "Hôm nay là ngày ${plan.day + 1}. Đã có $done ngày học đủ chỉ tiêu." }) {
        val cols = if (maxWidth < 480.dp) 6 else 10 // 30 ô luôn chia hết thành các hàng đầy
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { (from until from + count).chunked(cols).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { k ->
                    val n = m.store.log(start.plusDays(k.toLong())).fresh
                    val part = share(n, dayQuota(s))
                    val fill = remember { Animatable(0f) }
                    LaunchedEffect(part) { fill.animateTo(if (part > 0) maxOf(0.12f, part) else 0f, tween(500, (k - from) * 25, Swift)) }
                    Box(
                        Modifier.weight(1f).aspectRatio(1f).rise((k - from) / 3).clip(Medium).background(MaterialTheme.colorScheme.surfaceVariant)
                            .then(if (k == plan.day) Modifier.border(2.dp, MaterialTheme.colorScheme.onBackground, Medium) else Modifier),
                    ) {
                        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(fill.value).background(if (part >= 1f) Solid else MaterialTheme.colorScheme.primaryContainer))
                        Text(
                            "${k + 1}", Modifier.align(Alignment.Center), style = Body, maxLines = 1, softWrap = false, fontWeight = if (k == plan.day) FontWeight.SemiBold else null,
                            color = if (part >= 1f) Color.White else if (part > 0 || k == plan.day) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
            }
        } }
    }
}

// ---------- Chủ đề ----------
@Composable
private fun TopicsScreen(m: AppModel) {
    val hits = remember(m.query) { m.dict.search(m.query) }
    LazyColumn(Modifier.fillMaxSize().imePadding(), contentPadding = pagePadding()) {
        item {
            Title("${m.dict.byTopic.size} chủ đề")
            OutlinedTextField(m.query, { m.query = it }, Modifier.fillMaxWidth().padding(top = 16.dp), placeholder = { Text("Tìm từ Anh hoặc Việt") }, singleLine = true, shape = Medium)
        }
        if (m.query.isNotBlank()) {
            if (hits.isEmpty()) item {
                Mascot(Mood.SAD, Modifier.padding(top = 24.dp))
                Text("Nghé không tìm thấy “${m.query.trim()}”. Thử dạng gốc, ví dụ “go” thay cho “went”.", Modifier.padding(top = 12.dp))
            }
            itemsIndexed(hits, { _, w -> w.index }) { i, w -> WordRow(m, w, Modifier.rise(i)) }
        } else {
            var order = 0
            GROUPS.forEach { (group, topics) ->
                val first = order
                val shown = topics.entries.filter { it.key in m.dict.byTopic }
                order += shown.size + 1
                item { Heading(group, Modifier.padding(top = 32.dp, bottom = 4.dp).rise(first)) }
                itemsIndexed(shown, { _, t -> t.key }) { i, (key, name) ->
                    val list = m.dict.byTopic.getValue(key)
                    val n = remember(m.store.version) { m.store.countLearned(list) }
                    Column(Modifier.fillMaxWidth().rise(first + i + 1).clickable { m.topic = key }.padding(start = 16.dp, top = 12.dp, bottom = 12.dp), Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) { Text(name, Modifier.weight(1f), fontWeight = FontWeight.Medium); Soft("${fmt(n)} / ${fmt(list.size)}") }
                        Bar(share(n, list.size), height = 4.dp)
                    }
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
    LazyColumn(Modifier.fillMaxSize(), contentPadding = pagePadding()) {
        item {
            Row(Modifier.clip(Medium).clickable { m.topic = null }.heightIn(min = 48.dp).padding(end = 8.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_back), null, tint = MaterialTheme.colorScheme.primary)
                Text("Tất cả chủ đề", style = ButtonStyle, color = MaterialTheme.colorScheme.primary)
            }
            Title(TOPICS.getValue(topic), Modifier.padding(top = 8.dp))
            Soft("Đã học ${fmt(learned)} trên ${fmt(list.size)} từ", Modifier.padding(top = 4.dp, bottom = 12.dp))
            Bar(share(learned, list.size))
            Column(Modifier.padding(vertical = 16.dp), Arrangement.spacedBy(8.dp)) {
                BigButton("Học ${minOf(20, fresh)} từ", Modifier.fillMaxWidth(), fresh > 0) { m.learn(list) }
                ReviewButtons(m, list, due, learned > 0)
            }
        }
        itemsIndexed(list, { _, w -> w.index }) { i, w -> WordRow(m, w, Modifier.rise(i)) }
    }
}

@Composable
private fun WordRow(m: AppModel, w: Word, modifier: Modifier = Modifier) = Column(modifier) {
    val box = m.store.mark(w)?.box
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Speak(m, w)
        Column(Modifier.weight(1f)) {
            Text(w.text, style = HeadStyle)
            Text(w.meaning)
            Soft("${w.ipa} ${w.posName}".trim())
        }
        val (icon, label) = when {
            box == null -> R.drawable.ic_ring to "Chưa học"
            box < 1 -> R.drawable.ic_half to "Đang học"
            box >= FIRM_BOX -> R.drawable.ic_double to "Nhớ chắc"
            else -> R.drawable.ic_check to "Đã học"
        }
        val tint = if ((box ?: 0) >= 1) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(icon), null, Modifier.size(16.dp), tint)
            Text(label, style = Note, color = tint)
        }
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
    val learned = remember(version) { store.countLearned(m.dict.words) }
    val figures = remember(version) { listOf(store.countFirm() to "từ nhớ chắc", store.due().size to "từ cần ôn hôm nay", store.streak() to "ngày học liên tiếp") }
    Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
        Title("Tiến độ")
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { CountUp(learned, Huge, MaterialTheme.colorScheme.primary); Soft("từ đã học") }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            figures.forEachIndexed { i, (n, t) -> Column(Modifier.weight(1f).rise(i + 2)) { CountUp(n, TitleStyle); Soft(t) } }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Heading("Từ mới 7 ngày gần đây", Modifier.padding(bottom = 4.dp))
        val week = (0L..6L).map { LocalDate.now().minusDays(it) }
        val top = maxOf(1, week.maxOf { store.log(it).fresh })
        week.forEachIndexed { i, d ->
            val n = store.log(d).fresh
            Row(Modifier.rise(i), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Text("${d.dayOfMonth}/${d.monthValue}", Modifier.width(72.dp), maxLines = 1)
                Bar(share(n, top), Modifier.weight(1f), order = i)
                Text(fmt(n), Modifier.width(56.dp), textAlign = TextAlign.End, maxLines = 1)
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Heading("Giao diện")
        Choice("Nền sáng hoặc tối", listOf("auto" to "Theo máy", "light" to "Sáng", "dark" to "Tối"), s.theme) { v -> store.update { it.copy(theme = v) } }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Heading("Kế hoạch")
        Choice("Mục tiêu", Store.TARGETS.map { it to "${fmt(it)} từ" }, s.target) { v -> store.update { it.copy(target = v) } }
        Choice("Số ngày", listOf(30, 45, 60, 90, 180).let { if (s.days in it) it else (it + s.days).sorted() }.map { it to "$it ngày" }, s.days) { v -> store.update { it.copy(days = v) } }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val sample = m.dict.byText["vocabulary"] ?: m.dict.words.first()
        Heading("Giọng đọc và kiểm tra")
        Choice("Tốc độ đọc", listOf(0.7f to "Chậm", 0.9f to "Vừa", 1f to "Bình thường", 1.15f to "Nhanh"), s.rate) { v -> store.update { it.copy(rate = v) }; m.say(sample) }
        BigButton("Nghe thử", Modifier.fillMaxWidth(), main = false) { m.say(sample) }
        Toggle("Tự đọc từ khi mở thẻ", s.autoSpeak) { v -> store.update { it.copy(autoSpeak = v) } }
        Toggle("Kiểm tra bằng cách gõ từ", s.typing) { v -> store.update { it.copy(typing = v) } }
        Toggle("Rung khi bấm và khi trả lời", s.vibrate) { v -> store.update { it.copy(vibrate = v) }; m.buzz(Buzz.RIGHT) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Heading("Sao lưu")
        Soft("Tiến độ nằm trên máy này. Sao chép mã để chuyển sang máy khác hoặc sang trang web.")
        BigButton("Sao chép mã tiến độ", Modifier.fillMaxWidth(), main = false) { clipboard.setText(AnnotatedString(store.export())); note = "Đã sao chép mã tiến độ" }
        OutlinedTextField(code, { code = it }, Modifier.fillMaxWidth(), label = { Text("Dán mã để khôi phục") }, maxLines = 3, shape = Medium)
        BigButton("Khôi phục", Modifier.fillMaxWidth(), code.isNotBlank(), main = false) {
            note = if (store.import(code)) { code = ""; store.save(); "Đã khôi phục, hiện có ${fmt(store.countLearned(m.dict.words))} từ" } else "Mã không đúng. Hãy dán toàn bộ mã đã sao chép."
        }
        AnimatedVisibility(note.isNotEmpty()) { Text(note, fontWeight = FontWeight.Medium) }
        TextButton({ asking = true }, Modifier.heightIn(min = 48.dp), shape = Medium, contentPadding = PaddingValues(0.dp)) { Text("Xóa tiến độ", color = MaterialTheme.colorScheme.error) }
    }
    Soft("Nghĩa và phiên âm: Wiktionary, qua bộ dữ liệu Langle (CC BY-SA 4.0), một phần nghĩa do AI soạn. Chủ đề: WordNet 3.1. Tần suất văn nói: SUBTLEX-US. Giọng đọc: tạo bằng Kokoro-82M (Apache 2.0). Phông chữ: Be Vietnam Pro (OFL 1.1).")
    if (asking) AlertDialog(
        onDismissRequest = { asking = false }, title = { Text("Xóa toàn bộ tiến độ?") }, text = { Text("Bạn sẽ học lại từ đầu. Không khôi phục được nếu chưa sao chép mã.") },
        confirmButton = { TextButton({ store.reset(); store.save(); asking = false; note = "Đã xóa tiến độ" }, shape = Medium) { Text("Xóa", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton({ asking = false }, shape = Medium) { Text("Giữ lại") } },
    )
}

@Composable
private fun <T> Choice(label: String, options: List<Pair<T, String>>, value: T, onPick: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Box {
            OutlinedButton({ open = true }, Modifier.heightIn(min = 48.dp), shape = Medium, contentPadding = PaddingValues(horizontal = 16.dp)) { Text(options.firstOrNull { it.first == value }?.second ?: "$value") }
            DropdownMenu(open, { open = false }) { options.forEach { (v, t) -> DropdownMenuItem({ Text(t, fontWeight = if (v == value) FontWeight.SemiBold else null) }, { open = false; onPick(v) }, trailingIcon = if (v == value) ({ Icon(painterResource(R.drawable.ic_check), null, Modifier.size(16.dp)) }) else null) } }
        }
    }
}

@Composable
private fun Toggle(label: String, value: Boolean, onChange: (Boolean) -> Unit) =
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(value, role = Role.Switch, onValueChange = onChange), verticalAlignment = Alignment.CenterVertically) { Text(label, Modifier.weight(1f)); Switch(value, null) }

// ---------- Phiên học ----------
/** Nội dung một thẻ, giữ nguyên trong lúc thẻ bay đi dù phiên đã sang câu mới. */
private class Frame(val session: Session, val turn: Int, val word: Word?, val step: Step?) {
    override fun equals(other: Any?) = other is Frame && other.session === session && other.turn == turn
    override fun hashCode() = turn
}

@Composable
private fun StudyScreen(m: AppModel, s: Session) = Box(Modifier.fillMaxSize()) {
    val turn = s.turn
    val phase = s.phase
    val end = phase == Phase.END
    val frame = remember(s, turn) { if (end) Frame(s, turn, null, null) else Frame(s, turn, s.word, s.step) }
    var answer by remember(s, turn) { mutableStateOf("") }

    LaunchedEffect(frame) {
        if (frame.word == null) { m.store.save(); m.buzz(Buzz.DONE) }
        else if (m.store.settings.autoSpeak && (frame.step == Step.NEW || frame.step == Step.PICK_MEANING || frame.step == Step.FLIP)) m.say(frame.word)
    }
    LaunchedEffect(frame, phase) {
        if (phase != Phase.RIGHT && phase != Phase.WRONG) return@LaunchedEffect
        m.buzz(if (phase == Phase.RIGHT) Buzz.RIGHT else Buzz.WRONG)
        m.say(s.word)
        if (phase == Phase.RIGHT) { delay(850); s.next() }
    }

    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding(), Alignment.TopCenter) {
        val pet = if (maxHeight < 640.dp) 64.dp else 96.dp
        Column(Modifier.widthIn(max = 640.dp).fillMaxSize().padding(16.dp)) {
            Row(Modifier.heightIn(min = 48.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
                Row(Modifier.clip(Medium).clickable { m.closeSession() }.heightIn(min = 48.dp).padding(end = 8.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                    Icon(painterResource(if (end) R.drawable.ic_back else R.drawable.ic_close), null)
                    Text(if (end) "Về trang chính" else "Thoát", style = ButtonStyle)
                }
                Bar(share(s.done, s.total), Modifier.weight(1f))
                if (!end) Text("${s.done}/${s.total}")
            }
            Spacer(Modifier.height(8.dp))
            if (!end) {
                val (mood, text) = prompt(frame.step!!, phase, turn)
                Guide(m, mood, text, size = pet, verdict = when (phase) { Phase.RIGHT -> true; Phase.WRONG -> false; else -> null })
            }
            AnimatedContent(
                frame, Modifier.weight(1f), label = "card",
                transitionSpec = {
                    val out = tween<androidx.compose.ui.unit.IntOffset>(320, easing = FastOutLinearInEasing)
                    val leave = when (s.exit) {
                        Exit.DONE -> slideOutHorizontally(out) { -it * 11 / 10 }
                        Exit.KNOWN -> slideOutHorizontally(out) { it * 11 / 10 }
                        Exit.BACK -> slideOutVertically(out) { it / 5 } + scaleOut(tween(320), 0.8f)
                    } + fadeOut(tween(320))
                    ((slideInVertically(tween(420, 80, Swift)) { it / 12 } + scaleIn(tween(420, 80, Swift), 0.92f) + fadeIn(tween(250, 80))) togetherWith leave)
                        .apply { targetContentZIndex = -turn.toFloat() }.using(null)
                },
            ) { f ->
                val tilt by transition.animateFloat({ tween(320) }, label = "tilt") { if (it == EnterExitState.PostExit) when (s.exit) { Exit.DONE -> -8f; Exit.KNOWN -> 8f; Exit.BACK -> 0f } else 0f }
                Box(Modifier.graphicsLayer { rotationZ = tilt }) {
                    if (f.word == null) Finish(m, f.session) else Card(m, f, live = f == frame, answer) { answer = it }
                }
            }
            Spacer(Modifier.height(16.dp))
            key(frame) { Controls(m, s, frame, answer) }
        }
    }
    if (end && s.added + s.known + s.done > 0) Confetti()
}

private fun prompt(step: Step, phase: Phase, turn: Int): Pair<Mood, String> = when (phase) {
    Phase.RIGHT -> Mood.HAPPY to listOf("Đúng rồi!", "Chuẩn luôn!", "Giỏi quá!")[turn % 3]
    Phase.WRONG -> Mood.SAD to "Chưa đúng, lát nữa mình hỏi lại nhé"
    Phase.REVEALED -> Mood.IDLE to "Bạn có nhớ đúng không?"
    else -> when (step) {
        Step.NEW -> Mood.IDLE to "Từ mới đây, nghe thử nhé"
        Step.PICK_MEANING -> Mood.THINK to "Từ này nghĩa là gì?"
        Step.PICK_WORD -> Mood.THINK to "Từ này tiếng Anh là gì?"
        Step.TYPE -> Mood.THINK to "Gõ từ tiếng Anh nào"
        Step.FLIP -> Mood.THINK to "Còn nhớ từ này không?"
    }
}

private class Last(var phase: Phase)

@Composable
private fun Card(m: AppModel, f: Frame, live: Boolean, answer: String, onAnswer: (String) -> Unit) {
    val s = f.session
    val w = f.word!!
    val last = remember { Last(Phase.ASK) }
    if (live) last.phase = s.phase
    val phase = last.phase
    val typed = remember { mutableStateOf("") }
    if (live) SideEffect { typed.value = answer }
    val hideWord = f.step == Step.TYPE || f.step == Step.PICK_WORD
    val turned = remember { Animatable(0f) }
    var back by remember { mutableStateOf(false) }
    LaunchedEffect(phase) { if (phase == Phase.REVEALED) { turned.animateTo(90f, tween(150, easing = FastOutLinearInEasing)); back = true; turned.snapTo(-90f); turned.animateTo(0f, tween(300, easing = Swift)) } }

    Panel(Modifier.fillMaxSize().shake(phase == Phase.WRONG).graphicsLayer { rotationY = turned.value; cameraDistance = 16 * density }) {
        Soft(TOPICS.getValue(w.topic))
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp, Alignment.CenterVertically)) {
            if (hideWord) {
                Text(w.meaning, Modifier.rise(1), style = TitleStyle)
                if (f.step == Step.TYPE) {
                    val focus = remember { FocusRequester() }
                    LaunchedEffect(Unit) { focus.requestFocus() }
                    Soft("${w.posName}, gợi ý: " + w.text.split(" ").joinToString("   ") { p -> p.take(1) + p.drop(1).replace(Regex("[A-Za-z]"), " _") }, Modifier.rise(2))
                    OutlinedTextField(
                        if (live) answer else typed.value, onAnswer, Modifier.fillMaxWidth().rise(3).focusRequester(focus), readOnly = phase != Phase.ASK, singleLine = true, shape = Medium, label = { Text("Từ tiếng Anh") },
                        keyboardOptions = KeyboardOptions(KeyboardCapitalization.None, autoCorrectEnabled = false, KeyboardType.Text, ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { if (live) { if (s.phase == Phase.WRONG) s.next() else s.type(answer) } }),
                    )
                }
            } else {
                Text(w.text, Modifier.rise(1), style = WordStyle)
                Row(Modifier.rise(2), verticalAlignment = Alignment.CenterVertically) {
                    Speak(m, w, Modifier.offset(x = (-16).dp))
                    Text("${w.ipa}  ${w.posName}".trim(), Modifier.offset(x = (-8).dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (f.step == Step.NEW || back) Text(w.meaning, Modifier.rise(3), style = MeaningStyle, color = MaterialTheme.colorScheme.primary)
            }
            if (phase == Phase.WRONG && f.step == Step.TYPE) Text(w.text, Modifier.rise(2, pop = true), style = MeaningStyle, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun Controls(m: AppModel, s: Session, f: Frame, answer: String) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    val phase = s.phase
    if (f.word == null) {
        if (remember { s.remaining() } > 0) BigButton(if (s.quiz) "Làm tiếp" else if (s.review) "Ôn tiếp" else "Học tiếp", Modifier.fillMaxWidth()) { if (s.quiz) m.quiz(s.pool) else if (s.review) m.review(s.pool) else m.learn(s.pool) }
        return@Column
    }
    s.options.forEachIndexed { i, o ->
        val right = phase != Phase.ASK && o === f.word
        val wrong = phase != Phase.ASK && !right && i == s.chosen
        val color by animateColorAsState(if (right) GreenFill else if (wrong) RedFill else MaterialTheme.colorScheme.surface, label = "answer")
        val grow = remember { Animatable(1f) }
        LaunchedEffect(right) { if (right) grow.animateTo(1f, keyframes { durationMillis = 380; 1.03f at 140 }) }
        val source = remember { MutableInteractionSource() }
        Surface(
            { s.choose(i) }, Modifier.fillMaxWidth().rise(i + 2).graphicsLayer { scaleX = grow.value; scaleY = grow.value }.pressable(source), shape = Medium, color = color,
            contentColor = if (right || wrong) Color.White else MaterialTheme.colorScheme.onSurface, border = if (right || wrong) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), interactionSource = source,
        ) {
            Row(Modifier.heightIn(min = 48.dp).padding(16.dp, 12.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                Text(if (f.step == Step.PICK_WORD) o.text else o.meaning, Modifier.weight(1f), fontWeight = FontWeight.Medium)
                if (right || wrong) DrawnMark(right, Color.White)
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val half = Modifier.weight(1f)
        when {
            phase == Phase.WRONG -> BigButton("Tiếp tục", half) { s.next() }
            phase == Phase.RIGHT -> Unit
            f.step == Step.NEW -> { BigButton("Biết rồi", half, main = false) { m.buzz(Buzz.TAP); s.alreadyKnown() }; BigButton("Học từ này", half) { m.buzz(Buzz.TAP); s.study() } }
            phase == Phase.REVEALED -> { BigButton("Quên", half.rise(0), main = false) { m.buzz(Buzz.WRONG); s.grade(false) }; BigButton("Nhớ", half.rise(1)) { m.buzz(Buzz.RIGHT); s.grade(true) } }
            f.step == Step.FLIP -> BigButton("Xem nghĩa", half) { m.buzz(Buzz.TAP); s.reveal() }
            f.step == Step.TYPE -> { BigButton("Không nhớ", half, main = false) { s.giveUp() }; BigButton("Kiểm tra", half, answer.isNotBlank()) { s.type(answer) } }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Finish(m: AppModel, s: Session) {
    val need = remember { m.store.plan().need }
    val left = remember { if (s.review) m.store.due(s.pool).size else s.remaining() }
    Panel(Modifier.fillMaxSize()) {
        Soft("Xong một lượt")
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp, Alignment.CenterVertically)) {
            Mascot(Mood.CHEER, size = 128.dp)
            CountUp(if (s.review) s.total else s.added + s.known, Huge, MaterialTheme.colorScheme.primary)
            Text(if (s.review) "từ đã ôn" else "từ thêm vào vốn từ")
            Text(
                (if (s.quiz) "Đúng ngay lần đầu ${s.total - s.wrong.size} trên ${s.total} từ. " else "") + if (s.review) (if (left > 0) "Còn ${fmt(left)} từ cần ôn." else "Hết từ cần ôn hôm nay.")
                else "Trong đó ${fmt(s.known)} từ bạn đã biết. " + if (need > 0) "Còn ${fmt(need)} từ nữa là đủ hôm nay." else "Bạn đã đủ số từ của hôm nay.",
            )
            if (s.gained.isNotEmpty()) {
                Heading("Từ vừa học", Modifier.padding(top = 16.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    s.gained.forEachIndexed { i, w ->
                        Box(Modifier.rise(minOf(i, 14), pop = true).clip(Medium).clickable { m.say(w) }.heightIn(min = 48.dp), Alignment.Center) { Text(w.text, style = HeadStyle, fontWeight = FontWeight.Medium) }
                    }
                }
            }
            if (s.wrong.isNotEmpty()) Heading("Từ hay sai", Modifier.padding(top = 16.dp))
            s.wrong.forEach { w ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Speak(m, w, Modifier.offset(x = (-16).dp))
                    Column(Modifier.offset(x = (-8).dp)) { Text(w.text, fontWeight = FontWeight.SemiBold); Soft(w.meaning) }
                }
            }
        }
    }
}
