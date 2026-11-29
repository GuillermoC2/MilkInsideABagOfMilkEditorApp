package com.example.milkinsideabagofmilkphotoeditor.ui.editor

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.milkinsideabagofmilkphotoeditor.R
import com.example.milkinsideabagofmilkphotoeditor.appContainer
import com.example.milkinsideabagofmilkphotoeditor.ui.components.FilterCarousel
import com.example.milkinsideabagofmilkphotoeditor.ui.components.MilkIconButton
import com.example.milkinsideabagofmilkphotoeditor.ui.motion.MotionTokens
import com.example.milkinsideabagofmilkphotoeditor.ui.theme.MilkTheme
import com.example.milkinsideabagofmilkphotoeditor.ui.theme.ProvideAccent
import kotlinx.coroutines.delay

/** Entry point from navigation: wires the ViewModel, permissions and one-off events. */
@Composable
fun EditorRoute(
    projectId: String,
    thumbnailKey: String?,
    onBack: () -> Unit,
    viewModel: EditorViewModel = viewModel(factory = EditorViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }

    val msgExported = stringResource(R.string.export_done)
    val msgExportError = stringResource(R.string.export_error)
    val msgPermission = stringResource(R.string.permission_needed)
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                EditorEvent.ExportSucceeded -> snackbar.showSnackbar(msgExported)
                EditorEvent.ExportFailed -> snackbar.showSnackbar(msgExportError)
            }
        }
    }

    // Android 9 and older need the legacy storage permission to export.
    var permissionDenied by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.export() else permissionDenied = true
    }
    LaunchedEffect(permissionDenied) {
        if (permissionDenied) { snackbar.showSnackbar(msgPermission); permissionDenied = false }
    }
    val onExport = {
        val exporter = context.appContainer.imageExporter
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.WRITE_EXTERNAL_STORAGE,
        ) == PackageManager.PERMISSION_GRANTED
        if (exporter.needsLegacyWritePermission && !granted) {
            permissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            viewModel.export()
        }
    }

    EditorScreen(
        state = state,
        projectId = projectId,
        thumbnailKey = thumbnailKey,
        snackbar = snackbar,
        onBack = onBack,
        onExport = onExport,
        actions = viewModel,
    )
}

@Composable
private fun EditorScreen(
    state: EditorUiState,
    projectId: String,
    thumbnailKey: String?,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onExport: () -> Unit,
    actions: EditorActions,
) {
    // The whole editor re-tints to the accent of the selected filter.
    val accent by animateColorAsState(
        Color(state.filter.accentArgb), MotionTokens.emphasized(MotionTokens.Duration.EXTRA_LONG), label = "accent",
    )
    var splitMode by rememberSaveable { mutableStateOf(false) }

    ProvideAccent(accent) {
        Box(Modifier.fillMaxSize().background(MilkTheme.colors.background)) {
            Column(Modifier.fillMaxSize()) {
                TopBar(
                    canUndo = state.canUndo,
                    canRedo = state.canRedo,
                    splitMode = splitMode,
                    isExporting = state.isExporting,
                    onBack = onBack,
                    onUndo = actions::undo,
                    onRedo = actions::redo,
                    onToggleSplit = { splitMode = !splitMode },
                    onExport = onExport,
                    modifier = Modifier.statusBarsPadding(),
                )

                Box(Modifier.weight(1f).fillMaxWidth()) {
                    EditorPreview(
                        state = state,
                        projectId = projectId,
                        thumbnailKey = thumbnailKey,
                        splitMode = splitMode,
                        modifier = Modifier.fillMaxSize().padding(horizontal = MilkTheme.spacing.s),
                    )
                    var showHint by remember { mutableStateOf(false) }
                    LaunchedEffect(state.isLoading) {
                        if (!state.isLoading && !state.loadFailed) {
                            delay(600); showHint = true; delay(2600); showHint = false
                        }
                    }
                    CompareHint(
                        visible = showHint && !splitMode,
                        text = stringResource(R.string.hold_to_compare),
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                    if (state.isLoading) {
                        CircularProgressIndicator(
                            color = MilkTheme.colors.accent,
                            modifier = Modifier.align(Alignment.Center).size(32.dp),
                        )
                    }
                    if (state.loadFailed) {
                        Text(
                            stringResource(R.string.load_error),
                            style = MilkTheme.typography.body,
                            color = MilkTheme.colors.contentMuted,
                            modifier = Modifier.align(Alignment.Center),
                        )
                    }
                }

                // Bottom sheet-like control area
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                        .background(MilkTheme.colors.surface)
                        .navigationBarsPadding()
                        .padding(top = MilkTheme.spacing.l),
                ) {
                    FilterCarousel(
                        filters = state.filters,
                        selectedId = state.filter.id,
                        thumbnails = state.filterThumbnails,
                        onSelect = actions::selectFilter,
                    )
                    Spacer(Modifier.height(MilkTheme.spacing.m))
                    ParamPanel(
                        filter = state.filter,
                        values = state.values,
                        selectedGroup = state.selectedGroup,
                        onGroupSelected = actions::selectGroup,
                        onValueChange = actions::changeParam,
                        onValueChangeFinished = actions::finishParamChange,
                        onResetParam = actions::resetParam,
                        onResetAll = actions::resetFilter,
                    )
                }
            }
            SnackbarHost(
                snackbar,
                modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 56.dp),
            )
        }
    }
}

@Composable
private fun TopBar(
    canUndo: Boolean,
    canRedo: Boolean,
    splitMode: Boolean,
    isExporting: Boolean,
    onBack: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onToggleSplit: () -> Unit,
    onExport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth().height(56.dp).padding(horizontal = MilkTheme.spacing.s),
    ) {
        MilkIconButton(R.drawable.ic_back, stringResource(R.string.action_back), onBack)
        Spacer(Modifier.weight(1f))
        MilkIconButton(R.drawable.ic_undo, stringResource(R.string.action_undo), onUndo, enabled = canUndo)
        MilkIconButton(R.drawable.ic_redo, stringResource(R.string.action_redo), onRedo, enabled = canRedo)
        MilkIconButton(
            R.drawable.ic_compare, stringResource(R.string.action_compare), onToggleSplit, active = splitMode,
        )
        AnimatedContent(
            targetState = isExporting,
            transitionSpec = {
                (fadeIn(MotionTokens.enter()) + scaleIn(MotionTokens.enter(), 0.6f))
                    .togetherWith(fadeOut(MotionTokens.exit()) + scaleOut(MotionTokens.exit(), 0.6f))
            },
            label = "export",
        ) { exporting ->
            if (exporting) {
                Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        color = MilkTheme.colors.accent, strokeWidth = 2.dp, modifier = Modifier.size(22.dp),
                    )
                }
            } else {
                MilkIconButton(R.drawable.ic_export, stringResource(R.string.action_export), onExport)
            }
        }
    }
}
