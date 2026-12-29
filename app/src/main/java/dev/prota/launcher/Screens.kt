package dev.prota.launcher

import android.media.tv.TvInputManager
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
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
                Sidebar(a, { 0.5f + dim.value * 0.35f }) { focus.enterContent(first) }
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
                            Section.INPUTS -> Rows(a, R.string.inputs, inputRows(a))
                            Section.NETWORK -> Rows(a, R.string.network, networkRows(a))
                        }
                    }
                }
            }
            a.menuFor?.let { AppMenu(a, it) }
        }
    }
}

private fun sideKey(section: Section) = "side:$section"

/** Where the focus goes when a section is entered for the first time. */
internal fun firstKey(a: MainActivity) = when (a.section) {
    Section.SEARCH -> "field"
    Section.APPS -> a.model.homeApps.firstOrNull()?.let { "fav:${it.packageName}" }
        ?: a.model.recentApps.firstOrNull()?.let { "rec:${it.packageName}" }
        ?: a.model.apps.firstOrNull()?.let { "all:${it.packageName}" } ?: sideKey(Section.APPS)
    Section.SETTINGS -> if (a.showHidden) "hid:${a.model.hiddenApps.firstOrNull()?.packageName}" else "row:0"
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
            a.focus.enterContent(firstKey(a))
            if (section == Section.SEARCH) a.typing = true
        }
    }
}

@Composable
private fun Clock(now: Long, modifier: Modifier) {
    val context = LocalContext.current
    val date = Date(now)
    Column(modifier) {
        Text(
            DateFormat.format(if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm", date).toString(),
            color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Light, letterSpacing = (-0.5).sp, lineHeight = 36.sp,
        )
        val day = DateFormat.format(DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEMMMd"), date).toString()
        Text(day.replaceFirstChar(Char::uppercase), color = Color.White.copy(alpha = 0.72f), fontSize = 12.sp)
    }
}

// Apps

/** Opens with the first row in the lower half, then scrolls over the full height with the focused card in the middle. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Apps(a: MainActivity, state: LazyListState) {
    val sections = listOf(Triple("fav", R.string.favorites, a.model.homeApps), Triple("rec", R.string.recents, a.model.recentApps))
        .filter { it.third.isNotEmpty() }
    val grid = a.model.apps.chunked(COLUMNS)
    val sideways = LocalBringIntoViewSpec.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val rows = remember(state, scope, density) { RowCentering(state, scope, density) }
    // The first card must exist again before it can take the focus.
    LaunchedEffect(a.homePresses) { state.scrollToItem(0) }

    CompositionLocalProvider(LocalBringIntoViewSpec provides Still) {
        LazyColumn(Modifier.fillMaxSize(), state, contentPadding = PaddingValues(top = FirstRow, bottom = 28.dp)) {
            sections.forEachIndexed { index, (prefix, title, apps) ->
                item(prefix) {
                    CompositionLocalProvider(LocalBringIntoViewSpec provides sideways) {
                        AppRow(a, stringResource(title), prefix, apps, rows.row(prefix, index, headed = true))
                    }
                }
            }
            itemsIndexed(grid, key = { _, row -> "all:" + row.first().packageName }) { r, row ->
                if (r == 0) Heading(stringResource(R.string.all_apps))
                Row(
                    rows.row("all:" + row.first().packageName, sections.size + r, headed = r == 0).padding(RowPadding),
                    Arrangement.spacedBy(Gap),
                ) {
                    row.forEachIndexed { i, app ->
                        key(app.packageName) {
                            Card(a, "all", app, Modifier.stopRight(r == grid.lastIndex && i == row.lastIndex))
                        }
                    }
                }
            }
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
 * row returns to the opening position instead, and the list stops at its end.
 */
private class RowCentering(private val state: LazyListState, private val scope: CoroutineScope, private val density: Density) {
    private var current: String? = null

    fun row(key: String, index: Int, headed: Boolean) = Modifier.onFocusChanged {
        if (!it.hasFocus || key == current) return@onFocusChanged
        current = key
        scope.launch {
            val row = state.layoutInfo.visibleItemsInfo.firstOrNull { item -> item.key == key }
                ?: return@launch state.animateScrollToItem(index)
            // Offsets count from FirstRow, the middle of the screen.
            val middle = with(density) { (CardTop + CardHeight / 2 + if (headed) HeadingHeight else 0.dp).toPx() }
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
        LazyRow(state = state, contentPadding = RowPadding, horizontalArrangement = Arrangement.spacedBy(Gap)) {
            itemsIndexed(apps, key = { _, app -> app.packageName }) { i, app ->
                Card(a, prefix, app, Modifier.stopRight(i == apps.lastIndex))
            }
        }
    }

@Composable
private fun Card(a: MainActivity, prefix: String, app: App, modifier: Modifier) = AppCard(
    a.focus, "$prefix:${app.packageName}", app, a.menuFor == null, modifier, onLongClick = { a.menuFor = app },
) { a.launchApp(app) }

/** Right stops at the end of a row instead of jumping to a longer one. */
private fun Modifier.stopRight(stop: Boolean) = if (stop) focusProperties { right = FocusRequester.Cancel } else this

// Search

@Composable
private fun Search(a: MainActivity) {
    val query = a.field.text.toString().trim()
    val apps = remember(query, a.model.apps) { Favorites.search(query, a.model.apps) }
    val rows = (settingsRows(a) + inputRows(a) + networkRows(a)).let { all -> if (query.isEmpty()) emptyList() else all.filter { Favorites.matches(query, it.title) } }
    Column(Modifier.fillMaxSize().padding(top = 32.dp)) {
        SearchField(a)
        if (query.isEmpty()) return@Column
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 22.dp, bottom = 40.dp)) {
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
 * Selecting the field does not open the TV's keyboard; OK does. So the outer box takes the D-pad focus and the text
 * inside only gets it while typing. The keyboard is asked to hide its microphone key.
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
                    Key.DirectionLeft -> if (!released) manager.moveFocus(FocusDirection.Left)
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
private fun Rows(a: MainActivity, title: Int, rows: List<Item>) = LazyColumn(
    Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 40.dp, bottom = 40.dp), verticalArrangement = Arrangement.spacedBy(4.dp),
) {
    item {
        Text(stringResource(title), Modifier.padding(start = Start, bottom = 18.dp), color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Light)
    }
    itemsIndexed(rows) { i, row -> ListRow(a, "row:$i", row) }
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

/** Opened from Settings. OK shows an app again. */
@Composable
private fun HiddenApps(a: MainActivity) = LazyColumn(
    Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 40.dp, bottom = 40.dp), verticalArrangement = Arrangement.spacedBy(4.dp),
) {
    item { Text(stringResource(R.string.hidden_apps), Modifier.padding(start = Start, bottom = 18.dp), color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Light) }
    items(a.model.hiddenApps, key = { it.packageName }) { app ->
        ListRow(a, "hid:${app.packageName}", Item(R.drawable.ic_hidden, app.label, stringResource(R.string.unhide)) { a.unhide(app) })
    }
}

@Composable
private fun inputRows(a: MainActivity) = a.model.inputs.map { input ->
    // This TV reports empty ports as "standby", so only a live signal counts as connected.
    val state = if (input.state == TvInputManager.INPUT_STATE_CONNECTED) R.string.connected else R.string.not_connected
    Item(R.drawable.ic_hdmi, "HDMI ${input.number}" + (input.name?.let { " · $it" } ?: ""), stringResource(state)) { a.open(Links.input(input.id)) }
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

// App menu, opened by holding OK

@Composable
private fun AppMenu(a: MainActivity, app: App) {
    val focus = a.menuFocus
    val favorites = a.model.favorites
    val shown = a.model.homeApps.map { it.packageName }
    val onHome = app.packageName in shown
    val fixed = app.packageName == Links.STORE // Never hidden, moved or uninstalled.
    fun move(by: Int) = a.model.save(Favorites.move(favorites, app.packageName, by, shown))
    fun close(action: () -> Unit) { a.menuFor = null; action() }
    LaunchedEffect(app, focus.strays) { focus.restore("menu:open") }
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
