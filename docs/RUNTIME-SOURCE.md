# 运行时对应源码与第三方许可核查

此页记录 v0.1.0 使用的运行时及对应源码交付方式。相关源码附件与二进制在同一发布页提供。

## 项目与第三方边界

项目特定代码采用MIT。它不改变Gson、WinGet元数据、Temurin或其模块中第三方代码的许可。
Gson 2.11.0 JAR未修改，保留Apache-2.0文本及来源声明；WinGet选定清单保留MIT版权/许可，不携带厂商安装包。
裁剪运行时保留全部 runtime/legal 和原始JDK构建信息。Classpath例外允许符合条件的独立模块按各自条款分发，
不免除JDK本身的GPL对应源码义务；不把整个运行时重新标为项目MIT。

## 精确版本对应

- 随包版本：Eclipse Temurin 17.0.20.1+1，Windows x64。
- runtime/JDK-BUILD-INFO.txt 的 SOURCE 前缀：79597447bd94。
- 官方源码tag jdk-17.0.20.1+1_adopt 解析完整提交：79597447bd94ff9f8216e2e3a573d5261ee49f2e。
- Windows官方二进制元数据与官方sources元数据的版本、scmRef和buildRef一致。
- Temurin构建提交：e6ba7dec3d07654074559310376a3ae89da5f4ac。
- 官方完整源码包：OpenJDK17U-jdk-sources_17.0.20.1_1.tar.gz，109272338字节，SHA-256为
  21e2a065d244ab048e737f21af5d1fc74daaeb6707de36477ead8db1dca71214。
- 源码包含完整OpenJDK源码、HotSpot原生代码及configure/make，不以JDK中的lib/src.zip代替完整对应源码。
- sources元数据的os=linux是上游sources资产的生成记录；同一scmRef和buildRef已与Windows构建元数据交叉核对。
  未宣称在本机独立重编译整个Windows JDK并实现逐字节复现。

## 对应源码交付

按GPLv2第3条及其下载场景的等同获取原则，在与二进制相同的GitHub Pre-release提供：

1. 上述未改动官方OpenJDK完整源码包及上游SHA-256参考文件。
2. temurin-build-e6ba7dec.zip：固定构建脚本提交的官方仓库归档。
3. Clean-Download-0.1.0-runtime-source-info.zip：本地jlink/jpackage配方、模块、区域、实际JDK release、上游构建元数据和来源说明。

保留源码包原许可，说明未修改OpenJDK源码，只进行了jlink标准模块/区域/调试信息裁剪与压缩。
不只留一个可能失效的“去上游找源码”链接，不依赖无能力履行的三年书面提供承诺。
确认后必须先完成源码资产上传、检查能从同一发布页获取，再将Release改为公开Pre-release。
若GitHub上传失败或无法提供匹配完整源码，保持草稿，不公开带运行时的二进制。

## 上游依据

- GPLv2文本和Classpath例外：随包 runtime/legal/java.base/LICENSE。
- GNU许可FAQ：https://www.gnu.org/licenses/gpl-faq.html
- 官方发行：https://github.com/adoptium/temurin17-binaries/releases/tag/jdk-17.0.20.1%2B1
- 源码提交：https://github.com/adoptium/jdk17u/commit/79597447bd94ff9f8216e2e3a573d5261ee49f2e
- 构建脚本：https://github.com/adoptium/temurin-build/commit/e6ba7dec3d07654074559310376a3ae89da5f4ac
- Gson：https://github.com/google/gson/blob/gson-parent-2.11.0/LICENSE
- WinGet：https://github.com/microsoft/winget-pkgs/blob/master/LICENSE

核查日期2026年11月28日。这里记录实际交付方案和证据，不替代权利人确认，也不作所有法域下的法律保证。
