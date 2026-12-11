package com.openminis.app.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.openminis.app.ui.settings.getAppearancePrefs
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

const val KEY_WALLPAPER_PRESET = "appearance.wallpaper_preset"
const val KEY_WALLPAPER_CUSTOM_PATH = "appearance.wallpaper_custom_path"
const val KEY_WALLPAPER_BLUR_DP = "appearance.wallpaper_blur_dp"
const val KEY_WALLPAPER_OVERLAY_ALPHA = "appearance.wallpaper_overlay_alpha"
const val KEY_WALLPAPER_DARK_DIM = "appearance.wallpaper_dark_dim"

enum class WallpaperPreset(
    val code: Int,
    val labelZh: String,
) {
    NONE(0, "关闭"),
    CUSTOM(1, "相册"),
    AURORA_WARM(2, "琉璃流体"),
    FOREST_MIST(3, "青黛山水"),
    MIDNIGHT_NEBULA(4, "暮色琥珀");

    companion object {
        fun fromCode(code: Int): WallpaperPreset =
            entries.firstOrNull { it.code == code } ?: NONE
    }
}

data class GlobalWallpaperConfig(
    val preset: WallpaperPreset = WallpaperPreset.NONE,
    val customImagePath: String? = null,
    val blurDp: Int = 18,
    val overlayAlpha: Float = 0.52f,
    val darkDimEnabled: Boolean = true,
) {
    val isActive: Boolean
        get() = preset != WallpaperPreset.NONE &&
            (preset != WallpaperPreset.CUSTOM || !customImagePath.isNullOrBlank())
}

object GlobalWallpaperStore {
    private val _config = MutableStateFlow(GlobalWallpaperConfig())
    val config: StateFlow<GlobalWallpaperConfig> = _config.asStateFlow()

    @Volatile
    private var loaded = false

    fun ensureLoaded(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            val prefs = getAppearancePrefs(context)
            val savedPath = prefs.getString(KEY_WALLPAPER_CUSTOM_PATH, null)
                ?.takeIf { File(it).exists() }
            val preset = WallpaperPreset.fromCode(
                prefs.getInt(KEY_WALLPAPER_PRESET, WallpaperPreset.NONE.code),
            )
            _config.value = GlobalWallpaperConfig(
                preset = if (preset == WallpaperPreset.CUSTOM && savedPath == null) {
                    WallpaperPreset.NONE
                } else {
                    preset
                },
                customImagePath = savedPath,
                blurDp = prefs.getInt(KEY_WALLPAPER_BLUR_DP, 18).coerceIn(0, 28),
                overlayAlpha = prefs.getFloat(KEY_WALLPAPER_OVERLAY_ALPHA, 0.52f).coerceIn(0f, 0.88f),
                darkDimEnabled = prefs.getBoolean(KEY_WALLPAPER_DARK_DIM, true),
            )
            loaded = true
        }
    }

    fun setPreset(context: Context, preset: WallpaperPreset) {
        ensureLoaded(context)
        getAppearancePrefs(context).edit().putInt(KEY_WALLPAPER_PRESET, preset.code).apply()
        _config.value = _config.value.copy(preset = preset)
    }

    fun setBlurDp(context: Context, blurDp: Int) {
        ensureLoaded(context)
        val clamped = blurDp.coerceIn(0, 28)
        getAppearancePrefs(context).edit().putInt(KEY_WALLPAPER_BLUR_DP, clamped).apply()
        _config.value = _config.value.copy(blurDp = clamped)
    }

    fun setOverlayAlpha(context: Context, alpha: Float) {
        ensureLoaded(context)
        val clamped = alpha.coerceIn(0f, 0.88f)
        getAppearancePrefs(context).edit().putFloat(KEY_WALLPAPER_OVERLAY_ALPHA, clamped).apply()
        _config.value = _config.value.copy(overlayAlpha = clamped)
    }

    fun setDarkDimEnabled(context: Context, enabled: Boolean) {
        ensureLoaded(context)
        getAppearancePrefs(context).edit().putBoolean(KEY_WALLPAPER_DARK_DIM, enabled).apply()
        _config.value = _config.value.copy(darkDimEnabled = enabled)
    }

    fun resetDefaults(context: Context) {
        ensureLoaded(context)
        getAppearancePrefs(context).edit()
            .putInt(KEY_WALLPAPER_PRESET, WallpaperPreset.NONE.code)
            .putInt(KEY_WALLPAPER_BLUR_DP, 18)
            .putFloat(KEY_WALLPAPER_OVERLAY_ALPHA, 0.52f)
            .putBoolean(KEY_WALLPAPER_DARK_DIM, true)
            .apply()
        _config.value = GlobalWallpaperConfig(
            preset = WallpaperPreset.NONE,
            customImagePath = _config.value.customImagePath,
            blurDp = 18,
            overlayAlpha = 0.52f,
            darkDimEnabled = true,
        )
    }

    suspend fun saveCustomImage(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        ensureLoaded(context)
        runCatching {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            val maxEdge = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
            var sampleSize = 1
            while (maxEdge / sampleSize > 1920) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bitmap = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return@withContext false

            val outFile = File(context.filesDir, "global_wallpaper_custom.jpg")
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, fos)
            }
            bitmap.recycle()

            val path = outFile.absolutePath
            val safeAlpha = _config.value.overlayAlpha.coerceAtLeast(0.52f)
            val safeBlur = _config.value.blurDp.coerceAtLeast(16)
            getAppearancePrefs(context).edit()
                .putString(KEY_WALLPAPER_CUSTOM_PATH, path)
                .putInt(KEY_WALLPAPER_PRESET, WallpaperPreset.CUSTOM.code)
                .putFloat(KEY_WALLPAPER_OVERLAY_ALPHA, safeAlpha)
                .putInt(KEY_WALLPAPER_BLUR_DP, safeBlur)
                .apply()
            _config.value = _config.value.copy(
                preset = WallpaperPreset.CUSTOM,
                customImagePath = path,
                overlayAlpha = safeAlpha,
                blurDp = safeBlur,
            )
            true
        }.getOrDefault(false)
    }
}

@Composable
fun rememberGlobalWallpaperActive(): Boolean {
    val context = LocalContext.current
    LaunchedEffect(Unit) { GlobalWallpaperStore.ensureLoaded(context) }
    val config by GlobalWallpaperStore.config.collectAsState()
    return config.isActive
}

@Composable
fun GlobalWallpaperBackdrop(
    modifier: Modifier = Modifier,
    overrideConfig: GlobalWallpaperConfig? = null,
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { GlobalWallpaperStore.ensureLoaded(context) }
    val storedConfig by GlobalWallpaperStore.config.collectAsState()
    val config = overrideConfig ?: storedConfig
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    if (!config.isActive) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        )
        return
    }

    val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && config.blurDp > 0) {
        Modifier.blur(config.blurDp.dp)
    } else {
        Modifier
    }

    Box(modifier = modifier.fillMaxSize()) {
        WallpaperArtworkLayer(
            preset = config.preset,
            customImagePath = config.customImagePath,
            isDark = isDark,
            modifier = Modifier
                .fillMaxSize()
                .then(blurModifier),
        )

        val effectiveAlpha = if (isDark && config.darkDimEnabled) {
            config.overlayAlpha.coerceAtLeast(0.42f)
        } else {
            config.overlayAlpha
        }
        val scrimColor = if (isDark) {
            Color(0xFF141311).copy(alpha = effectiveAlpha)
        } else {
            Color(0xFFFAF8F4).copy(alpha = effectiveAlpha)
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrimColor),
        )
    }
}

@Composable
fun WallpaperArtworkLayer(
    preset: WallpaperPreset,
    customImagePath: String?,
    isDark: Boolean,
    modifier: Modifier = Modifier,
) {
    when (preset) {
        WallpaperPreset.NONE -> {
            Box(modifier = modifier.background(MaterialTheme.colorScheme.background))
        }
        WallpaperPreset.CUSTOM -> {
            val bitmap by produceState<ImageBitmap?>(initialValue = null, customImagePath) {
                value = if (customImagePath.isNullOrBlank()) null
                else withContext(Dispatchers.IO) {
                    runCatching {
                        BitmapFactory.decodeFile(customImagePath)?.asImageBitmap()
                    }.getOrNull()
                }
            }
            val img = bitmap
            if (img != null) {
                Image(
                    bitmap = img,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = modifier,
                )
            } else {
                Box(modifier = modifier.background(MaterialTheme.colorScheme.background))
            }
        }
        WallpaperPreset.AURORA_WARM -> {
            // 琉璃流体：iOS 流动丝绸弧光带 + 细腻高光边缘线
            Canvas(modifier = modifier) {
                val w = size.width
                val h = size.height
                val baseColors = if (isDark) {
                    listOf(Color(0xFF211A24), Color(0xFF1A1D2C), Color(0xFF161924))
                } else {
                    listOf(Color(0xFFFDF4EB), Color(0xFFF1ECF8), Color(0xFFE7EFFC))
                }
                drawRect(Brush.linearGradient(colors = baseColors, start = Offset.Zero, end = Offset(w, h)))

                val ribbon1 = Path().apply {
                    moveTo(-w * 0.1f, h * 0.22f)
                    cubicTo(w * 0.22f, h * 0.10f, w * 0.55f, h * 0.40f, w * 1.1f, h * 0.24f)
                    lineTo(w * 1.1f, h * 0.52f)
                    cubicTo(w * 0.58f, h * 0.67f, w * 0.25f, h * 0.35f, -w * 0.1f, h * 0.48f)
                    close()
                }
                drawPath(
                    path = ribbon1,
                    brush = Brush.linearGradient(
                        colors = if (isDark) {
                            listOf(
                                Color(0xFFD97B59).copy(alpha = 0.32f),
                                Color(0xFFC46C9A).copy(alpha = 0.24f),
                                Color(0xFF5D87DE).copy(alpha = 0.28f),
                            )
                        } else {
                            listOf(
                                Color(0xFFF6A684).copy(alpha = 0.52f),
                                Color(0xFFE991B8).copy(alpha = 0.34f),
                                Color(0xFF7BA6FA).copy(alpha = 0.42f),
                            )
                        },
                        start = Offset(0f, h * 0.15f),
                        end = Offset(w, h * 0.55f),
                    ),
                )

                val ribbon2 = Path().apply {
                    moveTo(-w * 0.08f, h * 0.61f)
                    cubicTo(w * 0.30f, h * 0.46f, w * 0.62f, h * 0.76f, w * 1.1f, h * 0.56f)
                    lineTo(w * 1.1f, h * 0.90f)
                    cubicTo(w * 0.60f, h * 1.02f, w * 0.22f, h * 0.75f, -w * 0.08f, h * 0.90f)
                    close()
                }
                drawPath(
                    path = ribbon2,
                    brush = Brush.linearGradient(
                        colors = if (isDark) {
                            listOf(
                                Color(0xFF6991EB).copy(alpha = 0.28f),
                                Color(0xFF9E77D4).copy(alpha = 0.24f),
                                Color(0xFFD49D79).copy(alpha = 0.26f),
                            )
                        } else {
                            listOf(
                                Color(0xFF88B2FF).copy(alpha = 0.44f),
                                Color(0xFFC99CF7).copy(alpha = 0.34f),
                                Color(0xFFF9D2B4).copy(alpha = 0.46f),
                            )
                        },
                        start = Offset(w, h * 0.52f),
                        end = Offset(0f, h * 0.92f),
                    ),
                )

                val highlight1 = Path().apply {
                    moveTo(-w * 0.05f, h * 0.27f)
                    cubicTo(w * 0.26f, h * 0.16f, w * 0.58f, h * 0.46f, w * 1.05f, h * 0.29f)
                }
                drawPath(
                    path = highlight1,
                    color = Color.White.copy(alpha = if (isDark) 0.14f else 0.55f),
                    style = Stroke(width = 2.dp.toPx()),
                )

                val highlight2 = Path().apply {
                    moveTo(-w * 0.05f, h * 0.66f)
                    cubicTo(w * 0.30f, h * 0.52f, w * 0.62f, h * 0.80f, w * 1.05f, h * 0.61f)
                }
                drawPath(
                    path = highlight2,
                    color = Color.White.copy(alpha = if (isDark) 0.11f else 0.45f),
                    style = Stroke(width = 1.6.dp.toPx()),
                )
            }
        }
        WallpaperPreset.FOREST_MIST -> {
            // 青黛山水：东方留白远山层峦 + 柔和晨雾
            Canvas(modifier = modifier) {
                val w = size.width
                val h = size.height
                val skyColors = if (isDark) {
                    listOf(Color(0xFF151E1C), Color(0xFF1A2523), Color(0xFF1E2B28))
                } else {
                    listOf(Color(0xFFEBF2F0), Color(0xFFDCE8E4), Color(0xFFCEDFD9))
                }
                drawRect(Brush.verticalGradient(colors = skyColors))

                // 晨雾旭日
                drawCircle(
                    color = if (isDark) Color(0xFFD6E5DF).copy(alpha = 0.10f)
                    else Color(0xFFFFFAEE).copy(alpha = 0.72f),
                    radius = w * 0.11f,
                    center = Offset(w * 0.76f, h * 0.23f),
                )

                val m1 = Path().apply {
                    moveTo(0f, h * 0.41f)
                    quadraticTo(w * 0.26f, h * 0.31f, w * 0.54f, h * 0.38f)
                    quadraticTo(w * 0.80f, h * 0.44f, w, h * 0.35f)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(
                    path = m1,
                    brush = Brush.verticalGradient(
                        colors = if (isDark) {
                            listOf(Color(0xFF425D57).copy(alpha = 0.42f), Color(0xFF1D2926).copy(alpha = 0.15f))
                        } else {
                            listOf(Color(0xFF9BB7B0).copy(alpha = 0.48f), Color(0xFFDCE8E4).copy(alpha = 0.10f))
                        },
                        startY = h * 0.31f,
                        endY = h,
                    ),
                )

                val m2 = Path().apply {
                    moveTo(0f, h * 0.56f)
                    quadraticTo(w * 0.32f, h * 0.44f, w * 0.64f, h * 0.53f)
                    quadraticTo(w * 0.85f, h * 0.59f, w, h * 0.49f)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(
                    path = m2,
                    brush = Brush.verticalGradient(
                        colors = if (isDark) {
                            listOf(Color(0xFF334C46).copy(alpha = 0.52f), Color(0xFF16211F).copy(alpha = 0.22f))
                        } else {
                            listOf(Color(0xFF6F948D).copy(alpha = 0.52f), Color(0xFFB9CFC9).copy(alpha = 0.18f))
                        },
                        startY = h * 0.44f,
                        endY = h,
                    ),
                )

                val m3 = Path().apply {
                    moveTo(0f, h * 0.74f)
                    quadraticTo(w * 0.38f, h * 0.64f, w * 0.72f, h * 0.72f)
                    quadraticTo(w * 0.88f, h * 0.76f, w, h * 0.69f)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(
                    path = m3,
                    brush = Brush.verticalGradient(
                        colors = if (isDark) {
                            listOf(Color(0xFF253A35).copy(alpha = 0.62f), Color(0xFF111A18).copy(alpha = 0.35f))
                        } else {
                            listOf(Color(0xFF4A726B).copy(alpha = 0.54f), Color(0xFF84A6A0).copy(alpha = 0.25f))
                        },
                        startY = h * 0.64f,
                        endY = h,
                    ),
                )
            }
        }
        WallpaperPreset.MIDNIGHT_NEBULA -> {
            // 暮色琥珀：黑金天鹅绒底色 + 落日暖金琥珀余晖漫散柔光
            Canvas(modifier = modifier) {
                val w = size.width
                val h = size.height
                drawRect(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF131114),
                            Color(0xFF1E1719),
                            Color(0xFF291B17),
                        ),
                        start = Offset.Zero,
                        end = Offset(w * 0.25f, h),
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF6A5278).copy(alpha = 0.22f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.22f, h * 0.18f),
                        radius = size.maxDimension * 0.48f,
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFE5844E).copy(alpha = 0.48f),
                            Color(0xFFB8533D).copy(alpha = 0.22f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.55f, h * 0.88f),
                        radius = size.maxDimension * 0.64f,
                    ),
                )
                val duskWave = Path().apply {
                    moveTo(-w * 0.1f, h * 0.66f)
                    cubicTo(w * 0.20f, h * 0.55f, w * 0.58f, h * 0.77f, w * 1.1f, h * 0.61f)
                    lineTo(w * 1.1f, h * 1.05f)
                    lineTo(-w * 0.1f, h * 1.05f)
                    close()
                }
                drawPath(
                    path = duskWave,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color(0xFFF29E6B).copy(alpha = 0.18f),
                            Color(0xFFC96442).copy(alpha = 0.28f),
                            Color(0xFF6A5278).copy(alpha = 0.12f),
                        ),
                        start = Offset(0f, h * 0.55f),
                        end = Offset(w, h),
                    ),
                )
            }
        }
    }
}
