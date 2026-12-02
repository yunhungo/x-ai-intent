<!--
@created 2026-12-01
@description 介绍 Android 使用方法、目标适配与构建方式。
@author yunhungo
-->
# 传书

在 Android 通知栏点一下聊天应用的图标，把当前屏幕的截图交给它。Tauri 2 承载 React 界面，截图和图片交接由 Android 原生层处理。

## 使用

1. 打开传书，开启常驻通知并授予通知权限。
2. 默认显示 DeepSeek、ChatGPT、Gemini、豆包。首页可换成千问、Kimi、智谱清言、腾讯元宝、文心、Claude、Grok 或 Perplexity，最多同时显示四个。
3. 回到想截图的页面，下拉通知栏，点目标图标。Android 11 及以上可以在「设置 → 无障碍截图」手动启用单张截图服务，省去每次截图前的屏幕共享授权。部分系统仍会确认跨应用跳转。
4. 有系统图片接收入口的版本可直接收图。没有接收入口时，选择「保存并打开」后从相册添加，也可以用系统分享。

截图以临时只读 URI 交接。传书的私有缓存最多保留 8 张截图，每张 1 小时后失效。只有主动点「保存并打开」才会写入相册。正式构建无需网络权限。

## 构建

需要 Node.js、Rust、Android SDK 36、Android NDK 和 Android Studio 随附 JDK。Android 应用目录已纳入仓库，首次构建无需重新运行 Android 初始化。

```sh
npm ci
npm run build
npm run tauri -- android build --apk --target aarch64
```

配置 `JAVA_HOME`、`ANDROID_HOME` 和 `NDK_HOME` 后再运行 Android 构建。输出位于 `src-tauri/gen/android/app/build/outputs/apk/`。安装前需要签名。默认 ARM64 构建支持使用较新 Android System WebView 的 Android 10 及以上设备。

## GitHub Release

将版本号更新到 `package.json`、`src-tauri/Cargo.toml`、`src-tauri/tauri.conf.json` 及对应锁文件后，推送对应的 `vX.Y.Z` 标签。GitHub Actions 会检查版本、构建 ARM64 APK，然后在独立任务中使用仓库密钥签名，将安装包和 SHA-256 校验文件上传到 [GitHub Releases](https://github.com/yunhungo/x-ai-intent/releases)。

已有标签可在 Actions 的 Android Release 工作流中手动重跑。

公开安装包使用传书的正式签名。已安装本地调试签名版本的设备需要卸载旧版后，才能改装公开版。

## 接入应用

在 Android 的 `ChatTargets.kt` 登记目标 ID、显示信息及包名，在 Android 清单的 `queries` 声明包可见性。传书按已安装版本提供的图片入口使用 `ACTION_SEND` 或 `ACTION_SEND_MULTIPLE`，以 `FileProvider` 限时授权读取。Gemini 使用 Google Gemini 独立客户端的接收入口。WebView 只访问偏好和目标状态。

- [Android MediaProjection](https://developer.android.com/media/grow/media-projection)
- [Android 分享二进制内容](https://developer.android.com/training/sharing/send#send-binary-content)
- [Tauri 移动桥接](https://v2.tauri.app/develop/plugins/develop-mobile/)
