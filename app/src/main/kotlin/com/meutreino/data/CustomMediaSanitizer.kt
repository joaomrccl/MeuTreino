package com.meutreino.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer

object CustomMediaSanitizer {
  private const val MAX_IMAGE_DIM = 1080

  private fun mediaDir(context: Context): File = File(context.filesDir, "custom_media").apply { mkdirs() }

  fun posterFileForVideo(videoPath: String): File? {
    if (!videoPath.endsWith(".mp4", ignoreCase = true)) return null
    val poster = File(videoPath.removeSuffix(".mp4") + "_thumb.webp")
    return if (poster.exists() && poster.length() > 128L) poster else null
  }

  /**
   * Copies user-picked photo, GIF, or video into app-private storage while stripping EXIF/GPS/location metadata.
   */
  suspend fun importSanitizedMedia(
    context: Context,
    sourceUri: Uri,
    filePrefix: String,
  ): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
      val mime = context.contentResolver.getType(sourceUri)?.lowercase().orEmpty()
      val dir = mediaDir(context)

      when {
        mime.startsWith("video/") -> {
          val dest = File(dir, "$filePrefix.mp4")
          remuxVideoWithoutLocation(context, sourceUri, dest)
          generateVideoPoster(dest)
          dest.absolutePath
        }

        mime == "image/gif" -> {
          val dest = File(dir, "$filePrefix.gif")
          val rawBytes = context.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() }
            ?: error("Não foi possível ler o GIF.")
          dest.writeBytes(stripGifComments(rawBytes))
          dest.absolutePath
        }

        else -> {
          // Static image: ImageDecoder respects EXIF orientation and re-encoding to WebP strips 100% of EXIF/GPS tags
          val source = ImageDecoder.createSource(context.contentResolver, sourceUri)
          val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val w = info.size.width
            val h = info.size.height
            val maxSide = maxOf(w, h)
            if (maxSide > MAX_IMAGE_DIM && maxSide > 0) {
              val ratio = MAX_IMAGE_DIM.toFloat() / maxSide.toFloat()
              decoder.setTargetSize(
                (w * ratio).toInt().coerceAtLeast(1),
                (h * ratio).toInt().coerceAtLeast(1),
              )
            }
          }
          val dest = File(dir, "$filePrefix.webp")
          dest.outputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSY, 88, out)
          }
          bitmap.recycle()
          dest.absolutePath
        }
      }
    }
  }

  private fun remuxVideoWithoutLocation(context: Context, uri: Uri, dest: File) {
    val extractor = MediaExtractor()
    var muxer: MediaMuxer? = null
    try {
      extractor.setDataSource(context, uri, null)
      val trackCount = extractor.trackCount
      val tmp = File(dest.parentFile, "${dest.name}.tmp")
      muxer = MediaMuxer(tmp.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

      val trackIndexMap = mutableMapOf<Int, Int>()
      var maxBufferSize = 256 * 1024
      for (i in 0 until trackCount) {
        val format = extractor.getTrackFormat(i)
        val trackMime = format.getString(MediaFormat.KEY_MIME).orEmpty()
        if (trackMime.startsWith("video/") || trackMime.startsWith("audio/")) {
          extractor.selectTrack(i)
          trackIndexMap[i] = muxer.addTrack(format)
          if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
            maxBufferSize = maxOf(maxBufferSize, format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
          }
        }
      }
      require(trackIndexMap.isNotEmpty()) { "Formato de vídeo não suportado." }

      // Preserve rotation hint without copying GPS/location metadata
      runCatching {
        val retriever = MediaMetadataRetriever()
        retriever.setDataSource(context, uri)
        val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull()
        retriever.release()
        if (rot != null && (rot == 0 || rot == 90 || rot == 180 || rot == 270)) {
          muxer.setOrientationHint(rot)
        }
      }

      muxer.start()
      val buffer = ByteBuffer.allocate(maxBufferSize.coerceAtMost(2 * 1024 * 1024))
      val info = MediaCodec.BufferInfo()
      while (true) {
        info.offset = 0
        info.size = extractor.readSampleData(buffer, 0)
        if (info.size < 0) break
        info.presentationTimeUs = extractor.sampleTime
        val sampleFlags = extractor.sampleFlags
        var codecFlags = 0
        if ((sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
          codecFlags = codecFlags or MediaCodec.BUFFER_FLAG_KEY_FRAME
        }
        info.flags = codecFlags
        val muxTrack = trackIndexMap[extractor.sampleTrackIndex]
        if (muxTrack != null) {
          muxer.writeSampleData(muxTrack, buffer, info)
        }
        extractor.advance()
      }
      muxer.stop()
      muxer.release()
      muxer = null
      tmp.renameTo(dest)
    } finally {
      runCatching { muxer?.release() }
      runCatching { extractor.release() }
    }
  }

  private fun generateVideoPoster(videoFile: File) {
    runCatching {
      val retriever = MediaMetadataRetriever()
      try {
        retriever.setDataSource(videoFile.absolutePath)
        val frame = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: return
        val poster = File(videoFile.absolutePath.removeSuffix(".mp4") + "_thumb.webp")
        poster.outputStream().use { out ->
          frame.compress(Bitmap.CompressFormat.WEBP_LOSSY, 82, out)
        }
        frame.recycle()
      } finally {
        retriever.release()
      }
    }
  }

  /**
   * Strips GIF comment extension blocks (0x21 0xFE) while keeping animation frames intact.
   */
  internal fun stripGifComments(input: ByteArray): ByteArray {
    if (input.size < 13) return input
    val out = ByteArrayOutputStream(input.size)
    var i = 0
    // Copy header (6 bytes) + logical screen descriptor (7 bytes)
    out.write(input, 0, 13)
    val packed = input[10].toInt() and 0xFF
    i = 13
    if ((packed and 0x80) != 0) {
      val gctSize = 3 * (1 shl ((packed and 0x07) + 1))
      if (i + gctSize <= input.size) {
        out.write(input, i, gctSize)
        i += gctSize
      }
    }
    while (i < input.size) {
      val b = input[i].toInt() and 0xFF
      if (b == 0x21 && i + 1 < input.size && (input[i + 1].toInt() and 0xFF) == 0xFE) {
        // Skip comment extension + its sub-blocks
        i += 2
        while (i < input.size) {
          val subLen = input[i].toInt() and 0xFF
          i += 1 + subLen
          if (subLen == 0) break
        }
      } else {
        out.write(b)
        i++
      }
    }
    return out.toByteArray()
  }
}
