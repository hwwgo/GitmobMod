package com.gitmob.android.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.gitmob.android.ui.theme.Coral

/**
 * 轻量下拉刷新容器。
 *
 * 与官方 [PullToRefreshBox] 的区别只在指示器：官方 Indicator 会在 composition 阶段读取
 * `distanceFraction`，滚动/下拉的每一帧都会触发一次小重组（十几个 composable + 一次画布重绘）。
 * 列表本身每帧已经在组合新 item，再叠加这层就很容易掉帧。
 *
 * 这里把手势仍交给官方 [PullToRefreshBox]（行为可靠），只把指示器换成用 [graphicsLayer]
 * 的 lambda 读取位移——读取发生在绘制阶段，只让这一小块图层失效，不触发重组。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GmPullToRefresh(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val state = rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        state = state,
        modifier = modifier,
        indicator = {
            GmRefreshIndicator(
                state = state,
                refreshing = isRefreshing,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        },
        content = content,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GmRefreshIndicator(
    state: PullToRefreshState,
    refreshing: Boolean,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val boxPx = with(density) { 40.dp.toPx() }
    val travelPx = with(density) { 64.dp.toPx() }

    Box(
        modifier = modifier
            .graphicsLayer {
                // 关键：这两行在绘制阶段执行，读取 snapshot state 只会让本图层重绘，
                // 不会把 GmRefreshIndicator 拉进重组
                val f = if (refreshing) 1f else state.distanceFraction
                translationY = travelPx * f - boxPx
                alpha = if (refreshing) 1f else ((f - 0.04f) * 4f).coerceIn(0f, 1f)
                val s = 0.6f + 0.4f * f.coerceIn(0f, 1f)
                scaleX = s
                scaleY = s
            }
            .size(40.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        if (refreshing) {
            CircularProgressIndicator(
                modifier = Modifier.fillMaxSize().padding(8.dp),
                strokeWidth = 2.dp,
                color = Coral,
            )
        } else {
            Icon(
                Icons.Default.ArrowDownward,
                contentDescription = null,
                tint = Coral,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
