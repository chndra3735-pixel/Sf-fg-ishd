package com.example.ui.util

import android.graphics.Bitmap
import android.graphics.drawable.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.intercept.Interceptor
import coil.request.ImageRequest
import coil.request.ImageResult
import coil.size.Size
import coil.transform.Transformation
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Automatic client-side image quality restoration & polish pipeline for all
 * non-video links (SVIP frames, Level frames, badges, typing banners, DPs, icons).
 *
 * - Video URLs (.mp4, .webm, .mov, .m3u8, reels, etc.) are strictly excluded.
 * - Static images (PNG/JPG/WebP) get true 32-bit ARGB_8888 decoding, smart
 *   low-res upscaling, isolated pixel/speck repair, alpha-safe edge-preserving
 *   unsharp sharpening, and subtle contrast/vibrance polish.
 * - Animated images (GIF / animated WebP) NEVER get converted to static bitmaps
 *   (`allowConversionToBitmap(false)`); instead they keep 100% smooth animation
 *   and receive GPU FilterQuality.High + subtle real-time ColorMatrix polish.
 */
object MediaQualityEnhancer {

  private const val MAX_UPSCALE_OUTPUT_DIM = 1024
  private const val MAX_TRANSFORM_INPUT_DIM = 1280
  private const val MIN_UPSCALE_INPUT_DIM = 32
  private const val UPSCALE_TRIGGER_DIM = 768
  private const val MIN_VISIBLE_ALPHA = 8
  private const val SPECK_JUMP_THRESHOLD = 46f
  private const val SHARPEN_NOISE_FLOOR = 6f

  private val VIDEO_EXTENSIONS = listOf(
    ".mp4", ".webm", ".mov", ".m4v", ".mkv", ".avi", ".3gp", ".flv", ".m3u8", ".mpd", ".ts",
  )

  private val VIDEO_HOST_MARKERS = listOf(
    "youtube.com/watch",
    "youtu.be/",
    "youtube.com/shorts/",
    "instagram.com/reel/",
    "instagram.com/reels/",
    "instagram.com/p/",
    "vimeo.com/",
    "tiktok.com/",
  )

  private val GOOGLE_USER_CONTENT_SIZE_REGEX = Regex("""=s\d+(-c)?$""")
  private val GOOGLE_USER_CONTENT_WH_REGEX = Regex("""=[wh]\d+(-[wh]\d+)?(-c)?$""")
  private val INVISIBLE_CHARS_REGEX = Regex("""[\u200B-\u200D\uFEFF]""")

  /**
   * Subtle studio-HD GPU ColorMatrix used ONLY for live animated GIF / WebP drawables
   * (static bitmaps already receive this boost inside [HdRestorationTransformation]).
   */
  val liveAnimatedColorFilter: ColorFilter by lazy {
    val sat = 1.12f
    val invSat = 1f - sat
    val r = 0.213f * invSat
    val g = 0.715f * invSat
    val b = 0.072f * invSat

    val contrast = 1.07f
    val translate = (1f - contrast) * 128f + 3f

    val values = floatArrayOf(
      (r + sat) * contrast, g * contrast, b * contrast, 0f, translate,
      r * contrast, (g + sat) * contrast, b * contrast, 0f, translate,
      r * contrast, g * contrast, (b + sat) * contrast, 0f, translate,
      0f, 0f, 0f, 1f, 0f,
    )
    ColorFilter.colorMatrix(ColorMatrix(values))
  }

  /** Returns true when [raw] points to a video asset that must NOT be image-processed. */
  fun isVideoUrl(raw: String): Boolean {
    val clean = raw.trim().lowercase()
    if (clean.isEmpty()) return false
    if (clean.startsWith("data:video/")) return true
    if (VIDEO_HOST_MARKERS.any { clean.contains(it) }) return true
    val withoutQuery = clean.substringBefore('?').substringBefore('#')
    if (VIDEO_EXTENSIONS.any { withoutQuery.endsWith(it) }) return true
    if (clean.contains("mime=video") || clean.contains("contenttype=video")) return true
    return false
  }

  /**
   * Cleans pasted non-video URLs (removes accidental invisible characters/quotes)
   * and upgrades unsigned low-res Google image thumbnail suffixes to high-res.
   * Video links and signed URLs (Supabase/Firebase tokens) are returned untouched.
   */
  fun normalizeMediaLink(raw: String): String {
    val stripped = raw
      .replace(INVISIBLE_CHARS_REGEX, "")
      .trim()
      .trim('"', '\'', '<', '>')
    if (stripped.isEmpty()) return ""
    if (isVideoUrl(stripped)) return stripped
    // Never rewrite signed URLs with tokens/signatures
    val lower = stripped.lowercase()
    if (
      lower.contains("token=") ||
      lower.contains("signature=") ||
      lower.contains("x-amz-") ||
      lower.contains("sig=")
    ) {
      return stripped
    }
    if (lower.contains("googleusercontent.com/")) {
      if (GOOGLE_USER_CONTENT_SIZE_REGEX.containsMatchIn(stripped)) {
        val match = GOOGLE_USER_CONTENT_SIZE_REGEX.find(stripped)
        val suffix = match?.value.orEmpty()
        val sizeNum = suffix.removePrefix("=s").substringBefore('-').toIntOrNull() ?: 1024
        if (sizeNum in 1..767) {
          val cropSuffix = if (suffix.endsWith("-c")) "-c" else ""
          return GOOGLE_USER_CONTENT_SIZE_REGEX.replace(stripped, "=s1024$cropSuffix")
        }
      } else if (GOOGLE_USER_CONTENT_WH_REGEX.containsMatchIn(stripped)) {
        val match = GOOGLE_USER_CONTENT_WH_REGEX.find(stripped)
        val suffix = match?.value.orEmpty()
        val cropSuffix = if (suffix.endsWith("-c")) "-c" else ""
        return GOOGLE_USER_CONTENT_WH_REGEX.replace(stripped, "=s1024$cropSuffix")
      }
    }
    return stripped
  }

  /**
   * Core pure bitmap enhancement routine:
   * 1) Native-resolution isolated dead-pixel / speck repair (BEFORE upscaling!)
   * 2) Adaptive smart upscale for low-res assets
   * 3) Alpha-safe, thresholded 3x3 unsharp mask sharpening
   * 4) Micro-contrast & luxury vibrance polish (never touches alpha == 0 pixels)
   */
  fun enhanceBitmap(input: Bitmap): Bitmap {
    if (input.isRecycled) return input
    val srcW = input.width
    val srcH = input.height
    if (srcW < 8 || srcH < 8) return input
    val maxInputDim = max(srcW, srcH)
    if (maxInputDim > MAX_TRANSFORM_INPUT_DIM) return input

    // Step 1: Ensure software ARGB_8888 & heal isolated damaged specks at native resolution
    // so upscaling produces smooth defect-free edges instead of smearing specks into 2x2 blobs.
    val workingSource: Bitmap = try {
      val software = if (input.config == Bitmap.Config.ARGB_8888) {
        input
      } else {
        input.copy(Bitmap.Config.ARGB_8888, false) ?: return input
      }
      val healed = healIsolatedSpecks(software)
      if (healed !== software && software !== input) {
        software.recycle()
      }
      // Step 2: Adaptive 2x upscale for small/soft frames & badges
      val needsUpscale = maxInputDim in MIN_UPSCALE_INPUT_DIM until UPSCALE_TRIGGER_DIM
      if (needsUpscale) {
        val scale = min(2.0f, MAX_UPSCALE_OUTPUT_DIM.toFloat() / maxInputDim.toFloat())
        if (scale > 1.05f) {
          val dstW = (srcW * scale).roundToInt().coerceAtLeast(srcW)
          val dstH = (srcH * scale).roundToInt().coerceAtLeast(srcH)
          Bitmap.createScaledBitmap(healed, dstW, dstH, true).also {
            if (healed !== input && healed !== it) healed.recycle()
          }
        } else {
          healed
        }
      } else {
        healed
      }
    } catch (_: Throwable) {
      return input
    }

    val w = workingSource.width
    val h = workingSource.height
    val count = w * h
    if (count <= 0 || count > MAX_TRANSFORM_INPUT_DIM * MAX_TRANSFORM_INPUT_DIM) {
      return workingSource
    }

    val srcPixels = IntArray(count)
    val dstPixels = IntArray(count)
    return try {
      workingSource.getPixels(srcPixels, 0, w, 0, 0, w, h)

      // Adaptive sharpen strength: stronger for upscaled/small links, lighter for crisp HD assets
      val sharpenStrength = when {
        maxInputDim < 360 -> 0.56f
        maxInputDim < 640 -> 0.44f
        maxInputDim < 960 -> 0.34f
        else -> 0.24f
      }
      val contrast = if (maxInputDim < 640) 1.09f else 1.06f
      val saturation = if (maxInputDim < 640) 1.15f else 1.11f
      val brightnessLift = 2.5f

      for (y in 0 until h) {
        val row = y * w
        val hasTop = y > 0
        val hasBottom = y < h - 1
        for (x in 0 until w) {
          val idx = row + x
          val p = srcPixels[idx]
          val a = (p ushr 24) and 0xFF
          if (a <= MIN_VISIBLE_ALPHA) {
            // Preserve frame cutout transparency cleanly with zero fringe bleeding
            dstPixels[idx] = p
            continue
          }

          val cr = (p ushr 16) and 0xFF
          val cg = (p ushr 8) and 0xFF
          val cb = p and 0xFF

          // Gather opaque cardinal neighbors for alpha-safe unsharp mask
          var sumR = 0f
          var sumG = 0f
          var sumB = 0f
          var sumLum = 0f
          var wSum = 0f
          val cLum = 0.299f * cr + 0.587f * cg + 0.114f * cb

          if (hasTop) {
            val np = srcPixels[idx - w]
            if (((np ushr 24) and 0xFF) > MIN_VISIBLE_ALPHA) {
              val nr = (np ushr 16) and 0xFF
              val ng = (np ushr 8) and 0xFF
              val nb = np and 0xFF
              sumR += nr; sumG += ng; sumB += nb
              sumLum += 0.299f * nr + 0.587f * ng + 0.114f * nb
              wSum += 1f
            }
          }
          if (hasBottom) {
            val np = srcPixels[idx + w]
            if (((np ushr 24) and 0xFF) > MIN_VISIBLE_ALPHA) {
              val nr = (np ushr 16) and 0xFF
              val ng = (np ushr 8) and 0xFF
              val nb = np and 0xFF
              sumR += nr; sumG += ng; sumB += nb
              sumLum += 0.299f * nr + 0.587f * ng + 0.114f * nb
              wSum += 1f
            }
          }
          if (x > 0) {
            val np = srcPixels[idx - 1]
            if (((np ushr 24) and 0xFF) > MIN_VISIBLE_ALPHA) {
              val nr = (np ushr 16) and 0xFF
              val ng = (np ushr 8) and 0xFF
              val nb = np and 0xFF
              sumR += nr; sumG += ng; sumB += nb
              sumLum += 0.299f * nr + 0.587f * ng + 0.114f * nb
              wSum += 1f
            }
          }
          if (x < w - 1) {
            val np = srcPixels[idx + 1]
            if (((np ushr 24) and 0xFF) > MIN_VISIBLE_ALPHA) {
              val nr = (np ushr 16) and 0xFF
              val ng = (np ushr 8) and 0xFF
              val nb = np and 0xFF
              sumR += nr; sumG += ng; sumB += nb
              sumLum += 0.299f * nr + 0.587f * ng + 0.114f * nb
              wSum += 1f
            }
          }

          var fr = cr.toFloat()
          var fg = cg.toFloat()
          var fb = cb.toFloat()

          // Step 3: Thresholded alpha-safe unsharp mask sharpening
          if (wSum > 0f) {
            val avgLum = sumLum / wSum
            if (abs(cLum - avgLum) >= SHARPEN_NOISE_FLOOR) {
              val avgR = sumR / wSum
              val avgG = sumG / wSum
              val avgB = sumB / wSum
              val dr = (fr - avgR).coerceIn(-64f, 64f)
              val dg = (fg - avgG).coerceIn(-64f, 64f)
              val db = (fb - avgB).coerceIn(-64f, 64f)
              fr += dr * sharpenStrength
              fg += dg * sharpenStrength
              fb += db * sharpenStrength
            }
          }

          // Step 4: Micro-contrast, gentle shadow lift & luxury vibrance polish
          val lum = 0.299f * fr + 0.587f * fg + 0.114f * fb
          fr = lum + (fr - lum) * saturation
          fg = lum + (fg - lum) * saturation
          fb = lum + (fb - lum) * saturation

          fr = (fr - 128f) * contrast + 128f + brightnessLift
          fg = (fg - 128f) * contrast + 128f + brightnessLift
          fb = (fb - 128f) * contrast + 128f + brightnessLift

          val outR = fr.roundToInt().coerceIn(0, 255)
          val outG = fg.roundToInt().coerceIn(0, 255)
          val outB = fb.roundToInt().coerceIn(0, 255)
          dstPixels[idx] = (a shl 24) or (outR shl 16) or (outG shl 8) or outB
        }
      }

      val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
      out.setPixels(dstPixels, 0, w, 0, 0, w, h)
      if (workingSource !== input) {
        workingSource.recycle()
      }
      out
    } catch (_: Throwable) {
      if (workingSource !== input) {
        runCatching { workingSource.recycle() }
      }
      input
    }
  }

  /**
   * Repairs isolated 1-pixel stuck/damaged specks (e.g. JPEG speckle or link artifacts)
   * on opaque interior pixels at native resolution while leaving transparent cutouts untouched.
   */
  private fun healIsolatedSpecks(src: Bitmap): Bitmap {
    val w = src.width
    val h = src.height
    if (w < 3 || h < 3) return src
    val count = w * h
    val pixels = IntArray(count)
    src.getPixels(pixels, 0, w, 0, 0, w, h)
    var outPixels: IntArray? = null

    for (y in 1 until h - 1) {
      val row = y * w
      for (x in 1 until w - 1) {
        val idx = row + x
        val p = pixels[idx]
        val a = (p ushr 24) and 0xFF
        if (a <= 200) continue

        val nTop = pixels[idx - w]
        val nBot = pixels[idx + w]
        val nLeft = pixels[idx - 1]
        val nRight = pixels[idx + 1]
        if (
          ((nTop ushr 24) and 0xFF) <= 180 ||
          ((nBot ushr 24) and 0xFF) <= 180 ||
          ((nLeft ushr 24) and 0xFF) <= 180 ||
          ((nRight ushr 24) and 0xFF) <= 180
        ) continue

        val cr = (p ushr 16) and 0xFF
        val cg = (p ushr 8) and 0xFF
        val cb = p and 0xFF
        val cLum = 0.299f * cr + 0.587f * cg + 0.114f * cb

        val tr = (nTop ushr 16) and 0xFF; val tg = (nTop ushr 8) and 0xFF; val tb = nTop and 0xFF
        val br = (nBot ushr 16) and 0xFF; val bg = (nBot ushr 8) and 0xFF; val bb = nBot and 0xFF
        val lr = (nLeft ushr 16) and 0xFF; val lg = (nLeft ushr 8) and 0xFF; val lb = nLeft and 0xFF
        val rr = (nRight ushr 16) and 0xFF; val rg = (nRight ushr 8) and 0xFF; val rb = nRight and 0xFF

        val tl = 0.299f * tr + 0.587f * tg + 0.114f * tb
        val bl = 0.299f * br + 0.587f * bg + 0.114f * bb
        val ll = 0.299f * lr + 0.587f * lg + 0.114f * lb
        val rl = 0.299f * rr + 0.587f * rg + 0.114f * rb

        if (
          abs(cLum - tl) >= SPECK_JUMP_THRESHOLD &&
          abs(cLum - bl) >= SPECK_JUMP_THRESHOLD &&
          abs(cLum - ll) >= SPECK_JUMP_THRESHOLD &&
          abs(cLum - rl) >= SPECK_JUMP_THRESHOLD
        ) {
          val target = outPixels ?: pixels.copyOf().also { outPixels = it }
          val avgR = (tr + br + lr + rr) / 4f
          val avgG = (tg + bg + lg + rg) / 4f
          val avgB = (tb + bb + lb + rb) / 4f
          val outR = (cr * 0.15f + avgR * 0.85f).roundToInt().coerceIn(0, 255)
          val outG = (cg * 0.15f + avgG * 0.85f).roundToInt().coerceIn(0, 255)
          val outB = (cb * 0.15f + avgB * 0.85f).roundToInt().coerceIn(0, 255)
          target[idx] = (a shl 24) or (outR shl 16) or (outG shl 8) or outB
        }
      }
    }

    val modified = outPixels ?: return src
    return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
      setPixels(modified, 0, w, 0, 0, w, h)
    }
  }

  /**
   * Automatically trims uneven transparent padding around any uploaded/pasted frame
   * (Rocket, SVIP, Level, CP), re-centers the visible frame artwork dead-center on a
   * balanced square canvas so off-center or stretched links align perfectly around DPs.
   */
  fun autoFitAvatarFrame(input: Bitmap): Bitmap {
    if (input.isRecycled) return input
    val w = input.width
    val h = input.height
    if (w < 16 || h < 16 || max(w, h) > MAX_TRANSFORM_INPUT_DIM) return input

    return try {
      val software = if (input.config == Bitmap.Config.ARGB_8888) {
        input
      } else {
        input.copy(Bitmap.Config.ARGB_8888, false) ?: return input
      }
      val pixels = IntArray(w * h)
      software.getPixels(pixels, 0, w, 0, 0, w, h)

      var minX = w
      var minY = h
      var maxX = -1
      var maxY = -1
      val alphaThreshold = 18

      for (y in 0 until h) {
        val row = y * w
        for (x in 0 until w) {
          val a = (pixels[row + x] ushr 24) and 0xFF
          if (a >= alphaThreshold) {
            if (x < minX) minX = x
            if (x > maxX) maxX = x
            if (y < minY) minY = y
            if (y > maxY) maxY = y
          }
        }
      }

      if (maxX < minX || maxY < minY) {
        if (software !== input) software.recycle()
        return input
      }

      val contentW = maxX - minX + 1
      val contentH = maxY - minY + 1
      val minSide = min(contentW, contentH)
      val maxSide = max(contentW, contentH)
      if (minSide < 8) {
        if (software !== input) software.recycle()
        return input
      }

      // Check if frame is already reasonably square and centered within ~4% tolerance
      val leftPad = minX
      val rightPad = w - 1 - maxX
      val topPad = minY
      val botPad = h - 1 - maxY
      val aspectDiff = abs(w - h).toFloat() / max(w, h).toFloat()
      val horizImbalance = abs(leftPad - rightPad).toFloat() / w.toFloat()
      val vertImbalance = abs(topPad - botPad).toFloat() / h.toFloat()
      val contentCoverage = maxSide.toFloat() / max(w, h).toFloat()

      if (aspectDiff < 0.04f && horizImbalance < 0.04f && vertImbalance < 0.04f && contentCoverage in 0.86f..0.98f) {
        if (software !== input) software.recycle()
        return input
      }

      // Add subtle balanced 3% margin on all 4 sides so outer glows/crowns never clip
      val canvasSide = ((maxSide * 1.06f).roundToInt()).coerceIn(maxSide, MAX_TRANSFORM_INPUT_DIM)
      val out = Bitmap.createBitmap(canvasSide, canvasSide, Bitmap.Config.ARGB_8888)
      val canvas = android.graphics.Canvas(out)
      val srcRect = android.graphics.Rect(minX, minY, maxX + 1, maxY + 1)

      val targetMax = canvasSide * 0.94f
      val drawScale = targetMax / maxSide.toFloat()
      val drawW = contentW * drawScale
      val drawH = contentH * drawScale
      val left = (canvasSide - drawW) / 2f
      val top = (canvasSide - drawH) / 2f
      val dstRect = android.graphics.RectF(left, top, left + drawW, top + drawH)

      val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
      canvas.drawBitmap(software, srcRect, dstRect, paint)
      if (software !== input) software.recycle()
      out
    } catch (_: Throwable) {
      input
    }
  }
}

/**
 * Coil [Transformation] that restores and sharpens static PNG/JPG/WebP assets.
 * Animated GIFs / animated WebPs are skipped automatically by Coil when
 * `allowConversionToBitmap(false)` is set on the request.
 */
class HdRestorationTransformation : Transformation {
  override val cacheKey: String = "swar_hd_restore_v1"

  override suspend fun transform(input: Bitmap, size: Size): Bitmap =
    MediaQualityEnhancer.enhanceBitmap(input)
}

/**
 * Coil [Transformation] for avatar frames (Rocket, SVIP, Level, CP):
 * trims uneven margins, auto-centers on a balanced square canvas, then applies
 * full HD restoration & unsharp mask sharpening.
 */
class FrameAutoFitTransformation : Transformation {
  override val cacheKey: String = "swar_frame_autofit_hd_v1"

  override suspend fun transform(input: Bitmap, size: Size): Bitmap {
    val fitted = MediaQualityEnhancer.autoFitAvatarFrame(input)
    val enhanced = MediaQualityEnhancer.enhanceBitmap(fitted)
    if (fitted !== input && fitted !== enhanced) {
      runCatching { fitted.recycle() }
    }
    return enhanced
  }
}

/**
 * Global Coil [Interceptor] applying automatic quality restoration to ALL
 * non-video image requests (frames, badges, banners, DPs, icons, gifts).
 * Videos are strictly bypassed without modification.
 */
class EnhancedMediaQualityInterceptor : Interceptor {
  private val restorationTransformation = HdRestorationTransformation()

  override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
    val request = chain.request
    val rawData = request.data?.toString().orEmpty()
    if (MediaQualityEnhancer.isVideoUrl(rawData)) {
      return chain.proceed(request)
    }

    val normalizedData: Any = when (val d = request.data) {
      is String -> MediaQualityEnhancer.normalizeMediaLink(d).ifBlank { d }
      else -> d
    }

    val alreadyHasEnhancer = request.transformations.any {
      it is HdRestorationTransformation || it is FrameAutoFitTransformation
    }
    val updatedTransformations = if (alreadyHasEnhancer) {
      request.transformations
    } else {
      request.transformations + restorationTransformation
    }

    val enhancedRequest = request.newBuilder()
      .data(normalizedData)
      .allowRgb565(false)
      .allowHardware(false)
      // CRITICAL: keeps animated GIF & animated WebP drawables animating smoothly!
      .allowConversionToBitmap(false)
      .transformations(updatedTransformations)
      .build()

    return chain.proceed(enhancedRequest)
  }
}

/**
 * Drop-in replacement for Coil `AsyncImage` for frames, badges, banners, and pasted links.
 * Applies:
 * - URL cleanup & unsigned thumbnail upgrade (videos untouched)
 * - Optional automatic dead-center square frame fitting (`autoFitFrame = true`)
 * - `FilterQuality.High` crisp resampling
 * - Live GPU `ColorMatrix` enhancement ONLY when the loaded drawable is animated
 *   (so static images are never double-boosted after [HdRestorationTransformation]).
 */
@Composable
fun EnhancedMediaImage(
  model: Any?,
  contentDescription: String?,
  modifier: Modifier = Modifier,
  alignment: Alignment = Alignment.Center,
  contentScale: ContentScale = ContentScale.Fit,
  alpha: Float = 1f,
  autoFitFrame: Boolean = false,
) {
  val context = LocalContext.current
  val normalizedModel = remember(model) {
    when (model) {
      is String -> MediaQualityEnhancer.normalizeMediaLink(model).ifBlank { model }
      else -> model
    }
  }
  val effectiveModel = remember(normalizedModel, autoFitFrame, context) {
    if (autoFitFrame && normalizedModel != null && !MediaQualityEnhancer.isVideoUrl(normalizedModel.toString())) {
      ImageRequest.Builder(context)
        .data(normalizedModel)
        .allowRgb565(false)
        .allowHardware(false)
        .allowConversionToBitmap(false)
        .transformations(FrameAutoFitTransformation())
        .build()
    } else {
      normalizedModel
    }
  }
  var isAnimatedDrawable by remember(normalizedModel) { mutableStateOf(false) }

  AsyncImage(
    model = effectiveModel,
    contentDescription = contentDescription,
    modifier = modifier,
    alignment = alignment,
    contentScale = contentScale,
    alpha = alpha,
    filterQuality = FilterQuality.High,
    colorFilter = if (isAnimatedDrawable) MediaQualityEnhancer.liveAnimatedColorFilter else null,
    onState = { state ->
      if (state is AsyncImagePainter.State.Success) {
        isAnimatedDrawable = state.result.drawable is Animatable
      }
    },
  )
}
