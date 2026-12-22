package angr.yaponskiyfarmer

import android.content.Context
import android.speech.tts.TextToSpeech
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/** Reads the words aloud with the phone's own Japanese voice. No such voice — [ready] stays false and the sound buttons are hidden. */
class Voice(context: Context) {
    var ready by mutableStateOf(false); private set
    private var tts: TextToSpeech? = null

    init {
        tts = TextToSpeech(context) { status ->
            val t = tts
            if (status == TextToSpeech.SUCCESS && t != null) {
                ready = runCatching { t.setLanguage(Locale.JAPANESE) >= TextToSpeech.LANG_AVAILABLE }.getOrDefault(false)
                if (ready) t.setSpeechRate(.85f)
            }
        }
    }

    fun say(text: String) {
        if (ready) tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, text)
    }

    fun close() {
        ready = false
        tts?.shutdown()
        tts = null
    }
}
