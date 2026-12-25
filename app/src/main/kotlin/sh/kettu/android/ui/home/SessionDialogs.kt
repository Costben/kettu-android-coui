package sh.kettu.android.ui.home

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import sh.kettu.android.app.KettuStrings
import sh.kettu.android.ui.common.KeptPart
import sh.kettu.android.ui.common.KettuCouiDialog
import sh.kettu.android.ui.common.KettuDialogTextField
import sh.kettu.android.ui.common.rememberKeptState
import sh.kettu.kit.model.TaskSummary

/**
 * Asks for the new title of the session [id], which has [title] now; an empty one gives the naming
 * back to the agent. Put it in a [KeptPart], where the text typed so far is kept.
 */
@Composable
internal fun RenameSessionDialog(id: String, title: String?, onRename: (String) -> Unit, onDismiss: () -> Unit) {
    var text by rememberKeptState("title:$id") { title.orEmpty() }
    val focus = remember { FocusRequester() }
    KettuCouiDialog(
        onDismissRequest = onDismiss,
        title = KettuStrings.t("Rename session"),
        confirmLabel = KettuStrings.t("Rename"),
        onConfirm = { onRename(text.trim()) },
        dismissLabel = KettuStrings.t("Cancel"),
        onDismissAction = onDismiss,
    ) {
        KettuDialogTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.focusRequester(focus),
            placeholder = KettuStrings.t("Title"),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onRename(text.trim()) }),
        )
        // The keyboard belongs to the dialog's own window.
        val keyboard = LocalSoftwareKeyboardController.current
        LaunchedEffect(Unit) {
            withFrameNanos { }
            focus.requestFocus()
            keyboard?.show()
        }
    }
}

/** Asks before a session is deleted, which goes from the computer for good. */
@Composable
internal fun DeleteSessionDialog(title: String, computer: String, onDelete: () -> Unit, onDismiss: () -> Unit) = DeleteDialog(
    title = KettuStrings.t("Delete this session?"),
    text = KettuStrings.tf("“%@” and its conversation are deleted on %@.", title, computer),
    onDelete = onDelete,
    onDismiss = onDismiss,
)

/** Asks before a task is deleted, which goes with the sessions of its steps. */
@Composable
internal fun DeleteTaskDialog(task: TaskSummary, onDelete: () -> Unit, onDismiss: () -> Unit) = DeleteDialog(
    title = KettuStrings.tf("Delete “%@”?", task.title),
    text = KettuStrings.t("The task and its steps' sessions can't be restored. Archive keeps them."),
    onDelete = onDelete,
    onDismiss = onDismiss,
)

@Composable
private fun DeleteDialog(title: String, text: String, onDelete: () -> Unit, onDismiss: () -> Unit) {
    KettuCouiDialog(
        onDismissRequest = onDismiss,
        title = title,
        message = text,
        confirmLabel = KettuStrings.t("Delete"),
        confirmDestructive = true,
        onConfirm = onDelete,
        dismissLabel = KettuStrings.t("Cancel"),
        onDismissAction = onDismiss,
    )
}
