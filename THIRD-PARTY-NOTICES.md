# Third-party notices

Clean-Download 项目特定代码采用 MIT License，Copyright (c) 2026 Jay-Cheng630，全文见根目录 `LICENSE`。
以下第三方成果保留各自许可，项目 MIT 不替代这些条款。

## 随应用分发

- FlatLaf 3.6.2，FormDev Software GmbH，Apache License 2.0。用于 Swing 窗口和控件。许可全文见 [Apache-2.0](licenses/Apache-2.0.txt)。
  https://github.com/JFormDesigner/FlatLaf

- Gson 2.11.0，Google，Apache License 2.0。用于读取随包 JSON 目录和 Windows 验证结果。
  https://github.com/google/gson
- 软件版本、项目网址、清单下载选项、安装器 URL 和 SHA-256 来自 Microsoft WinGet 社区清单仓库，MIT License。
  本仓库保留其许可文本。厂商软件各自的许可不因清单的 MIT 许可而改变。
  https://github.com/microsoft/winget-pkgs

许可全文见 `licenses/`。目录不是厂商安全认证，也不授予安装包再分发许可；本应用不携带第三方安装包。

## 仅用于构建、目录生成与测试

- [PyYAML](https://github.com/yaml/pyyaml)，MIT License。仅用于生成联网目录，不随应用分发。
- SnakeYAML 2.4，Apache License 2.0；只解析选定 WinGet YAML，不随应用分发。
  https://bitbucket.org/snakeyaml/snakeyaml
- JUnit Jupiter 5.11.4，Eclipse Public License 2.0；只运行测试，不随应用分发。
  https://junit.org/junit5/
- Maven 及其构建插件不随应用分发。

## 便携包的 Java 运行时

v0.1.1 至 v0.3.1 便携包使用 Eclipse Temurin 17.0.21.1+2 Windows x64，不修改系统 Java。
运行时依据 GNU GPL v2 with Classpath Exception 分发，并保留 `runtime/legal/` 中各模块全部许可和 notices。
每个包的准确 JDK 版本、源码与构建仓库标识见 `runtime/JDK-BUILD-INFO.txt`，裁剪后的模块见 `runtime/release`。
本次本地 JDK 的源码仓库为 https://github.com/adoptium/jdk17u ，源提交前缀 `41b754a57540`；
构建脚本仓库为 https://github.com/adoptium/temurin-build ，提交 `8d9fd6fa96e5066571a13823b07c2934e5958d8b`。
https://adoptium.net/about/legal/

使用不同受支持 Temurin 17 补丁版本重新打包时，脚本复制该 JDK 原始 release 文件作为构建来源记录；仍须确认对应源码和运行时许可。
运行时的对应源码和构建信息应与其二进制一起提供下载，具体版本和文件见下节。

## 对应源码交付

v0.1.1 的源码交付方案见 `docs/RUNTIME-SOURCE.md`：在同一发布页提供准确版本的完整 OpenJDK 源码、固定 Temurin 构建脚本与运行时配方。Classpath Exception 不免除对应源码义务，第三方许可分别适用。

v0.1.2 运行时未升级，完整源码及构建脚本可复用原始资产；本版配方单独归档，发布时按 docs/RUNTIME-SOURCE.md 同页提供。

## v0.1.3 品牌图标

v0.1.3 沿用 Temurin 17.0.21.1+2 与 Gson 2.11.0；运行、测试和构建依赖版本不变。
图标由项目所有者选定并提供，本版在原图上进行透明像素清理、等比裁切和多尺寸转换。GPT/Codex 参与开发和资源处理；不因 AI 辅助处理或项目 MIT 许可而宣称图标已注册商标、享有排他权利或不存在近似标识。
