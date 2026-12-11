package com.drdisagree.teledrive.presentation.designsystem

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.arzhiva_brand_mark
import org.jetbrains.compose.resources.painterResource

/**
 * Official ARZHIVA Phoenix & Vault Folders emblem matching Android, Desktop & brand assets.
 */
@Composable
fun ArzhivaBrandMark(
    size: Dp = 36.dp,
    modifier: Modifier = Modifier
) {
    Image(
        painter = painterResource(Res.drawable.arzhiva_brand_mark),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = modifier.size(size)
    )
}
