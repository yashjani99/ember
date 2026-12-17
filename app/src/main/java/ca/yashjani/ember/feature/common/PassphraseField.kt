package ca.yashjani.ember.feature.common

import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier

/** Masked passphrase input built on the secure text field (no plain-text copy kept in a String state). */
@Composable
fun PassphraseField(label: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val state = rememberTextFieldState()
    LaunchedEffect(state) { snapshotFlow { state.text.toString() }.collect(onValueChange) }
    OutlinedSecureTextField(state = state, label = { Text(label) }, modifier = modifier)
}
