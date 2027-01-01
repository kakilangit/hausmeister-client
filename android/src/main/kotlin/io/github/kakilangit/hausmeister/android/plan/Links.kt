package io.github.kakilangit.hausmeister.android.plan

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.res.stringResource
import io.github.kakilangit.hausmeister.android.R
import io.github.kakilangit.hausmeister.android.items.rememberOpenUrl
import io.github.kakilangit.hausmeister.core.visible

/**
 * [content] in which no link opens by itself: a tap shows the address that would open and asks, and only an
 * `https://` address can be opened.
 */
@Composable
internal fun AskingFirst(content: @Composable () -> Unit) {
    var asked by rememberSaveable { mutableStateOf<String?>(null) }
    val open = rememberOpenUrl()
    val asking =
        remember {
            object : UriHandler {
                override fun openUri(uri: String) {
                    asked = uri
                }
            }
        }
    CompositionLocalProvider(LocalUriHandler provides asking, content = content)
    asked?.let { url ->
        val allowed = url.startsWith("https://")
        AlertDialog(
            onDismissRequest = { asked = null },
            title = { Text(stringResource(if (allowed) R.string.link_ask else R.string.link_not_https)) },
            text = { Text(visible(url), Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = {
                if (allowed) {
                    TextButton({
                        asked = null
                        open(url)
                    }) { Text(stringResource(R.string.open_link)) }
                }
            },
            dismissButton = { TextButton({ asked = null }) { Text(stringResource(R.string.link_cancel)) } },
        )
    }
}
