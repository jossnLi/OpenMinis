package com.openminis.app.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

// Semantic chat colors mirroring iOS ChatColors (AIChatView.swift).
// Resolved from LocalChatPalette, which is provided by MinisTheme.
//
// iOS reference:
//   systemBackground        -> background
//   secondarySystemBackground -> secondaryBg
//   tertiarySystemFill      -> userBubble
//   tertiarySystemGroupedBackground -> toolBg
//   label                   -> primaryText
//   secondaryLabel          -> secondaryText
//   tertiaryLabel           -> tertiaryText
//   quaternaryLabel         -> sendButtonDisabled
//   separator               -> border
//   systemGray6             -> inlineCodeBg / toolCapsuleBg
@Immutable
data class ChatPalette(
    val isDark: Boolean,
    val background: Color,
    val secondaryBg: Color,
    val inputBg: Color,
    // [T-composer-dock] Surface for the bottom-docked composer. It differs
    // from `inputBg` (the card/menu surface) by a couple of percent so the
    // dock separates from the page by tone instead of by a border.
    val inputDockBg: Color,
    val inputIconBg: Color,
    val inputIconBorder: Color,
    val inputBorder: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val tertiaryText: Color,
    val disabledText: Color,
    val userBubble: Color,
    val toolBg: Color,
    val toolBorder: Color,
    val toolCapsuleBg: Color,
    val separator: Color,
    val sendButton: Color,
    val sendButtonDisabled: Color,
    val codeBlockBg: Color,
    val codeBlockText: Color,
    val inlineCodeBg: Color,
    val inlineCodeText: Color,
    val link: Color,
    val blockquoteBar: Color,
    val thinking: Color,
    val warningBg: Color,
    val warningText: Color,
    val tableBorder: Color,
    val inputShadow: Color,
    val toastBg: Color,
    val thumbnailBorder: Color,
    val sheetHeaderBg: Color,
    val sheetHeaderBorder: Color,
    val fabAccent: Color,
)

val LightChatPalette = ChatPalette(
    isDark = false,
    // [chats-v2-palette] Warm paper replaces pure white. The chat page is the
    // last surface still on system white; with the list on #F7F5F0 the push
    // into a conversation used to flash to a colder white.
    background = Color(0xFFF7F5F0),
    secondaryBg = Color(0xFFF1EDE4),
    inputBg = Color.White,
    inputDockBg = Color(0xFFF7F5F0),
    inputIconBg = Color(0xFFF2EEE5),
    inputIconBorder = Color.Transparent,
    inputBorder = Color(0xFFE8E3D8),
    primaryText = Color(0xFF15140F),
    secondaryText = Color(0xFF6B675C),
    tertiaryText = Color(0xFFA39C8D),
    disabledText = Color(0x2E3C3C43),
    // [T-mainflow-p2] The 12%-alpha grey bubble read as a haze on white and
    // made the user's own turn look like a disabled control. A solid, very
    // light neutral (#F1F2F4) gives the bubble a real edge while keeping the
    // message list airy — the design's "grey pill, black text" treatment.
    userBubble = Color(0xFFEDE9E0),
    toolBg = Color(0xFFFFFFFF),
    toolBorder = Color(0xFFE8E3D8),
    toolCapsuleBg = Color(0xFFF2EEE5),
    separator = Color(0xFFE8E3D8),
    sendButton = Color(0xFF15140F),
    sendButtonDisabled = Color(0x2E3C3C43),
    codeBlockBg = Color(0xFF15140F),
    codeBlockText = Color(0xFF34C759),
    inlineCodeBg = Color(0xFFF2EEE5),
    inlineCodeText = Color(0xFFFF9500),
    link = Color(0xFF2C5AD9),
    blockquoteBar = Color(0x80FF9500),
    thinking = Color(0xFF007AFF),
    warningBg = Color(0xFFFBEEDC),
    warningText = Color(0x73000000),
    tableBorder = Color(0x1F000000),
    inputShadow = Color.Transparent,
    toastBg = Color(0x2E007AFF),
    thumbnailBorder = Color(0x33808080),
    sheetHeaderBg = Color(0xFFFFFFFF),
    sheetHeaderBorder = Color(0x1A000000),
    fabAccent = Color(0xFFE9D7B3),
)

// T153: Android-specific dark palette tweaks. iOS borrows the system
// palette (#1C1C1E / #2C2C2E etc.) which reads as "layered dark grey"
// on a 1000+ nit display, but on a typical Android phone (Pixel 6 ≈
// 500 nits, mid-range OEMs even less) those layers crush together
// into a single near-black wash and the user can't tell tool capsules
// from background or input from message list. Lift the non-background
// layers ~6-10% so the contrast survives the brightness gap; the pure
// `background` itself stays #000 because every other color is keyed
// to "darker than this".
val DarkChatPalette = ChatPalette(
    isDark = true,
    background = Color(0xFF0B0A08),
    secondaryBg = Color(0xFF1B1813),
    inputBg = Color(0xFF171510),
    inputDockBg = Color(0xFF0F0E0B),
    inputIconBg = Color(0xFF1F1C16),
    inputIconBorder = Color(0xFF595959),
    inputBorder = Color(0xFF2A261D),
    primaryText = Color(0xFFF5F1E7),
    secondaryText = Color(0xFFA39C8D),
    tertiaryText = Color(0xFF6F6A5D),
    disabledText = Color(0x2EEBEBF5),
    // [T-android-user-bubble-dark-contrast] The old 0x247676D7 was a 14%-alpha
    // translucent blue-grey that washed out to near-invisible on the #000 chat
    // background on real (≈500-nit) displays — exactly the "crush to a near-black
    // wash" failure the palette header warns about. Use an OPAQUE cool slate-blue
    // so the user's own messages read as a distinct accent; white primaryText
    // stays legible on it.
    userBubble = Color(0xFF221F18),
    toolBg = Color(0xFF171510),
    toolBorder = Color(0xFF2A261D),
    toolCapsuleBg = Color(0xFF1F1B14),
    separator = Color(0xFF2A261D),
    sendButton = Color(0xFFF5F1E7),
    sendButtonDisabled = Color(0x2EEBEBF5),
    codeBlockBg = Color(0xFF120F0B),
    codeBlockText = Color(0xFF8CF38C),
    // [T-inline-code-dark-bg-android] Lifted into the T153 ramp — the old
    // #1C1C1E chip was invisible on the #000 chat background (the comment
    // block above explains why non-background layers need the ~6-10% lift;
    // this one was missed). #34343A sits between inputBg (#2C2C30) and
    // toolBg (#3A3A3F), clearly above codeBlockBg (#262626) so small inline
    // chips read against both the wash and fenced blocks.
    inlineCodeBg = Color(0xFF23201A),
    inlineCodeText = Color(0xFFFF9F0A),
    link = Color(0xFF7FA0FF),
    blockquoteBar = Color(0x80FF9F0A),
    thinking = Color(0xFF0A84FF),
    warningBg = Color(0xFF2A2114),
    warningText = Color(0x73FFFFFF),
    tableBorder = Color(0xFF38383A),
    inputShadow = Color(0x80000000),
    toastBg = Color(0x2E0A84FF),
    thumbnailBorder = Color(0x20545458),
    sheetHeaderBg = Color(0xFF171510),
    sheetHeaderBorder = Color(0x33FFFFFF),
    fabAccent = Color(0xFFE9D7B3),
)

val LocalChatPalette = compositionLocalOf { LightChatPalette }

// Short accessor: ChatColors.primaryText instead of LocalChatPalette.current.primaryText
val ChatColors: ChatPalette
    @Composable
    @ReadOnlyComposable
    get() = LocalChatPalette.current

