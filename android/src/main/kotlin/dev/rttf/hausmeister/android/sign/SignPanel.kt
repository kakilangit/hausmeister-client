package dev.rttf.hausmeister.android.sign

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.rttf.hausmeister.android.R
import dev.rttf.hausmeister.android.ui.theme.LocalPalette
import dev.rttf.hausmeister.android.ui.theme.Sizes
import dev.rttf.hausmeister.core.CommandAction
import dev.rttf.hausmeister.core.visible

/** The buttons under [plan], the step they lead to, and what came of it. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SignPanel(
    plan: Answerable,
    state: SignState,
    model: SignViewModel,
) {
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(Sizes.gapMedium)) {
        val verdict = state as? Verdict
        // A step taken on another revision than the one shown is not offered.
        val step = (state as? SignState.Step)?.takeIf { it.plan.digest == plan.digest }
        if (verdict != null) Told(verdict)
        if (state == SignState.Sending) {
            LoadingIndicator()
        } else if (step != null) {
            Step(step, model)
        } else if (verdict == null || verdict.words != null) {
            Choices(plan, model)
        }
    }
}

@Composable
private fun Choices(
    plan: Answerable,
    model: SignViewModel,
) {
    val title = visible(plan.title)
    Wide(stringResource(R.string.sign_approve, title)) { model.ask(plan, CommandAction.Approve) }
    Wide(stringResource(R.string.sign_changes, title)) { model.ask(plan, CommandAction.Changes) }
    val colors = MaterialTheme.colorScheme
    Wide(
        stringResource(R.string.sign_deny, title),
        colors = ButtonDefaults.buttonColors(containerColor = colors.error, contentColor = colors.onError),
    ) { model.ask(plan, CommandAction.Deny) }
}

@Composable
private fun Step(
    step: SignState.Step,
    model: SignViewModel,
) {
    val title = visible(step.plan.title)
    val sendLabel =
        when (step.action) {
            CommandAction.Changes -> {
                TextBox(step, stringResource(R.string.sign_text_label, title), model)
                R.string.sign_send
            }

            CommandAction.Deny -> {
                TextBox(step, stringResource(R.string.sign_deny_label, title), model)
                R.string.sign_deny_yes
            }

            CommandAction.Approve,
            CommandAction.Idea,
            CommandAction.First,
            CommandAction.Hold,
            CommandAction.Release,
            -> {
                Text(stringResource(R.string.sign_confirm, title), style = MaterialTheme.typography.titleMedium)
                R.string.sign_confirm_yes
            }
        }
    Wide(stringResource(sendLabel), step.ready, onClick = model::send)
    TextButton(model::back, Modifier.heightIn(min = Sizes.controlHeight)) {
        Text(stringResource(R.string.sign_back))
    }
}

/** Where the text of [step] is written. */
@Composable
private fun TextBox(
    step: SignState.Step,
    label: String,
    model: SignViewModel,
) {
    OutlinedTextField(
        value = step.text,
        onValueChange = model::write,
        label = { Text(label) },
        isError = step.text.isNotEmpty() && !step.ready,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun Told(verdict: Verdict) {
    val words = verdict.words?.let { stringResource(it, verdict.status, verdict.said) } ?: verdict.said
    val colors = MaterialTheme.colorScheme
    Text(words, color = if (verdict.words == null) LocalPalette.current.ok else colors.error)
}

@Composable
private fun Wide(
    text: String,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    onClick: () -> Unit,
) {
    val size = Modifier.fillMaxWidth().heightIn(min = Sizes.controlHeight)
    Button(onClick, size, enabled, colors = colors) { Text(text) }
}
