# 运行时对应源码与第三方许可核查

此页记录 v0.1.1 使用的运行时及对应源码交付方式。相关源码附件与二进制在同一发布页提供。

## 项目与第三方边界

项目特定代码采用MIT。它不改变Gson、WinGet元数据、Temurin或其模块中第三方代码的许可。
Gson 2.11.0 JAR未修改，保留Apache-2.0文本及来源声明；WinGet选定清单保留MIT版权/许可，不携带厂商安装包。
裁剪运行时保留全部 runtime/legal 和原始JDK构建信息。Classpath例外允许符合条件的独立模块按各自条款分发，
不免除JDK本身的GPL对应源码义务；不把整个运行时重新标为项目MIT。

## 精确版本对应

- 随包版本：Eclipse Temurin 17.0.21.1+2，Windows x64。
- runtime/JDK-BUILD-INFO.txt 的 SOURCE 前缀：41b754a57540。
- 官方源码tag jdk-17.0.21.1+2_adopt 解析完整提交：41b754a575400c3a2caa2685b0edabbd1f7c6e68。
- Windows官方二进制元数据与官方sources元数据的版本、scmRef和buildRef一致。
- Temurin构建提交：8d9fd6fa96e5066571a13823b07c2934e5958d8b。
- 官方完整源码包：OpenJDK17U-jdk-sources_17.0.21.1_2.tar.gz，109918905字节，SHA-256为
  8f1f079f28e006318c4f79f0736dbc1300cb4a07f8b7e3ff4d8efc3ef914ea73。
- 源码包含完整OpenJDK源码、HotSpot原生代码及configure/make，不以JDK中的lib/src.zip代替完整对应源码。
- sources元数据的os=linux是上游sources资产的生成记录；同一scmRef和buildRef已与Windows构建元数据交叉核对。
  未宣称在本机独立重编译整个Windows JDK并实现逐字节复现。

## 对应源码交付

按GPLv2第3条及其下载场景的等同获取原则，在与二进制相同的GitHub Pre-release提供：

1. 上述未改动官方OpenJDK完整源码包及上游SHA-256参考文件。
2. temurin-build-8d9fd6fa.zip：固定构建脚本提交的官方仓库归档。
3. Clean-Download-0.1.1-runtime-source-info.zip：本地jlink/jpackage配方、模块、区域、实际JDK release、上游构建元数据和来源说明。

保留源码包原许可，说明未修改OpenJDK源码，只进行了jlink标准模块/区域/调试信息裁剪与压缩。
不只留一个可能失效的“去上游找源码”链接，不依赖无能力履行的三年书面提供承诺。
源码资产先上传至草稿，核对完整性后再公开 Pre-release。
若GitHub上传失败或无法提供匹配完整源码，保持草稿，不公开带运行时的二进制。

## 上游依据

- GPLv2文本和Classpath例外：随包 runtime/legal/java.base/LICENSE。
- GNU许可FAQ：https://www.gnu.org/licenses/gpl-faq.html
- 官方发行：https://github.com/adoptium/temurin17-binaries/releases/tag/jdk-17.0.21.1%2B2
- 源码提交：https://github.com/adoptium/jdk17u/commit/41b754a575400c3a2caa2685b0edabbd1f7c6e68
- 构建脚本：https://github.com/adoptium/temurin-build/commit/8d9fd6fa96e5066571a13823b07c2934e5958d8b
- Gson：https://github.com/google/gson/blob/gson-parent-2.11.0/LICENSE
- WinGet：https://github.com/microsoft/winget-pkgs/blob/master/LICENSE

核查日期2026年11月29日。这里记录实际交付方案和证据，不替代权利人确认，也不作所有法域下的法律保证。

本地构建使用项目 target 中校验后的便携 JDK，不替换系统 Java。源码包上游 SHA-256、Windows 二进制与源码元数据、完整提交及构建脚本固定归档均单独核对。v0.1.0 的运行时与对应源码保持在旧 Release，不能与本版本混用。

## v0.1.2 本地候选

继续使用上表同一 Temurin 17.0.21.1+2 JDK、模块和 en,zh 区域；未修改 OpenJDK 源码。可复用已核验的完整源码包和固定 Temurin 构建脚本原文件；候选资产另行准备 Clean-Download-0.1.2-runtime-source-info.zip，记录本版源码、打包配方、JDK release 和模块。公开发布时仍须在同一发布页提供相应材料，不能仅把旧版配方改名。当前仅本地准备，未上传或发布。

## v0.1.3

沿用 v0.1.2 的 Temurin 17.0.21.1+2、模块、en,zh 区域和完整法律文件，不修改 OpenJDK 源码。v0.1.2 已公开，其上文候选状态仅为历史记录。v0.1.3 发布页继续提供同一完整上游源码、固定 Temurin 构建脚本，并单独提供本版源码、打包配方、JDK release 和模块信息。旧版资产保持不变。
