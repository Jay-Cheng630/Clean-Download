# Clean-Download

面向 Windows x64 的免费、无广告软件下载工具。搜索软件，选择安装包，从已审核的渠道下载，查看哈希和签名结果，再决定是否启动安装器。

![Clean-Download 实际运行界面](docs/images/clean-download-main.jpg)

## 下载与使用

在 [v0.1.3 Pre-release](https://github.com/Jay-Cheng630/Clean-Download/releases/tag/v0.1.3) 下载 Windows x64 便携 ZIP 和同名 SHA-256 文件；其他版本见 [Releases](https://github.com/Jay-Cheng630/Clean-Download/releases)。

解压完整目录，运行 `Clean-Download.exe`，无需预装 Java 或 Maven。保留同目录中的运行时和其他文件。

1. 输入中文、英文名称或别名，选择软件。
2. 选择架构及安装包的范围、类型。
3. 点击“下载安装包”，选择保存目录，等待下载和验证。
4. 如需安装，点击“启动安装器”，阅读确认提示。安装过程和结果由厂商安装器负责。

支持取消和失败后重试；重试从头开始。x64 适用于 Intel/AMD 64 位电脑，ARM64 适用于 ARM 电脑。最终安装范围由厂商安装器决定。

## 功能与限制

- 搜索随包的 20 款软件目录，打开官网、官方下载页或安装说明。
- 明确选择架构、安装范围和 EXE/MSI，不自动选择或静默安装。
- 显示下载进度、SHA-256、数字签名及发布者结果。完整地址、哈希和清单提交在“来源与校验详情”中查看。
- 验证失败禁止启动；启动前重新检查文件，未签名文件需单独确认风险。

目录元数据来自固定提交的 WinGet 社区清单，并结合人工维护的渠道和发布者映射；目录非实时更新。链接失效或版本落后时，可使用官方页面。
部分软件可能因未审核镜像、签名身份不符或系统信任状态而被阻止，已知限制见 [版本说明](docs/RELEASE-v0.1.3.zh-CN.md)。验证阻断时请到官方页面核实。

**哈希一致和有效签名都不保证安装包没有恶意代码。** 参考哈希来自社区清单，并非厂商安全认证。第三方安装器可能包含推广选项，并适用独立许可。

启动器尚未代码签名。请核对来源和校验值，不关闭 Defender、SmartScreen 或 UAC。
当前未全面验证干净 Windows、全部 DPI、企业策略及 ARM64/x86 实机；非 NTFS 保存目录可能无法保留必需的 Internet 来源标记。
风险、漏洞反馈及网络信息见 [SECURITY.md](SECURITY.md)，实际测试与历史证据见 [验证记录](docs/VALIDATION.md)。

## 开发

Java 17、Swing、Maven；运行时依赖仅 Gson。

```powershell
mvn -B -ntp verify
java -jar target/cleanhub-0.1.3.jar
```

运行 JAR 需要 Java 17 和旁边的 `target/lib`。测试、目录维护和便携打包见 [开发说明](docs/DEVELOPMENT.md)。

## 许可证与开发记录

项目特定代码采用 [MIT License](LICENSE)，版权署名 Jay-Cheng630。开发过程使用 GPT 和 Codex 辅助实现、测试及整理文档。
第三方依赖、WinGet 数据和 Java 运行时保留各自许可，见 [第三方声明](THIRD-PARTY-NOTICES.md)、`licenses/` 和包内 `runtime/legal/`。
运行时对应源码及构建信息见 [运行时源码说明](docs/RUNTIME-SOURCE.md)。
