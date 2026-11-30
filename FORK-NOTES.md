# Fork 说明（SIP 外线电话 UI 改版）

本仓库 fork 自 [BelledonneCommunications/linphone-android](https://github.com/BelledonneCommunications/linphone-android)
（GPLv3；上游主仓：https://gitlab.linphone.org/BC/public/linphone-android）。

## 用途

- 基于 linphone-android 做「只打外线电话」的界面改版（设计稿 75 屏，见内部设计仓库/文档）。
- 当前阶段：仅用于个人测试，包名暂保留 `org.linphone`。
- 不包含视频、会议、群聊、多路通话、横屏平板、WireGuard（二期）等范围外功能。

## 已包含的改动

- `.github/workflows/android.yml`：GitHub Actions 构建 debug APK（JDK 21 + Android SDK，产物上传为 Artifact）。
- `CI-构建说明.md`：CI 使用说明。

## 许可与商标

- 代码遵循 **GPLv3**（见 `LICENSE.txt`）；分发修改版需按 GPLv3 提供对应源码。
- Linphone 名称与 Logo 不在 GPL 授权范围内；对外发布前需改名换标，保留版权声明。
