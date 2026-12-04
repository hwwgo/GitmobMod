@file:OptIn(ExperimentalMaterial3Api::class)
package com.gitmob.android.ui.home

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import coil3.compose.AsyncImage
import com.gitmob.android.api.GHOrg
import com.gitmob.android.api.GHRepo
import com.gitmob.android.api.GHUser
import com.gitmob.android.ui.common.GmDivider
import com.gitmob.android.ui.common.GmBadge
import com.gitmob.android.ui.common.LoadingBox
import com.gitmob.android.ui.theme.*
import com.gitmob.android.ui.update.UpdateDialog
import com.gitmob.android.GitMobApp
import com.gitmob.android.util.GmDownloadManager
import com.gitmob.android.util.LogManager
import com.gitmob.android.util.UpdateManager

@Composable
fun HomeScreen(
    onSearchClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onRepoClick: (String, String) -> Unit,
    onReposClick: () -> Unit,
    onOrgClick: (GHOrg, List<GHOrg>) -> Unit,
    onUserClick: (String) -> Unit,
    onBack: (() -> Unit)? = null,
    targetUserLogin: String? = null,
    onUserReposClick: (String) -> Unit = {},
    onUserOrgsClick: (String) -> Unit = {},
    vm: HomeViewModel = viewModel(),
) {
    val c = LocalGmColors.current
    val state by vm.state.collectAsState()
    val ctx = LocalContext.current

    LaunchedEffect(targetUserLogin) {
        LogManager.i("HomeScreen", "🎯 LaunchedEffect 触发! targetUserLogin=$targetUserLogin")
        if (targetUserLogin != null) {
            vm.loadUser(targetUserLogin)
        } else {
            vm.load()
        }
    }

    var showUpdateDialog by remember { mutableStateOf(false) }
    var latestRelease by remember { mutableStateOf<UpdateManager.Release?>(null) }
    val scope = rememberCoroutineScope()

    val app = ctx.applicationContext as GitMobApp
    val pendingUpdate by app.pendingUpdate.collectAsState(initial = null)

    fun downloadAndInstall(release: UpdateManager.Release) {
        val apkUrl = release.apkUrl ?: return
        LogManager.i("Home", "开始下载更新: ${release.tagName}")
        GmDownloadManager.download(
            ctx = ctx,
            url = apkUrl,
            filename = "gitmob-${release.tagName}.apk"
        )
    }

    LaunchedEffect(pendingUpdate) {
        if (targetUserLogin == null && pendingUpdate != null && UpdateManager.shouldShowUpdateDialog(ctx, pendingUpdate!!)) {
            LogManager.i("Home", "显示更新弹窗: ${pendingUpdate!!.tagName}")
            latestRelease = pendingUpdate
            showUpdateDialog = true
        }
    }

    if (showUpdateDialog && latestRelease != null) {
        UpdateDialog(
            release = latestRelease!!,
            onDismiss = {
                showUpdateDialog = false
                app.markUpdateShown()
            },
            onIgnore = {
                UpdateManager.ignoreVersion(ctx, latestRelease!!.tagName)
                showUpdateDialog = false
                app.markUpdateShown()
            },
            onUpdate = {
                showUpdateDialog = false
                app.markUpdateShown()
                downloadAndInstall(latestRelease!!)
            }
        )
    }

    Scaffold(
        containerColor = c.bgDeep,
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = c.textSecondary)
                        }
                    }
                },
                actions = {
                    if (state.isCurrentUser) {
                        IconButton(onClick = onSearchClick) {
                            Icon(Icons.Default.Search, "搜索", tint = c.textSecondary)
                        }
                        IconButton(onClick = {
                            val url = state.user?.htmlUrl ?: "https://github.com/${state.user?.login ?: ""}"
                            ctx.startActivity(Intent.createChooser(
                                Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, url) },
                                "分享 GitHub 主页",
                            ))
                        }) { Icon(Icons.Default.Share, "分享", tint = c.textSecondary) }
                        IconButton(onClick = onSettingsClick) {
                            Icon(Icons.Default.Settings, "设置", tint = c.textSecondary)
                        }
                    } else {
                        IconButton(onClick = onSearchClick) {
                            Icon(Icons.Default.Search, "搜索", tint = c.textSecondary)
                        }
                        IconButton(onClick = {
                            val url = state.user?.htmlUrl ?: "https://github.com/${state.user?.login ?: ""}"
                            ctx.startActivity(Intent.createChooser(
                                Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, url) },
                                "分享 GitHub 主页",
                            ))
                        }) { Icon(Icons.Default.Share, "分享", tint = c.textSecondary) }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = c.bgDeep),
            )
        },
    ) { paddingValues ->
        when {
            state.loading -> LoadingBox(Modifier.fillMaxSize().padding(paddingValues))
            state.error != null && state.user == null -> Box(
                Modifier.fillMaxSize().padding(paddingValues), contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("加载失败", color = c.textPrimary, fontSize = 16.sp)
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = {
                        if (targetUserLogin != null) {
                            vm.loadUser(targetUserLogin)
                        } else {
                            vm.load(forceRefresh = true)
                        }
                    }, colors = ButtonDefaults.buttonColors(containerColor = Coral)) {
                        Text("重试")
                    }
                }
            }
            else -> PullToRefreshBox(
                isRefreshing = state.refreshing,
                onRefresh = { vm.refresh(targetUserLogin) },
                modifier = Modifier.fillMaxSize().padding(paddingValues)
            ) {
                val lazyListState = rememberLazyListState()

                LazyColumn(modifier = Modifier.fillMaxSize(), state = lazyListState) {
                    // ── 用户资料 ──────────────────────────────────────────────────
                    item { state.user?.let { UserProfileSection(it, c, ctx, vm::showFollowers, vm::showFollowing) } }

                    // ── 统计入口 ──────────────────────────────────────────────────
                    item {
                        Spacer(Modifier.height(8.dp)); GmDivider(); Spacer(Modifier.height(4.dp))
                        StatsRow(
                            repoCount = state.repoCount, orgCount = state.orgCount, c = c,
                            onReposClick = if (state.isCurrentUser) {
                                onReposClick
                            } else {
                                { targetUserLogin?.let(onUserReposClick) ?: Unit }
                            },
                            onOrgsClick = if (state.isCurrentUser) {
                                { vm.showOrgPicker() }
                            } else {
                                { targetUserLogin?.let(onUserOrgsClick) ?: Unit }
                            },
                            isCurrentUser = state.isCurrentUser,
                        )
                        Spacer(Modifier.height(4.dp)); GmDivider()
                    }

                    // ── 置顶仓库 ──────────────────────────────────────────────────
                    if (state.pinnedRepos.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(16.dp))
                            SectionLabel("已置顶", Icons.Default.PushPin, c)
                            Spacer(Modifier.height(10.dp))
                        }
                        item {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                items(state.pinnedRepos) { repo ->
                                    PinnedRepoCard(repo, c) { onRepoClick(repo.owner.login, repo.name) }
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                            GmDivider()
                        }
                    }

                    item { Spacer(Modifier.height(32.dp)) }
                }
            }
        }
    }

    // ── 关注者列表弹窗 ─────────────────────────────────────────────────────────
    if (state.showFollowers) {
        ModalBottomSheet(
            onDismissRequest = { vm.hideFollowers() },
            containerColor = c.bgCard,
        ) {
            val followersListState = rememberLazyListState()
            val followersAtBottom = remember {
                derivedStateOf {
                    val last = followersListState.layoutInfo.visibleItemsInfo.lastOrNull()
                    last != null && last.index >= followersListState.layoutInfo.totalItemsCount - 3
                }
            }
            LaunchedEffect(followersAtBottom.value) {
                if (followersAtBottom.value && state.followersHasMore && !state.followersLoadingMore) {
                    vm.loadMoreFollowers()
                }
            }
            Text(
                "关注者",
                fontWeight = FontWeight.SemiBold, fontSize = 16.sp,
                color = c.textPrimary, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            )
            if (state.followersLoading) {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Coral)
                }
            } else if (state.followers.isEmpty()) {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text("暂无关注者", color = c.textTertiary, fontSize = 14.sp)
                }
            } else {
                LazyColumn(state = followersListState, modifier = Modifier.fillMaxWidth()) {
                    items(state.followers, key = { it.login }) { user ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { vm.hideFollowers(); onUserClick(user.login) }
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            AsyncImage(
                                model = user.avatarUrl?.let { if (it.contains("?")) "$it&s=60" else "$it?s=60" },
                                contentDescription = null,
                                modifier = Modifier.size(36.dp).clip(CircleShape).background(c.bgItem),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(user.name ?: user.login, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = c.textPrimary)
                                Text(user.login, fontSize = 12.sp, color = c.textTertiary)
                            }
                            Icon(Icons.Default.ChevronRight, null, tint = c.textTertiary, modifier = Modifier.size(18.dp))
                        }
                        GmDivider()
                    }
                    if (state.followersLoadingMore) {
                        item {
                            Box(Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Coral)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }

    // ── 关注列表弹窗 ──────────────────────────────────────────────────────────
    if (state.showFollowing) {
        ModalBottomSheet(
            onDismissRequest = { vm.hideFollowing() },
            containerColor = c.bgCard,
        ) {
            val followingListState = rememberLazyListState()
            val followingAtBottom = remember {
                derivedStateOf {
                    val last = followingListState.layoutInfo.visibleItemsInfo.lastOrNull()
                    last != null && last.index >= followingListState.layoutInfo.totalItemsCount - 3
                }
            }
            LaunchedEffect(followingAtBottom.value) {
                if (followingAtBottom.value && state.followingHasMore && !state.followingLoadingMore) {
                    vm.loadMoreFollowing()
                }
            }
            Text(
                "关注",
                fontWeight = FontWeight.SemiBold, fontSize = 16.sp,
                color = c.textPrimary, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            )
            if (state.followingLoading) {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Coral)
                }
            } else if (state.following.isEmpty()) {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text("暂无关注", color = c.textTertiary, fontSize = 14.sp)
                }
            } else {
                LazyColumn(state = followingListState, modifier = Modifier.fillMaxWidth()) {
                    items(state.following, key = { it.login }) { user ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { vm.hideFollowing(); onUserClick(user.login) }
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            AsyncImage(
                                model = user.avatarUrl?.let { if (it.contains("?")) "$it&s=60" else "$it?s=60" },
                                contentDescription = null,
                                modifier = Modifier.size(36.dp).clip(CircleShape).background(c.bgItem),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(user.name ?: user.login, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = c.textPrimary)
                                Text(user.login, fontSize = 12.sp, color = c.textTertiary)
                            }
                            Icon(Icons.Default.ChevronRight, null, tint = c.textTertiary, modifier = Modifier.size(18.dp))
                        }
                        GmDivider()
                    }
                    if (state.followingLoadingMore) {
                        item {
                            Box(Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Coral)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }

    // ── 组织选择弹窗 ──────────────────────────────────────────────────────────
    if (state.showOrgPicker) {
        ModalBottomSheet(
            onDismissRequest = { vm.hideOrgPicker() },
            containerColor = c.bgCard,
        ) {
            Text(
                "选择组织",
                fontWeight = FontWeight.SemiBold, fontSize = 16.sp,
                color = c.textPrimary, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            )
            if (state.orgs.isEmpty()) {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text("暂无组织", color = c.textTertiary, fontSize = 14.sp)
                }
            } else {
                state.orgs.forEach { org ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { vm.hideOrgPicker(); onOrgClick(org, state.orgs) }
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        AsyncImage(
                            model = org.avatarUrl?.let { if (it.contains("?")) "$it&s=60" else "$it?s=60" },
                            contentDescription = null,
                            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)).background(c.bgItem),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(org.login, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = c.textPrimary)
                            if (!org.description.isNullOrBlank()) {
                                Text(org.description, fontSize = 12.sp, color = c.textTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Icon(Icons.Default.ChevronRight, null, tint = c.textTertiary, modifier = Modifier.size(18.dp))
                    }
                    GmDivider()
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

// ─── 共用小组件 ───────────────────────────────────────────────────────────────
@Composable
private fun SectionLabel(title: String, icon: ImageVector, c: GmColors, inline: Boolean = false) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = if (!inline) Modifier.padding(horizontal = 16.dp) else Modifier,
    ) {
        Icon(icon, null, tint = c.textTertiary, modifier = Modifier.size(14.dp))
        Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.textSecondary)
    }
}

@Composable
private fun UserProfileSection(user: GHUser, c: GmColors, ctx: android.content.Context, onFollowersClick: () -> Unit, onFollowingClick: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = user.avatarUrl?.let { if (it.contains("?")) "$it&s=120" else "$it?s=120" },
                contentDescription = null,
                modifier = Modifier.size(72.dp).clip(CircleShape).background(c.bgItem).border(2.dp, c.border, CircleShape),
            )
            Spacer(Modifier.width(16.dp))
            Column {
                Text(user.name ?: user.login, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = c.textPrimary)
                Text(user.login, fontSize = 14.sp, color = c.textTertiary, fontFamily = FontFamily.Monospace)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${user.followers} 关注者", fontSize = 12.sp, color = Coral, fontWeight = FontWeight.Medium, modifier = Modifier.clickable { onFollowersClick() })
                    Text(" · ", fontSize = 12.sp, color = c.textTertiary)
                    Text("${user.following} 关注", fontSize = 12.sp, color = Coral, fontWeight = FontWeight.Medium, modifier = Modifier.clickable { onFollowingClick() })
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        if (!user.bio.isNullOrBlank()) {
            Text("\"${user.bio}\"", fontSize = 14.sp, color = c.textSecondary, lineHeight = 20.sp)
            Spacer(Modifier.height(10.dp))
        }
        buildList {
            if (!user.company.isNullOrBlank())         add(Triple(Icons.Default.Business,      user.company,          null as String?))
            if (!user.location.isNullOrBlank())        add(Triple(Icons.Default.LocationOn,    user.location,         null))
            if (!user.blog.isNullOrBlank())            add(Triple(Icons.Default.Link,          user.blog,             if (!user.blog.startsWith("http")) "https://${user.blog}" else user.blog))
            if (!user.twitterUsername.isNullOrBlank()) add(Triple(Icons.Default.AlternateEmail, "@${user.twitterUsername}", "https://twitter.com/${user.twitterUsername}"))
        }.forEach { (icon, label, url) ->
            Row(
                modifier = Modifier.fillMaxWidth()
                    .then(if (url != null) Modifier.clickable { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } else Modifier)
                    .padding(vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(icon, null, tint = c.textTertiary, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(8.dp))
                Text(label, fontSize = 13.sp, color = if (url != null) Coral else c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun StatsRow(
    repoCount: Int, orgCount: Int, c: GmColors,
    onReposClick: () -> Unit, onOrgsClick: (() -> Unit)?,
    isCurrentUser: Boolean,
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        StatItem(Icons.Default.Folder,   repoCount, "仓库", onReposClick, c)
        Box(Modifier.width(0.5.dp).height(52.dp).background(c.border))
        StatItem(Icons.Default.Business, orgCount,  "组织", onOrgsClick,  c)
    }
}

@Composable
private fun RowScope.StatItem(icon: ImageVector, count: Int, label: String, onClick: (() -> Unit)?, c: GmColors) {
    Column(
        modifier = Modifier.weight(1f)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, tint = if (onClick != null) Coral else c.textTertiary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(4.dp))
        Text(count.toString(), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = if (onClick != null) c.textPrimary else c.textTertiary)
        Text(label, fontSize = 11.sp, color = c.textTertiary)
    }
}

@Composable
private fun PinnedRepoCard(repo: GHRepo, c: GmColors, onClick: () -> Unit) {
    Column(
        modifier = Modifier.width(220.dp)
            .background(c.bgCard, RoundedCornerShape(12.dp))
            .border(0.5.dp, c.border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(if (repo.private) Icons.Default.Lock else Icons.Default.Folder, null, tint = c.textTertiary, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(5.dp))
            Text(repo.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Coral, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(5.dp))
        Text(repo.description ?: "暂无描述", fontSize = 12.sp, color = c.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 17.sp, modifier = Modifier.height(34.dp))
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            if (!repo.language.isNullOrBlank()) Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).background(Coral, CircleShape)); Spacer(Modifier.width(4.dp))
                Text(repo.language, fontSize = 11.sp, color = c.textTertiary, maxLines = 1)
            } else Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.StarBorder, null, tint = c.textTertiary, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(3.dp)); Text("${repo.stars}", fontSize = 11.sp, color = c.textTertiary)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Share, null, tint = c.textTertiary, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(3.dp)); Text("${repo.forks}", fontSize = 11.sp, color = c.textTertiary)
                }
            }
        }
    }
}
