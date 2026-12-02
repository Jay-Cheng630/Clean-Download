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

## 安全验证实现

下载与原生验证边界、失败策略及已知竞态统一见 [SECURITY.md](../SECURITY.md)。四个生产类分别负责界面和任务、目录校验、下载及哈希、Windows 原生验证；不增加无实际需求的业务层。

## 构建与测试

保留 Java 17 / Swing / Maven，源码编码 UTF-8。入口 `com.cleanhub.MainApp`。

```powershell
mvn -B -ntp verify
java -Xms16m -Xmx128m -Dfile.encoding=UTF-8 -jar target/cleanhub-0.1.3.jar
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

## 文档维护

README 面向使用；SECURITY 记录安全边界和反馈；本页记录开发与维护；VALIDATION 记录本版实测并链接原封保存的历史记录；版本说明仅记录对应版本变更；THIRD-PARTY-NOTICES 记录许可。界面决策见 [UI-DESIGN.md](UI-DESIGN.md)。私人软著材料只保留在忽略的 target 中，不提交或随便携包分发。
