# CI 构建说明（GitHub Actions）

本仓库用 GitHub Actions 构建 Android Debug APK，不需要本地安装 Android SDK。

## 触发方式

- push 到 `master` / `main`
- 提交 Pull Request
- 手动：Actions → Android Build → Run workflow

## 下载 APK

1. 打开仓库 → **Actions** → 选择最近一次 **Android Build** 运行；
2. 页面底部 **Artifacts** → 下载 `app-debug-apk`（zip）；
3. 解压得到 `app-debug.apk`，传到手机安装（debug 自签名，允许“未知来源”即可）。

## 说明

- 首次构建约 10~20 分钟（下载 Gradle、AGP、linphone SDK AAR 等），之后有缓存约 3~6 分钟；
- `google-services.json` 不存在时，FCM / Crashlytics 会自动禁用，无需额外配置；
- 本工作流只出 debug 包；release 签名后续通过 GitHub Secrets（keystore base64 + 口令）接入；
- 无真机测试：安装与功能验证需手动进行；
- 本仓库基于 linphone-android（GPLv3），分发修改版需遵守 GPLv3（公开对应源码）。
