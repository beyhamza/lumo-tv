package tv.lumo.android.feature.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import tv.lumo.android.core.common.locale.InterfaceLanguage
import tv.lumo.android.core.common.playback.SubtitleSize
import tv.lumo.android.core.designsystem.component.LumoTvConfirmDialog
import tv.lumo.android.core.designsystem.component.LumoTvGridContentEnd
import tv.lumo.android.core.designsystem.component.LumoTvGridContentStart
import tv.lumo.android.core.designsystem.theme.LumoColors
import tv.lumo.android.core.designsystem.theme.LumoTvShapes
import tv.lumo.android.core.designsystem.theme.LumoTvSpacing
import tv.lumo.android.core.designsystem.tv.lumoTvFocus
import tv.lumo.android.core.designsystem.tv.tvOverscanEdges
import tv.lumo.android.network.generated.model.SourceStatus

/** What the television's Settings can do, for the screen to stay free of its view model. */
@Immutable
internal class SettingsTvActions(
    val onOpenSources: () -> Unit = {},
    val onRetryDevices: () -> Unit = {},
    val onSignOut: () -> Unit = {},
    val onDeleteAccount: () -> Unit = {},
    val onAudioLanguage: (String) -> Unit = {},
    val onSubtitlesEnabled: (Boolean) -> Unit = {},
    val onSubtitleLanguage: (String) -> Unit = {},
    val onSubtitleSize: (SubtitleSize) -> Unit = {},
    val onAutoplayNext: (Boolean) -> Unit = {},
    val onLivePreview: (Boolean) -> Unit = {},
)

/**
 * `TV5 — Réglages`, as the prototype draws it (S21-03, `tv/settings.js`): the five
 * sections of US-025 on the left, the open one's content on the right.
 *
 * <h2>What a section holds is not this file's</h2>
 *
 * `SettingsTvSections.kt` draws the contents, `SettingsTvRows.kt` the rows they
 * are made of, `SettingsTvPanels.kt` what a row opens: a list of choices on the
 * right, or a code to scan. Playback edits the player's own store directly,
 * without the mobile data switch: a television is never gated (S13-05).
 *
 * <h2>Devices and sources are decided elsewhere</h2>
 *
 * Disconnecting another device, adding or editing a source: on the phone or on
 * lumo-tv.com (docs/design/0.2.0/settings.md, US-024). A remote is the wrong
 * instrument for either. `OK` on such a row says where, with a code that leads there.
 *
 * <h2>Focus</h2>
 *
 * The map of this screen is in `docs/design/tv-focus-map.md`. Arrival lands on
 * the open section's entry — Account and devices the first time, the section left
 * open otherwise. A section opens by being focused. `RIGHT` enters its content on
 * the first row; `LEFT` and `BACK` from anywhere inside return to **its** entry,
 * not to the entry that happens to be level with the row, which would open
 * another section. What a row opens gives the focus back to that row.
 */
@Composable
fun SettingsTvScreen(
    onOpenSources: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) { viewModel.reloadSources() }

    SettingsTvContent(
        state = state,
        actions = remember(viewModel, onOpenSources) {
            SettingsTvActions(
                onOpenSources = onOpenSources,
                onRetryDevices = viewModel::reloadDevices,
                onSignOut = viewModel::askSignOut,
                onDeleteAccount = viewModel::askDeleteAccount,
                onAudioLanguage = viewModel::setAudioLanguage,
                onSubtitlesEnabled = viewModel::setSubtitlesEnabled,
                onSubtitleLanguage = viewModel::setSubtitleLanguage,
                onSubtitleSize = viewModel::setSubtitleSize,
                onAutoplayNext = viewModel::setAutoplayNext,
                onLivePreview = viewModel::setLivePreviewEnabled,
            )
        },
        modifier = modifier,
    )

    // A dialog window: the focus cannot leak to the panel underneath, Cancel
    // takes it on arrival, and `BACK` cancels. The revoke question never opens
    // here — nothing on this surface asks it.
    if (state.confirmation == SettingsConfirmation.SignOut) {
        LumoTvConfirmDialog(
            title = stringResource(R.string.feature_settings_tv_sign_out_title),
            message = stringResource(R.string.feature_settings_tv_sign_out_body),
            confirmLabel = stringResource(R.string.feature_settings_tv_account_sign_out),
            cancelLabel = stringResource(R.string.feature_settings_cancel),
            onConfirm = viewModel::confirmSignOut,
            onCancel = viewModel::dismissConfirmation,
            busy = state.signingOut,
        )
    }
    (state.confirmation as? SettingsConfirmation.DeleteAccount)?.let { asked ->
        TvDeleteAccountDialog(
            asked = asked,
            onConfirm = viewModel::confirmDeleteAccount,
            onCancel = viewModel::dismissConfirmation,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SettingsTvContent(
    state: SettingsUiState,
    actions: SettingsTvActions,
    modifier: Modifier = Modifier,
) {
    var sectionKey by rememberSaveable { mutableStateOf(SettingsSections.DEFAULT.key) }
    val section = SettingsSections.fromKey(sectionKey) ?: SettingsSections.DEFAULT
    var chooserName by rememberSaveable { mutableStateOf<String?>(null) }
    val chooser = SettingsChooser.entries.firstOrNull { it.name == chooserName }
    var page by rememberSaveable { mutableStateOf<String?>(null) }

    val menu = remember { SettingsSection.entries.associateWith { FocusRequester() } }
    val choosers = remember { SettingsChooser.entries.associateWith { FocusRequester() } }
    val firstRow = remember { FocusRequester() }
    var panelFocused by remember { mutableStateOf(false) }
    var returnTo by remember { mutableStateOf<SettingsChooser?>(null) }
    val context = LocalContext.current
    val links = SettingsTvLinks(state.activationUrl, currentInterfaceLanguage())
    // A section of nothing but text has no first row to send `RIGHT` to.
    val hasRows = when (section) {
        SettingsSection.Account -> state.signedIn || state.devices == DevicesState.Unavailable
        SettingsSection.About -> links.urlOf(SettingsPage.Guides) != null
        else -> true
    }

    LaunchedEffect(Unit) { runCatching { menu.getValue(section).requestFocus() } }

    // A closed list gives the focus back to its row. Asked again until it holds: the
    // item that had the focus leaves with the list, and a single request ended on the
    // section's entry (seen on the emulator).
    LaunchedEffect(returnTo) {
        val row = choosers[returnTo ?: return@LaunchedEffect] ?: return@LaunchedEffect
        var held = 0
        repeat(FOCUS_TRIES) {
            withFrameNanos { }
            held = if (panelFocused) held + 1 else 0
            if (held == 0) runCatching { row.requestFocus() }
            if (held >= 2) {
                returnTo = null
                return@LaunchedEffect
            }
        }
        returnTo = null
    }

    // Through the back dispatcher rather than a key listener: with predictive back
    // (target SDK 36) the system hands BACK to the dispatcher, and a key listener
    // never sees it.
    BackHandler(enabled = panelFocused && chooser == null) {
        runCatching { menu.getValue(section).requestFocus() }
    }

    Box(modifier = modifier.fillMaxSize().background(LumoColors.Ink)) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .tvOverscanEdges(top = true)
                .padding(start = LumoTvGridContentStart)
                .width(MENU_WIDTH),
        ) {
            Text(
                text = stringResource(R.string.feature_settings_title),
                style = TITLE_STYLE,
                maxLines = 1,
                color = LumoColors.OnDark,
                modifier = Modifier.padding(bottom = TITLE_GAP),
            )
            Column(
                modifier = Modifier
                    // Nothing above the first entry or under the last one: without
                    // this, the search for a neighbour went on into the content.
                    .focusProperties { onExit = { if (requestedFocusDirection.isVertical()) cancelFocusChange() } }
                    .focusGroup(),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                SettingsSection.entries.forEach { entry ->
                    SectionEntry(
                        icon = entry.icon(),
                        label = stringResource(entry.titleRes),
                        selected = section == entry,
                        alert = entry == SettingsSection.Sources &&
                            state.sources.any { it.status == SourceStatus.ERROR },
                        // Not while a closed list hands the focus back: passing here on
                        // its way to the row, it must not open another section.
                        onFocused = { if (chooserName == null && returnTo == null) sectionKey = entry.key },
                        modifier = Modifier
                            .focusRequester(menu.getValue(entry))
                            // The first row, not the one level with the entry.
                            .focusProperties { if (hasRows && entry == section) right = firstRow },
                    )
                }
            }
        }

        val density = LocalDensity.current
        val spec = remember(density) {
            with(density) { ContextAroundSpec(SCROLL_ABOVE.toPx(), SCROLL_BELOW.toPx()) }
        }
        CompositionLocalProvider(
            LocalBringIntoViewSpec provides spec,
            LocalSectionFocus provides menu.getValue(section),
        ) {
            key(section) {
                val scroll = rememberScrollState()
                // The head of a section is text, out of the remote's reach: leaving
                // the content shows it again.
                LaunchedEffect(panelFocused, chooser, returnTo) {
                    if (!panelFocused && chooser == null && returnTo == null) scroll.animateScrollTo(0)
                }
                Column(
                    modifier = Modifier
                        .padding(start = CONTENT_START - ROW_SCALE_ROOM)
                        .fillMaxSize()
                        .padding(top = CONTENT_TOP - ROW_SCALE_ROOM)
                        .onFocusChanged { panelFocused = it.hasFocus }
                        .focusProperties { onExit = { if (requestedFocusDirection.isVertical()) cancelFocusChange() } }
                        .focusGroup()
                        .verticalScroll(scroll)
                        .padding(
                            start = ROW_SCALE_ROOM,
                            top = ROW_SCALE_ROOM,
                            end = LumoTvGridContentEnd,
                            bottom = CONTENT_BOTTOM,
                        ),
                ) {
                    val openPage: (SettingsPage) -> Unit = { page = it.name }
                    when (section) {
                        SettingsSection.Account ->
                            AccountSectionTv(state, actions, links, firstRow, panelFocused, openPage)
                        SettingsSection.Sources -> SourcesSectionTv(state, actions, links, firstRow, openPage)
                        SettingsSection.Playback ->
                            PlaybackSectionTv(state, actions, firstRow, choosers) { chooserName = it.name }
                        SettingsSection.Application ->
                            ApplicationSectionTv(state, firstRow, choosers) { chooserName = it.name }
                        SettingsSection.About -> HelpSectionTv(links, firstRow, openPage)
                    }
                }
            }
        }

        chooser?.let { which ->
            val close: () -> Unit = {
                chooserName = null
                returnTo = which
                runCatching { choosers.getValue(which).requestFocus() }
            }
            BackHandler(onBack = close)
            SettingsChooserPanel(
                chooser = which,
                playback = state.playback,
                onAudioLanguage = { actions.onAudioLanguage(it); close() },
                onSubtitleLanguage = { actions.onSubtitleLanguage(it); close() },
                onSubtitleSize = { actions.onSubtitleSize(it); close() },
                onInterfaceLanguage = { language ->
                    close()
                    // Recreates the activity, which comes back on this section.
                    context.findActivity()?.let { InterfaceLanguage.choose(it, language) }
                },
            )
        }

        SettingsPage.entries.firstOrNull { it.name == page }?.let { shown ->
            links.urlOf(shown)?.let { url -> SettingsPageDialog(page = shown, url = url, onClose = { page = null }) }
        }
    }
}

private fun FocusDirection.isVertical(): Boolean = this == FocusDirection.Up || this == FocusDirection.Down

/**
 * Keeps [above] and [below] pixels in view around the focused row: the text before
 * and after a row takes no focus, and would otherwise stay out of reach — under
 * the edge, or under the key hints.
 */
@OptIn(ExperimentalFoundationApi::class)
private class ContextAroundSpec(private val above: Float, private val below: Float) : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = when {
        offset < above -> offset - above
        offset + size > containerSize - below -> offset + size - (containerSize - below)
        else -> 0f
    }
}

/**
 * The account deletion, for a remote control (S16B-02).
 *
 * The shared dialog's rules hold — Cancel takes the focus on arrival, `BACK`
 * cancels — with the password field above the buttons: `UP` from Cancel
 * reaches it, `OK` on it opens the platform's keyboard, `DOWN` leaves it for
 * the buttons (a `BasicTextField` keeps the D-pad for its cursor otherwise).
 * The password stays in this dialog's memory, never in the view model's state.
 */
@Composable
private fun TvDeleteAccountDialog(
    asked: SettingsConfirmation.DeleteAccount,
    onConfirm: (String) -> Unit,
    onCancel: () -> Unit,
) {
    var password by remember { mutableStateOf("") }
    var focused by remember { mutableStateOf(false) }
    val label = stringResource(R.string.feature_settings_delete_password)

    LumoTvConfirmDialog(
        title = stringResource(R.string.feature_settings_delete_title),
        message = stringResource(R.string.feature_settings_delete_body),
        confirmLabel = stringResource(R.string.feature_settings_delete_confirm),
        cancelLabel = stringResource(R.string.feature_settings_cancel),
        onConfirm = { if (password.isNotEmpty()) onConfirm(password) },
        onCancel = onCancel,
        busy = asked.busy,
        failure = asked.failure?.let { stringResource(deleteAccountFailureOf(it)) },
    ) {
        // Read here, inside the dialog's window: the screen's own focus manager
        // knows nothing of the buttons below, and DOWN would go nowhere.
        val focusManager = LocalFocusManager.current
        Column(verticalArrangement = Arrangement.spacedBy(LumoTvSpacing.xs)) {
            Text(text = label, style = MaterialTheme.typography.labelLarge, color = LumoColors.OnDarkMuted)
            BasicTextField(
                value = password,
                onValueChange = { password = it },
                singleLine = true,
                enabled = !asked.busy,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = LumoColors.OnDark),
                cursorBrush = SolidColor(LumoColors.Accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focused = it.isFocused }
                    .onPreviewKeyEvent { event ->
                        if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionDown) {
                            focusManager.moveFocus(FocusDirection.Down)
                        } else {
                            false
                        }
                    }
                    .lumoTvFocus(focused)
                    .clip(LumoTvShapes.medium)
                    .background(if (focused) LumoColors.SurfaceRaised else LumoColors.Ink)
                    .padding(horizontal = LumoTvSpacing.md, vertical = LumoTvSpacing.sm),
            )
        }
    }
}

internal const val FOCUS_TRIES = 30

/** `.st-title`: 44 px. */
private val TITLE_STYLE = TextStyle(
    fontSize = 22.sp,
    lineHeight = 28.sp,
    fontWeight = FontWeight.SemiBold,
    letterSpacing = (-0.02).em,
)

/** `.st-cats`: 400 px wide, from 150 px down; the title starts at 54 px. */
private val MENU_WIDTH = 200.dp
private val TITLE_GAP = 20.dp

/** `.st-vp`: 460 px right of the content's edge, its first line at 150 px. */
private val CONTENT_START = LumoTvGridContentStart + 236.dp
private val CONTENT_TOP = 75.dp

/** Room for the focused row to grow inside the scrolling column, which clips. */
private val ROW_SCALE_ROOM = 6.dp

/** The key hints lie over the last lines of the screen. */
private val CONTENT_BOTTOM = 48.dp
private val SCROLL_ABOVE = 110.dp
private val SCROLL_BELOW = 110.dp
