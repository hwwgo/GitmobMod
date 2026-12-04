# 构建与发布说明

功能说明见 [README.md](README.md)，这里只放 CI / 出包相关的注意事项。

## 出 APK

- 推送到 `main` 会自动构建；
- 或者：**Actions → Build Patched APK → Run workflow**。

产物：本次 Run 页面底部的 **Artifacts → gitmobmod-apk**。

> ⚠️ 不要用仓库里的 "Build Debug"：它不会补 `chmod +x gradlew`，也没有固定签名，
> 网页上传会丢 `gradlew` 的可执行位，导致 `./gradlew: Permission denied`。

## 首次构建注意事项

- **Settings → Actions → General → Workflow permissions** 选 "Read and write permissions"。
  首次构建会生成固定签名证书并提交回仓库；不提交的话每次构建签名都不同，
  新 APK 无法覆盖安装旧 APK。
- 安装包名是 `com.gitmobmod.android`，可与官方版共存；但两者都注册了 `gitmob://` 登录回调，
  点登录会弹二选一，建议卸载官方版或用 PAT 登录。

## 三种仓库状态

- **源码已是改版（本仓库当前状态）**：workflow 跳过 `patches/` 直接编译；
- **源码是上游原版**：CI 按 `patches/` 顺序打补丁后再编译；
- 补丁阶段失败（上游改动了锚点附近）时 CI 会变红并指出文件，不会产出坏包。

## 更新上游

1. 下载新版上游源码，覆盖本仓库的上游文件（保留 `.github/workflows/build-patched.yml` 与 `patches/`）；
2. 推送；
3. CI 会先清理上个版本遗留的 overlay 文件，再重新打补丁并构建。
