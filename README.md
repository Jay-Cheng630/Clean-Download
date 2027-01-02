# Clean-Download

在 Windows 上搜索软件、查看本机版本和可用更新。对支持直接下载的安装包，程序会核对来源、SHA-256、数字签名和发布者。

[下载 Windows x64 便携版](https://github.com/Jay-Cheng630/Clean-Download/releases/download/v0.3.1/Clean-Download-0.3.1-windows-x64.zip) · [SHA-256](https://github.com/Jay-Cheng630/Clean-Download/releases/download/v0.3.1/Clean-Download-0.3.1-windows-x64.zip.sha256) · [v0.3.1 预发行说明](https://github.com/Jay-Cheng630/Clean-Download/releases/tag/v0.3.1) · [历史版本](CHANGELOG.md)

![软件搜索与安装包选择](https://raw.githubusercontent.com/Jay-Cheng630/Clean-Download/v0.3.1/docs/images/v0.3.1-main.png)

## 运行

在下载目录打开 PowerShell，运行 `Get-FileHash .\Clean-Download-0.3.1-windows-x64.zip -Algorithm SHA256`。与校验文件中的哈希一致后，完整解压并双击 `Clean-Download.exe`。保留相邻文件，无需另装 Java 或 WinGet。

## 查找与更新

- 输入软件名、别名、发布者或包 ID。搜索在本机完成，也能查找未安装的软件。
- 启动时后台同步 WinGet 社区目录。点击“同步”可重新获取目录并读取 Windows 卸载登记信息。离线时优先使用已验签的缓存，没有缓存时使用内置的 20 款软件。
- “已安装”和“可更新”只显示可靠匹配的项目。便携软件、登记信息不全或版本格式特殊的程序可能无法识别。版本比较以目录快照为准。
- 点击“可下载”筛选安装包。“已审核来源”使用内置来源和发布者规则。“清单校验”只从清单所列项目的 GitHub Releases 下载并核对文件，不提供启动入口。其他条目可查看项目网站或社区清单。外部下载不经过本程序校验。

![清单下载的校验结果](https://raw.githubusercontent.com/Jay-Cheng630/Clean-Download/v0.3.1/docs/images/v0.3.1-verified.png)

## 下载安装包

选择版本、架构和安装包，点击“下载安装包”并选择保存目录。可取消，重试从头下载。点击“查看详情”核对来源和验证结果。仅已审核渠道可能提供启动入口。确认“启动安装器…”后，程序会再次检查文件，再请求 Windows 打开安装器。不会自动安装或升级。

社区清单不是厂商认证。哈希和签名通过也不能保证文件安全。验证失败时请勿绕过检查。便携启动器尚未签名，请保持 Defender、SmartScreen 和 UAC 开启。非 NTFS 目录可能无法保留来源标记。详见[安全与隐私](SECURITY.md)。

## 构建

需要 JDK 17 和 Maven：

```powershell
mvn -B -ntp verify
java -jar target/cleanhub-0.3.1.jar
```

运行 JAR 时保留旁边的 `target/lib`。测试、目录维护及便携打包见[开发说明](docs/DEVELOPMENT.md)。

## 许可

项目特定代码采用 [MIT License](LICENSE)，版权署名 Jay-Cheng630。
第三方依赖、WinGet 数据和 Java 运行时保留各自许可，见 [第三方声明](THIRD-PARTY-NOTICES.md)、`licenses/` 和包内 `runtime/legal/`。
运行时对应源码及构建信息见 [运行时源码说明](docs/RUNTIME-SOURCE.md)。
