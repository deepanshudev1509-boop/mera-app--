package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.pdf.PdfRenderer
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Base64
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.graphics.PathParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.coroutines.resume
import kotlin.math.max
import kotlin.math.min

data class PreparedCustomMedia(
    val displayName: String,
    val mimeType: String,
    val sourceFormat: String,
    val width: Int,
    val height: Int,
    val bytes: ByteArray
) {
    val fileSizeBytes: Long get() = bytes.size.toLong()
}

object CustomAssetMediaManager {
    private const val MAX_SINGLE_DOC_BYTES = 350_000
    private const val MAX_VIDEO_BYTES = 3_000_000
    private const val MAX_IMAGE_EDGE_PX = 768
    const val CHUNK_BASE64_LENGTH = 480_000

    suspend fun prepareFromUri(
        context: Context,
        uri: Uri,
        allowVideo: Boolean
    ): Result<PreparedCustomMedia> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val rawMime = resolver.getType(uri).orEmpty().lowercase()
            val fileName = queryDisplayName(context, uri)
            val ext = fileName.substringAfterLast('.', "").lowercase()

            val effectiveMime = when {
                rawMime.isNotBlank() && rawMime != "application/octet-stream" -> rawMime
                ext == "pdf" -> "application/pdf"
                ext == "svg" -> "image/svg+xml"
                ext == "gif" -> "image/gif"
                ext == "webp" -> "image/webp"
                ext == "png" -> "image/png"
                ext == "jpg" || ext == "jpeg" -> "image/jpeg"
                ext == "mp4" -> "video/mp4"
                else -> "image/png"
            }

            when {
                effectiveMime == "application/pdf" || ext == "pdf" -> {
                    renderPdfFirstPage(context, uri, fileName)
                }
                effectiveMime.startsWith("video/") || ext == "mp4" -> {
                    require(allowVideo) { "Video files are supported for Gifts and Entries. Pick PNG, JPG, WebP, GIF, SVG, or PDF for Frames." }
                    prepareVideo(context, uri, fileName)
                }
                effectiveMime == "image/svg+xml" || ext == "svg" -> {
                    prepareSvg(context, uri, fileName)
                }
                effectiveMime == "image/gif" || ext == "gif" -> {
                    prepareGif(context, uri, fileName)
                }
                else -> {
                    prepareRasterImage(context, uri, effectiveMime, fileName)
                }
            }
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String {
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = c.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { "asset" } ?: "asset"
    }

    private fun readAllBytesLimited(context: Context, uri: Uri, maxBytes: Int): ByteArray {
        val stream = context.contentResolver.openInputStream(uri)
            ?: error("Could not read selected file.")
        return stream.use { input ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                total += read
                if (total > maxBytes) {
                    error("File is too large (${total / 1024} KB). Please choose a file under ${maxBytes / 1024} KB.")
                }
                out.write(buf, 0, read)
            }
            out.toByteArray()
        }
    }

    private fun renderPdfFirstPage(
        context: Context,
        uri: Uri,
        fileName: String
    ): PreparedCustomMedia {
        val pfd = context.contentResolver.openFileDescriptor(uri, "r")
            ?: error("Unable to open PDF file.")
        return pfd.use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                check(renderer.pageCount > 0) { "Selected PDF has no pages." }
                renderer.openPage(0).use { page ->
                    val ratio = MAX_IMAGE_EDGE_PX.toFloat() / max(1, max(page.width, page.height)).toFloat()
                    val scale = ratio.coerceIn(0.5f, 3.0f)
                    val outW = (page.width * scale).toInt().coerceIn(240, 1024)
                    val outH = (page.height * scale).toInt().coerceIn(240, 1024)
                    val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(android.graphics.Color.TRANSPARENT)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    val pngBytes = compressBitmapToLimit(bitmap, preferAlpha = true)
                    bitmap.recycle()
                    PreparedCustomMedia(
                        displayName = fileName.substringBeforeLast('.').ifBlank { "PDF Asset" },
                        mimeType = "image/png",
                        sourceFormat = "PDF→PNG",
                        width = outW,
                        height = outH,
                        bytes = pngBytes
                    )
                }
            }
        }
    }

    private suspend fun prepareSvg(
        context: Context,
        uri: Uri,
        fileName: String
    ): PreparedCustomMedia {
        val raw = readAllBytesLimited(context, uri, 512 * 1024)
        val svgText = raw.toString(Charsets.UTF_8)
            .replace(Regex("(?is)<script[^>]*>.*?</script>"), "")
            .trim()
        require(svgText.contains("<svg", ignoreCase = true)) { "Invalid SVG file." }

        val webBitmap = withTimeoutOrNull(3500L) {
            rasterizeSvgViaWebView(context, svgText)
        }
        val bitmap = webBitmap ?: rasterizeSimpleSvgPaths(svgText)
        val outBytes = compressBitmapToLimit(bitmap, preferAlpha = true)
        val w = bitmap.width
        val h = bitmap.height
        bitmap.recycle()
        return PreparedCustomMedia(
            displayName = fileName.substringBeforeLast('.').ifBlank { "SVG Asset" },
            mimeType = "image/png",
            sourceFormat = "SVG→PNG",
            width = w,
            height = h,
            bytes = outBytes
        )
    }

    private suspend fun rasterizeSvgViaWebView(context: Context, svgText: String): Bitmap? =
        withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { cont ->
                runCatching {
                    val sizePx = 512
                    val webView = WebView(context.applicationContext)
                    webView.setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    webView.settings.javaScriptEnabled = false
                    webView.settings.useWideViewPort = true
                    webView.settings.loadWithOverviewMode = true
                    webView.layout(0, 0, sizePx, sizePx)
                    val html = """
                        <html><body style="margin:0;padding:0;background:transparent;display:flex;align-items:center;justify-content:center;width:100vw;height:100vh;">
                        <div style="width:100%;height:100%;display:flex;align-items:center;justify-content:center;">$svgText</div>
                        </body></html>
                    """.trimIndent()
                    webView.webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            view?.postDelayed({
                                val bmp = runCatching {
                                    val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
                                    out.eraseColor(android.graphics.Color.TRANSPARENT)
                                    val canvas = Canvas(out)
                                    view.draw(canvas)
                                    out
                                }.getOrNull()
                                runCatching { view.destroy() }
                                if (cont.isActive) cont.resume(bmp)
                            }, 160L)
                        }
                    }
                    webView.loadDataWithBaseURL(null, html, "text/html", "utf-8", null)
                }.onFailure {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }

    private fun rasterizeSimpleSvgPaths(svgText: String): Bitmap {
        val sizePx = 512
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        out.eraseColor(android.graphics.Color.TRANSPARENT)
        val canvas = Canvas(out)
        val viewBoxMatch = Regex("""viewBox\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(svgText)
        val vbParts = viewBoxMatch?.groupValues?.getOrNull(1)
            ?.trim()?.split(Regex("""[\s,]+"""))?.mapNotNull { it.toFloatOrNull() }
        val vbW = vbParts?.getOrNull(2)?.takeIf { it > 0f } ?: 512f
        val vbH = vbParts?.getOrNull(3)?.takeIf { it > 0f } ?: 512f
        val scale = min(sizePx / vbW, sizePx / vbH)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFD4AF37.toInt()
            style = Paint.Style.FILL
        }
        val pathRegex = Regex("""<path[^>]*d\s*=\s*["']([^"']+)["'][^>]*>""", RegexOption.IGNORE_CASE)
        var drawn = false
        for (match in pathRegex.findAll(svgText)) {
            val d = match.groupValues[1]
            runCatching {
                val path = PathParser.createPathFromPathData(d) ?: Path()
                val matrix = Matrix().apply { setScale(scale, scale) }
                path.transform(matrix)
                val fillMatch = Regex("""fill\s*=\s*["'](#[0-9a-fA-F]{6,8})["']""").find(match.value)
                paint.color = runCatching {
                    android.graphics.Color.parseColor(fillMatch?.groupValues?.getOrNull(1) ?: "#D4AF37")
                }.getOrDefault(0xFFD4AF37.toInt())
                canvas.drawPath(path, paint)
                drawn = true
            }
        }
        if (!drawn) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 28f
            canvas.drawCircle(sizePx / 2f, sizePx / 2f, sizePx * 0.42f, paint)
        }
        return out
    }

    private fun prepareGif(
        context: Context,
        uri: Uri,
        fileName: String
    ): PreparedCustomMedia {
        val raw = readAllBytesLimited(context, uri, 2_500_000)
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(raw, 0, raw.size, opts)
        val w = opts.outWidth.coerceAtLeast(1)
        val h = opts.outHeight.coerceAtLeast(1)
        return PreparedCustomMedia(
            displayName = fileName.substringBeforeLast('.').ifBlank { "Animated GIF" },
            mimeType = "image/gif",
            sourceFormat = "GIF",
            width = w,
            height = h,
            bytes = raw
        )
    }

    private fun prepareVideo(
        context: Context,
        uri: Uri,
        fileName: String
    ): PreparedCustomMedia {
        val raw = readAllBytesLimited(context, uri, MAX_VIDEO_BYTES)
        val tempFile = File.createTempFile("custom_vid_", ".mp4", context.cacheDir)
        return try {
            tempFile.writeBytes(raw)
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(tempFile.absolutePath)
                val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 720
                val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 720
                val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                require(duration > 0L) { "Selected MP4 video appears invalid or empty." }
                PreparedCustomMedia(
                    displayName = fileName.substringBeforeLast('.').ifBlank { "Motion Video" },
                    mimeType = "video/mp4",
                    sourceFormat = "MP4",
                    width = w,
                    height = h,
                    bytes = raw
                )
            } finally {
                runCatching { retriever.release() }
            }
        } finally {
            runCatching { tempFile.delete() }
        }
    }

    private fun prepareRasterImage(
        context: Context,
        uri: Uri,
        mimeType: String,
        fileName: String
    ): PreparedCustomMedia {
        val raw = readAllBytesLimited(context, uri, 8 * 1024 * 1024)
        val isAnimatedWebp = mimeType.contains("webp") && raw.decodeToStringIfHeaderContainsAnim()
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(raw, 0, raw.size, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Unsupported or corrupted image file." }

        if (isAnimatedWebp && raw.size <= 2_500_000) {
            return PreparedCustomMedia(
                displayName = fileName.substringBeforeLast('.').ifBlank { "Animated WebP" },
                mimeType = "image/webp",
                sourceFormat = "WEBP-ANIM",
                width = bounds.outWidth,
                height = bounds.outHeight,
                bytes = raw
            )
        }

        val maxDim = max(bounds.outWidth, bounds.outHeight)
        if (raw.size <= MAX_SINGLE_DOC_BYTES && maxDim <= 1024) {
            val fmt = when {
                mimeType.contains("webp") -> "WEBP"
                mimeType.contains("jpeg") || mimeType.contains("jpg") -> "JPG"
                else -> "PNG"
            }
            return PreparedCustomMedia(
                displayName = fileName.substringBeforeLast('.').ifBlank { "Custom Image" },
                mimeType = mimeType,
                sourceFormat = fmt,
                width = bounds.outWidth,
                height = bounds.outHeight,
                bytes = raw
            )
        }

        val sample = max(1, maxDim / MAX_IMAGE_EDGE_PX)
        val decoded = BitmapFactory.decodeByteArray(
            raw,
            0,
            raw.size,
            BitmapFactory.Options().apply { inSampleSize = sample }
        ) ?: error("Could not decode selected image.")

        val scale = min(1f, MAX_IMAGE_EDGE_PX.toFloat() / max(decoded.width, decoded.height).toFloat())
        val finalBitmap = if (scale < 0.99f) {
            val w = (decoded.width * scale).toInt().coerceAtLeast(1)
            val h = (decoded.height * scale).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(decoded, w, h, true).also {
                if (it !== decoded) decoded.recycle()
            }
        } else {
            decoded
        }

        val hasAlpha = finalBitmap.hasAlpha()
        val outBytes = compressBitmapToLimit(finalBitmap, preferAlpha = hasAlpha)
        val outMime = if (hasAlpha) "image/png" else "image/webp"
        val outFmt = if (hasAlpha) "PNG" else "WEBP"
        val outW = finalBitmap.width
        val outH = finalBitmap.height
        finalBitmap.recycle()

        return PreparedCustomMedia(
            displayName = fileName.substringBeforeLast('.').ifBlank { "Custom Image" },
            mimeType = outMime,
            sourceFormat = outFmt,
            width = outW,
            height = outH,
            bytes = outBytes
        )
    }

    private fun ByteArray.decodeToStringIfHeaderContainsAnim(): Boolean {
        if (size < 64) return false
        val header = String(this, 0, min(size, 128), Charsets.US_ASCII)
        return header.contains("ANIM")
    }

    @Suppress("DEPRECATION")
    private fun compressBitmapToLimit(bitmap: Bitmap, preferAlpha: Boolean): ByteArray {
        val stream = ByteArrayOutputStream()
        if (preferAlpha) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
            if (stream.size() <= MAX_SINGLE_DOC_BYTES * 3) return stream.toByteArray()
            stream.reset()
            val fmt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                Bitmap.CompressFormat.WEBP
            }
            bitmap.compress(fmt, 88, stream)
            return stream.toByteArray()
        } else {
            var q = 90
            while (q >= 60) {
                stream.reset()
                bitmap.compress(Bitmap.CompressFormat.JPEG, q, stream)
                if (stream.size() <= MAX_SINGLE_DOC_BYTES) break
                q -= 10
            }
            return stream.toByteArray()
        }
    }

    fun encodePayload(bytes: ByteArray): Pair<String, List<String>> {
        val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
        if (b64.length <= CHUNK_BASE64_LENGTH) {
            return b64 to emptyList()
        }
        val chunks = mutableListOf<String>()
        var idx = 0
        while (idx < b64.length) {
            val end = min(b64.length, idx + CHUNK_BASE64_LENGTH)
            chunks.add(b64.substring(idx, end))
            idx = end
        }
        return "" to chunks
    }

    fun cacheFileForAsset(
        context: Context,
        assetId: String,
        updatedAtMs: Long,
        mimeType: String
    ): File {
        val dir = File(context.cacheDir, "custom_assets").apply { mkdirs() }
        val ext = when {
            mimeType.contains("mp4") -> "mp4"
            mimeType.contains("gif") -> "gif"
            mimeType.contains("webp") -> "webp"
            mimeType.contains("jpeg") || mimeType.contains("jpg") -> "jpg"
            else -> "png"
        }
        return File(dir, "${assetId}_${updatedAtMs}.$ext")
    }
}
