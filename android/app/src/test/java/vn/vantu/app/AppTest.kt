package vn.vantu.app

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h860dp-xhdpi")
class AppTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()

    private val file = File.createTempFile("progress", ".json").apply { delete() }
    private var day = LocalDate.of(2026, 1, 1)
    private val dict by lazy { Dictionary.load(ApplicationProvider.getApplicationContext()) }
    private fun store() = Store(dict, file) { day }

    private fun finishLesson(st: Store, wrongOnce: Boolean = false): Session {
        val s = Session.learn(dict, st, dict.words)!!
        var miss = wrongOnce
        var guard = 0
        while (s.phase != Phase.END && guard++ < 500) when (s.step) {
            Step.NEW -> s.study()
            Step.TYPE -> { s.type(if (miss) "zzz" else s.word.text.uppercase()); miss = false; s.next() }
            else -> { s.choose(s.options.indexOf(s.word)); s.next() }
        }
        return s
    }

    @Test fun loadsAllWords() {
        assertEquals(10_000, dict.words.size)
        assertEquals(10_000, dict.byText.size)
        assertEquals(TOPICS.keys, dict.byTopic.keys)
        assertEquals("kitchen", dict.search("nhà bếp").first().text)
        assertEquals("run", dict.search("run").first().text)
    }

    @Test fun lessonThenReview() {
        val st = store()
        assertEquals(334, st.plan().quota)
        val s = finishLesson(st, wrongOnce = true)
        assertEquals(20, s.added); assertEquals(1, s.wrong.size); assertEquals(60, s.done)
        assertEquals(314, st.plan().need)
        assertTrue(st.due().isEmpty())
        day = day.plusDays(1)
        assertEquals(20, st.due().size)
        assertEquals(1, st.streak())
        val r = Session.review(dict, st, dict.words)!!
        val forgot = r.word
        r.reveal(); r.grade(false)
        while (r.phase != Phase.END) { r.reveal(); r.grade(true) }
        assertEquals(1, st.mark(forgot)!!.box)
        assertEquals(20, st.log().reviewed)
        assertEquals(20, st.plan().done)
        assertEquals(2, st.streak())
    }

    @Test fun knownWordsAreReplaced() {
        val st = store()
        val s = Session.learn(dict, st, dict.words)!!
        repeat(3) { s.alreadyKnown() }
        assertEquals(60, s.total); assertEquals(3, s.known); assertEquals(dict.words[22], s.word)
        val few = Session.learn(dict, st, dict.words.takeLast(2))!!
        few.alreadyKnown(); few.alreadyKnown()
        assertEquals(Phase.END, few.phase)
    }

    @Test fun savesAndRestores() {
        val st = store(); finishLesson(st); st.save()
        val until = System.currentTimeMillis() + 5000
        while (!file.exists() && System.currentTimeMillis() < until) Thread.sleep(20)
        assertEquals(20, store().plan().done)
        val other = Store(dict, File(file.path + "2")) { day }
        assertFalse(other.import("rác")); assertTrue(other.import(st.export()))
        assertEquals(20, other.plan().done)
        // mã từ trang web
        val web = Store(dict, File(file.path + "3")) { day }
        assertTrue(web.import("""{"w":{"you":[2,20455,1767200000],"khongco":[1,1,1]},"log":{"2026-01-01":{"n":1,"r":0,"s":3}},"meta":{"target":3000,"days":60,"start":"2026-01-01","rate":0.9,"voice":"x","auto":false,"typing":true,"upd":1767200000}}"""))
        assertEquals(1, web.plan().done); assertEquals(3000, web.settings.target); assertFalse(web.settings.autoSpeak)
    }

    @Test fun everyWordHasAudio() {
        val assets = ApplicationProvider.getApplicationContext<android.content.Context>().assets
        val sizes = java.nio.ByteBuffer.wrap(assets.open("voice.idx").readBytes()).asIntBuffer()
        assertEquals(dict.words.size, sizes.remaining())
        val sound = assets.open("voice.bin").readBytes()
        var at = 0
        while (sizes.hasRemaining()) { assertEquals("OggS", String(sound, at, 4)); at += sizes.get() }
        assertEquals(sound.size, at)
    }

    private fun shot(name: String) {
        val dir = System.getenv("SHOTS") ?: return
        ui.waitForIdle()
        val v = ui.activity.window.decorView
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        ui.runOnUiThread { v.draw(Canvas(b)) }
        File(dir, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun walk(suffix: String) {
        val said = mutableListOf<String>()
        val buzzes = mutableListOf<Buzz>()
        val m = AppModel(dict, store(), { i, _ -> said += dict.words[i].text }, {}, { buzzes += it })
        ui.setContent { AppTheme { App(m) } }
        ui.onNodeWithText("334").assertExists(); ui.onNodeWithText("từ mới còn lại hôm nay").assertExists(); shot("today$suffix")
        ui.onNodeWithText("Học 20 từ tiếp theo").performClick()
        ui.onNodeWithText("Từ mới đây, nghe thử nhé").assertExists(); shot("new$suffix")
        assertEquals(listOf("you"), said)
        ui.onNodeWithContentDescription("Nghe: you").performClick()
        assertEquals(2, said.size)
        repeat(5) { ui.onNodeWithText("Học từ này").performClick() }
        val s = m.session!!
        val bad = s.options.indexOfFirst { it !== s.word }
        ui.onNodeWithText(s.options[bad].meaning).performClick()
        ui.onNodeWithText("Tiếp tục").assertExists(); ui.onNodeWithText("Chưa đúng, lát nữa mình hỏi lại nhé").assertExists(); assertEquals(Buzz.WRONG, buzzes.last()); assertTrue(Buzz.TAP in buzzes); shot("wrong$suffix")
        ui.runOnIdle { m.closeSession(); while (m.session == null) m.session = finishLessonUntilTyping(m) }
        ui.onNodeWithText("Gõ từ tiếng Anh nào").assertExists()
        ui.onNode(hasSetTextAction()).performTextInput(m.session!!.word.text); shot("type$suffix")
        ui.onNodeWithText("Kiểm tra").performClick()
        ui.waitForIdle()
        assertEquals(1, m.session!!.added)
        ui.runOnIdle { m.closeSession() }
        ui.onNodeWithText("Chủ đề").performClick(); shot("topics$suffix")
        ui.onNode(hasSetTextAction()).performTextInput("nhà bếp")
        ui.onNodeWithText("kitchen").assertExists()
        ui.onNode(hasSetTextAction()).performTextReplacement("qqqq"); ui.onNodeWithText("Nghé không tìm thấy", substring = true).assertExists(); shot("none$suffix")
        ui.runOnIdle { m.query = ""; m.topic = "anuong" }
        ui.onNodeWithText("Ăn uống").assertExists(); shot("topic$suffix")
        ui.onNodeWithText("Tiến độ").performClick(); shot("progress$suffix")
        ui.onNodeWithText("Nghe thử").performScrollTo().performClick()
        assertEquals("vocabulary", said.last())
        val n = buzzes.size
        ui.onNodeWithText("Rung khi bấm và khi trả lời").performScrollTo().performClick()
        ui.runOnIdle { m.buzz(Buzz.TAP) }
        assertEquals(n, buzzes.size)
    }

    private fun motion(suffix: String) {
        day = LocalDate.now().minusDays(2)
        val st = store()
        repeat(17) { finishLesson(st) }
        day = day.plusDays(1); repeat(8) { finishLesson(st) }
        day = day.plusDays(1); finishLesson(st)
        val m = AppModel(dict, st, { _, _ -> }, {}, {})
        var dark: Boolean? = null
        ui.setContent { AppTheme(m.store.settings.theme, { dark = it }) { App(m) } }
        ui.waitForIdle(); shot("days$suffix")
        val icon = ui.activity.getDrawable(R.mipmap.icon)!!
        System.getenv("SHOTS")?.let { d -> val b = Bitmap.createBitmap(216, 216, Bitmap.Config.ARGB_8888); icon.setBounds(0, 0, 216, 216); icon.draw(Canvas(b)); File(d, "icon.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        ui.runOnIdle { m.review(dict.words) }
        val first = m.session!!.word
        ui.onNodeWithText(first.meaning).assertDoesNotExist()
        ui.onNodeWithText("Xem nghĩa").performClick()
        ui.onNodeWithText(first.meaning).assertExists(); shot("flip$suffix")
        // thẻ cũ đang bay đi thì vẫn giữ nội dung cũ
        ui.mainClock.autoAdvance = false
        ui.onNodeWithText("Nhớ").performClick()
        ui.mainClock.advanceTimeBy(160)
        ui.onNodeWithText(first.text).assertExists()
        ui.onNodeWithText(m.session!!.word.text).assertExists()
        ui.mainClock.autoAdvance = true
        ui.waitForIdle()
        ui.onNodeWithText(first.text).assertDoesNotExist()
        ui.onNodeWithText("1/40").assertExists()
        ui.runOnIdle { m.closeSession(); m.learn(dict.words); val s = m.session!!; while (s.phase != Phase.END) when (s.step) { Step.NEW -> s.study(); Step.TYPE -> { s.type(s.word.text); s.next() }; else -> { s.choose(s.options.indexOf(s.word)); s.next() } } }
        ui.onNodeWithText("Từ vừa học").assertExists(); shot("finish$suffix")
        ui.onNodeWithText("Học tiếp").performClick()
        ui.onNodeWithText("0/60").assertExists()
        ui.onNodeWithText("Biết rồi").performClick()
        ui.onNodeWithText("0/60").assertExists()
        ui.onNodeWithText("Thoát").performClick()
        ui.onNodeWithText("Lịch học").assertExists()
        ui.runOnIdle { m.topic = "anuong"; m.tab = Tab.TOPICS }
        ui.runOnIdle { ui.activity.onBackPressedDispatcher.onBackPressed() }
        ui.onNodeWithText("49 chủ đề").assertExists()
        ui.runOnIdle { ui.activity.onBackPressedDispatcher.onBackPressed() }
        ui.onNodeWithText("Lịch học").assertExists()
        val system = dark
        ui.onNodeWithText("Tiến độ").performClick()
        ui.onNodeWithText("Theo máy").performScrollTo().performClick()
        val other = if (system == true) "Sáng" else "Tối"
        ui.onNodeWithText(other).performClick()
        ui.waitForIdle()
        assertEquals(system != true, dark); shot("theme$suffix")
        val copy = Store(dict, File(file.path + "4")); copy.import(st.export())
        assertEquals(if (system == true) "light" else "dark", copy.settings.theme)
        ui.runOnIdle { m.tab = Tab.TODAY }
        ui.waitForIdle(); shot("theme2$suffix")
    }

    @Test fun motionLight() = motion("")
    @Test @Config(qualifiers = "w360dp-h720dp-night-xhdpi", fontScale = 1.3f) fun motionDark() = motion("-dark")

    private fun finishLessonUntilTyping(m: AppModel): Session {
        val s = Session.learn(dict, m.store, dict.words)!!
        while (s.step != Step.TYPE) if (s.step == Step.NEW) s.study() else { s.choose(s.options.indexOf(s.word)); s.next() }
        return s
    }

    @Test fun screensLight() = walk("")
    @Test @Config(qualifiers = "w360dp-h720dp-night-xhdpi", fontScale = 1.3f) fun screensDarkLargeText() = walk("-dark")
}
