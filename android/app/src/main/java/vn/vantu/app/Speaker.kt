package vn.vantu.app

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.util.Log
import android.widget.Toast
import java.io.DataInputStream

/** Phát tiếng đọc gói sẵn trong app: voice.bin là các tệp Ogg nối liền, voice.idx là độ dài từng tệp. Gọi từ luồng chính. */
class Speaker(private val context: Context) {
    private val offsets: LongArray = context.assets.open("voice.idx").use { input ->
        val data = DataInputStream(input.buffered())
        val all = ArrayList<Long>(10_001).apply { add(0) }
        while (true) { data.mark(1); if (data.read() < 0) break; data.reset(); all += all.last() + data.readInt() }
        all.toLongArray()
    }
    private var player: MediaPlayer? = null
    private var warned = false

    fun speak(index: Int, rate: Float) {
        if (offsets[index] == offsets[index + 1]) { // bản dựng tạm chưa đủ tiếng
            player?.reset()
            Toast.makeText(context, R.string.no_audio, Toast.LENGTH_SHORT).show()
            return
        }
        val audio = context.getSystemService(AudioManager::class.java)
        if (audio.getStreamVolume(AudioManager.STREAM_MUSIC) == 0) {
            if (!warned) Toast.makeText(context, R.string.muted, Toast.LENGTH_LONG).show()
            warned = true
            return
        }
        warned = false
        try {
            val p = player ?: MediaPlayer().also {
                it.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                it.setOnErrorListener { _, what, extra -> fail("MediaPlayer $what/$extra", null); true }
                player = it
            }
            p.reset()
            context.assets.openFd("voice.bin").use { p.setDataSource(it.fileDescriptor, it.startOffset + offsets[index], offsets[index + 1] - offsets[index]) }
            p.setOnPreparedListener {
                if (rate != 1f) runCatching { it.playbackParams = it.playbackParams.setSpeed(rate) }
                it.start()
            }
            p.prepareAsync()
        } catch (e: Exception) { fail("speak", e) }
    }

    private fun fail(what: String, e: Exception?) {
        Log.w("VanTu", what, e)
        close()
        Toast.makeText(context, R.string.cannot_play, Toast.LENGTH_SHORT).show()
    }

    fun stop() { player?.reset() }
    fun close() { player?.release(); player = null }
}
