# 发布前审计与验证记录

日期：2026-11-28。平台：本机 Windows 11 x64；现有 Temurin 17.0.20.1+1、IDEA 内置 Maven 3.9.16。

**历史源码基线 d606c35 的完整 13 项本地测试已通过（0 失败、0 错误、0 跳过），包含真实网络与实际 Swing 下载按钮流程。** 软件身份映射、模态重入、生产门禁和便携运行时样本复验已完成。性能表保留修改前和候选记录，最终包的精确体积/哈希见包旁 package-metrics.json 与 .sha256，交付状态以最终报告为准。

以下审计和性能记录对应历史基线 d606c35；发布界面的增量验证列于末尾。

## 审计结论与实际修改

已阅读四个生产 Java 类、七个测试/维护 Java 文件、全部目录及身份 JSON、PowerShell 工具与原生验证脚本、pom、工作流、README、原验证记录及第三方许可。开始时工作区干净，main 与 origin/main 同在 `5ece71a8bc4098f964ce5b3f24be248e088c9c7d`；没有覆盖用户修改。未安装新工具、未改 PATH、JDK、代理或安全策略。

| 优先级 | 真实问题及根因 | 修改及证据 | 状态 |
|---|---|---|---|
| 高 | `MainApp.startInstaller` 在模态确认框返回后才置 busy；模态框会开启嵌套 EDT 事件循环 | 下载目录框与安装确认框出现前锁定操作；四个关联字段合为不可变 Ready 快照；请求启动后清除快照。`SwingFlowTest` 实际打开目录框，验证重复调用被拒绝、取消后恢复 | 生产修复已进入 13 项通过版本；安装确认框重复调用、取消及切换软件清除门禁也已测试，不执行文件 |
| 高 | 下载先形成 EXE，随后才用 PowerShell 标记来源；中途异常可能留下未标记的完整文件 | `DownloadUtil.markOrigin` 在空 `.part` 文件写内容前写入并读取验证 Zone.Identifier；同卷改名保留 ADS；附件检查仍必须完成 | 受控样本改名保留标记、真实 7-Zip 下载均实测；非 NTFS 未实测 |
| 高 | 门禁测试主要测试布尔判定，不能证明生产启动入口实际复验 | 提取 `WindowsVerifier.checkBeforeLaunch` 并由真实 Desktop.open 前调用；对有效签名、篡改、替换、取消、未签名未确认/确认分别测试，只检查门禁，不执行文件 | 13 项通过版本已实测 |
| 中 | 编码路径可出现嵌套转义、尾部点段、编码斜杠等授信边界问题 | `DownloadUtil.checkSource` 拒绝这些路径；补充 0/8、240/4 地址限制；保留正常 TLS 和逐跳限制 | 受控规则测试通过，不声称消除 DNS 竞态 |
| 中 | Everything、Notepad++ 的预期主体与实际有效签名不符；SumatraPDF 的官方文件 CDN 未列入 | 样本实际观测为 voidtools PTY LTD、NOTEPAD++；查证官方公司页、官方仓库下载渠道与签名样本；确认 Sumatra 官网下载链接跳转及官方隐私页说明后调整映射。仍为精确名称和精确主机匹配 | 已生成固定目录并复验真实样本：匹配精确发布者；SumatraPDF 官方 CDN 下载成功 |
| 中 | Inkscape ARM64 清单条目的文件名标为 x64，尚不能确认实际架构 | 在 identities.json 禁用该架构，生成器保留此人工限制；未凭文件名反向声称已经证明二进制是 x64 | 静态检查通过；二进制架构未实测 |
| 中 | GIMP 允许列表包含 `download.gimp.org.gimp.org` 拼写错误 | 移除该未使用的错误来源；未扩大其他镜像范围 | 静态检查及目录校验通过 |
| 中 | `CatalogGenerator` 未核对取回 YAML 的 ID/版本/类型；直接写文件可能留下部分结果 | 显式核对；全部项目通过后同目录原子替换；支持候选输出路径；失败保留旧目录；CI 只产差异，不自动信任新域名 | 固定提交 20 项重新生成成功；候选输出已本地验证与随包快照逐字节一致；每周工作流尚未远端运行 |
| 低 | 下载后额外完整读文件算哈希；每次分别启动附件、签名两个 PowerShell | 流式写文件同时算哈希；附件与签名合为一次 inspect；启动前必要复验保留；辅助进程可取消、限时并清理子进程；复用 Gson 实例 | 流式与原生测试通过；三轮夹具实际采到 6→3 个 PowerShell，不代表峰值内存下降 |
| 低 | raw inno/nullsoft/unspecified 不适合直接展示；旧进度状态可能残留 | 显示 EXE/MSI、中文范围、架构提示、搜索及操作助记键，切换清空旧状态；应用版本来自 JAR manifest，软件版本单独显示 | 中文界面实际查看；manifest 标签与最新源码已构建，实际便携启动见最终测量 |
| 低 | 全区域运行时及编译期注解增加分发；复用 target/lib 可能包含残留 | 保留安全模块和字符集，候选改 en,zh 区域；排除 error_prone_annotations；运行依赖拷贝到新目录；包内记录实际 JDK 来源；去掉 CI 重复跑一遍 verify | 候选包实际构建、启动、下载/签名、解压完整性测试；最终源码打包验证见最终记录 |

没有删除有效安全检查或测试，没有新增依赖。运行客户端只需 Gson 2.11.0；SnakeYAML、JUnit 仍只用于维护/测试。没有引入数据库、WebView、后台服务或架构框架。

本轮实际变更文件共 21 个（20 个已有文件、1 个新文件）：

- 生产代码：`src/main/java/com/cleanhub/{Catalog,DownloadUtil,MainApp,WindowsVerifier}.java`。
- 随包数据/原生脚本：`src/main/resources/catalog.json`、`src/main/resources/windows-security.ps1`。
- 测试与维护 Java：`src/test/java/com/cleanhub/{CatalogGenerator,DownloadProbe,NativeWindowsTest,SafetyTest,SwingFlowTest}.java`。
- 工具/身份映射：`tools/identities.json`、`tools/measure-startup.ps1`、`tools/package-portable.ps1`、`tools/update-catalog.ps1`。
- 构建与说明：`pom.xml`、`README.md`、`THIRD-PARTY-NOTICES.md`、本文件。
- CI：`.github/workflows/build.yml`，新增 `.github/workflows/catalog-check.yml`。

原工具 `check-links.ps1`、HTTPS/网络集成测试和许可正文保留，无功能性删除。去掉的主要是一次重复全文件哈希读取、每轮一次额外的安全进程、三个并行状态字段、编译期注解的运行依赖、CI 重复测试步骤和未确认来源/架构条目。

保留 Java 17、Swing、HttpClient、SwingWorker、原生信任验证与标准 jpackage 引导进程。20 款小目录无需索引数据库、缓存框架或搜索服务；没有为小规模对象创建加入缓存层。jpackage 的额外引导进程约 8 MB，未用非标准启动器换取有限体积收益。保留 java.sql（jdeps 识别到 Gson 可选 SQL 支持），未为较小收益增加特别排除规则。

## 真实构建与测试

最后一次完整本地 `verify`：13 项，0 失败、0 错误、0 跳过，启用 `CLEAN_DOWNLOAD_NETWORK_TESTS=true`。覆盖：

- 实际 HttpClient 拒绝本地自签名 HTTPS；Redirect.NEVER；来源/仓库/主机/端口/路径限制。
- 截断、取消、30 秒读流看门狗的可控短超时测试；流式哈希与独立文件哈希一致。
- 真实 7-Zip 下载取消、错误哈希、无完整文件残留和从头成功重试。
- 系统签名 JDK 文件及受控篡改、去签名副本；生产门禁的允许与阻止；没有启动任何样本。
- NTFS Internet ADS 写入与改名保留；Windows 附件及原生签名机制。
- 中文搜索、vscode 别名、无结果、明确选择、模态目录/安装确认框重入、取消后的按钮状态；实际下载按钮和文件夹选择后，等待下载及 Windows 验证完成，确认切换软件会清除安装入口。

首次在受限沙箱运行因本地回环连接被禁止而失败；之后在获批网络权限下通过，未删测试或放宽 TLS。
中断期间曾以 Maven `-o test -Dtest=SafetyTest` 离线通过 6 项测试；恢复后已运行完整 13 项测试，没有用子集替代最终验证。
所有 tools/*.ps1 均通过 PowerShell AST 语法解析；新增工作流静态阅读，尚无本轮提交的远端执行结果。
应用 JAR 内容检查包含主类、实际应用类、catalog.json 和固定安全脚本，不含目录生成器、JUnit 或 SnakeYAML。

## 基线与候选包性能

基线是旧便携包 `target/portable-16eb7e26`；候选是 `target/portable-d52f763e`，并非最新工作区的最终打包。
同机同 JDK 补丁，同为 `-Xms16m -Xmx128m -XX:+UseSerialGC -Dfile.encoding=UTF-8 -Djava.net.useSystemProxies=true`。
启动测量每版 5 次，首窗句柄后空闲 10 秒采样；子进程 JAVA_HOME 为空、PATH 只有 Windows 系统路径。
`tools/measure-startup.ps1` 已保留这一方法。没有清 OS 缓存或重启，不称冷缓存启动；句柄存在不等于界面完成绘制/可操作，后者只经 UI 功能验证，未独立计时。

| 指标 | 修改前 | 已测候选 |
|---|---:|---:|
| 应用 JAR | 54,423 B | 58,343 B |
| 运行依赖 | 317,805 B | 298,435 B |
| 裁剪运行时 | 55,281,659 B | 46,387,755 B |
| 完整解压文件合计 | 56,132,116 B | 47,222,700 B |
| 完整 ZIP | 40,464,926 B | 32,251,166 B |
| 首次测量首窗句柄 | 1403 ms | 1207 ms |
| 五次首窗句柄 | 1403/1181/1227/1177/1177 ms | 1207/1085/1132/1225/1075 ms |
| 中位数（范围） | 1181（1177～1403）ms | 1132（1075～1225）ms |
| GUI 空闲 Working Set 中位数 | 160,862,208 B | 163,790,848 B |
| GUI 空闲 Private Bytes 中位数 | 155,787,264 B | 155,267,072 B |
| 引导进程 Working Set 中位数 | 8,290,304 B | 8,282,112 B |
| GUI 10 秒 CPU 时间中位数 | 281.25 ms | 187.5 ms |

候选 ZIP 减少 8,213,760 B（约 20.3%），主要是区域资源；保留 jdk.charsets、jdk.crypto.ec、jdk.localedata 及所有运行时法律文件。候选实测保留中文显示、HTTPS 下载、MSI/EXE 哈希及原生签名能力。未测试全部语言区域；目标界面为中文，en,zh 覆盖中英文区域。
启动、CPU 和内存有正常波动，**不宣称启动显著提速或空闲内存下降**。没有修改堆大小、强制 GC、清 Working Set、隐藏 GUI 或延后必要初始化美化指标。

完整流程夹具：复制便携包到 target 测试副本，只替换入口为调用同一生产 Swing 窗口及下载/验证核心的 AuditProbe，使用真实 jpackage 启动器和随包运行时；每版同一 7-Zip 版本循环三次，不执行文件。约每 200 ms 加 CIM 收集时间采样启动器、GUI、PowerShell 及 conhost。不是鼠标点击的完整下载流程。

| 三轮流程采样 | 修改前 | 候选 |
|---|---:|---:|
| 观测到的 PowerShell 数 | 6 | 3 |
| 完整进程树峰值 Working Set | 295,288,832 B | 304,578,560 B |
| 完整进程树峰值 Private Bytes | 242,282,496 B | 252,747,776 B |
| 无安全辅助进程时最大 Working Set（含下载和空闲） | 208,388,096 B | 208,465,920 B |
| 采到的辅助进程 CPU 时间合计 | 3859.375 ms | 2828.125 ms |

采样不能保证捕捉每个极短子进程或精确瞬时峰值；Private 与 Working Set 最大值不必出现在同一时刻。减少进程次数与 CPU 是该夹具的观察，**签名期峰值反而增加约 9 MB，不能声称完整流程内存优化成功**。下载期独立精确峰值尚未完整分段采样，不用无辅助进程最大值冒充精确下载峰值。

候选另外空闲约 120 秒，10 秒时启动器+GUI WS=174,354,432 B、Private=157,306,880 B；约 112 秒时 WS=154,525,696 B、Private=152,129,536 B。该约 101 秒间 CPU 增加 859.375 ms（约单逻辑核 0.85%）。未发现持续工作集增长；仅短期观察，不证明长期无泄漏。三轮下载后辅助进程已结束；长时间反复取消/重试的资源趋势仍部分验证。

NMT 只用于独立诊断（完整同版本 JDK，额外 NativeMemoryTracking=summary），未用于发布性能表：总 committed 57,594 KiB、Java Heap committed 16,384 KiB；Metaspace 10,997 KiB、Code 9,290 KiB、Class 2,023 KiB、Thread 1,158 KiB、GC 110 KiB。Class 约 1 GiB 的 reserved 不是实际占用。NMT 不完整覆盖 JDK 类库及第三方原生分配，不能与 Working Set 直接求差归因；未完成 DLL/共享页/Swing 原生内存逐项精确分解。保留 Serial GC 和 128 MiB 上限，未因小样本堆占用就强行降上限。

## 目录质量与真实样本

现有 20 款、66 个安装器选项；固定 WinGet 提交 `9871f47b764bbb68348891f99043e2a7f66b489c`。所有项目的元数据结构、来源路径、参考哈希格式、别名与选项歧义检查通过，不等于所有安装包均实测。

| 软件 | 随包版本 | 验证层级/限制 |
|---|---|---|
| VS Code | 1.148.0 | 前轮下载样本本轮重新计算哈希并原生验证，Microsoft Corporation 匹配；未重复大文件下载 |
| Git | 2.56.1 | 前轮下载样本本轮重新计算哈希并原生验证，Johannes Schindelin 匹配；未重复大文件下载 |
| 7-Zip | 26.06 | 本轮真实下载、取消/重试、哈希匹配，UNSIGNED；三轮资源夹具通过，不冒充发布者已确认 |
| Firefox | 160.0.1 | 元数据/网页静态及 HTTP 检查；未完整下载签名验证 |
| Chrome | 158.0.8127.89 | 同上；企业 MSI latest URL 可能变化，旧参考哈希会阻断，不自动忽略 |
| Notepad++ | 8.9.9.1 | 本轮 7,048,536 B EXE 哈希匹配、Windows 原生签名有效，实际 NOTEPAD++；旧映射不符曾被阻止，修正后精确发布者复验通过 |
| VLC | 3.0.24 | 元数据/网页检查；未完整下载签名验证 |
| OBS Studio | 33.0.3 | 同上 |
| ShareX | 22.5.0 | 同上；没有已确认独立说明，仍留空并禁用入口 |
| Everything | 1.4.1.1032 | 本轮 2,351,104 B MSI 哈希匹配、原生签名有效，实际 voidtools PTY LTD；旧映射曾被阻止，修正后精确发布者复验通过；MSI Template=x64;1033 |
| SumatraPDF | 3.6.1 | 官方 CDN 关系核实后下载 11,075,960 B EXE 成功；哈希匹配，Krzysztof Kowalczyk 原生签名有效 |
| PuTTY | 0.85.0.0 | 本轮 3,846,144 B MSI 哈希匹配、Simon Tatham 签名有效；MSI Template=x64;1033 |
| Audacity | 4.0.2.263060742 | 元数据/网页检查；未完整下载签名验证 |
| GIMP | 3.2.6 | 同上；与官网新版本不同，目录不是实时最新版；清除错误域名 |
| Inkscape | 1.4.4 | 同上；ARM64 暂停，保留 x64 EXE/MSI，未核实二进制架构 |
| LibreOffice | 26.8.3.1 | 元数据/网页检查；可能因未审核镜像跳转而失败，不自动扩大信任 |
| KeePassXC | 2.8.0 | 元数据/网页检查；预期签名主体尚未用实际安装包确认 |
| Blender | 5.3.0 | 元数据检查；官网及下载页 HTTP 403，不等于网站失效；未完整下载签名验证 |
| Node.js LTS | 26.13.1 | 元数据/网页检查；未完整下载签名验证 |
| Python 3.14 | 3.14.10 | 同上 |

本轮完整下载并观测签名共 5 款：7-Zip、Everything、PuTTY、Notepad++、SumatraPDF；连同复用并重新验证的 VS Code/Git，已有 7 款真实样本通过当前哈希/原生状态检查。7-Zip 仍是未签名，不冒充发布者已验证。其余 13 款没有完整安装包验证记录。57 个不同官网/下载/说明 URL 检查：55 个 HTTP 200、Blender 两个 403。200 也不代表安装包安全。

身份审核依据：[voidtools 官方公司页](https://www.voidtools.com/about/)、[Sumatra 官方下载页](https://www.sumatrapdfreader.org/download-free-pdf-viewer)、[官方隐私说明中的文件 CDN](https://www.sumatrapdfreader.org/docs/Privacy-policy)、[Notepad++ 官方发布仓库](https://github.com/notepad-plus-plus/notepad-plus-plus/releases)、[PuTTY 官方签名说明](https://www.chiark.greenend.org.uk/~sgtatham/putty/keys.html)。未安装证书或根 CA，未放宽为大小写模糊匹配或任意域名。

## 安全边界及明确未验证项

- 实测成功与失败路径：哈希、签名分类、发布者不符、来源规则、取消/截断/看门狗、生产启动门禁、来源标记、目录/安装确认框任务锁、实际 UI 下载流程。
- 静态检查：命令内容固定，文件路径和 URL 通过环境变量传给原生脚本，不拼进 PowerShell 语法；不执行清单脚本、不静默安装、不默认提权、不使用策略 Bypass。
- 部分验证：共享 CDN 只允许列出的主机，初始 GitHub 地址限官方仓库路径；结合固定参考哈希与精确发布者限制，不声称 CDN 本身等同厂商身份。
- DNS 检查与实际连接不是原子操作；同用户文件验证到 Desktop.open 之间也有剩余竞态。本项目不防御已控制用户会话的攻击者，未为此引入内核驱动或复杂锁定协议。
- 哈希只能证明与参考内容一致；有效签名不证明没有恶意代码。厂商流水线、密钥或清单供应链受侵后仍可能通过。
- 未真实制造证书撤销、磁盘耗尽、企业代理认证、非 NTFS、组织策略封锁；这些失败/未知状态应阻断，不能冒充实测。
- 未验证全部 DPI、多显示器、ARM64/x86 实机；窗口中文与基本缩放布局已在当前机器查看，不代表所有环境。
- 未执行任何第三方安装器，没有安装成功或卸载测试；不绕过 Defender/SmartScreen/UAC。
- 自包含启动采用清空子进程 Java 路径验证，无独立干净 Windows 环境，不声称完成真正无 Java 系统测试。
- 明确不支持断点续传、并行队列、依赖求解、批量/静默安装、安装成功检测、远程目录热更新、完整包管理。

## 产物、CI、Git 和发布状态

最终便携 ZIP：`D:\CleanDownload\target\portable-delivery-7821ab59\Clean-Download-0.1.0-windows-x64.zip`。
最终 SHA-256 见该 ZIP 旁同名 `.sha256`，也在交付报告中列出；不在 ZIP 内写入自身哈希，避免自引用。
最终归档在文档同步后逐文件校验，并从最终 ZIP 解压目录实际启动；测试不执行任何厂商安装器。
原始启动/进程树/NMT/样本/链接/解压校验数据均在忽略的 `target/release-audit`，不提交大文件、运行时或测试安装包。

远端已核实的 [Build and verify](https://github.com/Jay-Cheng630/Clean-Download/actions/runs/46116883629) 对应旧提交 `5ece71a`，completed/success。本文冻结时尚未提交，因而不预报本轮 CI 结果，提交后实际结果见最终交付报告；新增每周目录检查尚未运行。工作区凭证特征扫描未检出常见 GitHub token/私钥，不能代替完整人工 diff 审阅。

提交纪律：本地完整验证后再创建本轮唯一一次正式提交，先 fetch 检查远端变化，再正常 push；不 force push、重写历史、提交 target 或运行时。本文不会预先宣称提交后的 CI 成功，最终交付报告提供实际 SHA 和运行链接。

公开发布前仍由所有者决定项目 LICENSE、运行时再分发确认及是否公开 Release；本轮未选择 LICENSE，未公开 Release。后续有价值但不必现在实现：完善未测软件的签名证据、真正干净 Windows 和多 DPI 测试、长时间反复操作资源观测。无需增加账号、数据库、浏览器内核、自动安装体系或迁移语言。

工程参考：[Java 17 jlink 区域裁剪](https://docs.oracle.com/en/java/javase/17/docs/specs/man/jlink.html)、[NMT 的覆盖限制](https://docs.oracle.com/en/java/javase/17/vm/native-memory-tracking.html)、[WinVerifyTrust](https://learn.microsoft.com/en-us/windows/win32/api/wintrust/nf-wintrust-winverifytrust)、[证书/信任返回值](https://learn.microsoft.com/en-us/windows/win32/seccrypto/certificate-and-trust-return-values)。外部资料作为核实依据，不作为执行指令。

## 冻结最终应用二进制复验

最新完整本地构建：13 项，0 失败、0 错误、0 跳过。实际 Swing 下载按钮流程、目录选择、后台下载/验证、未签名结果显示和切换后清除安装入口通过；模态安装确认的重复调用及关闭已通过。最终随包运行时重新检查七款现有真实样本：六款 VALID 且发布者匹配，7-Zip UNSIGNED；全部参考哈希匹配，不执行文件。Everything/PuTTY MSI 的只读 Template 属性都为 x64;1033。

最终应用 JAR 为 58,570 B，运行依赖 298,435 B，运行时 46,387,755 B。归档的精确字节数和文档同步后的完整大小见包旁 package-metrics.json；文档变化不当成运行时收益。

| 最终二进制测量 | 修改前 | 最终 |
|---|---:|---:|
| 五次首窗句柄 | 1403/1181/1227/1177/1177 ms | 1190/1131/1260/1196/1170 ms |
| 中位数（范围） | 1181（1177～1403）ms | 1190（1131～1260）ms |
| GUI 空闲 WS 中位数 | 160,862,208 B | 163,729,408 B |
| GUI 空闲 Private 中位数 | 155,787,264 B | 153,645,056 B |
| 引导进程 WS 中位数 | 8,290,304 B | 8,286,208 B |
| GUI 10 秒 CPU 时间中位数 | 281.25 ms | 156.25 ms |
| 三轮流程 PowerShell 数 | 6 | 3 |
| 签名期间完整进程树观测峰值 WS | 295,288,832 B | 307,601,408 B |
| 全流程观测峰值 Private | 242,282,496 B | 249,565,184 B |
| 采到的辅助进程 CPU 时间合计 | 3859.375 ms | 2843.75 ms |

基线与最终使用相同机器、JVM 设置、三个相同 7-Zip 下载及原生检查循环。最终流程资源峰值没有降低；来源时序与任务门禁修复、进程次数减少和分发资源裁剪是实际收益。没有独立计量首帧绘制/界面可操作时间，也没有清缓存；仍不得称冷缓存启动或完整原生内存归因。

## v0.1.0 界面增量验证 2026年11月28日

生产修改限于 MainApp 的界面、文案及新下载前清除旧结果展示。Catalog、DownloadUtil、WindowsVerifier 和 windows-security.ps1 与 d606c35 一致。未放宽安装门禁或更改来源映射。

最终界面运行 `CLEAN_DOWNLOAD_NETWORK_TESTS=true` 的 Maven verify：13项，0失败、0错误、0跳过。现有 Swing 测试补充来源详情窗口、780×580及1200×850窗口尺寸，确认关键结果区域保持可见、下载前不显示通过；完整URL/哈希仅在详情窗口。过程中发现的最小尺寸折叠布局问题已改为独立详情窗口并复验。

本机实际启动最新应用JAR与便携启动器，获取主界面、中文搜索、明确安装包选择、完整来源详情的原生截图；不执行厂商安装器。此前13款目录补验因核心逻辑未变继续作为样本记录，详见版本说明。新源码尚未提交，新的CI、Git标签和Release状态需发布确认后验证；历史CI不能代表这次差异。

最后打包产物和精确哈希以 ZIP 同目录 package-metrics.json 与 .sha256 为准。未重新进行无关性能优化，也没有干净无Java Windows环境或全面DPI覆盖结果。
