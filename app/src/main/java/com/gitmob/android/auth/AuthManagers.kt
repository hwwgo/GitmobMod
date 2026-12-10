package com.gitmob.android.auth

import com.gitmob.android.api.ApiClient
import com.gitmob.android.api.GHUser
import com.gitmob.android.util.LogManager
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.Request
import android.content.Context
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import com.gitmob.android.BuildConfig
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * Token 登录验证结果
 */
sealed class TokenLoginResult {
    /** 验证成功 */
    data class Success(
        val login: String,
        val name: String,
        val email: String,
        val avatarUrl: String,
    ) : TokenLoginResult()

    /** 验证失败 */
    data class Failure(val message: String) : TokenLoginResult()

    /** 权限不全 */
    data class InsufficientScopes(val missingScopes: List<String>) : TokenLoginResult()
}

/**
 * Token 登录管理器
 *
 * 功能：
 * - 验证 Token 有效性
 * - 检查权限范围
 * - 获取用户信息
 */
object TokenLoginManager {

    private const val TAG = "TokenLoginManager"

    /** 必须的权限列表 */
    private val REQUIRED_SCOPES = listOf(
        "delete_repo",
        "notifications",
        "repo",
        "user",
        "workflow"
    )

    private val gson = Gson()

    /**
     * 验证 Token 并获取用户信息
     *
     * @param token GitHub Personal Access Token
     * @return 验证结果
     */
    suspend fun verifyToken(token: String): TokenLoginResult = withContext(Dispatchers.IO) {
        val context = com.gitmob.android.GitMobApp.instance
        val tokenStorage = TokenStorage(context)
        val originalToken: String? = tokenStorage.accessToken.first()
        
        try {
            LogManager.d(TAG, "开始验证 Token...")
            LogManager.d(TAG, "Token 前缀: ${token.take(20)}...")
            LogManager.d(TAG, "当前 TokenStorage token: ${originalToken?.take(20)}...")
            
            // 使用 rawHttpClient 直接请求，避免 ApiClient 的 401 拦截器影响
            val client = ApiClient.rawHttpClient()
            val request = Request.Builder()
                .url("https://api.github.com/user")
                .addHeader("Authorization", "Bearer $token")
                .addHeader("Accept", "application/vnd.github+json")
                .addHeader("X-GitHub-Api-Version", "2026-03-10")
                .build()

            LogManager.d(TAG, "发送请求到 GitHub API...")
            val response = client.newCall(request).execute()
            LogManager.d(TAG, "收到响应: HTTP ${response.code}")
            
            // 检查响应状态
            if (!response.isSuccessful) {
                LogManager.e(TAG, "Token 验证失败: HTTP ${response.code}")
                val errorBody = response.body?.string()
                LogManager.e(TAG, "错误响应内容: $errorBody")
                return@withContext when (response.code) {
                    401 -> TokenLoginResult.Failure("Token 无效、已过期或已被撤销")
                    else -> TokenLoginResult.Failure("验证失败: HTTP ${response.code}")
                }
            }

            // 检查权限范围
            val scopesHeader = response.header("x-oauth-scopes")
            LogManager.d(TAG, "x-oauth-scopes: $scopesHeader")
            
            val missingScopes = checkScopes(scopesHeader)
            if (missingScopes.isNotEmpty()) {
                LogManager.w(TAG, "权限不全，缺少: $missingScopes")
                return@withContext TokenLoginResult.InsufficientScopes(missingScopes)
            }

            // 解析用户信息
            val responseBody = response.body?.string() ?: return@withContext TokenLoginResult.Failure("无法获取用户信息")
            val user = gson.fromJson(responseBody, GHUser::class.java)
            LogManager.d(TAG, "Token 验证成功，用户: ${user.login}")

            TokenLoginResult.Success(
                login = user.login,
                name = user.name ?: user.login,
                email = user.email ?: "${user.login}@users.noreply.github.com",
                avatarUrl = user.avatarUrl ?: ""
            )
        } catch (e: Exception) {
            LogManager.e(TAG, "Token 验证异常", e)
            TokenLoginResult.Failure("验证失败: ${e.message}")
        } finally {
            // 恢复原来的 token（如果需要的话，但这里我们只是验证，不应该修改当前状态）
            // 注意：因为我们使用 rawHttpClient，所以不需要重建 ApiClient
            // 保持原样即可
        }
    }

    /**
     * 检查权限是否完整
     *
     * @param scopesHeader x-oauth-scopes 响应头内容
     * @return 缺失的权限列表
     */
    private fun checkScopes(scopesHeader: String?): List<String> {
        if (scopesHeader.isNullOrBlank()) {
            return REQUIRED_SCOPES
        }

        val scopes = scopesHeader.split(",").map { it.trim() }
        return REQUIRED_SCOPES.filter { required ->
            !scopes.any { scope -> scope == required || scope.startsWith("$required:") }
        }
    }
}

// ─── 原 OAuthManager.kt ───────────────────────────────────────

object OAuthManager {

    private const val GITHUB_AUTHORIZE_URL = "https://github.com/login/oauth/authorize"
    private const val SCOPES = "repo,user,delete_repo,workflow,notifications,admin.org"

    // Worker 基础 URL（去掉 /callback 后缀），所有 token/grant 操作走 Worker
    private val WORKER_BASE: String
        get() = BuildConfig.OAUTH_REDIRECT_URI
            .removeSuffix("/callback")
            .trimEnd('/')

    // 专用裸 OkHttp 客户端，不带 GitHub token 拦截器
    private val workerClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    /**
     * 启动 GitHub OAuth 授权页面。
     *
     * @param forceReauth true = 追加 prompt=consent，强制弹出授权确认页
     *                    （退出登录后重新授权场景）
     */
    fun launchOAuth(context: Context, forceReauth: Boolean = false) {
        val uri = Uri.parse(GITHUB_AUTHORIZE_URL).buildUpon()
            .appendQueryParameter("client_id",    BuildConfig.GITHUB_CLIENT_ID)
            .appendQueryParameter("redirect_uri", BuildConfig.OAUTH_REDIRECT_URI)
            .appendQueryParameter("scope",        SCOPES)
            .appendQueryParameter("state",        (1..16).map { ('a'..'z').random() }.joinToString(""))
            .apply { if (forceReauth) appendQueryParameter("prompt", "consent") }
            .build()
        CustomTabsIntent.Builder().setShowTitle(true).build().launchUrl(context, uri)
    }

    /**
     * 撤销 Token（DELETE Worker /token）。
     *
     * 仅使当前 access_token 失效，授权 Grant 记录保留。
     * GitHub Settings → Applications 仍可见 GitMob，
     * 下次授权可跳过选权限直接获取新 token。
     *
     * 适用于：普通退出登录。
     */
    suspend fun revokeToken(token: String): Boolean = workerDelete("/token", token)

    /**
     * 删除授权 Grant（DELETE Worker /grant）。
     *
     * 彻底移除 GitMob 在 GitHub 账号的所有 OAuth 授权（含全部关联 token）。
     * 用户在 GitHub Settings → Applications 中将看不到 GitMob，
     * 下次需重新完整授权。
     *
     * 适用于：彻底注销/取消所有授权。
     */
    suspend fun deleteGrant(token: String): Boolean = workerDelete("/grant", token)

    // ── 内部 ────────────────────────────────────────────────────────
    private suspend fun workerDelete(path: String, token: String): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val req = Request.Builder()
                    .url("$WORKER_BASE$path")
                    .delete("{}".toRequestBody("application/json".toMediaType()))
                    .header("Authorization", "Bearer $token")
                    .build()
                workerClient.newCall(req).execute().use { it.isSuccessful }
            } catch (_: Exception) {
                false
            }
        }
}
