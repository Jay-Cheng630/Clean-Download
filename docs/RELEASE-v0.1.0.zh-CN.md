# v0.1.0 中文版本说明

v0.1.0 是首个 Windows x64 公开测试版本（Pre-release）。
在已验证的下载与安全实现上，简化主界面与中文提示；完整地址、哈希及清单依据集中在“来源与校验详情”窗口，关键验证结果保留在主界面。

## 功能

- 本地中英文及别名搜索、官网与官方页面入口。
- 明确选择版本、架构、范围和EXE/MSI。
- 64KiB流式下载、进度、取消、从头重试和网络超时。
- HTTPS逐跳渠道限制、参考SHA-256、Windows附件及签名、发布者检查。
- 验证失败阻止启动，用户确认后重新检查文件。
- 自包含便携包，不要求Java/Maven；不执行静默安装或默认提权。

## 已有验证

下载与安全基线 d606c35 的 13 项本地测试及对应 GitHub Actions 已通过。界面调整后另行执行完整本地测试，并补充最小窗口、详情窗口和源码快照核对；结果见[验证记录](VALIDATION.md)。新提交的 CI 结果需在提交后确认，不能沿用旧提交状态。

此前七款样本已复验：VS Code、Git、PuTTY、Everything、Notepad++、SumatraPDF签名有效且预期身份匹配，7-Zip哈希匹配但未签名。本轮新增四款通过；不能把哈希通过但门禁阻止的文件称作完全验证成功。

## 本轮剩余十三款实际补验

| 软件 | 版本 | 结果 | 原生状态及说明 |
|---|---|---|---|
| Mozilla.Firefox | 160.0.1 | 哈希匹配，签名与发布者匹配 | VALID / Mozilla Corporation |
| Google.Chrome | 158.0.8127.89 | 超过本轮128MiB预算，未完整下载 | 服务器声明 175,624,192 B；仅HEAD，未验证内容 |
| VideoLAN.VLC | 3.0.24 | 渠道被拒绝，未完成下载 | java.lang.IllegalArgumentException: 下载地址不属于已审核渠道: vlcmirror.26.style |
| OBSProject.OBSStudio | 33.0.3 | 超过本轮128MiB预算，未完整下载 | 服务器声明 193,809,816 B；仅HEAD，未验证内容 |
| ShareX.ShareX | 22.5.0 | 超过本轮128MiB预算，未完整下载 | 服务器声明 168,213,936 B；仅HEAD，未验证内容 |
| Audacity.Audacity | 4.0.2.263060742 | 哈希匹配，原生状态阻止启动 | PUBLISHER_MISMATCH / MUSECY SM LTD |
| GIMP.GIMP | 3.2.6 | 渠道被拒绝，未完成下载 | java.lang.IllegalArgumentException: 下载地址不属于已审核渠道: ftp.yz.yamagata-u.ac.jp |
| Inkscape.Inkscape | 1.4.4 | 哈希匹配，原生状态阻止启动 | UNKNOWN / inkscape.org |
| TheDocumentFoundation.LibreOffice | 26.8.3.1 | 渠道被拒绝，未完成下载 | java.lang.IllegalArgumentException: 下载地址不属于已审核渠道: mirrors.ravidwivedi.in |
| KeePassXCTeam.KeePassXC | 2.8.0 | 哈希匹配，签名与发布者匹配 | VALID / DroidMonkey Apps, LLC |
| BlenderFoundation.Blender | 5.3.0 | 超过本轮128MiB预算，未完整下载 | 服务器声明 383,557,632 B；仅HEAD，未验证内容 |
| OpenJS.NodeJS.LTS | 26.13.1 | 哈希匹配，签名与发布者匹配 | VALID / OpenJS Foundation |
| Python.Python.3.14 | 3.14.10 | 哈希匹配，签名与发布者匹配 | VALID / Python Software Foundation |

原始测试文件留在忽略的target中，不随客户端或公开仓库分发，不执行。每款只取明确的x64范围/类型选项；预算为单文件128MiB、150秒，不把跳过说成成功。临时CDN签名查询串不进入公开报告。

## 已知限制

- Audacity：原生签名有效，但实际 MUSECY SM LTD 与当前预期名称不符，应用阻止启动；未借机放宽匹配。
- Inkscape：x64 EXE原生返回未知/不可信根（0x800B0109），阻止启动；ARM64因元数据矛盾继续暂停。没有安装根证书或绕过信任。
- VLC、GIMP、LibreOffice：遇未审核镜像拒绝；如需软件可自行在官方页面核对。
- Chrome、OBS、ShareX、Blender：本轮因体积预算未完整下载；不承诺其安装门禁已实测。
- ShareX无已确认独立安装说明；Blender官网403不等于官网失效；目录为固定快照，可能落后于厂商。
- 未在干净无Java Windows、全部DPI、多显示器、ARM64/x86实机、企业代理或所有组织策略验证。
- 不防御已控制用户会话的攻击者，不消除DNS或文件复核到启动的全部竞态。
- 未执行厂商安装器；请求启动不代表安装成功。

## 下载与校验

完整ZIP解压后运行Clean-Download.exe。用PowerShell的 Get-FileHash -Algorithm SHA256 核对ZIP与同名.sha256；该校验只表明与本次发布文件一致。不要以启动器EXE大小代替整个ZIP大小。

## 第三方与对应源码

项目特定代码采用MIT，Copyright (c) 2026 Jay-Cheng630。Gson为Apache-2.0，WinGet元数据为MIT，Temurin为GPLv2加Classpath Exception及各模块的其他许可。

同一Pre-release提供准确版本的OpenJDK完整源码、Temurin构建脚本和运行时配方/元数据；详见[RUNTIME-SOURCE.md](RUNTIME-SOURCE.md)。本项目开发使用GPT和Codex辅助；未取得软件著作权登记证书。
