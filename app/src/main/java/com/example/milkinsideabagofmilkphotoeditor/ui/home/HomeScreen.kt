package com.example.milkinsideabagofmilkphotoeditor.ui.home

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.example.milkinsideabagofmilkphotoeditor.R
import com.example.milkinsideabagofmilkphotoeditor.data.project.ProjectSummary
import com.example.milkinsideabagofmilkphotoeditor.ui.components.DitherEdge
import com.example.milkinsideabagofmilkphotoeditor.ui.components.MilkPillButton
import com.example.milkinsideabagofmilkphotoeditor.ui.components.PixelLoader
import com.example.milkinsideabagofmilkphotoeditor.ui.components.pixelShadow
import com.example.milkinsideabagofmilkphotoeditor.ui.components.pressScale
import com.example.milkinsideabagofmilkphotoeditor.ui.motion.MotionTokens
import com.example.milkinsideabagofmilkphotoeditor.ui.motion.SharedKeys
import com.example.milkinsideabagofmilkphotoeditor.ui.motion.sharedBoundsIfAvailable
import com.example.milkinsideabagofmilkphotoeditor.ui.theme.MilkTheme
import java.io.File

/** Memory cache key of a project thumbnail; changes whenever the project is saved. */
fun ProjectSummary.thumbnailKey() = "thumb_${id}_$updatedAt"

@Composable
fun HomeRoute(
    onOpenProject: (projectId: String, thumbnailKey: String?) -> Unit,
    viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory),
) {
    val context = LocalContext.current
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val importing by viewModel.importing.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    val msgImportError = stringResource(R.string.import_error)
    val msgNoCamera = stringResource(R.string.no_camera)
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is HomeEvent.OpenProject -> onOpenProject(
                    event.projectId,
                    viewModel.projects.value.firstOrNull { it.id == event.projectId }?.thumbnailKey(),
                )
                HomeEvent.ImportFailed -> snackbar.showSnackbar(msgImportError)
            }
        }
    }

    // Gallery: system Photo Picker (no storage permission needed; backported to API 24).
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { viewModel.import(it) }
    }

    // Camera: system camera app writes into a FileProvider Uri in our cache.
    var pendingCapture by rememberSaveable { mutableStateOf<String?>(null) }
    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val file = pendingCapture?.let(::File)
        pendingCapture = null
        if (success && file != null) viewModel.import(Uri.fromFile(file), tempFile = file) else file?.delete()
    }
    var cameraMissing by remember { mutableStateOf(false) }
    LaunchedEffect(cameraMissing) {
        if (cameraMissing) { snackbar.showSnackbar(msgNoCamera); cameraMissing = false }
    }
    val openCamera = {
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        val file = File.createTempFile("capture_", ".jpg", dir)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        pendingCapture = file.absolutePath
        try {
            takePicture.launch(uri)
        } catch (_: ActivityNotFoundException) {
            file.delete()
            pendingCapture = null
            cameraMissing = true
        }
    }

    HomeScreen(
        projects = projects,
        importing = importing,
        snackbar = snackbar,
        onPickFromGallery = {
            pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        onTakePhoto = openCamera,
        onOpenProject = { onOpenProject(it.id, it.thumbnailKey()) },
        onDeleteProject = viewModel::delete,
    )
}

@Composable
private fun HomeScreen(
    projects: List<ProjectSummary>,
    importing: Boolean,
    snackbar: SnackbarHostState,
    onPickFromGallery: () -> Unit,
    onTakePhoto: () -> Unit,
    onOpenProject: (ProjectSummary) -> Unit,
    onDeleteProject: (String) -> Unit,
) {
    var toDelete by remember { mutableStateOf<ProjectSummary?>(null) }
    val spacing = MilkTheme.spacing

    Box(Modifier.fillMaxSize().background(MilkTheme.colors.background)) {
        LiquidBackground(Modifier.fillMaxSize())
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Adaptive(150.dp),
            contentPadding = PaddingValues(start = spacing.l, end = spacing.l, bottom = 120.dp),
            verticalItemSpacing = spacing.m,
            horizontalArrangement = Arrangement.spacedBy(spacing.m),
            modifier = Modifier.fillMaxSize().statusBarsPadding(),
        ) {
            item(span = StaggeredGridItemSpan.FullLine) {
                Header(count = projects.size)
            }
            if (projects.isEmpty()) {
                item(span = StaggeredGridItemSpan.FullLine) { EmptyState() }
            }
            items(projects, key = { it.id }) { project ->
                ProjectTile(
                    project = project,
                    onClick = { onOpenProject(project) },
                    onLongClick = { toDelete = project },
                    modifier = Modifier.animateItem(
                        fadeInSpec = MotionTokens.enter(),
                        placementSpec = MotionTokens.smooth(),
                        fadeOutSpec = MotionTokens.exit(),
                    ),
                )
            }
        }

        // Bottom actions over a dithered fade so the grid scrolls underneath.
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
        DitherEdge(MilkTheme.colors.background, rows = 6)
        Row(
            horizontalArrangement = Arrangement.spacedBy(spacing.m),
            modifier = Modifier
                .fillMaxWidth()
                .background(MilkTheme.colors.background)
                .navigationBarsPadding()
                .padding(start = spacing.l, end = spacing.l, top = spacing.xs, bottom = spacing.l),
        ) {
            MilkPillButton(
                text = stringResource(R.string.action_gallery),
                icon = R.drawable.ic_gallery,
                onClick = onPickFromGallery,
                enabled = !importing,
                modifier = Modifier.weight(1f),
            )
            MilkPillButton(
                text = stringResource(R.string.action_camera),
                icon = R.drawable.ic_camera,
                onClick = onTakePhoto,
                filled = false,
                enabled = !importing,
                modifier = Modifier.weight(1f),
            )
        }
        }

        ImportingOverlay(visible = importing)
        SnackbarHost(snackbar, Modifier.align(Alignment.TopCenter).statusBarsPadding())
    }

    toDelete?.let { project ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text(stringResource(R.string.delete_title)) },
            text = { Text(stringResource(R.string.delete_message)) },
            confirmButton = {
                TextButton(onClick = { onDeleteProject(project.id); toDelete = null }) {
                    Text(stringResource(R.string.action_delete), color = MilkTheme.colors.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { toDelete = null }) { Text(stringResource(R.string.action_cancel)) }
            },
            containerColor = MilkTheme.colors.surfaceHigh,
            shape = MilkTheme.shapes.large,
        )
    }
}

@Composable
private fun Header(count: Int) {
    Column(
        Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // App logo: only on the home screen, never in the editor.
        Image(
            bitmap = ImageBitmap.imageResource(R.drawable.logo_milk_photo_lab),
            contentDescription = stringResource(R.string.logo_description),
            filterQuality = FilterQuality.High,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxWidth().widthIn(max = 480.dp),
        )
        Text(
            pluralStringResource(R.plurals.home_subtitle, count, count),
            style = MilkTheme.typography.label,
            color = MilkTheme.colors.contentMuted,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
private fun EmptyState() {
    Text(
        stringResource(R.string.home_empty),
        style = MilkTheme.typography.body,
        color = MilkTheme.colors.contentMuted,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 96.dp),
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ProjectTile(
    project: ProjectSummary,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val ratio = (project.width.toFloat() / project.height.coerceAtLeast(1)).coerceIn(0.6f, 1.6f)
    val key = project.thumbnailKey()

    AsyncImage(
        model = ImageRequest.Builder(context)
            .data(project.thumbnail)
            .memoryCacheKey(key)
            .diskCachePolicy(CachePolicy.DISABLED) // local file already; key changes on save
            .crossfade(true)
            .build(),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(ratio)
            .pressScale(interaction, 0.95f)
            .sharedBoundsIfAvailable(SharedKeys.projectImage(project.id))
            .pixelShadow(MilkTheme.shapes.medium, MilkTheme.colors.shadow)
            .clip(MilkTheme.shapes.medium)
            .background(MilkTheme.colors.surfaceHigh)
            .border(MilkTheme.shapes.pixel, MilkTheme.colors.outline, MilkTheme.shapes.medium)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                },
            ),
    )
}

@Composable
private fun ImportingOverlay(visible: Boolean) {
    AnimatedVisibility(visible, enter = fadeIn(MotionTokens.enter()), exit = fadeOut(MotionTokens.exit())) {
        Box(
            Modifier.fillMaxSize().background(MilkTheme.colors.scrim),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                PixelLoader(block = 12.dp)
                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.importing), style = MilkTheme.typography.label, color = MilkTheme.colors.content)
            }
        }
    }
}
