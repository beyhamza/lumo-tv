package tv.lumo.android.feature.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import kotlinx.coroutines.delay
import tv.lumo.android.core.designsystem.component.LumoTvLinkCode
import tv.lumo.android.core.designsystem.component.LumoTvSpinner
import tv.lumo.android.core.designsystem.component.LumoTvStateLink
import tv.lumo.android.core.designsystem.component.LumoWordmark
import tv.lumo.android.core.designsystem.theme.LumoColors
import tv.lumo.android.core.designsystem.theme.LumoTvShapes
import tv.lumo.android.core.designsystem.theme.LumoTvSpacing
import tv.lumo.android.core.designsystem.tv.tvOverscan

/**
 * Activating this television from a phone (US-05), laid out as the prototype's
 * activation journey (S21-04, `parcours/activation.js`): the mark, a headline, the
 * three steps, the code in eight cells, how long it stays valid, and the QR on the
 * right.
 *
 * <h2>Nothing on this screen is typed, and nothing on it is focusable</h2>
 *
 * The canvas draws an « Actualiser le code » button; it is deliberately not
 * built. There is no control here: the code and the QR are read, the approving
 * happens on a phone, and the set moves on by itself when it does — including
 * when the code expires, since a new one is requested without anybody pressing
 * anything. A button that only did what already happens would be a thing to
 * press for no reason, on a screen whose whole argument is that a remote control
 * is the wrong instrument (docs/design/tv-focus-map.md).
 *
 * The rail is hidden while signed out, so `BACK` remains what it always is on a
 * television: the way out of the application.
 *
 * <h2>Everything is very large, and that is a requirement</h2>
 *
 * This is read from three metres, quite possibly by somebody standing up with a
 * phone in one hand. The code is the biggest thing on the panel, one character
 * per cell in a monospaced face so that `0` and `O` cannot be confused; the QR
 * is next.
 *
 * <h2>The QR carries the whole address</h2>
 *
 * `verification_uri_complete` — the one with `?code=…` already in it — so the
 * nominal path involves no typing at all. The short address and the code are
 * there for the phone that will not scan, which is the fallback rather than the
 * plan.
 */
@Composable
fun AuthTvScreen(
    modifier: Modifier = Modifier,
    viewModel: ActivationViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(LumoColors.Ink)
            .tvOverscan(),
        contentAlignment = Alignment.Center,
    ) {
        when (val step = state.step) {
            ActivationStep.Loading -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(LumoTvSpacing.md),
            ) {
                LumoTvSpinner(size = 28.dp)
                Text(
                    text = stringResource(R.string.feature_auth_tv_preparing),
                    style = MaterialTheme.typography.titleLarge,
                    color = LumoColors.OnDarkMuted,
                )
            }

            is ActivationStep.Waiting -> {
                // The first code of this visit: any other one has replaced it.
                val firstCode = rememberSaveable { step.userCode }
                Waiting(step, renewed = step.userCode != firstCode)
            }

            ActivationStep.Denied -> Message(
                title = stringResource(R.string.feature_auth_tv_denied_title),
                body = stringResource(R.string.feature_auth_tv_denied_body),
            )

            ActivationStep.Unavailable -> Message(
                title = stringResource(R.string.feature_auth_tv_unavailable_title),
                body = stringResource(R.string.feature_auth_tv_unavailable_body),
            )
        }
    }
}

@Composable
private fun Waiting(step: ActivationStep.Waiting, renewed: Boolean) {
    Row(
        // `.act { padding: 0 160px; gap: 120px }`, over the overscan already paid.
        modifier = Modifier.padding(horizontal = SIDE_MARGIN),
        horizontalArrangement = Arrangement.spacedBy(60.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            // Weighted, so the QR is measured first and the text takes what is
            // left: without it the column claims the whole width of a 1080p
            // panel and pushes the QR off the edge, under a sentence that says
            // to scan it.
            modifier = Modifier.weight(1f),
        ) {
            LumoWordmark(height = 22.dp)
            Spacer(Modifier.height(24.dp))
            Text(
                text = stringResource(R.string.feature_auth_tv_headline),
                style = MaterialTheme.typography.displayMedium,
                color = LumoColors.OnDark,
            )
            Spacer(Modifier.height(18.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Step(1, scanStep(step.verificationUri))
                Step(2, AnnotatedString(stringResource(R.string.feature_auth_tv_step_sign_in)))
                Step(3, AnnotatedString(stringResource(R.string.feature_auth_tv_step_check)))
            }
            Spacer(Modifier.height(22.dp))
            CodeCells(step.userCode)
            Spacer(Modifier.height(11.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Expiry(step.expiresAtMillis)
                if (renewed) NewCode()
            }
        }

        LumoTvLinkCode(
            LumoTvStateLink(
                url = step.verificationUriComplete,
                caption = stringResource(R.string.feature_auth_tv_qr_caption),
            ),
        )
    }
}

/** The first step names the address, in the accent and a monospaced face: it may have to be typed. */
@Composable
private fun scanStep(verificationUri: String): AnnotatedString {
    // What somebody types: a browser adds the scheme.
    val address = verificationUri.substringAfter("://")
    val text = stringResource(R.string.feature_auth_tv_step_scan, address)
    val start = text.indexOf(address)
    return buildAnnotatedString {
        append(text)
        if (start >= 0) {
            addStyle(
                SpanStyle(color = LumoColors.Accent, fontFamily = FontFamily.Monospace),
                start,
                start + address.length,
            )
        }
    }
}

/** `.act-steps li`: a numbered disc and one sentence. */
@Composable
private fun Step(number: Int, text: AnnotatedString) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .background(LumoColors.SurfaceRaised, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = number.toString(),
                style = MaterialTheme.typography.titleSmall,
                color = LumoColors.OnDark,
            )
        }
        Text(text = text, style = MaterialTheme.typography.bodyLarge, color = LumoColors.OnDark)
    }
}

/**
 * `.renew`: the code has replaced itself. Said because somebody may be halfway
 * through typing the previous one.
 */
@Composable
private fun NewCode() {
    Text(
        text = stringResource(R.string.feature_auth_tv_new_code),
        style = MaterialTheme.typography.labelMedium,
        color = LumoColors.Accent,
        modifier = Modifier
            .background(LumoColors.Accent.copy(alpha = 0.16f), LumoTvShapes.pill)
            .padding(horizontal = 7.dp, vertical = 2.dp),
    )
}

/**
 * One character per cell, a gap where the canvas draws its dash.
 *
 * Announced as a whole to a screen reader: a new code replaces this one with
 * nobody watching, and the announcement is what tells somebody the thing they
 * were about to type has just changed.
 */
@Composable
private fun CodeCells(userCode: String) {
    val spoken = userCode.chunked(4).joinToString(" ")

    Row(
        modifier = Modifier.semantics {
            liveRegion = LiveRegionMode.Polite
            contentDescription = spoken
        },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        userCode.forEachIndexed { index, char ->
            if (index == userCode.length / 2) {
                Box(
                    modifier = Modifier
                        .width(14.dp)
                        .height(3.dp)
                        .background(LumoColors.SurfaceRaised, LumoTvShapes.pill),
                )
            }
            // Eight cells, a dash and their gaps add up to 430 dp, of the 550 the
            // column has once the QR and the margins have taken theirs.
            Box(
                modifier = Modifier
                    .size(width = 46.dp, height = 58.dp)
                    .background(LumoColors.SurfaceRaised, LumoTvShapes.medium),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = char.toString(),
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Normal,
                    ),
                    color = LumoColors.OnDark,
                )
            }
        }
    }
}

/**
 * « Code valable encore 4:32 — il se renouvelle tout seul » — the second half is the
 * whole reassurance: nothing here needs the viewer when the clock runs out.
 */
@Composable
private fun Expiry(expiresAtMillis: Long) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(expiresAtMillis) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    val remaining = ((expiresAtMillis - now) / 1_000L).coerceAtLeast(0L)
    val clock = "%d:%02d".format(remaining / 60, remaining % 60)

    Text(
        text = stringResource(R.string.feature_auth_tv_expires, clock),
        style = MaterialTheme.typography.bodySmall,
        color = LumoColors.OnDarkMuted,
    )
}

/** `.act.center`: nothing to do here but read. */
@Composable
private fun Message(title: String, body: String) {
    Column(
        modifier = Modifier.widthIn(max = 550.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(LumoTvSpacing.md),
    ) {
        LumoWordmark(height = 22.dp)
        Spacer(modifier = Modifier.height(LumoTvSpacing.sm))
        Text(
            text = title,
            style = MaterialTheme.typography.displayMedium,
            color = LumoColors.OnDark,
            textAlign = TextAlign.Center,
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyLarge,
            color = LumoColors.OnDarkMuted,
            textAlign = TextAlign.Center,
        )
    }
}

/** The prototype's 80 dp of side margin, less the 48 of the overscan. */
private val SIDE_MARGIN = 32.dp
