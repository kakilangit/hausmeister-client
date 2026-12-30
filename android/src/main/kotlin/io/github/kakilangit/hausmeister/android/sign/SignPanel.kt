package io.github.kakilangit.hausmeister.android.sign

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.kakilangit.hausmeister.android.R
import io.github.kakilangit.hausmeister.android.ui.theme.LocalPalette
import io.github.kakilangit.hausmeister.android.ui.theme.Sizes
import io.github.kakilangit.hausmeister.core.CommandAction
import io.github.kakilangit.hausmeister.core.Plan
import io.github.kakilangit.hausmeister.core.visible

/** The buttons under [plan], the step they lead to, and what came of it. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SignPanel(
    plan: Plan,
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
    plan: Plan,
    model: SignViewModel,
) {
    val title = visible(plan.title)
    Wide(stringResource(R.string.sign_approve, title)) { model.ask(plan, CommandAction.Approve) }
    Wide(stringResource(R.string.sign_changes, title)) { model.ask(plan, CommandAction.Changes) }
}

@Composable
private fun Step(
    step: SignState.Step,
    model: SignViewModel,
) {
    val title = visible(step.plan.title)
    val changes = step.action == CommandAction.Changes
    if (changes) {
        OutlinedTextField(
            value = step.text,
            onValueChange = model::write,
            label = { Text(stringResource(R.string.sign_text_label, title)) },
            isError = step.text.isNotEmpty() && !step.ready,
            modifier = Modifier.fillMaxWidth(),
        )
    } else {
        Text(stringResource(R.string.sign_confirm, title), style = MaterialTheme.typography.titleMedium)
    }
    val send = if (changes) R.string.sign_send else R.string.sign_confirm_yes
    Wide(stringResource(send), step.ready, model::send)
    TextButton(model::back, Modifier.heightIn(min = Sizes.controlHeight)) {
        Text(stringResource(R.string.sign_back))
    }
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
    onClick: () -> Unit,
) {
    Button(onClick, Modifier.fillMaxWidth().heightIn(min = Sizes.controlHeight), enabled) { Text(text) }
}
