package com.openminis.app.ui.image

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.openminis.app.R
import com.openminis.app.data.model.LLMMessage
import com.openminis.app.data.model.ModelEntry
import com.openminis.app.data.model.effectiveOutputModalities
import com.openminis.app.data.repository.ProviderRepository
import com.openminis.app.image.CustomImageEndpointConfig
import com.openminis.app.image.ImageApiProtocol
import com.openminis.app.image.ImageGenerationRequest
import com.openminis.app.image.ImageStudioEngine
import com.openminis.app.image.ImageStudioStore
import com.openminis.app.image.StudioCustomPresets
import com.openminis.app.image.StudioGeneratedImage
import com.openminis.app.ui.components.MinisTopBar
import com.openminis.app.ui.theme.AppIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private enum class StudioTab(val label: String) {
    CREATE("创作台"),
    GALLERY("作品画廊"),
}

private data class ReferenceThumb(
    val part: LLMMessage.ImagePart,
    val label: String,
)

private val STUDIO_SIZES = listOf(
    "1024x1024" to "1:1 方图",
    "1792x1024" to "16:9 横屏",
    "1024x1792" to "9:16 竖屏",
    "1152x896" to "4:3 经典",
    "896x1152" to "3:4 海报",
)

private val STYLE_TAGS = listOf(
    "电影光影" to "cinematic lighting, high detail, 8k",
    "写实摄影" to "photorealistic, 35mm lens, natural lighting",
    "赛博朋克" to "cyberpunk, neon lights, futuristic atmosphere",
    "日系插画" to "anime illustration, clean lineart, vibrant colors",
    "极简设计" to "minimalist studio design, soft shadows, clean composition",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageStudioScreen(
    providerRepository: ProviderRepository,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember(context) { ImageStudioStore.getInstance(context) }
    val providerConfig by providerRepository.config.collectAsState()

    // Sort models with image output capability first
    val candidateEntries = remember(providerConfig) {
        val enabledIds = providerConfig.instances.filter { it.isEnabled }.map { it.id }.toSet()
        providerConfig.modelEntries
            .filter { it.providerInstanceId in enabledIds && !it.isHidden }
            .sortedByDescending { entry ->
                val outs = entry.model.effectiveOutputModalities ?: emptyList()
                val idLower = entry.model.id.lowercase()
                when {
                    "image" in outs -> 3
                    idLower.contains("image") || idLower.contains("flux") ||
                        idLower.contains("dall") || idLower.contains("janus") ||
                        idLower.contains("seedream") || idLower.contains("imagen") -> 2
                    else -> 1
                }
            }
    }

    var currentTab by remember { mutableStateOf(StudioTab.CREATE) }
    var prompt by remember { mutableStateOf("") }
    var negativePrompt by remember { mutableStateOf("") }
    var showNegative by remember { mutableStateOf(false) }

    var protocol by remember { mutableStateOf(ImageApiProtocol.AUTO) }
    var selectedEntry by remember(candidateEntries) {
        mutableStateOf(candidateEntries.firstOrNull())
    }
    var selectedSize by remember { mutableStateOf("1024x1024") }
    var batchCount by remember { mutableIntStateOf(1) }

    var showAdvanced by remember { mutableStateOf(false) }
    var pathOverride by remember { mutableStateOf("") }
    var extraBodyJson by remember { mutableStateOf("") }
    var customConfig by remember { mutableStateOf(store.loadCustomConfig()) }

    var referenceImages by remember { mutableStateOf<List<ReferenceThumb>>(emptyList()) }
    var history by remember { mutableStateOf(store.loadHistory()) }
    var latestImages by remember { mutableStateOf<List<StudioGeneratedImage>>(emptyList()) }

    var isGenerating by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showModelPicker by remember { mutableStateOf(false) }
    var previewImage by remember { mutableStateOf<StudioGeneratedImage?>(null) }

    val refPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val loaded = withContext(Dispatchers.IO) {
                    runCatching {
                        val mime = context.contentResolver.getType(uri) ?: "image/png"
                        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                            ?: return@runCatching null
                        ReferenceThumb(
                            part = LLMMessage.ImagePart(data = bytes, mimeType = mime),
                            label = uri.lastPathSegment?.substringAfterLast('/') ?: "参考图",
                        )
                    }.getOrNull()
                }
                if (loaded != null) {
                    referenceImages = (referenceImages + loaded).take(4)
                }
            }
        }
    }

    fun startGenerate() {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty() || isGenerating) return
        isGenerating = true
        errorMessage = null

        if (protocol == ImageApiProtocol.CUSTOM_WEBHOOK) {
            store.saveCustomConfig(customConfig)
        }

        scope.launch {
            try {
                val outcome = ImageStudioEngine.generate(
                    context = context,
                    providerRepository = providerRepository,
                    request = ImageGenerationRequest(
                        prompt = cleanPrompt,
                        negativePrompt = negativePrompt.trim(),
                        size = selectedSize,
                        count = batchCount,
                        protocol = protocol,
                        selectedEntry = selectedEntry,
                        pathOverride = pathOverride.trim().takeIf { it.isNotEmpty() },
                        extraBodyJson = extraBodyJson.trim(),
                        customConfig = customConfig,
                        referenceImages = referenceImages.map { it.part },
                    ),
                )
                latestImages = outcome.savedImages
                history = store.loadHistory()
            } catch (t: Throwable) {
                errorMessage = t.message ?: "生成失败，请检查接口配置"
            } finally {
                isGenerating = false
            }
        }
    }

    val pageBg = MaterialTheme.colorScheme.surface
    Scaffold(
        topBar = {
            MinisTopBar(
                title = { Text("AI 生图工作台") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(AppIcons.ArrowLeft, contentDescription = stringResource(R.string.common_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = pageBg),
            )
        },
        containerColor = pageBg,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(pageBg),
        ) {
            // Segmented tabs: Studio vs Gallery
            StudioSegmentedTabs(
                selected = currentTab,
                galleryCount = history.size,
                onSelect = { currentTab = it },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )

            when (currentTab) {
                StudioTab.CREATE -> {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                    ) {
                        // 1. Live Result Canvas
                        StudioResultPreviewCard(
                            latestImages = latestImages,
                            isGenerating = isGenerating,
                            errorMessage = errorMessage,
                            onImageClick = { previewImage = it },
                            onSaveToGallery = { img ->
                                val ok = store.exportToGallery(img)
                                Toast.makeText(
                                    context,
                                    if (ok) "已保存到系统相册" else "保存失败",
                                    Toast.LENGTH_SHORT,
                                ).show()
                            },
                        )

                        // 2. Prompt & Style Tags Card
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "画面描述 (Prompt)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = if (showNegative) "收起反向词" else "+ 反向词",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .clickable { showNegative = !showNegative }
                                                .padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                        Text(
                                            text = "+ 参考垫图",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .clickable { refPickerLauncher.launch(arrayOf("image/*")) }
                                                .padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                OutlinedTextField(
                                    value = prompt,
                                    onValueChange = { prompt = it },
                                    placeholder = {
                                        Text(
                                            text = "描述你想生成的画面细节、主体、光线、构图...",
                                            fontSize = 13.sp,
                                        )
                                    },
                                    minLines = 3,
                                    maxLines = 6,
                                    shape = RoundedCornerShape(13.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                                        unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                    ),
                                    modifier = Modifier.fillMaxWidth(),
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                // Quick style pills
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                ) {
                                    STYLE_TAGS.forEach { (label, tag) ->
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .clickable {
                                                    prompt = if (prompt.isBlank()) tag else "${prompt.trimEnd(',', ' ')}, $tag"
                                                },
                                        ) {
                                            Text(
                                                text = "+ $label",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            )
                                        }
                                    }
                                }

                                // Negative prompt
                                AnimatedVisibility(visible = showNegative) {
                                    Column(modifier = Modifier.padding(top = 10.dp)) {
                                        OutlinedTextField(
                                            value = negativePrompt,
                                            onValueChange = { negativePrompt = it },
                                            placeholder = {
                                                Text("排除元素，例如: blurry, watermark, low quality", fontSize = 12.5.sp)
                                            },
                                            singleLine = true,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }

                                // Reference images row
                                AnimatedVisibility(visible = referenceImages.isNotEmpty()) {
                                    Column(modifier = Modifier.padding(top = 10.dp)) {
                                        Text(
                                            text = "参考垫图 (${referenceImages.size}/4)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        ) {
                                            referenceImages.forEachIndexed { idx, ref ->
                                                Box(
                                                    modifier = Modifier
                                                        .size(56.dp)
                                                        .clip(RoundedCornerShape(10.dp)),
                                                ) {
                                                    AsyncImage(
                                                        model = ref.part.data,
                                                        contentDescription = ref.label,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize(),
                                                    )
                                                    Surface(
                                                        shape = CircleShape,
                                                        color = Color.Black.copy(alpha = 0.65f),
                                                        modifier = Modifier
                                                            .align(Alignment.TopEnd)
                                                            .padding(3.dp)
                                                            .size(18.dp)
                                                            .clickable {
                                                                referenceImages = referenceImages.filterIndexed { i, _ -> i != idx }
                                                            },
                                                    ) {
                                                        Box(contentAlignment = Alignment.Center) {
                                                            Icon(
                                                                AppIcons.Close,
                                                                contentDescription = "移除",
                                                                tint = Color.White,
                                                                modifier = Modifier.size(11.dp),
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 3. Protocol & Model Selector Card
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = "接口协议与模型",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Spacer(modifier = Modifier.height(8.dp))

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                ) {
                                    ImageApiProtocol.entries.forEach { p ->
                                        val selected = protocol == p
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.surface
                                            },
                                            border = if (selected) null else BorderStroke(
                                                0.5.dp,
                                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                                            ),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .clickable { protocol = p },
                                        ) {
                                            Text(
                                                text = p.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                                color = if (selected) {
                                                    MaterialTheme.colorScheme.onPrimary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                },
                                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = protocol.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(modifier = Modifier.height(10.dp))

                                if (protocol == ImageApiProtocol.CUSTOM_WEBHOOK) {
                                    // Preset templates for Custom HTTP mode
                                    Text(
                                        text = "一键填充常用接口模板",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                    ) {
                                        StudioCustomPresets.templates.forEach { tpl ->
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = MaterialTheme.colorScheme.surface,
                                                border = BorderStroke(
                                                    0.5.dp,
                                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                                ),
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable {
                                                        customConfig = tpl.config.copy(apiKey = customConfig.apiKey)
                                                    },
                                            ) {
                                                Text(
                                                    text = tpl.name,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))
                                    OutlinedTextField(
                                        value = customConfig.url,
                                        onValueChange = { customConfig = customConfig.copy(url = it) },
                                        label = { Text("接口 URL", fontSize = 12.sp) },
                                        singleLine = true,
                                        textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.5.sp),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = customConfig.model,
                                            onValueChange = { customConfig = customConfig.copy(model = it) },
                                            label = { Text("模型 ID", fontSize = 12.sp) },
                                            singleLine = true,
                                            textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.5.sp),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.weight(1f),
                                        )
                                        OutlinedTextField(
                                            value = customConfig.apiKey,
                                            onValueChange = { customConfig = customConfig.copy(apiKey = it) },
                                            label = { Text("API Key (可选)", fontSize = 12.sp) },
                                            singleLine = true,
                                            textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.5.sp),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedTextField(
                                        value = customConfig.bodyTemplateJson,
                                        onValueChange = { customConfig = customConfig.copy(bodyTemplateJson = it) },
                                        label = { Text("JSON 请求模板 ({{prompt}} {{model}} {{size}} {{n}})", fontSize = 11.5.sp) },
                                        minLines = 3,
                                        maxLines = 6,
                                        textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                } else {
                                    // Pick from configured OpenMinis models
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(
                                            0.5.dp,
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { showModelPicker = true },
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                                        ) {
                                            selectedEntry?.let { e ->
                                                val inst = providerRepository.instance(e.providerInstanceId)
                                                com.openminis.app.ui.theme.ModelVariantIcon(
                                                    modelIdOrName = e.model.id,
                                                    fallbackProviderType = inst?.providerType,
                                                    size = 26.dp,
                                                    customIconToken = e.customIcon,
                                                    fallbackCustomIconToken = inst?.customIcon,
                                                )
                                                Spacer(modifier = Modifier.width(10.dp))
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = selectedEntry?.let {
                                                        it.model.displayName.ifBlank { it.model.id }
                                                    } ?: "未找到可用模型，请先在供应商页添加",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Medium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                selectedEntry?.let { e ->
                                                    val inst = providerRepository.instance(e.providerInstanceId)
                                                    Text(
                                                        text = "${inst?.label ?: e.model.provider} · ${e.model.id}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                            Text(
                                                text = "切换模型",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 4. Size, Batch Count & Advanced Passthrough Card
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "画面比例与参数",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = if (showAdvanced) "收起高级参数" else "高级参数",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { showAdvanced = !showAdvanced }
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                ) {
                                    STUDIO_SIZES.forEach { (dim, label) ->
                                        val selected = selectedSize == dim
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                            } else {
                                                MaterialTheme.colorScheme.surface
                                            },
                                            border = BorderStroke(
                                                0.8.dp,
                                                if (selected) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                                },
                                            ),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { selectedSize = dim },
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                                color = if (selected) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                },
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "生成数量",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    listOf(1, 2, 4).forEach { n ->
                                        val selected = batchCount == n
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.surface
                                            },
                                            border = if (selected) null else BorderStroke(
                                                0.5.dp,
                                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                            ),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .clickable { batchCount = n },
                                        ) {
                                            Text(
                                                text = "${n}张",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            )
                                        }
                                    }
                                }

                                AnimatedVisibility(visible = showAdvanced) {
                                    Column(modifier = Modifier.padding(top = 10.dp)) {
                                        OutlinedTextField(
                                            value = pathOverride,
                                            onValueChange = { pathOverride = it },
                                            label = { Text("自定义路径覆盖 (如 /api/v3/images/generations)", fontSize = 11.5.sp) },
                                            singleLine = true,
                                            textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        OutlinedTextField(
                                            value = extraBodyJson,
                                            onValueChange = { extraBodyJson = it },
                                            label = { Text("额外 JSON 参数透传 (如 {\"watermark\": false})", fontSize = 11.5.sp) },
                                            singleLine = true,
                                            textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                        }

                        // Generate CTA Button
                        Button(
                            onClick = { startGenerate() },
                            enabled = prompt.isNotBlank() && !isGenerating,
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(vertical = 14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            if (isGenerating) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("正在绘制生成中...", fontWeight = FontWeight.SemiBold)
                            } else {
                                Icon(AppIcons.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("开始生成图片", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }

                StudioTab.GALLERY -> {
                    if (history.isEmpty()) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(32.dp),
                        ) {
                            Icon(
                                AppIcons.Image,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(44.dp),
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "画廊暂无生成作品",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "在「创作台」生成的每张作品都会自动归档于此，支持保存相册与二次垫图。",
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            contentPadding = PaddingValues(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            items(history, key = { it.id }) { img ->
                                GalleryItemCard(
                                    image = img,
                                    onClick = { previewImage = img },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Model Picker Bottom Sheet
    if (showModelPicker) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showModelPicker = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 28.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = "选择生图模型",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
                Text(
                    text = "已优先置顶支持图片输出模态或图像关键词的模型",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 12.dp),
                )
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                ) {
                    Column {
                        candidateEntries.forEachIndexed { idx, entry ->
                            val inst = providerRepository.instance(entry.providerInstanceId)
                            val isSelected = selectedEntry?.id == entry.id
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedEntry = entry
                                        showModelPicker = false
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                            ) {
                                com.openminis.app.ui.theme.ModelVariantIcon(
                                    modelIdOrName = entry.model.id,
                                    fallbackProviderType = inst?.providerType,
                                    size = 26.dp,
                                    customIconToken = entry.customIcon,
                                    fallbackCustomIconToken = inst?.customIcon,
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.model.displayName.ifBlank { entry.model.id },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    )
                                    Text(
                                        text = "${inst?.label ?: entry.model.provider} · ${entry.model.id}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        AppIcons.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            if (idx < candidateEntries.lastIndex) {
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Fullscreen Image Lightbox Dialog
    previewImage?.let { img ->
        Dialog(
            onDismissRequest = { previewImage = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = img.modelName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${img.protocolLabel} · ${img.sizeLabel} · ${"%.1f".format(img.durationMs / 1000.0)}s",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { previewImage = null }) {
                            Icon(AppIcons.Close, contentDescription = "关闭")
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    AsyncImage(
                        model = File(img.filePath),
                        contentDescription = img.prompt,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = img.prompt,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        StudioLightActionPill(icon = AppIcons.Download, label = "存相册") {
                            val ok = store.exportToGallery(img)
                            Toast.makeText(
                                context,
                                if (ok) "已保存到系统相册" else "保存失败",
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                        StudioLightActionPill(icon = AppIcons.Share, label = "分享") {
                            shareImageFile(context, File(img.filePath))
                        }
                        StudioLightActionPill(icon = AppIcons.Image, label = "设为垫图") {
                            runCatching { File(img.filePath).readBytes() }.getOrNull()?.let { bytes ->
                                referenceImages = (referenceImages + ReferenceThumb(
                                    part = LLMMessage.ImagePart(data = bytes, mimeType = "image/png"),
                                    label = "参考图",
                                )).take(4)
                                currentTab = StudioTab.CREATE
                                previewImage = null
                            }
                        }
                        StudioLightActionPill(icon = AppIcons.ContentCopy, label = "复用词") {
                            prompt = img.prompt
                            negativePrompt = img.negativePrompt
                            currentTab = StudioTab.CREATE
                            previewImage = null
                        }
                        StudioLightActionPill(icon = AppIcons.Delete, label = "删除", isDestructive = true) {
                            store.deleteImage(img.id)
                            history = store.loadHistory()
                            latestImages = latestImages.filterNot { it.id == img.id }
                            previewImage = null
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioSegmentedTabs(
    selected: StudioTab,
    galleryCount: Int,
    onSelect: (StudioTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(13.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
        ) {
            StudioTab.entries.forEach { tab ->
                val isSelected = selected == tab
                val label = if (tab == StudioTab.GALLERY) "${tab.label} ($galleryCount)" else tab.label
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent,
                    shadowElevation = if (isSelected) 1.dp else 0.dp,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelect(tab) },
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun StudioResultPreviewCard(
    latestImages: List<StudioGeneratedImage>,
    isGenerating: Boolean,
    errorMessage: String?,
    onImageClick: (StudioGeneratedImage) -> Unit,
    onSaveToGallery: (StudioGeneratedImage) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            if (isGenerating) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "正在调用生图模型绘制中...",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth(0.7f)
                            .height(4.dp)
                            .clip(RoundedCornerShape(999.dp)),
                    )
                }
            } else if (!errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.10f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            } else if (latestImages.isEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                        modifier = Modifier.size(44.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                AppIcons.Palette,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "多协议生图画布已就绪",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "支持 OpenAI Images、对话多模态、Gemini 与任意自定义 HTTP 接口",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                val main = latestImages.first()
                AsyncImage(
                    model = File(main.filePath),
                    contentDescription = main.prompt,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onImageClick(main) },
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "${main.modelName} · ${"%.1f".format(main.durationMs / 1000.0)}s",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    StudioLightActionPill(icon = AppIcons.Download, label = "保存到相册") {
                        onSaveToGallery(main)
                    }
                }
                if (latestImages.size > 1) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                    ) {
                        latestImages.forEach { img ->
                            AsyncImage(
                                model = File(img.filePath),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onImageClick(img) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GalleryItemCard(
    image: StudioGeneratedImage,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Column {
            AsyncImage(
                model = File(image.filePath),
                contentDescription = image.prompt,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f),
            )
            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = image.prompt,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${image.modelName} · ${image.sizeLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun StudioLightActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    isDestructive: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (isDestructive) {
            MaterialTheme.colorScheme.error.copy(alpha = 0.12f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f)
        },
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

private fun shareImageFile(context: Context, file: File) {
    runCatching {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/*"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "分享生成图片"))
    }.onFailure {
        Toast.makeText(context, "无法分享图片: ${it.message}", Toast.LENGTH_SHORT).show()
    }
}
