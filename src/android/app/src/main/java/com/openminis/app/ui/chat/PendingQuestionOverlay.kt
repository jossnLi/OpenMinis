package com.openminis.app.ui.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.openminis.app.agent.userask.UserAskCenter
import com.openminis.app.agent.userask.UserAskState
import com.openminis.app.ui.navigation.Routes
import com.openminis.app.ui.theme.AppIcons

/**
 * In-chat pill that jumps straight to pending UserAsk question cards in the current session.
 */
@Composable
fun PendingQuestionJumpPill(
    sessionId: String,
    onJumpToAsk: (toolCallId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val asks by UserAskCenter.asks.collectAsState()
    val pending = remember(asks, sessionId) {
        asks.values
            .filter { it.sessionId == sessionId && it.state == UserAskState.PENDING }
            .sortedBy { it.createdAtMs }
    }
    var cycleIdx by remember(pending.size) { mutableIntStateOf(0) }

    AnimatedVisibility(
        visible = pending.isNotEmpty(),
        enter = fadeIn() + slideInVertically { -it / 2 },
        exit = fadeOut() + slideOutVertically { -it / 2 },
        modifier = modifier,
    ) {
        val count = pending.size
        val target = pending.getOrNull(cycleIdx % count.coerceAtLeast(1)) ?: return@AnimatedVisibility
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f),
            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            shadowElevation = 4.dp,
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .clickable {
                    onJumpToAsk(target.toolCallId)
                    if (count > 1) cycleIdx = (cycleIdx + 1) % count
                },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = AppIcons.HelpOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = if (count > 1) "有 $count 个待确认问题 · 点击跳转" else "有待确认问题 · 点击跳转",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
    }
}

/**
 * Root-level banner alerting the user when another chat session has an unanswered UserAsk card.
 */
@Composable
fun CrossChatPendingAskBannerHost(
    navController: NavHostController,
) {
    val asks by UserAskCenter.asks.collectAsState()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentSessionId = remember(backStackEntry) {
        val route = backStackEntry?.destination?.route
        if (route?.startsWith("chat/") == true) {
            backStackEntry?.arguments?.getString("sessionId")
        } else {
            null
        }
    }
    var dismissedIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    val otherAsk = remember(asks, currentSessionId, dismissedIds) {
        asks.values
            .filter {
                it.state == UserAskState.PENDING &&
                    it.sessionId.isNotBlank() &&
                    it.sessionId != currentSessionId &&
                    it.requestId !in dismissedIds
            }
            .maxByOrNull { it.createdAtMs }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = otherAsk != null,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            val ask = otherAsk ?: return@AnimatedVisibility
            val summary = ask.questions.firstOrNull()?.question?.takeIf { it.isNotBlank() }
                ?: "另一个对话正在等待你的确认"
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable {
                        navController.navigate(Routes.chat(ask.sessionId))
                    },
            ) {
                Row(
                    modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = AppIcons.HelpOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "其他对话有待确认问题",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = "前往",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                    IconButton(
                        onClick = { dismissedIds = dismissedIds + ask.requestId },
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = AppIcons.Close,
                            contentDescription = "关闭",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}
