# 开发与维护

## 构建与测试

使用 JDK 17 和 Maven，源码编码为 UTF-8，界面使用 Swing 和 FlatLaf。可在 `-jar` 前加 `-Dcleanhub.nativeUI=true` 切换到系统外观并关闭玻璃效果。入口为 `com.cleanhub.MainApp`。

```powershell
mvn -B -ntp verify
java -Xms16m -Xmx128m -Dfile.encoding=UTF-8 -jar target/cleanhub-0.3.1.jar
```

运行普通 JAR 时需要旁边的 `target/lib` 和 Java 17；不要只复制 JAR。
可用 IDEA 内置 Maven 的完整路径调用，无需修改 PATH。IDEA 打开根 `pom.xml` 并选择现有 JDK 17。

默认测试覆盖来源规则、架构/别名、哈希、取消/截断流、签名分类和安装门禁；Windows 上还测试真实签名、篡改和未签名的受控 JDK 副本，以及附件来源标记。样本不会执行。

可选真实网络测试会下载 7-Zip 和 Everything，核对取消、错误哈希、签名及发布者结果；不会执行安装包：

```powershell
$env:CLEAN_DOWNLOAD_NETWORK_TESTS='true'
mvn -B -ntp verify
Remove-Item Env:CLEAN_DOWNLOAD_NETWORK_TESTS
```

## 联网目录

`Sync signed catalog` 在 main 上每周二、五 04:17 UTC 运行，也可手动触发。读取 microsoft/winget-pkgs 的提交归档，用系统 Python 3 和 PyYAML 的 CBaseLoader 提取分文件清单。按包 ID 合并，仅选数字版本，忽略不支持的条目。可在本地运行 `python tools/catalog.py upstream.zip <完整提交> snapshot.gz` 检查生成结果。

签名步骤使用 GitHub Actions 密钥 `CD_CATALOG_ED25519_V1`。用客户端公钥核验后将 64 字节 Ed25519 签名和 gzip 数据写入独立的 `catalog-v1` 分支。不创建 Release。不要把签名私钥写入仓库、日志或构建产物。更换公钥需要更新客户端。

客户端在后台读取缓存与注册表，按条件请求下载索引。GitHub API 不可用时重试同一数据分支的原始文件，使用相同的公钥和版本检查。遇到限流或验签失败，检查工作流和数据分支，保留现有缓存。上游项目网站和社区清单不属于安装包来源白名单。

### 清单下载

目录格式仍为 v1。可选字段 `assets` 记录同一 GitHub 项目的发行文件、哈希、架构、安装范围与类型。生成器只收录可识别的 EXE 和 MSI 变体。客户端再次验证仓库、路径、扩展名及哈希格式。v0.3.0 忽略该字段。内置身份映射仍由人工维护，不能从社区条目覆盖。

## 维护内置目录

先生成候选文件，再与随包目录比较。使用 JDK 17 和 Maven 3.9。

```powershell
./tools/update-catalog.ps1 -Output target/catalog-candidate.json
git diff --no-index -- src/main/resources/catalog.json target/catalog-candidate.json
```

差异命令返回 1 表示内容不同。可加 `-Maven` 指定 mvn.cmd 路径，加 `-Commit` 固定 WinGet 提交。

**省略 `-Output` 会直接替换随包目录。** 只检查前三款时必须固定提交，并把结果另存。不要把抽样结果用于发布。

```powershell
./tools/update-catalog.ps1 -Commit '<完整 WinGet 提交 SHA>' -Limit 3 -Output target/catalog-sample.json
```

工具通过 GitHub API 读取清单，解析安全 YAML 子集并检查来源映射和安装包选项。不支持的架构、类型和语言条目会被跳过；所选软件没有可用安装包，或清单身份、来源、哈希、选项检查失败时，不覆盖旧目录。
中间缓存只在 `target` 内。未认证 API 有限流，遇到 403/429 应等待后重试，不把访问令牌写入源码。
更新后检查完整差异和厂商官网，运行测试；身份关系或签名主体发生变化不能仅根据新清单放行。
目录生成工具的 SnakeYAML 不随客户端打包。

工具核对清单 PackageIdentifier、版本和类型，全部通过后原子写入。`tools/identities.json` 可记录暂时禁用的架构；
目前 Inkscape 的 ARM64 条目因文件名与清单架构矛盾而暂停，核实前不提供该选项。
联网目录不会修改随包数据、身份映射或审核规则。

## 安全验证实现

联网数据由 `CatalogFeed` 验签并与内置规则合并。`Inventory` 只读匹配本机记录，`Discovery` 在本地筛选和排序。失败策略及已知竞态见 [SECURITY.md](../SECURITY.md)。

## 便携打包

```powershell
./tools/package-portable.ps1 -Maven '<mvn.cmd完整路径>' -JdkHome '<现有JDK17目录>'
```

可选 `-MavenRepository` 指定项目内缓存。脚本先构建/测试，再用 jdeps、jlink、jpackage 生成新的独立输出目录，保留运行时许可，输出便携 ZIP、SHA-256 和体积数据。
产物位于 `target/portable-*/`，不提交 Git。使用压缩运行时，保留 TLS EC、完整字符集模块和中英文区域数据；
可用 `-Locales '*'` 评估完整区域数据。运行依赖解析到全新目录，避免历史 `target/lib` 残留进入便携包。
包内 `runtime/JDK-BUILD-INFO.txt` 记录实际 JDK 版本及源码构建标识。
便携打包不需要 WiX，不生成安装包。
GitHub Actions 在 Windows 构建和上传临时 artifact，不自动发布版本。

## 文档维护

用户说明见 [README](../README.md)，安全边界见 [SECURITY](../SECURITY.md)，测试证据见 [VALIDATION](VALIDATION.md)，界面设计记录见 [UI-DESIGN](UI-DESIGN.md)。
