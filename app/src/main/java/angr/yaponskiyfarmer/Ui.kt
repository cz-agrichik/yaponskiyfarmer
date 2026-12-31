package angr.yaponskiyfarmer

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import angr.yaponskiyfarmer.core.art.Art
import angr.yaponskiyfarmer.core.art.People
import angr.yaponskiyfarmer.core.art.Person
import angr.yaponskiyfarmer.core.art.Sprite
import angr.yaponskiyfarmer.core.game.Treat

// the colours: pastel paper, one bright pink for the main button
val Ink = Color(0xFF4A3B52)
val InkSoft = Color(0xFF86778E)
val Paper = Color(0xFFFFFBF7)
val PinkSoft = Color(0xFFFFEAF0)
val Pink = Color(0xFFF2668B)
val PinkDark = Color(0xFFC94468)
val Sky = Color(0xFF62B4DC)
val SkyDark = Color(0xFF3F8DB5)
val Gold = Color(0xFFF5B83D)
val GoldDark = Color(0xFFC98A1E)
val Leaf = Color(0xFF62B567)
val LeafDark = Color(0xFF43904A)
val LeafSoft = Color(0xFFDFF3DC)
val RedSoft = Color(0xFFFFDCDC)
val Red = Color(0xFFD9534F)
val Grey = Color(0xFFDDD5DC)
val GreyDark = Color(0xFFC2B8C2)

val Rounded = FontFamily(Font(R.font.mplus_rounded_500, FontWeight.Medium), Font(R.font.mplus_rounded_800, FontWeight.ExtraBold))

@Composable
fun FarmerTheme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = lightColorScheme(primary = Pink, background = Paper, surface = Paper, onSurface = Ink)) {
    CompositionLocalProvider(LocalTextStyle provides TextStyle(fontFamily = Rounded, fontWeight = FontWeight.Medium, color = Ink, fontSize = 16.sp), content = content)
}

/** On a tablet everything is larger, as if a phone were held closer: otherwise small cards would hang in the middle of a large empty screen. */
@Composable
fun Large(content: @Composable () -> Unit) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val d = LocalDensity.current
    val k = (minOf(maxWidth, maxHeight) / PHONE).coerceIn(1f, 1.6f)
    CompositionLocalProvider(LocalDensity provides if (k == 1f) d else Density(d.density * k, d.fontScale), content = content)
}
/** The narrow side of a screen after which it isn't a phone any more. */
private val PHONE = 560.dp

@Composable
fun Label(text: String, size: TextUnit = 16.sp, bold: Boolean = false, color: Color = Ink, modifier: Modifier = Modifier, align: TextAlign? = null) =
    Text(text, modifier, color = color, fontSize = size, fontWeight = if (bold) FontWeight.ExtraBold else FontWeight.Medium, textAlign = align, lineHeight = size * 1.3f)

/** A thick candy button that goes down under the finger. */
@Composable
fun Candy(onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = Pink, dark: Color = PinkDark, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    val touch = remember { MutableInteractionSource() }
    val down by touch.collectIsPressedAsState()
    val shape = RoundedCornerShape(20.dp)
    val sink = if (down || !enabled) 4.dp else 0.dp
    Box(
        modifier.padding(top = sink).clip(shape).background(if (enabled) dark else GreyDark)
            .clickable(interactionSource = touch, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(bottom = 5.dp - sink)
    ) {
        Row(
            Modifier.fillMaxWidth().clip(shape).background(if (enabled) color else Grey).padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically, content = content,
        )
    }
}

@Composable
fun Pill(icon: Sprite, text: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) = Row(
    modifier.clip(CircleShape).background(Paper.copy(alpha = .94f)).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .padding(start = 8.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
) {
    Icon(icon, 26.dp)
    Label(text, 18.sp, bold = true)
}

/** What the family wears: Save.treats. Every face in the game looks it up here. */
val LocalWardrobe = compositionLocalOf<Map<Treat, String>> { emptyMap() }

/** A face in a circle. */
@Composable
fun Face(p: Person, happy: Boolean, size: androidx.compose.ui.unit.Dp, back: Color = PinkSoft) { val wears = LocalWardrobe.current[p.treat]; Canvas(Modifier.size(size).clip(CircleShape).background(back)) {
    val k = this.size.width / 176f
    sprite(People.portrait(p, happy, wears), this.size.width / 2, this.size.height * .54f, k)
} }

@Composable
fun RoundButton(text: String, onClick: () -> Unit) = Box(Modifier.size(44.dp).clip(CircleShape).background(Paper).clickable(role = Role.Button, onClick = onClick), Alignment.Center) {
    Label(text, 22.sp, bold = true, color = InkSoft)
}

/** The lesson's arrow; [turn] — degrees from «down». It hops where it points. */
@Composable
fun Pointer(modifier: Modifier = Modifier, turn: Float = 0f) {
    val hop by rememberInfiniteTransition().animateFloat(0f, 1f, infiniteRepeatable(tween(520), RepeatMode.Reverse))
    Canvas(modifier.size(34.dp)) { rotate(turn) { sprite(Art.arrow, size.width / 2, size.height / 2 + (hop - .5f) * 9.dp.toPx(), size.width / 28f) } }
}

/** A round button at the side of the farm. */
@Composable
fun SideButton(onClick: () -> Unit, pointed: Boolean = false, content: @Composable () -> Unit) = Row(verticalAlignment = Alignment.CenterVertically) {
    if (pointed) Pointer(turn = -90f)
    Box(Modifier.size(50.dp).clip(CircleShape).background(if (pointed) Pink else Paper.copy(alpha = .94f)).padding(if (pointed) 3.dp else 0.dp).clip(CircleShape).background(Paper).clickable(role = Role.Button, onClick = onClick), Alignment.Center) { content() }
}

@Composable
fun Header(title: String, onBack: () -> Unit, sub: String? = null, tail: @Composable RowScope.() -> Unit = {}) =
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        RoundButton("×", onBack)
        Column(Modifier.weight(1f)) { Label(title, 21.sp, bold = true); if (sub != null) Label(sub, 13.sp, color = InkSoft) }
        tail()
    }

@Composable
fun SoundButton(onClick: () -> Unit) = Box(Modifier.size(48.dp).clip(CircleShape).background(Color(0xFFE3F1F8)).clickable(role = Role.Button, onClick = onClick), Alignment.Center) {
    Icon(Art.soundIcon, 28.dp)
}

/** Where the player writes the name. [onDone] — the keyboard's «done». */
@Composable
fun NameField(name: String, onChange: (String) -> Unit, back: Color, onDone: (() -> Unit)? = null) = BasicTextField(
    name, onChange, Modifier.fillMaxWidth().clip(CircleShape).background(back).padding(18.dp, 13.dp), singleLine = true,
    textStyle = TextStyle(fontFamily = Rounded, fontWeight = FontWeight.Medium, fontSize = 17.sp, color = Ink),
    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
    keyboardActions = KeyboardActions(onDone = { if (onDone != null) onDone() else defaultKeyboardAction(ImeAction.Done) }),
    decorationBox = { field -> Box { if (name.isEmpty()) Label(Texts.yourName, 17.sp, color = InkSoft); field() } },
)
