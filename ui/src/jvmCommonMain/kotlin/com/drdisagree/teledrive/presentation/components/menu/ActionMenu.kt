package com.drdisagree.teledrive.presentation.components.menu

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.presentation.components.pointer.FocusRingHost
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassSheetSurface
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaMotion
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaViewportClass
import com.drdisagree.teledrive.presentation.designsystem.LocalArzhivaPalette
import com.drdisagree.teledrive.presentation.designsystem.arzhivaPressScale
import com.drdisagree.teledrive.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.drdisagree.teledrive.presentation.designsystem.icons.automirrored.filled.ArrowBack
import com.drdisagree.teledrive.presentation.designsystem.icons.automirrored.filled.KeyboardArrowRight
import com.drdisagree.teledrive.presentation.designsystem.rememberArzhivaViewportClass
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

/**
 * Adaptive ARZHIVA action menu:
 * - On compact mobile viewports: renders as a thumb-friendly frosted bottom sheet.
 * - On desktop & wide viewports: renders as a calibrated glass popover with tinted icon pills,
 *   hover highlights, and clear separation for destructive actions.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActionMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    actions: List<MenuAction>,
    modifier: Modifier = Modifier
) {
    val stack = remember { mutableStateListOf<MenuAction>() }
    val palette = LocalArzhivaPalette.current
    val isCompact = rememberArzhivaViewportClass() == ArzhivaViewportClass.COMPACT

    LaunchedEffect(expanded) {
        if (!expanded) {
            delay(RESET_DELAY_MS.milliseconds)
            stack.clear()
        }
    }

    val parent = stack.lastOrNull()
    val visibleActions = parent?.children ?: actions

    if (isCompact) {
        if (expanded && visibleActions.isNotEmpty()) {
            ModalBottomSheet(
                onDismissRequest = onDismissRequest,
                containerColor = Color.Transparent,
                dragHandle = null
            ) {
                ArzhivaGlassSheetSurface {
                    ActionMenuContent(
                        parent = parent,
                        actions = visibleActions,
                        isSheet = true,
                        onNavigateBack = { if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex) },
                        onSelect = { action ->
                            if (action.children.isEmpty()) {
                                action.onClick()
                                onDismissRequest()
                            } else {
                                stack.add(action)
                            }
                        }
                    )
                }
            }
        }
        return
    }

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        offset = EDGE_INSET,
        shape = RoundedCornerShape(18.dp),
        containerColor = palette.surfaceElevated,
        tonalElevation = 0.dp,
        shadowElevation = 20.dp,
        border = BorderStroke(1.dp, palette.borderStrong),
        modifier = modifier.widthIn(min = 240.dp, max = 312.dp)
    ) {
        FocusRingHost {
            ActionMenuContent(
                parent = parent,
                actions = visibleActions,
                isSheet = false,
                onNavigateBack = { if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex) },
                onSelect = { action ->
                    if (action.children.isEmpty()) {
                        action.onClick()
                        onDismissRequest()
                    } else {
                        stack.add(action)
                    }
                }
            )
        }
    }
}

@Composable
private fun ActionMenuContent(
    parent: MenuAction?,
    actions: List<MenuAction>,
    isSheet: Boolean,
    onNavigateBack: () -> Unit,
    onSelect: (MenuAction) -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val scrollState = rememberScrollState()

    AnimatedContent(
        targetState = parent?.label to actions,
        transitionSpec = {
            fadeIn(ArzhivaMotion.microTween()) togetherWith fadeOut(ArzhivaMotion.microTween())
        },
        label = "actionMenuLevel"
    ) { (parentLabel, levelActions) ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = if (isSheet) 460.dp else 420.dp)
                .verticalScroll(scrollState)
                .padding(
                    horizontal = if (isSheet) 0.dp else 8.dp,
                    vertical = if (isSheet) 4.dp else 6.dp
                ),
            verticalArrangement = Arrangement.spacedBy(if (isSheet) 4.dp else 2.dp)
        ) {
            if (parentLabel != null) {
                ActionMenuRow(
                    label = parentLabel,
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    hasChildren = false,
                    isDestructive = false,
                    isEmphasized = false,
                    isHeaderBack = true,
                    isSheet = isSheet,
                    onClick = onNavigateBack
                )
                HorizontalDivider(
                    modifier = Modifier.padding(
                        horizontal = if (isSheet) 4.dp else 8.dp,
                        vertical = 4.dp
                    ),
                    color = palette.borderHairline
                )
            }

            levelActions.forEachIndexed { index, action ->
                val isDestructive = action.isDestructiveAction()
                val prevDestructive = index > 0 && levelActions[index - 1].isDestructiveAction()
                if (isDestructive && index > 0 && !prevDestructive) {
                    HorizontalDivider(
                        modifier = Modifier.padding(
                            horizontal = if (isSheet) 4.dp else 8.dp,
                            vertical = 4.dp
                        ),
                        color = palette.borderHairline
                    )
                }

                ActionMenuRow(
                    label = action.label,
                    icon = action.icon,
                    hasChildren = action.children.isNotEmpty(),
                    isDestructive = isDestructive,
                    isEmphasized = action.isEmphasizedAction(),
                    isHeaderBack = false,
                    isSheet = isSheet,
                    onClick = { onSelect(action) }
                )
            }

            if (isSheet) {
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

@Composable
private fun ActionMenuRow(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    hasChildren: Boolean,
    isDestructive: Boolean,
    isEmphasized: Boolean,
    isHeaderBack: Boolean,
    isSheet: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()

    val rowHeight: Dp = if (isSheet) 52.dp else 44.dp
    val badgeSize: Dp = if (isSheet) 36.dp else 30.dp
    val iconSize: Dp = if (isSheet) 19.dp else 17.dp
    val rowShape = RoundedCornerShape(if (isSheet) 14.dp else 12.dp)

    val rowBackground = when {
        hovered && isDestructive -> palette.statusDangerSubtle
        hovered && isEmphasized -> palette.accentSubtle
        hovered -> palette.surfaceOverlay
        isSheet && isEmphasized -> palette.accentSubtle.copy(alpha = 0.45f)
        else -> Color.Transparent
    }

    val badgeContainer = when {
        isDestructive -> palette.statusDangerSubtle
        isEmphasized -> palette.accentSubtle
        isHeaderBack -> palette.surfaceOverlay
        else -> palette.surfaceOverlay.copy(alpha = if (palette.isDark) 0.9f else 0.85f)
    }

    val iconTint = when {
        isDestructive -> palette.statusDanger
        isEmphasized -> palette.accentPrimary
        isHeaderBack -> palette.inkSecondary
        else -> palette.inkPrimary
    }

    val labelColor = when {
        isDestructive -> palette.statusDanger
        isEmphasized -> palette.accentPrimary
        isHeaderBack -> palette.inkSecondary
        else -> palette.inkPrimary
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = rowHeight)
            .arzhivaPressScale(interactionSource, pressedScale = 0.985f)
            .clip(rowShape)
            .background(rowBackground, rowShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = if (isSheet) 12.dp else 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(badgeSize)
                    .clip(RoundedCornerShape(if (isSheet) 11.dp else 9.dp))
                    .background(badgeContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(iconSize)
                )
            }
        }

        Text(
            text = label,
            style = if (isSheet) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            fontWeight = when {
                isHeaderBack -> FontWeight.SemiBold
                isEmphasized || isDestructive -> FontWeight.SemiBold
                else -> FontWeight.Medium
            },
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        if (hasChildren) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = palette.inkTertiary,
                modifier = Modifier.size(CHEVRON_SIZE)
            )
        }
    }
}

private fun MenuAction.isDestructiveAction(): Boolean {
    if (destructive) return true
    val lower = label.lowercase()
    return lower.contains("delete") ||
        lower.contains("trash") ||
        lower.contains("remove") ||
        lower.contains("disconnect") ||
        lower.contains("clear all")
}

private fun MenuAction.isEmphasizedAction(): Boolean {
    if (emphasized) return true
    val lower = label.lowercase()
    return lower.startsWith("upload to") ||
        lower.startsWith("copy to") ||
        lower.startsWith("add cloud")
}

// Pulls the popup inward from the top bar edge; DropdownMenu mirrors it for RTL, so do not negate it.
private val EDGE_INSET = DpOffset(x = (-8).dp, y = 4.dp)
private val CHEVRON_SIZE = 18.dp
private const val RESET_DELAY_MS = 200L
