package com.example.milkinsideabagofmilkphotoeditor.ui.editor

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.example.milkinsideabagofmilkphotoeditor.R
import com.example.milkinsideabagofmilkphotoeditor.data.preset.FilterPreset
import com.example.milkinsideabagofmilkphotoeditor.ui.theme.MilkTheme

/** Which preset dialog is open in the editor. */
sealed interface PresetDialog {
    /** Name a new configuration; [suggestedName] is pre-filled and selected. */
    data class Create(val suggestedName: String) : PresetDialog
    data class Options(val preset: FilterPreset) : PresetDialog
    data class Rename(val preset: FilterPreset) : PresetDialog
    data class ConfirmDelete(val preset: FilterPreset) : PresetDialog
}

@Composable
fun PresetDialogHost(
    dialog: PresetDialog?,
    onDialogChange: (PresetDialog?) -> Unit,
    actions: EditorActions,
) {
    val close = { onDialogChange(null) }
    when (dialog) {
        null -> Unit
        is PresetDialog.Create -> PresetNameDialog(
            title = stringResource(R.string.preset_save_title),
            initialName = dialog.suggestedName,
            help = stringResource(R.string.preset_save_help),
            onConfirm = { actions.savePreset(it); close() },
            onDismiss = close,
        )
        is PresetDialog.Rename -> PresetNameDialog(
            title = stringResource(R.string.preset_rename_title),
            initialName = dialog.preset.name,
            help = null,
            onConfirm = { actions.renamePreset(dialog.preset.id, it); close() },
            onDismiss = close,
        )
        is PresetDialog.Options -> MilkAlertDialog(
            title = dialog.preset.name,
            text = stringResource(R.string.preset_options_message),
            confirmLabel = stringResource(R.string.action_rename),
            onConfirm = { onDialogChange(PresetDialog.Rename(dialog.preset)) },
            dismissLabel = stringResource(R.string.action_delete),
            dismissIsDanger = true,
            onDismissButton = { onDialogChange(PresetDialog.ConfirmDelete(dialog.preset)) },
            onDismiss = close,
        )
        is PresetDialog.ConfirmDelete -> MilkAlertDialog(
            title = stringResource(R.string.preset_delete_title),
            text = stringResource(R.string.preset_delete_message, dialog.preset.name),
            confirmLabel = stringResource(R.string.action_delete),
            confirmIsDanger = true,
            onConfirm = { actions.deletePreset(dialog.preset.id); close() },
            dismissLabel = stringResource(R.string.action_cancel),
            onDismissButton = close,
            onDismiss = close,
        )
    }
}

@Composable
private fun PresetNameDialog(
    title: String,
    initialName: String,
    help: String?,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    // Whole name selected, so typing replaces the suggestion.
    var field by remember { mutableStateOf(TextFieldValue(initialName, TextRange(0, initialName.length))) }
    val clean = FilterPreset.cleanName(field.text)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = field,
                    onValueChange = { if (it.text.length <= FilterPreset.MAX_NAME_LENGTH) field = it },
                    label = { Text(stringResource(R.string.preset_name_label), style = MilkTheme.typography.caption) },
                    singleLine = true,
                    textStyle = MilkTheme.typography.body,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { clean?.let(onConfirm) }),
                    shape = MilkTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
                if (help != null) {
                    Spacer(Modifier.height(12.dp))
                    Text(help, style = MilkTheme.typography.caption, color = MilkTheme.colors.contentMuted)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { clean?.let(onConfirm) }, enabled = clean != null) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
        containerColor = MilkTheme.colors.surfaceHigh,
        shape = MilkTheme.shapes.large,
    )
}

@Composable
private fun MilkAlertDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    dismissLabel: String,
    onDismissButton: () -> Unit,
    onDismiss: () -> Unit,
    confirmIsDanger: Boolean = false,
    dismissIsDanger: Boolean = false,
) {
    val danger = MilkTheme.colors.danger
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                if (confirmIsDanger) Text(confirmLabel, color = danger) else Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissButton) {
                if (dismissIsDanger) Text(dismissLabel, color = danger) else Text(dismissLabel)
            }
        },
        containerColor = MilkTheme.colors.surfaceHigh,
        shape = MilkTheme.shapes.large,
    )
}
