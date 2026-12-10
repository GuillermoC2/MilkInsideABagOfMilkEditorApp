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
import com.example.milkinsideabagofmilkphotoeditor.ui.components.DitherEdge
import com.example.milkinsideabagofmilkphotoeditor.ui.components.FilterCarousel
import com.example.milkinsideabagofmilkphotoeditor.ui.components.PixelLoader
import com.example.milkinsideabagofmilkphotoeditor.ui.components.MilkIconButton
import com.example.milkinsideabagofmilkphotoeditor.ui.motion.MotionTokens
import com.example.milkinsideabagofmilkphotoeditor.ui.theme.MilkTheme
import com.example.milkinsideabagofmilkphotoeditor.ui.theme.ProvideFilterColors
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
    // The whole editor (backgrounds, sliders, tabs, buttons) re-tints to the selected filter.
    val theme = state.filter.theme
    @Composable
    fun animated(argb: Long, label: String): Color = animateColorAsState(
        Color(argb), MotionTokens.emphasized(MotionTokens.Duration.EXTRA_LONG), label = label,
    ).value
    val accent = animated(theme.accent, "accent")
    val accentMuted = animated(theme.accentMuted, "accentMuted")
    val background = animated(theme.background, "background")
    val surface = animated(theme.surface, "surface")
    val surfaceHigh = animated(theme.surfaceHigh, "surfaceHigh")
    var splitMode by rememberSaveable { mutableStateOf(false) }
    var presetDialog by remember { mutableStateOf<PresetDialog?>(null) }

    ProvideFilterColors(accent, accentMuted, background, surface, surfaceHigh) {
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
                    canReset = state.values != state.defaults,
                    onReset = actions::resetFilter,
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
                        PixelLoader(Modifier.align(Alignment.Center))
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

                // Control area: a dithered edge fades the preview into the panel (pixel "gradient").
                DitherEdge(MilkTheme.colors.surface, Modifier.padding(top = MilkTheme.spacing.s))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(MilkTheme.colors.surface)
                        .navigationBarsPadding()
                        .padding(top = MilkTheme.spacing.s),
                ) {
                    FilterCarousel(
                        filters = state.filters,
                        // A saved configuration replaces its base filter as the selected card.
                        selectedId = if (state.edit.presetId == null) state.filter.id else "",
                        thumbnails = state.filterThumbnails,
                        onSelect = actions::selectFilter,
                        presets = state.presets,
                        activePresetId = state.edit.presetId,
                        presetThumbnails = state.presetThumbnails,
                        onApplyPreset = actions::applyPreset,
                        onPresetOptions = { presetDialog = PresetDialog.Options(it) },
                        onAddPreset = {
                            val n = state.presets.count { it.filterId == state.filter.id } + 1
                            presetDialog = PresetDialog.Create("${state.filter.name} $n")
                        },
                    )
                    Spacer(Modifier.height(MilkTheme.spacing.m))
                    ParamPanel(
                        filter = state.filter,
                        values = state.values,
                        tabs = state.tabs,
                        selectedTab = state.selectedTab,
                        onTabSelected = actions::selectTab,
                        onValueChange = actions::changeParam,
                        onValueChangeFinished = actions::finishParamChange,
                        onResetParam = actions::resetParam,
                        aspect = state.edit.aspectRatio,
                        originalRatio = state.originalRatio,
                        onAspectSelected = actions::selectAspect,
                    )
                }
            }
            SnackbarHost(
                snackbar,
                modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 56.dp),
            )
        }
        PresetDialogHost(presetDialog, { presetDialog = it }, actions)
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
    canReset: Boolean,
    onReset: () -> Unit,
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
        MilkIconButton(R.drawable.ic_reset, stringResource(R.string.action_reset), onReset, enabled = canReset)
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
                    PixelLoader(block = 5.dp)
                }
            } else {
                MilkIconButton(R.drawable.ic_export, stringResource(R.string.action_export), onExport)
            }
        }
    }
}
