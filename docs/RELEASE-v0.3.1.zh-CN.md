## 更多软件可以直接下载

点击“可下载”筛选安装包。除了原有的已审核渠道，部分 WinGet 社区清单也能从对应项目的 GitHub Releases 下载。右侧会显示渠道和架构，下载后可以核对哈希和签名。

![可下载筛选与来源](https://raw.githubusercontent.com/Jay-Cheng630/Clean-Download/v0.3.1/docs/images/v0.3.1-main.png)

社区清单里的发布者没有经过独立审核。即使哈希和签名匹配，“清单校验”也不会提供启动入口。

![清单下载的校验结果](https://raw.githubusercontent.com/Jay-Cheng630/Clean-Download/v0.3.1/docs/images/v0.3.1-verified.png)

## 搜索与更新

- 搜索支持全半角输入，改进了中文别名、空格和标点的匹配。
- 识别更多带版本号、架构后缀或中文名称的安装记录。无法可靠判断版本时不建议升级。
- 部分连接中断和超时会自动重试一次。证书错误、未审核的跳转和发布者不符仍会阻止后续操作。

## Windows x64 便携版

下载 [ZIP](https://github.com/Jay-Cheng630/Clean-Download/releases/download/v0.3.1/Clean-Download-0.3.1-windows-x64.zip) 和 [校验文件](https://github.com/Jay-Cheng630/Clean-Download/releases/download/v0.3.1/Clean-Download-0.3.1-windows-x64.zip.sha256)。用 PowerShell 的 `Get-FileHash` 核对 SHA-256，完整解压后运行 `Clean-Download.exe`，无需另装 Java 或 WinGet。

本版为预发行版。启动器未签名。ShareX 发布者不符、VLC 跳转到未审核镜像时仍会被拦截。请勿关闭系统安全防护。
