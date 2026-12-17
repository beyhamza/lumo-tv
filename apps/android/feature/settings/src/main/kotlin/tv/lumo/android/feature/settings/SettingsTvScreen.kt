package tv.lumo.android.feature.settings

import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import tv.lumo.android.core.common.locale.InterfaceLanguage
import tv.lumo.android.core.designsystem.component.LumoAudioTrackChoice
import tv.lumo.android.core.designsystem.component.LumoOptionSection
import tv.lumo.android.core.designsystem.component.LumoTvButton
import tv.lumo.android.core.designsystem.component.LumoTvConfirmDialog
import tv.lumo.android.core.designsystem.component.LumoTvPlayerOptionsSheet
import tv.lumo.android.core.designsystem.theme.LumoColors
import tv.lumo.android.core.designsystem.theme.LumoFocus
import tv.lumo.android.core.designsystem.theme.LumoTvShapes
import tv.lumo.android.core.designsystem.theme.LumoTvSpacing
import tv.lumo.android.core.designsystem.tv.LumoTvFocusColors
import tv.lumo.android.core.designsystem.tv.lumoTvControlFocus
import tv.lumo.android.core.designsystem.tv.lumoTvFocus
import tv.lumo.android.core.designsystem.tv.lumoTvOnControl
import tv.lumo.android.core.designsystem.tv.tvOverscan
import tv.lumo.android.network.generated.model.Device
import tv.lumo.android.network.generated.model.Source
import tv.lumo.android.network.generated.model.SourceKind
import tv.lumo.android.network.generated.model.SourceStatus

/**
 * `TV5 — Réglages`: the five sections of US-025 down the left, and one panel on
 * the right for whichever is open (S13-04, S13-E10).
 *
 * <h2>Five entries, in the website's order</h2>
 *
 * Account and devices, My sources, Playback, Application, Help and information
 * ([SettingsSection]). Playback edits the player's own store directly — the
 * design keeps playback settings editable on a television — without the mobile
 * data switch, since a television is never gated (S13-05). Application switches
 * the interface language through the platform ([InterfaceLanguage]).
 *
 * <h2>Devices are read here and decided elsewhere</h2>
 *
 * The account panel names this television, lists the other installations with
 * their last activity, and says where one is disconnected: on the phone or on
 * lumo-tv.com, with the same account (docs/design/0.2.0/settings.md, S13-E10). A
 * remote is the wrong instrument for a decision that names a device, and a
 * list that cannot be acted on is text — no stop on any of its rows.
 *
 * <h2>Focus</h2>
 *
 * The map of this screen is in `docs/design/tv-focus-map.md`. Arrival lands on
 * the open section's menu entry — Account and devices the first time, and the
 * section left open otherwise: coming back from "My sources", or after the
 * activity was recreated in another language, the remote is where it was.
 * `DOWN` walks the menu, and opening an entry is a matter of focusing it.
 * `RIGHT` enters the panel where it has something to press, and `LEFT` returns
 * to the menu, then to the rail. `BACK` from inside a panel returns to its menu
 * entry; from the menu it is the shell's, and goes to Home. A language list
 * opens over the screen, on the stored choice; `BACK` closes it onto the row
 * that opened it.
 */
@Composable
fun SettingsTvScreen(
    onOpenSources: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var sectionKey by rememberSaveable { mutableStateOf(SettingsSections.DEFAULT.key) }
    val section = SettingsSections.fromKey(sectionKey) ?: SettingsSections.DEFAULT
    var chooser by rememberSaveable { mutableStateOf<String?>(null) }
    val menu = remember { SettingsSection.entries.associateWith { FocusRequester() } }
    val audioRow = remember { FocusRequester() }
    val subtitleRow = remember { FocusRequester() }

    var panelFocused by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { runCatching { menu.getValue(section).requestFocus() } }

    // `BACK` inside a panel goes back to the menu entry that opened it, not to
    // Home: the viewer went right, and the key that means "out" should undo
    // that step before undoing the screen. Through the back dispatcher rather
    // than a key listener: with predictive back (target SDK 36) the system
    // hands BACK to the dispatcher, and a key listener never sees it.
    BackHandler(enabled = panelFocused && chooser == null) {
        runCatching { menu.getValue(section).requestFocus() }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(LumoColors.Ink)
                .tvOverscan(),
            horizontalArrangement = Arrangement.spacedBy(LumoTvSpacing.xxl),
        ) {
            Column(
                // A third of the width for the menu, as the canvas: a fixed width is
                // right on one panel and wrong on every other.
                modifier = Modifier
                    .weight(MENU_SHARE)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(LumoTvSpacing.sm),
            ) {
                Text(
                    text = stringResource(R.string.feature_settings_title),
                    style = MaterialTheme.typography.displaySmall,
                    maxLines = 1,
                    color = LumoColors.OnDark,
                    modifier = Modifier.padding(bottom = LumoTvSpacing.md),
                )
                SettingsSection.entries.forEach { entry ->
                    MenuItem(
                        label = stringResource(entry.titleRes),
                        selected = section == entry,
                        onFocused = { sectionKey = entry.key },
                        modifier = Modifier.focusRequester(menu.getValue(entry)),
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = stringResource(R.string.feature_settings_tv_about_version, state.appVersion ?: "—"),
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace),
                    color = LumoColors.OnDarkMuted,
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f - MENU_SHARE)
                    .fillMaxHeight()
                    .onFocusChanged { panelFocused = it.hasFocus }
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(LumoTvSpacing.md),
            ) {
                when (section) {
                    SettingsSection.Account -> AccountPanel(
                        state = state,
                        onRetryDevices = viewModel::reloadDevices,
                        onSignOut = viewModel::askSignOut,
                        onDeleteAccount = viewModel::askDeleteAccount,
                    )
                    SettingsSection.Sources -> SourcesPanel(state, onOpenSources)
                    SettingsSection.Playback -> PlaybackPanel(
                        state = state,
                        viewModel = viewModel,
                        audioRow = audioRow,
                        subtitleRow = subtitleRow,
                        onChooseLanguage = { chooser = it },
                    )
                    SettingsSection.Application -> ApplicationPanel()
                    SettingsSection.About -> AboutPanel(state)
                }
            }
        }

        chooser?.let { which ->
            val audio = which == CHOOSE_AUDIO
            val close: () -> Unit = {
                chooser = null
                runCatching { (if (audio) audioRow else subtitleRow).requestFocus() }
            }
            BackHandler(onBack = close)
            LanguageSheet(
                title = stringResource(
                    if (audio) R.string.feature_settings_audio_language else R.string.feature_settings_subtitle_language,
                ),
                current = if (audio) state.playback.tracks.audioLanguage else state.playback.tracks.subtitleLanguage,
                onChoose = { code ->
                    if (audio) viewModel.setAudioLanguage(code) else viewModel.setSubtitleLanguage(code)
                    close()
                },
                onDismiss = close,
            )
        }
    }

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

private const val CHOOSE_AUDIO = "audio"
private const val CHOOSE_SUBTITLES = "subtitles"

@Composable
private fun MenuItem(
    label: String,
    selected: Boolean,
    onFocused: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }

    Text(
        text = label,
        // Five entries whose names run to "Help and information": a size that
        // fits them whole in a third of the width, on two lines at most.
        style = MaterialTheme.typography.titleMedium,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        color = when {
            focused -> LumoTvFocusColors.Content
            selected -> LumoColors.Accent
            else -> LumoColors.OnDarkMuted
        },
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .lumoTvControlFocus(
                focused,
                shape = LumoTvShapes.small,
                rest = if (selected) LumoColors.SurfaceRaised else LumoColors.Surface,
                scale = LumoFocus.RowScale,
            )
            .focusable()
            .padding(horizontal = LumoTvSpacing.md, vertical = LumoTvSpacing.sm + LumoTvSpacing.xs),
    )
}

// ---- Sources ---------------------------------------------------------------

@Composable
private fun SourcesPanel(
    state: SettingsUiState,
    onOpenSources: () -> Unit,
) {
    Text(
        text = stringResource(R.string.feature_settings_tv_sources_hint),
        style = MaterialTheme.typography.bodyLarge,
        color = LumoColors.OnDarkMuted,
    )

    when {
        state.sourceCount == null -> Unit
        state.sources.isEmpty() -> PanelRow(title = stringResource(R.string.feature_settings_tv_sources_none))
        else -> state.sources.forEach { source -> SourceRow(source) }
    }

    // "Source" left the rail with US-017 — six entries was already one `DOWN` too
    // many — so the screen needs another way in. This is one of the two; the other
    // is "My sources" in the source switcher at the foot of the rail.
    PanelRow(
        title = stringResource(R.string.feature_settings_tv_my_sources),
        trailing = {
            Text(
                text = stringResource(R.string.feature_settings_tv_press_ok),
                style = MaterialTheme.typography.labelLarge,
                color = lumoTvOnControl(it, LumoColors.OnDarkMuted, muted = true),
            )
        },
        onClick = onOpenSources,
    )

    // "Refresh the lists now" and the automatic-refresh switch used to follow.
    // Refreshing is per source, in "My sources", where a refusal can be said
    // beside the source it concerns; automatic refresh is set from the phone or
    // lumo-tv.com, which that screen says (US-024).
}

/**
 * One source as the canvas draws it: name, `M3U · 1 248 chaînes · vérifiée il
 * y a 2 h`, and a state pill. A source in error says so in `danger`, and where
 * to fix it — never here, a television types nothing.
 */
@Composable
private fun SourceRow(source: Source) {
    val error = source.status == SourceStatus.ERROR
    val (label, color) = when (source.status) {
        SourceStatus.READY -> stringResource(R.string.feature_settings_tv_status_active) to LumoColors.Accent
        SourceStatus.ERROR -> stringResource(R.string.feature_settings_tv_status_error) to LumoColors.Error
        SourceStatus.SYNCING -> stringResource(R.string.feature_settings_tv_status_syncing) to LumoColors.OnDarkMuted
        else -> stringResource(R.string.feature_settings_tv_status_pending) to LumoColors.OnDarkMuted
    }
    val kind = if (source.kind == SourceKind.XTREAM) "Xtream" else "M3U"
    val count = source.channelCount
    val checked = source.lastSyncedAt

    PanelRow(
        title = source.label,
        subtitle = when {
            error -> stringResource(R.string.feature_settings_tv_source_error)
            count == null || checked == null -> stringResource(R.string.feature_settings_tv_source_unsynced, kind)
            else -> stringResource(
                R.string.feature_settings_tv_source_summary,
                kind,
                count,
                relativeTime(checked.toInstant().toEpochMilli()),
            )
        },
        trailing = { StatusPill(label, color) },
    )
}

// ---- Account and devices ---------------------------------------------------

/**
 * The account, this television, the other devices — read-only — and the way out.
 *
 * Three stops at most: "Try again" when the list could not be read, "Sign
 * out" and "Delete my account" (S16B-02). Every device row is text, on purpose: a stop with nothing behind it is
 * a dead end on the way `DOWN`, and the guidance line says where the decision
 * about a device is made.
 */
@Composable
private fun AccountPanel(
    state: SettingsUiState,
    onRetryDevices: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
) {
    PanelRow(
        title = state.email ?: stringResource(R.string.feature_settings_session_none),
        subtitle = state.email?.let { stringResource(R.string.feature_settings_tv_account_signed_in, it) },
    )

    when (val devices = state.devices) {
        DevicesState.Loading -> PanelRow(title = stringResource(R.string.feature_settings_devices_loading))

        DevicesState.Unavailable -> PanelRow(
            title = stringResource(R.string.feature_settings_devices_unavailable),
            trailing = {
                LumoTvButton(
                    text = stringResource(R.string.feature_settings_devices_retry),
                    onClick = onRetryDevices,
                )
            },
        )

        is DevicesState.Loaded -> {
            state.currentDevice?.let { current ->
                PanelRow(
                    title = deviceTitle(current),
                    subtitle = stringResource(R.string.feature_settings_tv_this_device),
                )
            }
            Text(
                text = stringResource(R.string.feature_settings_tv_other_devices),
                style = MaterialTheme.typography.labelLarge,
                color = LumoColors.OnDarkMuted,
                modifier = Modifier.padding(top = LumoTvSpacing.sm),
            )
            if (state.otherDevices.isEmpty()) {
                PanelRow(title = stringResource(R.string.feature_settings_tv_no_other_device))
            }
            state.otherDevices.forEach { device ->
                PanelRow(title = deviceTitle(device), subtitle = lastActivity(device))
            }
            Text(
                text = stringResource(R.string.feature_settings_tv_devices_guidance),
                style = MaterialTheme.typography.bodyLarge,
                color = LumoColors.OnDarkMuted,
            )
        }
    }

    if (state.signedIn) {
        LumoTvButton(
            text = stringResource(R.string.feature_settings_tv_account_sign_out),
            onClick = { if (!state.signingOut) onSignOut() },
            primary = true,
            enabled = !state.signingOut,
        )
        LumoTvButton(
            text = stringResource(R.string.feature_settings_delete_account),
            onClick = { if (!state.signingOut) onDeleteAccount() },
            enabled = !state.signingOut,
        )
    }
}

/** The name the user gave the device, else its model, else its platform. */
@Composable
private fun deviceTitle(device: Device): String =
    device.givenTitle() ?: stringResource(device.platform.labelRes())

/** "Last activity 2 hours ago", or that it is unavailable. A last request seen, never a presence. */
@Composable
private fun lastActivity(device: Device): String {
    val seen = device.lastSeenAt ?: return stringResource(R.string.feature_settings_last_seen_unknown)
    return stringResource(
        R.string.feature_settings_last_seen,
        relativeTime(seen.toInstant().toEpochMilli()),
    )
}

private fun relativeTime(epochMillis: Long): String =
    DateUtils.getRelativeTimeSpanString(
        epochMillis,
        System.currentTimeMillis(),
        DateUtils.MINUTE_IN_MILLIS,
    ).toString()

// ---- Playback ----------------------------------------------------------------

/**
 * S13-E05 on a television: the languages and the next episode, edited with the
 * remote. `OK` toggles a switch or opens a language list. No mobile-data row:
 * a television is never gated (S13-05).
 */
@Composable
private fun PlaybackPanel(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    audioRow: FocusRequester,
    subtitleRow: FocusRequester,
    onChooseLanguage: (String) -> Unit,
) {
    val tracks = state.playback.tracks
    val notSet = stringResource(R.string.feature_settings_language_not_set)

    Text(
        text = stringResource(R.string.feature_settings_playback_scope),
        style = MaterialTheme.typography.bodyLarge,
        color = LumoColors.OnDarkMuted,
    )
    SettingsSections.playbackRows(SettingsSurface.Tv).forEach { row ->
        when (row) {
            PlaybackRow.AudioLanguage -> PanelRow(
                title = stringResource(R.string.feature_settings_audio_language),
                subtitle = stringResource(R.string.feature_settings_audio_language_note),
                trailing = { TrailingValue(playbackLanguageName(tracks.audioLanguage) ?: notSet, active = true, focused = it) },
                onClick = { onChooseLanguage(CHOOSE_AUDIO) },
                focusRequester = audioRow,
            )
            PlaybackRow.Subtitles -> PanelRow(
                title = stringResource(R.string.feature_settings_subtitles),
                trailing = { OnOff(tracks.subtitlesEnabled, it) },
                onClick = { viewModel.setSubtitlesEnabled(!tracks.subtitlesEnabled) },
            )
            PlaybackRow.SubtitleLanguage -> PanelRow(
                title = stringResource(R.string.feature_settings_subtitle_language),
                subtitle = stringResource(R.string.feature_settings_subtitle_language_note),
                trailing = { TrailingValue(playbackLanguageName(tracks.subtitleLanguage) ?: notSet, active = true, focused = it) },
                onClick = { onChooseLanguage(CHOOSE_SUBTITLES) },
                focusRequester = subtitleRow,
            )
            PlaybackRow.AutoplayNext -> PanelRow(
                title = stringResource(R.string.feature_settings_autoplay_next),
                subtitle = stringResource(R.string.feature_settings_autoplay_next_note),
                trailing = { OnOff(state.playback.autoplayNext, it) },
                onClick = { viewModel.setAutoplayNext(!state.playback.autoplayNext) },
            )
            PlaybackRow.MobileData, PlaybackRow.FloatingWindow -> Unit
        }
    }
    if (state.playbackNotSaved) {
        Text(
            text = stringResource(R.string.feature_settings_playback_not_saved),
            style = MaterialTheme.typography.bodyLarge,
            color = LumoColors.Error,
        )
    }
    Text(
        text = stringResource(R.string.feature_settings_quality_note),
        style = MaterialTheme.typography.bodyLarge,
        color = LumoColors.OnDarkMuted,
    )
}

@Composable
private fun OnOff(on: Boolean, focused: Boolean) = TrailingValue(
    text = stringResource(if (on) R.string.feature_settings_on else R.string.feature_settings_off),
    active = on,
    focused = focused,
)

@Composable
private fun TrailingValue(text: String, active: Boolean, focused: Boolean) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge,
        color = lumoTvOnControl(focused, if (active) LumoColors.Accent else LumoColors.OnDarkMuted, muted = true),
    )
}

/**
 * The offered languages over the screen, the stored one focused on arrival —
 * the player's options panel, reused: centred, `BACK` closes it.
 */
@Composable
private fun LanguageSheet(
    title: String,
    current: String?,
    onChoose: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val choices = SettingsSections.languageChoices(current).map { code ->
        LumoAudioTrackChoice(
            id = code,
            label = playbackLanguageName(code) ?: code,
            detail = null,
            selected = SettingsSections.isCurrentLanguage(code, current),
            enabled = true,
        )
    }
    LumoTvPlayerOptionsSheet(
        title = title,
        sections = listOf(
            LumoOptionSection(
                key = LANGUAGE_SECTION,
                title = stringResource(R.string.feature_settings_playback_scope),
                choices = choices,
            ),
        ),
        onSelect = { _, code -> onChoose(code) },
        onDismiss = onDismiss,
    )
}

private const val LANGUAGE_SECTION = "language"

// ---- Application / Help ----------------------------------------------------

/**
 * S13-E08: French or English, each named in itself. `OK` on the other one
 * redraws the application in it; the current one says so and does nothing.
 */
@Composable
private fun ApplicationPanel() {
    val context = LocalContext.current
    val current = currentInterfaceLanguage()

    Text(
        text = stringResource(R.string.feature_settings_language),
        style = MaterialTheme.typography.labelLarge,
        color = LumoColors.OnDarkMuted,
    )
    InterfaceLanguage.SUPPORTED.forEach { language ->
        val selected = language == current
        PanelRow(
            title = InterfaceLanguage.nativeName(language),
            trailing = if (selected) {
                {
                    // A label, not a value: small enough that the language name keeps its line.
                    Text(
                        text = stringResource(R.string.feature_settings_language_current),
                        style = MaterialTheme.typography.labelLarge,
                        color = LumoColors.Accent,
                    )
                }
            } else {
                null
            },
            onClick = {
                if (!selected) context.findActivity()?.let { InterfaceLanguage.choose(it, language) }
            },
        )
    }
    Text(
        text = stringResource(R.string.feature_settings_language_note),
        style = MaterialTheme.typography.bodyLarge,
        color = LumoColors.OnDarkMuted,
    )
}

/**
 * The version, and where the guides are. A television opens no browser, so the
 * address is printed for somebody to type on a phone — derived from the same
 * variable as the pairing page, so it names the same site. The privacy policy
 * and the deletion page follow (S16B-02/03), printed the same way; terms do
 * not: the website has no such page.
 */
@Composable
private fun AboutPanel(state: SettingsUiState) {
    PanelRow(
        title = stringResource(R.string.feature_settings_tv_about_version, state.appVersion ?: "—"),
        subtitle = stringResource(R.string.feature_settings_tv_about_site),
    )
    SettingsLinks.guidesUrlOf(state.activationUrl, currentInterfaceLanguage())?.let { guides ->
        PanelRow(
            title = stringResource(R.string.feature_settings_guides),
            subtitle = stringResource(R.string.feature_settings_tv_about_guides, SettingsLinks.label(guides)),
        )
    }
    // One row for both pages: the panel has no focusable row to scroll it, so a
    // fourth row would fall under the bottom edge, out of reach of the remote.
    val language = currentInterfaceLanguage()
    val privacy = SettingsLinks.privacyUrlOf(state.activationUrl, language)
    val deletion = SettingsLinks.accountDeletionUrlOf(state.activationUrl, language)
    if (privacy != null && deletion != null) {
        PanelRow(
            title = stringResource(R.string.feature_settings_privacy),
            subtitle = stringResource(
                R.string.feature_settings_tv_about_legal,
                SettingsLinks.label(privacy),
                SettingsLinks.label(deletion),
            ),
        )
    }
}

// ---- Building blocks -------------------------------------------------------

/**
 * One row of a panel, as the canvas draws them: a title, an optional line
 * under it, something at the end. Focusable only when it does something —
 * a row that takes the focus and swallows `OK` is a row that lies.
 */
@Composable
private fun PanelRow(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable (focused: Boolean) -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    focusRequester: FocusRequester? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .lumoTvControlFocus(
                focused,
                shape = LumoTvShapes.medium,
                rest = LumoColors.Surface,
                scale = LumoFocus.WideRowScale,
            )
            .then(
                if (onClick != null) {
                    Modifier.clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = LumoTvSpacing.lg, vertical = LumoTvSpacing.md),
        horizontalArrangement = Arrangement.spacedBy(LumoTvSpacing.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(LumoTvSpacing.xs),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = lumoTvOnControl(focused, LumoColors.OnDark),
            )
            subtitle?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelLarge,
                    color = lumoTvOnControl(focused, LumoColors.OnDarkMuted, muted = true),
                )
            }
        }
        // The trailing value is told whether the row is focused: on the light fill
        // its cyan or grey ink turns dark, as the prototype's `.st-row.is-focus .val`.
        trailing?.invoke(focused)
    }
}

@Composable
private fun StatusPill(label: String, color: androidx.compose.ui.graphics.Color) {
    Row(
        modifier = Modifier
            .background(color.copy(alpha = 0.12f), LumoTvShapes.pill)
            .padding(horizontal = LumoTvSpacing.md, vertical = LumoTvSpacing.xs),
        horizontalArrangement = Arrangement.spacedBy(LumoTvSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(5.dp).clip(LumoTvShapes.pill).background(color))
        Text(text = label, style = MaterialTheme.typography.labelLarge, color = color)
    }
}

/** The sub-menu's share of the content width, as on the canvas. */
private const val MENU_SHARE = 0.34f
