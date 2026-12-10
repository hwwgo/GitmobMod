package com.gitmob.android.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.gitmob.android.auth.AccountInfo
import com.gitmob.android.auth.AuthType
import com.gitmob.android.auth.RootManager
import com.gitmob.android.auth.ThemeMode
import com.gitmob.android.auth.TokenStorage
import com.gitmob.android.ui.theme.*
import com.gitmob.android.util.LogManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.res.painterResource
import com.gitmob.android.R
import com.gitmob.android.BuildConfig
import androidx.compose.foundation.Image
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.NoAccounts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.Lifecycle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.gitmob.android.feature.upload.UploadSettings
import com.gitmob.android.ui.filepicker.FilePickerScreen
import com.gitmob.android.ui.filepicker.PickerMode
import com.gitmob.android.ui.theme.Coral
import com.gitmob.android.ui.theme.GmColors
import com.gitmob.android.ui.theme.Yellow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    tokenStorage: TokenStorage,
    currentTheme: ThemeMode,
    rootEnabled: Boolean,
    tabStepBackEnabled: Boolean,
    onThemeChange: (ThemeMode) -> Unit,
    onRootToggle: (Boolean) -> Unit,
    onTabStepBackToggle: (Boolean) -> Unit,
    onBack: () -> Unit,
    onLogout: (forceReauth: Boolean) -> Unit,
    onSwitchAccount: (com.gitmob.android.auth.AccountInfo) -> Unit = {},
    onAddAccount: () -> Unit = {},
) {
    val c = LocalGmColors.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val profile by tokenStorage.userProfile.collectAsState(initial = null)

    // 多账号
    val accountStore = remember { com.gitmob.android.auth.AccountStore(context) }
    val allAccounts by accountStore.accounts.collectAsState(initial = emptyList())
    val activeLogin by tokenStorage.userLogin.collectAsState(initial = null)
    val activeAccount = remember(allAccounts, activeLogin) {
        allAccounts.find { it.login == activeLogin }
    }

    var accountCardExpanded by remember { mutableStateOf(false) }

    var rootCheckMsg by remember { mutableStateOf<String?>(null) }
    var rootChecking by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showRevokeDialog by remember { mutableStateOf(false) }

    // Token显示相关
    var showTokenDialog by remember { mutableStateOf(false) }
    var toastMessage by remember { mutableStateOf<String?>(null) }
    val isTokenRevealed = activeAccount?.tokenRevealed ?: false

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            kotlinx.coroutines.delay(2500)
            toastMessage = null
        }
    }

    // 检测 MANAGE_EXTERNAL_STORAGE
    val hasAllFilesAccess = remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
                Environment.isExternalStorageManager()
            else true
        )
    }
    val storagePermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        hasAllFilesAccess.value =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
                Environment.isExternalStorageManager()
            else true
    }

    // 检测通知权限（Android 13+）
    val notificationManager = context.getSystemService(android.app.NotificationManager::class.java)
    val hasNotifPerm = remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
                notificationManager.areNotificationsEnabled()
            else true
        )
    }
    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPerm.value = granted
    }
    // 从设置页返回时刷新状态
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                hasNotifPerm.value = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
                    notificationManager.areNotificationsEnabled() else true
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    fun requestNotifPerm() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifPermLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        } else {
            // Android <13 直接跳设置
            context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            })
        }
    }

    fun requestAllFilesAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:${context.packageName}"))
            storagePermLauncher.launch(intent)
        }
    }

    fun handleRootToggle(enabled: Boolean) {
        if (!enabled) { onRootToggle(false); return }
        scope.launch {
            rootChecking = true
            val granted = RootManager.requestRoot()
            rootChecking = false
            if (granted) {
                onRootToggle(true)
                rootCheckMsg = "✓ Root 权限已授权"
                LogManager.i("Settings", "Root 权限授权成功")
            } else {
                rootCheckMsg = "⚠ 未获得 Root 权限，请确认设备已 Root 并授权"
                LogManager.w("Settings", "Root 授权失败")
            }
        }
    }

    if (showAbout) {
        AboutDialog(onDismiss = { showAbout = false })
    }

    Scaffold(
        containerColor = c.bgDeep,
        snackbarHost = {
            toastMessage?.let {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    Snackbar(
                        modifier = Modifier.padding(top = 80.dp, start = 16.dp, end = 16.dp),
                    ) {
                        Text(it)
                    }
                }
            }
        },
        topBar = {
            TopAppBar(
                title = { Text("设置", fontWeight = FontWeight.SemiBold, fontSize = 17.sp, color = c.textPrimary) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = c.textSecondary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = c.bgDeep),
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding).fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {

            // ── 账号 ──────────────────────────────────────────
            if (profile != null) {
                SLabel("账号", c)
                SCard(c) {
                    // ── 当前活跃账号（主卡片，点击展开/收起）──
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { accountCardExpanded = !accountCardExpanded }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        AsyncImage(
                            model = profile!!.third.let {
                                if (it.contains("?")) it else "$it?s=80"
                            },
                            contentDescription = null,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(c.bgItem),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    profile!!.first,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp, color = c.textPrimary,
                                )
                                if (activeAccount?.authType == AuthType.TOKEN) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        shape = RoundedCornerShape(4.dp),
                                    ) {
                                        Text(
                                            "Token",
                                            fontSize = 10.sp, fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                        }
                        // 展开/收起箭头（有多账号时才显示）
                        Icon(
                            if (accountCardExpanded) Icons.Default.ExpandLess
                            else Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = c.textTertiary,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    // ── 展开内容：其他账号 + 添加账号 ──
                    androidx.compose.animation.AnimatedVisibility(visible = accountCardExpanded) {
                        Column {
                            HorizontalDivider(color = c.border, thickness = 0.5.dp)

                            // 其他账号列表
                            val otherAccounts = allAccounts.filter { it.login != activeLogin }
                            if (otherAccounts.isNotEmpty()) {
                                otherAccounts.forEach { account ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                scope.launch {
                                                    accountStore.switchAccount(account.login)
                                                    tokenStorage.syncActiveAccount(account)
                                                    accountCardExpanded = false
                                                    onSwitchAccount(account)
                                                }
                                            }
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        AsyncImage(
                                            model = account.avatarUrl.let {
                                                if (it.contains("?")) it else "$it?s=80"
                                            },
                                            contentDescription = null,
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(c.bgItem),
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Text(
                                                    account.displayName,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = c.textPrimary,
                                                )
                                                if (account.authType == AuthType.TOKEN) {
                                                    Surface(
                                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                                        shape = RoundedCornerShape(4.dp),
                                                    ) {
                                                        Text(
                                                            "Token",
                                                            fontSize = 9.sp, fontWeight = FontWeight.Medium,
                                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                "@${account.login}",
                                                fontSize = 11.sp, color = c.textSecondary,
                                            )
                                        }
                                        Text(
                                            "切换",
                                            fontSize = 12.sp, color = Coral,
                                            fontWeight = FontWeight.Medium,
                                        )
                                    }
                                    HorizontalDivider(
                                        color = c.border, thickness = 0.5.dp,
                                        modifier = Modifier.padding(horizontal = 14.dp),
                                    )
                                }
                            }

                            // 添加账号按钮
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        accountCardExpanded = false
                                        onAddAccount()
                                    }
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .background(CoralDim, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Default.Add, null,
                                        tint = Coral, modifier = Modifier.size(20.dp),
                                    )
                                }
                                Text(
                                    "添加账号",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Coral,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(
                                    Icons.Default.ChevronRight, null,
                                    tint = c.textTertiary, modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }

            // ── 外观 ──────────────────────────────────────────
            SLabel("外观", c)
            SCard(c) {
                listOf(ThemeMode.LIGHT to "浅色模式", ThemeMode.DARK to "深色模式", ThemeMode.SYSTEM to "跟随系统")
                    .forEachIndexed { i, (mode, label) ->
                        SRow(
                            title = label,
                            trailing = {
                                if (currentTheme == mode)
                                    Icon(Icons.Default.Check, null, tint = Coral, modifier = Modifier.size(18.dp))
                            },
                            onClick = { onThemeChange(mode) }, c = c,
                        )
                        if (i < 2) SDivider(c)
                    }
            }

            // ── 上传设置（位于高级设置之上）─────────────────────
            UploadSettingsSection(c = c)

            // ── 高级 ──────────────────────────────────────────
            SLabel("高级", c)
            SCard(c) {

                // Root 开关
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SIconBox(
                        color = if (rootEnabled) Color(0x25FF6B00) else c.bgItem,
                        icon = Icons.Default.Security,
                        tint = if (rootEnabled) BlueColor else c.textTertiary,
                    )
                    Column(Modifier.weight(1f)) {
                        Text("Root 模式", fontSize = 15.sp, color = c.textPrimary, fontWeight = FontWeight.Medium)
                        Text(
                            if (rootEnabled) "已启用 · 可访问 /data /system 等目录"
                            else "允许访问受保护目录",
                            fontSize = 12.sp, color = c.textSecondary,
                        )
                    }
                    if (rootChecking) {
                        CircularProgressIndicator(color = BlueColor,
                            modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Switch(
                            checked = rootEnabled, onCheckedChange = ::handleRootToggle,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = BlueColor,
                                uncheckedThumbColor = c.textTertiary,
                                uncheckedTrackColor = c.bgItem,
                            ),
                        )
                    }
                }
                rootCheckMsg?.let { msg ->
                    LaunchedEffect(msg) { kotlinx.coroutines.delay(3000); rootCheckMsg = null }
                    Text(msg, fontSize = 12.sp,
                        color = if (msg.startsWith("✓")) Green else Yellow,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp))
                }

                SDivider(c)

                // 仓库详情Tab逐级返回开关
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SIconBox(
                        color = if (tabStepBackEnabled) BlueDim else c.bgItem,
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        tint = if (tabStepBackEnabled) BlueColor else c.textTertiary,
                    )
                    Column(Modifier.weight(1f)) {
                        Text("仓库详情Tab逐级返回", fontSize = 15.sp, color = c.textPrimary, fontWeight = FontWeight.Medium)
                        Text(
                            if (tabStepBackEnabled) "已启用 · 标签页按顺序逐级返回"
                            else "关闭 · 非文件Tab先返回文件Tab",
                            fontSize = 12.sp, color = c.textSecondary,
                        )
                    }
                    Switch(
                        checked = tabStepBackEnabled, onCheckedChange = onTabStepBackToggle,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = BlueColor,
                            uncheckedThumbColor = c.textTertiary,
                            uncheckedTrackColor = c.bgItem,
                        ),
                    )
                }

                SDivider(c)

                // 全部文件访问权限
                SRow(
                    title = "文件访问权限",
                    subtitle = if (hasAllFilesAccess.value) "已授权 · 可访问完整存储空间"
                               else "⚠ 未授权 · 部分目录可能无法读取",
                    subtitleColor = if (hasAllFilesAccess.value) Green else Yellow,
                    leadingIcon = {
                        SIconBox(
                            color = if (hasAllFilesAccess.value) GreenDim else YellowDim,
                            icon = Icons.Default.FolderOpen,
                            tint = if (hasAllFilesAccess.value) Green else Yellow,
                        )
                    },
                    trailing = {
                        if (!hasAllFilesAccess.value) {
                            Text("去授权", fontSize = 12.sp, color = Coral, fontWeight = FontWeight.SemiBold)
                        } else {
                            Icon(Icons.Default.CheckCircle, null, tint = Green, modifier = Modifier.size(18.dp))
                        }
                    },
                    onClick = { if (!hasAllFilesAccess.value) requestAllFilesAccess() },
                    c = c,
                )

                SDivider(c)

                // 通知权限（下载进度条通知）
                SRow(
                    title = "通知权限",
                    subtitle = if (hasNotifPerm.value) "已授权 · 下载时显示进度通知"
                               else "⚠ 未授权 · 无法显示下载进度通知",
                    subtitleColor = if (hasNotifPerm.value) Green else Yellow,
                    leadingIcon = {
                        SIconBox(
                            color = if (hasNotifPerm.value) GreenDim else YellowDim,
                            icon  = if (hasNotifPerm.value) Icons.Default.Notifications
                                    else Icons.Default.NotificationsOff,
                            tint  = if (hasNotifPerm.value) Green else Yellow,
                        )
                    },
                    trailing = {
                        if (!hasNotifPerm.value) {
                            Text("去授权", fontSize = 12.sp, color = Coral, fontWeight = FontWeight.SemiBold)
                        } else {
                            Icon(Icons.Default.CheckCircle, null, tint = Green, modifier = Modifier.size(18.dp))
                        }
                    },
                    onClick = { if (!hasNotifPerm.value) requestNotifPerm() },
                    c = c,
                )

                SDivider(c)

                // 安装未知应用权限
                val hasInstallPermission = remember { mutableStateOf(hasInstallPermission(context)) }
                val installPermLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult()
                ) {
                    hasInstallPermission.value = hasInstallPermission(context)
                }

                SRow(
                    title = "安装未知应用权限",
                    subtitle = if (hasInstallPermission.value) "已授权 · 可自动安装更新"
                               else "⚠ 未授权 · 下载后需手动安装",
                    subtitleColor = if (hasInstallPermission.value) Green else Yellow,
                    leadingIcon = {
                        SIconBox(
                            color = if (hasInstallPermission.value) GreenDim else YellowDim,
                            icon = Icons.Default.GetApp,
                            tint = if (hasInstallPermission.value) Green else Yellow,
                        )
                    },
                    trailing = {
                        if (!hasInstallPermission.value) {
                            Text("去授权", fontSize = 12.sp, color = Coral, fontWeight = FontWeight.SemiBold)
                        } else {
                            Icon(Icons.Default.CheckCircle, null, tint = Green, modifier = Modifier.size(18.dp))
                        }
                    },
                    onClick = { 
                        if (!hasInstallPermission.value) {
                            val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                                data = Uri.parse("package:${context.packageName}")
                            }
                            installPermLauncher.launch(intent)
                        }
                    },
                    c = c,
                )

            }

            // ── 账号操作 ──────────────────────────────────────
            SLabel("账号操作", c)
            SCard(c) {
                // 查看Token按钮（仅在未显示过时显示）
                if (!isTokenRevealed && activeLogin != null) {
                    SRow(
                        title = "查看Token",
                        subtitle = "查看并复制Token",
                        leadingIcon = {
                            SIconBox(
                                color = CoralDim,
                                icon = Icons.Default.Key,
                                tint = Coral
                            )
                        },
                        trailing = {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, null,
                                tint = c.textTertiary, modifier = Modifier.size(16.dp))
                        },
                        onClick = { showTokenDialog = true },
                        c = c
                    )
                    SDivider(c)
                }
                if (activeAccount?.authType == AuthType.TOKEN) {
                    // Token 账号：只显示移除账号
                    SRow(
                        title      = "移除账号",
                        subtitle   = "从本地移除该 Token 账号",
                        titleColor = RedColor,
                        leadingIcon = {
                            SIconBox(
                                color = androidx.compose.ui.graphics.Color(0x22F87171),
                                icon  = Icons.AutoMirrored.Filled.Logout,
                                tint  = RedColor,
                            )
                        },
                        onClick = { showLogoutDialog = true }, c = c,
                    )
                } else {
                    // OAuth 账号：显示退出登录和取消授权
                    SRow(
                        title      = "退出登录",
                        subtitle   = "撤销当前 Token，授权记录保留",
                        titleColor = RedColor,
                        leadingIcon = {
                            SIconBox(
                                color = androidx.compose.ui.graphics.Color(0x22F87171),
                                icon  = Icons.AutoMirrored.Filled.Logout,
                                tint  = RedColor,
                            )
                        },
                        onClick = { showLogoutDialog = true }, c = c,
                    )
                    HorizontalDivider(
                        color     = c.border,
                        thickness = 0.5.dp,
                        modifier  = Modifier.padding(horizontal = 12.dp),
                    )
                    SRow(
                        title      = "取消所有授权",
                        subtitle   = "彻底移除 GitMob 的 GitHub 授权",
                        titleColor = RedColor,
                        leadingIcon = {
                            SIconBox(
                                color = androidx.compose.ui.graphics.Color(0x22F87171),
                                icon  = Icons.Default.NoAccounts,
                                tint  = RedColor,
                            )
                        },
                        onClick = { showRevokeDialog = true }, c = c,
                    )
                }
            }

            // ── 退出登录确认弹窗 ──
            if (showLogoutDialog) {
                val isTokenAccount = activeAccount?.authType == AuthType.TOKEN
                AlertDialog(
                    onDismissRequest = { showLogoutDialog = false },
                    containerColor   = c.bgCard,
                    icon  = { Icon(Icons.AutoMirrored.Filled.Logout, null, tint = RedColor) },
                    title = { Text(if (isTokenAccount) "移除账号" else "退出登录", color = c.textPrimary, fontWeight = FontWeight.SemiBold) },
                    text  = {
                        Text(
                            if (isTokenAccount) "将从本地移除该 Token 账号。" 
                            else "将撤销当前 Token 并退出登录。\n\nGitHub 授权记录保留，下次可快速重新登录。",
                            fontSize = 14.sp, color = c.textSecondary, lineHeight = 22.sp,
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                showLogoutDialog = false
                                scope.launch {
                                    val token = tokenStorage.accessToken.first()
                                    // 只有 OAuth 账号才撤销服务端 token
                                    if (!isTokenAccount && !token.isNullOrBlank()) {
                                        com.gitmob.android.auth.OAuthManager.revokeToken(token)
                                    }
                                    val login = activeLogin
                                    if (login != null) {
                                        // 有已知登录账号：从账号列表移除，按剩余账号决策
                                        val remaining = accountStore.removeAccount(login)
                                        if (remaining.isNotEmpty()) {
                                            val next = remaining.first()
                                            tokenStorage.syncActiveAccount(next)
                                            com.gitmob.android.api.ApiClient.rebuild()
                                            onSwitchAccount(next)
                                        } else {
                                            tokenStorage.clearActiveAccount()
                                            onLogout(false)
                                        }
                                    } else {
                                        // activeLogin 为 null（首次登录未保存用户信息）
                                        // 仍需清除本地 token 并跳转登录页
                                        tokenStorage.clearActiveAccount()
                                        onLogout(false)
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = RedColor),
                        ) { Text(if (isTokenAccount) "移除" else "退出登录") }
                    },
                    dismissButton = {
                        TextButton(onClick = { showLogoutDialog = false }) {
                            Text("取消", color = c.textSecondary)
                        }
                    },
                )
            }

            // ── 取消所有授权确认弹窗 ──
            if (showRevokeDialog && activeAccount?.authType != AuthType.TOKEN) {
                AlertDialog(
                    onDismissRequest = { showRevokeDialog = false },
                    containerColor   = c.bgCard,
                    icon  = { Icon(Icons.Default.NoAccounts, null, tint = RedColor) },
                    title = { Text("取消授权", color = c.textPrimary, fontWeight = FontWeight.SemiBold) },
                    text  = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                "这将彻底删除 GitMob 在你的 GitHub 账号中的授权记录，包括所有关联 Token。",
                                fontSize = 14.sp, color = c.textSecondary, lineHeight = 22.sp,
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        androidx.compose.ui.graphics.Color(0x22F87171),
                                        RoundedCornerShape(8.dp),
                                    )
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Default.Warning, null,
                                    tint = RedColor, modifier = Modifier.size(16.dp))
                                Text("操作后需重新完整授权才能登录",
                                    fontSize = 12.sp, color = RedColor)
                            }
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                showRevokeDialog = false
                                scope.launch {
                                    val token = tokenStorage.accessToken.first()
                                    // 彻底删除 Grant（结果不影响本地清除流程）
                                    if (!token.isNullOrBlank()) {
                                        com.gitmob.android.auth.OAuthManager.deleteGrant(token)
                                    }
                                    val login = activeLogin
                                    if (login != null) {
                                        // 从账号列表移除，按剩余账号决策
                                        val remaining = accountStore.removeAccount(login)
                                        if (remaining.isNotEmpty()) {
                                            val next = remaining.first()
                                            tokenStorage.syncActiveAccount(next)
                                            com.gitmob.android.api.ApiClient.rebuild()
                                            onSwitchAccount(next)
                                        } else {
                                            tokenStorage.clearActiveAccount()
                                            onLogout(true)
                                        }
                                    } else {
                                        // activeLogin 为 null（登录信息不完整）
                                        // 仍需清除本地 token 并跳转登录页
                                        tokenStorage.clearActiveAccount()
                                        onLogout(true)
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = RedColor),
                        ) { Text("确认取消授权") }
                    },
                    dismissButton = {
                        TextButton(onClick = { showRevokeDialog = false }) {
                            Text("取消", color = c.textSecondary)
                        }
                    },
                )
            }

            // ── Token显示弹窗 ───────────────────────────────────
            if (showTokenDialog && activeLogin != null) {
                val token by tokenStorage.accessToken.collectAsState(initial = null)
                if (token != null) {
                    TokenRevealDialog(
                        token = token!!,
                        onConfirm = {
                            scope.launch {
                                accountStore.setTokenRevealed(activeLogin!!, true)
                            }
                            showTokenDialog = false
                        },
                        onDismiss = { showTokenDialog = false },
                        onTokenCopied = {
                            toastMessage = "已复制到剪贴板"
                        },
                    )
                }
            }

            // ── 关于 ──────────────────────────────────────────
            SLabel("关于", c)
            SCard(c) {
                SRow(
                    title = "关于 GitMob",
                    leadingIcon = { SIconBox(CoralDim, Icons.Default.Info, Coral) },
                    trailing = {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, null,
                            tint = c.textTertiary, modifier = Modifier.size(16.dp))
                    },
                    onClick = { showAbout = true }, c = c,
                )
            }

            Spacer(Modifier.height(8.dp))
            Text("GitMob v${BuildConfig.VERSION_NAME} · Apache 2.0",
                fontSize = 11.sp, color = c.textTertiary,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 8.dp))
        }
    }
}

// ─── Token显示弹窗 ─────────────────────────────────────────────────────────────
@Composable
fun TokenRevealDialog(
    token: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    onTokenCopied: () -> Unit,
) {
    val c = LocalGmColors.current
    val context = LocalContext.current
    var isHighlighted by remember { mutableStateOf(false) }

    fun copyToClipboard() {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("github_token", token)
        clipboard.setPrimaryClip(clip)
        isHighlighted = true
        onTokenCopied()
        kotlinx.coroutines.MainScope().launch {
            kotlinx.coroutines.delay(200)
            isHighlighted = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.bgCard,
        icon = { Icon(Icons.Default.Key, null, tint = Coral) },
        title = {
            Text("查看Token", color = c.textPrimary, fontWeight = FontWeight.SemiBold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0x22F87171), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Default.Warning,
                        null,
                        tint = RedColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            "此Token具有完整GitHub账号权限",
                            fontSize = 13.sp,
                            color = RedColor,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            "请勿截图或分享，关闭后不再显示",
                            fontSize = 12.sp,
                            color = c.textSecondary
                        )
                    }
                }

                // Token显示区域
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (isHighlighted) Coral.copy(alpha = 0.15f) else c.bgItem,
                            RoundedCornerShape(12.dp)
                        )
                        .clickable(onClick = { copyToClipboard() })
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        Icons.Default.ContentCopy,
                        null,
                        tint = c.textTertiary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        token,
                        fontSize = 13.sp,
                        color = c.textPrimary,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }

                Text(
                    "复制后粘贴到插件设置页面中",
                    fontSize = 12.sp,
                    color = c.textSecondary
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = Coral),
            ) {
                Text("我已复制，不再显示")
            }
        }
    )
}

// ─── 关于弹窗 ─────────────────────────────────────────────────────────────────
@Composable
fun AboutDialog(onDismiss: () -> Unit) {
    val c = LocalGmColors.current
    val context = LocalContext.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .background(c.bgCard, RoundedCornerShape(20.dp))
                .clip(RoundedCornerShape(20.dp))
                // 内容超出屏幕时整体滚动，避免底部「社区」等区块被裁掉后只剩空框
                .heightIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // App 图标（使用项目真实 PNG logo）
            Image(
                painter = painterResource(id = R.drawable.ic_brand_logo),
                contentDescription = "GitMob Logo",
                modifier = Modifier
                    .size(80.dp)
                    .clip(RoundedCornerShape(20.dp)),
                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
            )
            Text("GitMob", fontWeight = FontWeight.Bold, fontSize = 22.sp, color = c.textPrimary)
            // 版本号从 BuildConfig 动态读取
            Text("v${BuildConfig.VERSION_NAME}", fontSize = 13.sp, color = c.textTertiary)

            HorizontalDivider(color = c.border, thickness = 0.5.dp)

            // 开发者
            AboutSection(title = "开发者", c = c) {
                DeveloperRow(
                    login = "p2p3p",
                    displayName = "p2p3p",
                    avatarUrl = "https://avatars.githubusercontent.com/u/178497418?v=4&s=80",
                    onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW,
                            Uri.parse("https://github.com/p2p3p")))
                    }, c = c,
                )
            }

            HorizontalDivider(color = c.border, thickness = 0.5.dp)

            // 项目
            AboutSection(title = "项目", c = c) {
                AboutLinkRow(
                    icon = Icons.Default.Code,
                    label = "GitHub 仓库",
                    sub = "p2p3p/GitMob-Android · Apache 2.0",
                    url = "https://github.com/p2p3p/GitMob-Android",
                    context = context, c = c,
                )
            }

            HorizontalDivider(color = c.border, thickness = 0.5.dp)

            // 权限
            AboutSection(title = "权限", c = c) {
                AboutLinkRow(
                    icon = Icons.Default.Security,
                    label = "GitHub 授权管理",
                    sub = "查看、撤销 GitMob 对你账号的授权",
                    url = "https://github.com/settings/connections/applications/Ov23liP9mC2HXALHsFpk",
                    context = context, c = c,
                )
            }

            HorizontalDivider(color = c.border, thickness = 0.5.dp)

            // 社区
            AboutSection(title = "社区", c = c) {
                AboutLinkRow(
                    icon = Icons.AutoMirrored.Filled.Send,
                    label = "Telegram 群组",
                    sub = "t.me/MyResNav",
                    url = "https://t.me/MyResNav",
                    context = context, c = c,
                )
            }

            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                Text("关闭", color = Coral)
            }
        }
    }
}

@Composable
private fun AboutSection(title: String, c: GmColors, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title.uppercase(), fontSize = 10.sp, color = c.textTertiary,
            fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
        content()
    }
}

@Composable
private fun DeveloperRow(
    login: String, displayName: String, avatarUrl: String,
    onClick: () -> Unit, c: GmColors,
) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .background(c.bgItem, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AsyncImage(
            model = avatarUrl, contentDescription = null,
            modifier = Modifier.size(36.dp).clip(CircleShape).background(c.bgCard),
        )
        Column(Modifier.weight(1f)) {
            Text(displayName, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = c.textPrimary)
            Text("@$login", fontSize = 12.sp, color = c.textSecondary)
        }
        Icon(Icons.AutoMirrored.Filled.OpenInNew, null,
            tint = c.textTertiary, modifier = Modifier.size(14.dp))
    }
}

@Composable
private fun AboutLinkRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String, sub: String, url: String,
    context: android.content.Context, c: GmColors,
) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .background(c.bgItem, RoundedCornerShape(12.dp))
            .clickable { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, null, tint = c.textSecondary, modifier = Modifier.size(20.dp))
        Column(Modifier.weight(1f)) {
            Text(label, fontWeight = FontWeight.Medium, fontSize = 14.sp, color = c.textPrimary)
            Text(sub, fontSize = 11.sp, color = c.textTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.AutoMirrored.Filled.OpenInNew, null,
            tint = c.textTertiary, modifier = Modifier.size(14.dp))
    }
}

// ─── 通用子组件 ────────────────────────────────────────────────────────────────

@Composable
fun SLabel(text: String, c: GmColors) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        letterSpacing = 1.sp,
        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
    )
}

@Composable
fun SCard(c: GmColors, content: @Composable ColumnScope.() -> Unit) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 1.dp),
        content = content,
    )
}

@Composable
fun SDivider(c: GmColors) {
    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp),
        color = c.border, thickness = 0.5.dp)
}

@Composable
fun SRow(
    title: String,
    titleColor: Color? = null,
    subtitle: String? = null,
    subtitleColor: Color? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    c: GmColors,
) {
    val localC = LocalGmColors.current
    Row(
        modifier = Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        leadingIcon?.invoke()
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = titleColor ?: localC.textPrimary,
            )
            if (subtitle != null) Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = subtitleColor ?: localC.textSecondary,
            )
        }
        trailing?.invoke()
    }
}

@Composable
fun SIconBox(
    color: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
) {
    Box(
        modifier = Modifier.size(36.dp).background(color, RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
    }
}

/**
 * 检查是否有安装未知应用权限
 */
private fun hasInstallPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        context.packageManager.canRequestPackageInstalls()
    } else {
        true
    }
}

// ─── 原 UploadSettingsSection.kt ───────────────────────────────────────

/**
 * 设置 → 上传：
 * - 默认覆盖同名文件
 * - 默认删除缺失文件（勾选即删除）
 * - 镜像覆盖率阈值（50-100%，默认 80%）
 */
@Composable
fun UploadSettingsSection(c: GmColors) {
    val context = LocalContext.current
    var overwrite by remember { mutableStateOf(UploadSettings.defaultOverwrite(context)) }
    var missingChecked by remember { mutableStateOf(UploadSettings.defaultMissing(context)) }
    var threshold by remember { mutableStateOf(UploadSettings.mirrorThreshold(context)) }
    var startDir by remember { mutableStateOf(UploadSettings.pickerStartDir(context)) }
    var showDirPicker by remember { mutableStateOf(false) }

    SLabel("上传", c)
    SCard(c) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SIconBox(
                color = Coral.copy(alpha = 0.15f),
                icon = Icons.Default.CloudUpload,
                tint = Coral,
            )
            Column(Modifier.weight(1f)) {
                Text("默认覆盖同名文件", fontSize = 15.sp, color = c.textPrimary)
                Text(
                    "ZIP 导入时重名文件默认勾选「覆盖」",
                    fontSize = 12.sp, color = c.textSecondary,
                )
            }
            Switch(
                checked = overwrite,
                onCheckedChange = {
                    overwrite = it
                    UploadSettings.setDefaultOverwrite(context, it)
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = Coral,
                    uncheckedThumbColor = c.textTertiary,
                    uncheckedTrackColor = c.bgItem,
                ),
            )
        }

        SDivider(c)

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SIconBox(
                color = Coral.copy(alpha = 0.15f),
                icon = Icons.Default.Delete,
                tint = Coral,
            )
            Column(Modifier.weight(1f)) {
                Text("默认删除缺失文件", fontSize = 15.sp, color = c.textPrimary)
                Text(
                    "ZIP 导入时缺失文件默认勾选「删除文件」",
                    fontSize = 12.sp, color = c.textSecondary,
                )
            }
            Switch(
                checked = missingChecked,
                onCheckedChange = {
                    missingChecked = it
                    UploadSettings.setDefaultMissing(context, it)
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = Coral,
                    uncheckedThumbColor = c.textTertiary,
                    uncheckedTrackColor = c.bgItem,
                ),
            )
        }

        SDivider(c)

        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "镜像覆盖率阈值",
                    fontSize = 15.sp, color = c.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "$threshold%",
                    fontSize = 13.sp, color = Coral, fontWeight = FontWeight.SemiBold,
                )
            }
            Slider(
                value = threshold.toFloat(),
                onValueChange = { v ->
                    threshold = v.toInt()
                    UploadSettings.setMirrorThreshold(context, threshold)
                },
                valueRange = UploadSettings.MIN_THRESHOLD.toFloat()..UploadSettings.MAX_THRESHOLD.toFloat(),
                steps = 9,
                colors = SliderDefaults.colors(
                    thumbColor = Coral,
                    activeTrackColor = Coral,
                ),
            )
            Text(
                "zip 覆盖仓库文件低于该比例时，「与 zip 完全一致」开关会被禁用，防止误删",
                fontSize = 11.sp, color = c.textTertiary,
            )
        }

        SDivider(c)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showDirPicker = true }
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SIconBox(
                color = Yellow.copy(alpha = 0.15f),
                icon = Icons.Default.FolderOpen,
                tint = Yellow,
            )
            Column(Modifier.weight(1f)) {
                Text("文件选择默认目录", fontSize = 15.sp, color = c.textPrimary)
                Text(
                    startDir,
                    fontSize = 11.sp, color = c.textSecondary,
                    fontFamily = FontFamily.Monospace, maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text("更改", fontSize = 12.sp, color = Coral, fontWeight = FontWeight.SemiBold)
        }
    }

    if (showDirPicker) {
        Dialog(
            onDismissRequest = { showDirPicker = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnBackPress = true,
                dismissOnClickOutside = false,
            ),
        ) {
            FilePickerScreen(
                title = "选择文件选择器默认目录",
                mode = PickerMode.DIRECTORY,
                initialPath = startDir,
                rootEnabled = false,
                detectGitRepos = false,
                onConfirm = { dir, _ ->
                    UploadSettings.setPickerStartDir(context, dir)
                    startDir = dir
                    showDirPicker = false
                },
                onDismiss = { showDirPicker = false },
            )
        }
    }
}
