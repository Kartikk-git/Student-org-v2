package com.kartik.studentorganizer.feature.organization

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CoPresent
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kartik.studentorganizer.core.designsystem.component.GlassIconButton
import com.kartik.studentorganizer.core.designsystem.component.pressScale
import com.kartik.studentorganizer.core.designsystem.theme.PortalPalette
import com.kartik.studentorganizer.core.designsystem.theme.organizerColors
import com.kartik.studentorganizer.core.model.OrganizationRole
import com.kartik.studentorganizer.core.util.rememberHaptics

/** One icon per portal; shared by login, waiting, blocked and shell surfaces. */
internal val OrganizationRole.icon: ImageVector
    get() = when (this) {
        OrganizationRole.STUDENT -> Icons.Rounded.School
        OrganizationRole.TEACHER -> Icons.Rounded.CoPresent
        OrganizationRole.ADMIN -> Icons.Rounded.AdminPanelSettings
    }

@Composable
internal fun portalPalette(role: OrganizationRole): PortalPalette {
    val colors = MaterialTheme.organizerColors
    return when (role) {
        OrganizationRole.STUDENT -> colors.studentPortal
        OrganizationRole.TEACHER -> colors.facultyPortal
        OrganizationRole.ADMIN -> colors.adminPortal
    }
}

/** Distinct circular mark for each portal (student warm-gold, faculty blue, admin plum). */
@Composable
internal fun PortalMark(
    role: OrganizationRole,
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
    iconSize: Dp = size * 0.5f,
) {
    val palette = portalPalette(role)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    listOf(palette.accent, palette.accent.copy(alpha = 0.72f))
                )
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = role.icon,
            contentDescription = null,
            tint = palette.onAccent,
            modifier = Modifier.size(iconSize),
        )
    }
}

/** Portal-coloured text field palette so each login screen carries its own accent. */
@Composable
internal fun portalFieldColors(role: OrganizationRole): TextFieldColors {
    val colors = MaterialTheme.organizerColors
    val palette = portalPalette(role)
    return OutlinedTextFieldDefaults.colors(
        focusedContainerColor = colors.glass,
        unfocusedContainerColor = colors.glass,
        disabledContainerColor = colors.glass,
        focusedBorderColor = palette.accent,
        unfocusedBorderColor = colors.glassBorder,
        disabledBorderColor = colors.glassBorder,
        cursorColor = palette.accent,
    )
}

/** Primary action painted with the portal's own accent instead of the app gradient. */
@Composable
internal fun PortalPrimaryButton(
    text: String,
    role: OrganizationRole,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
) {
    val palette = portalPalette(role)
    val haptics = rememberHaptics()
    val interaction = remember { MutableInteractionSource() }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .pressScale(interaction)
            .clip(RoundedCornerShape(16.dp))
            .background(palette.accent.copy(alpha = if (enabled) 1f else 0.45f))
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
            ) {
                haptics.confirm()
                onClick()
            }
            .padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = palette.onAccent.copy(alpha = if (enabled) 1f else 0.6f),
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            color = palette.onAccent.copy(alpha = if (enabled) 1f else 0.6f),
        )
    }
}

/** Small check bullet used on the mode and role choosers. */
@Composable
internal fun PortalBullet(
    text: String,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.Top) {
        Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = tint,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(16.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Back affordance shared by Organization sub-screens. */
@Composable
internal fun OrganizationBackButton(
    contentDescription: String,
    onClick: () -> Unit,
) {
    GlassIconButton(
        icon = Icons.AutoMirrored.Rounded.ArrowBack,
        contentDescription = contentDescription,
        onClick = onClick,
    )
}

/** Small letterspaced section label in the portal accent. */
@Composable
internal fun PortalEyebrow(
    text: String,
    role: OrganizationRole,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = portalPalette(role).accent,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier,
    )
}
