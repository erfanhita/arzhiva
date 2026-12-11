package com.drdisagree.teledrive.presentation.note

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import com.drdisagree.teledrive.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.drdisagree.teledrive.presentation.designsystem.icons.automirrored.filled.FormatListBulleted
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Check
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Code
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.FormatBold
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.FormatItalic
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.FormatQuote
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Link
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.StrikethroughS
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Title
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drdisagree.teledrive.presentation.common.CollectSnackbarMessages
import com.drdisagree.teledrive.presentation.components.menu.BottomBarSnackbarHost
import com.drdisagree.teledrive.presentation.designsystem.LocalArzhivaPalette
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaAmbientCanvas
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassIconButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassSurface
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassVariant
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaPrimaryButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaResponsiveContainer
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSkeletonList
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSpacing
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaTopBar
import com.drdisagree.teledrive.presentation.navigation.LocalBottomBarInset
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.common_back
import com.drdisagree.teledrive.resources.note_body_hint
import com.drdisagree.teledrive.resources.note_bold
import com.drdisagree.teledrive.resources.note_bullet
import com.drdisagree.teledrive.resources.note_code
import com.drdisagree.teledrive.resources.note_edit
import com.drdisagree.teledrive.resources.note_heading
import com.drdisagree.teledrive.resources.note_italic
import com.drdisagree.teledrive.resources.note_link
import com.drdisagree.teledrive.resources.note_link_text
import com.drdisagree.teledrive.resources.note_link_url
import com.drdisagree.teledrive.resources.note_new
import com.drdisagree.teledrive.resources.note_quote
import com.drdisagree.teledrive.resources.note_save
import com.drdisagree.teledrive.resources.note_strikethrough
import com.drdisagree.teledrive.resources.note_title_hint
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun NoteEditorScreen(
    onBack: () -> Unit,
    viewModel: NoteEditorViewModel = koinViewModel()
) {
    val palette = LocalArzhivaPalette.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var body by remember(state.loading) { mutableStateOf(TextFieldValue(state.body)) }

    val linkText = stringResource(Res.string.note_link_text)
    val linkUrl = stringResource(Res.string.note_link_url)

    CollectSnackbarMessages(viewModel.messages, snackbarHostState)
    LaunchedEffect(Unit) { viewModel.saved.collect { onBack() } }

    val safeBottom = WindowInsets.navigationBars.union(
        WindowInsets.displayCutout.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
    )
    val canSave = !state.loading && body.text.isNotBlank() && !state.saving

    ArzhivaAmbientCanvas(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
    ) {

        Column(modifier = Modifier.fillMaxSize()) {
            ArzhivaTopBar(
                title = stringResource(if (state.isNew) Res.string.note_new else Res.string.note_edit),
                subtitle = if (!state.loading) "${body.text.length} chars" else null,
                onBack = onBack,
                backContentDescription = stringResource(Res.string.common_back),
                actions = {
                    if (!state.loading) {
                        ArzhivaPrimaryButton(
                            text = stringResource(Res.string.note_save),
                            icon = Icons.Filled.Check,
                            enabled = canSave,
                            loading = state.saving,
                            onClick = { if (canSave) viewModel.save() }
                        )
                    }
                }
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .windowInsetsPadding(safeBottom)
            ) {
                if (state.loading) {
                    ArzhivaResponsiveContainer(maxWidth = 760.dp) {
                        ArzhivaSkeletonList(
                            rows = 4,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)
                        )
                    }
                } else {
                    ArzhivaResponsiveContainer(
                        maxWidth = 760.dp,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 14.dp,
                                    bottom = LocalBottomBarInset.current + 14.dp
                                ),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Editorial Writing Surface
                            ArzhivaGlassSurface(
                                variant = ArzhivaGlassVariant.ELEVATED,
                                shape = RoundedCornerShape(ArzhivaSpacing.RadiusSheet),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    BasicTextField(
                                        value = state.title,
                                        onValueChange = viewModel::setTitle,
                                        singleLine = true,
                                        enabled = !state.saving,
                                        textStyle = MaterialTheme.typography.headlineSmall.copy(
                                            color = palette.inkPrimary
                                        ),
                                        cursorBrush = SolidColor(palette.accentPrimary),
                                        modifier = Modifier.fillMaxWidth()
                                    ) { inner ->
                                        if (state.title.isEmpty()) {
                                            Text(
                                                text = stringResource(Res.string.note_title_hint),
                                                style = MaterialTheme.typography.headlineSmall,
                                                color = palette.inkTertiary
                                            )
                                        }
                                        inner()
                                    }

                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(1.dp)
                                            .background(palette.borderHairline)
                                    )

                                    BasicTextField(
                                        value = body,
                                        onValueChange = {
                                            body = it
                                            viewModel.setBody(it.text)
                                        },
                                        enabled = !state.saving,
                                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                                            color = palette.inkPrimary
                                        ),
                                        cursorBrush = SolidColor(palette.accentPrimary),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f)
                                    ) { inner ->
                                        if (body.text.isEmpty()) {
                                            Text(
                                                text = stringResource(Res.string.note_body_hint),
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = palette.inkTertiary
                                            )
                                        }
                                        inner()
                                    }
                                }
                            }

                            // Frosted Markdown Dock aligned cleanly above keyboard / bottom inset
                            ArzhivaGlassSurface(
                                variant = ArzhivaGlassVariant.CHROME,
                                shape = RoundedCornerShape(ArzhivaSpacing.RadiusSheet),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                MarkdownToolbar(
                                    enabled = !state.saving,
                                    onAction = { action ->
                                        body = body.apply(action, linkText, linkUrl)
                                        viewModel.setBody(body.text)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        BottomBarSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(safeBottom)
                .padding(bottom = LocalBottomBarInset.current + 12.dp)
        )
    }
}

@Composable
private fun MarkdownToolbar(enabled: Boolean, onAction: (MarkdownAction) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        ToolbarButton(Icons.Filled.FormatBold, Res.string.note_bold, enabled) {
            onAction(MarkdownAction.Wrap("**"))
        }
        ToolbarButton(Icons.Filled.FormatItalic, Res.string.note_italic, enabled) {
            onAction(MarkdownAction.Wrap("_"))
        }
        ToolbarButton(Icons.Filled.StrikethroughS, Res.string.note_strikethrough, enabled) {
            onAction(MarkdownAction.Wrap("~~"))
        }
        ToolbarButton(Icons.Filled.Code, Res.string.note_code, enabled) {
            onAction(MarkdownAction.Wrap("`"))
        }
        ToolbarButton(Icons.Filled.Link, Res.string.note_link, enabled) {
            onAction(MarkdownAction.Link)
        }
        ToolbarButton(Icons.Filled.Title, Res.string.note_heading, enabled) {
            onAction(MarkdownAction.LinePrefix("## "))
        }
        ToolbarButton(
            Icons.AutoMirrored.Filled.FormatListBulleted,
            Res.string.note_bullet,
            enabled
        ) {
            onAction(MarkdownAction.LinePrefix("- "))
        }
        ToolbarButton(Icons.Filled.FormatQuote, Res.string.note_quote, enabled) {
            onAction(MarkdownAction.LinePrefix("> "))
        }
    }
}

@Composable
private fun ToolbarButton(
    icon: ImageVector,
    labelRes: StringResource,
    enabled: Boolean,
    onClick: () -> Unit
) {
    ArzhivaGlassIconButton(
        icon = icon,
        contentDescription = stringResource(labelRes),
        enabled = enabled,
        onClick = onClick
    )
}
