# 开发维护与安全边界

补充项目首页的目录维护、网络限制及构建细节。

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
java -Xms16m -Xmx128m -Dfile.encoding=UTF-8 -jar target/cleanhub-0.1.1.jar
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
不需要 WiX、不安装系统工具；便携分发不依赖 WiX；安装包制作不属于当前功能。
GitHub Actions 在 Windows 构建和上传临时 artifact，不自动发布版本。
