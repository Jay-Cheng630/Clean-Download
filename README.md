# Clean-Download

在 Windows 上搜索软件、选择安装包并下载。查看 SHA-256、数字签名和发布者检查结果后，再决定是否启动安装器。

[下载 v0.2.0 预发行版（Windows x64）](https://github.com/Jay-Cheng630/Clean-Download/releases/tag/v0.2.0) · [全部版本](https://github.com/Jay-Cheng630/Clean-Download/releases) · [更新记录](https://github.com/Jay-Cheng630/Clean-Download/blob/main/CHANGELOG.md)

![Clean-Download 0.2.0 运行界面](https://raw.githubusercontent.com/Jay-Cheng630/Clean-Download/v0.2.0/docs/images/v0.2.0-main.png)

## 下载与运行

普通用户只需下载两个文件。发布页上的源码和构建脚本用于核对许可和重新构建。

- [Clean-Download-0.2.0-windows-x64.zip](https://github.com/Jay-Cheng630/Clean-Download/releases/download/v0.2.0/Clean-Download-0.2.0-windows-x64.zip)
- [Clean-Download-0.2.0-windows-x64.zip.sha256](https://github.com/Jay-Cheng630/Clean-Download/releases/download/v0.2.0/Clean-Download-0.2.0-windows-x64.zip.sha256)

在下载目录打开 PowerShell，运行以下命令，把结果与校验文件中的 SHA-256 对照。

```powershell
Get-FileHash .\Clean-Download-0.2.0-windows-x64.zip -Algorithm SHA256
```

校验一致后完整解压，双击 `Clean-Download.exe`。保留同目录的运行时和其他文件，无需另装 Java。

## 下载软件

1. 输入软件名称、ID、发布者或别名，选中目标软件。
2. 在右侧选择系统架构，再选择安装范围和类型（EXE 或 MSI）。
3. 点击“下载安装包”，选择保存目录。底部显示进度，可随时请求取消。重试会从头下载。
4. 点击“查看详情”核对来源和验证结果。如需安装，点击“启动安装器…”并确认。客户端会复核文件，再请求 Windows 打开安装器。安装选项和结果由厂商安装器决定。

## 来源与限制

v0.2.0 内置 20 款软件、66 个安装包选项。目录来自固定版本的 WinGet 社区清单和人工审核的来源映射，不实时更新，也不调用本机 `winget`。客户端适用于 Intel 或 AMD 的 x64 电脑，ARM64 和 x86 指第三方安装包的架构。

下载时检查来源和跳转地址，核对 SHA-256、Windows Authenticode 签名和发布者。验证失败会阻止启动，请勿绕过检查。未签名文件另需确认风险。

社区清单不代表厂商认证。哈希和签名都通过也不能保证文件安全，安装器仍可能包含推广选项。Clean-Download 启动器尚未签名，请勿关闭 Defender、SmartScreen 或 UAC。

非 NTFS 目录可能无法保留 Internet 来源标记。干净 Windows、全部显示缩放比例和企业策略尚未全面验证。详见[已知限制](docs/RELEASE-v0.2.0.zh-CN.md)和[安全说明与反馈方式](SECURITY.md)。

## 构建

需要 JDK 17 和 Maven：

```powershell
mvn -B -ntp verify
java -jar target/cleanhub-0.2.0.jar
```

运行 JAR 时保留旁边的 `target/lib`。测试、目录维护及便携打包见[开发说明](docs/DEVELOPMENT.md)。

## 许可

项目特定代码采用 [MIT License](LICENSE)，版权署名 Jay-Cheng630。开发过程使用 GPT 和 Codex 辅助实现、测试及整理文档。
第三方依赖、WinGet 数据和 Java 运行时保留各自许可，见 [第三方声明](THIRD-PARTY-NOTICES.md)、`licenses/` 和包内 `runtime/legal/`。
运行时对应源码及构建信息见 [运行时源码说明](docs/RUNTIME-SOURCE.md)。
