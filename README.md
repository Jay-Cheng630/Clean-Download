# Clean-Download

Windows x64 软件下载工具，支持搜索、安装包选择、SHA-256 校验及数字签名检查。下载后由用户决定是否启动厂商安装器。

![Clean-Download 0.1.3 运行界面](docs/images/clean-download-main.png)

## 下载与使用

在 [v0.1.3 发布页](https://github.com/Jay-Cheng630/Clean-Download/releases/tag/v0.1.3)下载 Windows x64 便携 ZIP 和同名 `.sha256` 文件。当前版本为预发行版（Pre-release）。

核对 SHA-256 后完整解压，运行 `Clean-Download.exe`，无需预装 Java。保留解压目录中的运行时和其他文件。

1. 输入软件 ID、名称、发布者或别名。
2. 选择架构、安装范围及 EXE/MSI 类型。
3. 点击“下载安装包”，选择目录，等待下载和验证。
4. 如需安装，点击“启动安装器”并确认。安装选项和结果由厂商安装器决定。

支持取消和失败后重试；重试从头下载。客户端面向 Intel/AMD x64 电脑，目录中的 ARM64/x86 选项指第三方安装包架构。

## 功能与限制

- 内置 20 款软件目录，支持中英文及别名搜索，提供官网、官方下载页和安装说明入口。
- 显示下载进度、SHA-256、签名及发布者结果；完整地址、哈希和清单信息可在“来源与校验详情”中查看。
- 验证失败时阻止启动；启动前再次检查文件，未签名文件需单独确认风险。不自动或静默安装。

目录来自固定提交的 WinGet 社区清单及人工维护的来源、发布者映射，并非实时更新；客户端不调用本机 `winget` 命令。部分条目可能因镜像未审核、发布者不匹配或系统信任状态被阻止，见[版本说明](docs/RELEASE-v0.1.3.zh-CN.md)。

哈希匹配和有效签名不保证文件没有恶意代码，社区清单也不是厂商安全认证。第三方安装器可能包含推广选项。启动器尚未代码签名，请勿关闭 Defender、SmartScreen 或 UAC。

尚未全面验证干净 Windows、全部 DPI 及企业策略。非 NTFS 目录可能无法保留必需的 Internet 来源标记。安全边界及漏洞反馈见 [SECURITY.md](SECURITY.md)。

## 构建

需要 JDK 17 和 Maven：

```powershell
mvn -B -ntp verify
java -jar target/cleanhub-0.1.3.jar
```

运行 JAR 时保留旁边的 `target/lib`。测试、目录维护及便携打包见[开发说明](docs/DEVELOPMENT.md)。

## 许可

项目特定代码采用 [MIT License](LICENSE)，版权署名 Jay-Cheng630。开发过程使用 GPT 和 Codex 辅助实现、测试及整理文档。
第三方依赖、WinGet 数据和 Java 运行时保留各自许可，见 [第三方声明](THIRD-PARTY-NOTICES.md)、`licenses/` 和包内 `runtime/legal/`。
运行时对应源码及构建信息见 [运行时源码说明](docs/RUNTIME-SOURCE.md)。
