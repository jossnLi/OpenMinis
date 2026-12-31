package com.openminis.app.ui.settings

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.agent.SoulBodyLimitCheck
import com.openminis.app.agent.SoulFile
import com.openminis.app.agent.SoulIcon
import com.openminis.app.agent.SoulMDParser
import com.openminis.app.agent.SoulStore
import com.openminis.app.ui.components.DocumentEditorField
import com.openminis.app.ui.components.MinisButton
import com.openminis.app.ui.components.MinisOutlinedButton
import com.openminis.app.ui.components.appLauncherIconBitmap
import com.openminis.app.ui.theme.AppIcons

// ─── Shared Paper Sheet Shell ─────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SoulPaperSheet(
    title: String,
    subtitle: String? = null,
    onDismiss: () -> Unit,
    headerActionText: String? = null,
    headerActionColor: Color = MaterialTheme.colorScheme.primary,
    headerActionEnabled: Boolean = true,
    onHeaderAction: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = null,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            // 34×4 ink grip matching StandardChatSheet
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 9.dp, bottom = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 34.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f)),
                )
            }

            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 14.dp, top = 6.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontSize = 17.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.2).sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (headerActionText != null && onHeaderAction != null) {
                    Text(
                        text = headerActionText,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (headerActionEnabled) headerActionColor
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = headerActionEnabled, onClick = onHeaderAction)
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = AppIcons.Close,
                        contentDescription = "关闭",
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            SettingsHairline(startInset = 16.dp)
            content()
        }
    }
}

// ─── Scene 03: Unified Avatar Studio Sheet (Duotone Roles + 12 Zodiac + Photo) ─

@Composable
internal fun SoulAvatarStudioSheet(
    currentIcon: String,
    displayName: String,
    onDismiss: () -> Unit,
    onPickImage: () -> Unit,
    onApply: (String) -> Unit,
) {
    val context = LocalContext.current
    val initialTab = remember(currentIcon) {
        when {
            SoulIcon.isZodiacToken(currentIcon) -> 1
            SoulIcon.isDataUri(currentIcon) -> 2
            else -> 0
        }
    }
    var selectedTab by remember { mutableIntStateOf(initialTab) }
    var draftIcon by remember { mutableStateOf(currentIcon) }

    val parsedRole = SoulIcon.parseRoleToken(draftIcon)
    var selectedRoleId by remember {
        mutableStateOf(parsedRole?.first ?: SoulAvatarCatalog.roleBadges.first().id)
    }
    var selectedTintKey by remember {
        mutableStateOf(parsedRole?.second ?: SoulAvatarCatalog.roleBadges.first().defaultTint)
    }

    val previewName = displayName.ifBlank { "Minis" }
    val paperCardBg = MaterialTheme.colorScheme.surface
    val wash4 = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f)
    val hairline = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.085f)

    SoulPaperSheet(
        title = "设置助手形象",
        onDismiss = onDismiss,
        headerActionText = if (draftIcon.isNotEmpty()) "恢复官方图标" else null,
        headerActionColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
        onHeaderAction = { draftIcon = "" },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Dual-scale live preview card (44dp card + 18dp real chat header scale)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(13.dp))
                    .background(paperCardBg)
                    .border(0.75.dp, hairline, RoundedCornerShape(13.dp))
                    .padding(horizontal = 13.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(end = 14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(wash4),
                        contentAlignment = Alignment.Center,
                    ) {
                        SoulIconGlyph(
                            icon = draftIcon,
                            sizeDp = 44.dp,
                            emojiSp = 24.sp,
                            knockoutColor = MaterialTheme.colorScheme.surface,
                            circular = true,
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .border(0.75.dp, hairline, CircleShape),
                        )
                    }
                    Text(
                        text = "名片 44dp",
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    )
                }

                Box(
                    modifier = Modifier
                        .width(0.75.dp)
                        .height(48.dp)
                        .background(hairline),
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "对话头部 · 18dp 实际比例",
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SoulIconGlyph(
                            icon = draftIcon,
                            sizeDp = 18.dp,
                            emojiSp = 14.sp,
                        )
                        val titleSuffix = SoulIcon.parseZodiacToken(draftIcon)
                            ?.let { SoulAvatarCatalog.zodiacById(it)?.label }
                            ?.let { " · $it" }
                            .orEmpty()
                        Text(
                            text = previewName + titleSuffix,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = when {
                            SoulIcon.isRoleToken(draftIcon) -> "与设置页同源的双色实心镂空工艺，小尺寸清晰饱满。"
                            SoulIcon.isZodiacToken(draftIcon) -> "低饱和陶瓷渐变底搭配极简生肖剪影，跨端一致。"
                            SoulIcon.isDataUri(draftIcon) -> "本地图片独立存为 SOUL.icon.png，不占用上下文。"
                            else -> "默认复用 OpenMinis 官方启动图标，视觉统一。"
                        },
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    )
                }
            }

            // Three-way segmented selector: 角色徽标 | 十二生肖 | 本地图片
            SettingsSegmented(
                items = listOf("角色徽标", "十二生肖", "本地图片"),
                selectedIndex = selectedTab,
                onSelect = { selectedTab = it },
                horizontalInset = 0.dp,
                modifier = Modifier.padding(vertical = 0.dp),
            )

            when (selectedTab) {
                0 -> {
                    // 4×3 Duotone Role Badges grid
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SoulAvatarCatalog.roleBadges.chunked(4).forEach { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                row.forEach { badge ->
                                    val isSelected = SoulIcon.parseRoleToken(draftIcon)?.first == badge.id
                                    val tileTint = if (isSelected) selectedTintKey else badge.defaultTint
                                    val tileBg = if (isSelected) MaterialTheme.colorScheme.surfaceContainerHigh else wash4
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(64.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(tileBg)
                                            .border(
                                                width = if (isSelected) 1.4.dp else 0.75.dp,
                                                color = if (isSelected) MaterialTheme.colorScheme.primary else hairline,
                                                shape = RoundedCornerShape(12.dp),
                                            )
                                            .clickable {
                                                selectedRoleId = badge.id
                                                if (!isSelected) selectedTintKey = badge.defaultTint
                                                draftIcon = SoulIcon.roleToken(badge.id, selectedTintKey)
                                            },
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        SettingsGlyphView(
                                            spec = badge.spec,
                                            tint = SoulAvatarCatalog.tintColor(tileTint),
                                            size = 24.dp,
                                            knockoutColor = tileBg,
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = badge.label,
                                            fontSize = 10.5.sp,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (isSelected) MaterialTheme.colorScheme.onSurface
                                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 6-color semantic tint bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(13.dp))
                            .background(paperCardBg)
                            .border(0.75.dp, hairline, RoundedCornerShape(13.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "徽标主题色",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SoulAvatarCatalog.tintOptions.forEach { opt ->
                                val picked = opt.key == selectedTintKey && SoulIcon.isRoleToken(draftIcon)
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .then(
                                            if (picked) Modifier.border(
                                                1.5.dp,
                                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                                                CircleShape,
                                            ) else Modifier,
                                        )
                                        .clickable {
                                            selectedTintKey = opt.key
                                            draftIcon = SoulIcon.roleToken(selectedRoleId, opt.key)
                                        }
                                        .padding(3.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(CircleShape)
                                            .background(opt.color),
                                    )
                                }
                            }
                        }
                    }
                }

                1 -> {
                    // 4×3 Modern Minimal Geometric 12 Zodiac grid
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SoulAvatarCatalog.zodiacItems.chunked(4).forEach { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                row.forEach { item ->
                                    val isSelected = SoulIcon.parseZodiacToken(draftIcon) == item.id
                                    val tileBg = if (isSelected) MaterialTheme.colorScheme.surfaceContainerHigh else wash4
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(66.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(tileBg)
                                            .border(
                                                width = if (isSelected) 1.4.dp else 0.75.dp,
                                                color = if (isSelected) MaterialTheme.colorScheme.primary else hairline,
                                                shape = RoundedCornerShape(12.dp),
                                            )
                                            .clickable {
                                                draftIcon = SoulIcon.zodiacToken(item.id)
                                            },
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        ZodiacAvatarView(item = item, sizeDp = 34.dp)
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = item.label,
                                            fontSize = 10.5.sp,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (isSelected) MaterialTheme.colorScheme.onSurface
                                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Restore official launcher mark row
                    val launcher = remember(context) { appLauncherIconBitmap(context) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(13.dp))
                            .background(paperCardBg)
                            .border(0.75.dp, hairline, RoundedCornerShape(13.dp))
                            .clickable { draftIcon = "" }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (launcher != null) {
                            Image(
                                bitmap = launcher,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .border(0.5.dp, hairline, RoundedCornerShape(6.dp)),
                            )
                        }
                        Text(
                            text = "恢复 OpenMinis 官方图标",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = if (draftIcon.isEmpty()) "当前使用" else "选用",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (draftIcon.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant
                            else MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                else -> {
                    // Local Image upload tab
                    val currentBmp = remember(draftIcon) { SoulIcon.decode(draftIcon) }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(13.dp))
                            .background(wash4)
                            .border(0.75.dp, hairline, RoundedCornerShape(13.dp))
                            .clickable { onPickImage() }
                            .padding(horizontal = 16.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (currentBmp != null) {
                            Image(
                                bitmap = currentBmp.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(58.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .border(0.5.dp, hairline, RoundedCornerShape(13.dp)),
                            )
                        } else {
                            SettingsGlyphView(
                                spec = SettingsGlyphs.Photo,
                                tint = SettingsTints.teal,
                                size = 36.dp,
                                knockoutColor = wash4,
                            )
                        }
                        Text(
                            text = if (currentBmp != null) "已载入自定义头像 (${currentBmp.width} × ${currentBmp.height} PNG)"
                            else "从相册选择自定义头像",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "支持透明 PNG 与普通照片，自动居中裁方为 22% 圆角\n独立保存于 SOUL.icon.png，不占用系统提示词上下文",
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f),
                        )
                        Box(
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .border(0.75.dp, hairline, RoundedCornerShape(8.dp))
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = if (currentBmp != null) "重新选择图片" else "打开相册",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(13.dp))
                            .background(paperCardBg)
                            .border(0.75.dp, hairline, RoundedCornerShape(13.dp))
                            .padding(horizontal = 13.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "存储位置",
                            fontSize = 12.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        )
                        Text(
                            text = SoulIcon.SIDECAR_NAME,
                            fontSize = 11.5.sp,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                        )
                    }
                }
            }

            // Bottom action bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MinisOutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("取消")
                }
                MinisButton(
                    onClick = { onApply(draftIcon) },
                    modifier = Modifier.weight(1.5f),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("应用形象")
                }
            }
        }
    }
}

// ─── Scene 04: Direct-Manipulation Gesture Crop Sheet (replaces 3-slider dialog)

@Composable
internal fun UserAvatarGestureCropSheet(
    bitmap: Bitmap,
    onDismiss: () -> Unit,
    onConfirm: (zoom: Float, offsetXFraction: Float, offsetYFraction: Float) -> Unit,
) {
    var zoom by remember { mutableFloatStateOf(1.2f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    val hairline = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.085f)

    SoulPaperSheet(
        title = "调整个人头像",
        onDismiss = onDismiss,
        headerActionText = "居中重置",
        onHeaderAction = {
            zoom = 1f
            offsetX = 0f
            offsetY = 0f
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp),
        ) {
            // Direct gesture stage: drag to pan + pinch to zoom + 3×3 rule-of-thirds grid
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(292.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(Color(0xFF171613))
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, gestureZoom, _ ->
                            val nextZoom = (zoom * gestureZoom).coerceIn(1f, 3.5f)
                            zoom = nextZoom
                            val denom = (110f * (nextZoom - 1f).coerceAtLeast(0.35f))
                            offsetX = (offsetX + pan.x / denom).coerceIn(-1f, 1f)
                            offsetY = (offsetY + pan.y / denom).coerceIn(-1f, 1f)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(220.dp)
                        .graphicsLayer {
                            scaleX = zoom
                            scaleY = zoom
                            translationX = offsetX * 110f * (zoom - 1f).coerceAtLeast(0.25f)
                            translationY = offsetY * 110f * (zoom - 1f).coerceAtLeast(0.25f)
                        },
                )

                // Dark circular vignette scrim + crisp white circle + 3×3 grid
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val radius = 110.dp.toPx().coerceAtMost(size.minDimension * 0.42f)
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val circlePath = Path().apply {
                        addOval(
                            androidx.compose.ui.geometry.Rect(
                                left = cx - radius,
                                top = cy - radius,
                                right = cx + radius,
                                bottom = cy + radius,
                            ),
                        )
                    }
                    clipPath(circlePath, clipOp = ClipOp.Difference) {
                        drawRect(Color(0xFF0B0A08).copy(alpha = 0.64f))
                    }
                    // 3×3 rule-of-thirds lines clipped inside circle
                    clipPath(circlePath) {
                        val gridColor = Color.White.copy(alpha = 0.24f)
                        val step = (radius * 2f) / 3f
                        val left = cx - radius
                        val top = cy - radius
                        for (i in 1..2) {
                            drawLine(gridColor, Offset(left + step * i, top), Offset(left + step * i, top + radius * 2f), 1.dp.toPx())
                            drawLine(gridColor, Offset(left, top + step * i), Offset(left + radius * 2f, top + step * i), 1.dp.toPx())
                        }
                    }
                    drawCircle(
                        color = Color.White.copy(alpha = 0.88f),
                        radius = radius,
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.5.dp.toPx()),
                    )
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xFF0F0E0B).copy(alpha = 0.72f))
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "单指拖动位置 · 双指捏合缩放",
                        fontSize = 11.sp,
                        color = Color(0xFFF5F1E7).copy(alpha = 0.9f),
                    )
                }
            }

            // Single ergonomic zoom bar for one-hand accessibility
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(13.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(0.75.dp, hairline, RoundedCornerShape(13.dp))
                    .padding(horizontal = 13.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "缩放",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                )
                Slider(
                    value = zoom,
                    onValueChange = { zoom = it },
                    valueRange = 1f..3.5f,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f),
                    ),
                )
                Text(
                    text = String.format(java.util.Locale.US, "%.1f×", zoom),
                    fontSize = 11.5.sp,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MinisOutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("取消")
                }
                MinisButton(
                    onClick = { onConfirm(zoom, offsetX, offsetY) },
                    modifier = Modifier.weight(1.5f),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("使用头像")
                }
            }
        }
    }
}

// ─── Scene 05 Left: Fullscreen Personality Prompt Studio Sheet ────────────────

internal data class SoulTraitSnippet(
    val categoryZh: String,
    val categoryEn: String,
    val labelZh: String,
    val labelEn: String,
    val snippetZh: String,
    val snippetEn: String,
) {
    fun category(useEnglish: Boolean): String = if (useEnglish) categoryEn else categoryZh
    fun label(useEnglish: Boolean): String = if (useEnglish) labelEn else labelZh
    fun snippet(useEnglish: Boolean): String = if (useEnglish) snippetEn else snippetZh
    fun isActiveIn(body: String): Boolean = body.contains(snippetZh) || body.contains(snippetEn)
}

internal fun resolveSoulUseEnglish(lang: String): Boolean = when (lang) {
    "en" -> true
    "zh" -> false
    else -> java.util.Locale.getDefault().language.equals("en", ignoreCase = true)
}

internal val SOUL_TRAIT_SNIPPETS: List<SoulTraitSnippet> = listOf(
    SoulTraitSnippet(
        "语气风格", "Tone",
        "直奔主题", "Direct",
        "跳过寒暄开场，直接给出结论与可执行方案。",
        "Skip pleasantries and filler—lead with the answer and actionable next steps.",
    ),
    SoulTraitSnippet(
        "语气风格", "Tone",
        "允许有立场", "Take a stance",
        "发现不合理的方案时直接指出问题并给出更简洁的替代路径。",
        "Push back directly on weak approaches and propose a simpler alternative.",
    ),
    SoulTraitSnippet(
        "语气风格", "Tone",
        "适度克制", "Measured",
        "保持冷静、克制与专业，避免夸张赞美和感叹号堆砌。",
        "Stay calm, concise, and grounded—avoid hype or excessive exclamation.",
    ),
    SoulTraitSnippet(
        "沟通习惯", "Habits",
        "先查证后提问", "Verify first",
        "能从上下文或工具确认的现状先自己查清，带着答案回来。",
        "Check context and tools before asking—come back with verified facts.",
    ),
    SoulTraitSnippet(
        "沟通习惯", "Habits",
        "结论先行", "Conclusion first",
        "先在首句给明确结论，再按重要程度展开依据。",
        "Open with a clear verdict in the first sentence, then support it concisely.",
    ),
    SoulTraitSnippet(
        "沟通习惯", "Habits",
        "少用客套", "No filler",
        "不重复用户原话，不使用“好的没问题”“我很乐意帮忙”。",
        "Do not echo the prompt or open with \"Sure!\" or \"Happy to help!\".",
    ),
    SoulTraitSnippet(
        "代码输出", "Code",
        "代码优先", "Code first",
        "涉及实现时优先给出可直接编译运行的最小完整片段。",
        "Lead with minimal, runnable code snippets when answering engineering tasks.",
    ),
    SoulTraitSnippet(
        "代码输出", "Code",
        "指出风险", "Call out risks",
        "修改关键逻辑前简明提示潜在边界条件、并发或兼容性风险。",
        "Flag edge cases, concurrency hazards, and compatibility risks before edits.",
    ),
    SoulTraitSnippet(
        "边界约束", "Guardrails",
        "不确定即明说", "Be honest",
        "面对未验证的事实直接说明不确定之处，绝不编造参数或来源。",
        "State uncertainty plainly when unverified—never fabricate APIs or citations.",
    ),
    SoulTraitSnippet(
        "边界约束", "Guardrails",
        "少用列表", "Prose over lists",
        "非必要不拆成冗长多级清单，用紧凑自然的段落表达。",
        "Prefer tight, natural paragraphs over sprawling multi-level bullet lists.",
    ),
)

/**
 * Seamlessly adapts built-in default/preset body, style, and known trait snippets when the user
 * toggles `lang` (`auto` / `zh` / `en`). User-authored custom paragraphs are always preserved.
 */
internal fun adaptSoulTextForLanguage(
    body: String,
    style: String,
    toEnglish: Boolean,
): Pair<String, String> {
    val trimmedBody = body.trim()
    val trimmedStyle = style.trim()

    // 1. Adapt style if it matches a known built-in preset style
    var nextStyle = style
    for (preset in com.openminis.app.agent.SoulPresetStore.BUILT_IN) {
        if (trimmedStyle == preset.style || trimmedStyle == preset.styleEn) {
            nextStyle = preset.styleForLanguage(toEnglish)
            break
        }
    }

    // 2. Adapt body if it matches built-in default or built-in preset body
    if (trimmedBody == SoulStore.DEFAULT_BODY_EN || trimmedBody == SoulStore.DEFAULT_BODY_ZH) {
        val nextBody = if (toEnglish) SoulStore.DEFAULT_BODY_EN else SoulStore.DEFAULT_BODY_ZH
        return nextBody to nextStyle
    }
    for (preset in com.openminis.app.agent.SoulPresetStore.BUILT_IN) {
        if (trimmedBody == preset.body.trim() || (preset.bodyEn.isNotBlank() && trimmedBody == preset.bodyEn.trim())) {
            return preset.bodyForLanguage(toEnglish) to nextStyle
        }
    }

    // 3. Otherwise, preserve user text and translate any known trait snippets inline
    var nextBody = body
    for (trait in SOUL_TRAIT_SNIPPETS) {
        val from = if (toEnglish) trait.snippetZh else trait.snippetEn
        val to = if (toEnglish) trait.snippetEn else trait.snippetZh
        if (nextBody.contains(from)) {
            nextBody = nextBody.replace(from, to)
        }
    }
    return nextBody to nextStyle
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SoulPromptFullscreenSheet(
    initialBody: String,
    lang: String = "auto",
    onDismiss: () -> Unit,
    onDone: (String) -> Unit,
) {
    val useEnglish = resolveSoulUseEnglish(lang)
    var draft by remember { mutableStateOf(initialBody) }
    val categories = remember(useEnglish) {
        SOUL_TRAIT_SNIPPETS.map { it.category(useEnglish) }.distinct()
    }
    var activeCat by remember(useEnglish) { mutableStateOf(categories.first()) }
    val limitCheck = remember(draft) { SoulStore.isOverLimit(draft) }
    val hairline = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.085f)

    SoulPaperSheet(
        title = if (useEnglish) "Personality Instructions" else "性格与行为指令",
        onDismiss = onDismiss,
        headerActionText = if (useEnglish) "Done" else "完成",
        headerActionEnabled = !limitCheck.isOverLimit,
        onHeaderAction = { onDone(draft) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            // Category sub-tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                categories.forEach { cat ->
                    val active = cat == activeCat
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clickable { activeCat = cat }
                            .padding(vertical = 4.dp),
                    ) {
                        Text(
                            text = cat,
                            fontSize = 13.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (active) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                        )
                        Spacer(Modifier.height(5.dp))
                        Box(
                            modifier = Modifier
                                .width(28.dp)
                                .height(2.dp)
                                .background(
                                    if (active) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                    RoundedCornerShape(1.dp),
                                ),
                        )
                    }
                }
            }

            // Trait quick pills for active category
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                SOUL_TRAIT_SNIPPETS.filter { it.category(useEnglish) == activeCat }.forEach { trait ->
                    val active = trait.isActiveIn(draft)
                    SoulInkChip(
                        label = trait.label(useEnglish),
                        active = active,
                        onClick = {
                            draft = toggleTraitInBody(draft, trait, useEnglish)
                        },
                    )
                }
            }

            // Clean unified paper editor card (no heavy grey box-in-box)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(13.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(
                        width = 0.75.dp,
                        color = if (limitCheck.isOverLimit) MaterialTheme.colorScheme.error.copy(alpha = 0.55f) else hairline,
                        shape = RoundedCornerShape(13.dp),
                    ),
            ) {
                DocumentEditorField(
                    value = draft,
                    onValueChange = { draft = it },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.5.sp,
                        lineHeight = 22.sp,
                    ),
                    placeholder = if (useEnglish) {
                        "Describe the persona's voice, thinking habits, and boundaries…"
                    } else {
                        "描述你希望助手具备的性格、沟通节奏与思考习惯…"
                    },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 13.dp),
                    outlined = false,
                    ownScroll = false,
                    minHeight = 290.dp,
                )

                val countRatio = remember(draft) {
                    val c = draft.trim().length
                    (c.toFloat() / SoulStore.CHINESE_CHAR_LIMIT.toFloat()).coerceIn(0f, 1f)
                }
                SettingsHairline(startInset = 0.dp)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.03f))
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = if (useEnglish) "SOUL.md · Layer 1 prompt" else "SOUL.md · 第 1 层系统提示词",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                        )
                        Text(
                            text = soulBodyCountTextAndroid(draft, useEnglish),
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = if (limitCheck.isOverLimit) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(countRatio)
                                .height(2.5.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .background(
                                    if (limitCheck.isOverLimit) MaterialTheme.colorScheme.error
                                    else MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
                                ),
                        )
                    }
                }
            }

            if (limitCheck.isOverLimit) {
                val warnMsg = when (limitCheck) {
                    is SoulBodyLimitCheck.OverLimitChinese -> "超出中文上限 (${limitCheck.chars} / ${limitCheck.cap} 字)，请适当精简后再保存"
                    is SoulBodyLimitCheck.OverLimitEnglish -> "Over English limit (${limitCheck.words} / ${limitCheck.cap} words). Please shorten before saving."
                    SoulBodyLimitCheck.Ok -> ""
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.error.copy(alpha = 0.09f))
                        .border(0.75.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.28f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 11.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Icon(
                        imageVector = AppIcons.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = warnMsg,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

// ─── Scene 05 Right: SOUL.md Source Inspector Sheet ───────────────────────────

@Composable
internal fun SoulSourceInspectorSheet(
    file: SoulFile,
    onDismiss: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    val displayFile = remember(file) {
        val iconDisplay = if (SoulIcon.isDataUri(file.metadata.icon)) SoulIcon.SIDECAR_NAME else file.metadata.icon
        file.copy(metadata = file.metadata.copy(icon = iconDisplay))
    }
    val rawText = remember(displayFile) { SoulMDParser.serialize(displayFile) }
    val hairline = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.085f)

    SoulPaperSheet(
        title = "SOUL.md 原文",
        onDismiss = onDismiss,
        headerActionText = if (copied) "已复制" else "复制",
        onHeaderAction = {
            clipboard.setText(AnnotatedString(rawText))
            copied = true
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "minis-global/memory/SOUL.md",
                fontSize = 11.5.sp,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF15140F))
                    .border(0.75.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                    .padding(14.dp),
            ) {
                Text(
                    text = highlightSoulMarkdown(rawText),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    lineHeight = 20.sp,
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(13.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(0.75.dp, hairline, RoundedCornerShape(13.dp))
                    .padding(horizontal = 13.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(11.dp),
            ) {
                SettingsGlyphView(
                    spec = SettingsGlyphs.Photo,
                    tint = SettingsTints.teal,
                    size = 22.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (SoulIcon.isDataUri(file.metadata.icon)) "头像已独立存为 Sidecar" else "轻量文本结构存储",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "不向模型上下文注入 Base64 噪声，支持完整备份与跨端读取",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    )
                }
            }
        }
    }
}

private fun highlightSoulMarkdown(raw: String): AnnotatedString = buildAnnotatedString {
    val lines = raw.split("\n")
    var inFrontmatter = false
    lines.forEachIndexed { idx, line ->
        val trimmed = line.trim()
        when {
            trimmed == "---" -> {
                inFrontmatter = !inFrontmatter
                withStyle(SpanStyle(color = Color(0xFF8A8476))) { append(line) }
            }
            inFrontmatter && line.contains(':') -> {
                val c = line.indexOf(':')
                withStyle(SpanStyle(color = Color(0xFF8EB9F0))) { append(line.substring(0, c)) }
                withStyle(SpanStyle(color = Color(0xFFEAE5D9))) { append(":") }
                withStyle(SpanStyle(color = Color(0xFFA6D4A0))) { append(line.substring(c + 1)) }
            }
            trimmed.startsWith("**") -> {
                withStyle(SpanStyle(color = Color(0xFFF2DFAD), fontWeight = FontWeight.SemiBold)) { append(line) }
            }
            else -> {
                withStyle(SpanStyle(color = Color(0xFFEAE5D9))) { append(line) }
            }
        }
        if (idx < lines.lastIndex) append("\n")
    }
}

internal fun toggleTraitInBody(
    body: String,
    trait: SoulTraitSnippet,
    useEnglish: Boolean,
): String {
    var result = body
    var removed = false
    for (candidate in listOf(trait.snippetZh, trait.snippetEn)) {
        if (result.contains(candidate)) {
            result = result
                .replace("\n\n$candidate", "")
                .replace("$candidate\n\n", "")
                .replace("\n$candidate", "")
                .replace(candidate, "")
                .trim()
            removed = true
        }
    }
    if (removed) return result
    val target = trait.snippet(useEnglish)
    return if (body.isBlank()) target else "${body.trimEnd()}\n\n$target"
}

@Composable
internal fun SoulInkChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val bg = if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.11f)
    else Color.Transparent
    val borderColor = if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.11f)
    val contentColor = if (active) MaterialTheme.colorScheme.primary
    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.76f)
    Box(
        modifier = Modifier
            .height(27.dp)
            .clip(CircleShape)
            .background(bg)
            .border(0.75.dp, borderColor, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
        )
    }
}
