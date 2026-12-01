# GitMob Mod（改版源码仓库）

这个仓库里的源码已经包含修改：重名默认覆盖、上传确认列表、清空仓库、zip 结构识别与镜像导入、
设置项、包名 `com.gitmobmod.android`、关闭内置更新检测。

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
- 安装包名是 `com.gitmobmod.android`，可与官方版共存；但两者都注册 `gitmob://` 登录回调，
  点登录会弹二选一，建议卸载官方版或用 PAT 登录。

## 目录说明

- 源码本身已经打好补丁；
- `patches/` 是同一套改动的补丁文件，仅用于以后“用新版上游源码覆盖本仓库”时由 CI 重新打补丁。
  当前源码已含补丁，CI 会自动跳过打补丁。
- 修改记录与上游基线见 `docs/MAINTENANCE.md`（如有）。

## 以后更新上游

1. 下载新版上游源码，覆盖本仓库里的上游文件（保留 `.github/workflows/build-patched.yml` 和 `patches/`）；
2. 推送；
3. CI 会先清掉上个版本遗留的 `app/.../feature/upload` 等新增文件，再用 `patches/` 重新打补丁并构建。

如果补丁阶段失败（上游改了锚点附近），CI 会变红并指出文件，不会产出坏包。
