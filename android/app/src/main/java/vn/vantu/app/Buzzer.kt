package vn.vantu.app

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator

enum class Buzz { TAP, RIGHT, WRONG, DONE }

class Buzzer(context: Context) {
    private val vibrator = context.getSystemService(Vibrator::class.java)

    fun play(kind: Buzz) {
        if (vibrator?.hasVibrator() != true) return
        // thời gian nghỉ, rung, nghỉ, rung... tính bằng mili giây
        val pattern = when (kind) {
            Buzz.TAP -> longArrayOf(0, 18)
            Buzz.RIGHT -> longArrayOf(0, 35)
            Buzz.WRONG -> longArrayOf(0, 70, 80, 110)
            Buzz.DONE -> longArrayOf(0, 40, 70, 40, 70, 120)
        }
        vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
    }
}
