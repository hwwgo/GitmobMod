# GitMob Mod（改版源码仓库）

这个仓库里的源码包含以下修改：

- 上传入口拆分：**选择文件 / 选择文件夹走原版逻辑**；只有 **上传 ZIP 包** 走新逻辑
  （结构识别、差异导入、覆盖/镜像）；
- 文件选择器支持排序（名称/日期/大小/类型 + 升降序），可勾选「设为默认排序」；
  设置里可自定义选择器默认打开目录；ZIP 选择器为 radio 单选；
- 全局 **Material 3 蓝紫配色**（#6C5CE7），按钮/图标/指示统一为蓝紫色系；
- 新自适应桌面图标（渐变蓝紫 + 猫头/git 分支），登录页/关于页同步；
- 设置页 ElevatedCard、仓库列表 FAB/阴影卡片；
- 设置 → 上传：ZIP 默认覆盖、镜像阈值、文件选择默认目录；
- Actions 产物新增「分享」：分享 GitHub 产物页面链接，可直接粘贴到下载器/浏览器；
- **打开应用直接进入「仓库」**（已删除主页 Tab），底部 Tab 为 仓库 / 设置；
- **已移除「本地仓库」功能**（本地 Tab、导入/新建/克隆到本地、JGit 全部删除）；
- 原「远程」改名为「仓库」；
- 包名 `com.gitmobmod.android`，应用名 GitMob Mod，关闭内置更新检测。

## 出 APK

- 推送到 `main` 会自动构建；
- 或者：**Actions → Build Patched APK → Run workflow**。

产物：本次 Run 页面底部的 **Artifacts → gitmobmod-apk**。

> ⚠️ 不要用仓库里的 “Build Debug”：它不会补 `chmod +x gradlew`，也没有固定签名，
> 网页上传会丢 `gradlew` 的可执行位，导致 `./gradlew: Permission denied`。

## 首次构建注意事项

- **Settings → Actions → General → Workflow permissions** 选 “Read and write permissions”。
  首次构建会生成固定签名证书 `signing/personal.jks` 并提交回仓库；不提交的话每次构建签名都不同，
  新 APK 无法覆盖安装旧 APK。
- 安装包名是 `com.gitmobmod.android`，可与官方版共存；但两者都注册了 `gitmob://` 登录回调，
  点登录会弹二选一，建议卸载官方版或用 PAT 登录。

## 两种仓库状态都支持

- **源码已经是新版（本 zip）**：workflow 直接编译；
- **源码是旧版补丁（底部还有“本地”Tab）**：只要把 `patches/0004-remove-local-repo.patch`
  和本 workflow 传上去，CI 会自动应用 0004 升级；
- **源码是原版上游**：CI 会按 0001→0004 全量打补丁。

## 以后更新上游

1. 下载新版上游源码，覆盖本仓库里的上游文件（保留 `.github/workflows/build-patched.yml` 和 `patches/`）；
2. 推送；
3. CI 会先清掉上个版本遗留的 overlay 文件，再用 `patches/` 重新打补丁并构建。

如果补丁阶段失败（上游改了锚点附近），CI 会变红并指出文件，不会产出坏包。
