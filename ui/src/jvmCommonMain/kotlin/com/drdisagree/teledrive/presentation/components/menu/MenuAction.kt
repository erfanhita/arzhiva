package com.drdisagree.teledrive.presentation.components.menu

import androidx.compose.ui.graphics.vector.ImageVector

/**
 * An action with [children] opens them in place of the current level instead of running [onClick].
 */
data class MenuAction(
    val label: String,
    val icon: ImageVector? = null,
    val children: List<MenuAction> = emptyList(),
    val destructive: Boolean = false,
    val emphasized: Boolean = false,
    val onClick: () -> Unit = {}
)
