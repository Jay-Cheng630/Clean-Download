# Clean-Download

轻量、免费、无广告、无捆绑的软件搜索与下载工具，面向 Windows x64。
它不是电脑管家、应用商城或完整包管理器。项目自身不添加广告和捆绑；第三方安装器可能有推广内容或其他许可要求。

## 使用

便携 ZIP 解压后运行 `Clean-Download.exe`，无需预装 Java 或 Maven。

1. 输入英文、中文名称或常见别名。
2. 查看软件版本与厂商，选择目标架构及范围/安装器类型。不会自动选第一个 EXE。
3. 可打开系统默认浏览器访问官网、官方下载页及已确认的安装说明；未确认独立说明时按钮禁用。
4. 点击下载，选择保存目录，等待下载及验证。可取消，失败后重新下载。
5. 查看各项结果后，自主确认是否启动厂商安装器。启动前再次验证文件与签名。

范围显示“当前用户”“所有用户”或“范围未声明”，类型显示 EXE / MSI；所有用户安装可能需要 UAC。
x64 适用于常见 Intel/AMD 64 位电脑，ARM64 适用于 ARM 电脑，x86 是 32 位安装器；架构框提示可查看解释。
目录中的范围是清单元数据；本应用不传入静默或提权参数，最终安装范围由厂商交互式安装器决定。
应用不常驻托盘，不提供后台自动更新、自动安装或系统清理。

## 软件目录与来源

首版收录 20 款：VS Code、Git、7-Zip、Firefox、Chrome、Notepad++、VLC、OBS Studio、ShareX、Everything、SumatraPDF、PuTTY、Audacity、GIMP、Inkscape、LibreOffice、KeePassXC、Blender、Node.js LTS、Python 3.14。

- `tools/identities.json` 保存人工维护的官网、下载页、身份线索、精确下载路径与 CDN 主机、预期签名名称。
- `src/main/resources/catalog.json` 是 WinGet 社区清单的选定子集，记录固定提交、版本、架构、范围、安装器类型、URL、SHA-256 和参考值出处。
- 不携带整个 WinGet 仓库，不携带第三方安装包，不运行清单中的脚本或安装参数。
- 元数据随应用发布，不是实时最新版本。遇到失效链接或版本落后，请使用官方入口，等待目录更新。
- 无可信来源时不猜测链接，不使用搜索引擎排名自动授信。

### 更新目录

使用已有 JDK 17 / Maven 3.9：

```powershell
./tools/update-catalog.ps1 -Maven '<Maven的mvn.cmd完整路径>'
```

也可通过 `-Commit <WinGet提交SHA>` 固定快照，`-Limit 3` 在固定提交上先验证前三款。
工具使用 GitHub 官方 API，自动解析安全 YAML 子集并检查来源映射和安装器选项歧义；新域名或不支持的类型会使生成失败，保留旧目录。
中间缓存只在 `target` 内。未认证 API 有限流，遇到 403/429 应等待后重试，不把访问令牌写入源码。
更新后检查完整差异和厂商官网，运行测试；身份关系或签名主体发生变化不能仅根据新清单放行。
目录生成工具的 SnakeYAML 不随客户端打包。

只生成候选差异而不覆盖随包目录：

```powershell
./tools/update-catalog.ps1 -Commit '<完整WinGet提交SHA>' -Output target/catalog-candidate.json
```

工具核对清单 PackageIdentifier、版本和类型，全部通过后原子写入。`tools/identities.json` 可记录暂时禁用的架构；
目前 Inkscape 的 ARM64 条目因文件名与清单架构矛盾而暂停，核实前不提供该选项。
`Review catalog freshness` 工作流配置为每周生成候选目录和差异附件，不自动修改身份映射、提交、合并或发布。
工作流是否已运行通过，以对应提交的实际 Actions 结果为准。

## 安全验证及边界

各项独立显示：来源映射与审核日期、WinGet 快照日期、SHA-256、Authenticode、实际签名发布者。

- 仅 HTTPS，正常验证证书，禁止 HTTP 降级、未授权域名/路径及本机/私网目标，最多 5 次重定向。
- 只接受随包目录中的下载目标。共享 GitHub 主机按官方仓库发布路径限制，跳转后的 CDN 仍受允许列表限制。
- 单任务、64 KiB 流式缓冲；连接 20 秒，响应头 30 秒，读流无进展 30 秒超时；最大 4 GiB。系统/JVM 代理配置适用，不提供证书忽略开关。
- 随机临时文件位于用户选择目录；写入内容前保留 Internet 来源标记，流式计算 SHA-256；忽略远端文件名，不覆盖现有文件。不完整或哈希不符的临时文件删除。
- SHA-256 参考值来自 **WinGet 社区清单，不是厂商公布的安全认证**。没有可信参考值不得安装。
- Windows 内置 PowerShell 执行随包固定命令，调用 WinVerifyTrust 和系统 Authenticode。无 `ExecutionPolicy Bypass`，不修改系统策略；受组织策略限制时显示未知并禁止启动。
- 检查发布者精确身份，证书撤销/签名无效/发布者明确不符/未知状态都禁止应用启动。签名轮换需维护者审核身份映射。
- 合法未签名文件只有在来源受限、哈希匹配，并经用户针对未签名风险单独确认后允许启动。
- Windows Attachment Services 检查与 Internet 来源标记必须成功，应用才提供启动入口。非 NTFS 目录或系统策略可能使该步骤失败。
- 启动前重新计算哈希、执行附件及签名检查，再核对哈希；确认框出现前锁定任务，防止重复进入。检查通过后只请求启动一次，不检测安装成功；不关闭 Defender，不绕过 SmartScreen/UAC，不默认以管理员身份运行。

**哈希匹配只表明与参考内容一致，签名有效也不意味着没有恶意代码。**
如果官方发布流水线、签名密钥或清单供应链遭入侵，上述检查仍可能通过。
下载文件与验证结果在本机同一用户权限下存放，无法防御已控制本机用户会话的攻击者；启动前复核降低但不能消除文件替换竞态。
不同域名不必然构成独立证据。DNS 检查和 JVM 实际连接并非原子操作，域名信任、TLS 和参考哈希共同约束下载。

## 构建与测试

保留 Java 17 / Swing / Maven，源码编码 UTF-8。入口 `com.cleanhub.MainApp`。

```powershell
mvn -B -ntp verify
java -Xms16m -Xmx128m -Dfile.encoding=UTF-8 -jar target/cleanhub-0.1.0.jar
```

运行普通 JAR 时需要旁边的 `target/lib` 和 Java 17；不要只复制 JAR。
可用 IDEA 内置 Maven 的完整路径调用，无需修改 PATH。IDEA 打开根 `pom.xml` 并选择现有 JDK 17。

默认测试覆盖来源规则、架构/别名、哈希、取消/截断流、签名分类和安装门禁；Windows 上还测试真实签名、篡改和未签名的受控 JDK 副本，以及附件来源标记。样本不会执行。

可选真实网络测试会下载 7-Zip（仍不执行）：

```powershell
$env:CLEAN_DOWNLOAD_NETWORK_TESTS='true'
mvn -B -ntp verify
Remove-Item Env:CLEAN_DOWNLOAD_NETWORK_TESTS
```

## 便携打包

```powershell
./tools/package-portable.ps1 -Maven '<mvn.cmd完整路径>' -JdkHome '<现有JDK17目录>'
```

可选 `-MavenRepository` 指定项目内缓存。脚本先构建/测试，再用 jdeps、jlink、jpackage 生成新的独立输出目录，保留运行时许可，输出便携 ZIP、SHA-256 和体积数据。
产物位于 `target/portable-*/`，不提交 Git。使用压缩运行时，保留 TLS EC、完整字符集模块和中英文区域数据；
可用 `-Locales '*'` 评估完整区域数据。运行依赖解析到全新目录，避免历史 `target/lib` 残留进入便携包。
包内 `runtime/JDK-BUILD-INFO.txt` 记录实际 JDK 版本及源码构建标识。
不需要 WiX、不安装系统工具；本版不制作 EXE/MSI 安装包，也不自动发布 Release。
GitHub Actions 在 Windows 构建和上传临时 artifact，不自动发布版本。

## 验证记录与已知限制

实际测量及验证边界见 `docs/VALIDATION.md`。构建成功不等于已经在所有 Windows、DPI、网络和安全策略上通过测试。
没有干净的无 Java Windows 环境时，不能把本机便携启动说成无 Java 环境测试通过。
仅 x64 便携客户端；可为其他架构下载对应安装包，但未在 ARM64/x86 机器验证安装。
不实现断点续传、多线程加速、依赖求解、自动安装、安装成功检测或远程目录热更新。
失败或取消后的重试从头下载；哈希已通过、后续 Windows 验证失败的完整文件保留，但不允许通过应用启动。
有些厂商网页对自动请求返回 403；没有把所有网页响应或所有安装器签名都冒充已验证。

## 许可

项目 LICENSE 尚待所有者选择，本轮不擅自添加开源许可。
依赖、WinGet 元数据和运行时许可见 `THIRD-PARTY-NOTICES.md` 与 `licenses/`；便携运行时完整法律文本保留在 `runtime/legal/`。
