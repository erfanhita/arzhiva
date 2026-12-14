package com.arzhiva.presentation.components.collection

import androidx.compose.runtime.Composable

internal data class GroupedListItem(
    val visible: Boolean,
    val content: @Composable () -> Unit
)
