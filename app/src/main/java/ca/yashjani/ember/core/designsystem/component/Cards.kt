package ca.yashjani.ember.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ca.yashjani.ember.R
import ca.yashjani.ember.core.designsystem.theme.EmberTheme
import ca.yashjani.ember.core.designsystem.theme.Fredoka
import ca.yashjani.ember.core.designsystem.theme.Spacing

enum class StageCardState { Locked, Reached, Current }

/** A fasting stage card (plan §5): hour marker, headline, summary, optional expandable "Go deeper". */
@Composable
fun StageCard(
    number: Int,
    hourLabel: String,
    title: String,
    headline: String,
    summary: String,
    @DrawableRes illustration: Int,
    state: StageCardState,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    expanded: Boolean = false,
    expandedContent: @Composable ColumnScope.() -> Unit = {}
) {
    val scheme = MaterialTheme.colorScheme
    val locked = state == StageCardState.Locked
    val container = if (state == StageCardState.Current) scheme.primaryContainer else scheme.surfaceContainerLow
    val stateText =
        when (state) {
            StageCardState.Locked -> "Locked"
            StageCardState.Reached -> "Reached"
            StageCardState.Current -> "You are here"
        }
    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .semantics { stateDescription = stateText }
                .then(
                    if (state == StageCardState.Current) {
                        Modifier.border(
                            2.dp,
                            Brush.horizontalGradient(EmberTheme.colors.ringGradient),
                            MaterialTheme.shapes.large
                        )
                    } else {
                        Modifier
                    }
                ),
        shape = MaterialTheme.shapes.large,
        color = container,
        onClick = onClick ?: {},
        enabled = onClick != null
    ) {
        Column(Modifier.animateContentSize().padding(Spacing.lg)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(72.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(scheme.surfaceContainerLowest),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(illustration),
                        contentDescription = null,
                        modifier = Modifier.size(64.dp).alpha(if (locked) 0.35f else 1f),
                        colorFilter = if (locked) ColorFilter.tint(EmberTheme.colors.locked) else null
                    )
                }
                Spacer(Modifier.width(Spacing.md))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "STAGE $number · $hourLabel",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (state ==
                                StageCardState.Current
                            ) {
                                scheme.onPrimaryContainer
                            } else {
                                scheme.onSurfaceVariant
                            }
                        )
                        if (locked) {
                            Spacer(Modifier.width(Spacing.xs))
                            Image(
                                painterResource(R.drawable.ic_lock),
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                colorFilter = ColorFilter.tint(scheme.onSurfaceVariant)
                            )
                        }
                    }
                    Text(
                        text = headline,
                        style = MaterialTheme.typography.titleLarge,
                        color = if (state == StageCardState.Current) scheme.onPrimaryContainer else scheme.onSurface
                    )
                    Text(title, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.size(Spacing.md))
            Text(
                text = summary,
                style = MaterialTheme.typography.bodyMedium,
                color = if (state == StageCardState.Current) scheme.onPrimaryContainer else scheme.onSurface
            )
            AnimatedVisibility(visible = expanded) {
                Column(Modifier.padding(top = Spacing.md), content = expandedContent)
            }
        }
    }
}

/** A badge medallion. Locked badges are greyed but still readable, so goals stay visible. */
@Composable
fun BadgeTile(
    symbol: String,
    title: String,
    description: String,
    unlocked: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val scheme = MaterialTheme.colorScheme
    val colors = EmberTheme.colors
    Column(
        modifier =
            modifier
                .width(104.dp)
                .clip(MaterialTheme.shapes.medium)
                .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
                .semantics { stateDescription = if (unlocked) "Unlocked" else "Locked" }
                .padding(Spacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(
                    if (unlocked) {
                        Brush.linearGradient(
                            colors.ringGradient
                        )
                    } else {
                        Brush.linearGradient(
                            listOf(scheme.surfaceContainerHigh, scheme.surfaceContainerHighest)
                        )
                    }
                ).border(3.dp, if (unlocked) scheme.surfaceContainerLowest else scheme.outlineVariant, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = symbol,
                fontFamily = Fredoka,
                fontWeight = FontWeight.Bold,
                fontSize = if (symbol.length > 3) 16.sp else 22.sp,
                color = if (unlocked) EmberTheme.colors.onButtonGradient else scheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.size(Spacing.xs))
        Text(
            title,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            color = if (unlocked) scheme.onSurface else scheme.onSurfaceVariant
        )
        Text(
            description,
            style = MaterialTheme.typography.labelSmall,
            textAlign = TextAlign.Center,
            color = scheme.onSurfaceVariant
        )
    }
}

/** Small stat block: big value + label. */
@Composable
fun StatChip(value: String, label: String, modifier: Modifier = Modifier, accent: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier =
            modifier
                .clip(MaterialTheme.shapes.medium)
                .background(if (accent) scheme.secondaryContainer else scheme.surfaceContainer)
                .padding(horizontal = Spacing.lg, vertical = Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.xxs)
    ) {
        Text(
            value,
            style = MaterialTheme.typography.headlineSmall,
            color = if (accent) scheme.onSecondaryContainer else scheme.onSurface
        )
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = if (accent) scheme.onSecondaryContainer else scheme.onSurfaceVariant
        )
    }
}

/** Friendly illustrated empty state for history, logs and charts. */
@Composable
fun EmptyState(
    @DrawableRes illustration: Int,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        Image(painterResource(illustration), contentDescription = null, modifier = Modifier.size(140.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (action != null) {
            Spacer(Modifier.size(Spacing.sm))
            action()
        }
    }
}

/** Section heading used across screens. */
@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge,
        modifier = modifier.padding(top = Spacing.lg, bottom = Spacing.sm)
    )
}
