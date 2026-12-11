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
import androidx.compose.ui.graphics.asImageBitmap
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
    AURORA_WARM(2, "极光暖霞"),
    FOREST_MIST(3, "森林晨雾"),
    MIDNIGHT_NEBULA(4, "暗夜星云");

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
            Canvas(modifier = modifier) {
                val baseColors = if (isDark) {
                    listOf(Color(0xFF281D1A), Color(0xFF1A1F2E), Color(0xFF231B24))
                } else {
                    listOf(Color(0xFFFBF5EE), Color(0xFFEDF0FA), Color(0xFFF7EFEA))
                }
                drawRect(Brush.linearGradient(colors = baseColors))
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFE0764C).copy(alpha = if (isDark) 0.34f else 0.38f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.2f, size.height * 0.18f),
                        radius = size.maxDimension * 0.55f,
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF5888F8).copy(alpha = if (isDark) 0.26f else 0.30f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.85f, size.height * 0.36f),
                        radius = size.maxDimension * 0.52f,
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFA47AEE).copy(alpha = if (isDark) 0.22f else 0.24f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.42f, size.height * 0.84f),
                        radius = size.maxDimension * 0.54f,
                    ),
                )
            }
        }
        WallpaperPreset.FOREST_MIST -> {
            Canvas(modifier = modifier) {
                val baseColors = if (isDark) {
                    listOf(Color(0xFF17221D), Color(0xFF181D1E), Color(0xFF141B17))
                } else {
                    listOf(Color(0xFFE9F2EC), Color(0xFFF3F6F1), Color(0xFFE6EFEA))
                }
                drawRect(Brush.linearGradient(colors = baseColors))
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF4BA373).copy(alpha = if (isDark) 0.28f else 0.28f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.24f, size.height * 0.24f),
                        radius = size.maxDimension * 0.55f,
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF6DA6B8).copy(alpha = if (isDark) 0.22f else 0.24f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.78f, size.height * 0.72f),
                        radius = size.maxDimension * 0.52f,
                    ),
                )
            }
        }
        WallpaperPreset.MIDNIGHT_NEBULA -> {
            Canvas(modifier = modifier) {
                drawRect(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF151726),
                            Color(0xFF201A31),
                            Color(0xFF131520),
                        ),
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF5674F5).copy(alpha = 0.34f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.22f, size.height * 0.25f),
                        radius = size.maxDimension * 0.52f,
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFB35CD8).copy(alpha = 0.28f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.80f, size.height * 0.68f),
                        radius = size.maxDimension * 0.50f,
                    ),
                )
            }
        }
    }
}
