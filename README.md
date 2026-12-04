# GitMob Mod

**Android 原生 GitHub 客户端**：仓库浏览、文件管理与批量上传、提交 / 分支 / 议题 / PR / Actions 全覆盖，纯客户端实现，不需要 Root 也能用。

> 本仓库是 [p2p3p/GitMob-Android](https://github.com/p2p3p/GitMob-Android) 的改版分支（包名 `com.gitmobmod.android`，可与官方版共存）。
> 界面已做过精简：**只有「仓库」和「设置」两个底部标签**，不包含星标收藏、收藏夹、本地 Git、调试面板等模块。

---

## 一、功能总览

| 模块 | 能力 |
|------|------|
| 登录 | OAuth 2.0 授权（Worker 中转）、Personal Access Token 登录、多账号切换 |
| 仓库列表 | 个人 / 组织仓库切换、类型与语言筛选、多种排序、下拉刷新、自动分页、创建仓库 |
| 仓库详情 | 文件、提交、分支、Actions、发行版、PR、Issues、讨论 八个标签页 |
| 文件管理 | 浏览、在线编辑、重命名、删除、文件历史、分享链接、新建文件 / 文件夹 / 符号链接 / 子模块 |
| 批量上传 | 选文件、选文件夹、导入 ZIP（差异预览、覆盖 / 镜像） |
| 搜索 | 仓库、代码、议题、PR、用户、组织 |
| 其他 | 个人主页、关注者 / 关注列表、文件选择器（普通 / Root）、浅色 / 深色主题 |

---

## 二、界面结构

底部只有两个标签：

- **仓库**：默认首页，展示当前账号（或所选组织）的仓库列表
- **设置**：账号、外观、上传、高级、账号操作

个人主页、仓库详情、搜索、创建仓库等页面以导航方式压栈打开。

---

## 三、登录与账号

### OAuth 登录

通过 Cloudflare Worker 中转换取 token，`client_secret` 不会写进 APK。授权完成后由 `gitmob://oauth?token=...` 深链回到 App。

### Token 登录

在登录页选择「使用 Token 登录」，粘贴 Personal Access Token 即可。建议权限：

- `repo` — 仓库读写
- `workflow` — Actions 工作流
- `user` — 用户信息
- `notifications` — 通知
- `delete_repo` — 删除仓库

App 会按前缀识别 Token 类型（`gho_` / `ghp_` / `github_pat_` / 无前缀），并在账号列表中标记 `Token` 徽章。

### 多账号

设置 → 账号卡片可展开，列出其他已登录账号并一键切换；「添加账号」进入登录页。Token 账号只提供「移除账号」，OAuth 账号另外提供「退出登录」与「取消授权」：

- **退出登录**：撤销当前 token，授权记录保留，下次可快速重新登录
- **取消授权**：删除 OAuth Grant，彻底清除授权

---

## 四、仓库列表

顶部显示当前账号（或组织）头像与名称：

- 点头像 → 在个人仓库与所属组织之间切换
- 点右上角 `+` → 创建仓库（可选私有 / 公开、初始化 README）
- 下拉刷新，滚到底部自动加载下一页

筛选与排序（列表上方工具条）：

- **类型**：全部、源码、复刻、镜像、私有、公开、已归档、模板
- **语言**：按仓库语言过滤（带语言色点）
- **排序**：最近推送、最近创建、名称、星标数（升降序）

卡片右侧 `⋮` 菜单：复制 HTTPS 地址、编辑信息、重命名、归档 / 取消归档、删除仓库。

---

## 五、仓库详情

顶部信息卡展示描述、Homepage、星标数（可查看星标用户列表）、复刻数（可查看复刻仓库列表）、语言、Topics、私有 / 已归档标记，下面是分支切换器和标签页。

### 1. 文件

- 目录逐级进入，面包屑返回上级
- 文件行右侧 `⋮`：重命名、删除、历史记录、分享
- 顶部工具栏：上传、分享当前路径、新建
- **新建**支持四种类型：普通文件、符号链接、Git 子模块、**文件夹**

> Git 本身不保存空目录，新建文件夹时会在其中生成 `.gitkeep` 占位文件，提交后目录即出现在仓库中。需要真实内容时，进入该文件夹再「新建 → 普通文件」即可。

### 2. 提交

提交历史列表，点击查看单个提交的文件级 diff，可按文件展开补丁。

### 3. 分支

分支列表、切换、新建、重命名、删除、设为默认分支。复刻仓库还会显示与上游的领先 / 落后提交，并支持同步。

### 4. 操作（GitHub Actions）

工作流列表与运行记录：

- 手动触发工作流（支持分支 / 标签选择与 `workflow_dispatch` 输入参数）
- 查看运行详情、Jobs 与逐步日志
- 重新运行、取消运行、删除运行记录
- 产物（Artifacts）：下载、删除、分享链接

### 5. 发行版

Release 列表与详情、更新日志（Markdown）、Asset 下载（带进度通知、自动处理重定向）。

### 6. PR / Issues / 讨论

- PR：列表（状态 / 标签 / 作者 / 排序筛选）、创建 PR、详情（合并、审核、评论、修改标题与描述、切换目标分支）
- Issues：按状态 / 标签 / 作者 / 排序筛选，支持创建议题（含 YAML 表单模板）、评论、开关
- 讨论：仓库讨论列表与详情

仓库右上角 `⋮` 菜单：重命名、编辑信息、分享、修改可见性、转移、归档 / 取消归档、订阅通知、删除仓库。

---

## 六、批量上传

文件标签页顶部「上传」可选择三种来源：

1. **选择文件** — 系统文件选择器多选
2. **选择文件夹** — 递归扫描目录，保留相对路径
3. **上传 ZIP** — 解析压缩包结构，自动识别根目录层级后导入

上传前会弹出确认面板，按 **新增 → 覆盖 → 删除 → 无变化** 的顺序列出差异，可逐项勾选；ZIP 还支持「镜像模式」（仓库中多余的文件会被删除，受覆盖率阈值保护）。上传过程显示进度，完成后自动刷新文件列表。

设置 → 上传可调整：默认覆盖同名文件、镜像覆盖率阈值、文件选择器默认打开目录。

---

## 七、搜索

个人主页右上角搜索入口，支持分类查看：全部、仓库、代码、议题、拉取请求、人员、组织，并保留最近搜索记录。搜索结果中的仓库、用户、组织都可直接点进详情页。

---

## 八、个人主页

- 头像、昵称、登录名、简介、公司、位置、博客、社交账号
- 关注者 / 关注列表（分页加载）
- 仓库数与组织数统计入口
- 置顶仓库横向列表
- 进入他人主页时可浏览其公开仓库与组织

---

## 九、文件选择器

内置文件选择器，普通权限与 Root 模式双通道：

- Root 模式需在设置中开启并授权 `su`，开启后可访问 `/data`、`/system` 等受保护目录
- 支持书签（常用目录一键跳转）
- 支持按名称 / 日期 / 大小 / 类型排序，可保存为默认排序
- 列表显示「修改时间 + 文件大小」，目录只显示时间
- 支持含空格与中文的路径

---

## 十、设置

| 分组 | 内容 |
|------|------|
| 账号 | 当前账号、切换账号、添加账号、Token 查看 |
| 外观 | 浅色 / 深色 / 跟随系统 |
| 上传 | 默认覆盖同名文件、镜像覆盖率阈值、选择器默认目录 |
| 高级 | Root 模式、仓库详情标签逐级返回、文件访问权限、通知权限、安装未知应用权限 |
| 账号操作 | 查看 Token、退出登录、取消授权、移除账号 |

「关于」页面展示版本号、开发者、项目仓库、授权管理与社区入口。

> 本改版关闭了内置更新检测（「检测更新」显示为已关闭），升级请直接安装新 APK 覆盖。

---

## 十一、构建

### GitHub Actions（推荐）

推送到 `main` 或手动运行 **Build Patched APK**，产物在该次 Run 页面底部 **Artifacts → gitmobmod-apk**。

首次构建需要仓库 Settings → Actions → General → Workflow permissions 选择 **Read and write permissions**（用于把生成的固定签名证书提交回仓库，保证后续 APK 可覆盖安装）。

### 本地构建

```bash
# 环境：JDK 17+、Android SDK 36
export OAUTH_CLIENT_ID="你的 Client ID"
export OAUTH_CALLBACK_URL="https://你的-worker-域名"
./gradlew assembleDebug
```

签名配置：

```bash
keytool -genkey -v -keystore signing/release-key.jks \
  -keyalg RSA -keysize 2048 -validity 36500 -alias xg
cp signing/signing.properties.example signing/signing.properties
```

### OAuth Worker

`deploy/cloudflare` 下是 Worker 源码：

```bash
cd deploy/cloudflare
npm install
npx wrangler secret put GITHUB_CLIENT_ID
npx wrangler secret put GITHUB_CLIENT_SECRET
wrangler deploy
```

Worker 路由：`/auth` 跳转授权、`/callback` 换取 token 并唤起 App、`/token` 撤销 token、`/grant` 删除授权、`/health` 健康检查。

---

## 十二、技术栈

| 类别 | 技术 |
|------|------|
| 语言 | Kotlin |
| UI | Jetpack Compose · Material 3 |
| 架构 | MVVM · Repository · Navigation Compose |
| 网络 | Retrofit · OkHttp · Gson |
| 图片 | Coil 3（支持 SVG） |
| Markdown | Flexmark |
| 存储 | EncryptedSharedPreferences · DataStore |
| 后端 | Cloudflare Workers（TypeScript） |
| 构建 | Gradle · AGP |

---

## 十三、目录结构（主要部分）

```
app/src/main/java/com/gitmob/android/
├── api/            # Retrofit 接口、模型、GraphQL 客户端
├── auth/           # OAuth、Token 登录、多账号、Root、加密存储
├── data/           # RepoRepository（缓存 / 增量刷新）、事件总线
├── feature/upload/ # 上传计划、执行器、ZIP 导入、确认面板
├── ui/
│   ├── home/       # 个人主页
│   ├── repos/      # 仓库列表、筛选排序
│   ├── repo/       # 仓库详情、文件、提交、分支、Actions、发行版、PR、Issues、讨论
│   ├── search/     # 全局搜索
│   ├── settings/   # 设置页与上传设置
│   ├── filepicker/ # 文件选择器
│   ├── create/     # 创建仓库
│   ├── login/      # 登录
│   ├── nav/        # 导航图
│   └── theme/      # 配色与主题
└── util/           # 下载、日志、崩溃捕获、网络监听、Markdown 等
```

---

## 十四、已知限制

- 无法在 Git 中保存真正的空目录，新建文件夹会附带 `.gitkeep`
- 卸载 App 不会自动撤销 OAuth 授权，需要到 GitHub 设置中手动撤销
- 本改版与官方版共用 `gitmob://` 登录回调，同时安装时点击登录会弹出应用选择
- 内置更新检测已关闭，需手动安装新版本

---

## 许可证

Apache License 2.0，详见 [LICENSE](LICENSE)。

## 致谢

- [Jetpack Compose](https://developer.android.com/jetpack/compose) · [Material 3](https://m3.material.io)
- [Cloudflare Workers](https://workers.cloudflare.com/)
- [Coil](https://coil-kt.github.io/coil/) · [Retrofit](https://square.github.io/retrofit/) · [OkHttp](https://square.github.io/okhttp/)
- [Flexmark](https://github.com/vsch/flexmark-java) · [Jackson](https://github.com/FasterXML/jackson)
- [GitHub Linguist](https://github.com/github-linguist/linguist)（语言颜色数据）

---

**GitMob Mod** — 手机上也能把 GitHub 仓库管明白。
