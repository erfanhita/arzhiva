package com.drdisagree.teledrive.presentation.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import com.drdisagree.teledrive.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.CloudUpload
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.FolderOpen
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Home
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Settings
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.SwapVert
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.Lock
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.presentation.theme.ArzhivaTheme
import java.io.File
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalComposeUiApi::class)
class ArzhivaDesignSystemRenderTest {

    @Test
    fun `renders desktop workspace and light mobile components cleanly`() {
        val outDir = (System.getProperty("arzhiva.qa.screenshot.dir")
            ?: System.getenv("ARZHIVA_QA_SCREENSHOT_DIR"))
            ?.takeIf { it.isNotBlank() }
            ?.let(::File)
            ?.apply { mkdirs() }

        val desktopDark = renderScene(width = 1280, height = 800) {
            ArzhivaTheme(darkTheme = true) {
                SampleDesktopWorkspace()
            }
        }
        val desktopLight = renderScene(width = 1280, height = 800) {
            ArzhivaTheme(darkTheme = false) {
                SampleDesktopWorkspace()
            }
        }
        val mobileLight = renderScene(width = 412, height = 915) {
            ArzhivaTheme(darkTheme = false) {
                SampleMobileLightCardStack()
            }
        }

        assertTrue(desktopDark.isNotEmpty())
        assertTrue(desktopLight.isNotEmpty())
        assertTrue(mobileLight.isNotEmpty())

        if (outDir != null) {
            File(outDir, "desktop_workspace_dark.png").writeBytes(desktopDark)
            File(outDir, "desktop_workspace_light.png").writeBytes(desktopLight)
            File(outDir, "mobile_cards_light.png").writeBytes(mobileLight)
        }
    }

    private fun renderScene(
        width: Int,
        height: Int,
        content: @Composable () -> Unit
    ): ByteArray {
        val scene = ImageComposeScene(
            width = width,
            height = height,
            density = Density(1f),
            content = content
        )
        return try {
            val image: Image = scene.render()
            val encoded = image.encodeToData(EncodedImageFormat.PNG)
            encoded?.bytes ?: ByteArray(0)
        } finally {
            scene.close()
        }
    }
}

@Composable
private fun SampleDesktopWorkspace() {
    val palette = LocalArzhivaPalette.current
    ArzhivaAmbientCanvas(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ArzhivaGlassSurface(
                variant = ArzhivaGlassVariant.CHROME,
                shape = RoundedCornerShape(ArzhivaSpacing.RadiusSheet),
                modifier = Modifier
                    .width(ArzhivaSpacing.SidebarWidth)
                    .fillMaxHeight()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ArzhivaBrandMark(size = 36.dp)
                        Column {
                            Text(
                                text = "ARZHIVA",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.inkPrimary
                            )
                            Text(
                                text = "Encrypted Cloud",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkSecondary
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    SidebarNavPreview("Home", Icons.Filled.Home, selected = true)
                    SidebarNavPreview("MyData", Icons.Filled.FolderOpen, selected = false)
                    SidebarNavPreview("Transfers", Icons.Filled.SwapVert, selected = false)
                    SidebarNavPreview("Settings", Icons.Filled.Settings, selected = false)
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                ArzhivaTopBar(
                    title = "Command Overview",
                    subtitle = "Private encrypted cloud · MTProto Connected",
                    actions = {
                        ArzhivaStatusPill("Connected", dotColor = palette.accentPrimary)
                        ArzhivaGlassIconButton(Icons.Outlined.Search, "Search", {})
                        ArzhivaGlassIconButton(Icons.Outlined.Lock, "Lock", {}, tone = ArzhivaTone.TEAL)
                    }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ArzhivaStatTile("Storage", "42.8 GB", Modifier.weight(1f), ArzhivaTone.TEAL, subtitle = "1,284 encrypted files")
                    ArzhivaStatTile("Active", "3", Modifier.weight(1f), ArzhivaTone.COBALT, subtitle = "21.4 MB/s · 512M chunks")
                    ArzhivaStatTile("Backup", "Synced", Modifier.weight(1f), ArzhivaTone.AMBER, subtitle = "Last sweep 4m ago")
                }
                ArzhivaSearchPill(
                    query = "",
                    onQueryChange = {},
                    placeholder = "Search encrypted files, folders, and notes"
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    ArzhivaEmptyState(
                        icon = Icons.Filled.CloudUpload,
                        title = "Workspace Ready",
                        description = "Drop files anywhere to encrypt with AES-256 and stream into Telegram Storage Channels.",
                        actionLabel = "Upload Files",
                        onAction = {},
                        modifier = Modifier.weight(1.4f)
                    )
                    ArzhivaGlassSurface(
                        variant = ArzhivaGlassVariant.ELEVATED,
                        shape = RoundedCornerShape(ArzhivaSpacing.RadiusSheet),
                        accentBorder = true,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "File Inspector",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.inkPrimary
                            )
                            ArzhivaBadgeChip("AES-256-CTR", ArzhivaTone.TEAL, forceLtrText = true)
                            ArzhivaProgressTrack(progress = 0.72f, modifier = Modifier.fillMaxWidth())
                            ArzhivaPrimaryButton("Open Preview", onClick = {}, modifier = Modifier.fillMaxWidth())
                            ArzhivaSecondaryButton("Download", onClick = {}, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SidebarNavPreview(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean
) {
    val palette = LocalArzhivaPalette.current
    ArzhivaGlassSurface(
        variant = if (selected) ArzhivaGlassVariant.TINTED else ArzhivaGlassVariant.SOLID,
        accentBorder = selected,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) palette.accentPrimary else palette.inkSecondary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) palette.inkPrimary else palette.inkSecondary
            )
        }
    }
}

@Composable
private fun SampleMobileLightCardStack() {
    val palette = LocalArzhivaPalette.current
    ArzhivaAmbientCanvas(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ArzhivaTopBar(
                title = "ARZHIVA",
                subtitle = "Connected",
                leading = { ArzhivaBrandMark(size = 38.dp) },
                actions = {
                    ArzhivaGlassIconButton(Icons.Outlined.Search, "Search", {})
                }
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ArzhivaStatTile("Active", "0", Modifier.weight(1f), ArzhivaTone.COBALT, subtitle = "512M queue")
                ArzhivaStatTile("Paused", "0", Modifier.weight(1f), ArzhivaTone.AMBER, subtitle = "Resumable")
                ArzhivaStatTile("Done", "2", Modifier.weight(1f), ArzhivaTone.TEAL, subtitle = "Verified")
            }
            ArzhivaSearchPill("", {}, "Search encrypted vault")
            ArzhivaSkeletonList(rows = 3)
            Spacer(Modifier.weight(1f))
            ArzhivaGlassSurface(
                variant = ArzhivaGlassVariant.CHROME,
                shape = RoundedCornerShape(28.dp),
                accentBorder = true,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Home", color = palette.accentPrimary, style = MaterialTheme.typography.labelLarge)
                    Text("MyData", color = palette.inkSecondary, style = MaterialTheme.typography.labelLarge)
                    Text("Transfers", color = palette.inkSecondary, style = MaterialTheme.typography.labelLarge)
                    Text("Settings", color = palette.inkSecondary, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
