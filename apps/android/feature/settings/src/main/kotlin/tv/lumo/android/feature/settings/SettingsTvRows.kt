package tv.lumo.android.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import tv.lumo.android.core.designsystem.R as DesignR
import tv.lumo.android.core.designsystem.theme.LumoBrush
import tv.lumo.android.core.designsystem.theme.LumoColors
import tv.lumo.android.core.designsystem.theme.LumoFocus
import tv.lumo.android.core.designsystem.tv.LumoTvFocusColors
import tv.lumo.android.core.designsystem.tv.LumoTvIcons
import tv.lumo.android.core.designsystem.tv.TvKeyHint
import tv.lumo.android.core.designsystem.tv.lumoTvControlFocus
import tv.lumo.android.core.designsystem.tv.lumoTvOnControl
import tv.lumo.android.core.designsystem.tv.tvKeyHints
import tv.lumo.android.core.designsystem.tv.tvOkHint

/**
 * The open section's entry, where `LEFT` from any row goes. On each row rather than
 * on the content as a whole: from a low row, the nearest target on the left is the
 * side menu's, and the search went there past the sections (seen on the emulator).
 */
internal val LocalSectionFocus = staticCompositionLocalOf { FocusRequester.Default }

internal fun SettingsSection.icon(): ImageVector = when (this) {
    SettingsSection.Account -> LumoTvIcons.Account
    SettingsSection.Sources -> LumoTvIcons.Sources
    SettingsSection.Playback -> LumoTvIcons.Playback
    SettingsSection.Application -> LumoTvIcons.Application
    SettingsSection.About -> LumoTvIcons.Help
}

/**
 * `.st-cats .cat`: one section. Focusing it opens it, so `OK` has nothing to add.
 * [alert] is the prototype's red `!`: something inside needs attention.
 */
@Composable
internal fun SectionEntry(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    alert: Boolean,
    onFocused: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val ink = when {
        focused -> LumoTvFocusColors.Content
        selected -> LumoColors.Accent
        else -> LumoColors.OnDarkMuted
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .tvKeyHints(
                listOf(
                    TvKeyHint("▲▼", stringResource(R.string.feature_settings_tv_hint_section)),
                    TvKeyHint("▶", stringResource(R.string.feature_settings_tv_hint_content)),
                    TvKeyHint(
                        stringResource(DesignR.string.lumo_tv_key_back),
                        stringResource(R.string.feature_settings_tv_hint_side_menu),
                    ),
                ),
            )
            .lumoTvControlFocus(
                focused,
                shape = SECTION_SHAPE,
                rest = if (selected) LumoColors.Surface else Color.Transparent,
                scale = LumoFocus.RowScale,
            )
            .focusable()
            .semantics(mergeDescendants = true) { this.selected = selected }
            .height(35.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (selected && !focused) {
            Box(
                Modifier
                    .padding(vertical = 8.dp)
                    .width(2.dp)
                    .fillMaxHeight()
                    .background(LumoBrush.BrandVertical, CircleShape),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = ink, modifier = Modifier.size(14.dp))
            Text(
                text = label,
                style = TextStyle(fontSize = 12.sp),
                color = ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (alert) {
                val description = stringResource(R.string.feature_settings_tv_status_error)
                Text(
                    text = "!",
                    style = TextStyle(fontSize = 8.sp, fontWeight = FontWeight.SemiBold),
                    color = if (focused) LumoTvFocusColors.Content else LumoColors.Error,
                    modifier = Modifier
                        .semantics { contentDescription = description }
                        .background(LumoColors.Error.copy(alpha = 0.2f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                )
            }
        }
    }
}

/** `.st-body h2`, and the sentence under it. */
@Composable
internal fun SectionHead(title: String, lead: String? = null) {
    Text(text = title, style = HEAD_STYLE, color = LumoColors.OnDark)
    Text(
        text = lead.orEmpty(),
        style = LEAD_STYLE,
        color = LumoColors.OnDarkMuted,
        modifier = if (lead == null) {
            Modifier.height(8.dp)
        } else {
            Modifier.padding(top = 2.dp, bottom = 11.dp)
        },
    )
}

/** `.st-group`: the small capitals over a group of rows. */
@Composable
internal fun GroupLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = GROUP_STYLE,
        color = LumoColors.OnDarkMuted,
        modifier = Modifier.padding(start = 3.dp, top = 13.dp, bottom = 5.dp),
    )
}

@Composable
internal fun Rows(content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { content() }
}

/**
 * `.st-row`: a title, a line under it, its current value on the right.
 *
 * Focusable only when it does something — a row that takes the focus and swallows
 * `OK` is a row that lies. One without [onClick] is text.
 */
@Composable
internal fun SettingsTvRow(
    title: String,
    modifier: Modifier = Modifier,
    sub: String? = null,
    tag: String? = null,
    value: String? = null,
    toggled: Boolean? = null,
    danger: Boolean = false,
    chevron: Boolean = false,
    hint: String = stringResource(R.string.feature_settings_tv_hint_change),
    focusRequester: FocusRequester? = null,
    trailing: (@Composable (focused: Boolean) -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val sectionFocus = LocalSectionFocus.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .focusProperties { left = sectionFocus }
            .onFocusChanged { focused = it.isFocused }
            .tvKeyHints(
                listOf(
                    tvOkHint(hint),
                    TvKeyHint(
                        stringResource(DesignR.string.lumo_tv_key_back),
                        stringResource(R.string.feature_settings_tv_hint_sections),
                    ),
                ),
            )
            .lumoTvControlFocus(
                focused,
                shape = ROW_SHAPE,
                rest = LumoColors.Surface,
                focusedFill = if (danger) LumoTvFocusColors.DangerFill else LumoTvFocusColors.Fill,
                scale = LumoFocus.WideRowScale,
            )
            .then(
                if (onClick != null) {
                    Modifier.clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .then(
                if (toggled != null) {
                    Modifier.semantics {
                        role = Role.Switch
                        toggleableState = ToggleableState(toggled)
                    }
                } else {
                    Modifier
                },
            )
            .heightIn(min = 44.dp)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = ROW_TITLE_STYLE,
                    color = lumoTvOnControl(focused, if (danger) LumoColors.Error else LumoColors.OnDark),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                tag?.let {
                    Text(
                        text = it,
                        style = TextStyle(fontSize = 9.5.sp),
                        color = lumoTvOnControl(focused, LumoColors.Accent, muted = true),
                        maxLines = 1,
                    )
                }
            }
            sub?.let {
                Text(
                    text = it,
                    style = ROW_SUB_STYLE,
                    color = lumoTvOnControl(focused, LumoColors.OnDarkMuted, muted = true),
                )
            }
        }
        value?.let { RowValue(it, focused) }
        toggled?.let {
            // Written as well as drawn: a pill's side is a weak cue at three metres.
            RowValue(stringResource(if (it) R.string.feature_settings_on else R.string.feature_settings_off), focused)
            Toggle(on = it, focused = focused)
        }
        trailing?.invoke(focused)
        if (chevron) {
            Text(
                text = "›",
                style = TextStyle(fontSize = 13.sp),
                color = lumoTvOnControl(focused, LumoColors.OnDarkMuted, muted = true),
            )
        }
    }
}

@Composable
internal fun RowValue(text: String, focused: Boolean) {
    Text(
        text = text,
        style = TextStyle(fontSize = 11.sp),
        color = lumoTvOnControl(focused, LumoColors.OnDarkMuted, muted = true),
        maxLines = 1,
    )
}

/** `.tog`: 66 × 38 px, the knob 30 px. */
@Composable
private fun Toggle(on: Boolean, focused: Boolean) {
    val track = when {
        focused && on -> TOGGLE_ON_FOCUSED
        focused -> LumoColors.OnAccent.copy(alpha = 0.25f)
        on -> LumoColors.Accent
        else -> Color.White.copy(alpha = 0.18f)
    }
    Box(modifier = Modifier.size(width = 33.dp, height = 19.dp).background(track, CircleShape)) {
        Box(
            Modifier
                .offset(x = if (on) 16.dp else 2.dp, y = 2.dp)
                .size(15.dp)
                .background(if (on) LumoColors.OnAccent else LumoColors.OnDark, CircleShape),
        )
    }
}

/** `.st-row.static`: something said, with nothing to press. */
@Composable
internal fun StaticRow(title: String, sub: String) {
    Column(modifier = Modifier.padding(start = 3.dp, top = 7.dp, end = 14.dp, bottom = 7.dp)) {
        Text(text = title, style = ROW_TITLE_STYLE, color = LumoColors.OnDark)
        Text(text = sub, style = ROW_SUB_STYLE, color = LumoColors.OnDarkMuted)
    }
}

private val HEAD_STYLE = TextStyle(fontSize = 17.5.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
private val LEAD_STYLE = TextStyle(fontSize = 11.sp, lineHeight = 15.sp)
private val GROUP_STYLE = TextStyle(fontSize = 9.sp, letterSpacing = 0.08.em)
private val ROW_TITLE_STYLE = TextStyle(fontSize = 12.5.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium)
private val ROW_SUB_STYLE = TextStyle(fontSize = 10.sp, lineHeight = 13.5.sp)
private val SECTION_SHAPE = RoundedCornerShape(9.dp)
private val ROW_SHAPE = RoundedCornerShape(10.dp)

/** `.st-row.is-focus .tog.on`: the accent, darkened to show on the light fill. */
private val TOGGLE_ON_FOCUSED = Color(0xFF0F8F99)
