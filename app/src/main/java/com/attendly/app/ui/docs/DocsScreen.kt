package com.attendly.app.ui.docs

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.attendly.app.data.DocItem
import com.attendly.app.data.Event
import com.attendly.app.data.Repository
import com.attendly.app.ui.common.rememberFileSaver
import com.attendly.app.ui.glass.ButtonKind
import com.attendly.app.ui.glass.GlassActionSheet
import com.attendly.app.ui.glass.GlassButton
import com.attendly.app.ui.glass.GlassDialog
import com.attendly.app.ui.glass.GlassIconButton
import com.attendly.app.ui.glass.SheetAction
import com.attendly.app.ui.glass.glass
import com.attendly.app.ui.theme.AppColors
import com.attendly.app.util.FileUtils
import com.attendly.app.util.Thumbs
import com.attendly.app.util.toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

private val docDate = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())

private fun DocItem.dateLabel(): String =
    Instant.ofEpochMilli(addedAt).atZone(ZoneId.systemDefault()).toLocalDate().format(docDate)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DocsScreen(
    event: Event,
    repo: Repository,
    onBack: () -> Unit,
    onOpenImage: (DocItem) -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val save = rememberFileSaver()

    var showAdd by remember { mutableStateOf(false) }
    var actionsFor by remember { mutableStateOf<DocItem?>(null) }
    var confirmDelete by remember { mutableStateOf<DocItem?>(null) }
    var pendingCameraFile by rememberSaveable { mutableStateOf<String?>(null) }

    val docs = event.docs.sortedByDescending { it.addedAt }
    val totalSize = docs.sumOf { it.size }

    fun importUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        scope.launch {
            val dir = repo.docsDir(event.id)
            val items = withContext(Dispatchers.IO) { uris.mapNotNull { FileUtils.importUri(context, it, dir) } }
            if (items.isNotEmpty()) {
                repo.addDocs(event.id, items)
                context.toast("Added ${items.size} ${if (items.size == 1) "file" else "files"}")
            } else {
                context.toast("Couldn't add the selected files")
            }
        }
    }

    val pickImages = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris ->
        importUris(uris)
    }
    val pickFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        importUris(uris)
    }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val path = pendingCameraFile
        pendingCameraFile = null
        if (path == null) return@rememberLauncherForActivityResult
        val file = File(path)
        if (ok && file.exists() && file.length() > 0) {
            val stamp = DateTimeFormatter.ofPattern("d MMM yyyy, HH.mm", Locale.getDefault())
                .format(java.time.LocalDateTime.now())
            repo.addDocs(
                event.id,
                listOf(
                    DocItem(
                        id = file.nameWithoutExtension,
                        name = "Photo $stamp.jpg",
                        fileName = file.name,
                        mime = "image/jpeg",
                        size = file.length(),
                        addedAt = System.currentTimeMillis(),
                    )
                ),
            )
        } else {
            file.delete()
        }
    }

    fun launchCamera() {
        try {
            val id = UUID.randomUUID().toString()
            val file = File(repo.docsDir(event.id), "$id.jpg")
            pendingCameraFile = file.path
            takePhoto.launch(FileUtils.uriFor(context, file))
        } catch (e: Exception) {
            pendingCameraFile = null
            context.toast("Camera isn't available")
        }
    }

    fun openDoc(doc: DocItem) {
        if (doc.isImage) onOpenImage(doc) else FileUtils.open(context, repo.docFile(event.id, doc), doc.mime)
    }

    Box(Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 40.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(Modifier.statusBarsPadding().padding(top = 10.dp, bottom = 6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Docs", style = MaterialTheme.typography.headlineSmall)
                            Text(event.name, style = MaterialTheme.typography.bodySmall, color = AppColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        GlassButton("Add", onClick = { showAdd = true }, icon = Icons.Rounded.Add, kind = ButtonKind.Primary, height = 44.dp)
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(
                        Modifier.fillMaxWidth().glass(RoundedCornerShape(16.dp)).padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = AppColors.AccentLight, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "${docs.size} ${if (docs.size == 1) "file" else "files"} · ${FileUtils.humanSize(totalSize)} · stored only on this phone",
                            style = MaterialTheme.typography.bodySmall,
                            color = AppColors.TextSecondary,
                        )
                    }
                }
            }

            if (docs.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .glass(RoundedCornerShape(28.dp))
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = AppColors.AccentLight, modifier = Modifier.size(44.dp))
                        Spacer(Modifier.height(10.dp))
                        Text("No docs yet", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Keep fee receipts, certificates, schedules and photos for ${event.name} here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = AppColors.TextSecondary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(16.dp))
                        GlassButton("Add a file", onClick = { showAdd = true }, icon = Icons.Rounded.Add)
                    }
                }
            }

            items(docs, key = { it.id }) { doc ->
                DocTile(
                    doc = doc,
                    file = repo.docFile(event.id, doc),
                    onClick = { openDoc(doc) },
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        actionsFor = doc
                    },
                )
            }
        }
    }

    if (showAdd) {
        GlassActionSheet(
            title = "Add to ${event.name}",
            actions = listOf(
                SheetAction("Photo from gallery", Icons.Rounded.PhotoLibrary) {
                    pickImages.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                SheetAction("Take a photo", Icons.Rounded.CameraAlt) { launchCamera() },
                SheetAction("Document or file", Icons.Rounded.Description) {
                    pickFiles.launch(arrayOf("*/*"))
                },
            ),
            onDismiss = { showAdd = false },
        )
    }

    actionsFor?.let { doc ->
        DocActionSheet(
            doc = doc,
            onSave = { save(repo.docFile(event.id, doc), doc.name, doc.mime) },
            onShare = { FileUtils.share(context, repo.docFile(event.id, doc), doc.mime, "Share file") },
            onDelete = { confirmDelete = doc },
            onDismiss = { actionsFor = null },
        )
    }

    confirmDelete?.let { doc ->
        ConfirmDeleteDocDialog(
            doc = doc,
            onCancel = { confirmDelete = null },
            onDelete = {
                repo.deleteDoc(event.id, doc)
                confirmDelete = null
            },
        )
    }
}

@Composable
fun DocActionSheet(
    doc: DocItem,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    GlassActionSheet(
        title = doc.name,
        subtitle = "${FileUtils.humanSize(doc.size)} · added ${doc.dateLabel()}",
        actions = listOf(
            SheetAction("Save to phone", Icons.Rounded.Download, onClick = onSave),
            SheetAction("Share", Icons.Rounded.Share, onClick = onShare),
            SheetAction("Delete", Icons.Rounded.DeleteOutline, destructive = true, onClick = onDelete),
        ),
        onDismiss = onDismiss,
    )
}

@Composable
fun ConfirmDeleteDocDialog(doc: DocItem, onCancel: () -> Unit, onDelete: () -> Unit) {
    GlassDialog(onDismiss = onCancel) {
        Text("Delete this file?", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(6.dp))
        Text(
            "“${doc.name}” will be removed from this phone.",
            style = MaterialTheme.typography.bodyMedium,
            color = AppColors.TextSecondary,
        )
        Spacer(Modifier.height(20.dp))
        Row {
            GlassButton("Cancel", onClick = onCancel, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(10.dp))
            GlassButton("Delete", onClick = onDelete, modifier = Modifier.weight(1f), kind = ButtonKind.DangerFilled)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DocTile(doc: DocItem, file: File, onClick: () -> Unit, onLongClick: () -> Unit) {
    val px = with(LocalDensity.current) { 220.dp.roundToPx() }
    val thumb: Bitmap? = produceState(initialValue = Thumbs.cached(file, px), file.path) {
        if (value == null && (doc.isImage || doc.isPdf)) value = Thumbs.load(file, doc.mime, px)
    }.value

    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, spring(dampingRatio = 0.65f, stiffness = 320f)) }
    val interaction = remember { MutableInteractionSource() }

    Column(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                val s = 0.9f + 0.1f * appear.value
                scaleX = s
                scaleY = s
                alpha = appear.value.coerceIn(0f, 1f)
            }
            .glass(RoundedCornerShape(22.dp))
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(8.dp)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(alpha = 0.05f)),
            contentAlignment = Alignment.Center,
        ) {
            if (thumb != null) {
                Image(
                    bitmap = thumb.asImageBitmap(),
                    contentDescription = doc.name,
                    contentScale = ContentScale.Crop,
                    alignment = if (doc.isPdf) Alignment.TopCenter else Alignment.Center,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        when {
                            doc.isPdf -> Icons.Rounded.PictureAsPdf
                            doc.isImage -> Icons.Rounded.Image
                            doc.mime.startsWith("text/") || doc.mime.contains("word") -> Icons.Rounded.Description
                            else -> Icons.Rounded.InsertDriveFile
                        },
                        contentDescription = null,
                        tint = AppColors.AccentLight,
                        modifier = Modifier.size(38.dp),
                    )
                    if (doc.extension.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text(doc.extension, style = MaterialTheme.typography.labelMedium, color = AppColors.TextTertiary)
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            doc.name,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Text(
            "${FileUtils.humanSize(doc.size)} · ${doc.dateLabel()}",
            style = MaterialTheme.typography.bodySmall,
            color = AppColors.TextTertiary,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
        )
    }
}

/* ------------------------------------------------------------------ */
/*  Full-screen image viewer (pinch to zoom, double-tap, hold for menu) */
/* ------------------------------------------------------------------ */

@Composable
fun ImageViewerScreen(
    event: Event,
    doc: DocItem,
    repo: Repository,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val save = rememberFileSaver()
    val file = remember(doc.id) { repo.docFile(event.id, doc) }
    val px = with(LocalDensity.current) { 1600.dp.roundToPx().coerceAtMost(2400) }
    val bitmap: Bitmap? = produceState<Bitmap?>(initialValue = null, file.path) {
        value = Thumbs.load(file, doc.mime, px)
    }.value

    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var showActions by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val transform = rememberTransformableState { zoom, pan, _ ->
        scale = (scale * zoom).coerceIn(1f, 6f)
        offset = if (scale > 1f) offset + pan else Offset.Zero
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.88f))
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = doc.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (scale > 1f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                } else {
                                    scale = 2.5f
                                }
                            },
                            onLongPress = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                showActions = true
                            },
                        )
                    }
                    .transformable(transform)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    },
            )
        }

        // Top glass bar
        Row(
            Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.6f), Color.Transparent)))
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassIconButton(Icons.Rounded.Close, "Close", onClose)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(doc.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${FileUtils.humanSize(doc.size)} · ${doc.dateLabel()}", style = MaterialTheme.typography.bodySmall, color = AppColors.TextSecondary)
            }
            GlassIconButton(Icons.Rounded.Share, "Share", { FileUtils.share(context, file, doc.mime, "Share image") })
            Spacer(Modifier.width(8.dp))
            GlassIconButton(Icons.Rounded.Download, "Save", { save(file, doc.name, doc.mime) })
        }

        Text(
            "Pinch to zoom · Double-tap · Hold for options",
            style = MaterialTheme.typography.bodySmall,
            color = AppColors.TextTertiary,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 18.dp),
        )
    }

    if (showActions) {
        DocActionSheet(
            doc = doc,
            onSave = { save(file, doc.name, doc.mime) },
            onShare = { FileUtils.share(context, file, doc.mime, "Share image") },
            onDelete = { confirmDelete = true },
            onDismiss = { showActions = false },
        )
    }
    if (confirmDelete) {
        ConfirmDeleteDocDialog(
            doc = doc,
            onCancel = { confirmDelete = false },
            onDelete = {
                confirmDelete = false
                onClose()
                repo.deleteDoc(event.id, doc)
            },
        )
    }
}
