package com.openminis.app.ui.settings

import com.openminis.app.ui.theme.AppIcons
import com.openminis.app.ui.components.MinisTextButton
import com.openminis.app.R

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.openminis.app.data.db.ChatDao
import com.openminis.app.data.model.ProviderConfig
import com.openminis.app.data.model.ProviderType
import com.openminis.app.logging.AppLogger
import com.openminis.app.usage.LiveInstance
import com.openminis.app.usage.LiveModel
import com.openminis.app.usage.Tokens
import com.openminis.app.usage.UsageBucket
import com.openminis.app.usage.UsageDisplay
import com.openminis.app.usage.UsageGranularity
import com.openminis.app.usage.UsageGroup
import com.openminis.app.usage.UsageCountingPrefs
import com.openminis.app.usage.UsageGroupBy
import com.openminis.app.usage.UsageQuery
import com.openminis.app.usage.UsageRange
import com.openminis.app.usage.UsageReport
import com.openminis.app.usage.UsageReportBuilder
import com.openminis.app.usage.UsageReportLoader
import kotlinx.coroutines.CancellationException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.WeekFields
import java.util.Locale

/**
 * [T-token-attribution-snapshot] How trustworthy a row's model attribution is.
 *
 * These must stay visually distinct. Lumping them together is what made the
 * original bug invisible: an estimated row looked exactly like a measured one,
 * so nobody could tell that a session's history had been re-attributed to
 * whichever model it currently pointed at.
 */
internal enum class Attribution {
    /** A. Per-message snapshot — the model that actually served the request. */
    MEASURED,

    /**
     * B. Written before the snapshot columns existed. Attributed to the
     * session's CURRENT model, which may be wrong if the model was ever
     * switched. Shown, but labelled as an estimate.
     */
    ESTIMATED,

    /** C. Orphaned row: no snapshot AND no session to guess from. */
    UNKNOWN_SESSION,

    /**
     * D. Snapshot present, but the model is no longer in the live config
     * (provider deleted / model removed). Renders normally from the snapshot —
     * this is the case that used to collapse into "Unknown".
     */
    MEASURED_REMOVED,
}

/**
 * [T-token-attribution-snapshot] Map a stored `ProviderType` rawValue back to
 * its display name.
 *
 * Snapshots store the rawValue (`openAI`) rather than the display name
 * (`OpenAI`) precisely so grouping is stable: display names are localized and
 * historically inconsistent — iOS ended up with `Google`, `Gemini` and
 * `Google Gemini` as three separate sections for one provider. An unrecognised
 * rawValue (a provider type removed in a later build) degrades to the raw
 * string rather than vanishing.
 */
internal fun providerDisplayName(rawValue: String): String =
    runCatching { ProviderType.valueOf(rawValue).displayName }.getOrDefault(rawValue)

/**
 * [T-token-attribution-snapshot] Decide how trustworthy a usage row's model
 * attribution is.
 *
 * Extracted from the Composable so it can be unit-tested on the JVM: this is
 * the rule that decides whether a number is presented as fact or as a guess,
 * and getting it wrong in either direction is invisible in a screenshot.
 *
 * @param modelId resolved id (snapshot, else the session's current model),
 *   or null for an orphaned row with no session to fall back to.
 * @param hasSnapshot whether the row carries a per-message snapshot.
 * @param resolvesInConfig whether that id still exists in the live config.
 */
internal fun classifyAttribution(
    modelId: String?,
    hasSnapshot: Boolean,
    resolvesInConfig: Boolean,
): Attribution = when {
    modelId == null -> Attribution.UNKNOWN_SESSION
    !hasSnapshot -> Attribution.ESTIMATED
    !resolvesInConfig -> Attribution.MEASURED_REMOVED
    else -> Attribution.MEASURED
}

private const val TAG = "UsageStats"

private data class SegmentColors(val input: Color, val cacheWrite: Color, val cacheRead: Color, val output: Color)

/**
 * [T-usage-step2] Colours of the four stacked segments, input -> output.
 *
 * [usage-paper] These were four hues on paper — the theme's blue, its tertiary,
 * a 35% blue, and an orange — so the page's one chart carried more colour than
 * the rest of Settings combined. On paper a chart is printed, not coloured: the
 * four segments are one ink at four weights, read in the same order the legend
 * lists them, with the values spelled out beside every swatch.
 */
@Composable
private fun segmentColors(): SegmentColors {
    val ink = MaterialTheme.colorScheme.onSurface
    return SegmentColors(
        input = ink.copy(alpha = 0.88f),
        cacheWrite = ink.copy(alpha = 0.64f),
        cacheRead = ink.copy(alpha = 0.42f),
        output = ink.copy(alpha = 0.22f),
    )
}

/**
 * [T-usage-step2] The Usage page: range tabs, a KPI card, a stacked trend
 * chart, and a provider / model list. Every figure comes from
 * [UsageReportBuilder] (USAGE_METRICS_SPEC.md); this file only lays it out.
 * The report is built off the main thread by [UsageReportLoader].
 */
@Composable
fun UsageStatsScreen(
    chatDao: ChatDao,
    providerConfig: ProviderConfig? = null,
    onBack: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val countingPrefs = remember(context) { UsageCountingPrefs(context) }
    var countFromMs by remember { mutableStateOf(countingPrefs.countFromMs) }
    var hideRemoved by remember { mutableStateOf(countingPrefs.hideRemovedInstances) }
    var showNewPeriodDialog by remember { mutableStateOf(false) }

    var range by rememberSaveable { mutableStateOf(UsageRange.LAST_7_DAYS) }
    var groupBy by rememberSaveable { mutableStateOf(UsageGroupBy.PROVIDER) }
    var mergeModels by rememberSaveable { mutableStateOf(true) }
    var reloadKey by rememberSaveable { mutableIntStateOf(0) }
    // [T-usage-row-cache] The reload the cached rows were read for: a new
    // reloadKey (opening the page, Retry, a new day) reads fresh rows, while a
    // tab, a toggle or a rotation regroups the rows already read.
    var readForReload by rememberSaveable { mutableIntStateOf(-1) }
    var report by remember { mutableStateOf<UsageReport?>(null) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    var loadedDay by remember { mutableStateOf<LocalDate?>(null) }
    val live = remember(providerConfig) { liveConfig(providerConfig) }

    // Day rollover / time-zone change while the page sits in the background:
    // re-query on resume when the local date moved (spec 7.4).
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && loadedDay != null && loadedDay != LocalDate.now()) reloadKey++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(range, groupBy, mergeModels, reloadKey, live, countFromMs, hideRemoved) {
        loading = true
        failed = false
        val zone = ZoneId.systemDefault()
        val query = UsageQuery(
            range = range,
            zone = zone,
            nowMs = System.currentTimeMillis(),
            groupBy = groupBy,
            exactModelId = !mergeModels,
            firstWeekday = WeekFields.of(Locale.getDefault()).firstDayOfWeek,
            liveInstances = live.first,
            liveModels = live.second,
            countFromMs = countFromMs,
            hideRemovedInstances = hideRemoved,
        )
        try {
            val fresh = readForReload != reloadKey
            report = UsageReportLoader.load(chatDao, query, fresh = fresh)
            readForReload = reloadKey
            loadedDay = LocalDate.now(zone)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLogger.error(TAG, "usage report failed range=$range groupBy=$groupBy: ${e.javaClass.simpleName}: ${e.message}")
            failed = true
        }
        loading = false
    }

    SettingsScaffold(title = stringResource(R.string.usage_title), onBack = onBack) {
        RangeTabs(range) { range = it }
        // Switching ranges keeps the previous content on screen under a thin
        // progress bar instead of flashing an empty page.
        Box(Modifier.fillMaxWidth().height(2.dp).padding(horizontal = 16.dp)) {
            // [usage-paper] The default indicator is the theme's blue on a
            // lavender track — two colours for a 2dp line. Ink bar, ink track.
            if (loading) LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
            )
        }
        val r = report
        when {
            failed && r == null -> ErrorState { reloadKey++ }
            r == null -> Unit
            // Judged on the range the report was built for, not the tab just tapped.
            r.totals.tokens.total == 0L && (r.rangeStartMs == null || r.query.range == UsageRange.ALL) -> {
                EmptyState(stringResource(R.string.usage_empty_all), null)
                UsageCountingSection(
                    countFromMs = countFromMs,
                    hideRemoved = hideRemoved,
                    onToggleHideRemoved = { checked ->
                        countingPrefs.hideRemovedInstances = checked
                        hideRemoved = checked
                        reloadKey++
                    },
                    onStartNewPeriod = { showNewPeriodDialog = true },
                    onResetPeriod = {
                        countingPrefs.countFromMs = null
                        countFromMs = null
                        reloadKey++
                    },
                )
            }
            r.totals.tokens.total == 0L -> {
                RangeCaption(r)
                EmptyState(stringResource(R.string.usage_empty_range)) { range = UsageRange.ALL }
                UsageCountingSection(
                    countFromMs = countFromMs,
                    hideRemoved = hideRemoved,
                    onToggleHideRemoved = { checked ->
                        countingPrefs.hideRemovedInstances = checked
                        hideRemoved = checked
                        reloadKey++
                    },
                    onStartNewPeriod = { showNewPeriodDialog = true },
                    onResetPeriod = {
                        countingPrefs.countFromMs = null
                        countFromMs = null
                        reloadKey++
                    },
                )
            }
            else -> {
                RangeCaption(r)
                OverviewCard(r)
                TrendCard(r)
                DimensionBar(groupBy, mergeModels, onGroupBy = { groupBy = it }, onMerge = { mergeModels = it })
                GroupList(r)
                UsageCountingSection(
                    countFromMs = countFromMs,
                    hideRemoved = hideRemoved,
                    onToggleHideRemoved = { checked ->
                        countingPrefs.hideRemovedInstances = checked
                        hideRemoved = checked
                        reloadKey++
                    },
                    onStartNewPeriod = { showNewPeriodDialog = true },
                    onResetPeriod = {
                        countingPrefs.countFromMs = null
                        countFromMs = null
                        reloadKey++
                    },
                )
                Footer()
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showNewPeriodDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showNewPeriodDialog = false },
            title = { Text("开启新统计周期") },
            text = { Text("将从此刻开始统计新的用量周期。历史消息记录不会被删除，随时可以恢复统计全部历史。") },
            confirmButton = {
                com.openminis.app.ui.components.MinisTextButton(onClick = {
                    showNewPeriodDialog = false
                    val now = System.currentTimeMillis()
                    countingPrefs.countFromMs = now
                    countFromMs = now
                    reloadKey++
                }) {
                    Text("开启新周期")
                }
            },
            dismissButton = {
                com.openminis.app.ui.components.MinisTextButton(onClick = { showNewPeriodDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun UsageCountingSection(
    countFromMs: Long?,
    hideRemoved: Boolean,
    onToggleHideRemoved: (Boolean) -> Unit,
    onStartNewPeriod: () -> Unit,
    onResetPeriod: () -> Unit,
) {
    val periodSubtitle = remember(countFromMs) {
        if (countFromMs == null) {
            "当前统计全部历史记录"
        } else {
            val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.getDefault())
            "自 " + Instant.ofEpochMilli(countFromMs).atZone(ZoneId.systemDefault()).format(fmt) + " 起"
        }
    }
    Spacer(Modifier.height(12.dp))
    SettingsSection(header = "统计口径") {
        SettingsSwitchRow(
            title = "隐藏已删除供应商",
            subtitle = "不统计已从服务商列表移除的实例用量",
            checked = hideRemoved,
            onCheckedChange = onToggleHideRemoved,
            showDivider = true,
        )
        SettingsRow(
            title = "开启新统计周期",
            subtitle = periodSubtitle,
            onClick = onStartNewPeriod,
            showDivider = countFromMs != null,
        )
        if (countFromMs != null) {
            SettingsRow(
                title = "恢复统计全部历史",
                subtitle = "清除新周期起点标记",
                onClick = onResetPeriod,
                showDivider = false,
            )
        }
    }
}

/** Live instances and the model -> provider-type map the builder falls back on (spec 8.1). */
private fun liveConfig(config: ProviderConfig?): Pair<List<LiveInstance>, List<LiveModel>> {
    if (config == null) return emptyList<LiveInstance>() to emptyList()
    val instances = config.instances.map { LiveInstance(it.id, it.providerType.name, it.label) }
    val typeById = instances.associate { it.id to it.providerType }
    val models = config.modelEntries.mapNotNull { e -> typeById[e.providerInstanceId]?.let { LiveModel(e.model.id, it) } }
    return instances to models
}

// ─── Header ───────────────────────────────────────────────────────────────────

@Composable
private fun RangeTabs(selected: UsageRange, onSelect: (UsageRange) -> Unit) {
    val ranges = listOf(
        UsageRange.TODAY to R.string.usage_range_today,
        UsageRange.LAST_7_DAYS to R.string.usage_range_7d,
        UsageRange.LAST_30_DAYS to R.string.usage_range_30d,
        UsageRange.ALL to R.string.usage_range_all,
    )
    // [T-usage-paper] Was an M3 SingleChoiceSegmentedButtonRow: a 40dp outlined
    // track with 1dp borders, the only control on any settings page that drew
    // its own frame. SettingsSegmented is the same 5.5% ink track the rest of
    // the app uses, and it insets itself 12dp, so 4dp of outer padding puts it
    // on the same 16dp edge as the cards below.
    SettingsSegmented(
        items = ranges.map { stringResource(it.second) },
        selectedIndex = ranges.indexOfFirst { it.first == selected }.coerceAtLeast(0),
        onSelect = { onSelect(ranges[it].first) },
        modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp),
    )
}

@Composable
private fun RangeCaption(r: UsageReport) {
    val start = r.rangeStartMs ?: return
    val end = r.rangeEndMs ?: return
    val zone = r.query.zone
    val fmt = dayFormatter()
    val first = Instant.ofEpochMilli(start).atZone(zone).toLocalDate()
    val last = Instant.ofEpochMilli(end - 1).atZone(zone).toLocalDate()
    val dates = if (first == last) first.format(fmt) else "${first.format(fmt)} – ${last.format(fmt)}"
    Text(
        stringResource(R.string.usage_range_caption_fmt, dates),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        // 20dp: the same left edge as every section header on the page. At 32dp
        // the caption lined up with nothing.
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
    )
}

@Composable
private fun dayFormatter(): DateTimeFormatter {
    val locale = Locale.getDefault()
    return remember(locale) {
        DateTimeFormatter.ofPattern(android.text.format.DateFormat.getBestDateTimePattern(locale, "Md"), locale)
    }
}

// ─── Overview ─────────────────────────────────────────────────────────────────

@Composable
private fun OverviewCard(r: UsageReport) {
    val t = r.totals
    val colors = segmentColors()
    SettingsSection {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.usage_total_tokens), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(UsageDisplay.tokens(t.tokens.total), fontSize = 40.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(R.string.usage_non_cached_fmt, UsageDisplay.tokens(t.tokens.nonCached)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            val avg = r.dailyAvg?.let { stringResource(R.string.usage_daily_avg_fmt, UsageDisplay.tokens(it.toLong())) }
            val active = stringResource(R.string.usage_active_days_fmt, r.activeDays, r.calendarDays)
            Text(listOfNotNull(avg, active).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            SplitBar(t.tokens, colors)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Legend(colors.input, stringResource(R.string.usage_seg_input), t.tokens.input)
                    Legend(colors.cacheRead, stringResource(R.string.usage_seg_cache_read), t.tokens.cacheRead)
                }
                Column(Modifier.weight(1f)) {
                    Legend(colors.cacheWrite, stringResource(R.string.usage_seg_cache_write), t.tokens.cacheWrite)
                    Legend(colors.output, stringResource(R.string.usage_seg_output), t.tokens.output)
                }
            }
            Spacer(Modifier.height(12.dp))
            // [T-usage-paper] onSurface@7.5%, not outlineVariant: outlineVariant
            // is the *border* colour and at full strength it was the darkest
            // line on a page whose cards are separated by 8% ink.
            SettingsHairline(startInset = 0.dp)
            Spacer(Modifier.height(12.dp))
            // The hit rate is only as good as the share of input it is based on;
            // under 5% it says nothing and shows the em dash (design 2.3).
            val basis = t.cacheBasis
            val rate = t.hitRate?.takeIf { (basis ?: 0.0) >= 0.05 }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.usage_cache_hit), style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.width(8.dp))
                Text(UsageDisplay.percent(rate), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                if (rate != null && basis != null && basis < 0.995) {
                    Text(
                        stringResource(R.string.usage_cache_basis_fmt, UsageDisplay.percent(basis)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SplitBar(t: Tokens, c: SegmentColors) {
    val total = t.total.toFloat()
    // [usage-paper] With four weights of one ink, a boundary needs a line the
    // way a printed bar chart has one; the page colour does that job.
    val gapColor = MaterialTheme.colorScheme.surface
    Canvas(
        Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp))
            // surfaceVariant is a grey that reads as a hole on paper; 6% ink is
            // the same "empty track" the share bars below use.
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)),
    ) {
        if (total <= 0f) return@Canvas
        val gap = 1.dp.toPx()
        var x = 0f
        for ((value, color) in listOf(t.input to c.input, t.cacheWrite to c.cacheWrite, t.cacheRead to c.cacheRead, t.output to c.output)) {
            val w = size.width * value / total
            if (w > 0f) {
                drawRect(color, Offset(x, 0f), Size(w, size.height))
                val edge = x + w
                if (edge < size.width - gap && w > gap * 2) {
                    drawRect(gapColor, Offset(edge - gap, 0f), Size(gap, size.height))
                }
            }
            x += w
        }
    }
}

@Composable
private fun Legend(color: Color, label: String, value: Long) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text("$label ${UsageDisplay.tokens(value)}", style = MaterialTheme.typography.bodySmall)
    }
}

// ─── Trend ────────────────────────────────────────────────────────────────────

@Composable
private fun TrendCard(r: UsageReport) {
    val series = r.series
    if (series.isEmpty()) return
    val colors = segmentColors()
    var selected by remember(r) { mutableStateOf<Int?>(null) }
    val peak = series.maxOf { it.tokens.total }
    val zone = r.query.zone
    val granularity = r.granularity ?: UsageGranularity.DAY
    val dayFmt = dayFormatter()
    val todayLabel = stringResource(R.string.usage_today_short)
    val today = Instant.ofEpochMilli(r.query.nowMs).atZone(zone).toLocalDate()
    fun label(b: UsageBucket): String {
        val start = Instant.ofEpochMilli(b.startMs).atZone(zone)
        return when (granularity) {
            UsageGranularity.HOUR -> start.hour.toString()
            UsageGranularity.DAY -> if (start.toLocalDate() == today) todayLabel else start.dayOfMonth.toString()
            UsageGranularity.WEEK -> start.toLocalDate().format(dayFmt)
            UsageGranularity.MONTH -> start.month.getDisplayName(java.time.format.TextStyle.SHORT, Locale.getDefault())
        }
    }
    fun fullLabel(b: UsageBucket): String {
        val start = Instant.ofEpochMilli(b.startMs).atZone(zone)
        return when (granularity) {
            UsageGranularity.HOUR -> "%02d:00".format(start.hour)
            UsageGranularity.MONTH -> label(b)
            else -> start.toLocalDate().format(dayFmt)
        }
    }
    val a11y = stringResource(
        R.string.usage_a11y_chart_fmt,
        UsageDisplay.tokens(r.totals.tokens.total),
        UsageDisplay.tokens(peak),
        series.maxBy { it.tokens.total }.let(::fullLabel),
    )
    SettingsSection {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.usage_trend), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                val sel = selected?.let { series.getOrNull(it) }
                Text(
                    if (sel != null) "${fullLabel(sel)} · ${UsageDisplay.tokens(sel.tokens.total)}"
                    else stringResource(R.string.usage_trend_peak_fmt, UsageDisplay.tokens(peak)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(12.dp))
            val placeholder = MaterialTheme.colorScheme.outlineVariant
            val highlight = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
            val gapColor = MaterialTheme.colorScheme.surface
            Canvas(
                Modifier.fillMaxWidth().height(140.dp)
                    .semantics { contentDescription = a11y }
                    .pointerInput(series) {
                        detectTapGestures { pos ->
                            val i = (pos.x / (size.width.toFloat() / series.size)).toInt().coerceIn(0, series.lastIndex)
                            selected = if (selected == i) null else i
                        }
                    },
            ) {
                val slot = size.width / series.size
                val barW = (slot * 0.7f).coerceAtLeast(1f)
                val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                series.forEachIndexed { i, b ->
                    val left = i * slot + (slot - barW) / 2
                    if (i == selected) drawRect(highlight, Offset(i * slot, 0f), Size(slot, size.height))
                    val total = b.tokens.total
                    if (total == 0L) {
                        // Empty days keep their place (design 5.5): a faint dashed slot
                        // rather than a lone bar stretched across the card.
                        if (granularity != UsageGranularity.HOUR && barW >= 4f) {
                            drawRoundRect(placeholder, Offset(left, 0f), Size(barW, size.height), CornerRadius(3f), style = Stroke(1f, pathEffect = dash))
                        }
                        return@forEachIndexed
                    }
                    var top = size.height
                    val scale = if (peak > 0) size.height / peak.toFloat() else 0f
                    // [T-usage-paper] Clip the stack to a 3dp rounded column.
                    // Drawn as four raw rects the bar had square corners — on a
                    // page whose every card edge is a 16dp radius, seven square
                    // blocks were the only hard corners on screen. Rounding each
                    // segment separately would draw a visible seam at every
                    // boundary, so the clip goes around the whole stack.
                    val column = Path().apply {
                        addRoundRect(
                            RoundRect(
                                left = left,
                                top = 0f,
                                right = left + barW,
                                bottom = size.height,
                                radiusX = 3f,
                                radiusY = 3f,
                            ),
                        )
                    }
                    clipPath(column) {
                        val gap = 1.dp.toPx()
                        for ((value, color) in listOf(b.tokens.input to colors.input, b.tokens.cacheWrite to colors.cacheWrite, b.tokens.cacheRead to colors.cacheRead, b.tokens.output to colors.output)) {
                            val h = value * scale
                            if (h <= 0f) continue
                            drawRect(color, Offset(left, top - h), Size(barW, h))
                            // [usage-paper] Same paper gap as the KPI split bar:
                            // four ink weights need the boundary drawn.
                            if (h > gap * 2) drawRect(gapColor, Offset(left, top - h), Size(barW, gap))
                            top -= h
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            // At most ~7 axis labels, always including the last bucket.
            val step = ((series.size + 6) / 7).coerceAtLeast(1)
            Row(Modifier.fillMaxWidth()) {
                series.forEachIndexed { i, b ->
                    val show = (series.lastIndex - i) % step == 0
                    Text(
                        if (show) label(b) else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Visible,
                        modifier = Modifier.weight(1f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
            }
        }
    }
}

// ─── Groups ───────────────────────────────────────────────────────────────────

@Composable
private fun DimensionBar(groupBy: UsageGroupBy, merge: Boolean, onGroupBy: (UsageGroupBy) -> Unit, onMerge: (Boolean) -> Unit) {
    val dims = listOf(UsageGroupBy.PROVIDER to R.string.usage_dim_provider, UsageGroupBy.MODEL to R.string.usage_dim_model)
    // [T-usage-paper] The dimension picker and the merge toggle used to be one
    // crowded row: an outlined segmented control squeezed to weight(1f), then a
    // 11.5sp label and a 52dp-wide M3 switch fighting for the same 358dp. As a
    // card it reads like every other control on the page — the picker on top,
    // the toggle as a full 52dp row underneath, only when it applies.
    SettingsSection {
        SettingsSegmented(
            items = dims.map { stringResource(it.second) },
            selectedIndex = dims.indexOfFirst { it.first == groupBy }.coerceAtLeast(0),
            onSelect = { onGroupBy(dims[it].first) },
            modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 4.dp),
        )
        if (groupBy == UsageGroupBy.MODEL) {
            SettingsSwitchRow(
                title = stringResource(R.string.usage_merge_models),
                subtitle = stringResource(R.string.usage_merge_models_subtitle),
                checked = merge,
                onCheckedChange = onMerge,
                showDivider = false,
            )
        }
    }
}

@Composable
private fun GroupList(r: UsageReport) {
    val total = r.totals.tokens.total
    val folded = remember(r) { UsageDisplay.fold(r.groups) }
    val byModel = r.query.groupBy == UsageGroupBy.MODEL
    var otherOpen by remember(r) { mutableStateOf(false) }
    SettingsSection(modifier = Modifier.padding(top = 0.dp)) {
        val rows = folded.top
        rows.forEach { g -> GroupRow(g, total, byModel, merged = !r.query.exactModelId, divider = true) }
        if (folded.rest.isNotEmpty()) {
            OtherRow(folded.rest.size, folded.restTotal, total, otherOpen) { otherOpen = !otherOpen }
            if (otherOpen) folded.rest.forEach { g -> GroupRow(g, total, byModel, merged = !r.query.exactModelId, divider = true) }
        }
        folded.unknown?.let { GroupRow(it, total, byModel, merged = !r.query.exactModelId, divider = false) }
    }
}

@Composable
private fun groupTitle(g: UsageGroup, byModel: Boolean): String = when {
    byModel && g.key == UsageReportBuilder.UNKNOWN_MODEL -> stringResource(R.string.usage_unknown_model)
    byModel -> g.label ?: g.key
    g.key == UsageReportBuilder.UNKNOWN_PROVIDER -> stringResource(R.string.usage_unknown_provider)
    else -> providerDisplayName(g.key)
}

@Composable
private fun GroupRow(g: UsageGroup, reportTotal: Long, byModel: Boolean, merged: Boolean, divider: Boolean) {
    var expanded by remember(g.key) { mutableStateOf(false) }
    val share = UsageDisplay.share(g.tokens.total, reportTotal)
    val subtitle = if (byModel) {
        pluralStringResource(R.plurals.usage_n_providers, g.providerCount, g.providerCount)
    } else {
        pluralStringResource(R.plurals.usage_n_models, g.modelCount, g.modelCount)
    }
    Column {
        Column(
            // [T-usage-paper] 12dp, not 16: a row with no leading glyph starts its
            // text at 12dp everywhere else in settings, and these group rows are
            // exactly that — no icon, so 16 was 4dp of extra indent relative to
            // every neighbouring page.
            //
            // [T-usage-row-centering] Vertical padding moved onto the label band
            // itself (a 46dp band, everything centered inside it) instead of
            // 12dp around a 19dp line. Wrapping the text in 12dp of symmetric
            // padding looks centered in the numbers and is not: the 4dp share
            // bar plus its gap hangs below, so the whole label line sat ~7dp
            // above the optical middle of the block, and the eye read the rows
            // as top-aligned. Now the label line is the block, and the bar is
            // an underline beneath it.
            Modifier.fillMaxWidth().clickable { expanded = !expanded }.padding(horizontal = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 46.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // [T-usage-row-right] Name and count travel together as one
                // left-hand block that owns the slack, so total + share +
                // chevron hug the right edge.
                //
                // The name used to carry weight(1f, fill = false) with a second
                // weight(1f) spacer further down. Two weighted children split
                // the leftover width 50/50 — and with fill = false the name
                // never claimed its half, so the spacer kept a half-row of
                // emptiness and the numbers stopped around the middle of the
                // card. That is the misplacement this fixes; one weight on the
                // whole left block is the only thing holding the right cluster
                // against the edge.
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        groupTitle(g, byModel),
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(6.dp))
                    // [T-usage-row-centering] Name, count, total, share and
                    // chevron all sit in one centered Row. The small texts used
                    // to be baseline-aligned to the 16sp numbers, which put
                    // their glyphs a pixel low against the taller line — every
                    // row looked slightly off without anyone being able to say
                    // where.
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        // [T-usage-row-centering] Optical centering.
                        // CenterVertically centers the two line boxes, and
                        // because an 11.5sp line carries less ascent than a
                        // 16sp one, the small text's glyphs land ~2dp low
                        // against the number beside them — the row reads as
                        // resting on its baseline instead of centered. 2dp is
                        // the difference between the two optical centers.
                        modifier = Modifier.offset(y = (-2).dp),
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(UsageDisplay.tokens(g.tokens.total), style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.width(4.dp))
                // [T-usage-row-centering] Same 2dp optical lift as the subtitle.
                Text(
                    UsageDisplay.percent(share),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.offset(y = (-2).dp),
                )
                Icon(
                    if (expanded) AppIcons.ExpandMore else AppIcons.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                    modifier = Modifier.size(20.dp),
                )
            }
            ShareBar(share ?: 0.0)
            // The unknown-model bucket keeps its explanation (design 3.4).
            if (byModel && g.key == UsageReportBuilder.UNKNOWN_MODEL) {
                Text(stringResource(R.string.usage_attr_unknown_session), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
            }
            Spacer(Modifier.height(12.dp))
        }
        AnimatedVisibility(visible = expanded) {
            Column(Modifier.padding(start = 32.dp, end = 16.dp, bottom = 12.dp)) {
                for (c in g.children) {
                    DetailRow(childTitle(c, byModel), UsageDisplay.tokens(c.tokens.total))
                }
                if (byModel && merged && g.rawIds.isNotEmpty()) {
                    Text(
                        stringResource(R.string.usage_raw_ids_fmt, g.rawIds.joinToString(" · ")),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                }
                DetailRow(stringResource(R.string.usage_detail_fresh_input), UsageDisplay.tokens(g.tokens.input))
                DetailRow(stringResource(R.string.usage_detail_cache_read), UsageDisplay.tokens(g.tokens.cacheRead))
                DetailRow(stringResource(R.string.usage_detail_cache_creation), UsageDisplay.tokens(g.tokens.cacheWrite))
                DetailRow(stringResource(R.string.usage_detail_output), UsageDisplay.tokens(g.tokens.output))
                DetailRow(stringResource(R.string.usage_detail_cache_hit_rate), UsageDisplay.percent(g.hitRate))
            }
        }
        if (divider) RowDivider()
    }
}

@Composable
private fun childTitle(c: UsageGroup, byModel: Boolean): String = when {
    byModel && c.key == UsageReportBuilder.UNKNOWN_PROVIDER -> stringResource(R.string.usage_unknown_provider)
    byModel -> providerDisplayName(c.key)
    c.key == UsageReportBuilder.REMOVED_INSTANCE -> stringResource(R.string.usage_removed_instances)
    c.key == UsageReportBuilder.UNRECORDED_INSTANCE -> stringResource(R.string.usage_instance_unknown)
    else -> c.label ?: c.key
}

@Composable
private fun OtherRow(count: Int, value: Long, reportTotal: Long, open: Boolean, onToggle: () -> Unit) {
    val share = UsageDisplay.share(value, reportTotal)
    Column {
        Column(Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(horizontal = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 46.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.usage_other_fmt, count), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Spacer(Modifier.weight(1f))
                Text(UsageDisplay.tokens(value), style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.width(4.dp))
                // [T-usage-row-centering] Same 2dp optical lift as the group rows.
                Text(
                    UsageDisplay.percent(share),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.offset(y = (-2).dp),
                )
                Icon(
                    if (open) AppIcons.ExpandMore else AppIcons.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                    modifier = Modifier.size(20.dp),
                )
            }
            ShareBar(share ?: 0.0)
            Spacer(Modifier.height(12.dp))
        }
        RowDivider()
    }
}

@Composable
private fun ShareBar(share: Double) {
    // 6% ink track, matching the split bar in the KPI card. surfaceVariant was
    // two shades darker than the card and read as a second divider.
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
    // [usage-paper] The fill was the theme's blue: one row per provider means
    // a dozen blue bars under a page of ink type. Shares are ink like every
    // other bar on the page.
    val fill = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
    Canvas(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp))) {
        drawRect(track)
        // A sliver stays visible so a <1% row does not look empty.
        val w = if (share > 0) (size.width * share.toFloat()).coerceAtLeast(size.height) else 0f
        drawRect(fill, size = Size(w, size.height))
    }
}

@Composable
private fun RowDivider() {
    SettingsHairline(startInset = 12.dp)
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodySmall)
    }
}

// ─── States and footer ────────────────────────────────────────────────────────

@Composable
private fun ColumnScope.EmptyState(message: String, onShowAll: (() -> Unit)?) {
    SettingsSection {
        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (onShowAll != null) {
                Spacer(Modifier.height(12.dp))
                // MinisTextButton, not an M3 OutlinedButton: this page has no
                // bordered controls left after the range tabs, and a 1dp
                // outlined pill would reintroduce exactly the frame we removed.
                MinisTextButton(onClick = onShowAll) { Text(stringResource(R.string.usage_show_all)) }
            }
        }
    }
}

@Composable
private fun ErrorState(onRetry: () -> Unit) {
    SettingsSection {
        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.usage_error), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(12.dp))
            MinisTextButton(onClick = onRetry) { Text(stringResource(R.string.usage_retry)) }
        }
    }
}

@Composable
private fun Footer() {
    // 16dp, the same edge as section footers elsewhere; 32dp made these two
    // notes look like a different kind of text than the footers above them.
    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        for (note in listOf(R.string.usage_note_retained, R.string.usage_note_background)) {
            Text(stringResource(note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
