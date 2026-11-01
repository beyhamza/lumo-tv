package tv.lumo.android.feature.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import tv.lumo.android.core.designsystem.theme.LumoShapes
import tv.lumo.android.core.designsystem.theme.LumoSpacing

/**
 * The phone's counterpart of the site's banner (ADR 0016): it covers nothing, and
 * everything around it keeps working. The shell decides where it goes.
 *
 * Asked again each time the application comes back to the screen: terms are
 * published while nobody is looking, and a phone application stays open for days.
 */
@Composable
fun TermsBannerMobile(
    modifier: Modifier = Modifier,
    viewModel: TermsBannerViewModel = hiltViewModel(),
) {
    LifecycleStartEffect(viewModel) {
        viewModel.refresh()
        onStopOrDispose { viewModel.forget() }
    }

    val state by viewModel.state.collectAsStateWithLifecycle()
    if (state.versionToAccept == null) return

    val uriHandler = LocalUriHandler.current
    val termsUrl = TermsLink.urlOf(BuildConfig.ACTIVATION_URL, LocalConfiguration.current.locales[0]?.language)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = LumoSpacing.sm, vertical = LumoSpacing.sm)
            .clip(LumoShapes.large)
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = LumoSpacing.md, vertical = LumoSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(LumoSpacing.sm),
    ) {
        Text(
            text = stringResource(R.string.feature_auth_terms_banner_message),
            style = MaterialTheme.typography.bodyMedium,
        )

        state.failure?.let { failure ->
            Text(
                text = stringResource(
                    when (failure) {
                        TermsBannerFailure.Changed -> R.string.feature_auth_terms_banner_changed
                        TermsBannerFailure.NotSaved -> R.string.feature_auth_terms_banner_failed
                    },
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LumoSpacing.sm, Alignment.End),
        ) {
            if (termsUrl != null) {
                TextButton(onClick = { uriHandler.openUri(termsUrl) }) {
                    Text(
                        text = stringResource(R.string.feature_auth_read_terms),
                        color = mobileLinkColor(),
                    )
                }
            }
            Button(onClick = viewModel::accept, enabled = !state.accepting) {
                Text(stringResource(R.string.feature_auth_terms_banner_accept))
            }
        }
    }
}
