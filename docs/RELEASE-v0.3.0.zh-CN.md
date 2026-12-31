## 软件目录

启动时同步 WinGet 社区清单，搜索在本机完成。可以按中英文名称、别名、发布者和包 ID 查找软件，也能搜索从未安装过的程序。断网时使用已验签的缓存或内置目录。

![搜索与选择安装包](https://raw.githubusercontent.com/Jay-Cheng630/Clean-Download/v0.3.0/docs/images/v0.3.0-main.png)

## 检查更新

切换到“已安装”或“可更新”，对照本机版本与目录版本。程序只读取 Windows 卸载登记信息，不上传软件清单。无法可靠匹配或比较版本时，不提示升级。

![查看可用更新](https://raw.githubusercontent.com/Jay-Cheng630/Clean-Download/v0.3.0/docs/images/v0.3.0-updates.png)

## 下载与校验

已审核渠道可以同步新版安装包。其他条目只提供项目网站或社区清单，外部下载不会经过程序校验。目录签名用于确认数据来源，不能替代安装包的哈希、签名及发布者检查。启动安装器前仍需确认并复核文件。

![安装包验证结果](https://raw.githubusercontent.com/Jay-Cheng630/Clean-Download/v0.3.0/docs/images/v0.3.0-verified.png)

## Windows x64 便携版

下载 [Clean-Download-0.3.0-windows-x64.zip](https://github.com/Jay-Cheng630/Clean-Download/releases/download/v0.3.0/Clean-Download-0.3.0-windows-x64.zip) 和 [校验文件](https://github.com/Jay-Cheng630/Clean-Download/releases/download/v0.3.0/Clean-Download-0.3.0-windows-x64.zip.sha256)。运行 `Get-FileHash .\Clean-Download-0.3.0-windows-x64.zip -Algorithm SHA256` 对照哈希，完整解压后双击 `Clean-Download.exe`。无需预装 Java 或 WinGet。源码和构建附件供许可核验与再构建使用。

本版为预发行版。目录并非实时数据，软件可能未登记或链接已失效。启动器尚未签名，请勿关闭 Windows 安全防护。
