package angr.yaponskiyfarmer

import android.media.AudioManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import angr.yaponskiyfarmer.core.game.Tutorial
import java.io.File

class MainActivity : ComponentActivity() {
    private lateinit var model: GameModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // see-through bars with dark signs: the farm goes under them
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.light(0, 0), navigationBarStyle = SystemBarStyle.light(0, 0))
        volumeControlStream = AudioManager.STREAM_MUSIC
        model = GameModel(File(filesDir, "save.json"), Voice(applicationContext))
        setContent {
            FarmerTheme { Large { CompositionLocalProvider(LocalWardrobe provides model.save.treats) {
                BackHandler(enabled = model.canGoBack) { model.back() }
                // each place keeps where it was scrolled to: back from the grammar — to the same line of the story
                val keeper = rememberSaveableStateHolder()
                val p = model.place
                keeper.SaveableStateProvider(p.toString()) {
                    when (p) {
                        Place.Farm -> if (model.save.tutorial == Tutorial.NEW) IntroScreen(model) else FarmScreen(model)
                        Place.School -> SchoolScreen(model)
                        is Place.Lesson -> LessonScreen(model)
                        Place.Grammar -> GrammarScreen(model)
                        Place.Ideas -> IdeasScreen(model)
                        Place.Patterns -> PatternsScreen(model)
                        Place.Settings -> SettingsScreen(model)
                        Place.Learn -> LearnScreen(model)
                        Place.Words -> WordsScreen(model)
                        Place.Alphabet -> AlphabetScreen(model)
                        is Place.SignPage -> SignScreen(model, p.text)
                        Place.Kanji -> KanjiScreen(model)
                        is Place.GlyphPage -> GlyphScreen(model, p.text)
                        Place.Library -> LibraryScreen(model)
                        is Place.Book -> StoryScreen(model, p.id)
                        is Place.Help -> HelpScreen(model, p.article)
                    }
                }
            } } }
        }
    }

    override fun onRestart() {
        super.onRestart()
        model.voice.check()
        model.wake()
    }

    override fun onStop() {
        super.onStop()
        model.voice.hush()
        model.sleep()
        model.flush()
    }

    override fun onDestroy() {
        super.onDestroy()
        model.voice.close()
    }
}
