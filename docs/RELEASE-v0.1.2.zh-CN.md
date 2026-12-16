# Clean-Download v0.1.2

Windows x64 预发行版（Pre-release）。

## 变更

- 调整软件名称列宽，突出当前软件和版本。
- 将架构、安装包选择和下载按钮放在同一行，保持验证区高度，列表随窗口缩放。
- 改善键盘焦点、空选择提示、长名称提示及下载阶段文案。
- 整理界面初始化代码和项目文档。

下载与验证流程、软件目录、来源及发布者映射保持不变。继续使用 Java 17、Swing、Gson 2.11.0 和 Temurin 17.0.21.1+2。

## 下载与使用

在[发布页](https://github.com/Jay-Cheng630/Clean-Download/releases/tag/v0.1.2)下载 `Clean-Download-0.1.2-windows-x64.zip` 和同名 `.sha256` 文件。核对后完整解压，运行 `Clean-Download.exe`，无需预装 Java。

项目代码为 MIT，其他组件各用各自许可。GPT/Codex 辅助开发记录保留。运行时对应源码和构建信息见[运行时源码说明](RUNTIME-SOURCE.md)。

## 已知限制

Audacity 发布者不匹配、Inkscape 信任状态未知及未审核镜像仍会阻止启动；Inkscape ARM64 选项暂停。其他目录限制见 [v0.1.0 说明](RELEASE-v0.1.0.zh-CN.md)。

哈希匹配和有效签名不保证文件没有恶意代码。启动器尚未代码签名；干净 Windows、全部 DPI、多显示器、企业策略及 ARM64/x86 实机尚未全面验证。未执行第三方安装器。测试证据见[验证记录](VALIDATION.md)。
