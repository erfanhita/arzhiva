package com.drdisagree.teledrive.presentation.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.core.files.ExtractedRichDocument
import com.drdisagree.teledrive.core.files.ExtractedTable
import com.drdisagree.teledrive.presentation.common.MarkdownText
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaBadgeChip
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaFilterChip
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassSurface
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassVariant
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSpacing
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaTone
import com.drdisagree.teledrive.presentation.designsystem.LocalArzhivaPalette

/**
 * Shared rich-document viewer (DOCX, PPTX, ODT, ODP, EPUB, RTF, EML, VCF, ICS, HTML, SQLite)
 * rendered inside both Android PreviewScreen and DesktopPreviewScreen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RichDocumentViewer(
    document: ExtractedRichDocument,
    onOpenUrl: (String) -> Unit,
    textScale: Float = 1f,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    modifier: Modifier = Modifier
) {
    val palette = LocalArzhivaPalette.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (!document.title.isNullOrBlank() || document.metadata.isNotEmpty()) {
            ArzhivaGlassSurface(
                variant = ArzhivaGlassVariant.ELEVATED,
                shape = RoundedCornerShape(ArzhivaSpacing.RadiusCard),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!document.title.isNullOrBlank()) {
                        Text(
                            text = document.title.orEmpty(),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.inkPrimary
                        )
                    }
                    if (document.metadata.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            document.metadata.forEach { (key, value) ->
                                ArzhivaBadgeChip(
                                    text = "$key: $value",
                                    tone = ArzhivaTone.COBALT
                                )
                            }
                        }
                    }
                }
            }
        }

        ArzhivaGlassSurface(
            variant = ArzhivaGlassVariant.SOLID,
            shape = RoundedCornerShape(ArzhivaSpacing.RadiusCard),
            modifier = Modifier.fillMaxWidth()
        ) {
            MarkdownText(
                text = document.markdown,
                onOpenUrl = onOpenUrl,
                textScale = textScale,
                modifier = Modifier.padding(18.dp)
            )
        }
    }
}

/**
 * Shared spreadsheet & CSV/TSV table viewer across Android and Desktop with multi-sheet tabs,
 * sticky header styling, zebra striping, and horizontal scrolling.
 */
@Composable
fun DataTableViewer(
    table: ExtractedTable,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    modifier: Modifier = Modifier
) {
    val palette = LocalArzhivaPalette.current
    var sheetIndex by remember(table) { mutableIntStateOf(0) }
    val activeSheet = table.sheets.getOrElse(sheetIndex) { table.sheets.first() }
    val hScroll = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ArzhivaBadgeChip(text = table.format, tone = ArzhivaTone.TEAL)
            ArzhivaBadgeChip(
                text = "${activeSheet.rows.size} rows · ${activeSheet.headers.size} cols",
                tone = ArzhivaTone.NEUTRAL
            )
            if (activeSheet.truncated) {
                ArzhivaBadgeChip(text = "Preview capped", tone = ArzhivaTone.AMBER)
            }
        }

        if (table.sheets.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                table.sheets.forEachIndexed { idx, sheet ->
                    ArzhivaFilterChip(
                        label = sheet.name,
                        selected = idx == sheetIndex,
                        onClick = { sheetIndex = idx }
                    )
                }
            }
        }

        ArzhivaGlassSurface(
            variant = ArzhivaGlassVariant.SOLID,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            Column(modifier = Modifier.fillMaxSize().horizontalScroll(hScroll)) {
                if (activeSheet.headers.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .background(palette.accentSubtle)
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        activeSheet.headers.forEach { header ->
                            Text(
                                text = header,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.inkPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.width(CELL_WIDTH)
                            )
                        }
                    }
                    HorizontalDivider(color = palette.borderStrong)
                }

                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    itemsIndexed(activeSheet.rows) { rowIdx, row ->
                        val rowBg = if (rowIdx % 2 == 1) {
                            palette.surfaceOverlay.copy(alpha = 0.45f)
                        } else {
                            palette.surfacePrimary
                        }
                        Row(
                            modifier = Modifier
                                .background(rowBg)
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val cols = maxOf(activeSheet.headers.size, row.size)
                            for (c in 0 until cols) {
                                Box(modifier = Modifier.width(CELL_WIDTH)) {
                                    Text(
                                        text = row.getOrElse(c) { "" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.inkPrimary,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = palette.borderHairline.copy(alpha = 0.5f))
                    }
                }
            }
        }
    }
}

private val CELL_WIDTH = 136.dp
