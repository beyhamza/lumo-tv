package tv.lumo.android.feature.settings

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import tv.lumo.android.core.common.locale.InterfaceLanguage
import tv.lumo.android.core.designsystem.theme.LumoBrush
import tv.lumo.android.core.designsystem.theme.LumoColors
import tv.lumo.android.core.designsystem.theme.LumoTvShapes
import tv.lumo.android.core.designsystem.tv.lumoTvOnControl
import tv.lumo.android.network.generated.model.Device
import tv.lumo.android.network.generated.model.Source
import tv.lumo.android.network.generated.model.SourceKind
import tv.lumo.android.network.generated.model.SourceStatus

// ---- Account and devices ---------------------------------------------------

/**
 * The account, this television, the other devices, and the way out.
 *
 * `OK` on another device says where it is disconnected; this one is text, its way
 * out being the row below. The list that could not be read is one row that reads
 * it again, and keeps the focus while it does.
 */
@Composable
internal fun AccountSectionTv(
    state: SettingsUiState,
    actions: SettingsTvActions,
    links: SettingsTvLinks,
    firstRow: FocusRequester,
    focused: Boolean,
    onOpenPage: (SettingsPage) -> Unit,
) {
    SectionHead(stringResource(SettingsSection.Account.titleRes))
    AccountCard(state)

    var retrying by remember { mutableStateOf(false) }
    val hasFocus by rememberUpdatedState(focused)
    LaunchedEffect(state.devices) {
        when (state.devices) {
            DevicesState.Loading -> Unit
            DevicesState.Unavailable -> retrying = false
            is DevicesState.Loaded -> if (retrying) {
                retrying = false
                // The row that held the focus is gone: the first one takes it, or
                // the remote would be thrown out to the rail.
                repeat(FOCUS_TRIES) {
                    withFrameNanos { }
                    if (hasFocus) return@LaunchedEffect
                    runCatching { firstRow.requestFocus() }
                }
            }
        }
    }

    val pageOfDevices = SettingsPage.Devices.takeIf { links.urlOf(it) != null }
    val firstDevice = state.otherDevices.firstOrNull().takeIf { pageOfDevices != null }

    GroupLabel(stringResource(R.string.feature_settings_tv_devices))
    Rows {
        when (state.devices) {
            is DevicesState.Loaded -> {
                state.currentDevice?.let { current ->
                    SettingsTvRow(
                        title = deviceTitle(current),
                        tag = stringResource(R.string.feature_settings_tv_this_device),
                        sub = stringResource(current.platform.labelRes()),
                    )
                }
                state.otherDevices.forEach { device ->
                    SettingsTvRow(
                        title = deviceTitle(device),
                        sub = "${stringResource(device.platform.labelRes())} · ${lastActivity(device)}",
                        chevron = pageOfDevices != null,
                        hint = stringResource(R.string.feature_settings_tv_hint_disconnect),
                        focusRequester = firstRow.takeIf { device == firstDevice },
                        onClick = pageOfDevices?.let { { onOpenPage(it) } },
                    )
                }
                if (state.otherDevices.isEmpty()) {
                    StaticRow(
                        title = stringResource(R.string.feature_settings_tv_no_other_device),
                        sub = stringResource(R.string.feature_settings_tv_devices_guidance),
                    )
                }
            }
            else -> {
                val unavailable = state.devices == DevicesState.Unavailable
                SettingsTvRow(
                    title = stringResource(
                        if (unavailable) {
                            R.string.feature_settings_devices_unavailable
                        } else {
                            R.string.feature_settings_devices_loading
                        },
                    ),
                    value = stringResource(R.string.feature_settings_devices_retry).takeIf { unavailable },
                    chevron = unavailable,
                    hint = stringResource(R.string.feature_settings_devices_retry),
                    focusRequester = firstRow.takeIf { unavailable || retrying },
                    onClick = when {
                        unavailable -> {
                            {
                                retrying = true
                                actions.onRetryDevices()
                            }
                        }
                        // Being read again under the focus: it stays there.
                        retrying -> {
                            {}
                        }
                        else -> null
                    },
                )
            }
        }
    }

    if (!state.signedIn) return
    val leavingIsFirst = when (state.devices) {
        is DevicesState.Loaded -> firstDevice == null
        DevicesState.Loading -> !retrying
        DevicesState.Unavailable -> false
    }
    GroupLabel(stringResource(R.string.feature_settings_tv_this_device))
    Rows {
        SettingsTvRow(
            title = stringResource(R.string.feature_settings_tv_account_sign_out),
            sub = stringResource(R.string.feature_settings_tv_sign_out_note),
            hint = stringResource(R.string.feature_settings_tv_account_sign_out),
            focusRequester = firstRow.takeIf { leavingIsFirst },
            onClick = { if (!state.signingOut) actions.onSignOut() },
        )
        SettingsTvRow(
            title = stringResource(R.string.feature_settings_delete_account),
            sub = stringResource(R.string.feature_settings_tv_delete_note),
            danger = true,
            hint = stringResource(R.string.feature_settings_delete_account),
            onClick = { if (!state.signingOut) actions.onDeleteAccount() },
        )
    }
}

/** `.acc`: who is signed in. The address is shown, never edited here. */
@Composable
private fun AccountCard(state: SettingsUiState) {
    val name = state.displayName?.trim()?.takeIf { it.isNotEmpty() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(ACCOUNT_BACKGROUND, LumoTvShapes.large)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(48.dp).background(LumoBrush.Brand, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = name?.first()?.uppercase() ?: state.initial,
                style = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
                color = LumoColors.OnAccent,
            )
        }
        Column {
            Text(
                text = name ?: state.email ?: stringResource(sessionLabelOf(state)),
                style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                color = LumoColors.OnDark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (name != null) {
                state.email?.let {
                    Text(
                        text = it,
                        style = TextStyle(fontSize = 11.sp),
                        color = LumoColors.OnDarkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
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

/** Always after other words here: Android's French starts with a capital, « Il y a 6 heures ». */
private fun relativeTime(epochMillis: Long): String =
    DateUtils.getRelativeTimeSpanString(
        epochMillis,
        System.currentTimeMillis(),
        DateUtils.MINUTE_IN_MILLIS,
    ).toString().let { if (it.startsWith("Il y a")) it.replaceFirstChar(Char::lowercaseChar) else it }

// ---- Sources ---------------------------------------------------------------

/**
 * The account's sources with their state readable at a glance, and where to change
 * them. `OK` on one opens "My sources", where it is used, refreshed, and where a
 * failure is explained (US-024): nothing of that is copied here.
 */
@Composable
internal fun SourcesSectionTv(
    state: SettingsUiState,
    actions: SettingsTvActions,
    links: SettingsTvLinks,
    firstRow: FocusRequester,
    onOpenPage: (SettingsPage) -> Unit,
) {
    SectionHead(
        title = stringResource(SettingsSection.Sources.titleRes),
        lead = stringResource(R.string.feature_settings_tv_sources_lead),
    )
    Rows {
        state.sources.forEachIndexed { index, source ->
            SourceRow(
                source = source,
                active = source.id.toString() == state.activeSourceId,
                focusRequester = firstRow.takeIf { index == 0 },
                onClick = actions.onOpenSources,
            )
        }
        // Not read, or none: the way in all the same — that screen says which, and retries.
        if (state.sources.isEmpty()) {
            SettingsTvRow(
                title = stringResource(R.string.feature_settings_menu_sources),
                sub = stringResource(R.string.feature_settings_tv_sources_none).takeIf { state.sourceCount == 0 },
                chevron = true,
                hint = stringResource(R.string.feature_settings_tv_hint_open),
                focusRequester = firstRow,
                onClick = actions.onOpenSources,
            )
        }
    }
    if (links.urlOf(SettingsPage.AddSource) == null) return
    GroupLabel(stringResource(R.string.feature_settings_tv_sources_manage))
    Rows {
        SettingsTvRow(
            title = stringResource(R.string.feature_settings_tv_add_source),
            sub = stringResource(R.string.feature_settings_tv_add_source_note),
            chevron = true,
            hint = stringResource(R.string.feature_settings_tv_hint_code),
            onClick = { onOpenPage(SettingsPage.AddSource) },
        )
        SettingsTvRow(
            title = stringResource(R.string.feature_settings_tv_edit_source),
            sub = stringResource(R.string.feature_settings_tv_edit_source_note),
            chevron = true,
            hint = stringResource(R.string.feature_settings_tv_hint_code),
            onClick = { onOpenPage(SettingsPage.EditSource) },
        )
    }
}

@Composable
private fun SourceRow(source: Source, active: Boolean, focusRequester: FocusRequester?, onClick: () -> Unit) {
    val kind = if (source.kind == SourceKind.XTREAM) "Xtream" else "M3U"
    val count = source.channelCount
    val checked = source.lastSyncedAt
    val (label, dot) = when (source.status) {
        SourceStatus.READY -> (
            checked?.let {
                stringResource(R.string.feature_settings_tv_status_ready_since, relativeTime(it.toInstant().toEpochMilli()))
            } ?: stringResource(R.string.feature_settings_tv_status_ready)
            ) to OK_DOT
        SourceStatus.ERROR -> stringResource(R.string.feature_settings_tv_status_error) to LumoColors.Error
        SourceStatus.SYNCING -> stringResource(R.string.feature_settings_tv_status_syncing) to LumoColors.Accent
        else -> stringResource(R.string.feature_settings_tv_status_pending) to LumoColors.OnDarkMuted
    }
    SettingsTvRow(
        title = source.label,
        tag = stringResource(R.string.feature_settings_tv_source_active).takeIf { active },
        sub = if (count == null) kind else stringResource(R.string.feature_settings_tv_source_summary, kind, count),
        chevron = true,
        hint = stringResource(R.string.feature_settings_tv_hint_source),
        focusRequester = focusRequester,
        trailing = { focused ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(6.dp).background(dot, CircleShape))
                Text(
                    text = label,
                    style = TextStyle(fontSize = 10.sp),
                    color = lumoTvOnControl(focused, LumoColors.OnDark),
                    maxLines = 1,
                )
            }
        },
        onClick = onClick,
    )
}

// ---- Playback ----------------------------------------------------------------

/**
 * S13-E05 on a television, and the two settings of S21-03. `OK` flips a switch or
 * opens the choices on the right. No mobile-data row: a television is never gated.
 */
@Composable
internal fun PlaybackSectionTv(
    state: SettingsUiState,
    actions: SettingsTvActions,
    firstRow: FocusRequester,
    choosers: Map<SettingsChooser, FocusRequester>,
    onChoose: (SettingsChooser) -> Unit,
) {
    val playback = state.playback
    val tracks = playback.tracks
    val notSet = stringResource(R.string.feature_settings_language_not_set)

    SectionHead(
        title = stringResource(SettingsSection.Playback.titleRes),
        lead = stringResource(R.string.feature_settings_tv_playback_lead),
    )
    if (state.playbackNotSaved) {
        Text(
            text = stringResource(R.string.feature_settings_playback_not_saved),
            style = TextStyle(fontSize = 11.sp),
            color = LumoColors.Error,
            modifier = Modifier.padding(bottom = 8.dp),
        )
    }
    Rows {
        SettingsSections.playbackRows(SettingsSurface.Tv, subtitlesOn = tracks.subtitlesEnabled).forEach { row ->
            when (row) {
                PlaybackRow.AudioLanguage -> SettingsTvRow(
                    title = stringResource(R.string.feature_settings_audio_language),
                    // Two ways to the same row: from the section, and back from its choices.
                    modifier = Modifier.focusRequester(firstRow),
                    sub = stringResource(R.string.feature_settings_tv_audio_language_note),
                    value = playbackLanguageName(tracks.audioLanguage) ?: notSet,
                    chevron = true,
                    focusRequester = choosers.getValue(SettingsChooser.AudioLanguage),
                    onClick = { onChoose(SettingsChooser.AudioLanguage) },
                )
                PlaybackRow.Subtitles -> SettingsTvRow(
                    title = stringResource(R.string.feature_settings_tv_subtitles),
                    sub = stringResource(
                        if (tracks.subtitlesEnabled) {
                            R.string.feature_settings_tv_subtitles_on_note
                        } else {
                            R.string.feature_settings_tv_subtitles_off_note
                        },
                    ),
                    toggled = tracks.subtitlesEnabled,
                    onClick = { actions.onSubtitlesEnabled(!tracks.subtitlesEnabled) },
                )
                PlaybackRow.SubtitleLanguage -> SettingsTvRow(
                    title = stringResource(R.string.feature_settings_subtitle_language),
                    value = playbackLanguageName(tracks.subtitleLanguage) ?: notSet,
                    chevron = true,
                    focusRequester = choosers.getValue(SettingsChooser.SubtitleLanguage),
                    onClick = { onChoose(SettingsChooser.SubtitleLanguage) },
                )
                PlaybackRow.SubtitleSize -> SettingsTvRow(
                    title = stringResource(R.string.feature_settings_tv_subtitle_size),
                    value = stringResource(playback.subtitleSize.labelRes()),
                    chevron = true,
                    focusRequester = choosers.getValue(SettingsChooser.SubtitleSize),
                    onClick = { onChoose(SettingsChooser.SubtitleSize) },
                )
                PlaybackRow.AutoplayNext -> SettingsTvRow(
                    title = stringResource(R.string.feature_settings_autoplay_next),
                    sub = stringResource(
                        if (playback.autoplayNext) {
                            R.string.feature_settings_tv_autoplay_on_note
                        } else {
                            R.string.feature_settings_tv_autoplay_off_note
                        },
                    ),
                    toggled = playback.autoplayNext,
                    onClick = { actions.onAutoplayNext(!playback.autoplayNext) },
                )
                PlaybackRow.LivePreview -> SettingsTvRow(
                    title = stringResource(R.string.feature_settings_tv_live_preview),
                    sub = stringResource(R.string.feature_settings_tv_live_preview_note),
                    toggled = playback.livePreviewEnabled,
                    onClick = { actions.onLivePreview(!playback.livePreviewEnabled) },
                )
                PlaybackRow.MobileData, PlaybackRow.FloatingWindow -> Unit
            }
        }
        StaticRow(
            title = stringResource(R.string.feature_settings_tv_quality),
            sub = stringResource(R.string.feature_settings_quality_note),
        )
    }
}

// ---- Application / Help ----------------------------------------------------

/** S13-E08: the interface language, and the installed version. */
@Composable
internal fun ApplicationSectionTv(
    state: SettingsUiState,
    firstRow: FocusRequester,
    choosers: Map<SettingsChooser, FocusRequester>,
    onChoose: (SettingsChooser) -> Unit,
) {
    SectionHead(stringResource(SettingsSection.Application.titleRes))
    Rows {
        SettingsTvRow(
            title = stringResource(R.string.feature_settings_tv_interface_language),
            modifier = Modifier.focusRequester(firstRow),
            sub = stringResource(R.string.feature_settings_language_note),
            value = InterfaceLanguage.nativeName(currentInterfaceLanguage()),
            chevron = true,
            focusRequester = choosers.getValue(SettingsChooser.InterfaceLanguage),
            onClick = { onChoose(SettingsChooser.InterfaceLanguage) },
        )
        StaticRow(
            title = stringResource(R.string.feature_settings_version),
            sub = stringResource(R.string.feature_settings_tv_version, state.appVersion ?: "—"),
        )
    }
}

/**
 * The website's guides and the two pages Google Play asks for (S16B-02/03). A
 * television opens no browser: each row prints its address, and `OK` shows it as a
 * code to scan. A page with no address — a blank build value — is not drawn.
 */
@Composable
internal fun HelpSectionTv(links: SettingsTvLinks, firstRow: FocusRequester, onOpenPage: (SettingsPage) -> Unit) {
    val pages = listOf(SettingsPage.Guides, SettingsPage.Privacy, SettingsPage.Deletion)
        .mapNotNull { page -> links.urlOf(page)?.let { page to it } }

    SectionHead(
        title = stringResource(SettingsSection.About.titleRes),
        lead = stringResource(R.string.feature_settings_tv_help_lead).takeIf { pages.isNotEmpty() },
    )
    Rows {
        pages.forEachIndexed { index, (page, url) ->
            SettingsTvRow(
                title = stringResource(page.titleRes),
                sub = SettingsLinks.label(url),
                chevron = true,
                hint = stringResource(R.string.feature_settings_tv_hint_code),
                focusRequester = firstRow.takeIf { index == 0 },
                onClick = { onOpenPage(page) },
            )
        }
        StaticRow(
            title = stringResource(R.string.feature_settings_tv_no_content),
            sub = stringResource(R.string.feature_settings_tv_no_content_note),
        )
    }
}

/** `.acc`: the brand's two colours at 12 %. */
private val ACCOUNT_BACKGROUND = Brush.linearGradient(
    listOf(LumoColors.Accent.copy(alpha = 0.12f), LumoColors.AccentViolet.copy(alpha = 0.12f)),
)

/** `.src-state i`: the one green of the prototype, "up to date". */
private val OK_DOT = Color(0xFF5EE39A)
