package dev.prota.launcher

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.Surface
import androidx.tv.material3.Text

/**
 * Remembers where the remote put the focus. Android also moves the focus by itself, when a focused item is
 * disabled or removed; that is not a choice of the person, so it is undone.
 */
class FocusMemory(private val inKey: () -> Boolean) {
    private val requesters = mutableMapOf<String, FocusRequester>()
    private var last: String? = null

    /** Goes up when the focus landed somewhere nobody asked for. */
    var strays by mutableIntStateOf(0)
        private set

    fun isOn(key: String) = last == key
    val inSidebar get() = last?.startsWith("side:") == true

    /** The list this item belongs to, such as "fav". */
    val list get() = last?.substringBefore(':')

    /** Moves the focus to an item that may only appear with the next frame. */
    fun aim(key: String) { remember(key); strays++ }

    fun requester(key: String) = requesters.getOrPut(key) { FocusRequester() }

    /** @return whether the person moved here. */
    fun focused(key: String): Boolean {
        if (key == last) return true
        if (!inKey()) { strays++; return false }
        remember(key)
        return true
    }

    private fun remember(key: String) { last = key }

    fun request(key: String) = runCatching { requester(key).requestFocus() }.getOrDefault(false)
    fun forget() { last = null }

    suspend fun restore(first: String) {
        withFrameNanos { }
        if (last?.let(::request) == true) return
        remember(first)
        request(first)
    }
}

@Composable
private fun Modifier.remembered(memory: FocusMemory, key: String, onChange: (Boolean) -> Unit): Modifier =
    focusRequester(memory.requester(key)).onFocusChanged {
        onChange(it.isFocused)
    }

private val CardWidth = 112.dp
val CardHeight = 63.dp
private val CardRadius = 14.dp
private val CardShape = RoundedCornerShape(CardRadius)

/** Keeps text readable where it sits directly on the wallpaper. */
val OnPhoto = TextStyle(shadow = Shadow(Color.Black, Offset(0f, 1f), 7f))

private val cardSheen = Brush.linearGradient(0f to Color.White.copy(alpha = 0.22f), 0.5f to Color.Transparent)

@Composable
private fun lift(focused: Boolean) = animateFloatAsState(if (focused) 1f else 0f, tween(140), label = "lift")

private const val CARD_GROWTH = 0.08f

/**
 * The focus outline: one 3dp white line that touches the card and follows its corners. It reaches half a dp under the
 * card so no wallpaper shows through the seam. Sized so the card's growth does not scale it.
 */
private fun Modifier.focusOutline(lift: State<Float>) = drawBehind {
    val shown = lift.value
    if (shown == 0f) return@drawBehind
    val unit = 1.dp.toPx() / (1f + CARD_GROWTH * shown)
    val grow = 1.25f * unit // The middle of the line, which runs from 0.5dp inside to 3dp outside.
    drawRoundRect(
        Color.White, Offset(-grow, -grow), Size(size.width + 2 * grow, size.height + 2 * grow),
        CornerRadius(CardRadius.toPx() + grow), Stroke(3.5f * unit), alpha = shown,
    )
}

/**
 * OK on a card. A short press acts when it is released, a held one acts at once and its release does nothing.
 * MainActivity drops the rest of a held press, so the menu that opened never receives it.
 */
@Composable
private fun Modifier.okKey(enabled: Boolean, onHold: () -> Unit, onPress: () -> Unit): Modifier {
    var down by remember { mutableStateOf(false) }
    return onFocusChanged { if (!it.isFocused) down = false }.onPreviewKeyEvent { event ->
        if (!enabled || !isOk(event.nativeKeyEvent.keyCode)) return@onPreviewKeyEvent false
        if (event.type == KeyEventType.KeyDown) {
            if (event.nativeKeyEvent.repeatCount == 0) down = true
            else if (down) { down = false; onHold() }
        } else if (down) { down = false; onPress() }
        true
    }
}

/** The body of every card: glass, growth, outline and sheen. Without [onHold], holding OK is a normal press. */
@Composable
private fun CardSurface(
    memory: FocusMemory, key: String, enabled: Boolean, modifier: Modifier, height: Dp, lift: State<Float>, fill: Float,
    onFocus: (Boolean) -> Unit, onHold: (() -> Unit)?, onClick: () -> Unit, content: @Composable BoxScope.() -> Unit,
) = Surface(
    onClick,
    modifier.size(CardWidth, height)
        .graphicsLayer {
            val scale = 1f + CARD_GROWTH * lift.value
            scaleX = scale; scaleY = scale
        }
        .focusOutline(lift)
        .then(if (onHold == null) Modifier else Modifier.okKey(enabled, onHold, onClick))
        .remembered(memory, key) { onFocus(it); if (it) memory.focused(key) },
    enabled = enabled,
    shape = ClickableSurfaceDefaults.shape(CardShape),
    colors = ClickableSurfaceDefaults.colors(
        containerColor = Color.White.copy(alpha = fill), focusedContainerColor = Color.White.copy(alpha = 0.24f),
        pressedContainerColor = Color.White.copy(alpha = 0.24f), disabledContainerColor = Color.White.copy(alpha = fill),
        contentColor = Color.White, focusedContentColor = Color.White, pressedContentColor = Color.White, disabledContentColor = Color.White,
    ),
    scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
) {
    Box(
        Modifier.fillMaxSize().drawWithContent {
            drawContent()
            if (lift.value > 0f) drawRect(cardSheen, alpha = lift.value)
        },
        Alignment.Center, content = content,
    )
}

@Composable
private fun CardLabel(text: String, focused: Boolean, lift: State<Float>) = Text(
    text, Modifier.fillMaxWidth().padding(top = 8.dp).graphicsLayer { translationY = 4.dp.toPx() * lift.value }, color = Color.White.copy(alpha = if (focused) 1f else 0.92f),
    fontSize = 12.sp, lineHeight = 15.sp, fontWeight = if (focused) FontWeight.SemiBold else FontWeight.Normal,
    textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis, style = OnPhoto,
)

@Composable
fun AppCard(
    memory: FocusMemory, key: String, app: App, enabled: Boolean, modifier: Modifier,
    onLongClick: () -> Unit, note: String? = null, onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val lift = lift(focused)
    Column(Modifier.width(CardWidth).padding(top = 10.dp, bottom = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        CardSurface(memory, key, enabled, modifier, CardHeight, lift, 0.10f, { focused = it }, onLongClick, onClick) {
            if (app.banner != null) Image(app.banner, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else app.icon?.let { Image(it, null, Modifier.size(38.dp)) }
        }
        CardLabel(app.label, focused, lift)
        if (note != null) CardNote(note, lift)
    }
}

/** [connected] true shows the green dot, false dims the card, null does neither. */
class InputCard(val icon: Int, val label: String, val detail: String?, val connected: Boolean?, val onClick: () -> Unit)

private val ConnectedGreen = Color(0xFF34C759)

/** The quiet second line: an input's status, or that an app is hidden. */
@Composable
private fun CardNote(text: String, lift: State<Float>) = Text(
    text, Modifier.fillMaxWidth().padding(top = 1.dp).graphicsLayer { translationY = 4.dp.toPx() * lift.value },
    color = Color.White.copy(alpha = 0.82f), fontSize = 11.sp, lineHeight = 14.sp,
    textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis, style = OnPhoto,
)

@Composable
fun SquareCard(memory: FocusMemory, key: String, card: InputCard, enabled: Boolean, modifier: Modifier) {
    var focused by remember { mutableStateOf(false) }
    val lift = lift(focused)
    val dim = if (card.connected == false) 0.55f else 1f
    Column(Modifier.width(CardWidth).padding(top = 10.dp, bottom = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        CardSurface(memory, key, enabled, modifier, CardWidth, lift, 0.16f, { focused = it }, null, card.onClick) {
            Icon(painterResource(card.icon), null, Modifier.size(72.dp).graphicsLayer { alpha = dim })
            if (card.connected == true) Box(Modifier.align(Alignment.TopEnd).padding(12.dp).size(8.dp).background(ConnectedGreen, CircleShape))
        }
        Column(Modifier.graphicsLayer { alpha = if (focused || dim == 1f) 1f else 0.85f }) {
            CardLabel(card.label, focused, lift)
            if (card.detail != null) CardNote(card.detail, lift)
        }
    }
}

private val focusGlass = Brush.verticalGradient(0f to Color.White.copy(alpha = 0.26f), 1f to Color.White.copy(alpha = 0.16f))

/**
 * One labelled line: a sidebar entry, a settings row or a menu entry. Transparent; only the focused one gets glass.
 * [active] marks the open section with a short bar and full white text, so it never looks like the focus.
 */
@Composable
fun GlassItem(
    memory: FocusMemory, key: String, label: String, enabled: Boolean = true, modifier: Modifier = Modifier,
    icon: Int? = null, detail: String? = null, active: Boolean? = null, height: Int = 42,
    onFocus: () -> Unit = {}, onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val lift = lift(focused)
    val text = if (focused || active != false) 1f else 0.74f
    Surface(
        onClick,
        modifier.remembered(memory, key) { focused = it; if (it && memory.focused(key)) onFocus() },
        enabled = enabled, shape = ClickableSurfaceDefaults.shape(CardShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.Transparent, contentColor = Color.White, focusedContainerColor = Color.Transparent,
            focusedContentColor = Color.White, pressedContainerColor = Color.White.copy(alpha = 0.1f),
            pressedContentColor = Color.White, disabledContainerColor = Color.Transparent, disabledContentColor = Color.White,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
    ) {
        Row(
            Modifier.fillMaxWidth().height(height.dp).drawBehind {
                if (lift.value > 0f) drawRect(focusGlass, alpha = lift.value)
                if (active == true) {
                    val bar = Size(3.dp.toPx(), 16.dp.toPx())
                    drawRoundRect(Color.White, Offset(4.dp.toPx(), (size.height - bar.height) / 2), bar, CornerRadius(bar.width))
                }
            }.padding(horizontal = 16.dp).graphicsLayer { alpha = text },
            Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
        ) {
            if (icon != null) Icon(painterResource(icon), null, Modifier.size(18.dp))
            Text(label, Modifier.weight(1f), fontSize = 14.sp, fontWeight = if (focused) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (detail != null) Text(detail, color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp)
        }
    }
}
