package vn.vantu.app

import android.content.Context
import android.speech.tts.TextToSpeech
import android.widget.Toast
import java.util.Locale

/** Đọc tiếng Anh bằng giọng có sẵn của máy. Gọi từ luồng chính. */
class Speaker(private val context: Context) {
    private enum class State { STARTING, READY, FAILED }

    private var state = State.STARTING
    private var pending: Pair<String, Float>? = null
    private var engine: TextToSpeech? = null

    init { start() }

    private fun start() {
        state = State.STARTING
        engine = TextToSpeech(context.applicationContext) { status ->
            context.mainExecutor.execute {
                val ok = status == TextToSpeech.SUCCESS && (engine?.setLanguage(Locale.US) ?: -1) >= TextToSpeech.LANG_AVAILABLE
                state = if (ok) State.READY else State.FAILED
                pending?.let { (t, r) -> pending = null; speak(t, r) }
            }
        }
    }

    fun speak(text: String, rate: Float) {
        when (state) {
            State.STARTING -> pending = text to rate
            State.READY -> {
                engine?.setSpeechRate(rate)
                if (engine?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "word") != TextToSpeech.SUCCESS) {
                    engine?.shutdown(); pending = text to rate; start()
                }
            }
            State.FAILED -> {
                Toast.makeText(context, R.string.no_voice, Toast.LENGTH_LONG).show()
                engine?.shutdown(); start() // lần bấm sau sẽ nhận giọng vừa cài
            }
        }
    }

    fun stop() { pending = null; if (state == State.READY) engine?.stop() }
    fun close() { engine?.shutdown() }
}
