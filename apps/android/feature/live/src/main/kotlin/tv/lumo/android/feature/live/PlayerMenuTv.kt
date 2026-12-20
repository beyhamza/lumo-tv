package tv.lumo.android.feature.live

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import tv.lumo.android.core.designsystem.theme.LumoColors
import tv.lumo.android.core.designsystem.theme.LumoFocus
import tv.lumo.android.core.designsystem.tv.lumoTvControlFocus
import tv.lumo.android.core.designsystem.tv.lumoTvOnControl

/**
 * « Options de lecture » on the live player (S19-05, prototype `playerOptions`).
 *
 * Menu on the picture opens it: the tracks, when the stream offers a choice,
 * and « Programme de la chaîne ». A stream with nothing to choose says so under
 * the list rather than leaving the row out silently. Favourites and the picture
 * format of the prototype's menu are not here (sprint-19, S19-04).
 */
@Composable
internal fun PlayerMenuTv(
    channelNumber: Int?,
    channelName: String?,
    canPickTracks: Boolean,
    onTracks: () -> Unit,
    onSchedule: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        repeat(MENU_FOCUS_TRIES) {
            if (runCatching { first.requestFocus() }.getOrDefault(false)) return@LaunchedEffect
            delay(MENU_FOCUS_RETRY_MILLIS)
        }
    }
    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MENU_SCRIM)
                .focusProperties { canFocus = false },
        )
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(MENU_WIDTH)
                .background(MENU_BACKGROUND)
                .focusGroup()
                .onPreviewKeyEvent { event ->
                    event.type == KeyEventType.KeyDown &&
                        (event.key == Key.DirectionLeft || event.key == Key.DirectionRight)
                }
                .padding(start = 28.dp, end = 24.dp, top = 27.dp, bottom = 27.dp),
        ) {
            val kicker = listOfNotNull(
                channelNumber?.let { "%03d".format(it) },
                channelName?.takeIf { it.isNotBlank() },
            ).joinToString(" · ")
            if (kicker.isNotEmpty()) {
                Text(
                    text = kicker,
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                    color = LumoColors.OnDarkMuted,
                    maxLines = 1,
                )
            }
            Text(
                text = stringResource(R.string.feature_live_tv_player_menu_title),
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 17.5.sp, fontWeight = FontWeight.SemiBold),
                color = LumoColors.OnDark,
                modifier = Modifier.padding(top = 3.dp, bottom = 17.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                if (canPickTracks) {
                    MenuItem(
                        icon = "♪",
                        label = stringResource(R.string.feature_live_tv_player_menu_tracks),
                        focusRequester = first,
                        onClick = onTracks,
                    )
                }
                MenuItem(
                    icon = "≡",
                    label = stringResource(R.string.feature_live_tv_schedule_title),
                    focusRequester = if (canPickTracks) null else first,
                    onClick = onSchedule,
                )
            }
            if (!canPickTracks) {
                Text(
                    text = stringResource(R.string.feature_live_tv_no_tracks),
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 10.5.sp),
                    color = LumoColors.OnDarkMuted,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        }
    }
}

/** `.item` with its cyan `.ic`. */
@Composable
private fun MenuItem(icon: String, label: String, focusRequester: FocusRequester?, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .lumoTvControlFocus(focused, shape = ITEM_SHAPE, rest = LumoColors.Surface, scale = LumoFocus.RowScale)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .heightIn(min = 38.dp)
            .padding(horizontal = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = icon,
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
            color = if (focused) LumoColors.OnAccent else LumoColors.Accent,
            modifier = Modifier.width(17.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 12.sp),
            color = lumoTvOnControl(focused, LumoColors.OnDark),
            maxLines = 1,
        )
    }
}

/** `.panel`: 640 px on the canvas. */
private val MENU_WIDTH = 320.dp
private val MENU_BACKGROUND = Color(0xFF16141D)
private val MENU_SCRIM = Color(0x99050408)
private val ITEM_SHAPE = RoundedCornerShape(10.dp)
private const val MENU_FOCUS_TRIES = 20
private const val MENU_FOCUS_RETRY_MILLIS = 50L
