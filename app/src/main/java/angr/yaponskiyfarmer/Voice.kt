package angr.yaponskiyfarmer

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import angr.yaponskiyfarmer.core.school.Spoken
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * The phone's own voices: the Japanese one reads the words, and in the lessons it and the Russian one speak by turns, each its own part of the line.
 * No Japanese voice — [ready] stays false and the sound buttons are hidden; what there is — still speaks.
 */
class Voice(private val context: Context) {
    var ready by mutableStateOf(false); private set
    var russian by mutableStateOf(false); private set
    private var tts: TextToSpeech? = null
    /** Every call to the voice goes to another process and may take a while: not on the screen's own thread. */
    private val line = Executors.newSingleThreadExecutor()
    /** What is asked for last; anything older that still waits in the [line] isn't said. */
    private val turn = AtomicInteger()

    init { tts = TextToSpeech(context) { status -> if (status == TextToSpeech.SUCCESS) check() } }

    /** Which voices there are: at the start and after every return to the game — one may have been added in the phone's settings. */
    fun check() {
        val t = tts ?: return
        line.execute {
            fun speaks(l: Locale) = runCatching { t.setLanguage(l) >= TextToSpeech.LANG_AVAILABLE }.getOrDefault(false)
            val ru = speaks(RUSSIAN); val ja = speaks(Locale.JAPANESE)
            Handler(Looper.getMainLooper()).post { russian = ru; ready = ja }
        }
    }

    /** A Japanese word or sentence. */
    fun say(text: String) = read(listOf(Spoken(text, true)))

    /** A line of a lesson: each part by its own voice, one after another. Where there is no Japanese voice, the Russian one reads the kiriji. */
    fun read(parts: List<Spoken>) {
        val t = tts ?: return
        val mine = turn.incrementAndGet()
        val say = parts.mapNotNull { p -> if (p.japanese && ready) Locale.JAPANESE to p.text else if (russian && (!p.japanese || p.seen != p.text)) RUSSIAN to p.seen else null }
        line.execute {
            if (turn.get() != mine) return@execute
            runCatching {
                t.stop()
                say.forEachIndexed { n, (language, text) ->
                    if (turn.get() != mine) return@execute
                    // the language and the pace go with each piece into the queue
                    t.setLanguage(language); t.setSpeechRate(if (language == RUSSIAN) 1f else .85f)
                    if (n > 0 && language != say[n - 1].first) t.playSilentUtterance(90, TextToSpeech.QUEUE_ADD, "$mine.$n-")
                    t.speak(text, if (n == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, "$mine.$n")
                }
            }
        }
    }

    fun hush() { turn.incrementAndGet(); line.execute { runCatching { tts?.stop() } } }

    /** The phone's page where voices are chosen and added. */
    fun settings() {
        fun open(action: String) = runCatching { context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
        if (!open("com.android.settings.TTS_SETTINGS")) open("android.settings.SETTINGS")
    }

    fun close() {
        ready = false; russian = false
        line.execute { tts?.shutdown(); tts = null }
        line.shutdown()
    }

    private companion object { val RUSSIAN: Locale = Locale.forLanguageTag("ru-RU") }
}
