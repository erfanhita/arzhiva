package com.drdisagree.teledrive.presentation.components.collection

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.presentation.designsystem.LocalArzhivaPalette
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassSurface
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassVariant
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSpacing

@Composable
fun GroupedList(
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 16.dp,
    content: GroupedListScope.() -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val items = GroupedListScope().apply(content).items
    val visibleIndices = items.mapIndexedNotNull { index, item ->
        index.takeIf { item.visible }
    }
    if (visibleIndices.isEmpty()) return
    val firstVisible = visibleIndices.first()

    ArzhivaGlassSurface(
        variant = ArzhivaGlassVariant.SOLID,
        shape = RoundedCornerShape(ArzhivaSpacing.RadiusCard),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            items.forEachIndexed { index, item ->
                AnimatedVisibility(
                    visible = item.visible,
                    enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) +
                        fadeIn(spring(stiffness = Spring.StiffnessMediumLow)),
                    exit = shrinkVertically(spring(stiffness = Spring.StiffnessMediumLow)) +
                        fadeOut()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (index > firstVisible) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .height(1.dp)
                                    .background(palette.borderHairline)
                            )
                        }
                        item.content()
                    }
                }
            }
        }
    }
}
