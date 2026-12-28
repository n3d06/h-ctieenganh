package vn.vantu.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : ComponentActivity() {
    private var model by mutableStateOf<AppModel?>(null)
    private lateinit var speaker: Speaker

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        enableEdgeToEdge()
        speaker = Speaker(this)
        val buzzer = Buzzer(this)
        setContent {
            LaunchedEffect(Unit) {
                val (dict, store) = withContext(Dispatchers.IO) {
                    val d = Dictionary.load(applicationContext)
                    d to Store(d, File(filesDir, "progress.json"))
                }
                model = AppModel(dict, store, speaker::speak, speaker::stop, buzzer::play)
            }
            AppTheme { App(model) }
        }
    }

    override fun onStop() { model?.store?.save(); speaker.stop(); super.onStop() }
    override fun onDestroy() { speaker.close(); super.onDestroy() }
}
