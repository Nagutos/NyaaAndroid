package com.nagutos.nyaaandroid.ui.components

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.nagutos.nyaaandroid.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.saket.telephoto.zoomable.ZoomSpec
import me.saket.telephoto.zoomable.coil.ZoomableAsyncImage
import me.saket.telephoto.zoomable.rememberZoomableImageState
import me.saket.telephoto.zoomable.rememberZoomableState
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Full-screen viewer for the images of one description or comment: swipe between them,
 * pinch or double-tap to zoom, tap to hide the bars, swipe down or back to close, share, save.
 */
@Composable
fun ImageViewer(urls: List<String>, startIndex: Int, onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val pager = rememberPagerState(initialPage = startIndex) { urls.size }
        var barsVisible by rememberSaveable { mutableStateOf(true) }
        val currentUrl = proxifyImageUrl(urls[pager.currentPage])

        // Swipe down to close: the image follows the finger and the backdrop fades.
        val dragY = remember { Animatable(0f) }
        val closeDistance = with(LocalDensity.current) { 120.dp.toPx() }
        var zoomedIn by remember { mutableStateOf(false) }

        // Below Android 10, writing to Pictures needs the storage permission.
        val askStorage = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) scope.launch { saveImage(context, currentUrl) }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 1f - (abs(dragY.value) / (closeDistance * 3)).coerceAtMost(0.6f)))
        ) {
            HorizontalPager(
                state = pager,
                key = { it },
                beyondViewportPageCount = 1,
                modifier = Modifier
                    .fillMaxSize()
                    .offset { IntOffset(0, dragY.value.roundToInt()) }
                    .draggable(
                        orientation = Orientation.Vertical,
                        enabled = !zoomedIn,
                        state = rememberDraggableState { delta -> scope.launch { dragY.snapTo(dragY.value + delta) } },
                        onDragStopped = {
                            if (abs(dragY.value) > closeDistance) onDismiss() else dragY.animateTo(0f)
                        }
                    )
            ) { page ->
                ZoomablePage(
                    url = proxifyImageUrl(urls[page]),
                    isCurrent = page == pager.currentPage,
                    onTap = { barsVisible = !barsVisible },
                    onZoomChange = { zoomedIn = it }
                )
            }

            AnimatedVisibility(visible = barsVisible, enter = fadeIn(), exit = fadeOut()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.5f))
                        .safeDrawingPadding()
                        .padding(horizontal = 4.dp)
                ) {
                    Text(
                        text = if (urls.size > 1) "${pager.currentPage + 1} / ${urls.size}" else "",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f).padding(start = 12.dp)
                    )
                    IconButton(onClick = { scope.launch { shareImage(context, currentUrl) } }) {
                        Icon(Icons.Default.Share, contentDescription = stringResource(R.string.image_share), tint = Color.White)
                    }
                    IconButton(onClick = {
                        val needsPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
                        if (needsPermission) askStorage.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                        else scope.launch { saveImage(context, currentUrl) }
                    }) {
                        Icon(Icons.Default.Download, contentDescription = stringResource(R.string.image_save), tint = Color.White)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_close), tint = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun ZoomablePage(url: String, isCurrent: Boolean, onTap: () -> Unit, onZoomChange: (Boolean) -> Unit) {
    val context = LocalContext.current
    // The limit is a multiple of the image's own pixels: at Telephoto's default of 2x, a small
    // description image already fills the screen near that limit and barely zooms.
    val zoomState = rememberZoomableState(zoomSpec = ZoomSpec(maxZoomFactor = 10f))
    val imageState = rememberZoomableImageState(zoomState)
    var failed by remember(url) { mutableStateOf(false) }
    // Swiping down to close only while the current image is not zoomed: zoomed, a drag pans it.
    val zoomed = (zoomState.zoomFraction ?: 0f) > 0.01f
    LaunchedEffect(zoomed, isCurrent) { if (isCurrent) onZoomChange(zoomed) }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        ZoomableAsyncImage(
            model = remember(url) {
                ImageRequest.Builder(context)
                    .data(url)
                    .listener(onError = { _, _ -> failed = true })
                    .build()
            },
            contentDescription = stringResource(R.string.cd_zoom),
            state = imageState,
            modifier = Modifier.fillMaxSize(),
            onClick = { onTap() },
            // Telephoto's default jumps to the maximum (10x); 3x the fitted size is a useful first step.
            onDoubleClick = { state, centroid ->
                if (zoomed) state.resetZoom() else state.zoomBy(3f, centroid)
            }
        )
        when {
            failed -> Icon(
                Icons.Default.BrokenImage,
                contentDescription = stringResource(R.string.image_load_failed),
                tint = Color.White.copy(alpha = 0.7f)
            )
            !imageState.isImageDisplayed -> CircularProgressIndicator(color = Color.White)
        }
    }
}

/** The image's bytes as downloaded, from Coil's disk cache, and its file extension. */
private suspend fun imageBytes(context: Context, url: String): Pair<ByteArray, String>? = withContext(Dispatchers.IO) {
    val loader = context.imageLoader
    fun cached() = loader.diskCache?.openSnapshot(url)?.use { it.data.toFile().readBytes() }
    val bytes = cached() ?: run {
        // Not cached yet (still loading, or evicted): fetch it into the cache.
        loader.execute(ImageRequest.Builder(context).data(url).memoryCachePolicy(CachePolicy.DISABLED).build())
        cached()
    } ?: return@withContext null
    val mime = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        .also { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, it) }.outMimeType
    bytes to (mime?.substringAfter('/')?.replace("jpeg", "jpg") ?: "jpg")
}

private fun fileName(url: String, ext: String) = "nyaa_${url.hashCode().toUInt()}.$ext"

private suspend fun shareImage(context: Context, url: String) {
    val (bytes, ext) = imageBytes(context, url) ?: return toast(context, R.string.image_load_failed)
    val file = withContext(Dispatchers.IO) {
        File(context.cacheDir, "shared_images").apply { mkdirs() }.resolve(fileName(url, ext)).apply { writeBytes(bytes) }
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.images", file)
    val send = Intent(Intent.ACTION_SEND)
        .setType("image/$ext".replace("jpg", "jpeg"))
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(send, null))
}

private suspend fun saveImage(context: Context, url: String) {
    val (bytes, ext) = imageBytes(context, url) ?: return toast(context, R.string.image_load_failed)
    val saved = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName(url, ext))
            put(MediaStore.Images.Media.MIME_TYPE, "image/$ext".replace("jpg", "jpeg"))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/NyaaAndroid")
            }
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@withContext false
        runCatching { resolver.openOutputStream(uri)!!.use { it.write(bytes) } }
            .onFailure { resolver.delete(uri, null, null) }
            .isSuccess
    }
    toast(context, if (saved) R.string.image_saved else R.string.image_save_failed)
}

private fun toast(context: Context, message: Int) = Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
