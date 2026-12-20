package com.arzhiva.presentation.components.status

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.arzhiva.presentation.designsystem.LocalArzhivaPalette
import com.arzhiva.presentation.platform.system.LocalPlatformCapabilities

/** A plain container without touch: the drag gesture fights mouse wheel scrolling on desktop. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RefreshableContent(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    if (LocalPlatformCapabilities.current.supportsPullToRefresh) {
        val palette = LocalArzhivaPalette.current
        val refreshState = rememberPullToRefreshState()
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            state = refreshState,
            indicator = {
                PullToRefreshDefaults.Indicator(
                    state = refreshState,
                    isRefreshing = isRefreshing,
                    containerColor = palette.surfaceElevated,
                    color = palette.accentPrimary,
                    modifier = Modifier.align(Alignment.TopCenter)
                )
            },
            modifier = modifier
        ) {
            content()
        }
    } else {
        Box(modifier = modifier) {
            content()
        }
    }
}
