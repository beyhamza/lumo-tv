package tv.lumo.android.feature.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import tv.lumo.android.core.common.locale.InterfaceLanguage
import tv.lumo.android.core.common.playback.SubtitleSize
import tv.lumo.android.core.data.repository.PlaybackSettings
import tv.lumo.android.core.designsystem.component.LumoTvButton
import tv.lumo.android.core.designsystem.component.LumoTvPanelFocus
import tv.lumo.android.core.designsystem.component.LumoTvPanelItem
import tv.lumo.android.core.designsystem.component.LumoTvQrCode
import tv.lumo.android.core.designsystem.component.LumoTvSidePanel
import tv.lumo.android.core.designsystem.theme.LumoColors
import tv.lumo.android.core.designsystem.theme.LumoTvShapes
import tv.lumo.android.core.designsystem.theme.LumoTvSpacing

/** The settings whose value is picked in a list, on the right. */
internal enum class SettingsChooser(@StringRes val titleRes: Int) {
    AudioLanguage(R.string.feature_settings_audio_language),
    SubtitleLanguage(R.string.feature_settings_subtitle_language),
    SubtitleSize(R.string.feature_settings_tv_subtitle_size),
    InterfaceLanguage(R.string.feature_settings_tv_interface_language),
}

@StringRes
internal fun SubtitleSize.labelRes(): Int = when (this) {
    SubtitleSize.Small -> R.string.feature_settings_tv_size_small
    SubtitleSize.Medium -> R.string.feature_settings_tv_size_medium
    SubtitleSize.Large -> R.string.feature_settings_tv_size_large
    SubtitleSize.VeryLarge -> R.string.feature_settings_tv_size_very_large
}

private class Choice(
    val label: String,
    val current: Boolean,
    val onFocused: () -> Unit = {},
    val onClick: () -> Unit,
)

/**
 * `.panel`: the choices of one setting, the stored one ticked and focused on
 * arrival. `OK` chooses and closes; `BACK`, the caller's, closes and changes nothing.
 */
@Composable
internal fun SettingsChooserPanel(
    chooser: SettingsChooser,
    playback: PlaybackSettings,
    onAudioLanguage: (String) -> Unit,
    onSubtitleLanguage: (String) -> Unit,
    onSubtitleSize: (SubtitleSize) -> Unit,
    onInterfaceLanguage: (String) -> Unit,
) {
    // The size under the remote, for the preview to follow it before anything is chosen.
    var previewed by remember { mutableStateOf(playback.subtitleSize) }
    val interfaceLanguage = currentInterfaceLanguage()

    @Composable
    fun languages(current: String?, onChoose: (String) -> Unit): List<Choice> =
        SettingsSections.languageChoices(current).map { code ->
            Choice(
                label = playbackLanguageName(code) ?: code,
                current = SettingsSections.isCurrentLanguage(code, current),
                onClick = { onChoose(code) },
            )
        }

    val choices = when (chooser) {
        SettingsChooser.AudioLanguage -> languages(playback.tracks.audioLanguage, onAudioLanguage)
        SettingsChooser.SubtitleLanguage -> languages(playback.tracks.subtitleLanguage, onSubtitleLanguage)
        SettingsChooser.SubtitleSize -> SubtitleSize.entries.map { size ->
            Choice(
                label = stringResource(size.labelRes()),
                current = size == playback.subtitleSize,
                onFocused = { previewed = size },
                onClick = { onSubtitleSize(size) },
            )
        }
        SettingsChooser.InterfaceLanguage -> InterfaceLanguage.SUPPORTED.map { language ->
            val current = language == interfaceLanguage
            Choice(
                label = InterfaceLanguage.nativeName(language),
                current = current,
                onClick = { onInterfaceLanguage(language) },
            )
        }
    }
    // A language that was never set ticks nothing: the first choice takes the focus.
    val arrival = choices.indexOfFirst { it.current }.coerceAtLeast(0)
    val target = remember { FocusRequester() }
    var landed by remember { mutableStateOf(false) }
    LumoTvPanelFocus(target) { landed }

    LumoTvSidePanel(
        kicker = stringResource(R.string.feature_settings_title),
        title = stringResource(chooser.titleRes),
        modifier = Modifier.testTag(CHOOSER_TAG),
    ) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                // The list ends there: DOWN from the last choice would reach a row
                // of the screen underneath.
                .focusProperties {
                    onExit = {
                        if (requestedFocusDirection == FocusDirection.Up ||
                            requestedFocusDirection == FocusDirection.Down
                        ) {
                            cancelFocusChange()
                        }
                    }
                }
                .focusGroup()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            choices.forEachIndexed { index, choice ->
                LumoTvPanelItem(
                    icon = if (choice.current) "✓" else "",
                    label = choice.label,
                    onClick = choice.onClick,
                    focusRequester = target.takeIf { index == arrival },
                    onFocusChange = {
                        if (it) {
                            choice.onFocused()
                            if (index == arrival) landed = true
                        }
                    },
                )
            }
        }
        if (chooser == SettingsChooser.SubtitleSize) SubtitlePreview(previewed)
    }
}

/**
 * `.sub-prev`: a line at the very size the players draw it, not a scaled model —
 * the share of the picture's height, the picture being the whole screen.
 */
@Composable
private fun SubtitlePreview(size: SubtitleSize) {
    val screen = LocalConfiguration.current.screenHeightDp.dp
    val fontSize = with(LocalDensity.current) { (screen * size.heightShare).toSp() }
    Box(
        modifier = Modifier
            .padding(top = 12.dp)
            .fillMaxWidth()
            .height(115.dp)
            .clip(PREVIEW_SHAPE)
            .background(PREVIEW_BACKGROUND)
            .padding(bottom = 11.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Text(
            text = stringResource(R.string.feature_settings_tv_size_sample),
            style = TextStyle(fontSize = fontSize),
            color = Color.White,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .background(Color.Black.copy(alpha = 0.6f))
                .padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

/** A page of the website that Settings sends a phone to. */
internal enum class SettingsPage(@StringRes val titleRes: Int, @StringRes val bodyRes: Int) {
    Devices(R.string.feature_settings_tv_page_devices, R.string.feature_settings_tv_devices_guidance),
    AddSource(R.string.feature_settings_tv_add_source, R.string.feature_settings_tv_page_add_source),
    EditSource(R.string.feature_settings_tv_page_edit_source, R.string.feature_settings_tv_page_edit_source_body),
    Guides(R.string.feature_settings_guides, R.string.feature_settings_tv_page_guides),
    Privacy(R.string.feature_settings_privacy, R.string.feature_settings_tv_page_privacy),
    Deletion(R.string.feature_settings_account_deletion, R.string.feature_settings_tv_page_deletion),
}

/** The addresses of those pages; null when the build knows no website. */
internal class SettingsTvLinks(private val activationUrl: String, private val language: String) {
    fun urlOf(page: SettingsPage): String? = when (page) {
        SettingsPage.Devices -> SettingsLinks.devicesUrlOf(activationUrl, language)
        SettingsPage.AddSource, SettingsPage.EditSource -> SettingsLinks.sourcesUrlOf(activationUrl, language)
        SettingsPage.Guides -> SettingsLinks.guidesUrlOf(activationUrl, language)
        SettingsPage.Privacy -> SettingsLinks.privacyUrlOf(activationUrl, language)
        SettingsPage.Deletion -> SettingsLinks.accountDeletionUrlOf(activationUrl, language)
    }
}

/**
 * `.qr`: where to go with a phone, as a code and in full. A dialog window: its one
 * button takes the focus, `BACK` closes it, and the row underneath has it again.
 */
@Composable
internal fun SettingsPageDialog(page: SettingsPage, url: String, onClose: () -> Unit) {
    val done = remember { FocusRequester() }
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(dismissOnClickOutside = false, usePlatformDefaultWidth = false),
    ) {
        LaunchedEffect(Unit) {
            withFrameNanos { }
            runCatching { done.requestFocus() }
        }
        Box(
            modifier = Modifier.fillMaxSize().background(LumoColors.Scrim),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                modifier = Modifier
                    .width(530.dp)
                    .clip(LumoTvShapes.large)
                    .background(LumoColors.Surface)
                    .padding(LumoTvSpacing.xl),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LumoTvQrCode(content = url, size = 150.dp)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(page.titleRes),
                        style = MaterialTheme.typography.titleLarge,
                        color = LumoColors.OnDark,
                    )
                    Text(
                        text = stringResource(page.bodyRes),
                        style = MaterialTheme.typography.bodyLarge,
                        color = LumoColors.OnDarkMuted,
                    )
                    Text(
                        text = stringResource(R.string.feature_settings_tv_page_or_type),
                        style = TextStyle(fontSize = 10.5.sp),
                        color = LumoColors.OnDarkMuted,
                    )
                    Text(
                        text = SettingsLinks.label(url),
                        style = TextStyle(fontSize = 14.sp, lineHeight = 19.sp, fontFamily = FontFamily.Monospace),
                        color = LumoColors.Accent,
                    )
                    LumoTvButton(
                        text = stringResource(R.string.feature_settings_tv_page_done),
                        onClick = onClose,
                        primary = true,
                        focusRequester = done,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
    }
}

internal const val CHOOSER_TAG = "settings-chooser"

private val PREVIEW_SHAPE = RoundedCornerShape(9.dp)

/** The prototype's stand-in for a picture: `hsl(230 40% 22%)` to `hsl(300 40% 16%)`. */
private val PREVIEW_BACKGROUND = Brush.linearGradient(listOf(Color(0xFF222B4F), Color(0xFF391839)))
