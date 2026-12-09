package com.example.ui.components

import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Movie
import android.graphics.SurfaceTexture
import android.graphics.drawable.AnimatedImageDrawable
import android.media.MediaPlayer
import android.os.Build
import android.view.Surface
import android.view.TextureView
import android.widget.ImageView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.CustomAssetMediaManager
import com.example.data.CustomEntryAsset
import com.example.data.CustomFrameAsset
import com.example.data.CustomGiftAsset
import com.example.data.OwnerCustomAssetRepository
import com.example.data.PreparedCustomMedia
import com.example.ui.theme.AmberGold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.File

val LocalCustomAssetRepo = staticCompositionLocalOf<OwnerCustomAssetRepository?> { null }
val LocalCustomFramesMap = compositionLocalOf<Map<String, CustomFrameAsset>> { emptyMap() }
val LocalCustomGiftsMap = compositionLocalOf<Map<String, CustomGiftAsset>> { emptyMap() }
val LocalCustomEntriesMap = compositionLocalOf<Map<String, CustomEntryAsset>> { emptyMap() }

@Composable
fun CustomAssetVisual(
    collection: String,
    assetId: String,
    updatedAtMs: Long,
    mimeType: String,
    inlineBase64: String,
    chunkCount: Int,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    contentDescription: String? = null,
    preparedMedia: PreparedCustomMedia? = null,
    mutedAudio: Boolean = true
) {
    val context = LocalContext.current
    val repo = LocalCustomAssetRepo.current

    var resolvedFile by remember(assetId, updatedAtMs, preparedMedia) { mutableStateOf<File?>(null) }
    var decodedBitmap by remember(assetId, updatedAtMs, preparedMedia) { mutableStateOf<ImageBitmap?>(null) }
    var isLoading by remember(assetId, updatedAtMs, preparedMedia) { mutableStateOf(true) }

    val effectiveMime = preparedMedia?.mimeType ?: mimeType
    val isVideo = effectiveMime.startsWith("video/")
    val isAnimatedFormat = effectiveMime.contains("gif") ||
        (effectiveMime.contains("webp") && preparedMedia?.sourceFormat?.contains("ANIM") == true)

    LaunchedEffect(assetId, updatedAtMs, inlineBase64, chunkCount, preparedMedia) {
        isLoading = true
        if (preparedMedia != null) {
            if (isVideo || isAnimatedFormat) {
                val previewFile = withContext(Dispatchers.IO) {
                    val f = CustomAssetMediaManager.cacheFileForAsset(
                        context,
                        "preview_${preparedMedia.hashCode()}",
                        System.currentTimeMillis(),
                        preparedMedia.mimeType
                    )
                    f.writeBytes(preparedMedia.bytes)
                    f
                }
                resolvedFile = previewFile
                decodedBitmap = null
            } else {
                val bmp = withContext(Dispatchers.IO) {
                    BitmapFactory.decodeByteArray(preparedMedia.bytes, 0, preparedMedia.bytes.size)?.asImageBitmap()
                }
                decodedBitmap = bmp
                resolvedFile = null
            }
            isLoading = false
            return@LaunchedEffect
        }

        val file = if (repo != null) {
            repo.resolveAssetToCacheFile(
                context = context,
                collection = collection,
                assetId = assetId,
                updatedAtMs = updatedAtMs,
                mimeType = mimeType,
                inlineBase64 = inlineBase64,
                chunkCount = chunkCount
            )
        } else {
            null
        }
        resolvedFile = file
        if (file != null && !isVideo && !isAnimatedFormat) {
            decodedBitmap = withContext(Dispatchers.IO) {
                BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
            }
        }
        isLoading = false
    }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        when {
            isLoading -> {
                CircularProgressIndicator(
                    color = AmberGold,
                    strokeWidth = 2.dp,
                    modifier = Modifier.fillMaxSize(0.32f)
                )
            }
            isVideo && resolvedFile != null -> {
                val ratio = if (preparedMedia != null && preparedMedia.height > 0) {
                    (preparedMedia.width.toFloat() / preparedMedia.height.toFloat()).coerceIn(0.45f, 2.2f)
                } else {
                    1f
                }
                CustomMp4VideoPlayer(
                    file = resolvedFile!!,
                    animate = animate,
                    mutedAudio = mutedAudio,
                    modifier = Modifier
                        .fillMaxSize()
                        .aspectRatio(ratio, matchHeightConstraintsFirst = false)
                )
            }
            isAnimatedFormat && resolvedFile != null -> {
                CustomAnimatedImageFile(
                    file = resolvedFile!!,
                    animate = animate,
                    contentDescription = contentDescription,
                    modifier = Modifier.fillMaxSize()
                )
            }
            decodedBitmap != null -> {
                Image(
                    bitmap = decodedBitmap!!,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
            resolvedFile != null && !isVideo -> {
                val fallbackBmp = remember(resolvedFile!!.absolutePath) {
                    BitmapFactory.decodeFile(resolvedFile!!.absolutePath)?.asImageBitmap()
                }
                if (fallbackBmp != null) {
                    Image(
                        bitmap = fallbackBmp,
                        contentDescription = contentDescription,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

@Composable
private fun CustomAnimatedImageFile(
    file: File,
    animate: Boolean,
    contentDescription: String?,
    modifier: Modifier = Modifier
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val drawable = remember(file.absolutePath) {
            runCatching {
                val src = ImageDecoder.createSource(file)
                ImageDecoder.decodeDrawable(src)
            }.getOrNull()
        }
        if (drawable is AnimatedImageDrawable) {
            AndroidView(
                modifier = modifier,
                factory = { ctx ->
                    ImageView(ctx).apply {
                        scaleType = ImageView.ScaleType.FIT_CENTER
                        this.contentDescription = contentDescription
                        setImageDrawable(drawable)
                        if (animate) drawable.start() else drawable.stop()
                    }
                },
                update = { _ ->
                    if (animate) {
                        if (!drawable.isRunning) drawable.start()
                    } else {
                        if (drawable.isRunning) drawable.stop()
                    }
                }
            )
            return
        }
    }

    // Legacy / fallback Movie renderer or static Bitmap fallback
    @Suppress("DEPRECATION")
    val movie = remember(file.absolutePath) {
        runCatching {
            val bytes = file.readBytes()
            Movie.decodeStream(ByteArrayInputStream(bytes))
        }.getOrNull()
    }

    if (movie != null && movie.duration() > 0) {
        var elapsedMs by remember(file.absolutePath) { mutableLongStateOf(0L) }
        LaunchedEffect(animate, file.absolutePath) {
            if (!animate) {
                elapsedMs = 0L
                return@LaunchedEffect
            }
            val start = withFrameMillis { it }
            while (isActive) {
                val now = withFrameMillis { it }
                elapsedMs = (now - start) % movie.duration().coerceAtLeast(1)
            }
        }
        Canvas(modifier = modifier) {
            val mw = movie.width().coerceAtLeast(1).toFloat()
            val mh = movie.height().coerceAtLeast(1).toFloat()
            val scale = kotlin.math.min(size.width / mw, size.height / mh)
            val dx = (size.width - mw * scale) / 2f
            val dy = (size.height - mh * scale) / 2f
            movie.setTime(elapsedMs.toInt())
            drawIntoCanvas { canvas ->
                val nc = canvas.nativeCanvas
                nc.save()
                nc.translate(dx, dy)
                nc.scale(scale, scale)
                movie.draw(nc, 0f, 0f)
                nc.restore()
            }
        }
    } else {
        val staticBmp = remember(file.absolutePath) {
            BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
        }
        if (staticBmp != null) {
            Image(
                bitmap = staticBmp,
                contentDescription = contentDescription,
                contentScale = ContentScale.Fit,
                modifier = modifier
            )
        }
    }
}

@Composable
private fun CustomMp4VideoPlayer(
    file: File,
    animate: Boolean,
    mutedAudio: Boolean,
    modifier: Modifier = Modifier
) {
    val playerHolder = remember { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(file.absolutePath) {
        onDispose {
            runCatching {
                playerHolder.value?.stop()
                playerHolder.value?.release()
            }
            playerHolder.value = null
        }
    }

    LaunchedEffect(animate) {
        val mp = playerHolder.value ?: return@LaunchedEffect
        runCatching {
            if (animate && !mp.isPlaying) mp.start()
            else if (!animate && mp.isPlaying) mp.pause()
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            TextureView(ctx).apply {
                isOpaque = false
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                        runCatching {
                            val mp = MediaPlayer().apply {
                                setDataSource(file.absolutePath)
                                setSurface(Surface(surface))
                                isLooping = true
                                if (mutedAudio) setVolume(0f, 0f) else setVolume(0.75f, 0.75f)
                                setOnPreparedListener { ready ->
                                    if (animate) ready.start()
                                }
                                prepareAsync()
                            }
                            playerHolder.value = mp
                        }
                    }

                    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) = Unit

                    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                        runCatching {
                            playerHolder.value?.stop()
                            playerHolder.value?.release()
                        }
                        playerHolder.value = null
                        return true
                    }

                    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                }
            }
        }
    )
}
