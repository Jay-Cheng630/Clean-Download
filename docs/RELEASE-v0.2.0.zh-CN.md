## 界面更新

左侧搜索和浏览软件，右侧查看版本、发布者和下载来源。切换软件或架构后，需要重新选择安装包。

![Clean-Download 0.2.0 主界面](https://raw.githubusercontent.com/Jay-Cheng630/Clean-Download/v0.2.0/docs/images/v0.2.0-main.png)

## 使用体验

- 按 Alt+S 聚焦搜索框，输入名称、发布者、ID 或别名。按向下键进入结果列表。
- 下载时，底栏显示已下载大小和取消按钮。验证通过后，可在底栏请求启动安装器。
- 点击“查看详情”，核对下载地址、SHA-256 参考值和 WinGet 清单来源。

![来源与校验详情](https://raw.githubusercontent.com/Jay-Cheng630/Clean-Download/v0.2.0/docs/images/v0.2.0-details.png)

## 修复

选好安装包后，底栏不再提示重复选择。没有搜索结果或当前架构没有安装包时，界面会说明下一步操作。长链接与字段名称分行显示。

## 下载

Windows x64 用户下载 [便携 ZIP](https://github.com/Jay-Cheng630/Clean-Download/releases/download/v0.2.0/Clean-Download-0.2.0-windows-x64.zip) 和 [SHA-256 校验文件](https://github.com/Jay-Cheng630/Clean-Download/releases/download/v0.2.0/Clean-Download-0.2.0-windows-x64.zip.sha256)。在下载目录打开 PowerShell，运行：

```powershell
Get-FileHash .\Clean-Download-0.2.0-windows-x64.zip -Algorithm SHA256
```

结果与校验文件一致后，完整解压并运行 `Clean-Download.exe`。无需另装 Java。

这是预发行版。软件目录为固定快照。哈希和签名检查不能保证文件无害。启动器未签名，请保留 Windows 安全防护。
