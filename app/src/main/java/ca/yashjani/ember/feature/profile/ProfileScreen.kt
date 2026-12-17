package ca.yashjani.ember.feature.profile

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import ca.yashjani.ember.core.designsystem.component.ButtonVariant
import ca.yashjani.ember.core.designsystem.component.PrimaryButton
import ca.yashjani.ember.core.designsystem.theme.Spacing

@Composable
fun ProfileScreen(onOpenDesignSystem: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(Spacing.lg)) {
        PrimaryButton("Design system preview", onOpenDesignSystem, variant = ButtonVariant.Secondary)
    }
}
