# Clean-Download

一个轻量、免费、无广告的软件搜索与下载工具，面向 Windows x64。
搜索常用软件，从可追溯的渠道下载安装包，查看完整性与签名检查结果，再决定是否启动安装器。

![Clean-Download 实际运行界面](docs/images/clean-download-main.jpg)

## 下载与运行

在 [GitHub Releases](https://github.com/Jay-Cheng630/Clean-Download/releases) 查看可用版本，下载 Windows x64 便携 ZIP 和 SHA-256 校验文件。
[v0.1.1](https://github.com/Jay-Cheng630/Clean-Download/releases/tag/v0.1.1) 为运行时安全补丁测试版，建议旧版用户升级。

解压完整压缩包后运行 `Clean-Download.exe`，无需预装 Java 或 Maven。请保留同目录的运行时和其他文件。

1. 输入中文、英文名称或常见别名，选择软件。
2. 选择系统架构及安装包的范围、类型，也可以先打开官网或安装说明。
3. 点击“下载安装包”，选择保存目录，查看进度与验证结果。
4. 如需安装，点击“启动安装器”，阅读确认提示。安装过程由厂商安装器负责。

下载支持取消和失败后重试，重试从头开始。x64 适用于常见 Intel/AMD 64 位电脑，ARM64 适用于 ARM 电脑；最终安装范围由厂商安装器决定。

## 功能与软件来源

- 中文、英文和别名搜索，明确选择架构、安装范围及 EXE/MSI。
- 使用系统默认浏览器打开官网、官方下载页及已确认的安装说明。
- 流式下载、进度显示、取消和重试。
- SHA-256、Windows 数字签名与预期发布者检查；完整依据可在“来源与校验详情”中查看。
- 启动前再次验证，由用户主动确认；不默认静默安装或自动提权。

目录收录 20 款：VS Code、Git、7-Zip、Firefox、Chrome、Notepad++、VLC、OBS Studio、ShareX、Everything、SumatraPDF、PuTTY、Audacity、GIMP、Inkscape、LibreOffice、KeePassXC、Blender、Node.js LTS、Python 3.14。

安装器元数据来自固定提交的 WinGet 社区清单，结合少量人工维护的厂商身份、下载路径与发布者映射。目录随应用发布，非实时更新，不携带整个 WinGet 仓库或第三方安装包。
遇到失效链接或版本落后时，可使用软件的官方入口。目录收录不等于该软件的所有安装包均已验证。

## 安全说明

仅允许审核范围内的 HTTPS 下载及重定向，使用系统证书验证，并保留 Windows 附件来源标记和原生安全防护。
哈希不符、签名无效、发布者不符或无法完成验证时，应用禁止启动安装器。
未签名文件仅在来源与参考哈希检查通过、用户单独确认风险后提供启动入口。

**哈希一致和有效签名都不保证安装包没有恶意代码。** 参考哈希来自 WinGet 社区清单，并非厂商安全认证；官方发布渠道、签名密钥或元数据遭入侵仍可能影响结果。
Clean-Download 自身无广告和捆绑，第三方安装器可能有推广选项及独立许可。

当前仅提供 Windows x64 客户端。网络、证书状态、企业策略和非 NTFS 保存目录可能影响下载或验证。
本次变更见 [v0.1.1 版本说明](docs/RELEASE-v0.1.1.zh-CN.md)；既有兼容性限制及验证记录见 [v0.1.0 说明](docs/RELEASE-v0.1.0.zh-CN.md) 与 [验证记录](docs/VALIDATION.md)。
问题反馈、网络信息说明和运行时安全更新提示见 [安全说明](SECURITY.md)。启动器尚未代码签名；遇到系统提示时请核对来源，不关闭 Windows 安全防护。

## 开发与构建

Java 17、Swing、Maven 3.9，UTF-8；入口为 `com.cleanhub.MainApp`。

```powershell
mvn -B -ntp verify
java -Xms16m -Xmx128m -Dfile.encoding=UTF-8 -jar target/cleanhub-0.1.1.jar
```

运行 JAR 需要 Java 17 和旁边的 `target/lib`。IDEA 可打开根目录 `pom.xml`，使用现有 JDK 和内置 Maven。
测试包含受控文件的篡改、签名、来源标记及安装门禁检查，不执行测试安装包。
设置 `CLEAN_DOWNLOAD_NETWORK_TESTS=true` 可启用真实 7-Zip 下载测试。

```powershell
./tools/package-portable.ps1 -Maven '<mvn.cmd完整路径>' -JdkHome '<JDK17目录>'
./tools/update-catalog.ps1 -Maven '<mvn.cmd完整路径>' -Commit '<WinGet提交SHA>'
```

打包脚本使用 jdeps、jlink 和 jpackage，输出至 `target/portable-*/`，包含便携 ZIP、SHA-256 与实际体积数据。
目录生成器核对身份映射和安装器选项，失败时保留旧目录；新增渠道或签名主体需要审核。
GitHub Actions 构建并保存验证产物，目录更新工作流仅生成候选差异。
目录更新参数、网络约束及打包细节见 [开发维护说明](docs/DEVELOPMENT.md)。

## 许可证

项目特定代码采用 [MIT License](LICENSE)，版权署名 Jay-Cheng630。开发过程使用 GPT 和 Codex 辅助实现、测试及整理文档。
第三方依赖、WinGet 元数据和运行时各自的许可见 [第三方声明](THIRD-PARTY-NOTICES.md)、`licenses/` 及便携包中的 `runtime/legal/`。
Temurin 对应源码与构建信息见 [运行时源码说明](docs/RUNTIME-SOURCE.md)。
