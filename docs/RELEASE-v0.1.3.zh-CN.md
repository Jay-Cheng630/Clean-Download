# Clean-Download v0.1.3

Windows x64 预发行版（Pre-release）。

## 变更

- 更新窗口和 EXE 的黑橙下载图标，提供透明 PNG 及多尺寸 ICO。
- 下载与验证流程、20 款软件目录、66 个安装包选项及依赖版本保持不变。

## 下载与使用

在[发布页](https://github.com/Jay-Cheng630/Clean-Download/releases/tag/v0.1.3)下载 `Clean-Download-0.1.3-windows-x64.zip` 和同名 `.sha256` 文件。核对后完整解压，运行 `Clean-Download.exe`。内含 Temurin 17.0.21.1+2，无需预装 Java。

## 已知限制

图标深色部分在深色背景下对比度较低。Audacity 发布者不匹配、Inkscape 信任状态未知及未审核镜像仍会阻止启动；Inkscape ARM64 选项继续暂停。

哈希匹配和有效签名不保证文件没有恶意代码。启动器尚未代码签名，请勿关闭 Defender、SmartScreen 或 UAC。干净 Windows、全部 DPI、企业策略和非 NTFS 目录尚未全面验证；启动安装器不代表安装成功。

运行时对应源码及许可见[运行时源码说明](RUNTIME-SOURCE.md)，构建依赖公告与测试证据见[验证记录](VALIDATION.md)。
