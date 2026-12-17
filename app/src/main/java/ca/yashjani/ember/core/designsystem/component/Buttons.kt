package ca.yashjani.ember.core.designsystem.component

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ca.yashjani.ember.core.designsystem.theme.EmberTheme
import ca.yashjani.ember.core.designsystem.theme.Fredoka

enum class ButtonVariant { Primary, Secondary, Quiet, Danger }

/** Chunky pill button with a springy press (plan §7). Text is 18sp bold so it counts as large text. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ButtonVariant = ButtonVariant.Primary,
    enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val reduceMotion = EmberTheme.reduceMotion
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduceMotion) 0.94f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "press"
    )
    val colors = EmberTheme.colors
    val scheme = MaterialTheme.colorScheme
    val (background, content) =
        when (variant) {
            ButtonVariant.Primary -> Brush.horizontalGradient(colors.buttonGradient) to colors.onButtonGradient

            ButtonVariant.Secondary -> Brush.linearGradient(listOf(scheme.primaryContainer, scheme.primaryContainer)) to
                scheme.onPrimaryContainer

            ButtonVariant.Quiet -> Brush.linearGradient(listOf(Color.Transparent, Color.Transparent)) to scheme.primary

            ButtonVariant.Danger -> Brush.linearGradient(listOf(scheme.errorContainer, scheme.errorContainer)) to
                scheme.onErrorContainer
        }
    Row(
        modifier =
            modifier
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    alpha = if (enabled) 1f else 0.45f
                }.defaultMinSize(minHeight = 56.dp)
                .clip(CircleShape)
                .background(background)
                .then(
                    if (variant ==
                        ButtonVariant.Quiet
                    ) {
                        Modifier.border(1.5.dp, scheme.outlineVariant, CircleShape)
                    } else {
                        Modifier
                    }
                ).clickable(
                    interactionSource = interaction,
                    indication = ripple(),
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick
                ).padding(horizontal = 28.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        leading?.invoke()
        Text(
            text = text,
            color = content,
            fontFamily = Fredoka,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp
        )
    }
}
