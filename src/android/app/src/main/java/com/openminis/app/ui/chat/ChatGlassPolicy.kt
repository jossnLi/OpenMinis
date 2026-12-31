package com.openminis.app.ui.chat

import android.os.Build
import androidx.compose.ui.unit.dp
import com.openminis.app.ui.components.glassMenuTintAlpha

/**
 * [UI-261102-08] How much glass the user asked for. STANDARD is the look the app
 * has without the setting, so nobody sees a change until they make one.
 */
internal enum class GlassLevel(val token: String) {
    OFF("off"),
    SUBTLE("subtle"),
    STANDARD("standard"),
    STRONG("strong");

    companion object {
        val DEFAULT = STANDARD
        val TOKENS = entries.map { it.token }

        /** A token from a newer build reads as the default rather than as an error. */
        fun of(token: String?): GlassLevel = entries.firstOrNull { it.token == token } ?: DEFAULT
    }
}

/** What this device can draw. */
internal enum class GlassTier { SOLID, BLUR, REFRACTION }

/**
 * The shaders are asked for only on API 33+, and each only when the one before it
 * compiled: asking compiles them. A device that cannot run both has no lens and
 * gets the gradient rim, the same glass as API 31-32.
 */
internal fun glassCapability(sdk: Int, refractionCompiles: () -> Boolean, rimCompiles: () -> Boolean): GlassTier = when {
    sdk < Build.VERSION_CODES.S -> GlassTier.SOLID
    sdk < Build.VERSION_CODES.TIRAMISU -> GlassTier.BLUR
    refractionCompiles() && rimCompiles() -> GlassTier.REFRACTION
    else -> GlassTier.BLUR
}

/**
 * The system settings that ask for less glass. Null: this device or build could
 * not say, which counts as not asking. Android has no setting that means "reduce
 * transparency", so these are the nearest ones an app can read.
 */
internal data class GlassReduceSignals(
    /** UiModeManager's contrast, -1..1 with 0 as the default. */
    val contrast: Float? = null,
    val highContrastText: Boolean? = null,
    val windowBlursDisabled: Boolean? = null,
) {
    val reduces: Boolean
        get() = (contrast ?: 0f) > 0f || highContrastText == true || windowBlursDisabled == true
}

/** Why the glass on screen is not the level that was chosen. */
internal enum class GlassLimit { NONE, USER_OFF, SYSTEM, NO_BLUR, NO_LENS }

/**
 * The glass the screens draw. Off and a device with no blur are one look, the
 * plain one: opaque surfaces with a thin border, ordinary menus, and an opaque
 * top bar over the messages that scroll behind it.
 */
internal data class GlassPolicy(
    val level: GlassLevel,
    val limit: GlassLimit,
    val lensDp: Float = 24f,
    val blurDp: Float = 8f,
    val chromaticEnabled: Boolean = true,
    val readabilityGuard: Boolean = true,
) {
    /** False: the plain look, with no recording, no render effect and no shader. */
    val glassy: Boolean get() = level != GlassLevel.OFF

    companion object {
        /** Until something says otherwise, nothing is recorded or compiled: the plain look. */
        val SOLID = GlassPolicy(GlassLevel.OFF, GlassLimit.NO_BLUR)
    }
}

/**
 * First match wins. The user's Off comes first, and [tier] is a function so that
 * Off and a system request compile nothing. A system request outranks the choice,
 * as Reduce Transparency does on iOS. Without a lens Strong would only be thinner
 * tint, untested on any device, so it stays Standard. The stored choice is never
 * rewritten by any of this: on another device it means what it meant.
 */
internal fun resolveGlass(chosen: GlassLevel, signals: GlassReduceSignals, tier: () -> GlassTier): GlassPolicy {
    if (chosen == GlassLevel.OFF) return GlassPolicy(GlassLevel.OFF, GlassLimit.USER_OFF)
    if (signals.reduces) return GlassPolicy(GlassLevel.OFF, GlassLimit.SYSTEM)
    val capability = tier()
    return when {
        capability == GlassTier.SOLID -> GlassPolicy(GlassLevel.OFF, GlassLimit.NO_BLUR)
        capability == GlassTier.BLUR && chosen == GlassLevel.STRONG -> GlassPolicy(GlassLevel.STANDARD, GlassLimit.NO_LENS)
        else -> GlassPolicy(chosen, GlassLimit.NONE)
    }
}

/** How one row of the setting can be used here. */
internal sealed interface GlassOption {
    data object Available : GlassOption
    data object RequiresAndroid13 : GlassOption
    data object Unsupported : GlassOption
    data object FollowingSystem : GlassOption
}

/** Below API 31 there is nothing to choose: the device keeps the plain look and shows no setting. */
internal fun glassSettingShown(sdk: Int): Boolean = sdk >= Build.VERSION_CODES.S

internal fun glassOption(level: GlassLevel, sdk: Int, tier: GlassTier, systemReduces: Boolean): GlassOption = when {
    systemReduces -> GlassOption.FollowingSystem
    level != GlassLevel.STRONG || tier == GlassTier.REFRACTION -> GlassOption.Available
    sdk < Build.VERSION_CODES.TIRAMISU -> GlassOption.RequiresAndroid13
    else -> GlassOption.Unsupported
}

/** The row to tick: what is in effect, except that a system request keeps the user's choice on show. */
internal fun glassShownLevel(chosen: GlassLevel, tier: GlassTier, systemReduces: Boolean): GlassLevel = when {
    systemReduces -> chosen
    else -> resolveGlass(chosen, GlassReduceSignals()) { tier }.level
}

/**
 * [UI-261113-09] How much denser a floating icon's tint is than the composer's
 * at the same level: 0.90 in light Standard.
 */
internal const val FLOATING_TINT_OVER_COMPOSER = 0.10f

/** One level's numbers for every glass surface. */
internal data class GlassParams(
    val control: GlassStyle,
    val composer: GlassStyle,
    val bar: GlassStyle,
    val look: GlassLook,
    /** Least tint on a surface with text of its own, whatever the level: see [GLASS_COMPOSER]. */
    val textTintFloor: Float,
    val bands: List<ChatBackdropBand>,
    val scrimMaxAlpha: Float,
    val scrimEndAlpha: Float,
    val menuTintAlpha: Float,
    /**
     * [UI-261103-07] How much of the content's contrast survives under the top
     * bar's glass (glassWashMatrix); the rest becomes the bar's colour. Lower is
     * frostier. Unused with the glass off: nothing shows through then.
     */
    val barBackdropKeep: Float = 1f,
    /**
     * [UI-261106-03] Least tint on the composer itself. iOS draws its composer
     * with `.glassEffect(.regular)`, a dense frost; at the controls' tint the
     * reply text scrolling under it showed through clearly and the composer's
     * solid + and / buttons looked pasted on. Denser than the controls and the
     * top bar, still glass.
     */
    val composerTint: Float = 0f,
) {
    /** This level's version of a surface; a control's own hue tint stays. */
    fun style(base: GlassStyle): GlassStyle = when (base.surface) {
        GlassSurface.CONTROL -> control
        GlassSurface.COMPOSER -> composer
        GlassSurface.BAR -> bar
        // The round control's lens, behind the composer's blur.
        GlassSurface.FLOATING -> control.copy(blur = composer.blur, surface = GlassSurface.FLOATING)
    }.copy(hueTint = base.hueTint)

    fun tintAlpha(surface: GlassSurface): Float = when (surface) {
        GlassSurface.CONTROL -> look.tintAlpha
        GlassSurface.COMPOSER -> maxOf(look.tintAlpha, textTintFloor, composerTint)
        GlassSurface.BAR -> maxOf(look.tintAlpha, textTintFloor)
        GlassSurface.FLOATING -> (tintAlpha(GlassSurface.COMPOSER) + FLOATING_TINT_OVER_COMPOSER).coerceAtMost(1f)
    }
}

/**
 * [FIX-261114-29] Every number of every level is set here (and in the base
 * styles and looks this reads), so the three can be tuned in one place. Each
 * level is one step denser than it was: Strong has about Standard's old tints,
 * Standard about Subtle's, and Subtle is denser still. The blurs went up at
 * every level for the reason on [GLASS_BUTTON]. Menus are as they were: they
 * were already the densest glass, over a still picture.
 *
 * Subtle is thicker glass, not thinner: more blur and more tint, half the bend, so
 * what is behind it interferes less. Strong gets a thinner tint and more bend but
 * keeps the composer's blur, and a tint floor, for the reason on [GlassStyle]. The
 * 36dp buttons' bend stops at 30dp: their radius is 18dp and the sample has to
 * stay on their own side.
 */
internal fun glassParams(level: GlassLevel, dark: Boolean): GlassParams = when (level) {
    GlassLevel.OFF -> GlassParams(
        control = GLASS_BUTTON.flat(),
        composer = GLASS_COMPOSER.flat(),
        bar = GLASS_BAR.flat(),
        look = (if (dark) GLASS_DARK else GLASS_LIGHT).copy(saturation = 1f, tintAlpha = 1f, rimLight = 0f, shadowAlpha = 0f),
        textTintFloor = 1f,
        bands = emptyList(),
        // [UI-261103-01] Opaque all the way down: the gradient ended at 0.2,
        // so the messages under the bar's lower half showed through it, sharp,
        // with no blur to soften them - the bar looked see-through.
        scrimMaxAlpha = SCRIM_OFF_ALPHA,
        scrimEndAlpha = SCRIM_OFF_ALPHA,
        menuTintAlpha = 1f,
    )
    GlassLevel.SUBTLE -> GlassParams(
        control = GLASS_BUTTON.copy(blur = 14.dp, refractionHeight = 8.dp, refractionAmount = 12.dp),
        composer = GLASS_COMPOSER.copy(blur = 14.dp, refractionHeight = 10.dp, refractionAmount = 14.dp),
        bar = GLASS_BAR.copy(blur = 12.dp, refractionHeight = 6.dp, refractionAmount = 8.dp),
        look = if (dark) GLASS_DARK_SUBTLE else GLASS_LIGHT_SUBTLE,
        textTintFloor = 0f,
        bands = GLASS_SUBTLE_BANDS,
        scrimMaxAlpha = 0.86f,
        scrimEndAlpha = SCRIM_END_ALPHA_SUBTLE,
        menuTintAlpha = if (dark) 0.56f else 0.62f,
        barBackdropKeep = 0.52f,
        composerTint = if (dark) 0.60f else 0.64f,
    )
    GlassLevel.STANDARD -> GlassParams(
        control = GLASS_BUTTON.copy(blur = 6.dp, refractionHeight = 18.dp, refractionAmount = 32.dp),
        composer = GLASS_COMPOSER.copy(blur = 8.dp, refractionHeight = 18.dp, refractionAmount = 28.dp),
        bar = GLASS_BAR.copy(blur = 8.dp, refractionHeight = 12.dp, refractionAmount = 18.dp),
        look = if (dark) GLASS_DARK else GLASS_LIGHT,
        textTintFloor = 0.24f,
        bands = CHAT_BACKDROP_BANDS,
        scrimMaxAlpha = 0.68f,
        scrimEndAlpha = 0.34f,
        menuTintAlpha = if (dark) 0.42f else 0.46f,
        barBackdropKeep = 0.68f,
        composerTint = if (dark) 0.36f else 0.40f,
    )
    GlassLevel.STRONG -> GlassParams(
        control = GLASS_BUTTON.copy(blur = 3.dp, refractionHeight = 24.dp, refractionAmount = 46.dp),
        composer = GLASS_COMPOSER.copy(blur = 3.dp, refractionHeight = 24.dp, refractionAmount = 42.dp),
        bar = GLASS_BAR.copy(blur = 4.dp, refractionHeight = 16.dp, refractionAmount = 24.dp),
        look = if (dark) GLASS_DARK_STRONG else GLASS_LIGHT_STRONG,
        textTintFloor = 0.18f,
        bands = GLASS_STRONG_BANDS,
        scrimMaxAlpha = 0.48f,
        scrimEndAlpha = 0.22f,
        menuTintAlpha = if (dark) 0.32f else 0.36f,
        barBackdropKeep = 0.80f,
        composerTint = if (dark) 0.22f else 0.24f,
    )
}

private fun GlassStyle.flat() = copy(blur = 0.dp, refractionHeight = 0.dp, refractionAmount = 0.dp)

private val GLASS_LIGHT_SUBTLE = GlassLook(saturation = 1.28f, tintAlpha = 0.64f, rimLight = 0.45f, shadowAlpha = 0.08f)
private val GLASS_DARK_SUBTLE = GlassLook(saturation = 1.20f, tintAlpha = 0.60f, rimLight = 0.28f, shadowAlpha = 0.18f)
private val GLASS_LIGHT_STRONG = GlassLook(saturation = 1.56f, tintAlpha = 0.22f, rimLight = 0.84f, shadowAlpha = 0.14f)
private val GLASS_DARK_STRONG = GlassLook(saturation = 1.48f, tintAlpha = 0.22f, rimLight = 0.62f, shadowAlpha = 0.28f)

/** One pass fewer than [CHAT_BACKDROP_BANDS], and more blur to make up for it. */
internal val GLASS_SUBTLE_BANDS = listOf(
    ChatBackdropBand(16.dp, solidTo = Float.POSITIVE_INFINITY, clearAt = Float.POSITIVE_INFINITY),
    ChatBackdropBand(24.dp, solidTo = 0.4f, clearAt = 0.9f),
)

/** [FIX-261114-29] Strong: [CHAT_BACKDROP_BANDS] a little lighter above the hairline band. */
internal val GLASS_STRONG_BANDS = listOf(
    ChatBackdropBand(12.dp, solidTo = Float.POSITIVE_INFINITY, clearAt = Float.POSITIVE_INFINITY),
    ChatBackdropBand(16.dp, solidTo = 0.55f, clearAt = 1f),
    ChatBackdropBand(22.dp, solidTo = 0.25f, clearAt = 0.8f),
)
