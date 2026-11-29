# v0.1.1 安全补丁测试版

Windows x64 Pre-release。更新自包含运行时至 Eclipse Temurin 17.0.21.1+2，保持 Java 17、软件目录、界面及下载验证业务逻辑不变。

## 安全更新

Adoptium 官方于2026年11月27日发布该补丁，包含 CVE-2026-114938 修复和不可信 CA 根处理修复。
[官方公告](https://adoptium.net/news/2026/11/eclipse-temurin-8u514-110331-170211-210131-25051-27011-available)
及[漏洞说明](https://adoptium.net/news/2026/11/temurin-november-2026-cspu-java4shell)列明该内存损坏漏洞涉及 JDK 17 及以上、支持 AVX-512 VBMI 的部分 x64 CPU；没有证明本应用存在可达攻击路径，不表示全部旧版用户已经受影响。

同时固定 GitHub Actions 至官方版本的精确提交，保留只读权限，增加安全反馈与网络信息说明。

## 下载与使用

下载 `Clean-Download-0.1.1-windows-x64.zip`，用 PowerShell `Get-FileHash .\Clean-Download-0.1.1-windows-x64.zip -Algorithm SHA256` 对照同页校验文件，解压完整目录后运行 `Clean-Download.exe`。无需预装 Java 或 Maven，不需覆盖旧目录。

v0.1.0 的标签及原资产保留，建议升级。软件仍非实时目录；哈希匹配和签名有效不保证无恶意代码。原 Audacity、Inkscape、未审核镜像及预算未完整验证情况见 [v0.1.0 说明](RELEASE-v0.1.0.zh-CN.md)，没有通过降低门禁解决。

启动器尚未代码签名。未覆盖干净无 Java Windows、全部 DPI 及企业安全策略；不关闭 Defender、SmartScreen 或 UAC。启动厂商安装器仍需用户确认，启动不代表安装成功。

## 许可与源码

项目代码 MIT；Gson、WinGet 数据及运行时保持各自许可。新运行时完整对应源码、Temurin 构建脚本及裁剪配方在同一 Release 提供，见 [运行时源码说明](RUNTIME-SOURCE.md)。开发与文档使用 GPT/Codex 辅助；正式软著登记继续暂停，没有登记证书。
