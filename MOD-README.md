# 构建与发布说明

功能说明见 [README.md](README.md)，这里只放 CI / 出包相关的注意事项。

## 出 APK

- 推送到 `main` 会自动构建；
- 或者：**Actions → Build APK → Run workflow**。

产物：本次 Run 页面底部的 **Artifacts → gitmobmod-apk**。

> ⚠️ 仓库只保留 `build-apk.yml` 一个 workflow。它第一步会补 `chmod +x gradlew`——
> 网页上传会丢 `gradlew` 的可执行位，少了这一步会报 `./gradlew: Permission denied`。

## 构建变体

| 命令 | 产物 | 用途 |
|---|---|---|
| `./gradlew assembleDebug` | `app-debug.apk` | 日常安装 / CI 产物。`debuggable=false`，ART 走 AOT/JIT，列表滚动流畅 |
| `./gradlew assembleDev` | `app-dev.apk` | 只有需要断点调试时用，保留了 `debuggable=true`，会明显变慢 |
| `./gradlew assembleRelease` | `app-release.apk` | 正式发布，开启 R8 + 资源压缩，体积最小 |

三个变体包名都是 `com.gitmobmod.android`，签名都用 `signing/personal.jks`，互相可以直接覆盖安装。

## 首次构建注意事项

- **Settings → Actions → General → Workflow permissions** 选 "Read and write permissions"。
  首次构建会生成固定签名证书并提交回仓库；不提交的话每次构建签名都不同，
  新 APK 无法覆盖安装旧 APK。
- 安装包名是 `com.gitmobmod.android`，可与官方版共存；但两者都注册了 `gitmob://` 登录回调，
  点登录会弹二选一，建议卸载官方版或用 PAT 登录。

## 仓库状态

源码就是最终版本，CI 直接编译，没有任何预处理步骤。

## 更新上游

1. 下载新版上游源码，覆盖本仓库的上游文件（保留 `.github/workflows/build-apk.yml`、`app/src` 里改过的文件、`app/build.gradle.kts`）；
2. 推送；
3. CI 直接编译，失败时会在日志里指出具体文件。
