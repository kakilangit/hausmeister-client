package io.github.kakilangit.hausmeister.android.pairing

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kakilangit.hausmeister.android.EmptyScreen
import io.github.kakilangit.hausmeister.android.R
import io.github.kakilangit.hausmeister.android.ui.theme.Sizes
import io.github.kakilangit.hausmeister.core.visible

private const val MAX_LINK_TYPED = 4096
private const val MAX_CODE_TYPED = 64

/** What the owner can do on the screen. */
internal class PairingActions(
    val useLink: (String) -> Unit,
    val pair: (String) -> Unit,
    val useOtherLink: () -> Unit,
    val forget: () -> Unit,
)

/** The screen on [model], and [paired] once it is. Local network access is asked for at each "Pair". */
@Composable
internal fun PairingRoute(
    model: PairingViewModel,
    paired: @Composable (footer: @Composable () -> Unit) -> Unit,
) {
    val state by model.state.collectAsStateWithLifecycle()
    val localNetwork = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission(), model::pair)
    val actions =
        PairingActions(
            useLink = model::useLink,
            pair = { code ->
                model.enterCode(code)
                localNetwork.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
            },
            useOtherLink = model::useOtherLink,
            forget = model::forget,
        )
    PairingScreen(state, actions, paired)
}

@Composable
internal fun PairingScreen(
    state: PairingState,
    actions: PairingActions,
    paired: @Composable (footer: @Composable () -> Unit) -> Unit = { footer -> Page(footer) },
) {
    when (state) {
        PairingState.Loading -> {
            EmptyScreen()
        }

        is PairingState.NeedsLink -> {
            Page { LinkStep(state.failure, actions) }
        }

        is PairingState.NeedsCode -> {
            Page { CodeStep(state.failure, actions) }
        }

        PairingState.Pairing -> {
            Page {
                CircularProgressIndicator()
                Text(stringResource(R.string.pairing))
            }
        }

        is PairingState.Paired -> {
            paired { Column { PairedStep(state, actions) } }
        }
    }
}

@Composable
private fun Page(content: @Composable () -> Unit) {
    Scaffold { insets ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(insets)
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(Sizes.gapLarge),
            verticalArrangement = Arrangement.spacedBy(Sizes.gapMedium),
        ) { content() }
    }
}

@Composable
private fun LinkStep(
    failure: PairingFailure?,
    actions: PairingActions,
) {
    Text(stringResource(R.string.link_title), style = MaterialTheme.typography.titleLarge)
    Text(stringResource(R.string.link_help))
    Entry(R.string.link_label, R.string.link_continue, MAX_LINK_TYPED, failure, actions.useLink)
}

@Composable
private fun CodeStep(
    failure: PairingFailure?,
    actions: PairingActions,
) {
    Text(stringResource(R.string.code_title), style = MaterialTheme.typography.titleLarge)
    Text(stringResource(R.string.code_help))
    Entry(R.string.code_label, R.string.code_pair, MAX_CODE_TYPED, failure, actions.pair)
    TextButton(onClick = actions.useOtherLink) { Text(stringResource(R.string.code_other_link)) }
}

/** One field and its button. What is typed is a secret: it is not saved, nor learnt by the keyboard. */
@Composable
private fun Entry(
    label: Int,
    button: Int,
    limit: Int,
    failure: PairingFailure?,
    submit: (String) -> Unit,
) {
    // Keyed by the label, so what was typed in one step does not show up in the next.
    var typed by remember(label) { mutableStateOf("") }
    OutlinedTextField(
        value = typed,
        onValueChange = { typed = it.take(limit) },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(label)) },
        singleLine = true,
        isError = failure != null,
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password),
    )
    Failure(failure)
    Button(
        onClick = { submit(typed) },
        modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.controlHeight),
        enabled = typed.isNotBlank(),
    ) { Text(stringResource(button)) }
}

@Composable
private fun PairedStep(
    state: PairingState.Paired,
    actions: PairingActions,
) {
    Text(stringResource(R.string.paired_title), style = MaterialTheme.typography.titleLarge)
    // The name comes from the machine.
    Text(visible(state.name))
    Failure(state.failure)
    Button(
        onClick = actions.forget,
        modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.controlHeight),
    ) { Text(stringResource(R.string.paired_forget)) }
}

@Composable
private fun Failure(failure: PairingFailure?) {
    if (failure == null) return
    val words =
        if (failure is PairingFailure.Server) {
            stringResource(failure.words, failure.status)
        } else {
            stringResource(failure.words)
        }
    Text(words, color = MaterialTheme.colorScheme.error)
}
