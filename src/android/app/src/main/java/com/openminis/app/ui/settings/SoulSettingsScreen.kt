package com.openminis.app.ui.settings

import com.openminis.app.ui.theme.AppIcons
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.R
import com.openminis.app.ui.components.SectionTextField
import com.openminis.app.ui.components.MinisAlertDialog
import com.openminis.app.ui.components.MinisButton
import com.openminis.app.ui.components.MinisOutlinedButton
import com.openminis.app.ui.components.MinisTextButton
import com.openminis.app.ui.components.appLauncherIconBitmap
import com.openminis.app.ui.components.safeLaunchPicker
import com.openminis.app.agent.SoulBodyLimitCheck
import com.openminis.app.agent.SoulIcon
import com.openminis.app.agent.SoulFile
import com.openminis.app.agent.SoulMDParser
import com.openminis.app.agent.SoulMetadata
import com.openminis.app.agent.SoulStore
import com.openminis.app.agent.SoulUserProfile
import com.openminis.app.agent.SoulUserProfileStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.withContext

/**
 * [T-soul-md] Settings page for editing SOUL.md. Mirrors iOS
 * `SoulSettingsView` (commit 6370d5a):
 *   - Header preview card showing `✨ [name]` + `[style]` (emoji is
 *     locked to ✨; the editable emoji field was removed to keep
 *     identity surface consistent across the app)
 *   - Identity fields: name, style, lang (Auto / Chinese / English)
 *   - Personality prompt (multiline) with soft-warning + hard-truncate
 *     length indicators (>2000 chars = yellow, >4000 = red)
 *   - "Restore Default" with confirmation dialog
 *   - "Save" writes to SOUL.md via [SoulStore.save] and refreshes the
 *     in-memory metadata cache so chat bubble headers update without a
 *     restart.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SoulSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var name by remember { mutableStateOf(SoulMetadata.DEFAULT.name) }
    var style by remember { mutableStateOf(SoulMetadata.DEFAULT.style) }
    var lang by remember { mutableStateOf(SoulMetadata.DEFAULT.lang) }
    var body by remember { mutableStateOf("") }
    var loaded by remember { mutableStateOf(false) }
    var showRestoreDialog by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }
    // Preserve the raw `emoji` field exactly as it appears in SOUL.md so
    // Save round-trips without clobbering a value the user may have set
    // on another device (or an older build). Not surfaced in the UI —
    // the identity emoji shown to the user is locked to ✨ everywhere
    // (see [SoulMetadata.displayEmoji]).
    var preservedEmoji by remember { mutableStateOf(SoulMetadata.DEFAULT.emoji) }
    // [T-android-soul-custom-icon] The user-settable identity icon: an emoji
    // literal, a data:image/png;base64 URI, or empty for the default sparkle.
    var icon by remember { mutableStateOf(SoulMetadata.DEFAULT.icon) }
    var showIconMenu by remember { mutableStateOf(false) }
    var showEmojiSheet by remember { mutableStateOf(false) }
    var iconError by remember { mutableStateOf<String?>(null) }

    var userDisplayName by remember { mutableStateOf("") }
    var userCallMe by remember { mutableStateOf("") }
    var userAvatarPath by remember { mutableStateOf("") }
    var baselineUserProfile by remember { mutableStateOf(SoulUserProfile()) }
    var pendingCropBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }

    val iconUnreadableMsg = stringResource(R.string.soul_icon_error_unreadable)
    val iconTooLargeMsg = stringResource(R.string.soul_icon_error_too_large)

    val userAvatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val bmp = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }
                }.getOrNull()
            }
            if (bmp != null) {
                pendingCropBitmap = bmp
            } else {
                iconError = iconUnreadableMsg
            }
        }
    }

    // [T-android-soul-save-in-appbar] What was loaded from disk, kept so
    // "has the user changed anything" is a comparison rather than a flag.
    //
    // A boolean set by every onValueChange would report dirty after a round
    // trip that lands back on the original text (type a character, delete it),
    // and would need a reset at each of the several places state is
    // reassigned — the load, the restore-default, and the save itself. A
    // snapshot compared by value cannot drift out of sync with the fields.
    var baseline by remember { mutableStateOf<SoulFile?>(null) }

    // [T-android-soul-custom-icon] Image import: decode → reject opaque →
    // centre-crop → 96px → PNG → base64 data URI. Runs off the main thread
    // because a full-resolution camera photo is expensive to decode and scan.
    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                val bmp = runCatching {
                    context.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it)
                    }
                }.getOrNull()
                if (bmp == null) {
                    SoulIcon.EncodeResult.Failure(SoulIcon.Rejection.UNREADABLE)
                } else {
                    SoulIcon.encode(bmp)
                }
            }
            when (result) {
                is SoulIcon.EncodeResult.Success -> icon = result.dataUri
                is SoulIcon.EncodeResult.Failure -> iconError = when (result.reason) {
                    SoulIcon.Rejection.TOO_LARGE -> iconTooLargeMsg
                    SoulIcon.Rejection.UNREADABLE -> iconUnreadableMsg
                }
            }
        }
    }

    // Initial load + (defensive) ensureExists. The Application-level call
    // already seeded on first run, but loading from a freshly cleared app
    // shouldn't crash.
    LaunchedEffect(Unit) {
        val parsed = withContext(Dispatchers.IO) {
            SoulStore.ensureExists(context)
            SoulStore.load(context) ?: SoulMDParser.parse(SoulStore.DEFAULT_CONTENT)
        }
        name = parsed.metadata.name
        preservedEmoji = parsed.metadata.emoji
        icon = parsed.metadata.icon
        style = parsed.metadata.style
        lang = parsed.metadata.lang
        body = parsed.body
        // [T-android-soul-save-in-appbar] Snapshot what disk holds, so the
        // dirty check starts from the loaded state rather than from the
        // pre-load defaults (which would read as "changed" immediately).
        //
        // Rebuilt through the same normalisation Save applies (ifBlank
        // fallbacks) rather than stored raw: a file whose `lang` is empty on
        // disk would otherwise compare unequal to the field state the instant
        // it loaded, and the screen would open already dirty.
        baseline = SoulFile(
            metadata = SoulMetadata(
                name = parsed.metadata.name.ifBlank { SoulMetadata.DEFAULT.name },
                emoji = parsed.metadata.emoji.ifBlank { SoulMetadata.DEFAULT.emoji },
                icon = parsed.metadata.icon,
                style = parsed.metadata.style,
                lang = parsed.metadata.lang.ifBlank { SoulMetadata.DEFAULT.lang },
            ),
            body = parsed.body,
        )
        val loadedProfile = withContext(Dispatchers.IO) { SoulUserProfileStore.load(context) }
        userDisplayName = loadedProfile.displayName
        userCallMe = loadedProfile.callMe
        userAvatarPath = loadedProfile.avatarPath
        baselineUserProfile = loadedProfile
        loaded = true
    }

    // Language-aware length check used by both the editor counter and the
    // Save button's enabled state. See [SoulStore.isOverLimit] for the rule.
    val bodyLimitCheck by remember(body) { derivedStateOf { SoulStore.isOverLimit(body) } }

    val currentFile = SoulFile(
        metadata = SoulMetadata(
            name = name.ifBlank { SoulMetadata.DEFAULT.name },
            emoji = preservedEmoji.ifBlank { SoulMetadata.DEFAULT.emoji },
            icon = icon,
            style = style,
            lang = lang.ifBlank { SoulMetadata.DEFAULT.lang },
        ),
        body = body,
    )
    val currentUserProfile = SoulUserProfile(
        displayName = userDisplayName.trim(),
        callMe = userCallMe.trim(),
        avatarPath = userAvatarPath,
    )
    val isDirty = loaded && baseline != null && (currentFile != baseline || currentUserProfile != baselineUserProfile)
    var showDiscardDialog by remember { mutableStateOf(false) }

    val save: () -> Unit = {
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    SoulStore.save(context, currentFile)
                    SoulUserProfileStore.save(context, currentUserProfile)
                }
                onBack()
            } catch (t: Throwable) {
                saveError = t.message ?: "save failed"
            }
        }
        Unit
    }

    // [T-android-soul-save-in-appbar] Leaving with unsaved edits asks first.
    // Routed through one lambda so the app bar's back arrow and the system
    // back gesture cannot disagree about whether the guard applies.
    val attemptBack: () -> Unit = {
        if (isDirty) showDiscardDialog = true else onBack()
    }
    BackHandler(enabled = isDirty) { showDiscardDialog = true }

    SettingsScaffold(
        title = stringResource(R.string.soul_settings_title),
        onBack = attemptBack,
        actions = {
            // Save lives in the app bar, where a top-level commit action
            // belongs and where it stays reachable without scrolling the
            // (long) prompt editor to the bottom.
            MinisTextButton(
                onClick = save,
                enabled = loaded && isDirty && !bodyLimitCheck.isOverLimit,
            ) { Text(stringResource(R.string.soul_save)) }
        },
    ) {
        SettingsSection(
            header = stringResource(R.string.soul_section_preview),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // [T-android-soul-custom-icon] A bare glyph does not read as
                // tappable — reported on iOS review — so the icon sits on a
                // filled circle with a hairline border and a pencil badge.
                // The circle doubles as the backdrop for transparent PNGs,
                // which by definition have no background of their own.
                Box(modifier = Modifier.width(48.dp), contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            // [T-paper-soul] Paper, not `surfaceVariant` + a 1dp
                            // `outlineVariant` ring: on this page those resolve
                            // to the card's own two nearest tones, so the circle
                            // either vanished or floated as a white sticker. A
                            // 4% ink wash and the page's 0.5dp hairline read as
                            // an engraved disc on the paper.
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f))
                            .border(
                                width = 0.5.dp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                                shape = CircleShape,
                            )
                            .clickable { showIconMenu = true },
                        contentAlignment = Alignment.Center,
                    ) {
                        SoulIconGlyph(icon = icon, sizeDp = 30.dp, emojiSp = 24.sp)
                        // Badge kept INSIDE the circle's bounds: on iOS an
                        // overhanging badge was clipped to a sliver by the
                        // enclosing button label. Ink, not primary blue — the
                        // only accent on this page is the Save action.
                        Icon(
                            imageVector = AppIcons.Edit,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(1.dp)
                                .size(15.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f))
                                .padding(3.dp),
                        )
                    }
                    SoulIconMenu(
                        expanded = showIconMenu,
                        hasIcon = icon.isNotEmpty(),
                        onDismiss = { showIconMenu = false },
                        onChooseEmoji = { showIconMenu = false; showEmojiSheet = true },
                        onChooseImage = {
                            showIconMenu = false
                            imagePicker.safeLaunchPicker(
                                PickVisualMediaRequest(
                                    ActivityResultContracts.PickVisualMedia.ImageOnly,
                                ),
                                context,
                                "SoulSettings",
                            )
                        },
                        onUseDefault = { showIconMenu = false; icon = "" },
                    )
                }
                Column(modifier = Modifier.padding(start = 4.dp)) {
                    Text(
                        text = name.ifBlank { "Minis" },
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (style.isNotBlank()) {
                        Text(
                            text = style,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        SettingsSection(
            header = "你的个人资料",
            footer = "设置你的显示名称、希望助手如何称呼你，以及圆形裁剪头像。",
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val userBmp = remember(userAvatarPath) {
                    if (userAvatarPath.isNotBlank()) {
                        runCatching { BitmapFactory.decodeFile(userAvatarPath) }.getOrNull()
                    } else null
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                        .clickable {
                            userAvatarPicker.safeLaunchPicker(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                context,
                                "SoulUserAvatar",
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (userBmp != null) {
                        Image(
                            bitmap = userBmp.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(48.dp).clip(CircleShape),
                        )
                    } else {
                        Icon(
                            imageVector = AppIcons.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "个人头像",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (userAvatarPath.isNotBlank()) "点击重新选择并圆形裁剪" else "点击从相册选择头像",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (userAvatarPath.isNotBlank()) {
                    MinisTextButton(onClick = {
                        SoulUserProfileStore.clearAvatar(context)
                        userAvatarPath = ""
                    }) {
                        Text("清除", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            SettingsHairline()
            SectionTextField(
                rowLabel = "显示名称",
                value = userDisplayName,
                onValueChange = { userDisplayName = it },
                singleLine = true,
                placeholder = "例如：阿明",
            )
            SettingsHairline()
            SectionTextField(
                rowLabel = "助手称呼你",
                value = userCallMe,
                onValueChange = { userCallMe = it },
                singleLine = true,
                placeholder = "例如：主人 / 老板 / 你的名字",
            )
        }

        SettingsSection(
            header = stringResource(R.string.soul_section_identity),
        ) {
            // [T-settings-field-row] Name and style are label–value rows, not
            // stacked outlined boxes: two bordered inputs read as a form bolted
            // onto a page of rows.
            //
            // [T-soul-identity-rhythm] The block used to be a Column with its
            // own 4dp padding, no separators, and a language mini-form dropped
            // into the middle of it (13sp caption 4dp from the card edge, three
            // equal buttons 8dp apart, the chosen one filled with primary). Three
            // different gutters and one saturated block inside a 358dp card is
            // what made the section look assembled rather than drawn. It is now
            // one column of 52dp rows on 12dp gutters with hairline creases
            // between them, and the language choice is a trailing control on the
            // same baseline as the two values above it.
            SectionTextField(
                rowLabel = stringResource(R.string.soul_field_name),
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                placeholder = SOUL_NAME_PLACEHOLDER,
            )
            SettingsHairline()
            // Emoji field intentionally removed — identity emoji is locked to ✨;
            // only name / style / lang are editable.
            SectionTextField(
                rowLabel = stringResource(R.string.soul_field_style),
                value = style,
                onValueChange = { style = it },
                singleLine = true,
                // An empty style row drew nothing at all — a 52dp blank strip
                // between the name and the language row. The hint is the shape
                // of the answer, not a label, so it sits in the value slot.
                placeholder = stringResource(R.string.soul_field_style_hint),
            )
            SettingsHairline()
            LangPicker(lang = lang, onLangChange = { lang = it })
        }

        SettingsSection(
            header = stringResource(R.string.soul_section_personality),
            footer = stringResource(R.string.soul_personality_footer),
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                // [T-android-editor-keyboard-overlap] The page scrolls and
                // pads for the keyboard (SettingsScaffold); this field asks
                // it to keep the caret's line in view, not just the field.
                //
                // [T-paper-soul] The editor used to draw DocumentEditorField's
                // `outlined` frame — 1dp of `outline`, 2dp of primary once
                // focused — which was the heaviest stroke on a page whose
                // hairline is 0.5dp at 8%. The frame is now paper: 4% ink wash,
                // one hairline, 12dp radius; the field itself is borderless.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f))
                        .border(
                            width = 0.5.dp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(12.dp),
                        ),
                ) {
                    com.openminis.app.ui.components.DocumentEditorField(
                        value = body,
                        onValueChange = { body = it },
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = FontFamily.Monospace,
                        ),
                        placeholder = stringResource(R.string.soul_body_placeholder),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(
                            horizontal = 12.dp,
                            vertical = 10.dp,
                        ),
                        outlined = false,
                        ownScroll = false,
                        minHeight = 240.dp,
                    )
                }
                Spacer(Modifier.height(6.dp))
                val isOverLimit = bodyLimitCheck.isOverLimit
                val warnColor: Color =
                    if (isOverLimit) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                val indicatorText: String = when (val c = bodyLimitCheck) {
                    is SoulBodyLimitCheck.Ok -> {
                        // Show the unit that matches whichever rule the
                        // current body is being measured against — mirrors
                        // iOS soulBodyCountText.
                        soulBodyCountTextAndroid(body)
                    }
                    is SoulBodyLimitCheck.OverLimitChinese -> stringResource(
                        R.string.soul_over_limit_chinese, c.chars, c.cap, SoulStore.ENGLISH_WORD_LIMIT,
                    )
                    is SoulBodyLimitCheck.OverLimitEnglish -> stringResource(
                        R.string.soul_over_limit_english, c.words, c.cap, SoulStore.CHINESE_CHAR_LIMIT,
                    )
                }
                Text(
                    text = indicatorText,
                    fontSize = 11.5.sp,
                    color = warnColor,
                )
            }
        }

        // [T-paper-soul] Restore-default was an outlined M3 button — a bordered
        // box that matched nothing else on the page. It resets every field, so
        // it is the page's one destructive action and gets the same centred
        // red line the delete actions use, on its own card.
        SettingsSection {
            SettingsDestructiveRow(
                title = stringResource(R.string.soul_restore_default),
                onClick = { showRestoreDialog = true },
            )
        }
    }

    // [T-android-soul-save-in-appbar] Unsaved-changes guard.
    //
    // Each button leads with the verdict and then names the consequence
    // ("OK, discard" / "Cancel, keep editing"), so the row scans correctly
    // whether the user reads the leading word or the trailing one — a bare
    // "Discard"/"Keep editing" pair reads fine but gives no cue about which
    // side is the safe one.
    //
    // Dismissing the dialog by tapping outside keeps the edits — the
    // conservative reading of an ambiguous gesture.
    if (showDiscardDialog) {
        MinisAlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = stringResource(R.string.soul_discard_confirm_title),
            text = stringResource(R.string.soul_discard_confirm_body),
            confirmText = stringResource(R.string.soul_discard_confirm),
            onConfirm = {
                showDiscardDialog = false
                onBack()
            },
            dismissText = stringResource(R.string.soul_discard_cancel),
        )
    }

    if (showRestoreDialog) {
        MinisAlertDialog(
            onDismissRequest = { showRestoreDialog = false },
            title = stringResource(R.string.soul_restore_confirm_title),
            text = stringResource(R.string.soul_restore_confirm_body),
            confirmText = stringResource(R.string.soul_restore_default),
            onConfirm = {
                val parsed = SoulMDParser.parse(SoulStore.DEFAULT_CONTENT)
                name = parsed.metadata.name
                preservedEmoji = parsed.metadata.emoji
                icon = parsed.metadata.icon
                style = parsed.metadata.style
                lang = parsed.metadata.lang
                body = parsed.body
                showRestoreDialog = false
            },
            dismissText = stringResource(R.string.soul_cancel),
            isDestructive = true,
        )
    }

    pendingCropBitmap?.let { cropSrc ->
        UserProfileAvatarCropDialog(
            bitmap = cropSrc,
            onDismiss = {
                pendingCropBitmap = null
            },
            onConfirm = { zoom, offsetXFraction, offsetYFraction ->
                val src = cropSrc
                pendingCropBitmap = null
                scope.launch {
                    val savedPath = withContext(Dispatchers.IO) {
                        SoulUserProfileStore.saveCroppedAvatar(
                            context = context,
                            source = src,
                            zoom = zoom,
                            offsetXFraction = offsetXFraction,
                            offsetYFraction = offsetYFraction,
                        )
                    }
                    userAvatarPath = savedPath
                }
            },
        )
    }

    saveError?.let { err ->
        MinisAlertDialog(
            onDismissRequest = { saveError = null },
            title = stringResource(R.string.soul_save_error_title),
            text = err,
            confirmText = stringResource(R.string.soul_ok),
            onConfirm = { saveError = null },
        )
    }

    // [T-android-soul-custom-icon] Image rejection is explained after the
    // fact here. There is no longer a transparency requirement to state up
    // front — any image is accepted (see soul_icon_image_hint) — so the only
    // remaining rejections are "couldn't be read" and "too large", neither of
    // which can be predicted before the user picks a file.
    iconError?.let { err ->
        MinisAlertDialog(
            onDismissRequest = { iconError = null },
            title = stringResource(R.string.soul_icon_error_title),
            text = err,
            confirmText = stringResource(R.string.soul_ok),
            onConfirm = { iconError = null },
        )
    }

    if (showEmojiSheet) {
        SoulEmojiPickerSheet(
            current = if (SoulIcon.isDataUri(icon)) "" else icon,
            onDismiss = { showEmojiSheet = false },
            onPick = { chosen -> icon = chosen; showEmojiSheet = false },
        )
    }
}

/**
 * [T-android-soul-custom-icon] The icon itself, rendered the same way
 * everywhere it appears: a decoded bitmap, an emoji, or the default sparkle.
 *
 * The bitmap decode is `remember`ed on the icon string. Without that, the
 * chat header would re-decode base64 on every recomposition — and headers
 * recompose on every streaming tick.
 */
@Composable
internal fun SoulIconGlyph(
    icon: String,
    sizeDp: Dp,
    emojiSp: TextUnit,
    sparkleTint: Brush? = null,
) {
    val context = LocalContext.current
    val bitmap = remember(icon) { SoulIcon.decode(icon) }
    // [T-default-avatar-launcher] Rasterized once per context, not per composition:
    // the chat header recomposes on every streaming tick and this is a
    // PackageManager query plus a draw into a Bitmap. Null when the launcher mark
    // cannot be read, in which case the sparkle emoji below still renders.
    val launcherIcon = remember(context) { appLauncherIconBitmap(context) }
    when {
        // Rounded rectangle, NOT a circle: at 18dp in the chat header a circle
        // eats the corners of a small avatar. Clipping here is also what makes
        // an opaque image acceptable at all — the refusal that used to guard
        // against "opaque rectangle reads as a broken tile" was a presentation
        // concern, and this is the presentation fix.
        bitmap != null -> Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = null,
            modifier = Modifier
                .size(sizeDp)
                .clip(RoundedCornerShape(sizeDp * SoulIcon.CORNER_RADIUS_FRACTION)),
        )
        icon.isNotEmpty() -> Text(text = icon, fontSize = emojiSp)
        // [T-default-avatar-launcher] Unset icon renders the app's own launcher
        // mark instead of the sparkle: the sparkle read as a generic "AI" badge
        // and never matched the icon the user taps on the home screen.
        //
        // The bitmap comes from [appLauncherIconBitmap], not painterResource:
        // on API 26+ that name resolves to an <adaptive-icon> XML and Compose's
        // resource loader refuses it with "Only VectorDrawables and rasterized
        // asset types are supported" — this branch is what crashed the app for
        // every user who had never picked a soul icon. When the mark cannot be
        // read at all, fall through to the sparkle rather than crash.
        sparkleTint != null && launcherIcon != null -> Image(
            bitmap = launcherIcon,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(sizeDp)
                .clip(RoundedCornerShape(sizeDp * SoulIcon.CORNER_RADIUS_FRACTION)),
        )
        else -> Text(text = SoulMetadata.DISPLAY_EMOJI, fontSize = emojiSp)
    }
}

@Composable
private fun SoulIconMenu(
    expanded: Boolean,
    hasIcon: Boolean,
    onDismiss: () -> Unit,
    onChooseEmoji: () -> Unit,
    onChooseImage: () -> Unit,
    onUseDefault: () -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.soul_icon_choose_emoji)) },
            onClick = onChooseEmoji,
        )
        DropdownMenuItem(
            text = {
                Column {
                    Text(stringResource(R.string.soul_icon_choose_image))
                    // Stated up front so the square crop isn't a surprise after
                    // picking. (There is no alpha requirement: opaque images are
                    // accepted and the rounded clip is what makes them look right.)
                    Text(
                        text = stringResource(R.string.soul_icon_image_hint),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            onClick = onChooseImage,
        )
        // Only offered when there is something to clear.
        if (hasIcon) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.soul_icon_use_default)) },
                onClick = onUseDefault,
            )
        }
    }
}

/**
 * Two rows of suggestions, tap-to-fill, a live preview at render size, and a
 * free-form field that normalizes per keystroke.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SoulEmojiPickerSheet(
    current: String,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
) {
    var draft by remember { mutableStateOf(current) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Text(
                text = stringResource(R.string.soul_icon_emoji_title),
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(16.dp))

            // Preview at the size the icon is actually drawn on the card.
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = draft.ifEmpty { SoulMetadata.DISPLAY_EMOJI },
                    fontSize = 30.sp,
                )
            }
            Spacer(Modifier.height(20.dp))

            SoulIcon.SUGGESTED_EMOJI.chunked(8).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    row.forEach { e ->
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    if (e == draft) MaterialTheme.colorScheme.primaryContainer
                                    else Color.Transparent,
                                )
                                .clickable { draft = e },
                            contentAlignment = Alignment.Center,
                        ) { Text(text = e, fontSize = 22.sp) }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = draft,
                // Normalized PER KEYSTROKE rather than validated on submit:
                // a second emoji replaces the first, and non-emoji input is
                // dropped silently instead of being accepted then rejected.
                onValueChange = { draft = SoulIcon.normalizeEmojiInput(it) },
                label = { Text(stringResource(R.string.soul_icon_emoji_field)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MinisOutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.soul_cancel))
                }
                MinisButton(
                    onClick = { onPick(draft) },
                    enabled = draft.isNotEmpty(),
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.soul_icon_set)) }
            }
        }
    }
}

/// Render the within-budget counter — picks the CJK character unit vs "words" depending on
/// the same CJK ratio rule that decides which cap applies. Standalone
/// helper so it stays out of the Composable hot-path's expression budget.
@Composable
private fun soulBodyCountTextAndroid(body: String): String {
    val trimmed = body.trim()
    if (trimmed.isEmpty()) return stringResource(R.string.soul_count_zero)
    var cjk = 0
    var total = 0
    var i = 0
    while (i < trimmed.length) {
        val cp = trimmed.codePointAt(i)
        total += 1
        val isCJK =
            cp in 0x4E00..0x9FFF ||
                cp in 0x3400..0x4DBF ||
                cp in 0x3040..0x309F ||
                cp in 0x30A0..0x30FF ||
                cp in 0xAC00..0xD7AF
        if (isCJK) cjk += 1
        i += Character.charCount(cp)
    }
    val ratio = if (total > 0) cjk.toDouble() / total else 0.0
    return if (ratio > SoulStore.CJK_RATIO_THRESHOLD) {
        val chars = trimmed.codePointCount(0, trimmed.length)
        stringResource(R.string.soul_count_chars, chars, SoulStore.CHINESE_CHAR_LIMIT)
    } else {
        val words = trimmed.split(Regex("\\s+")).count { it.isNotEmpty() }
        stringResource(R.string.soul_count_words, words, SoulStore.ENGLISH_WORD_LIMIT)
    }
}

/** Fallback name shown in the empty name row — the identity the page opens with. */
private const val SOUL_NAME_PLACEHOLDER = "Minis"

/**
 * [T-soul-identity-rhythm] The language choice as the card's third row: field
 * name on the left, a compact pill track on the right, on the same 52dp rhythm
 * and 12dp gutters as the name and style rows above it.
 *
 * It used to be a mini-form wedged into the card — a 13sp caption 4dp from the
 * edge, then three equal-width buttons 8dp apart with the selected one filled
 * with `primary`. That was the only saturated block on a page made of paper,
 * it started 4dp off the gutter every other row uses, and its three weights
 * (caption / buttons / rows) is what the section looked assembled from parts.
 *
 * The track and pill copy [SettingsSegmented]'s tokens — 5.5% ink track,
 * `surfaceContainerHigh` pill, its own hairline — so the two segmented controls
 * in the app are visibly the same control. Only the sizing differs: segments
 * are as wide as their labels instead of equal thirds of the card, because a
 * 13dp-high choice does not need 290dp of width to be understood.
 */
@Composable
private fun LangPicker(lang: String, onLangChange: (String) -> Unit) {
    val options = listOf(
        "auto" to stringResource(R.string.soul_lang_auto),
        "zh" to stringResource(R.string.soul_lang_zh),
        "en" to stringResource(R.string.soul_lang_en),
    )
    val selectedIndex = options.indexOfFirst { it.first == lang }.coerceAtLeast(0)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.soul_field_lang),
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
            maxLines = 1,
            // Same 92dp name column as [SectionLabelFieldRow], so the three
            // rows' values start on one vertical line even though only this one
            // has a control instead of text.
            modifier = Modifier.width(92.dp),
        )
        // Content-width track, pushed to the right edge: equal thirds of the row
        // would stretch a 13sp choice across 230dp, and the card already has a
        // full-width segmented control elsewhere ([SettingsSegmented]); this one
        // is a value, sized like one.
        Spacer(Modifier.weight(1f))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.055f))
                .padding(3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            options.forEachIndexed { index, (key, label) ->
                val selected = index == selectedIndex
                Box(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .then(
                            if (selected) {
                                Modifier
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .border(
                                        width = 0.5.dp,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
                                        shape = RoundedCornerShape(8.dp),
                                    )
                            } else {
                                Modifier
                            },
                        )
                        .clickable { onLangChange(key) }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.95f)
                        },
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun UserProfileAvatarCropDialog(
    bitmap: android.graphics.Bitmap,
    onDismiss: () -> Unit,
    onConfirm: (zoom: Float, offsetXFraction: Float, offsetYFraction: Float) -> Unit,
) {
    var zoom by remember { mutableStateOf(1f) }
    var offsetX by remember { mutableStateOf(0f) }
    var offsetY by remember { mutableStateOf(0f) }

    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("裁剪个人头像") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(200.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .border(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(200.dp)
                            .graphicsLayer {
                                scaleX = zoom
                                scaleY = zoom
                                translationX = offsetX * 80f * (zoom - 1f).coerceAtLeast(0.2f)
                                translationY = offsetY * 80f * (zoom - 1f).coerceAtLeast(0.2f)
                            },
                    )
                }
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text("缩放", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    androidx.compose.material3.Slider(
                        value = zoom,
                        onValueChange = { zoom = it },
                        valueRange = 1f..3f,
                    )
                    Text("左右位置", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    androidx.compose.material3.Slider(
                        value = offsetX,
                        onValueChange = { offsetX = it },
                        valueRange = -1f..1f,
                    )
                    Text("上下位置", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    androidx.compose.material3.Slider(
                        value = offsetY,
                        onValueChange = { offsetY = it },
                        valueRange = -1f..1f,
                    )
                }
            }
        },
        confirmButton = {
            MinisTextButton(onClick = { onConfirm(zoom, offsetX, offsetY) }) {
                Text("确认")
            }
        },
        dismissButton = {
            MinisTextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}
