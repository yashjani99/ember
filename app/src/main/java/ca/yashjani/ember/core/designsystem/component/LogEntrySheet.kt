package ca.yashjani.ember.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import ca.yashjani.ember.core.designsystem.theme.Spacing

/** Bottom sheet shell for entering a log value (weight, glucose, blood pressure) or editing a fast. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogEntrySheet(
    title: String,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    saveEnabled: Boolean,
    saveLabel: String = "Save",
    content: @Composable ColumnScope.() -> Unit
) {
    val state = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .navigationBarsPadding()
                    .padding(horizontal = Spacing.xl, vertical = Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg)
        ) {
            Text(title, style = MaterialTheme.typography.headlineSmall)
            content()
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                PrimaryButton("Cancel", onDismiss, Modifier.weight(1f), variant = ButtonVariant.Quiet)
                PrimaryButton(saveLabel, onSave, Modifier.weight(1f), enabled = saveEnabled)
            }
        }
    }
}
