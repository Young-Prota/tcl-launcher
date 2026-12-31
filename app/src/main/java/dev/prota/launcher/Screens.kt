package dev.prota.launcher

import android.text.format.DateFormat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PlatformImeOptions
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

enum class Section(val title: Int, val icon: Int) {
    SEARCH(R.string.search, R.drawable.ic_search),
    APPS(R.string.apps, R.drawable.ic_apps),
    SETTINGS(R.string.settings, R.drawable.ic_tune),
    INPUTS(R.string.inputs, R.drawable.ic_input),
    NETWORK(R.string.network, R.drawable.ic_wifi),
}

private const val COLUMNS = 5
private val Gap = 22.dp
private val Start = 36.dp
private val RowPadding = PaddingValues(start = Start, end = 40.dp)
private const val DIM = 0.65f
private const val SCROLLED_DIM = 0.35f

/** 0 at the opening position, 1 once the list has moved by about one row. */
private fun LazyListState.scrolled(density: Density) = if (firstVisibleItemIndex > 0) 1f
    else (firstVisibleItemScrollOffset / with(density) { 120.dp.toPx() }).coerceAtMost(1f)

@Composable
fun LauncherScreen(a: MainActivity) {
    val focus = a.focus
    // Android picks a focus of its own when a window appears, so wait for that before choosing.
    val ready = a.menuFor == null && a.model.installed.isNotEmpty() && LocalWindowInfo.current.isWindowFocused
    val first = firstKey(a)
    LaunchedEffect(ready, a.homePresses, focus.strays) { if (ready) focus.restore(first) }

    val backdrop = rememberBackdrop(a, a.now)
    CompositionLocalProvider(LocalBackdrop provides backdrop) {
        Box(Modifier.fillMaxSize()) {
            BackdropImage(backdrop)
            val dim = animateFloatAsState(if (a.section == Section.APPS) 0f else DIM, if (a.jump) snap() else tween(180), label = "dim")
            val appList = rememberLazyListState()
            // Rows that reach the sky need a slightly darker photo behind their names. The opening position does not.
            fun shade(density: Density) = maxOf(dim.value, SCROLLED_DIM * appList.scrolled(density))
            Box(Modifier.fillMaxSize().drawBehind { shade(this).let { if (it > 0f) drawRect(Color.Black, alpha = it) } })
            Row(Modifier.fillMaxSize()) {
                Sidebar(a, { 0.5f + dim.value * 0.35f }) { a.enterSection(ok = false) }
                Box(
                    Modifier.fillMaxSize().focusProperties {
                        onExit = {
                            when (requestedFocusDirection) {
                                FocusDirection.Left -> focus.request(sideKey(a.section))
                                FocusDirection.Up, FocusDirection.Down, FocusDirection.Right -> cancelFocusChange()
                                else -> Unit
                            }
                        }
                    }.focusGroup(),
                ) {
                    key(a.section) {
                        when (a.section) {
                            Section.SEARCH -> Search(a)
                            Section.APPS -> Apps(a, appList)
                            Section.SETTINGS -> if (a.showHidden) HiddenApps(a) else Rows(a, R.string.settings, settingsRows(a))
                            Section.INPUTS -> Inputs(a)
                            Section.NETWORK -> Rows(a, R.string.network, networkRows(a))
                        }
                    }
                }
            }
            a.menuFor?.let { AppMenu(a, it) }
        }
    }
}

internal fun sideKey(section: Section) = "side:$section"

/** Where the focus goes when a section is entered. */
internal fun firstKey(a: MainActivity) = when (a.section) {
    Section.SEARCH -> "field"
    Section.APPS -> a.model.homeApps.firstOrNull()?.let { "fav:${it.packageName}" }
        ?: a.model.recentApps.firstOrNull()?.let { "rec:${it.packageName}" }
        ?: a.model.apps.firstOrNull()?.let { "all:${it.packageName}" } ?: sideKey(Section.APPS)
    Section.SETTINGS -> if (a.showHidden) a.model.hiddenApps.firstOrNull()?.let { "hid:${it.packageName}" } ?: NO_HIDDEN else "row:0"
    else -> "row:0"
}

// Sidebar

@Composable
private fun Sidebar(a: MainActivity, shade: () -> Float, enterContent: () -> Boolean) = Column(
    Modifier.padding(start = 20.dp, top = 20.dp, bottom = 20.dp).width(172.dp).fillMaxHeight()
        .glass(RoundedCornerShape(28.dp), shade)
        .focusProperties {
            onExit = {
                when (requestedFocusDirection) {
                    FocusDirection.Right -> if (!enterContent()) cancelFocusChange()
                    FocusDirection.Up, FocusDirection.Down, FocusDirection.Left -> cancelFocusChange()
                    else -> Unit
                }
            }
        }
        .focusGroup().padding(horizontal = 12.dp),
    Arrangement.spacedBy(6.dp),
) {
    Clock(a.now, Modifier.padding(start = 12.dp, top = 22.dp, bottom = 26.dp))
    Section.entries.forEach { section ->
        GlassItem(
            a.focus, sideKey(section), stringResource(section.title), enabled = a.menuFor == null, icon = section.icon,
            active = section == a.section, onFocus = { a.show(section) },
        ) {
            a.enterSection(ok = true)
        }
    }
}

/** AM and PM, left out of the clock on purpose. */
private val DayPeriod = Regex("[\\s\u202F]*[abB]+[\\s\u202F]*")

@Composable
private fun Clock(now: Long, modifier: Modifier) {
    val context = LocalContext.current
    val date = Date(now)
    // The language the texts are in, with the TV's region: a TV set to French shows English texts, so also English dates.
    val language = stringResource(R.string.language)
    val locales = LocalConfiguration.current.locales
    val locale = (0 until locales.size()).map(locales::get).firstOrNull { it.language == language } ?: Locale.forLanguageTag(language)
    fun format(parts: String) = DateFormat.getBestDateTimePattern(locale, parts).replace(DayPeriod, "")
        .let { SimpleDateFormat(it, locale).format(date) }
    Column(modifier) {
        Text(
            format(if (DateFormat.is24HourFormat(context)) "Hm" else "hm"),
            color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Light, letterSpacing = (-0.5).sp, lineHeight = 36.sp,
        )
        Text(format("EEEMMMd").replaceFirstChar { it.titlecase(locale) }, color = Color.White.copy(alpha = 0.72f), fontSize = 12.sp)
    }
}

/** Entering a section and pressing Home both start at the top. The section keeps everything else. */
@Composable
private fun TopOnEntry(a: MainActivity, state: LazyListState) = LaunchedEffect(a.entries, a.homePresses) { state.scrollToItem(0) }

// Apps

/** Opens with the first row in the lower half, then scrolls over the full height with the focused card in the middle. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Apps(a: MainActivity, state: LazyListState) {
    val sections = listOf(Triple("fav", R.string.favorites, a.model.homeApps), Triple("rec", R.string.recents, a.model.recentApps))
        .filter { it.third.isNotEmpty() }
    val sideways = LocalBringIntoViewSpec.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val rows = remember(state, scope, density) { RowCentering(state, scope, density) }
    // The first card must exist again before it can take the focus.
    TopOnEntry(a, state)

    CompositionLocalProvider(LocalBringIntoViewSpec provides Still) {
        LazyColumn(Modifier.fillMaxSize(), state, contentPadding = PaddingValues(top = FirstRow, bottom = 28.dp)) {
            sections.forEachIndexed { index, (prefix, title, apps) ->
                item(prefix) {
                    CompositionLocalProvider(LocalBringIntoViewSpec provides sideways) {
                        AppRow(a, stringResource(title), prefix, apps, rows.row(prefix, index, headed = true))
                    }
                }
            }
            appGrid("all", a.model.apps, rows, sections.size, { Heading(stringResource(R.string.all_apps)) }) { app, last ->
                Card(a, "all", app, Modifier.stopRight(last))
            }
        }
    }
}

/** Apps in rows of five, for All apps and Hidden apps. [header] sits above the first row and scrolls with it. */
private fun LazyListScope.appGrid(
    prefix: String, apps: List<App>, rows: RowCentering, before: Int, header: @Composable () -> Unit,
    card: @Composable (App, last: Boolean) -> Unit,
) = apps.chunked(COLUMNS).let { grid ->
    itemsIndexed(grid, key = { _, row -> "$prefix:" + row.first().packageName }) { r, row ->
        if (r == 0) header()
        Row(
            rows.row("$prefix:" + row.first().packageName, before + r, headed = r == 0).padding(RowPadding),
            Arrangement.spacedBy(Gap),
        ) {
            row.forEachIndexed { i, app -> key(app.packageName) { card(app, r == grid.lastIndex && i == row.lastIndex) } }
        }
    }
}

private val FirstRow = 270.dp // The middle of the screen.
private val CardTop = 10.dp // The space above a row's cards.
private val HeadingHeight = 20.dp

/** Android would scroll on every focus change, also sideways, and shift the list by a few pixels. RowCentering does it. */
@OptIn(ExperimentalFoundationApi::class)
private object Still : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float) = 0f
}

/**
 * Centers the focused row on the screen, once, when the focus enters it. Moving sideways never scrolls. The first
 * row returns to the opening position instead, and the list stops at its end. [top] is where the list opens.
 */
private class RowCentering(private val state: LazyListState, private val scope: CoroutineScope, private val density: Density, private val top: Dp = FirstRow) {
    private var current: String? = null

    fun row(key: String, index: Int, headed: Boolean) = Modifier.onFocusChanged {
        if (!it.hasFocus || key == current) return@onFocusChanged
        current = key
        scope.launch {
            val row = state.layoutInfo.visibleItemsInfo.firstOrNull { item -> item.key == key }
                ?: return@launch state.animateScrollToItem(index)
            // Offsets count from the top of the list; FirstRow is the middle of the screen.
            val middle = with(density) { ((CardTop + CardHeight / 2 + if (headed) HeadingHeight else 0.dp) + top - FirstRow).toPx() }
            state.animateScrollBy(if (index == 0) row.offset.toFloat() else row.offset + middle)
        }
    }
}

/** The text box cuts its shadow at the edges, so the box starts 8dp earlier and the text is indented by the same. */
@Composable
private fun Heading(text: String, modifier: Modifier = Modifier.padding(start = Start - 8.dp)) = Text(
    text, modifier.fillMaxWidth(), color = Color.White, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold,
    style = OnPhoto.copy(textIndent = TextIndent(with(LocalDensity.current) { 8.dp.toSp() })),
)

@Composable
private fun AppRow(a: MainActivity, title: String, prefix: String, apps: List<App>, modifier: Modifier = Modifier) =
    Column(modifier.padding(bottom = 10.dp)) {
        Heading(title)
        val state = rememberLazyListState()
        LaunchedEffect(apps.first().packageName) { state.scrollToItem(0) }
        // In Search, hiding or restoring an app moves its card. It has to be on screen to keep the focus.
        if (prefix == "find") LaunchedEffect(apps.map { it.packageName }) {
            val at = apps.indexOfFirst { a.focus.isOn("$prefix:${it.packageName}") }
            if (at >= 0) state.scrollToItem(at)
        }
        TopOnEntry(a, state)
        LazyRow(state = state, contentPadding = RowPadding, horizontalArrangement = Arrangement.spacedBy(Gap)) {
            itemsIndexed(apps, key = { _, app -> app.packageName }) { i, app ->
                Card(a, prefix, app, Modifier.stopRight(i == apps.lastIndex))
            }
        }
    }

@Composable
private fun Card(a: MainActivity, prefix: String, app: App, modifier: Modifier) = AppCard(
    a.focus, "$prefix:${app.packageName}", app, a.menuFor == null, modifier, onLongClick = { a.menuFor = app },
    note = if (a.model.isHidden(app)) stringResource(R.string.hidden) else null,
) { a.launchApp(app) }

/** Right stops at the end of a row instead of jumping to a longer one. */
private fun Modifier.stopRight(stop: Boolean) = if (stop) focusProperties { right = FocusRequester.Cancel } else this

// Search

@Composable
private fun Search(a: MainActivity) {
    val query = a.field.text.toString().trim()
    val apps = remember(query, a.model.installed, a.model.hiddenApps) { Favorites.search(query, a.model.installed, a.model::isHidden) }
    val rows = (settingsRows(a) + inputRows(a) + networkRows(a)).let { all -> if (query.isEmpty()) emptyList() else all.filter { Favorites.matches(query, it.title) } }
    Column(Modifier.fillMaxSize().padding(top = 32.dp)) {
        SearchField(a)
        if (query.isEmpty()) return@Column
        val state = rememberLazyListState()
        TopOnEntry(a, state)
        LazyColumn(Modifier.fillMaxSize(), state, contentPadding = PaddingValues(top = 22.dp, bottom = 40.dp)) {
            if (apps.isNotEmpty()) item("apps") { AppRow(a, stringResource(R.string.installed_apps), "find", apps) }
            if (rows.isNotEmpty()) {
                item("rowsTitle") { Heading(stringResource(R.string.settings), Modifier.padding(start = Start - 8.dp, bottom = 4.dp)) }
                itemsIndexed(rows, key = { _, row -> row.title }) { i, row -> ListRow(a, "row:$i", row) }
            }
            item("store") {
                Heading(stringResource(R.string.store), Modifier.padding(start = Start - 8.dp, top = if (rows.isEmpty()) 0.dp else 12.dp, bottom = 4.dp))
                ListRow(a, "store", Item(R.drawable.ic_search, stringResource(R.string.search_store, query)) { a.open(Links.storeSearch(query)) })
            }
        }
    }
}

/**
 * Entering Search opens the TV's keyboard, see [MainActivity.enterSection]. Coming back to the field later does not; OK
 * does. So the outer box takes the D-pad focus and the text inside only gets it while typing. The keyboard is asked to hide its microphone key.
 */
@Composable
private fun SearchField(a: MainActivity) {
    val keyboard = LocalSoftwareKeyboardController.current
    val manager = LocalFocusManager.current
    val text = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    val wasTyping = remember { booleanArrayOf(false) }
    LaunchedEffect(a.typing) { if (a.typing) text.requestFocus() }
    Row(
        Modifier.padding(start = Start).width(520.dp).height(48.dp)
            .background(Color.White.copy(alpha = if (focused) 0.22f else 0.08f), RoundedCornerShape(24.dp))
            .focusRequester(a.focus.requester("field"))
            .onFocusChanged { focused = it.hasFocus; if (it.isFocused) a.focus.focused("field") }
            .onPreviewKeyEvent { event ->
                val released = event.type == KeyEventType.KeyUp
                when (event.key) {
                    Key.DirectionCenter -> if (released) { if (a.typing) keyboard?.show() else a.typing = true }
                    Key.DirectionDown -> if (!released) manager.moveFocus(FocusDirection.Down)
                    // The keyboard takes the Back that closes it. The next one would only move the focus out of the text.
                    Key.DirectionLeft, Key.Back -> if (!released) manager.moveFocus(FocusDirection.Left)
                    Key.DirectionUp, Key.DirectionRight -> Unit
                    else -> return@onPreviewKeyEvent false
                }
                true
            }
            .focusable(a.menuFor == null).padding(horizontal = 18.dp),
        Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_search), null, Modifier.size(20.dp), tint = Color.White)
        Box(Modifier.weight(1f), Alignment.CenterStart) {
            if (a.field.text.isEmpty()) Text(stringResource(R.string.search_hint), color = Color.White.copy(alpha = 0.6f), fontSize = 20.sp)
            BasicTextField(
                a.field,
                Modifier.fillMaxWidth().focusProperties { canFocus = a.typing }.focusRequester(text)
                    .onFocusChanged { if (it.isFocused) wasTyping[0] = true else if (wasTyping[0]) { wasTyping[0] = false; a.typing = false } },
                lineLimits = TextFieldLineLimits.SingleLine,
                textStyle = TextStyle(Color.White, 20.sp), cursorBrush = SolidColor(Color.White),
                keyboardOptions = KeyboardOptions(
                    imeAction = ImeAction.Search,
                    platformImeOptions = PlatformImeOptions("com.google.android.inputmethod.latin.noMicrophoneKey"),
                ),
                onKeyboardAction = { keyboard?.hide() },
            )
        }
    }
}

// Settings, inputs, network

private class Item(val icon: Int, val title: String, val detail: String? = null, val onClick: () -> Unit)

@Composable
private fun ListRow(a: MainActivity, key: String, item: Item) = GlassItem(
    a.focus, key, item.title, a.menuFor == null, Modifier.padding(start = Start - 16.dp).width(500.dp),
    icon = item.icon, detail = item.detail, height = 46, onClick = item.onClick,
)

@Composable
private fun Rows(a: MainActivity, title: Int, rows: List<Item>) {
    val state = rememberLazyListState()
    TopOnEntry(a, state)
    LazyColumn(
        Modifier.fillMaxSize(), state, contentPadding = PaddingValues(top = 40.dp, bottom = 40.dp), verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item { Title(stringResource(title)) }
        itemsIndexed(rows) { i, row -> ListRow(a, "row:$i", row) }
    }
}

@Composable
private fun Title(text: String) =
    Text(text, Modifier.padding(start = Start, bottom = 18.dp), color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Light)

/** Square cards on the same columns as the apps. An input without a device is dimmed, but opens like the others. */
@Composable
private fun Inputs(a: MainActivity) = Column(Modifier.fillMaxSize().padding(top = 40.dp)) {
    Title(stringResource(R.string.inputs))
    val cards = a.model.inputs.map { input ->
        val port = stringResource(R.string.hdmi, input.number)
        val status = stringResource(status(input))
        InputCard(R.drawable.ic_hdmi_large, input.name ?: port, if (input.name == null) status else "$port · $status", input.connected) { a.open(Links.input(input.id)) }
    } + InputCard(R.drawable.ic_source_large, stringResource(R.string.more_inputs), null, null) { a.open(Links.moreInputs) }
    cards.chunked(COLUMNS).forEachIndexed { r, row ->
        Row(Modifier.padding(RowPadding), Arrangement.spacedBy(Gap)) {
            row.forEachIndexed { i, card ->
                SquareCard(a.focus, "row:${r * COLUMNS + i}", card, a.menuFor == null, Modifier.stopRight(i == row.lastIndex))
            }
        }
    }
}

private fun status(input: Input) = when (input.connected) {
    true -> R.string.connected
    false -> R.string.not_connected
    null -> R.string.status_unknown
}

/** The position of "Hidden apps" in the list below; Back returns the focus there. */
const val HIDDEN_ROW = 3

@Composable
private fun settingsRows(a: MainActivity) = listOf(
    Item(R.drawable.ic_picture, stringResource(R.string.picture)) { a.open(Links.picture) },
    Item(R.drawable.ic_sound, stringResource(R.string.sound)) { a.open(Links.sound) },
    Item(R.drawable.ic_apps, stringResource(R.string.manage_apps), "${a.model.installed.size}") { a.open(Links.manageApps) },
    Item(R.drawable.ic_hidden, stringResource(R.string.hidden_apps), "${a.model.hiddenApps.size}") { a.openHidden() },
    Item(R.drawable.ic_accessibility, stringResource(R.string.accessibility)) { a.open(Links.accessibility) },
    Item(R.drawable.ic_tune, stringResource(R.string.all_settings)) { a.open(Links.allSettings) },
    Item(R.drawable.ic_input, stringResource(R.string.google_tv)) { a.openGoogleTv() },
)

/** Takes the focus when no app is hidden, so Back and Left work as everywhere. */
const val NO_HIDDEN = "hid:none"
private val HiddenTop = 40.dp

/** Opened from Settings: the grid of All apps. OK opens a menu to restore the app. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HiddenApps(a: MainActivity) {
    val apps = a.model.hiddenApps
    if (apps.isEmpty()) return NoHiddenApps(a)
    val state = rememberLazyListState()
    TopOnEntry(a, state)
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val rows = remember(state, scope, density) { RowCentering(state, scope, density, HiddenTop) }
    CompositionLocalProvider(LocalBringIntoViewSpec provides Still) {
        LazyColumn(Modifier.fillMaxSize(), state, contentPadding = PaddingValues(top = HiddenTop, bottom = 28.dp)) {
            appGrid("hid", apps, rows, 0, { HiddenTitle(stringResource(R.string.hidden_hint)) }) { app, last ->
                AppCard(a.focus, "hid:${app.packageName}", app, a.menuFor == null, Modifier.stopRight(last), onLongClick = { a.menuFor = app }) { a.menuFor = app }
            }
        }
    }
}

@Composable
private fun HiddenTitle(hint: String) = Column(Modifier.padding(start = Start, bottom = 10.dp)) {
    Text(stringResource(R.string.hidden_apps), color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Light)
    Text(hint, Modifier.padding(top = 4.dp), color = Color.White.copy(alpha = 0.72f), fontSize = 13.sp)
}

@Composable
private fun NoHiddenApps(a: MainActivity) = Box(
    Modifier.fillMaxSize().focusRequester(a.focus.requester(NO_HIDDEN))
        .onFocusChanged { if (it.isFocused) a.focus.focused(NO_HIDDEN) }.focusable(a.menuFor == null),
) {
    Box(Modifier.padding(top = HiddenTop)) { HiddenTitle("") }
    Column(Modifier.align(Alignment.Center), Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally) {
        Icon(painterResource(R.drawable.ic_hidden), null, Modifier.size(40.dp).padding(bottom = 4.dp), tint = Color.White.copy(alpha = 0.72f))
        Text(stringResource(R.string.hidden_none), color = Color.White, fontSize = 18.sp)
        Text(stringResource(R.string.hidden_none_hint), color = Color.White.copy(alpha = 0.72f), fontSize = 13.sp)
    }
}

@Composable
private fun inputRows(a: MainActivity) = a.model.inputs.map { input ->
    // This TV reports empty ports as "standby", so only a live signal counts as connected.
    Item(R.drawable.ic_hdmi, stringResource(R.string.hdmi, input.number) + (input.name?.let { " · $it" } ?: ""), stringResource(status(input))) { a.open(Links.input(input.id)) }
} + Item(R.drawable.ic_more, stringResource(R.string.more_inputs)) { a.open(Links.moreInputs) }

@Composable
private fun networkRows(a: MainActivity) = listOf(
    Item(
        R.drawable.ic_wifi, stringResource(R.string.wifi_settings),
        stringResource(
            when (a.model.link) {
                Link.WIFI -> R.string.connected
                Link.ETHERNET -> R.string.ethernet
                Link.NO_INTERNET -> R.string.no_internet
                Link.OFFLINE -> R.string.offline
            },
        ),
    ) { a.open(Links.wifi) },
    Item(R.drawable.ic_bluetooth, stringResource(R.string.bluetooth)) { a.open(Links.bluetooth) },
)

// App menu, opened by holding OK, or with OK in Hidden apps. For a hidden app it only offers to restore it

@Composable
private fun AppMenu(a: MainActivity, app: App) {
    val focus = a.menuFocus
    val favorites = a.model.favorites
    val shown = a.model.homeApps.map { it.packageName }
    val onHome = app.packageName in shown
    val fixed = app.packageName == Links.STORE // Never hidden, moved or uninstalled.
    fun move(by: Int) = a.model.save(Favorites.move(favorites, app.packageName, by, shown))
    fun close(action: () -> Unit) { a.menuFor = null; action() }
    val hidden = a.model.isHidden(app)
    LaunchedEffect(app, focus.strays) { focus.restore(if (hidden) "menu:restore" else "menu:open") }
    Box(Modifier.fillMaxSize().padding(20.dp), Alignment.CenterEnd) {
        Column(
            Modifier.width(280.dp).glass(RoundedCornerShape(28.dp), { 0.6f })
                .focusProperties { onExit = { if (requestedFocusDirection != FocusDirection.Exit) cancelFocusChange() } }
                .focusGroup().padding(14.dp),
            Arrangement.spacedBy(6.dp),
        ) {
            Heading(app.label, Modifier.padding(start = 8.dp, top = 6.dp, bottom = 4.dp))
            val item: @Composable (String, Int, () -> Unit) -> Unit = { key, title, onClick ->
                key(key) { GlassItem(focus, "menu:$key", stringResource(title), modifier = Modifier.fillMaxWidth(), onClick = onClick) }
            }
            if (hidden) {
                item("restore", R.string.restore) { close { a.unhide(app) } }
                item("cancel", R.string.cancel) { close {} }
                return@Column
            }
            item("open", R.string.open) { close { a.launchApp(app) } }
            item("favorite", if (onHome) R.string.remove_home else R.string.add_home) { close { a.toggleFavorite(app) } }
            if (onHome && !fixed && shown.first() != app.packageName) item("left", R.string.move_left) { move(-1) }
            if (onHome && !fixed && shown.last() != app.packageName) item("right", R.string.move_right) { move(1) }
            item("info", R.string.app_info) { close { a.open(Links.appInfo(app.packageName)) } }
            if (!fixed) item("hide", R.string.hide) { close { a.hide(app) } }
            if (app.removable) item("uninstall", R.string.uninstall) { close { a.open(Links.uninstall(app.packageName)) } }
            item("cancel", R.string.cancel) { close {} }
        }
    }
}
