package com.openminis.app.ui.sessions

import com.openminis.app.ui.theme.AppIcons
import android.os.Build
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import android.content.Intent
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.TextButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Surface
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.openminis.app.ui.components.MinisAlertDialog
import com.openminis.app.ui.components.MinisOutlinedButton
import com.openminis.app.ui.components.MinisMenu
import com.openminis.app.ui.components.MinisMenuDivider
import com.openminis.app.ui.components.SectionDesign
import com.openminis.app.ui.components.SectionTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import com.openminis.app.ui.components.glass.MinisBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Badge
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.openminis.app.service.SessionActivityTracker
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Brush.Companion.linearGradient
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.R
import com.openminis.app.data.db.ChatSessionEntity
import com.openminis.app.data.db.FolderEntity
import com.openminis.app.ui.theme.ChatColors
import com.openminis.app.ui.theme.minisFabColor
import com.openminis.app.data.repository.ChatRepository
import com.openminis.app.data.repository.ProviderRepository
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Date
import java.util.concurrent.TimeUnit
import com.openminis.app.ui.components.MinisTextButton
import com.openminis.app.ui.components.rememberDecorativeTick
import com.openminis.app.ui.components.decorativePhase
import androidx.compose.ui.graphics.graphicsLayer

// FAB color — use shared theme values

private data class CategoryStyle(val icon: ImageVector, val color: Color)

// 32 scenario categories — the first 16 are the original iOS set (kept verbatim
// so existing rows keep their glyph), the next 16 widen the picker to cover the
// scenarios the mock lists. Colors are the approved mock palette; every glyph is
// the same 24-grid / 1.75-stroke monoline so the grid reads as one family.
/**
 * [allCategories] in four labelled blocks of eight. Presentation only: each block
 * is a contiguous slice of the stored order, so the picker never reorders what the
 * database and the iOS client share.
 */
private val iconGroupLabels = listOf(
    R.string.sessionlist_icon_group_create,
    R.string.sessionlist_icon_group_daily,
    R.string.sessionlist_icon_group_life,
    R.string.sessionlist_icon_group_work,
)
// `lazy` because [allCategories] is declared further down the file; the slice
// itself is pure, so deferring it costs nothing and keeps the two definitions
// next to the code that reads them.
private val iconGroups: List<Pair<Int, List<String>>> by lazy {
    allCategories.chunked(iconGroupLabels.size * 2)
        .mapIndexed { index, chunk -> iconGroupLabels[index] to chunk }
}

private fun categoryStyle(category: String?): CategoryStyle {
    return when (category?.lowercase()) {
        "code"         -> CategoryStyle(AppIcons.Code, Color(0xFFF09A37))
        // [cat-icons] Writing is a page with a pen on it, not a bare nib. The
        // nib read as "edit"/"underline" at 21dp and was the very glyph the
        // row menu uses for "导出纯文本", so the category and the action wore
        // the same face. PenLine now belongs to that menu item alone.
        "writing"      -> CategoryStyle(AppIcons.Notes, Color(0xFF3478F6))
        "research"     -> CategoryStyle(AppIcons.Search, Color(0xFF30B0C7))
        "analysis"     -> CategoryStyle(AppIcons.BarChart, Color(0xFF5856D6))
        "creative"     -> CategoryStyle(AppIcons.Palette, Color(0xFFFF2D55))
        "chat"         -> CategoryStyle(AppIcons.Chat, Color(0xFF34C759))
        "math"         -> CategoryStyle(AppIcons.Sigma, Color(0xFF9B59B6))
        "translation"  -> CategoryStyle(AppIcons.Translate, Color(0xFF00BCD4))
        "health"       -> CategoryStyle(AppIcons.Favorite, Color(0xFFFF3B30))
        "finance"      -> CategoryStyle(AppIcons.CurrencyYen, Color(0xFF00C7BE))
        "travel"       -> CategoryStyle(AppIcons.Send, Color(0xFFF09A37))
        "education"    -> CategoryStyle(AppIcons.BookOpen, Color(0xFF3478F6))
        "design"       -> CategoryStyle(AppIcons.Dashboard, Color(0xFFE0457B))
        "productivity" -> CategoryStyle(AppIcons.Speed, Color(0xFFE0A800))
        "support"      -> CategoryStyle(AppIcons.HelpCircle, Color(0xFFC08552))
        "other"        -> CategoryStyle(AppIcons.MoreHoriz, Color(0xFFFF8A65))
        // ── wider scenario set ──
        "image"        -> CategoryStyle(AppIcons.Image, Color(0xFF7B74E4))
        "video"        -> CategoryStyle(AppIcons.Film, Color(0xFFE5684F))
        "audio"        -> CategoryStyle(AppIcons.GraphicEq, Color(0xFF12A594))
        "data"         -> CategoryStyle(AppIcons.Database, Color(0xFF0C7BE8))
        "automation"   -> CategoryStyle(AppIcons.Workflow, Color(0xFF7C4DFF))
        "legal"        -> CategoryStyle(AppIcons.Scale, Color(0xFF8E6BC8))
        "medical"      -> CategoryStyle(AppIcons.MedicalCross, Color(0xFF00897B))
        "food"         -> CategoryStyle(AppIcons.Utensils, Color(0xFFE9772E))
        "fitness"      -> CategoryStyle(AppIcons.Dumbbell, Color(0xFF2E9E5B))
        "shopping"     -> CategoryStyle(AppIcons.ShoppingBag, Color(0xFFC2185B))
        "home"         -> CategoryStyle(AppIcons.Armchair, Color(0xFFC97C5D))
        "pet"          -> CategoryStyle(AppIcons.PawPrint, Color(0xFFF4A261))
        "work"         -> CategoryStyle(AppIcons.Briefcase, Color(0xFF7A6FF0))
        "mail"         -> CategoryStyle(AppIcons.Email, Color(0xFF1E88E5))
        "social"       -> CategoryStyle(AppIcons.Groups, Color(0xFF00A0A0))
        "checklist"    -> CategoryStyle(AppIcons.List, Color(0xFF8E7CC3))
        else           -> CategoryStyle(AppIcons.Chat, Color(0xFF8E8E93))
    }
}

// Date period for section grouping (matching iOS)
private enum class DatePeriod(val label: String) {
    PINNED("Pinned"),     // labels are i18n'd at render time via sectionLabelFor
    TODAY("Today"),
    YESTERDAY("Yesterday"),
    THIS_WEEK("This Week"),
    THIS_MONTH("This Month"),
    EARLIER("Earlier"),
}

/**
 * Map a session's updatedAt timestamp to its display bucket. Mirrors iOS
 * `ContentView.groupedSessions`:
 *   - Today / Yesterday: calendar-day match
 *   - This Week: within the last 7 days (rolling window, not current week)
 *   - This Month: within the last 30 days (rolling window, NOT current calendar month)
 *   - Earlier: everything else
 */
private fun datePeriod(timestamp: Long): DatePeriod {
    val now = Calendar.getInstance()
    val cal = Calendar.getInstance().apply { time = Date(timestamp) }

    if (cal.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
        cal.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR)
    ) return DatePeriod.TODAY

    val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    if (cal.get(Calendar.YEAR) == yesterday.get(Calendar.YEAR) &&
        cal.get(Calendar.DAY_OF_YEAR) == yesterday.get(Calendar.DAY_OF_YEAR)
    ) return DatePeriod.YESTERDAY

    val diffDays = TimeUnit.MILLISECONDS.toDays(now.timeInMillis - timestamp)
    if (diffDays < 7) return DatePeriod.THIS_WEEK

    // iOS uses `monthAgo = now - 1 month` (rolling window). A calendar-month
    // match would push e.g. a March 30 session into "Earlier" on April 2 —
    // iOS still shows it in "This Month" until May 2.
    val monthAgo = Calendar.getInstance().apply { add(Calendar.MONTH, -1) }.timeInMillis
    if (timestamp > monthAgo) return DatePeriod.THIS_MONTH

    return DatePeriod.EARLIER
}

/**
 * [T-android-session-grouping] One rendered group block: a user-created group
 * plus the sessions filed into it.
 *
 * Holds session IDS, not session objects — the list differ re-evaluates this on
 * every emission, so the value must stay cheap to compare. (iOS learned the
 * same lesson as `SidebarGroup`; a `List<ChatSessionEntity>` here deep-compares
 * long message strings on every tick.)
 *
 * `ids` is EMPTY while collapsed, but [totalCount] keeps the real number so the
 * card can still say "5 chats".
 */
/**
 * [T-android-group-pause-badge-restamp] How recently a session must have
 * ENTERED its badge state for that badge to pass through to the collapsed
 * group card. 24h, matching iOS's `freshCornerBadgeSessionIds(within: 24*3600)`.
 */
private const val GROUP_BADGE_FRESH_WINDOW_MS = 24L * 60L * 60L * 1000L

data class FolderGroupBlock(
    val folder: FolderEntity,
    val ids: List<String>,
    val totalCount: Int,
    val isCollapsed: Boolean,
    val latestUpdatedAt: Long,
    /** Newest member's title — iOS folderSectionHeader's "N chats · title" summary line. */
    val summaryTitle: String? = null,
    /**
     * [T-android-group-pause-badge-restamp] Any member carrying a FRESH corner
     * badge (entered within the last 24h). Rendered on the card icon ONLY while
     * the group is collapsed — expanded members carry their own row badges, and
     * a header copy would leave the user guessing which row it refers to.
     * Mirrors iOS `SidebarGroup.anyPaused`.
     *
     * The freshness window is a GROUP-CARD filter only: session rows keep
     * rendering their badge unfiltered at any age. It exists so a pause from
     * days ago stops flagging its whole group forever.
     */
    val anyPaused: Boolean = false,
    /**
     * [T-android-group-running-ring] Any member currently running its agent
     * loop. Drives the comet round the group tile's edge (GroupLoadingBorder,
     * UI-261023-03), so a task started inside a group stays visible after the
     * group is folded shut.
     * Mirrors iOS `SidebarGroup.anyActive` (ContentView.swift:4771).
     *
     * Unlike [anyPaused] there is no freshness window: "running" is live state
     * that ends on its own, so it can never go stale.
     */
    val anyActive: Boolean = false,
    /**
     * [T-folder-pages] Members of an open folder not in [ids] because they
     * are past the pages shown; drives the "Show N more (M left)" row. Display
     * only: [totalCount], the badges and the summary still read every member.
     */
    val hiddenCount: Int = 0,
    /**
     * [T-folder-pages] Pages on screen, reveal included (iOS
     * `SidebarGroup.pagesShown`). "Show more" counts from this, not from the
     * stored count, so a tap after a reveal always adds a page.
     */
    val pagesShown: Int = 1,
    /**
     * [PAR-261022-02] The members the group tile shows, WeChat style: the
     * [MEMBER_TILE_MAX] most recently updated, newest first (sub agent chats
     * are not members). Empty for an empty group, which shows the group glyph.
     */
    val tileMembers: List<FolderTileMember> = emptyList(),
    /**
     * [UI-261023-03] The category of the most recently updated working member
     * (a chat before a sub agent), whose avatar colour tints the loading
     * comet. Null when nothing is working or that member has no category.
     */
    val activeCategory: String? = null,
    /**
     * [UI-261023-07] Any member has an unread reply (SessionUnreadStore).
     * Drawn on the tile's top-right corner while the group is collapsed;
     * open, the member rows show their own dots. Mirrors iOS
     * `SidebarGroup.anyUnread`.
     */
    val anyUnread: Boolean = false,
)

/** [PAR-261022-02] One cell of a group tile: a member's icon. */
data class FolderTileMember(val category: String?)

/** [PAR-261022-02] Members a group tile shows (four stay legible at 44dp; WeChat shows nine). */
internal const val MEMBER_TILE_MAX = 4

/**
 * [T-android-session-grouping] Partition sessions into group blocks + the
 * ungrouped remainder.
 *
 * Ordering rules, ported from iOS `computeGroupedSessionIDs`:
 *  - Input arrives `updated_at DESC`, so first-encounter order over the filed
 *    sessions IS the groups' activity order — no separate sort needed.
 *  - Pinned groups float above unpinned as a STABLE PARTITION, not a re-sort,
 *    so activity order survives inside each half.
 *  - **Group membership outranks pin for PLACEMENT**: a pinned session that is
 *    also filed renders inside its group, not in the Pinned bucket. Otherwise
 *    filing a pinned session looks like a no-op — the write lands but the row
 *    never moves. The pin itself is untouched: pinned members sort first inside
 *    the group and keep their pin glyph.
 *  - A `folder_id` pointing at a group we don't have renders as UNGROUPED
 *    rather than vanishing. There is no FK, so this is a normal state.
 *  - Empty groups render only while they are still plausibly WANTED: pinned
 *    (an explicit "keep this in front of me"), or created recently enough that
 *    the user is still filing into them. See [emptyGroupIsStillRelevant].
 */
/**
 * [T-android-empty-group-visibility] Whether a group with no members is still
 * worth a row.
 *
 * Two failure modes pull in opposite directions, and both are real:
 *
 *  - Show every empty group and deleting the last chat in one leaves a "ghost"
 *    the user cannot get rid of by the obvious means.
 *  - Hide every empty group and a group VANISHES the moment its last session
 *    moves out — which reads as data loss, and makes a group the user just
 *    created invisible before they can file anything into it.
 *
 * `isPinned` alone (the previous rule) is the wrong axis: it answers "does the
 * user want this at the top", not "is this group still live". A user who never
 * pins anything loses a group they created five seconds ago.
 *
 * The honest distinction is INTENT, approximated by age. A group created
 * recently is one the user is still setting up, so it stays visible and
 * droppable. A long-standing group that has drained to empty is the ghost case.
 * Pinning remains an explicit override in both directions.
 */
internal fun emptyGroupIsStillRelevant(
    folder: FolderEntity,
    nowMs: Long,
): Boolean = folder.isPinned || (nowMs - folder.createdAt) < EMPTY_GROUP_GRACE_MS

/**
 * How long a freshly created, still-empty group keeps its row. Long enough to
 * create a group and file chats into it across a couple of sittings; short
 * enough that a drained group does not linger for a whole day.
 */
internal const val EMPTY_GROUP_GRACE_MS: Long = 60L * 60L * 1000L

// `internal` so the accordion invariant can be tested for real rather than by
// matching source text — see SessionGroupAccordionTest.
internal fun partitionByFolder(
    sessions: List<ChatSessionEntity>,
    folders: List<FolderEntity>,
    /**
     * [T-android-groups-collapsed-on-launch] The one open group, or null for
     * all collapsed (the state on every cold start). An id naming a group
     * that is not in this render opens nothing.
     */
    expandedFolderId: String?,
    /**
     * Session ids carrying a corner badge entered within the last 24h,
     * snapshotted ONCE by the caller (iOS computes `freshCornerIds` the same
     * way, once per grouping pass, rather than entering the store per member).
     */
    freshBadgedIds: Set<String> = emptySet(),
    /** Ids whose agent loop is running — see [FolderGroupBlock.anyActive]. */
    activeSessionIds: Set<String> = emptySet(),
    /** [UI-261023-07] Ids with an unread reply — see [FolderGroupBlock.anyUnread]. */
    unreadIds: Set<String> = emptySet(),
    /** Injected so the empty-group recency rule is testable without a clock. */
    nowMs: Long = System.currentTimeMillis(),
    /**
     * [T-folder-pages] Pages the user opened per folder ("Show more" taps),
     * absent = the first page. Only the open folder is read.
     */
    folderPages: Map<String, Int> = emptyMap(),
    /**
     * [T-folder-pages] Select mode lists every member, so select-all covers
     * the whole folder (iOS: paging is display-only and off while selecting).
     */
    showAllMembers: Boolean = false,
    /**
     * [T-folder-pages] Rows that must stay visible: the session open in the
     * detail pane. The open folder widens to the page holding one.
     */
    revealIds: Set<String> = emptySet(),
    /**
     * [T-search-folder-expand] A search result set is on screen: every folder
     * in it opens with its matching members (no accordion, the saved open
     * folder is not read or touched), and an empty folder shows only when its
     * NAME matched ([searchMatchedFolderIds]).
     */
    searchResultsActive: Boolean = false,
    searchMatchedFolderIds: Set<String> = emptySet(),
    /** [T-search-folder-pages] Pages per folder in the result set, absent = the first 20. */
    searchFolderPages: Map<String, Int> = emptyMap(),
    /** [T-search-folder-collapse] Result folders the user folded for this search (unsaved). */
    searchCollapsedFolderIds: Set<String> = emptySet(),
): Pair<List<FolderGroupBlock>, List<ChatSessionEntity>> {
    if (folders.isEmpty()) return emptyList<FolderGroupBlock>() to sessions

    val byId = folders.associateBy { it.id }
    val members = LinkedHashMap<String, MutableList<ChatSessionEntity>>()
    val ungrouped = mutableListOf<ChatSessionEntity>()

    for (s in sessions) {
        val fid = s.folderId
        // Presence check against the loaded map — never a DB constraint.
        if (fid != null && byId.containsKey(fid)) {
            members.getOrPut(fid) { mutableListOf() }.add(s)
        } else {
            ungrouped.add(s)
        }
    }

    // First-encounter order = activity order. Empty groups are appended only
    // when they are still plausibly wanted — see [emptyGroupIsStillRelevant].
    val ordered = members.keys.toMutableList()
    for (f in folders) {
        if (f.id in members) continue
        // [T-search-folder-expand] In a result set an empty card is noise -
        // unless the folder's name is itself the match.
        val shown = if (searchResultsActive) f.id in searchMatchedFolderIds else emptyGroupIsStillRelevant(f, nowMs)
        if (shown) ordered.add(f.id)
    }

    // [T-android-group-accordion] At most ONE group is open at a time, and
    // [T-android-groups-collapsed-on-launch] only one the user opened: there
    // is no fallback that picks a group on their behalf. The old rules (an
    // inverse "collapsed" set whose empty state unfolded everything, then a
    // restored preference with an activity-order fallback) all ended with the
    // app choosing a group to open at launch; the user wants none open.
    val openId = expandedFolderId?.takeIf { it in ordered }

    val blocks = ordered.mapNotNull { fid ->
        val folder = byId[fid] ?: return@mapNotNull null
        val m = members[fid].orEmpty()
        // [T-search-folder-collapse] In a result set a folder is open unless the
        // user folded it for this search; the saved open folder is not read.
        val collapsed = if (searchResultsActive) fid in searchCollapsedFolderIds else fid != openId
        // Pinned members first, stable partition — the pin is a display
        // affordance inside the group, not a reason to leave it.
        val displayOrdered = m.filter { it.pinnedAt != null } + m.filter { it.pinnedAt == null }
        // [T-folder-pages] First page(s) only, widened to hold a revealed row.
        // [T-search-folder-pages] A result folder pages its matches 20 at a
        // time too (iOS: before the select-mode check, as there).
        val pages = if (collapsed) 1 else if (searchResultsActive) maxOf(1, searchFolderPages[fid] ?: 1) else FolderPages.revealing(
            index = displayOrdered.indexOfFirst { it.id in revealIds }.takeIf { it >= 0 },
            stored = folderPages[fid] ?: 1,
        )
        val (shown, hidden) = if (collapsed || (showAllMembers && !searchResultsActive)) displayOrdered.size to 0
            else FolderPages.page(displayOrdered.size, pages)
        FolderGroupBlock(
            folder = folder,
            ids = if (collapsed) emptyList() else displayOrdered.take(shown).map { it.id },
            totalCount = m.size,
            isCollapsed = collapsed,
            hiddenCount = hidden,
            pagesShown = pages,
            // Recency order (not display order) — this means "newest activity".
            latestUpdatedAt = m.firstOrNull()?.updatedAt ?: folder.updatedAt,
            summaryTitle = m.firstOrNull()?.title,
            // Early-exiting hash lookups over the pre-built snapshot — never a
            // per-member entry into the badge store.
            anyPaused = freshBadgedIds.isNotEmpty() && m.any { it.id in freshBadgedIds },
            anyActive = activeSessionIds.isNotEmpty() && m.any { it.id in activeSessionIds },
            anyUnread = unreadIds.isNotEmpty() && m.any { it.id in unreadIds },
            tileMembers = m.asSequence()
                .filter { !it.isChild }
                .sortedByDescending { it.updatedAt }
                .take(MEMBER_TILE_MAX)
                .map { FolderTileMember(it.category) }
                .toList(),
            activeCategory = if (activeSessionIds.isEmpty()) null else m.asSequence()
                .filter { it.id in activeSessionIds }
                // Same "newest" as the tile; a chat wins over a sub agent.
                .sortedWith(compareBy<ChatSessionEntity> { it.isChild }.thenByDescending { it.updatedAt })
                .firstOrNull()?.category,
        )
    }

    val pinnedFirst = blocks.filter { it.folder.isPinned } + blocks.filter { !it.folder.isPinned }
    return pinnedFirst to ungrouped
}

private fun groupSessionsByDate(sessions: List<ChatSessionEntity>): List<Pair<DatePeriod, List<ChatSessionEntity>>> {
    val pinned = sessions.filter { it.pinnedAt != null }.sortedByDescending { it.pinnedAt }
    val unpinned = sessions.filter { it.pinnedAt == null }
    val grouped = unpinned.groupBy { datePeriod(it.updatedAt) }
    val result = mutableListOf<Pair<DatePeriod, List<ChatSessionEntity>>>()
    if (pinned.isNotEmpty()) {
        result.add(DatePeriod.PINNED to pinned)
    }
    for (period in DatePeriod.entries) {
        if (period == DatePeriod.PINNED) continue
        grouped[period]?.let { result.add(period to it) }
    }
    return result
}

private fun relativeDate(context: Context, timestamp: Long): String {
    val now = System.currentTimeMillis()
    val diff = now - timestamp
    val seconds = TimeUnit.MILLISECONDS.toSeconds(diff)
    val minutes = TimeUnit.MILLISECONDS.toMinutes(diff)
    val hours = TimeUnit.MILLISECONDS.toHours(diff)

    if (seconds < 60) return context.getString(R.string.time_just_now)
    if (minutes < 60) return context.getString(R.string.time_minutes_ago, minutes.toInt())
    if (hours < 24) return context.getString(R.string.time_hours_ago, hours.toInt())

    val dateCal = Calendar.getInstance().apply { time = Date(timestamp) }
    val yesterdayCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    if (dateCal.get(Calendar.YEAR) == yesterdayCal.get(Calendar.YEAR) &&
        dateCal.get(Calendar.DAY_OF_YEAR) == yesterdayCal.get(Calendar.DAY_OF_YEAR)
    ) {
        return context.getString(R.string.time_yesterday)
    }

    val days = TimeUnit.MILLISECONDS.toDays(diff)
    if (days < 7) {
        // T172: device-locale weekday names via java.text.DateFormatSymbols.
        val dayNames = java.text.DateFormatSymbols(java.util.Locale.getDefault()).weekdays
        return dayNames[dateCal.get(Calendar.DAY_OF_WEEK)]
    }

    val month = dateCal.get(Calendar.MONTH) + 1
    val day = dateCal.get(Calendar.DAY_OF_MONTH)
    return "$month/$day"
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun SessionListScreen(
    chatRepository: ChatRepository,
    providerRepository: ProviderRepository,
    onSessionClick: (String) -> Unit,
    onNewChat: (String) -> Unit,
    onSettingsClick: () -> Unit,
    onAddProviderClick: () -> Unit = {},
    onSelectModelsClick: () -> Unit = {},
    onRestoreBackupClick: () -> Unit = {},
    onTerminalClick: () -> Unit = {},
    onRootfsClick: () -> Unit = {},
    // [T-android-scheduled-tasks-design] Entry to the scheduled-tasks list.
    onScheduledTasksClick: () -> Unit = {},
    /** [FEAT-261021-07] A network pill under the title: opens that Settings > Network page (a route). */
    onNetworkPageClick: (String) -> Unit = {},
    /**
     * [T-android-tablet-split] The session currently shown in the detail pane,
     * highlighted in the list. Non-null only in two-pane (tablet) mode — in
     * single-pane the list is never on screen next to a chat, so there is
     * nothing to reflect and the parameter stays null, leaving phone rendering
     * byte-identical to before.
     *
     * Deliberately NOT read from the nav back stack: in two-pane mode the
     * detail pane is owned by the ListDetail pane navigator, not by a NavHost
     * entry, so the back stack does not know what the detail is showing.
     *
     * A draft ("__new__…") id never matches a persisted row, so a new chat
     * highlights nothing — which is the intended behaviour (iOS parity: the
     * list has no selection until the draft is saved).
     */
    selectedSessionId: String? = null,
    /**
     * [T-android-draft-placeholder-row] Id of an unsaved draft the detail pane
     * is showing. Renders a synthetic "New Chat / No messages yet" row at the
     * top so the two-pane list always has a row matching the chat on screen.
     *
     * The row is a pure view construct with no database backing: a session is
     * created only by `ChatViewModel.ensureSession()` on the first send, so an
     * abandoned draft simply stops being passed here and the row disappears —
     * nothing to clean up. Mirrors iOS `ContentView.displaySessions`, which
     * prepends the same placeholder in split mode.
     */
    draftPlaceholderId: String? = null,
) {
    val context = LocalContext.current
    // T46: hoist VM ownership to the NavBackStackEntry's ViewModelStore so
    // [searchQuery] / [isSearchActive] survive navigation. The previous
    // `remember {}` scoping tied the VM to the composable's lifetime — pushing
    // to chat detail destroyed it, then pop-back rebuilt a fresh VM with
    // empty search state. Mirrors iOS where ContentView's `@State searchText`
    // survives a NavigationLink push because the parent view never unmounts.
    val viewModel: SessionListViewModel = androidx.lifecycle.viewmodel.compose.viewModel(
        factory = SessionListViewModel.factory(chatRepository, providerRepository, context),
    )
    val persistedSessions by viewModel.displayedSessions.collectAsState()
    // [T-android-draft-placeholder-row] Prepend the synthetic draft row. Built
    // here rather than in the ViewModel precisely because it must never reach
    // the database or the repository's flows — it exists for exactly as long
    // as the detail pane holds an unsaved draft, and vanishes on its own when
    // the user switches away without sending. Mirrors iOS displaySessions.
    val sessions = remember(persistedSessions, draftPlaceholderId) {
        val draftId = draftPlaceholderId
        if (draftId == null || persistedSessions.any { it.id == draftId }) {
            persistedSessions
        } else {
            val now = System.currentTimeMillis()
            listOf(
                com.openminis.app.data.db.ChatSessionEntity(
                    id = draftId,
                    // Left null so the row falls through to the same
                    // "New Chat" default a titleless persisted session uses.
                    title = null,
                    modelId = "",
                    createdAt = now,
                    updatedAt = now,
                    folderId = null,
                ),
            ) + persistedSessions
        }
    }
    val isInitialLoadComplete by viewModel.isInitialLoadComplete.collectAsState()
    val isSearchActive by viewModel.isSearchActive.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val isSearching by viewModel.isSearching.collectAsState()
    val searchSnippets by viewModel.searchSnippets.collectAsState()
    val isSelecting by viewModel.isSelecting.collectAsState()
    val selectedIds by viewModel.selectedIds.collectAsState()
    val regeneratingIds by viewModel.regeneratingIds.collectAsState()
    val providerConfig by providerRepository.config.collectAsState()
    val hasProviders = providerConfig.instances.isNotEmpty()
    val hasGroups = providerConfig.modelGroups.isNotEmpty()
    // [T-android-startup-config-stall] Provider config now loads off-thread, so
    // for a brief startup window `providerConfig` is the empty placeholder.
    // Gate the onboarding/list render on this too (alongside the sessions
    // initial-load flag) so an existing user with providers but zero sessions
    // doesn't flash the "add a provider" onboarding before the real config emits.
    val configLoaded by providerRepository.configLoaded.collectAsState()
    val scope = rememberCoroutineScope()
    val isDark = ChatColors.isDark

    // [T-android-search-focus-sticky] When the user opens search but types
    // nothing (or only whitespace) and then navigates into a chat, the
    // VM-backed search state survives the navigation, so on return the search
    // bar is still open and focused — the user has to manually tap the X to
    // close it. Collapse search BEFORE navigating when the query is blank;
    // keep it (query + results) when there's a real query so returning lands
    // back on the same search. Collapsing flips isSearchActive false, which
    // removes the search TextField from composition and releases its focus.
    fun exitSearchIfQueryBlank() {
        if (viewModel.isSearchActive.value && viewModel.searchQuery.value.isBlank()) {
            viewModel.searchQuery.value = ""
            viewModel.isSearchActive.value = false
        }
    }

    // [T-android-new-chat-shortcut] Ctrl/⌘+F, raised at the split scaffold's
    // root so it fires from either pane. Opening the search is all that is
    // needed — the field takes focus on its own when it enters composition
    // (see the LaunchedEffect on the search TextField).
    //
    // `drop(1)` skips the counter's current value: collecting a StateFlow
    // replays it immediately, which would spring the search open every time
    // this screen recomposed into view after any earlier shortcut press.
    val searchRequests = com.openminis.app.ui.navigation.SessionSearchRequest.requests
    LaunchedEffect(Unit) {
        searchRequests.drop(1).collect {
            viewModel.isSearchActive.value = true
        }
    }
    // Wrapped navigation callbacks: run the search-collapse check first, then
    // navigate. Used everywhere a session tap / new-chat creation navigates.
    // [T-session-paused-badge-active-false-positive] Do NOT clear the PAUSED
    // badge on open: merely opening an interrupted session does not resolve it.
    // The badge is now driven by ChatViewModel's canResume flow — it clears only
    // when the interruption is actually resolved (Resume tapped / new message
    // sent / loop completed), and the ChatViewModel re-asserts it on load if the
    // session is still interrupted. Clearing here just caused a flicker.
    val onSessionClickGuarded: (String) -> Unit = { id ->
        exitSearchIfQueryBlank()
        onSessionClick(id)
    }
    val onNewChatGuarded: (String) -> Unit = { id -> exitSearchIfQueryBlank(); onNewChat(id) }

    var showDeleteDialog by remember { mutableStateOf(false) }
    var deleteTargetId by remember { mutableStateOf<String?>(null) }
    // [T-android-session-grouping] Group management dialogs.
    var folderToRename by remember { mutableStateOf<FolderEntity?>(null) }
    var folderToDissolve by remember { mutableStateOf<FolderEntity?>(null) }
    // iOS "Delete Group & N Sessions" — pair carries the member count so the
    // confirmation can restate the consequence.
    var folderToDelete by remember { mutableStateOf<Pair<FolderEntity, Int>?>(null) }
    var showBulkDeleteDialog by remember { mutableStateOf(false) }
    // [T-android-chip-new-group] "New group" dialog, opened from the trailing
    // + chip in the grouping row.
    var showCreateFolder by remember { mutableStateOf(false) }
    // [T-android-session-multi-export] Multi-select export: progress while it
    // runs, then the summary (several sessions) before the share sheet.
    var multiExportProgress by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var multiExportResult by remember { mutableStateOf<com.openminis.app.share.SessionExporter.Result?>(null) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var editSession by remember { mutableStateOf<ChatSessionEntity?>(null) }
    var showBrowserSheet by remember { mutableStateOf(false) }
    var showBrowserSettings by remember { mutableStateOf(false) }
    val browserTabPool = remember { com.openminis.app.browser.BrowserTabPool(context) }

    // [T-android-session-grouping] Groups are pulled out FIRST; only the
    // leftovers go through date bucketing. Assembly order below is
    // Pinned → group block → date buckets, matching iOS.
    val folders by viewModel.folders.collectAsState()
    // [T-android-groups-collapsed-on-launch] In memory only: null (all
    // collapsed) on every cold start.
    val expandedFolderId by viewModel.expandedFolderId.collectAsState()
    val folderMemberCounts by viewModel.folderMemberCounts.collectAsState()
    val groupPickerRequest by viewModel.groupPickerRequest.collectAsState()
    // [T-search-folder-expand] A result set on screen (iOS searchResultsActive:
    // a real query whose results have arrived) is grouped by folder, every
    // folder in it open with its matches. Until the first results arrive the
    // group cards stay out: padding a pending result set with every group is
    // noise, not structure.
    val searchResultsReady by viewModel.searchResultsReady.collectAsState()
    val searchMatchedFolderIds by viewModel.searchMatchedFolderIds.collectAsState()
    val searchResultsActive = isSearchActive && searchQuery.isNotBlank() && searchResultsReady
    // [T-search-folder-pages] Kept apart from folderPages (the normal list's).
    val searchFolderPages by viewModel.searchFolderPages.collectAsState()
    // [T-search-folder-collapse] Folded for this search only; never saved.
    val searchCollapsedFolderIds by viewModel.searchCollapsedFolderIds.collectAsState()
    val showFolderBlock = !isSearchActive || searchQuery.isBlank() || searchResultsActive
    // [T-android-group-pause-badge-restamp] Snapshot the fresh-badge set ONCE
    // per grouping pass (iOS does the same in computeGroupedSessionIDs). The
    // set itself is the recomposition key: as badges age past the 24h window
    // the set recomputed on the next ambient refresh differs and the cards
    // re-derive — which is exactly the "picked up on the next refresh rather
    // than by a dedicated timer" semantics iOS documents. `sessionBadges` is
    // collected so a push/remove re-enters this block promptly.
    // `revision` is keyed alongside the queue map because a pure RE-STAMP
    // (badge already at the head of its queue) leaves `byId` equals-identical
    // and is therefore conflated away — yet it can flip a card from stale to
    // fresh. See SessionBadgeStore.revision.
    val sessionBadges by com.openminis.app.service.SessionBadgeStore.byId.collectAsState()
    val badgeRevision by com.openminis.app.service.SessionBadgeStore.revision.collectAsState()
    val freshBadgedIds = remember(sessionBadges, badgeRevision) {
        com.openminis.app.service.SessionBadgeStore
            .freshCornerBadgeSessionIds(GROUP_BADGE_FRESH_WINDOW_MS)
    }
    // [T-android-group-running-ring] Live running set, so a collapsed group
    // can show that one of its members is still working. Keyed into the
    // partition memo — without it the blocks would keep a stale snapshot and
    // the ring would never appear or never clear.
    // [T-android-sidebar-subagent-running] A session is working if it is
    // streaming OR it has sub agents running on its behalf. The second half is
    // invisible to the streaming tracker: a sub agent registers activity under
    // its own hidden child session id, which no row here carries, so a
    // conversation that had delegated everything out went dark while its work
    // continued.
    // [T-scheduled-active-session-android] Both halves (and a chat waiting on
    // its own scheduled task) now come from the tracker's one "processing" set.
    val activeSessionIds by SessionActivityTracker.processingSessions.collectAsState()
    // [UI-261023-07] Chats with an unread reply, for the group tile's dot.
    val unreadIds by com.openminis.app.service.SessionUnreadStore.ids.collectAsState()
    // [T-folder-pages] Pages per open folder. The folder block is not built in
    // search, so a search neither reads nor resets these: leaving search shows
    // the list where it was.
    val folderPages by viewModel.folderPages.collectAsState()
    val revealIds = remember(selectedSessionId) { setOfNotNull(selectedSessionId) }
    val folderPartition = remember(
        sessions, folders, expandedFolderId, showFolderBlock, freshBadgedIds, activeSessionIds, unreadIds,
        folderPages, isSelecting, revealIds, searchResultsActive, searchMatchedFolderIds, searchFolderPages,
        searchCollapsedFolderIds,
    ) {
        if (showFolderBlock) {
            partitionByFolder(
                sessions, folders, expandedFolderId, freshBadgedIds, activeSessionIds,
                unreadIds = unreadIds,
                folderPages = folderPages,
                showAllMembers = isSelecting,
                revealIds = revealIds,
                searchResultsActive = searchResultsActive,
                searchMatchedFolderIds = if (searchResultsActive) searchMatchedFolderIds else emptySet(),
                searchFolderPages = if (searchResultsActive) searchFolderPages else emptyMap(),
                searchCollapsedFolderIds = if (searchResultsActive) searchCollapsedFolderIds else emptySet(),
            )
        } else emptyList<FolderGroupBlock>() to sessions
    }
    // [T-folder-pages] A page a reveal opened stays open once the selection
    // moves on (iOS commitRevealedFolderPages): the rows the user was looking
    // at must not vanish under them. Only the normal list builds blocks, so a
    // search or select pass is never written back.
    LaunchedEffect(folderPartition) {
        if (searchResultsActive) return@LaunchedEffect
        for (b in folderPartition.first) {
            if (!b.isCollapsed && b.pagesShown > (folderPages[b.folder.id] ?: 1)) {
                viewModel.keepFolderPages(b.folder.id, b.pagesShown)
            }
        }
    }
    val folderBlocks = folderPartition.first
    val groupedSessions = remember(folderPartition) { groupSessionsByDate(folderPartition.second) }

    // [T-android-folder-accordion-anchor] Assembly order (Pinned → groups →
    // date buckets) hoisted OUT of the LazyColumn body so the scroll-anchor
    // effect and the mini-bar can reconstruct each folder header's flat item
    // index. MUST stay in lockstep with the item builder below — same data,
    // same order, one item per header/row.
    val pinnedFirst = groupedSessions.firstOrNull()?.first == DatePeriod.PINNED
    val leadingDateGroups = if (pinnedFirst) groupedSessions.take(1) else emptyList()
    val trailingDateGroups = if (pinnedFirst) groupedSessions.drop(1) else groupedSessions
    val folderHeaderIndices = remember(leadingDateGroups, folderBlocks) {
        buildMap {
            var idx = 0
            leadingDateGroups.forEach { (_, rows) -> idx += 1 + rows.size }
            if (folderBlocks.isNotEmpty()) {
                idx += 1 // the "分组" section header item
                folderBlocks.forEach { b ->
                    put(b.folder.id, idx)
                    // [T-folder-pages] + the "Show N more" row while members are hidden.
                    idx += 1 + b.ids.size + (if (b.hiddenCount > 0) 1 else 0)
                }
            }
        }
    }

    // [T-android-newchat-list-autoscroll] Hoisted scroll state so the VM's
    // new-session signal can drive it. The list is ORDER BY updated_at DESC,
    // so a freshly-used session lands at index 0 (top of the TODAY bucket).
    // But the LazyColumn retains its scroll offset across navigation (open
    // chat → back), so if the user had scrolled down, the new session sits
    // above the viewport and they have to scroll up to find it (Jackson 41429).
    //
    // The new-session DETECTION lives in the VM (retained across navigation)
    // because the list composable is disposed during the chat-detail push — a
    // composable-scoped tracker would reset its baseline on pop-back and miss
    // the new session that appeared while we were in the chat. Here we just
    // collect the one-shot event and scroll, skipping it during search (which
    // reorders the list) and selection mode (so it can't fight #765 multi-select).
    val listState = rememberLazyListState()

    // [T-android-chips-active-group] The chips used to light "All" forever,
    // because nothing tied them to the list's position. Derive the active group
    // from the topmost visible item: the last group header at or above it. Above
    // every header (the Pinned bucket, or a short list that has not scrolled yet)
    // nothing is claimed, so "All" is the honest state.
    //
    // Read through derivedStateOf so scrolling recomposes the chips only when the
    // ANSWER changes, not on every pixel of scroll.
    val selectedFolderId by remember(listState, folderHeaderIndices) {
        derivedStateOf {
            val top = listState.firstVisibleItemIndex
            folderHeaderIndices.entries
                .filter { it.value <= top }
                .maxByOrNull { it.value }
                ?.key
        }
    }

    LaunchedEffect(Unit) {
        viewModel.newTopSessionEvent.collect {
            if (!viewModel.isSearchActive.value && !viewModel.isSelecting.value) {
                listState.animateScrollToItem(0)
            }
        }
    }

    // [T-android-folder-accordion-anchor] Port of iOS toggleFolderCollapsed's
    // scroll correction. Opening folder B closes folder A (accordion); when A
    // sat ABOVE B with a long member list, A's rows vanish and B slides up —
    // often clean off the top edge, leaving the user staring at the wrong part
    // of the list. MINIMAL correction, not "scroll to top": after the
    // structural change lands (two frames — same reason iOS defers a runloop
    // turn: measuring now would read pre-collapse geometry), scroll B's header
    // back only if it actually LEFT the viewport. Expand-only — collapsing is
    // self-anchoring (the tapped header stays under the finger).
    var pendingExpandFolderId by remember { mutableStateOf<String?>(null) }
    val densityForAnchor = LocalDensity.current
    LaunchedEffect(pendingExpandFolderId) {
        val fid = pendingExpandFolderId ?: return@LaunchedEffect
        withFrameNanos {}
        withFrameNanos {}
        val key = "folder_$fid"
        val layout = listState.layoutInfo
        val item = layout.visibleItemsInfo.firstOrNull { it.key == key }
        // 8dp slack so a header sitting exactly on the boundary isn't judged
        // off-screen by a sub-pixel rounding difference.
        val slack = with(densityForAnchor) { 8.dp.toPx() }.toInt()
        val offscreen = item == null ||
            item.offset < layout.viewportStartOffset - slack ||
            item.offset + item.size > layout.viewportEndOffset + slack
        if (offscreen) {
            folderHeaderIndices[fid]?.let { listState.animateScrollToItem(it) }
        }
        pendingExpandFolderId = null
    }

    // [T-android-folder-minibar] Port of iOS folderMiniBar: when an EXPANDED
    // group's header scrolls off the TOP, float a capsule with the group's
    // icon + name (tap → jump back to the header) and a circled chevron (tap
    // → collapse). Derived straight from LazyListState — no visibility probes
    // needed: header offscreen-above ⇔ the first visible item's index is past
    // the header's reconstructed index. Suppressed in select mode (iOS guard).
    val miniBarBlock by remember(folderBlocks, folderHeaderIndices, isSelecting) {
        derivedStateOf {
            if (isSelecting) return@derivedStateOf null
            val infos = listState.layoutInfo.visibleItemsInfo
            val first = infos.firstOrNull()?.index ?: return@derivedStateOf null
            // [T-search-folder-minibar] The block the reader is INSIDE: its
            // header is above the viewport and its last row (or its "Show N
            // more" row) is not. Search results open every folder, so "the
            // first open folder" named and folded the wrong one; and past the
            // block's end (the date buckets) there is no folder to name.
            val block = folderBlocks.firstOrNull { b ->
                if (b.isCollapsed || b.ids.isEmpty()) return@firstOrNull false
                val headerIdx = folderHeaderIndices[b.folder.id] ?: return@firstOrNull false
                val lastIdx = headerIdx + b.ids.size + (if (b.hiddenCount > 0) 1 else 0)
                first in (headerIdx + 1)..lastIdx
            } ?: return@derivedStateOf null
            if (infos.any { it.key == "folder_${block.folder.id}" }) null else block
        }
    }

    // [T-android-scheduled-tasks-full] Live count of scheduled tasks for the
    // toolbar clock-icon badge. Observes the SharedPreferences-backed store so
    // the badge updates when tasks are added / removed without a manual refresh.
    // [T-android-scheduled-badge-enabled-only] Count only enabled tasks so the
    // badge reflects what's actually active — disabled tasks don't contribute,
    // and with none enabled the count is 0 (badge hidden by the >0 gate below).
    val scheduledTaskCount by remember {
        com.openminis.app.scheduled.ScheduledTaskStore(context).observe()
            .map { list -> list.count { it.enabled } }
    }.collectAsState(initial = 0)
    // [T-android-sched-badge-toggle] The user can hide the count from the
    // Scheduled Tasks screen's menu; the icon and its tap stay.
    val showScheduledBadge by remember {
        com.openminis.app.scheduled.ScheduledTaskStore(context).observeShowHomeBadge()
    }.collectAsState(initial = true)
    val scheduledBadgeCount = com.openminis.app.scheduled.ScheduledTaskStore
        .homeBadgeCount(scheduledTaskCount, showScheduledBadge)

    Scaffold(
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .statusBarsPadding(),
            ) {
                if (isSelecting) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // [T-mainflow-p13] Close glyph instead of a "Cancel"
                        // word: in selection mode the exact same word sat in the
                        // search bar one state earlier, and a leading word
                        // button makes the bar look like a dialog. A 40dp icon
                        // also keeps the leading slot the same width as the
                        // two 40dp actions on the title bar, so the count stays
                        // optically centred between them.
                        IconButton(
                            onClick = { viewModel.clearSelection() },
                            modifier = Modifier.size(40.dp),
                        ) {
                            Icon(
                                AppIcons.Close,
                                contentDescription = stringResource(R.string.cancel),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Text(
                            text = stringResource(R.string.sessionlist_n_selected, selectedIds.size),
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        val allSelected = allShownSelected(
                            selectedIds,
                            persistedSessions.mapTo(HashSet()) { it.id },
                        )
                        MinisTextButton(onClick = { viewModel.toggleSelectAll() }) {
                            Text(
                                stringResource(
                                    if (allSelected) R.string.sessionlist_deselect_all
                                    else R.string.sessionlist_select_all,
                                ),
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                } else if (isSearchActive) {
                    // [T-mainflow-p12] Search is a mode, not a strip. While it
                    // is on the field itself takes the 56dp title row, and the
                    // title, the network strip and the folder chips all step
                    // aside. The old layout stacked the field under an
                    // unrelated title bar and kept pills plus chips visible,
                    // so the user read three headers before reaching a result.
                    SessionSearchField(
                        query = searchQuery,
                        onQueryChange = { viewModel.searchQuery.value = it },
                        onDismiss = {
                            viewModel.searchQuery.value = ""
                            viewModel.isSearchActive.value = false
                        },
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 10.dp, top = 10.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // [chats-v2-header] Display title, left aligned. The old
                        // centred 16sp "Chats" between an 80dp gear slot and two
                        // actions read as a system navigation bar; the v2 language
                        // gives the list an editorial masthead so the screen has
                        // one clear reading start on the left.
                        Column(modifier = Modifier.weight(1f)) {
                            // [chats-v2-header] Title only. The "Minis ·
                            // On-device" eyebrow above it was removed: the
                            // masthead reads cleaner with one line, and the
                            // product name already sits in the app chrome.
                            Text(
                                text = stringResource(R.string.sessionlist_title),
                                fontSize = 31.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-1.1).sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                            )
                        }
                        IconButton(
                            onClick = onSettingsClick,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Icon(
                                AppIcons.Tune,
                                contentDescription = stringResource(R.string.sessionlist_settings),
                                modifier = Modifier.size(21.dp),
                            )
                        }
                        val updateBadge by com.openminis.app.data.UpdateStateStore.hasUpdateBadge.collectAsState()
                        val updateChannel by com.openminis.app.data.UpdateStateStore.channel.collectAsState()
                        val hasHomeBadge = com.openminis.app.data.UpdatePolicy
                            .hasHomeBadge(updateBadge, updateChannel)
                        IconButton(
                            onClick = { viewModel.isSearchActive.value = true },
                            modifier = Modifier.size(40.dp),
                        ) {
                            Icon(
                                AppIcons.Search,
                                contentDescription = stringResource(R.string.sessionlist_search_action),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { showOverflowMenu = true },
                                modifier = Modifier.size(40.dp),
                            ) {
                                Icon(
                                    AppIcons.MoreHoriz,
                                    contentDescription = stringResource(R.string.sessionlist_settings),
                                    modifier = Modifier.size(20.dp),
                                )
                                if (hasHomeBadge || scheduledBadgeCount != null) {
                                    Badge(modifier = Modifier.align(Alignment.TopEnd))
                                }
                            }
                            MinisMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false },
                                offset = DpOffset(0.dp, 0.dp),
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.sessionlist_settings)) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onSettingsClick()
                                    },
                                    leadingIcon = {
                                        Icon(AppIcons.Tune, contentDescription = null)
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.sessionlist_scheduled_tasks)) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onScheduledTasksClick()
                                    },
                                    leadingIcon = {
                                        Icon(AppIcons.Schedule, contentDescription = null)
                                    },
                                )
                                if (sessions.isNotEmpty()) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.sessionlist_select_action)) },
                                        onClick = {
                                            showOverflowMenu = false
                                            viewModel.isSelecting.value = true
                                        },
                                        leadingIcon = {
                                            Icon(AppIcons.CheckBox, contentDescription = null)
                                        },
                                    )
                                }
                                MinisMenuDivider()
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.sessionlist_shell_terminal)) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onTerminalClick()
                                    },
                                    leadingIcon = {
                                        Icon(AppIcons.Terminal, contentDescription = null)
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.sessionlist_rootfs_management)) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onRootfsClick()
                                    },
                                    leadingIcon = {
                                        Icon(AppIcons.Storage, contentDescription = null)
                                    },
                                )
                                MinisMenuDivider()
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.sessionlist_open_browser)) },
                                    onClick = {
                                        showOverflowMenu = false
                                        browserTabPool.ensureTabForUI()
                                        showBrowserSheet = true
                                    },
                                    leadingIcon = {
                                        Icon(AppIcons.Language, contentDescription = null)
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.sessionlist_browser_settings)) },
                                    onClick = {
                                        showOverflowMenu = false
                                        showBrowserSettings = true
                                    },
                                    leadingIcon = {
                                        Icon(AppIcons.Tune, contentDescription = null)
                                    },
                                )
                            }
                        }
                    }
                    // [T-mainflow-p1] The network pills used to live under the
                    // big 26sp title; the bar is a single 56dp line now, so they
                    // got their own strip below it.
                    //
                    // That strip is gone. It sat directly under the masthead and
                    // above the search capsule, which meant the first three
                    // things on the screen were "会话", a node name and a dot —
                    // one line of product chrome the list never needed, since
                    // the same state is one tap away in Settings > Network.
                    // onNetworkPageClick stays in the signature so callers do
                    // not change; nothing in this screen reads it now.
                    // [T-mainflow-p1] Always-visible 38dp search capsule, as in
                    // the design. Tapping it opens the same search mode the
                    // toolbar icon does; it hides once the inline field is up.
                    if (!isSearchActive) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 10.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(38.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                                    .clickable { viewModel.isSearchActive.value = true }
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    AppIcons.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.sessionlist_search_action),
                                    fontSize = 13.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }

                // [T-mainflow-p12] The field now lives in the title row above,
                // so the separate fade-in strip below the header is gone.

                // [T-android-chip-new-group] The row is the sidebar's group
                // navigator, so it also has to exist before the FIRST group
                // does — gating it on folderBlocks.isNotEmpty() hid the only
                // way to create one from the list.
                if (!isSelecting && !isSearchActive &&
                    (folderBlocks.isNotEmpty() || sessions.isNotEmpty())
                ) {
                    SessionFolderChips(
                        folders = folderBlocks.map { it.folder.id to it.folder.name },
                        selectedId = selectedFolderId,
                        onJump = { folderId ->
                            val target = if (folderId == null) 0
                            else folderHeaderIndices[folderId] ?: 0
                            scope.launch { listState.animateScrollToItem(target) }
                        },
                        onCreateGroup = { showCreateFolder = true },
                    )
                }
            }
        },
        // No default FAB — we draw dual FABs manually at bottom
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            // [T-glass-selectbar] The list is the layer the floating bar
            // refracts. Recorded only while the bar is up — the backdrop
            // re-draws the whole list into a layer every frame, so keeping it
            // alive during ordinary browsing would bill a graphics layer for a
            // glass surface nobody is looking at.
            //
            // The paper has to go into the layer with the content: recording
            // only the Column leaves the Scaffold's background outside the
            // layer, and the glass would sample transparent black at the edges
            // instead of paper.
            val pageColor = MaterialTheme.colorScheme.background
            val barBackdrop =
                if (isSelecting) {
                    rememberLayerBackdrop {
                        drawRect(pageColor)
                        drawContent()
                    }
                } else {
                    null
                }
            // Main content — render an empty frame until the first DB
            // emission lands. Otherwise `sessions.isEmpty()` reads true for
            // the brief window before Room delivers real data and the
            // onboarding flashes on top of existing user history. Mirrors
            // iOS `didInitialLoad` on ContentView. The transition is usually
            // sub-200ms, so no spinner.
            if (isInitialLoadComplete) Column(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (barBackdrop != null) Modifier.layerBackdrop(barBackdrop)
                        else Modifier,
                    ),
            ) {
                // [T-search-folder-expand] A folder whose name matched is a result
                // even with no member: the list shows it rather than "no results".
                if (sessions.isEmpty() && !(searchResultsActive && folderBlocks.isNotEmpty())) {
                    if (isSearchActive && searchQuery.isNotBlank()) {
                        // [T-mainflow-p12-empty] An empty result used to be one
                        // centred grey line, which read as a rendering glitch
                        // rather than an answer: no icon, no context, and no way
                        // back except finding the "cancel" in the bar above.
                        // Now a small block states the outcome, repeats the
                        // query, and offers the exit.
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 40.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    AppIcons.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = stringResource(R.string.search_empty_title),
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.search_no_results, searchQuery),
                                fontSize = 13.5.sp,
                                lineHeight = 19.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(18.dp))
                            Text(
                                text = stringResource(R.string.search_empty_clear),
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(9.dp))
                                    .clickable {
                                        viewModel.searchQuery.value = ""
                                        viewModel.isSearchActive.value = false
                                    }
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                            )
                        }
                    } else if (configLoaded) {
                        // Show the 3-step onboarding whenever there are no sessions —
                        // Step 3 (Start a Conversation) is the call-to-action after the
                        // user finishes Steps 1 and 2, so we must keep the landing
                        // visible even when hasProviders && hasGroups. Mirrors iOS
                        // ContentView.emptyState.
                        // [T-android-startup-config-stall] Gated on configLoaded so
                        // hasProviders/hasGroups reflect the real persisted config —
                        // otherwise a returning user with providers but no sessions
                        // would briefly see the "add a provider" step before the
                        // async config load emits. The list branch (sessions present)
                        // is intentionally NOT gated, so users with history still see
                        // it immediately without waiting on the config decode.
                        OnboardingLanding(
                            hasProviders = hasProviders,
                            hasGroups = hasGroups,
                            onAddProvider = onAddProviderClick,
                            onSelectModels = onSelectModelsClick,
                            onRestoreBackup = onRestoreBackupClick,
                            onStartConversation = {
                                scope.launch {
                                    val sessionId = viewModel.createNewSession()
                                    if (sessionId != null) onNewChatGuarded(sessionId)
                                }
                            },
                        )
                    }
                } else {
                    LazyColumn(
                        // [T-android-newchat-list-autoscroll] Hoisted state so
                        // the new-session autoscroll effect above can drive it.
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        // Leave space for bottom FAB row
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 96.dp),
                    ) {
                        // T25: search-active path used to flatten the list and skip
                        // section headers entirely. Now reuses the same grouped
                        // rendering — `displayedSessions` is already filtered by
                        // the VM when active && query.isNotBlank, so the same
                        // groupSessionsByDate(sessions) computation produces
                        // header buckets over the filtered set.
                        // [T-android-session-grouping] Assembly: Pinned →
                        // groups → date buckets — pinnedFirst / leading /
                        // trailing are hoisted above the LazyColumn so the
                        // accordion anchor + mini-bar share them; keep the
                        // builder and folderHeaderIndices in lockstep.

                        // [T-android-session-grouping] Membership is "points at a
                        // group that exists", matching partitionByFolder. Hoisted
                        // out of the row so it is not rebuilt per item.
                        val existingFolderIds = folders.mapTo(HashSet()) { it.id }

                        fun androidx.compose.foundation.lazy.LazyListScope.renderSessionRows(
                            rows: List<ChatSessionEntity>,
                            // [T-android-folder-card-ios-parity] Folder members
                            // render as MIDDLE/BOTTOM segments of the group's
                            // welded container (iOS FolderMemberRowBackground);
                            // ungrouped rows stay full-bleed.
                            inFolder: Boolean = false,
                            // [T-folder-pages] False while a "Show N more" row
                            // follows: that row is the container's bottom then.
                            closesFolder: Boolean = true,
                        ) {
                            items(rows, key = { it.id }) { session ->
                                val activeQuery =
                                    if (isSearchActive && searchQuery.isNotBlank()) searchQuery else ""
                                val rowModifier = if (inFolder) {
                                    val isLast = closesFolder && session.id == rows.last().id
                                    Modifier
                                        .padding(
                                            start = LIST_GUTTER, end = LIST_GUTTER,
                                            bottom = if (isLast) 4.dp else 0.dp,
                                        )
                                        .folderSurface(
                                            segment = if (isLast) FolderSegment.BOTTOM
                                            else FolderSegment.MIDDLE,
                                            fill = folderFillColor(),
                                            edge = folderEdgeColor(),
                                        )
                                        // AFTER folderSurface so the drawn
                                        // fill/border stay outside the clip;
                                        // inside it, the row's press ripple is
                                        // shaped to the segment — square for
                                        // middles, bottom-rounded on the last
                                        // row so the highlight can't poke out
                                        // of the container's corners.
                                        .clip(
                                            if (isLast) {
                                                RoundedCornerShape(
                                                    bottomStart = 16.dp, bottomEnd = 16.dp,
                                                )
                                            } else {
                                                RoundedCornerShape(0.dp)
                                            },
                                        )
                                } else {
                                    Modifier
                                }
                                // animateItem gives the accordion its motion:
                                // member rows fade+slide over 250ms instead of
                                // popping — the iOS easeInOut(0.25) equivalent
                                // (monotonic tween on purpose; a spring's
                                // oscillation read as jitter on iOS).
                                Box(
                                    modifier = Modifier
                                        .animateItem(
                                            fadeInSpec = tween(250),
                                            fadeOutSpec = tween(250),
                                            placementSpec = tween(250),
                                        )
                                        .then(rowModifier),
                                ) {
                                SessionItemContent(
                                    session = session,
                                    isSelecting = isSelecting,
                                    selectedIds = selectedIds,
                                    onSessionClick = onSessionClickGuarded,
                                    onToggleSelect = { viewModel.toggleSelect(it) },
                                    onEnterSelect = { viewModel.enterSelection(it) },
                                    onPinToggle = { viewModel.togglePin(it) },
                                    onEditRequest = { editSession = it },
                                    onExportRequest = { s, fmt ->
                                        exportSession(context, s, chatRepository, scope, fmt)
                                    },
                                    onRegenerateTitle = { viewModel.regenerateTitle(it) },
                                    onDuplicate = { viewModel.duplicateSession(it) },
                                    onDeleteRequest = { id ->
                                        deleteTargetId = id
                                        showDeleteDialog = true
                                    },
                                    onMoveToGroup = { viewModel.requestGroupPicker(it) },
                                    isFiled = session.folderId != null &&
                                        session.folderId in existingFolderIds,
                                    isRegenerating = session.id in regeneratingIds,
                                    searchQuery = activeQuery,
                                    searchSnippet = searchSnippets[session.id],
                                    // Transparent so the folder container's
                                    // surface shows through member rows.
                                    //
                                    // [T-android-tablet-split] In two-pane mode
                                    // the row backing the detail pane is tinted,
                                    // giving the list the selected-row look iOS
                                    // gets free from `List(selection:)`.
                                    // primary@12% is the same treatment the
                                    // mention picker uses for its highlighted
                                    // row, so selection reads consistently.
                                    // Ordering matters: the folder-member case
                                    // stays transparent unless it is ALSO the
                                    // selected row, or a selected row inside a
                                    // group would show no highlight at all.
                                    rowBackground = when {
                                        // [chats-v2-selection] The selected row in
                                        // split view was an accent tint (primary@12%),
                                        // which put a cool green cast on warm paper.
                                        // A warm hairline-grey band keeps the row
                                        // readable as "selected" without leaving the
                                        // palette.
                                        session.id == selectedSessionId ->
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                        inFolder -> Color.Transparent
                                        else -> null
                                    },
                                    isFolderMember = inFolder,
                                )
                                // [chats-v2-hairline] Flat list, one hairline
                                // between rows, inset to the text column (60dp:
                                // 20 gutter + 28 glyph + 12 gap) so the rule
                                // starts where the titles start instead of
                                // floating under the glyph. Skipped on the last
                                // row of a run — a trailing rule would double up
                                // with the section header below it.
                                if (session.id != rows.last().id) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .fillMaxWidth()
                                            .padding(start = 60.dp)
                                            .height(0.5.dp)
                                            .background(
                                                MaterialTheme.colorScheme.outlineVariant
                                                    .copy(alpha = 0.55f),
                                            ),
                                    )
                                }
                                }
                            }
                        }

                        leadingDateGroups.forEach { (period, periodSessions) ->
                            item(key = "header_${period.name}") {
                                SectionHeader(title = stringResource(R.string.sessionlist_section_pinned))
                            }
                            renderSessionRows(periodSessions)
                        }

                        if (folderBlocks.isNotEmpty()) {
                            item(key = "header_groups") {
                                SectionHeader(title = stringResource(R.string.group_section_header))
                            }
                            folderBlocks.forEach { block ->
                                item(key = "folder_${block.folder.id}") {
                                    Box(Modifier.animateItem(placementSpec = tween(250))) {
                                    FolderCard(
                                        block = block,
                                        searchQuery = if (searchResultsActive) searchQuery else null,
                                        onToggle = {
                                            // [T-search-folder-collapse] In a result set the tap
                                            // folds this folder for this search only: the saved
                                            // open folder is left alone (nothing is persisted)
                                            // and there is no accordion, so other results stay open.
                                            if (searchResultsActive) {
                                                viewModel.toggleSearchFolderCollapsed(block.folder.id)
                                                return@FolderCard
                                            }
                                            // Capture BEFORE the toggle — after it
                                            // the block still holds the old state.
                                            val willExpand = block.isCollapsed
                                            viewModel.toggleFolderCollapsed(block.folder.id)
                                            if (willExpand) {
                                                pendingExpandFolderId = block.folder.id
                                            }
                                        },
                                        onTogglePin = { viewModel.toggleFolderPin(block.folder.id) },
                                        onRename = { folderToRename = block.folder },
                                        onDissolve = { folderToDissolve = block.folder },
                                        onNewChatInGroup = {
                                            // iOS newChatInFolder: auto-expand
                                            // first so the new session doesn't
                                            // vanish into a collapsed group.
                                            // [T-search-folder-collapse] In a result set only
                                            // reopen a folder the user folded there.
                                            if (searchResultsActive) {
                                                viewModel.reopenSearchFolder(block.folder.id)
                                            } else if (block.isCollapsed) {
                                                viewModel.toggleFolderCollapsed(block.folder.id)
                                            }
                                            val sessionId = viewModel.createNewSession(
                                                folderId = block.folder.id,
                                            )
                                            if (sessionId != null) onNewChatGuarded(sessionId)
                                        },
                                        onDeleteWithSessions = {
                                            folderToDelete = block.folder to block.totalCount
                                        },
                                    )
                                    }
                                }
                                // Collapsed groups contribute no rows; the card
                                // still reports the real member count.
                                renderSessionRows(
                                    block.ids.mapNotNull { id -> sessions.firstOrNull { it.id == id } },
                                    inFolder = true,
                                    closesFolder = block.hiddenCount == 0,
                                )
                                // [T-folder-pages] The rest, a page per tap.
                                if (block.hiddenCount > 0) {
                                    item(key = "folder_more_${block.folder.id}") {
                                        Box(Modifier.animateItem(placementSpec = tween(250))) {
                                            FolderShowMoreRow(
                                                hidden = block.hiddenCount,
                                                onClick = {
                                                    if (searchResultsActive) {
                                                        viewModel.showMoreInSearchFolder(block.folder.id, block.pagesShown)
                                                    } else {
                                                        viewModel.showMoreInFolder(block.folder.id, block.pagesShown)
                                                    }
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        trailingDateGroups.forEach { (period, periodSessions) ->
                            item(key = "header_${period.name}") {
                                SectionHeader(title = stringResource(when (period) {
                                    DatePeriod.PINNED -> R.string.sessionlist_section_pinned
                                    DatePeriod.TODAY -> R.string.sessionlist_section_today
                                    DatePeriod.YESTERDAY -> R.string.sessionlist_section_yesterday
                                    DatePeriod.THIS_WEEK -> R.string.sessionlist_section_this_week
                                    DatePeriod.THIS_MONTH -> R.string.sessionlist_section_this_month
                                    DatePeriod.EARLIER -> R.string.sessionlist_section_earlier
                                }))
                            }
                            renderSessionRows(periodSessions)
                        }
                    }
                }
            }

            // [T-android-folder-minibar] Floating quick-nav capsule (iOS
            // folderMiniBar): appears when the expanded group's header scrolls
            // off the top. Two interaction zones — icon+name jumps back to the
            // header, the circled chevron collapses the group. Split on
            // purpose: whole-bar-collapses made "where am I" and "close this"
            // the same target.
            run {
                var lastBar by remember { mutableStateOf<FolderGroupBlock?>(null) }
                miniBarBlock?.let { lastBar = it }
                val bar = lastBar
                AnimatedVisibility(
                    visible = miniBarBlock != null,
                    enter = slideInVertically(tween(200)) { -it } + fadeIn(tween(200)),
                    exit = slideOutVertically(tween(200)) { -it } + fadeOut(tween(200)),
                    modifier = Modifier.align(Alignment.TopCenter),
                ) {
                    if (bar != null) {
                        val headerIdx = folderHeaderIndices[bar.folder.id]
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .padding(top = 8.dp, start = 24.dp, end = 24.dp)
                                .widthIn(max = 320.dp)
                                .height(48.dp)
                                .shadow(8.dp, RoundedCornerShape(24.dp))
                                .clip(RoundedCornerShape(24.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .border(
                                    0.5.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                    RoundedCornerShape(24.dp),
                                )
                                .padding(start = 10.dp, end = 8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable(enabled = headerIdx != null) {
                                        scope.launch {
                                            headerIdx?.let { listState.animateScrollToItem(it) }
                                        }
                                    },
                            ) {
                                // The mini-bar stands in for the header, so it
                                // shows the comet like a closed group.
                                FolderMemberTile(
                                    members = bar.tileMembers,
                                    size = 30.dp,
                                    loadingColor = if (bar.anyActive) groupLoadingColor(bar.activeCategory) else null,
                                )
                                // Folder names are user data — verbatim.
                                Text(
                                    bar.folder.name,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(
                                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                                    )
                                    .clickable {
                                        // [T-search-folder-collapse] In a result set the
                                        // fold is for this search only.
                                        if (searchResultsActive) viewModel.toggleSearchFolderCollapsed(bar.folder.id)
                                        else viewModel.toggleFolderCollapsed(bar.folder.id)
                                    },
                            ) {
                                Icon(
                                    AppIcons.KeyboardArrowUp,
                                    contentDescription = stringResource(R.string.group_collapse),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Bottom area: dual FABs or selection toolbar (matching iOS fabRow / selectionToolbar)
            if (isSelecting) {
                // Selection toolbar at bottom (matching iOS: Export + Delete)
                SelectionToolbar(
                    selectedCount = selectedIds.size,
                    onExport = { format ->
                        // Displayed order, persisted rows only: the synthetic
                        // draft row was never written, so it has nothing to export.
                        val targets = persistedSessions.filter { it.id in selectedIds }
                        if (targets.isNotEmpty() && multiExportProgress == null) {
                            multiExportProgress = 0 to 0
                            scope.launch {
                                try {
                                    val result = com.openminis.app.share.SessionExporter.exportToZip(
                                        context, targets, chatRepository, format,
                                    ) { done, total ->
                                        scope.launch { multiExportProgress = done to total }
                                    }
                                    // iOS shows the summary only for several sessions.
                                    if (result.sessionCount > 1) multiExportResult = result
                                    else shareSessionExport(context, result)
                                } catch (e: kotlinx.coroutines.CancellationException) {
                                    throw e
                                } catch (t: Throwable) {
                                    android.widget.Toast.makeText(
                                        context,
                                        context.getString(R.string.export_progress_failed),
                                        android.widget.Toast.LENGTH_LONG,
                                    ).show()
                                } finally {
                                    multiExportProgress = null
                                }
                            }
                        }
                    },
                    onMove = { viewModel.requestGroupPickerForSelection() },
                    onPin = {
                        viewModel.pinSessions(selectedIds)
                        viewModel.clearSelection()
                    },
                    onDelete = { showBulkDeleteDialog = true },
                    modifier = Modifier.align(Alignment.BottomCenter),
                    // [T-glass-selectbar] Same layer the list was recorded
                    // into; null while `isSelecting` is false, which is also
                    // when this bar is not composed.
                    backdrop = barBackdrop,
                )
            } else if (hasProviders && (sessions.isNotEmpty() || isSearchActive)) {
                NewChatFab(
                    onNewChat = {
                        scope.launch {
                            val sessionId = viewModel.createNewSession()
                            if (sessionId != null) onNewChatGuarded(sessionId)
                        }
                    },
                    onNewChatWithGroup = { groupId ->
                        scope.launch {
                            val sessionId = viewModel.createNewSession(groupId = groupId)
                            if (sessionId != null) onNewChatGuarded(sessionId)
                        }
                    },
                    modelGroups = providerConfig.modelGroups,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 16.dp),
                )
            }
        }
    }

    // Single delete confirmation
    if (showDeleteDialog && deleteTargetId != null) {
        MinisAlertDialog(
            onDismissRequest = {
                showDeleteDialog = false
                deleteTargetId = null
            },
            title = stringResource(R.string.sessionlist_delete_one_title),
            text = stringResource(R.string.sessionlist_delete_message),
            confirmText = stringResource(R.string.delete),
            isDestructive = true,
            onConfirm = {
                deleteTargetId?.let { viewModel.deleteSession(it) }
                showDeleteDialog = false
                deleteTargetId = null
            },
        )
    }

    // Bulk delete confirmation
    multiExportProgress?.let { (done, total) ->
        // [T-mainflow-dialog-parity] Was a raw Material AlertDialog: 24dp
        // title, bodyMedium copy and a 4dp-thick indeterminate bar, so the one
        // dialog the user watches while a batch export runs was the only card
        // in the app still on Material defaults. Same card as MinisAlertDialog
        // (22dp corners, soft shadow, 17sp title, 13.5sp/62% body), a 5dp
        // rounded progress track, and the percentage spelled out beside the
        // count so the wait has a readable end.
        Dialog(onDismissRequest = {}) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 14.dp,
            ) {
                Column(modifier = Modifier.padding(22.dp).fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.sessionlist_export),
                        fontSize = 17.sp,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.export_progress_running, done, total),
                            fontSize = 13.5.sp,
                            lineHeight = 19.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                            modifier = Modifier.weight(1f),
                        )
                        if (total > 0) {
                            Text(
                                text = "${(done * 100 / total).coerceIn(0, 100)}%",
                                fontSize = 12.5.sp,
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    if (total > 0) {
                        LinearProgressIndicator(
                            progress = { (done.toFloat() / total).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(2.5.dp)),
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(2.5.dp)),
                        )
                    }
                }
            }
        }
    }
    multiExportResult?.let { result ->
        SessionExportSummaryDialog(
            result = result,
            onShare = {
                multiExportResult = null
                shareSessionExport(context, result)
            },
            onDismiss = { multiExportResult = null },
        )
    }

    if (showBulkDeleteDialog) {
        MinisAlertDialog(
            onDismissRequest = { showBulkDeleteDialog = false },
            title = stringResource(R.string.sessionlist_delete_n_title, selectedIds.size),
            confirmText = stringResource(R.string.delete),
            isDestructive = true,
            onConfirm = {
                viewModel.deleteSelected()
                showBulkDeleteDialog = false
            },
        )
    }

    // ─── Session groups ────────────────────────────────────────────────────
    // [T-android-session-grouping]

    groupPickerRequest?.let { request ->
        // [T-android-group-ai-suggest] Suggestion state lives on the VM, not
        // in the sheet, so an in-flight request survives recomposition (and
        // the sheet's own remembered state being torn down).
        val suggesting by viewModel.groupSuggesting.collectAsState()
        val suggestFailed by viewModel.groupSuggestFailed.collectAsState()
        val suggestion by viewModel.groupSuggestion.collectAsState()
        // [T-android-group-picker-recent] Most recently active group first, in
        // the picker only; the list above keeps its own group order.
        val lastActivity by viewModel.folderLastActivity.collectAsState()
        val pickerFolders = remember(folders, lastActivity) { groupPickerOrder(folders, lastActivity) }
        GroupPickerSheet(
            folders = pickerFolders,
            memberCounts = folderMemberCounts,
            sessionCount = request.sessionIds.size,
            anyFiled = request.anyFiled,
            onChoose = { viewModel.applyGroupChoice(it) },
            onDismiss = { viewModel.dismissGroupPicker() },
            suggesting = suggesting,
            suggestFailed = suggestFailed,
            suggestion = suggestion,
            onSuggest = { viewModel.suggestGroup() },
        )
    }

    folderToRename?.let { folder ->
        // Both fields are SEEDED from the current group. The rename always
        // writes the description through, so an unseeded field would silently
        // wipe a description the user never touched.
        var name by remember(folder.id) { mutableStateOf(folder.name) }
        var desc by remember(folder.id) { mutableStateOf(folder.description.orEmpty()) }
        // A plain AlertDialog rather than MinisAlertDialog: this one needs two
        // text fields, and MinisAlertDialog is a title/text/buttons component.
        // Widening it for a single caller would push layout complexity into
        // every other dialog in the app.
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { folderToRename = null },
            title = { Text(stringResource(R.string.group_rename)) },
            text = {
                Column {
                    // SectionTextField is built for settings screens: it draws
                    // NO border and uses horizontal contentPadding = 0, because
                    // there its parent (SettingsCardBlock) supplies both the
                    // 16dp inset and the card surface that bounds it. A dialog
                    // has neither, so used bare the glyphs sat flush against
                    // the fill and the two fields read as one block. Wrap each
                    // one the way a settings card would, plus a hairline border
                    // so the input edge is visible on the dialog's own surface.
                    DialogTextFieldFrame {
                        SectionTextField(
                            value = name,
                            onValueChange = { name = it },
                            placeholder = stringResource(R.string.group_name_hint),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    DialogTextFieldFrame {
                        SectionTextField(
                            value = desc,
                            onValueChange = { desc = it.take(FolderEntity.DESC_MAX_CHARS) },
                            placeholder = stringResource(R.string.group_desc_hint),
                        )
                    }
                }
            },
            confirmButton = {
                MinisTextButton(onClick = {
                    viewModel.renameFolder(folder.id, name, desc)
                    folderToRename = null
                }) { Text(stringResource(R.string.common_save)) }
            },
            dismissButton = {
                MinisTextButton(onClick = { folderToRename = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showCreateFolder) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showCreateFolder = false },
            title = { Text(stringResource(R.string.sessionlist_new_group)) },
            text = {
                Column {
                    // Same frame the rename dialog uses: SectionTextField has
                    // no border of its own, and a bare one reads as an
                    // unlabelled band of text on the dialog surface.
                    DialogTextFieldFrame {
                        SectionTextField(
                            value = name,
                            onValueChange = { name = it },
                            placeholder = stringResource(R.string.group_new_name_hint),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    DialogTextFieldFrame {
                        SectionTextField(
                            value = desc,
                            onValueChange = { desc = it.take(FolderEntity.DESC_MAX_CHARS) },
                            placeholder = stringResource(R.string.group_desc_hint),
                        )
                    }
                }
            },
            confirmButton = {
                MinisTextButton(
                    onClick = {
                        viewModel.createEmptyFolder(name, desc)
                        showCreateFolder = false
                    },
                    enabled = name.isNotBlank(),
                ) { Text(stringResource(R.string.group_create)) }
            },
            dismissButton = {
                MinisTextButton(onClick = { showCreateFolder = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    folderToDissolve?.let { folder ->
        val count = folderMemberCounts[folder.id] ?: 0
        MinisAlertDialog(
            onDismissRequest = { folderToDissolve = null },
            title = stringResource(R.string.group_dissolve_confirm_title),
            // Spells out that nothing is deleted — dissolve is deliberately NOT
            // styled destructive, because it touches no user data.
            text = stringResource(R.string.group_dissolve_confirm_message, count),
            confirmText = stringResource(R.string.group_dissolve),
            onConfirm = {
                viewModel.dissolveFolder(folder.id)
                folderToDissolve = null
            },
        )
    }

    // iOS "Delete Group & N Sessions" confirmation — the one destructive
    // folder action, so isDestructive here where dissolve deliberately isn't.
    folderToDelete?.let { (folder, count) ->
        MinisAlertDialog(
            onDismissRequest = { folderToDelete = null },
            title = stringResource(R.string.group_delete_confirm_title),
            text = stringResource(R.string.group_delete_confirm_message, count),
            confirmText = stringResource(R.string.delete),
            isDestructive = true,
            onConfirm = {
                viewModel.deleteFolderWithSessions(folder.id)
                folderToDelete = null
            },
        )
    }

    // Edit Title & Category sheet (matching iOS SessionEditSheet)
    editSession?.let { session ->
        // Track the live DB-backed row for this session so a Regenerate-Title
        // run (which writes title/category to the DB) flows back into the sheet
        // without the user reopening it. displayedSessions observes the DB.
        val liveSession = sessions.firstOrNull { it.id == session.id } ?: session
        SessionEditSheet(
            session = session,
            liveSession = liveSession,
            isRegenerating = session.id in regeneratingIds,
            onRegenerate = { viewModel.regenerateTitle(session.id) },
            onDismiss = { editSession = null },
            onSave = { title, category ->
                viewModel.updateTitleAndCategory(session.id, title, category)
                editSession = null
            },
        )
    }

    // Browser sheet
    if (showBrowserSheet) {
        com.openminis.app.ui.browser.BrowserSheet(
            tabPool = browserTabPool,
            onDismiss = { showBrowserSheet = false },
        )
    }

    // Browser Settings sheet
    if (showBrowserSettings) {
        com.openminis.app.ui.browser.BrowserSettingsSheet(
            tabPool = browserTabPool,
            onDismiss = { showBrowserSettings = false },
        )
    }
}


// [T-mainflow-cleanup] The old dual-FAB row and its inline search field lived here.
// Nothing referenced it once NewChatFab took over the bottom bar, and after search moved
// into the title row its field was a second, duplicate input. Removed with PREF_FAB_SWAPPED.
// ─── Selection Toolbar (matching iOS selectionToolbar) ──────────────────────

@Composable
private fun SelectionToolbar(
    selectedCount: Int,
    /** [T-android-session-multi-export] JSON or plain text, picked from a menu as on iOS. */
    onExport: (com.openminis.app.share.SessionExporter.Format) -> Unit,
    /** [T-android-session-grouping] Bulk-file the selection into a group. */
    onMove: () -> Unit,
    /** [T-android-bulk-pin] Pin every selected row in one pass. */
    onPin: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    /**
     * [T-glass-selectbar] The list this bar floats over, or null when there is
     * nothing to refract — the bar is then the plain paper card.
     */
    backdrop: Backdrop? = null,
) {
    var showExportMenu by remember { mutableStateOf(false) }
    // [T-selectbar-even-cells] Four equal cells, one inset, no rule between
    // them.
    //
    // It used to be `Arrangement.SpaceEvenly` over four actions *plus* a 0.5dp
    // divider, so the divider ate a slot and the four icons landed at uneven
    // intervals (214 / 195 / 180dp apart at 390dp wide) — nothing in the bar
    // shared a gutter with anything else. The divider was also the only
    // asymmetry in a row of four equally-sized actions: it pushed 删除 away
    // from the group it belongs to and made the right end read as a different
    // control. The red tint already says "destructive" on its own.
    //
    // iOS is `HStack(spacing: 0)` with `.frame(maxWidth: .infinity)` per cell —
    // equal columns, no rule — which is what this now is.
    Box(
        modifier = modifier
            .fillMaxWidth()
            // The gesture inset belongs outside the card: padding it inside
            // the Surface stretched the white card down into the home
            // indicator instead of lifting the card off it.
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
    ) {
        // [T-glass-selectbar] One layout, two materials.
        //
        // The geometry is unchanged — four weighted cells, one 56dp row, a
        // 20dp card inset 16/16/12 with the gesture bar outside it. Only the
        // fill moves: on API 33+ the bar is drawn as Liquid Glass (the list
        // behind it is captured into a backdrop, then blurred, refracted and
        // tinted), and below 33 it stays the paper card.
        //
        // Conditional, not progressive: `lens` is a RuntimeShader and returns
        // without drawing under 33, which would leave a sharp, unblurred copy
        // of the rows showing through the bar — worse than not trying.
        val cardShape = RoundedCornerShape(20.dp)
        val cardFill = MaterialTheme.colorScheme.surfaceContainerLow
        val glass = backdrop?.takeIf { Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU }

        val cells: @Composable RowScope.() -> Unit = {
            // Export (menu of JSON / Plain Text)
            Box(modifier = Modifier.weight(1f)) {
                SelectionAction(
                    icon = AppIcons.Share,
                    label = stringResource(R.string.sessionlist_export),
                    enabled = selectedCount > 0,
                    onClick = { showExportMenu = true },
                    // The menu needs a Box anchor, so this cell can't take
                    // the weight itself; it fills the weighted Box instead
                    // and keeps the same touch area as its three siblings.
                    modifier = Modifier.fillMaxWidth(),
                )
                DropdownMenu(expanded = showExportMenu, onDismissRequest = { showExportMenu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.sessionlist_export_json)) },
                        onClick = {
                            showExportMenu = false
                            onExport(com.openminis.app.share.SessionExporter.Format.JSON)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.sessionlist_export_plain)) },
                        onClick = {
                            showExportMenu = false
                            onExport(com.openminis.app.share.SessionExporter.Format.PLAIN_TEXT)
                        },
                    )
                }
            }

            SelectionAction(
                icon = AppIcons.DriveFileMove,
                label = stringResource(R.string.group_move_action),
                enabled = selectedCount > 0,
                onClick = onMove,
                modifier = Modifier.weight(1f),
            )

            SelectionAction(
                icon = AppIcons.PushPin,
                label = stringResource(R.string.sessionlist_pin),
                enabled = selectedCount > 0,
                onClick = onPin,
                modifier = Modifier.weight(1f),
            )

            SelectionAction(
                icon = AppIcons.Delete,
                label = stringResource(R.string.delete),
                enabled = selectedCount > 0,
                onClick = onDelete,
                modifier = Modifier.weight(1f),
                tint = if (selectedCount > 0) MaterialTheme.colorScheme.error else Color.Gray,
            )
        }

        if (glass != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    // Blur is what makes this read as glass rather than a
                    // punched hole; the lens bends the rows near the rim, the
                    // highlight is the lit lip that separates the bar from the
                    // paper, and the white surface keeps 20dp icons legible on
                    // top of whatever scrolls under them.
                    .drawBackdrop(
                        backdrop = glass,
                        shape = { cardShape },
                        effects = {
                            vibrancy()
                            blur(9.dp.toPx())
                            lens(12.dp.toPx(), 26.dp.toPx())
                        },
                        highlight = { Highlight(width = 0.75.dp, alpha = 0.7f) },
                        shadow = {
                            Shadow(
                                radius = 10.dp,
                                offset = DpOffset(0.dp, 3.dp),
                                color = Color.Black.copy(alpha = 0.10f),
                            )
                        },
                        onDrawSurface = { drawRect(cardFill.copy(alpha = 0.55f)) },
                    ),
                verticalAlignment = Alignment.CenterVertically,
                content = cells,
            )
        } else {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = cardShape,
                // [chats-v2-selectbar] A floating card on paper, not a tonal surface:
                // the bar reads as the same card language as the rows behind it, and
                // 20dp matches the menu/sheet corner instead of the old 22.
                color = cardFill,
                shadowElevation = 10.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    content = cells,
                )
            }
        }
    }
}

@Composable
private fun SelectionAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface,
) {
    // [T-selectbar-icon-only] Icon, no caption.
    //
    // The four 10.5sp labels sat 4dp under their icons and made the bar read as
    // a row of buttons with fine print: the captions were the smallest text on
    // the screen, they crowded the card's bottom edge, and 导出/移动/置顶 are
    // short enough that the icons already say them. The cell — not the icon —
    // stays the hit target, so each action is still tappable across its full
    // quarter, and the label moves to contentDescription, where TalkBack still
    // reads it.
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (enabled) tint else tint.copy(alpha = 0.4f),
            modifier = Modifier.size(20.dp),
        )
    }
}

// ─── Section Header (matching iOS .subheadline.weight(.semibold)) ───────────

@Composable
private fun SectionHeader(title: String) {
    // T172: title may now be a localized string, so compare against the
    // localized "Pinned" rather than the hardcoded enum label.
    val isPinned = title == stringResource(R.string.sessionlist_section_pinned)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 14.dp, bottom = 6.dp),
    ) {
        if (isPinned) {
            Icon(
                imageVector = AppIcons.PushPin,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier
                    .size(12.dp)
                    .padding(end = 0.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
        }
        Text(
            text = title,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.03.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
        )
    }
}

// ─── Session Item (context menu replaces swipe-to-delete, matching iOS) ─────

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SessionItemContent(
    session: ChatSessionEntity,
    isSelecting: Boolean,
    selectedIds: Set<String>,
    onSessionClick: (String) -> Unit,
    onToggleSelect: (String) -> Unit,
    // [T-android-sessionlist-longpress-select] Context-menu Select: enters
    // selection mode with this row selected (distinct from onToggleSelect,
    // which only flips set membership while ALREADY selecting).
    onEnterSelect: (String) -> Unit,
    onPinToggle: (String) -> Unit,
    onEditRequest: (ChatSessionEntity) -> Unit,
    onExportRequest: (ChatSessionEntity, String) -> Unit,
    onRegenerateTitle: (String) -> Unit,
    onDuplicate: (String) -> Unit,
    onDeleteRequest: (String) -> Unit,
    /** [T-android-session-grouping] Opens the group picker for this session. */
    onMoveToGroup: (String) -> Unit,
    /**
     * [T-android-session-grouping] True only when this session belongs to a group
     * that ACTUALLY EXISTS locally — not merely `folderId != null`.
     *
     * A dangling folder_id renders as ungrouped (see partitionByFolder), so
     * deciding the wording from the raw id alone made the row and its menu
     * disagree: the session sat in the date buckets while its menu offered
     * "更换分组". The caller resolves membership the same way the list does.
     */
    isFiled: Boolean,
    isRegenerating: Boolean = false,
    searchQuery: String = "",
    searchSnippet: String? = null,
    /**
     * [T-android-folder-card-ios-parity] Overrides the row's own surface
     * background. Folder members pass Transparent so the group container's
     * welded fill shows through; null keeps the default surface.
     */
    rowBackground: Color? = null,
    /**
     * [T-android-split-selection-shape] True when this row sits inside a folder
     * container. Kept separate from [rowBackground] because that colour now
     * also carries the two-pane selection tint — see SessionRow.
     */
    isFolderMember: Boolean = false,
) {
    if (isSelecting) {
        val isSelected = session.id in selectedIds
        SessionRow(
            session = session,
            onClick = { onToggleSelect(session.id) },
            onLongClick = null,
            searchQuery = searchQuery,
            searchSnippet = searchSnippet,
            // [T-mainflow-p13] Selected rows now carry a faint wash as well as
            // the tick. The 24dp tick alone is a small mark the eye has to hunt
            // for while scrolling a long list; the wash marks the whole band.
            // Applied only when the caller passed no background of its own, so
            // folder containers keep their welded fill.
            rowBackground = if (isSelected && rowBackground == null) {
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.045f)
            } else {
                rowBackground
            },
            isFolderMember = isFolderMember,
            // [T-android-pick-a] One layer only: a filled 24dp circle with a
            // hand-drawn tick, instead of the old square-check glyph nested in
            // a circle (which read as two containers stacked).
            leadingIcon = {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.onSurface
                            else Color.Transparent,
                        )
                        .border(
                            width = 1.5.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.outlineVariant,
                            shape = androidx.compose.foundation.shape.CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSelected) {
                        androidx.compose.foundation.Canvas(modifier = Modifier.size(14.dp)) {
                            val w = size.width
                            val stroke = w * 0.15f
                            drawLine(
                                color = Color.White,
                                start = androidx.compose.ui.geometry.Offset(w * 0.14f, w * 0.52f),
                                end = androidx.compose.ui.geometry.Offset(w * 0.42f, w * 0.79f),
                                strokeWidth = stroke,
                                cap = androidx.compose.ui.graphics.StrokeCap.Round,
                            )
                            drawLine(
                                color = Color.White,
                                start = androidx.compose.ui.geometry.Offset(w * 0.42f, w * 0.79f),
                                end = androidx.compose.ui.geometry.Offset(w * 0.87f, w * 0.23f),
                                strokeWidth = stroke,
                                cap = androidx.compose.ui.graphics.StrokeCap.Round,
                            )
                        }
                    }
                }
            },
        )
    } else {
        var showContextMenu by remember { mutableStateOf(false) }
        var pressOffset by remember { mutableStateOf(DpOffset.Zero) }
        // [T-android-menu-press-side] Which HALF of the row the finger was on.
        // Pressing on the right used to left-anchor the menu at the finger,
        // overflow the window, and get clamped left — so the popup (and its
        // top-LEFT-origin scale animation) visually appeared to the left of
        // the finger. Right-half presses now anchor the menu's RIGHT edge at
        // the press point with a matching top-right animation origin, so the
        // menu hangs off the finger naturally on both sides.
        var menuAlignEnd by remember { mutableStateOf(false) }
        var rowWidthPx by remember { mutableFloatStateOf(0f) }
        val density = LocalDensity.current
        val isPinned = session.pinnedAt != null

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { rowWidthPx = it.width.toFloat() },
        ) {
            SessionRow(
                session = session,
                onClick = { onSessionClick(session.id) },
                searchQuery = searchQuery,
                searchSnippet = searchSnippet,
                rowBackground = rowBackground,
                isFolderMember = isFolderMember,
                onLongClick = { offsetPx ->
                    pressOffset = with(density) {
                        DpOffset(offsetPx.x.toDp(), offsetPx.y.toDp())
                    }
                    menuAlignEnd = rowWidthPx > 0f && offsetPx.x > rowWidthPx / 2f
                    showContextMenu = true
                },
            )
            // Loading overlay when regenerating title
            if (isRegenerating) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        androidx.compose.material3.CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                        )
                        Text(
                            stringResource(R.string.sessionlist_regenerating_title),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
            // Invisible zero-size anchor at the press position — DropdownMenu
            // will open from here so it follows the touch point.
            Box(
                modifier = Modifier
                    .offset(x = pressOffset.x, y = pressOffset.y)
                    .size(1.dp),
            ) {
                MinisMenu(
                    expanded = showContextMenu,
                    onDismissRequest = { showContextMenu = false },
                    alignEnd = menuAlignEnd,
                ) {
                // Grouped: what you do TO this row (pin, select), what you change
                // ABOUT it (title, regenerate, copy, file), what you take OUT of
                // it (export), and the one destructive act. Nine flat rows with a
                // single divider made Delete the tenth equal choice; the groups
                // are what let the eye stop scanning.
                DropdownMenuItem(
                    text = { Text(stringResource(if (isPinned) R.string.sessionlist_unpin else R.string.sessionlist_pin)) },
                    onClick = {
                        showContextMenu = false
                        onPinToggle(session.id)
                    },
                    leadingIcon = {
                        Icon(
                            if (isPinned) AppIcons.Close else AppIcons.PushPin,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                )
                // [T-android-sessionlist-longpress-select] Must ENTER selection
                // mode, not just toggle the hidden set — onToggleSelect alone
                // never set isSelecting, so nothing visibly happened and the id
                // sat invisibly pre-selected.
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.sessionlist_select_action)) },
                    onClick = {
                        showContextMenu = false
                        onEnterSelect(session.id)
                    },
                    leadingIcon = {
                        Icon(AppIcons.CheckBox, contentDescription = null, modifier = Modifier.size(20.dp))
                    },
                )
                MinisMenuDivider()
                // Edit Title & Category — SquarePen (a framed pen) rather than a
                // bare pencil: at 20dp the pencil collapses into a solid nib, and
                // "edit this record" is what the frame is saying.
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.sessionlist_edit_title_category)) },
                    onClick = {
                        showContextMenu = false
                        onEditRequest(session)
                    },
                    leadingIcon = {
                        Icon(AppIcons.SquarePen, contentDescription = null, modifier = Modifier.size(20.dp))
                    },
                )
                // Regenerate Title — single-arc RotateCcw; the old two-arc Refresh
                // read as a ring with a notch at this size.
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.sessionlist_regenerate_title)) },
                    onClick = {
                        showContextMenu = false
                        onRegenerateTitle(session.id)
                    },
                    leadingIcon = {
                        Icon(AppIcons.RotateCcw, contentDescription = null, modifier = Modifier.size(20.dp))
                    },
                )
                // Duplicate
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.sessionlist_duplicate)) },
                    onClick = {
                        showContextMenu = false
                        onDuplicate(session.id)
                    },
                    leadingIcon = {
                        Icon(AppIcons.ContentCopy, contentDescription = null, modifier = Modifier.size(20.dp))
                    },
                )
                // Move to / Change Group
                // [T-android-session-grouping] The wording follows membership:
                // a session already in a group is being MOVED BETWEEN groups,
                // not filed for the first time. Same idiom as Pin/Unpin.
                //
                // A single item opening a sheet, deliberately NOT an inline
                // submenu of group names — the menu body would then cost
                // O(groups) to compose on every open, and the group data would
                // have to be captured into the menu closure.
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(
                                if (isFiled) R.string.group_change
                                else R.string.group_move_to,
                            ),
                        )
                    },
                    onClick = {
                        showContextMenu = false
                        onMoveToGroup(session.id)
                    },
                    leadingIcon = {
                        Icon(
                            if (isFiled) AppIcons.DriveFileMove
                            else AppIcons.Folder,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                )
                MinisMenuDivider()
                // [T-mainflow-p9] Export stays two flat entries. A real submenu
                // was the design, but a second Popup anchored inside this one
                // takes focus and swallows the parent's back gesture on Android;
                // its own group states the same thing without that risk, and the
                // format icons keep the row grid intact.
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.sessionlist_export_json)) },
                    onClick = {
                        showContextMenu = false
                        onExportRequest(session, "json")
                    },
                    leadingIcon = {
                        Icon(AppIcons.Code, contentDescription = null, modifier = Modifier.size(20.dp))
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.sessionlist_export_plain)) },
                    onClick = {
                        showContextMenu = false
                        onExportRequest(session, "text")
                    },
                    leadingIcon = {
                        Icon(AppIcons.PenLine, contentDescription = null, modifier = Modifier.size(20.dp))
                    },
                )
                MinisMenuDivider()
                // Delete
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) },
                    onClick = {
                        showContextMenu = false
                        onDeleteRequest(session.id)
                    },
                    leadingIcon = {
                        Icon(
                            AppIcons.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.error,
                        )
                    },
                )
                }
            }
        }
    }
}

/**
 * [T-android-session-grouping] The card that heads a group's block.
 *
 * Tapping it collapses/expands (accordion — opening one closes the others).
 * Long-pressing opens the management menu: pin, rename, dissolve. Dissolve is
 * deliberately NOT tinted destructive — it moves sessions back to the main list
 * and deletes nothing, and tinting it red would train the eye to read it as the
 * dangerous item.
 */
@OptIn(ExperimentalFoundationApi::class)
// ─── [T-android-folder-card-ios-parity] Folder container surface ────────────
//
// Port of iOS FolderSurface + FolderSegmentBorder (ContentView.swift): the
// folder group renders as ONE floating rounded container. Collapsed = a lone
// 16dp-radius card; expanded = the card becomes the TOP segment and each
// member row a MIDDLE/BOTTOM segment of the same surface, with the hairline
// border tiled around the outer perimeter only — no horizontal lines at row
// boundaries, so the pieces read as a single welded outline. Rows stay
// independent LazyColumn items (the iOS "never merge rows into one view"
// rule); only the background/border segmentation composes them.

private enum class FolderSegment { LONE, TOP, MIDDLE, BOTTOM }

/**
 * Edge highlight for the folder container: bright hairline in dark mode, a
 * subtle dark line in light mode (white would vanish on the light page) —
 * iOS `folderEdgeHighlight` verbatim.
 */
@Composable
private fun folderEdgeColor(): Color =
    if (ChatColors.isDark) Color.White.copy(alpha = 0.30f)
    else Color.Black.copy(alpha = 0.08f)

@Composable
private fun folderFillColor(): Color = MaterialTheme.colorScheme.surfaceContainerLow

/**
 * [chats-v2-folder] The group header sits on warm beige while its members stay
 * on the white card fill — the card reads as "a folder lid over its contents"
 * instead of one flat white block. Same two-tone rule as the previews
 * (header #F3E7CD, members white); dark uses a deep warm brown so the lid still
 * separates from the #171510 card without glowing.
 */
@Composable
private fun folderHeaderFillColor(): Color =
    if (ChatColors.isDark) Color(0xFF211C12) else Color(0xFFF3E7CD)

private fun Modifier.folderSurface(
    segment: FolderSegment,
    fill: Color,
    edge: Color,
): Modifier = drawWithContent {
    val r = 16.dp.toPx()
    val w = size.width
    val h = size.height
    val cr = CornerRadius(r, r)

    val fillPath = Path().apply {
        when (segment) {
            FolderSegment.LONE -> addRoundRect(RoundRect(0f, 0f, w, h, cr))
            FolderSegment.TOP -> addRoundRect(
                RoundRect(
                    rect = Rect(0f, 0f, w, h),
                    topLeft = cr, topRight = cr,
                    bottomLeft = CornerRadius.Zero, bottomRight = CornerRadius.Zero,
                ),
            )
            FolderSegment.MIDDLE -> addRect(Rect(0f, 0f, w, h))
            FolderSegment.BOTTOM -> addRoundRect(
                RoundRect(
                    rect = Rect(0f, 0f, w, h),
                    topLeft = CornerRadius.Zero, topRight = CornerRadius.Zero,
                    bottomLeft = cr, bottomRight = cr,
                ),
            )
        }
    }
    drawPath(fillPath, fill)
    // [PAR-261022-02] The border goes on top of the content, so a selected
    // member's band or a press ripple, which run to the card's inner edge,
    // never paint over it.
    drawContent()

    // Border tiling (iOS FolderSegmentBorder): lone = full outline; top =
    // left edge up + top arcs + right edge down; middle = the two vertical
    // edges only; bottom = the mirror of top. Open paths — never a line
    // across a row boundary.
    val border = Path().apply {
        when (segment) {
            FolderSegment.LONE -> addRoundRect(RoundRect(0f, 0f, w, h, cr))
            FolderSegment.TOP -> {
                moveTo(0f, h)
                lineTo(0f, r)
                arcTo(Rect(0f, 0f, 2 * r, 2 * r), 180f, 90f, false)
                lineTo(w - r, 0f)
                arcTo(Rect(w - 2 * r, 0f, w, 2 * r), 270f, 90f, false)
                lineTo(w, h)
            }
            FolderSegment.MIDDLE -> {
                moveTo(0f, 0f); lineTo(0f, h)
                moveTo(w, 0f); lineTo(w, h)
            }
            FolderSegment.BOTTOM -> {
                moveTo(0f, 0f)
                lineTo(0f, h - r)
                arcTo(Rect(0f, h - 2 * r, 2 * r, h), 180f, -90f, false)
                lineTo(w - r, h)
                arcTo(Rect(w - 2 * r, h - 2 * r, w, h), 90f, -90f, false)
                lineTo(w, 0f)
            }
        }
    }
    drawPath(border, edge, style = Stroke(width = 0.75.dp.toPx()))
}

/**
 * [T-folder-pages] "Show N more (M left)" below an open folder's shown
 * members (iOS folderShowMoreRow): the container's BOTTOM segment, in the
 * accent colour, adding one page per tap.
 */
@Composable
private fun FolderShowMoreRow(hidden: Int, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .padding(start = LIST_GUTTER, end = LIST_GUTTER, bottom = 4.dp)
            .folderSurface(FolderSegment.BOTTOM, fill = folderFillColor(), edge = folderEdgeColor())
            .clip(RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp))
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = AVATAR_INSET, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            AppIcons.KeyboardArrowDown,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
        )
        Text(
            stringResource(R.string.sessionlist_folder_show_more, FolderPages.nextPageCount(hidden), hidden),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

/**
 * Port of iOS GroupGlyphShape: the "grouped list" glyph — two rounded-square
 * rings on the left, four list lines on the right — traced from the same
 * 1024-unit SVG. Rings are even-odd so the whole glyph is a single fill.
 */
private fun groupGlyphPath(side: Float): Path = Path().apply {
    fillType = PathFillType.EvenOdd
    val u = side / 1024f

    fun ring(x: Float, y: Float) {
        // Outer 325.8×325.8 with r 93; inner inset by the 46.5 stroke.
        val outer = Rect(x * u, y * u, (x + 325.8f) * u, (y + 325.8f) * u)
        addRoundRect(RoundRect(outer, CornerRadius(93f * u)))
        val inner = Rect(
            outer.left + 46.5f * u, outer.top + 46.5f * u,
            outer.right - 46.5f * u, outer.bottom - 46.5f * u,
        )
        addRoundRect(RoundRect(inner, CornerRadius(46.5f * u)))
    }

    fun line(cy: Float) {
        val rect = Rect(
            558.5f * u, (cy - 23.27f) * u,
            (558.5f + 325.8f) * u, (cy + 23.27f) * u,
        )
        addRoundRect(RoundRect(rect, CornerRadius(23.27f * u)))
    }

    ring(139.6f, 139.6f)
    ring(139.6f, 511.9f)
    line(209.5f)
    line(395.6f)
    line(581.8f)
    line(768.0f)
}

/**
 * [PAR-261022-02] A group's avatar, WeChat style (Windows UI-261022-02..04):
 * a rounded square of side [size], lightly tinted, holding the avatars of
 * its most recently updated members, newest first, laid out by
 * [memberTileCells]. It follows [FolderGroupBlock.tileMembers], so it
 * changes as the members do. Chats stay circles, so the square reads as a
 * different kind of thing. An empty group shows the group glyph.
 * [loadingColor]: non-null while a member is working, so a comet of that
 * colour runs round the tile's edge ([GroupLoadingBorder], UI-261023-03).
 * The member cells never spin.
 */
@Composable
private fun FolderMemberTile(members: List<FolderTileMember>, size: Dp = 44.dp, loadingColor: Color? = null) {
    val scale = size.value / 44f
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = Modifier
            .size(size)
            .background(
                muted.copy(alpha = if (ChatColors.isDark) 0.22f else 0.16f),
                RoundedCornerShape((12f * scale).dp),
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (loadingColor != null) {
            GroupLoadingBorder(
                cornerRadius = (12f * scale).dp,
                color = loadingColor,
                modifier = Modifier.matchParentSize(),
            )
        }
        if (members.isEmpty()) {
            Canvas(Modifier.size(size * 0.5f)) {
                drawPath(groupGlyphPath(this.size.width), muted)
            }
            return@Box
        }
        memberTileCells(members.size).zip(members).forEach { (cell, member) ->
            val style = categoryStyle(member.category)
            val side = (cell.side * scale).dp
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = (cell.x * scale).dp, y = (cell.y * scale).dp)
                    .size(side)
                    // 35 %: a row's highlighted tint - a cell is small, the
                    // 18 % resting tint would wash out on the tile's grey.
                    .background(style.color.copy(alpha = 0.35f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = style.icon,
                    contentDescription = null,
                    tint = style.color,
                    modifier = Modifier.size(side * 0.55f),
                )
            }
        }
    }
}

/** [PAR-261022-02] Where a group tile's member cell sits on the 44dp tile, in dp. */
internal data class MemberTileCell(val x: Float, val y: Float, val side: Float)

/**
 * [PAR-261022-02] The cells of a 44dp group tile, newest member first (Windows
 * `member_tile_cells`): 4dp inset, 2dp between cells. One member at a cell's
 * size in the middle (filling the tile, it read as a chat, not a group); two
 * side by side; three as one centred on top and two below; four in a 2 x 2.
 */
internal fun memberTileCells(n: Int): List<MemberTileCell> {
    val pad = 4f
    val gap = 2f
    val inner = 44f - 2 * pad
    val cell = (inner - gap) / 2
    val far = pad + cell + gap
    val mid = pad + (inner - cell) / 2
    return when {
        n <= 0 -> emptyList()
        n == 1 -> listOf(MemberTileCell(mid, mid, cell))
        n == 2 -> listOf(MemberTileCell(pad, mid, cell), MemberTileCell(far, mid, cell))
        n == 3 -> listOf(MemberTileCell(mid, pad, cell), MemberTileCell(pad, far, cell), MemberTileCell(far, far, cell))
        else -> listOf(
            MemberTileCell(pad, pad, cell), MemberTileCell(far, pad, cell),
            MemberTileCell(pad, far, cell), MemberTileCell(far, far, cell),
        )
    }
}

/**
 * [PAR-261022-02] How far a row's avatar stays from its fill's left, top and
 * bottom edges (and the time from its right), and the group tile from its
 * card's inner edges: one gap all round, as on Windows (UI-261022-04). 12dp
 * keeps Android's 68dp row (44dp avatar) and, with [LIST_GUTTER], the 16dp
 * content keyline.
 */
// [T-android-row-height-64] 10dp, not 12: the 44dp avatar plus two insets is
// the row's height, so 12 made every row 68dp. Frame 01 of the entry-layer
// spec is a 64dp row, and the avatar is still equidistant from its fill's
// left, top and bottom — only the ring of padding moved in by 2dp.
private val AVATAR_INSET = 10.dp

/** [PAR-261022-02] The space between the screen edge and a row's fill or a group card. */
private val LIST_GUTTER = 4.dp

@Composable
private fun FolderCard(
    block: FolderGroupBlock,
    /**
     * [T-search-folder-expand] The query while a result set is on screen, else
     * null: the name highlights its hit and the count line reads "N matching
     * chats".
     */
    searchQuery: String? = null,
    onToggle: () -> Unit,
    onTogglePin: () -> Unit,
    onRename: () -> Unit,
    onDissolve: () -> Unit,
    /** iOS "New Chat in Group": start a chat that files into this folder. */
    onNewChatInGroup: () -> Unit,
    /** iOS "Delete Group & N Sessions": destructive, folder + all members. */
    onDeleteWithSessions: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    // [T-android-menu-press-side] Anchor the long-press menu at the FINGER,
    // not the card. combinedClickable gave no press coordinates, so the menu
    // anchored to the whole card Box and always opened at the card's LEFT
    // edge — pressing the right side popped the menu on the left (captured
    // on-device: left-press and right-press produced pixel-identical menu
    // positions). Same press-point + half-side rule as SessionItemContent.
    var pressOffset by remember { mutableStateOf(DpOffset.Zero) }
    var menuAlignEnd by remember { mutableStateOf(false) }
    val headerPressInteractions = remember { MutableInteractionSource() }
    val density = LocalDensity.current
    val expandLabel = stringResource(
        if (block.isCollapsed) R.string.group_expand else R.string.group_collapse,
    )
    // Expanded-with-members: the card is the container's TOP segment and
    // welds onto the first member row (no bottom gap). Collapsed or empty:
    // a lone floating card. Mirrors iOS FolderCardBackground.
    val isExpandedWithRows = !block.isCollapsed && block.ids.isNotEmpty()
    val chevronRotation by animateFloatAsState(
        targetValue = if (block.isCollapsed) -90f else 0f,
        animationSpec = tween(250),
        label = "folderChevron",
    )
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val dateText = remember(block.latestUpdatedAt, ctx) {
        relativeDate(ctx, block.latestUpdatedAt)
    }
    val headerHaptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    Box(
        modifier = Modifier
            // The outer inset floats the rounded card inside the list width
            // (iOS: the inset frame is what separates it from the full-bleed
            // session rows at a glance). [PAR-261022-02] LIST_GUTTER outside +
            // AVATAR_INSET inside = 16dp, the tile on the rows' avatar column.
            .padding(
                start = LIST_GUTTER, end = LIST_GUTTER, top = 4.dp,
                bottom = if (isExpandedWithRows) 0.dp else 4.dp,
            )
            .folderSurface(
                segment = if (isExpandedWithRows) FolderSegment.TOP else FolderSegment.LONE,
                fill = folderHeaderFillColor(),
                edge = folderEdgeColor(),
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                // Clip BEFORE the clickable so the press ripple takes the
                // card's own rounded shape — an unclipped ripple paints a
                // square highlight over the rounded surface. Expanded: only
                // the top corners are round (the card is the container's TOP
                // segment), so the ripple must stay square at the weld.
                .clip(
                    if (isExpandedWithRows) {
                        RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
                    } else {
                        RoundedCornerShape(16.dp)
                    },
                )
                // detectTapGestures instead of combinedClickable so the
                // long-press OFFSET is available for menu anchoring; the
                // ripple is driven by hand through the InteractionSource
                // (same pattern as SessionRow's press indication).
                .indication(headerPressInteractions, LocalIndication.current)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = { offset ->
                            val press = PressInteraction.Press(offset)
                            headerPressInteractions.emit(press)
                            val released = tryAwaitRelease()
                            headerPressInteractions.emit(
                                if (released) PressInteraction.Release(press)
                                else PressInteraction.Cancel(press),
                            )
                        },
                        onTap = { onToggle() },
                        onLongPress = { offset ->
                            // detectTapGestures gives no haptic of its own —
                            // see the SessionRow note; fired by hand so the
                            // group header matches every other long-press menu.
                            headerHaptics.performHapticFeedback(
                                androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress
                            )
                            pressOffset = with(density) {
                                DpOffset(offset.x.toDp(), offset.y.toDp())
                            }
                            menuAlignEnd = offset.x > size.width / 2f
                            menuOpen = true
                        },
                    )
                }
                .semantics(mergeDescendants = true) {
                    onClick(label = expandLabel) { onToggle(); true }
                }
                // [PAR-261022-02] The tile is as far from the card's inner
                // left, top and bottom edges as a row's avatar from its fill's.
                .padding(AVATAR_INSET),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // [T-android-group-pause-badge-restamp] Collapsed-only paused
            // badge, in the same bottom-end corner and the same visual
            // language as the session rows' SessionBadgeOverlay — the symbol
            // the user already knows, in the position they know it. Expanded
            // groups show their members' own row badges instead, so a header
            // copy would leave the user guessing which row it refers to.
            // `anyPaused` already carries the 24h freshness filter; rows are
            // deliberately unfiltered.
            Box(modifier = Modifier.size(44.dp)) {
                // [UI-261023-03] A closed group with a working member: a comet
                // runs round the tile's edge, in the newest working member's
                // avatar colour. Open, the member rows show their own rings,
                // so the tile stays still (no track either).
                FolderMemberTile(
                    members = block.tileMembers,
                    loadingColor = if (block.isCollapsed && block.anyActive) groupLoadingColor(block.activeCategory) else null,
                )
                if (block.isCollapsed && block.anyUnread) {
                    UnreadDot(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            // [UI-261023-07] iOS's group dot corner, 2dp
                            // further left and down (UI-261023-09).
                            .offset(x = 2.5.dp, y = (-2.5).dp),
                        ringColor = folderFillColor(),
                    )
                }
                if (block.isCollapsed && block.anyPaused) {
                    SessionBadgeOverlay(
                        state = com.openminis.app.service.SessionBadgeStore
                            .SessionBadgeState.PAUSED,
                        modifier = Modifier.align(Alignment.BottomEnd),
                        // Ringed in the card's fill: the tile under it is busy
                        // with member cells.
                        ringColor = folderFillColor(),
                    )
                }
            }
            // [PAR-261022-02] A row's avatar-to-title gap, so the group name
            // starts where its members' titles do.
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                // [T-android-group-header-spacing] Match the session row's
                // title→lastMessage gap (SessionRow uses spacedBy(1.dp)). The
                // group name→summary line is the same 16sp-SemiBold → 14sp-
                // onSurfaceVariant pattern, so a wider 4dp gap here made the
                // group header look inconsistently loose next to plain rows.
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                // User data — rendered verbatim, never a string lookup.
                Text(
                    // [T-search-folder-expand] A folder-name hit is highlighted like a title hit.
                    if (searchQuery != null) highlightedAnnotatedString(block.folder.name, searchQuery)
                    else androidx.compose.ui.text.AnnotatedString(block.folder.name),
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    // totalCount, not ids.size — a collapsed group renders no
                    // rows but must still report its real membership. iOS
                    // summary line: "N chats · <newest member title>".
                    when {
                        // [T-search-folder-collapse] Folded for this search: how many
                        // matches the fold hides (the count line, as on iOS).
                        searchQuery != null && block.isCollapsed && block.totalCount > 0 ->
                            stringResource(R.string.sessionlist_folder_matches_hidden, block.totalCount)
                        // In a result set the members are the matches.
                        searchQuery != null ->
                            stringResource(R.string.sessionlist_folder_matching_chats, block.totalCount)
                        block.totalCount > 0 && block.summaryTitle != null ->
                            stringResource(R.string.group_n_chats, block.totalCount) +
                                " · " + block.summaryTitle
                        block.totalCount > 0 ->
                            stringResource(R.string.group_n_chats, block.totalCount)
                        else -> stringResource(R.string.group_empty)
                    },
                    fontSize = 12.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    dateText,
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.8f),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (block.folder.isPinned) {
                        Icon(
                            AppIcons.PushPin,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                    Icon(
                        AppIcons.KeyboardArrowDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.outline,
                        modifier = Modifier
                            .size(18.dp)
                            .rotate(chevronRotation),
                    )
                }
            }
        }
        // Invisible zero-size anchor at the press position — the menu opens
        // from the finger, right-edge-anchored when the press was on the
        // card's right half (see menuAlignEnd above).
        Box(
            modifier = Modifier
                .offset(x = pressOffset.x, y = pressOffset.y)
                .size(1.dp),
        ) {
            MinisMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                alignEnd = menuAlignEnd,
            ) {
                // [T-android-folder-menu-icons] One icon FAMILY and one frame
                // for every item: Outlined variants in a 20dp box. The old mix
                // (filled PushPin / filled Edit / filled FolderOff at default
                // 24dp) had three different visual weights and optical sizes
                // in a four-item menu.
                val menuIcon: @Composable (androidx.compose.ui.graphics.vector.ImageVector) -> Unit =
                    { image ->
                        Icon(
                            image,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(
                                if (block.folder.isPinned) R.string.sessionlist_unpin
                                else R.string.sessionlist_pin,
                            ),
                        )
                    },
                    onClick = { menuOpen = false; onTogglePin() },
                    leadingIcon = { menuIcon(AppIcons.PushPin) },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.group_rename)) },
                    onClick = { menuOpen = false; onRename() },
                    leadingIcon = { menuIcon(AppIcons.Edit) },
                )
                // iOS folder menu parity: "New Chat in Group" (plus.bubble)
                // sits between Rename and the divider.
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.group_new_chat_in)) },
                    onClick = { menuOpen = false; onNewChatInGroup() },
                    leadingIcon = { menuIcon(AppIcons.AddComment) },
                )
                MinisMenuDivider()
                // Dissolve is deliberately NOT destructive-tinted (iOS note):
                // it touches no user data — sessions move back to the main
                // list. Tinting it red would train the eye to read it as the
                // deleting item.
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.group_dissolve)) },
                    onClick = { menuOpen = false; onDissolve() },
                    leadingIcon = { menuIcon(AppIcons.FolderOff) },
                )
                MinisMenuDivider()
                // The one destructive item, last, with the count in the title
                // so the consequence is visible in the menu itself, not only
                // in the confirmation dialog (iOS parity).
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(
                                R.string.group_delete_with_sessions, block.totalCount,
                            ),
                            color = MaterialTheme.colorScheme.error,
                        )
                    },
                    onClick = { menuOpen = false; onDeleteWithSessions() },
                    leadingIcon = {
                        Icon(
                            AppIcons.Delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                )
            }
        }
    }
}

// ─── Session Row (matching iOS SessionRow) ──────────────────────────────────

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SessionRow(
    session: ChatSessionEntity,
    onClick: () -> Unit,
    onLongClick: ((androidx.compose.ui.geometry.Offset) -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    searchQuery: String = "",
    searchSnippet: String? = null,
    /** See SessionItemContent — Transparent inside a folder container. */
    rowBackground: Color? = null,
    /**
     * [T-android-split-selection-shape] True when this row is a member of a
     * folder container. Passed explicitly rather than inferred from
     * `rowBackground != null`, which conflated "folder member" with "selected"
     * once the two-pane list started tinting the selected row.
     */
    isFolderMember: Boolean = false,
) {
    val style = remember(session.category) { categoryStyle(session.category) }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val timeText = remember(session.updatedAt, ctx) { relativeDate(ctx, session.updatedAt) }
    val rowHaptics = androidx.compose.ui.platform.LocalHapticFeedback.current

    // [T-android-sessionrow-press-indication] The long-press path uses raw
    // detectTapGestures (it needs the press OFFSET to anchor the context
    // menu), which — unlike clickable — carries no indication, so rows gave
    // zero visual feedback on tap/long-press. Drive the standard ripple by
    // hand: emit Press/Release/Cancel into an InteractionSource from
    // onPress, and mount it with Modifier.indication.
    //
    // Highlight SHAPE mirrors the folder card (user request): ungrouped rows
    // clip the indication to the same LIST_GUTTER-inset, 16dp-radius rounded
    // rect the group card uses — 4dp outside the clip + 12dp inside keeps the
    // 16dp content lead. Folder members skip this: their
    // wrapper Box already clips to the welded container's segment shape
    // (square middles / bottom-rounded last), and a rounded ripple mid-weld
    // would break the one-container illusion.
    val pressInteractions = remember { MutableInteractionSource() }
    // [T-android-split-selection-shape] `inFolder` must be derived from the
    // FOLDER flag, not from "rowBackground is non-null".
    //
    // rowBackground carries two unrelated meanings: Transparent for a folder
    // member (so the welded container shows through) and, since the two-pane
    // list gained a selected row, a primary tint for the selection. The old
    // `rowBackground != null` test could not tell them apart, so a SELECTED
    // ungrouped row was treated as a folder member: it skipped the gutter inset
    // and the 16dp clip, and the tint was painted edge-to-edge as a square
    // band. That is the reported symptom — the highlight looked taller than it
    // was wide-inset, with hard corners.
    val inFolder = isFolderMember
    // [PAR-261022-02] A SELECTED folder member is a square band across the
    // card's inner width (Windows UI-261022-03), no longer an inset rounded
    // pill: it is plainly one row of the card, and the wrapper's clip rounds
    // the last row's band into the card's bottom corners. The card's fill is
    // white / #1C1C1E over the #F2F2F7 / black list, so the selection tint,
    // the same as a loose row's, stands out on it.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (!inFolder) {
                    Modifier
                        .padding(horizontal = LIST_GUTTER)
                        .clip(RoundedCornerShape(16.dp))
                } else {
                    Modifier
                }
            )
            // Background AFTER the inset+clip, not before: drawing it first
            // filled the full row width and squared off the corners, so the
            // clip only ever shaped the ripple. Now the tint is the rounded
            // rect itself, matching the folder card's shape and leaving equal
            // gutters left and right.
            .background(rowBackground ?: MaterialTheme.colorScheme.surface)
            .then(
                if (onLongClick != null) {
                    Modifier
                        // Folder members: the wrapper's clip shapes the
                        // ripple to the card's segment, like the selection
                        // band (PAR-261022-02).
                        .indication(pressInteractions, LocalIndication.current)
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onPress = { offset ->
                                    val press = PressInteraction.Press(offset)
                                    pressInteractions.emit(press)
                                    val released = tryAwaitRelease()
                                    pressInteractions.emit(
                                        if (released) PressInteraction.Release(press)
                                        else PressInteraction.Cancel(press),
                                    )
                                },
                                onTap = {
                                    com.openminis.app.diagnostics.PerfLongCtx.click(session.id)
                                    onClick()
                                },
                                onLongPress = { offset ->
                                    // Same reason the ripple is driven by hand
                                    // above: raw detectTapGestures carries no
                                    // built-in feedback, so the haptic that
                                    // `combinedClickable` gives for free has to
                                    // be fired explicitly here.
                                    rowHaptics.performHapticFeedback(
                                        androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress
                                    )
                                    onLongClick(offset)
                                },
                            )
                        }
                } else {
                    Modifier.clickable {
                        com.openminis.app.diagnostics.PerfLongCtx.click(session.id)
                        onClick()
                    }
                }
            )
            // [PAR-261022-02] AVATAR_INSET on every side, in both branches:
            // the avatar is as far from its fill's left as from its top and
            // bottom (the 44dp avatar keeps the row at 68dp), and LIST_GUTTER
            // (loose rows) or the wrapper's gutter (folder members) + 12 puts
            // every avatar - the group tile's too - on one 16dp column.
            .height(64.dp)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (leadingIcon != null) {
            leadingIcon()
        }

        // Category icon in colored circle (18% opacity matching iOS)
        // [T-android-sidebar-subagent-running] See the folder aggregate above:
        // running sub agents count as this session working.
        // [T-scheduled-active-session-android] The tracker's one "processing"
        // set: streaming, sub agents, or its own scheduled task still due.
        val processingSessions by SessionActivityTracker.processingSessions.collectAsState()
        val isActive = session.id in processingSessions
        // [T-android-session-paused-badge] Head of this session's badge queue
        // — null for the common case. Renders as an overlay in the icon's
        // bottom-right corner, mirroring where iOS's iCloud badge sits so
        // future ICLOUD_SYNCING uses the same anchor.
        val badgeMap by com.openminis.app.service.SessionBadgeStore.byId.collectAsState()
        val badgeHead = badgeMap[session.id]?.firstOrNull()
        val unreadIds by com.openminis.app.service.SessionUnreadStore.ids.collectAsState()
        Box(
            modifier = Modifier.size(28.dp),
        ) {
            // [T-mainflow-p1] Bare glyph, no 18%-tinted circle behind it: the
            // category icon sits directly on the row surface in its semantic
            // colour. The 44dp slot is kept so titles stay on one left column
            // and the row height does not shift.
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = style.icon,
                    contentDescription = null,
                    tint = style.color,
                    modifier = Modifier.size(22.dp),
                )
            }
            if (isActive) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .align(Alignment.Center),
                    contentAlignment = Alignment.Center,
                ) {
                    SpinningRing(
                        color = style.color,
                        modifier = Modifier.size(30.dp),
                    )
                }
            }
            if (badgeHead != null) {
                SessionBadgeOverlay(
                    state = badgeHead,
                    modifier = Modifier.align(Alignment.BottomEnd),
                )
            }
            // [UI-261023-07] Unread reply: iOS SessionRow's top-trailing dot,
            // apart from the bottom corner badge so both can show.
            if (session.id in unreadIds) {
                UnreadDot(modifier = Modifier.align(Alignment.TopEnd).offset(x = 1.dp, y = (-1).dp))
            }
        }

        // Title + last message (or highlighted snippet during search)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            val titleText = session.title ?: "New Chat"
            val titleWeight = if (session.id in unreadIds) FontWeight.Bold else FontWeight.SemiBold
            if (searchQuery.isNotBlank()) {
                Text(
                    text = highlightedAnnotatedString(titleText, searchQuery),
                    fontSize = 15.sp,
                    fontWeight = titleWeight,
                    letterSpacing = (-0.15).sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Text(
                    text = titleText,
                    fontSize = 15.sp,
                    fontWeight = titleWeight,
                    letterSpacing = (-0.15).sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            // During an active search, prefer the matched message snippet
            // (content hit) over the generic lastMessage preview. Falls back
            // to lastMessage when match was title-only (snippet is null).
            if (searchQuery.isNotBlank() && searchSnippet != null) {
                Text(
                    text = highlightedAnnotatedString(searchSnippet, searchQuery),
                    fontSize = 12.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Text(
                    text = session.lastMessage ?: "No messages yet",
                    fontSize = 12.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // [T-android-entry-row-time] Relative timestamp pinned to the TOP-right,
        // level with the title's cap height, instead of centred on the two-line
        // block. Frame 01 of the entry-layer spec puts the age beside the title
        // and leaves the preview line running full width underneath.
        Text(
            text = timeText,
            fontSize = 10.5.sp,
            fontWeight = if (session.id in unreadIds) FontWeight.SemiBold else FontWeight.Normal,
            color = (if (session.id in unreadIds) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.outline).copy(alpha = 0.85f),
            modifier = Modifier
                .align(Alignment.Top)
                .padding(top = 12.dp),
        )
    }
}

/**
 * Card frame for a [SectionTextField] used inside a dialog.
 *
 * The settings screens get this for free from `SettingsCardBlock`: it supplies
 * the 16dp horizontal inset that SectionTextField deliberately omits (its
 * contentPadding is horizontal = 0 so glyphs align with sibling section rows —
 * T352) and the card surface that gives the input an edge. A dialog has no such
 * parent, so a bare SectionTextField renders as text jammed against its fill
 * with no visible boundary.
 *
 * Reuses the same tokens as the settings cards — [SectionDesign.CardShape] and
 * `cardColor()` — so a dialog input reads as the same control as the one on a
 * settings screen, plus a hairline outline: the dialog's surface sits close in
 * luminance to the card fill, and without the outline the field edge is
 * effectively invisible in dark mode.
 */
@Composable
private fun DialogTextFieldFrame(content: @Composable () -> Unit) {
    Surface(
        shape = SectionDesign.CardShape,
        color = SectionDesign.cardColor(),
        // Full-strength outlineVariant, not a faded one: the dialog's surface
        // and the card fill are close in luminance (both are surfaceContainer
        // shades), so anything dimmer than this reads as no border at all in
        // dark mode — verified on device.
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(modifier = Modifier.padding(horizontal = 12.dp)) { content() }
    }
}

/**
 * [UI-261023-03] A group tile's "a member is working" border: a faint track
 * round the rounded square, and a comet (a sweep gradient fading in to its
 * head) running round it once every [GROUP_LOADING_PERIOD_MS].
 *
 * Cost: the comet turns by rotating the shader's local matrix inside the draw
 * lambda, reading the shared [rememberDecorativeTick] there (draw phase, no
 * recomposition); the path, shader and stroke are built once per size in
 * drawWithCache, and the layer stops each redraw at this node. The clock is
 * held only while a loading tile is composed, so a list scrolled past it, or
 * with no working member, runs nothing. With animations removed (animator
 * scale 0, Android's Reduce Motion) the border is a still, full highlight.
 */
@Composable
private fun GroupLoadingBorder(cornerRadius: Dp, color: Color, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val still = remember(context) { com.openminis.app.ui.chat.animationsDisabled(context) }
    val tick = if (still) null else rememberDecorativeTick()
    Spacer(
        modifier
            .graphicsLayer()
            .drawWithCache {
                val strokePx = GROUP_LOADING_STROKE.toPx()
                val half = strokePx / 2
                // The stroke is centred on the path: inset by half its width
                // so the border stays inside the tile.
                val outline = Path().apply {
                    addRoundRect(
                        RoundRect(
                            Rect(half, half, size.width - half, size.height - half),
                            CornerRadius((cornerRadius.toPx() - half).coerceAtLeast(0f)),
                        ),
                    )
                }
                val stroke = Stroke(width = strokePx)
                val track = color.copy(alpha = 0.22f)
                val cx = size.width / 2
                val cy = size.height / 2
                val shader = android.graphics.SweepGradient(
                    cx, cy,
                    intArrayOf(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT,
                        color.toArgb(),
                    ),
                    floatArrayOf(0f, 0.35f, 1f),
                )
                val comet = ShaderBrush(shader)
                val matrix = android.graphics.Matrix()
                onDrawBehind {
                    if (tick == null) {
                        drawPath(outline, color, style = stroke)
                        return@onDrawBehind
                    }
                    drawPath(outline, track, style = stroke)
                    matrix.setRotate(decorativePhase(tick.value, GROUP_LOADING_PERIOD_MS) * 360f, cx, cy)
                    shader.setLocalMatrix(matrix)
                    drawPath(outline, comet, style = stroke)
                }
            },
    )
}

/**
 * [UI-261023-03] The comet's colour: the working member's category avatar
 * colour, or the theme accent when it has no (known) category.
 */
@Composable
private fun groupLoadingColor(category: String?): Color {
    val style = categoryStyle(category)
    return if (category.isNullOrBlank() || style == categoryStyle(null)) MaterialTheme.colorScheme.primary else style.color
}

private val GROUP_LOADING_STROKE = 2.5.dp
private const val GROUP_LOADING_PERIOD_MS = 1500

/**
 * Spinning arc overlaid on the session icon while the agent loop is active.
 * Mirrors iOS `SpinningRing` (ContentView.swift:2405): 1.5dp stroke at 30%
 * opacity, 30% arc length, full rotation every ~1 second. Uses
 * `withFrameNanos` instead of an `animate*` API so recomposition across
 * onAppear calls does not stack multiple rotation animations.
 */
@Composable
private fun SpinningRing(
    color: Color,
    modifier: Modifier = Modifier,
) {
    // [T-android-decorative-anim-perf] This is the home list's per-row
    // running indicator, so N active sessions used to mean N private
    // 90 fps frame loops, each writing `angle` into a state that
    // `Modifier.rotate(angle)` read in COMPOSITION — recomposing the ring
    // every frame, inside a LazyColumn row full of title/preview text.
    //
    // Now: one shared 30 fps tick, read inside the graphicsLayer lambda (a
    // layer-phase read: no recomposition, no re-layout, and the lambda form
    // is itself the layer boundary), and the arc is recorded once — only the
    // layer's rotationZ changes per tick. Colour hoisted so the draw
    // allocates nothing.
    val tick = rememberDecorativeTick()
    val arcColor = remember(color) { color.copy(alpha = 0.8f) }
    Canvas(
        modifier = modifier.graphicsLayer {
            rotationZ = decorativePhase(tick.value, 1000) * 360f
        },
    ) {
        drawArc(
            color = arcColor,
            startAngle = 0f,
            sweepAngle = 360f * 0.3f,
            useCenter = false,
            size = Size(size.width, size.height),
            style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round),
        )
    }
}

/**
 * [UI-261023-07] The unread dot: iOS's 8pt system red, optionally lifted off
 * a busy tile by a 1.5dp ring in [ringColor] (the group card's fill).
 */
@Composable
private fun UnreadDot(modifier: Modifier = Modifier, ringColor: Color? = null) {
    val red = if (ChatColors.isDark) Color(0xFFFF453A) else Color(0xFFFF3B30)
    Box(
        modifier = modifier
            .then(if (ringColor != null) Modifier.background(ringColor, CircleShape).padding(1.5.dp) else Modifier)
            .size(8.dp)
            .background(red, CircleShape),
    )
}

/**
 * [T-android-session-paused-badge] Corner overlay for [SessionBadgeStore]
 * states. Anchored bottom-end inside the 44dp icon Box. Mirrors where the
 * iOS iCloud-sync badge sits so future ICLOUD_SYNCING uses the same anchor.
 *
 * Sizing: 14dp circle, ~2/3 the size of the 20dp category icon — visible
 * but doesn't overwhelm the icon glyph. Translated 2dp down/right so the
 * badge sits *on* the icon edge instead of flush with the row padding
 * (matches the visual weight of iOS's badge offset).
 */
@Composable
private fun SessionBadgeOverlay(
    state: com.openminis.app.service.SessionBadgeStore.SessionBadgeState,
    modifier: Modifier = Modifier,
    /** The ring that lifts the badge off the icon: the background behind it. */
    ringColor: Color = MaterialTheme.colorScheme.surface,
) {
    when (state) {
        com.openminis.app.service.SessionBadgeStore.SessionBadgeState.PAUSED -> {
            Box(
                modifier = modifier
                    .offset(x = 2.dp, y = 2.dp)
                    .size(14.dp)
                    .background(
                        // Solid system-orange. Picked over yellow so the
                        // alert reads as "attention" rather than "info".
                        color = Color(0xFFFF9500),
                        shape = CircleShape,
                    )
                    .border(
                        width = 1.5.dp,
                        color = ringColor,
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                // Pause glyph (⏸) — mirrors iOS's "pause.fill" badge so the
                // cross-platform "this task was paused" affordance matches.
                Icon(
                    imageVector = AppIcons.Pause,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(9.dp),
                )
            }
        }
        com.openminis.app.service.SessionBadgeStore.SessionBadgeState.ICLOUD_SYNCING -> {
            // Reserved for the upcoming iCloud-equivalent sync surface;
            // not produced yet. Render nothing rather than a placeholder
            // so a stray persisted entry from a future build doesn't
            // surface a debug-looking icon on the current build.
        }
    }
}

// ─── Onboarding Landing (iOS-style 3-step setup) ───────────────────────────

@Composable
private fun OnboardingLanding(
    hasProviders: Boolean,
    hasGroups: Boolean,
    onAddProvider: () -> Unit,
    onSelectModels: () -> Unit,
    onStartConversation: () -> Unit,
    onRestoreBackup: () -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            // Bottom padding ≈ top-bar height so the content visually centers
            // relative to the whole screen, not just the Scaffold inner area.
            .padding(horizontal = 28.dp)
            .padding(bottom = 64.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        // [T-mainflow-welcome-parity] Same brand block the onboarding welcome
        // step uses: a gradient mark in a rounded square, not a bare 56dp
        // glyph floating on the page. The two screens greet the same user at
        // the same moment of first run, and they used to look like they
        // belonged to different apps.
        Box(
            modifier = Modifier
                .size(64.dp)
                .background(
                    Brush.linearGradient(listOf(Color(0xFF0C7BE8), Color(0xFF54A8F5))),
                    RoundedCornerShape(19.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = AppIcons.AutoAwesome,
                contentDescription = null,
                modifier = Modifier.size(30.dp),
                tint = Color.White,
            )
        }
        Spacer(Modifier.height(18.dp))

        Text(
            text = stringResource(R.string.sessionlist_welcome_title),
            fontSize = 21.sp,
            lineHeight = 27.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(7.dp))
        Text(
            text = stringResource(R.string.sessionlist_welcome_subtitle),
            fontSize = 13.5.sp,
            lineHeight = 19.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(26.dp))

        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            SetupStepCard(
                number = 1,
                title = stringResource(R.string.sessionlist_welcome_step1_title),
                subtitle = if (hasProviders) {
                    stringResource(R.string.sessionlist_welcome_step_done)
                } else {
                    stringResource(R.string.sessionlist_welcome_step1_subtitle)
                },
                isDone = hasProviders,
                isLocked = false,
                onClick = { if (!hasProviders) onAddProvider() },
            )

            SetupStepCard(
                number = 2,
                title = stringResource(R.string.sessionlist_welcome_step2_title),
                subtitle = when {
                    hasGroups -> stringResource(R.string.sessionlist_welcome_step_done)
                    hasProviders -> stringResource(R.string.sessionlist_welcome_step2_subtitle)
                    else -> stringResource(R.string.sessionlist_welcome_step2_locked)
                },
                isDone = hasGroups,
                isLocked = !hasProviders,
                onClick = { if (hasProviders && !hasGroups) onSelectModels() },
            )

            SetupStepCard(
                number = 3,
                title = stringResource(R.string.sessionlist_welcome_step3_title),
                subtitle = if (hasGroups) {
                    stringResource(R.string.sessionlist_welcome_step3_subtitle)
                } else {
                    stringResource(R.string.sessionlist_welcome_step3_locked)
                },
                isDone = false,
                isLocked = !hasGroups,
                onClick = { if (hasGroups) onStartConversation() },
            )
        }

        // [T-onboarding-restore-link] A side route for someone moving from
        // another device (iOS parity: ContentView.emptyState). A footnote link,
        // not a fourth card, so it does not compete with the three steps.
        // Shown only until models are selected — after that this landing also
        // greets returning users with no chats, whose path is Settings →
        // Backup & Restore. Restore merges, so it is safe after step 1 too.
        if (!hasGroups) {
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onRestoreBackup)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = AppIcons.History,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.sessionlist_welcome_restore_backup),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SetupStepCard(
    number: Int,
    title: String,
    subtitle: String,
    isDone: Boolean,
    isLocked: Boolean,
    onClick: () -> Unit,
) {
    val isEnabled = !isDone && !isLocked

    Row(
        modifier = Modifier
            .fillMaxWidth()
            // [T-mainflow-welcome-parity] One card idiom for the three steps:
            // surface fill, 0.5dp hairline, 16dp corners, 52dp of content —
            // the settings row's metrics. The old 12dp fill with no border
            // read as a tinted stripe rather than something tappable.
            .background(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
            )
            .border(
                width = 0.5.dp,
                color = ChatColors.toolBorder,
                shape = RoundedCornerShape(16.dp),
            )
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = isEnabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .background(
                    color = if (isDone) Color(0xFF34C759)
                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (isDone) {
                Icon(
                    imageVector = AppIcons.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(15.dp),
                )
            } else {
                Text(
                    text = "$number",
                    color = if (isLocked) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    else MaterialTheme.colorScheme.onSurface,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = if (isLocked) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                fontSize = 12.5.sp,
                lineHeight = 17.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (isLocked) 0.4f else 0.66f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (!isDone && isEnabled) {
            Icon(
                imageVector = AppIcons.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

// ─── Edit Title & Category Sheet (matching iOS SessionEditSheet) ──────────

// 32 scenarios, grouped the way the mock arranges them in the sheet:
// create / daily / life / work. Values are the lowercase keys stored in the DB,
// so the first 16 keep every existing session's category working untouched.
private val allCategories = listOf(
    "Code", "Writing", "Creative", "Design",
    "Image", "Video", "Audio", "Research",
    "Analysis", "Data", "Chat", "Math",
    "Translation", "Automation", "Education", "Finance",
    "Legal", "Medical", "Health", "Travel",
    "Food", "Fitness", "Shopping", "Home",
    "Pet", "Work", "Mail", "Social",
    "Productivity", "Support", "Checklist", "Other",
)

/** Localized label for a category key; falls back to the raw value. */
@Composable
private fun categoryLabel(category: String): String {
    val res = when (category.lowercase()) {
        "code" -> R.string.sessionlist_cat_code
        "writing" -> R.string.sessionlist_cat_writing
        "creative" -> R.string.sessionlist_cat_creative
        "design" -> R.string.sessionlist_cat_design
        "image" -> R.string.sessionlist_cat_image
        "video" -> R.string.sessionlist_cat_video
        "audio" -> R.string.sessionlist_cat_audio
        "research" -> R.string.sessionlist_cat_research
        "analysis" -> R.string.sessionlist_cat_analysis
        "data" -> R.string.sessionlist_cat_data
        "chat" -> R.string.sessionlist_cat_chat
        "math" -> R.string.sessionlist_cat_math
        "translation" -> R.string.sessionlist_cat_translation
        "automation" -> R.string.sessionlist_cat_automation
        "education" -> R.string.sessionlist_cat_education
        "finance" -> R.string.sessionlist_cat_finance
        "legal" -> R.string.sessionlist_cat_legal
        "medical" -> R.string.sessionlist_cat_medical
        "health" -> R.string.sessionlist_cat_health
        "travel" -> R.string.sessionlist_cat_travel
        "food" -> R.string.sessionlist_cat_food
        "fitness" -> R.string.sessionlist_cat_fitness
        "shopping" -> R.string.sessionlist_cat_shopping
        "home" -> R.string.sessionlist_cat_home
        "pet" -> R.string.sessionlist_cat_pet
        "work" -> R.string.sessionlist_cat_work
        "mail" -> R.string.sessionlist_cat_mail
        "social" -> R.string.sessionlist_cat_social
        "productivity" -> R.string.sessionlist_cat_productivity
        "support" -> R.string.sessionlist_cat_support
        "checklist" -> R.string.sessionlist_cat_checklist
        "other" -> R.string.sessionlist_cat_other
        else -> null
    }
    return res?.let { stringResource(it) } ?: category
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SessionEditSheet(
    session: ChatSessionEntity,
    onDismiss: () -> Unit,
    onSave: (title: String, category: String?) -> Unit,
    // [T-android-sessionedit-regenerate-button] Regenerate-Title support,
    // matching iOS SessionEditSheet. `liveSession` is the DB-backed row that
    // updates when regeneration writes a new title/category; `isRegenerating`
    // drives the button's loading/disabled state; `onRegenerate` reuses the
    // existing SessionListViewModel.regenerateTitle logic. Defaults make the
    // button a no-op when a caller doesn't wire them up.
    liveSession: ChatSessionEntity = session,
    isRegenerating: Boolean = false,
    onRegenerate: () -> Unit = {},
) {
    var title by remember { mutableStateOf(session.title ?: "") }
    var selectedCategory by remember { mutableStateOf(session.category) }
    // The 32-glyph grid used to sit inline in this sheet, which forced the
    // sheet to a fixed 258dp scrolling window inside an otherwise 300dp panel.
    // It is a picker now: the sheet keeps three rows and the grid gets a page
    // of its own, so every glyph is visible without an invisible scroll area.
    var showingPicker by remember { mutableStateOf(false) }

    // [T-android-sessionedit-regenerate-button] When a regeneration run writes a
    // new title/category to the DB, `liveSession` updates — mirror those values
    // into the sheet's local edit state so the Title field and Category grid
    // refresh in place (iOS reads the fresh ChatStore session on completion).
    LaunchedEffect(liveSession.title, liveSession.category) {
        liveSession.title?.let { title = it }
        selectedCategory = liveSession.category
    }

    MinisBottomSheet(
        onDismissRequest = { if (showingPicker) showingPicker = false else onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        // One sheet, two pages: the picker replaces the edit content in place
        // rather than stacking a second ModalBottomSheet over the first — a
        // nested sheet cannot be dismissed with the same back gesture and
        // leaves two scrims behind it.
        if (showingPicker) {
            CategoryPickerSheet(
                selected = selectedCategory,
                onPick = { selectedCategory = it; showingPicker = false },
                onBack = { showingPicker = false },
            )
            return@MinisBottomSheet
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 14.dp),
        ) {
            // Sheet header. 17sp/600 — the same weight as the context-picker and
            // every other sheet in the app. The previous 20sp/700 made this one
            // sheet out-shout the content it was labelling, and its 30dp close
            // was the largest control on the page.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 16.dp, top = 0.dp, bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.sessionlist_edit_sheet_title),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.2).sp,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        AppIcons.Close,
                        contentDescription = stringResource(R.string.sessionlist_edit_cancel),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }

            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                // Title is edited in place inside one 56dp paper card: label and
                // value share the row, so the sheet reads as three lines (title,
                // icon, regenerate) plus Save. The old 11.5sp caption above a
                // 46dp filled box cost two extra baselines to say one word.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(
                            0.5.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f),
                            RoundedCornerShape(13.dp),
                        )
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.sessionlist_edit_title_label),
                        fontSize = 13.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                    )
                    Spacer(Modifier.width(12.dp))
                    BasicTextField(
                        value = title,
                        onValueChange = { title = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.onSurface),
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(Modifier.height(10.dp))

                // Icon row: current glyph, the word "图标", the chosen category
                // and a chevron. Tapping anywhere opens the picker — the 32-cell
                // grid no longer lives inside this sheet.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(
                            0.5.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f),
                            RoundedCornerShape(13.dp),
                        )
                        .clickable { showingPicker = true }
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = categoryStyle(selectedCategory?.lowercase()).icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        stringResource(R.string.sessionlist_edit_icon_label),
                        fontSize = 13.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = selectedCategory?.let { categoryLabel(it) }
                            ?: stringResource(R.string.sessionlist_icon_none),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        AppIcons.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                        modifier = Modifier.size(14.dp),
                    )
                }

                // Regenerate is a secondary row, not a full-width outlined
                // button: it acts on the title above it, so it sits under it at
                // 13.5sp with a 16dp glyph and no container — which leaves Save
                // as the sheet's only strong control.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = !isRegenerating, onClick = onRegenerate),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (isRegenerating) {
                        androidx.compose.material3.CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            stringResource(R.string.sessionlist_regenerating_title),
                            fontSize = 13.5.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                        )
                    } else {
                        Icon(
                            AppIcons.RotateCcw,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(9.dp))
                        Text(
                            stringResource(R.string.sessionlist_regenerate_title),
                            fontSize = 13.5.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                        )
                    }
                }

                Spacer(Modifier.height(20.dp))

                // v2 primary action: 52dp ink slab, cream label. Same weight as
                // the New-chat CTA so the sheet ends on the app's one strong
                // button instead of a teal text link at the top.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (ChatColors.isDark) Color(0xFFF5F1E7) else Color(0xFF15140F),
                        )
                        .clickable { onSave(title.ifBlank { "New Chat" }, selectedCategory) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.sessionlist_edit_save),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (ChatColors.isDark) Color(0xFF15140F) else Color(0xFFF7F5F0),
                    )
                }
            }
        }
    }
}
/**
 * The 32 scenario glyphs, on a page of their own.
 *
 * As a 258dp scroll window inside the edit sheet, half of these were below the
 * fold with nothing saying so, and each cell carried its own colour — sixteen
 * hues in a product that is otherwise warm paper and ink. Here the set is four
 * labelled blocks of eight that fit on one screen, drawn in ink only, and
 * selection is a single signal: a warm paper cell with one ink hairline, the
 * same construction as the cards, instead of the old colour wash + colour
 * border + corner check badge stacked in a 64dp square.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryPickerSheet(
    selected: String?,
    onPick: (String) -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 16.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.sessionlist_icon_picker_title),
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.2).sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    AppIcons.Close,
                    contentDescription = stringResource(R.string.sessionlist_edit_cancel),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                )
            }
        }

        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
        ) {
            iconGroups.forEach { (labelRes, chunk) ->
                Text(
                    stringResource(labelRes),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.6.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.padding(top = 14.dp, bottom = 8.dp),
                )
                chunk.chunked(4).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        row.forEach { cat ->
                            CategoryCell(
                                category = cat,
                                selected = selected?.equals(cat, ignoreCase = true) == true,
                                onClick = { onPick(cat) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

/** One glyph in the picker: 58dp cell, ink glyph, one-line caption. */
@Composable
private fun CategoryCell(
    category: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(12.dp)
    val ink = MaterialTheme.colorScheme.onSurface
    Box(
        modifier = modifier
            .height(58.dp)
            .clip(shape)
            .background(if (selected) ink.copy(alpha = 0.05f) else Color.Transparent)
            .then(
                if (selected) Modifier.border(0.9.dp, ink.copy(alpha = 0.3f), shape)
                else Modifier,
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = categoryStyle(category.lowercase()).icon,
                contentDescription = null,
                tint = if (selected) ink else ink.copy(alpha = 0.66f),
                modifier = Modifier.size(21.dp),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = categoryLabel(category),
                fontSize = 10.5.sp,
                maxLines = 1,
                color = if (selected) ink
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            )
        }
    }
}

// ─── Export Session ────────────────────────────────────────────────────────

/** [T-android-session-multi-export] Hand a finished export to the share sheet. */
private fun shareSessionExport(context: Context, result: com.openminis.app.share.SessionExporter.Result) {
    val mime = when {
        result.fileName.endsWith(".zip") -> "application/zip"
        result.format == com.openminis.app.share.SessionExporter.Format.JSON -> "application/json"
        else -> "text/plain"
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_SUBJECT, result.fileName.substringBeforeLast('.'))
        putExtra(Intent.EXTRA_STREAM, result.uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(
        Intent.createChooser(intent, context.getString(R.string.sessionlist_export))
            .apply { addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) },
    )
}

/**
 * [T-android-session-multi-export] What a multi-session export contains, before
 * it is shared — iOS shows the same summary (format, sessions, messages, time
 * range, attachments, size) for an export of several sessions.
 */
@Composable
private fun SessionExportSummaryDialog(
    result: com.openminis.app.share.SessionExporter.Result,
    onShare: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val s = result.summary
    val dateFmt = remember { java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT) }
    val rows = buildList {
        add(
            stringResource(R.string.export_summary_format) to stringResource(
                if (result.format == com.openminis.app.share.SessionExporter.Format.JSON) R.string.export_summary_format_value_json
                else R.string.export_summary_format_value_txt,
            ),
        )
        add(stringResource(R.string.export_summary_sessions) to result.sessionCount.toString())
        add(stringResource(R.string.export_summary_messages) to stringResource(R.string.export_summary_messages_value, s.totalMessages))
        if (s.earliest != null && s.latest != null) {
            add(
                stringResource(R.string.export_summary_timerange) to stringResource(
                    R.string.export_summary_timerange_value,
                    dateFmt.format(java.util.Date(s.earliest)),
                    dateFmt.format(java.util.Date(s.latest)),
                ),
            )
        }
        if (s.attachmentCount > 0) {
            add(stringResource(R.string.export_summary_attachments) to stringResource(R.string.export_summary_attachments_value, s.images, s.videos))
        }
        add(
            stringResource(R.string.export_summary_size) to stringResource(
                R.string.export_summary_size_value,
                android.text.format.Formatter.formatShortFileSize(context, result.fileSizeBytes),
            ),
        )
    }
    // [chats-v2-dialog] Same card language as MinisAlertDialog: 24dp warm card,
    // 17sp/600 title, 13.5sp rows, ink confirm. It stays a stock AlertDialog
    // only because the body is a key/value table, which MinisAlertDialog's
    // single-text slot cannot express.
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        title = {
            Text(
                text = stringResource(R.string.export_progress_done),
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                for ((label, value) in rows) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            label,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.5.sp,
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            value,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onShare) {
                Text(
                    stringResource(R.string.common_share),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (ChatColors.isDark) Color(0xFFF5F1E7) else Color(0xFF15140F),
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    stringResource(R.string.common_cancel),
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    )
}

/**
 * Long-chat export (T-export-optimize b443b54d, iOS sister c9d1087d).
 *
 * Pre-fix: this loaded every [MessageEntity] for the session at once,
 * built the whole JSON / TXT payload in memory, and shoved it into
 * [Intent.EXTRA_TEXT]. Hundreds of messages caused jank, "ghost" frames
 * and OOM crashes — see linked feedback.
 *
 * Now: hand off to [com.openminis.app.share.ChatExporter] which paginates
 * (50 rows / batch) on [kotlinx.coroutines.Dispatchers.IO], streams to a
 * staging file under `cacheDir/export-staging/`, then zips into
 * `cacheDir/shared/` and hands the resulting [android.net.Uri] to the
 * share sheet as a real file attachment. Peak memory stays bounded by
 * batch size regardless of session length.
 */
private fun exportSession(
    context: Context,
    session: ChatSessionEntity,
    chatRepository: ChatRepository,
    scope: kotlinx.coroutines.CoroutineScope,
    format: String,
) {
    scope.launch {
        try {
            val (uri, _) = com.openminis.app.share.ChatExporter.exportToZip(
                context = context,
                session = session,
                repository = chatRepository,
                format = format,
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/zip"
                putExtra(Intent.EXTRA_SUBJECT, session.title ?: "Conversation")
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(
                intent,
                context.getString(R.string.sessionlist_export),
            ).apply { addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            context.startActivity(chooser)
        } catch (t: Throwable) {
            android.widget.Toast.makeText(
                context,
                context.getString(R.string.export_progress_failed),
                android.widget.Toast.LENGTH_LONG,
            ).show()
        }
    }
}

// ─── Entry-layer redesign (2026-12) ─────────────────────────────────────────
// Header search field: 36dp pill under the 26sp title, replaces the floating
// search FAB. BasicTextField keeps it exact-height instead of Material's 56dp.

@Composable
private fun SessionSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(60)
        runCatching { focusRequester.requestFocus() }
        keyboard?.show()
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(start = 16.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(
                color = MaterialTheme.colorScheme.onSurface,
            ),
            modifier = Modifier
                .weight(1f)
                // [chats-v2-search] 44dp pill on the card fill instead of the
                // old 38dp 5%-ink wash — the wash was tuned for a grey list
                // and disappears on warm paper.
                .height(44.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .focusRequester(focusRequester)
                .padding(horizontal = 14.dp),
            decorationBox = { inner ->
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = AppIcons.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(9.dp))
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (query.isEmpty()) {
                            Text(
                                text = stringResource(R.string.search_chats_placeholder),
                                fontSize = 13.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        inner()
                    }
                    if (query.isNotEmpty()) {
                        Icon(
                            imageVector = AppIcons.Close,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(14.dp)
                                .clickable { onQueryChange("") },
                        )
                    }
                }
            },
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = stringResource(R.string.cancel),
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onDismiss)
                .padding(horizontal = 8.dp, vertical = 6.dp),
        )
    }
}

// Folder quick-jump chips: tap = scroll that folder's section to the top.

@Composable
private fun SessionFolderChips(
    folders: List<Pair<String, String>>,
    /** [T-android-chips-active-group] null = "All". */
    selectedId: String?,
    onJump: (String?) -> Unit,
    onCreateGroup: () -> Unit,
) {
    androidx.compose.foundation.lazy.LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        item(key = "__all__") {
            EntryChip(
                label = stringResource(R.string.sessionlist_all),
                selected = selectedId == null,
                onClick = { onJump(null) },
            )
        }
        folders.forEach { pair ->
            item(key = pair.first) {
                EntryChip(
                    label = pair.second,
                    selected = pair.first == selectedId,
                    onClick = { onJump(pair.first) },
                )
            }
        }
        item(key = "__new_group__") {
            NewGroupChip(onClick = onCreateGroup)
        }
    }
}

/**
 * [T-android-chip-new-group] The trailing "+" chip of the grouping row.
 *
 * Deliberately icon-only and on the same 30dp height as its neighbours so the
 * row still reads as one strip of controls; the accessible label carries the
 * meaning a glyph alone would lose.
 */
@Composable
private fun NewGroupChip(onClick: () -> Unit) {
    val label = stringResource(R.string.sessionlist_new_group)
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = AppIcons.Add,
            contentDescription = label,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun EntryChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.surface
            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.86f),
        )
    }
}

// Single new-chat FAB (was a pair of 56dp circles + drag-to-swap). The search
// entry moved into the header, so only one control is left at the bottom.

@Composable
private fun NewChatFab(
    onNewChat: () -> Unit,
    onNewChatWithGroup: (String) -> Unit,
    modelGroups: List<com.openminis.app.data.model.ModelGroup>,
    modifier: Modifier = Modifier,
) {
    var showGroupMenu by remember { mutableStateOf(false) }
    val topGroups = remember(modelGroups) { modelGroups.take(10) }
    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .height(58.dp)
                .shadow(8.dp, RoundedCornerShape(29.dp))
                .clip(RoundedCornerShape(29.dp))
                .background(minisFabColor())
                .combinedClickable(
                    onClick = onNewChat,
                    onLongClick = { if (topGroups.isNotEmpty()) showGroupMenu = true },
                )
                .padding(start = 16.dp, end = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // [chats-v2-dock] Warm CTA reads as the one primary action: ink on
            // beige instead of white on beige, which never cleared 3:1 contrast.
            Icon(
                imageVector = AppIcons.Add,
                contentDescription = null,
                tint = Color(0xFF3B3121),
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.sessionlist_new_chat),
                color = Color(0xFF3B3121),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        DropdownMenu(expanded = showGroupMenu, onDismissRequest = { showGroupMenu = false }) {
            topGroups.forEach { group ->
                DropdownMenuItem(
                    text = { Text(group.name) },
                    leadingIcon = { Icon(AppIcons.AddComment, contentDescription = null) },
                    onClick = {
                        showGroupMenu = false
                        onNewChatWithGroup(group.id)
                    },
                )
            }
        }
    }
}
