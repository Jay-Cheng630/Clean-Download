# Third-party notices

Clean-Download 项目本身的许可证由仓库所有者决定，目前未选择开源许可证。
以下第三方许可不代表本项目采用相同许可。

## 随应用分发

- Gson 2.11.0，Google，Apache License 2.0。用于读取随包 JSON 目录和 Windows 验证结果。
  https://github.com/google/gson
- Error Prone annotations 2.27.0，Google，Apache License 2.0。Gson 声明的传递注解依赖。
  https://github.com/google/error-prone
- 软件版本、安装器 URL 和 SHA-256 来自 Microsoft WinGet 社区清单仓库，MIT License。
  本仓库保留其许可文本。厂商软件各自的许可不因清单的 MIT 许可而改变。
  https://github.com/microsoft/winget-pkgs

许可全文见 `licenses/`。目录不是厂商安全认证，也不授予安装包再分发许可；本应用不携带第三方安装包。

## 仅用于构建、目录生成与测试

- SnakeYAML 2.4，Apache License 2.0；只解析选定 WinGet YAML，不随应用分发。
  https://bitbucket.org/snakeyaml/snakeyaml
- JUnit Jupiter 5.11.4，Eclipse Public License 2.0；只运行测试，不随应用分发。
  https://junit.org/junit5/
- Maven 及其构建插件不随应用分发。

## 便携包的 Java 运行时

本机使用现有 Eclipse Temurin 17.0.20.1+1 Windows x64，未升级 JDK。
运行时依据 GNU GPL v2 with Classpath Exception 分发，并保留 `runtime/legal/` 中各模块全部许可和 notices。
准确版本及源码构建标识见 `runtime/release`。
现有 JDK 的源码仓库为 https://github.com/adoptium/jdk17u ，源提交前缀 `79597447bd94`；
构建脚本仓库为 https://github.com/adoptium/temurin-build ，提交 `e6ba7dec3d07654074559310376a3ae89da5f4ac`。
https://adoptium.net/about/legal/

使用不同受支持 Temurin 17 补丁版本重新打包时，需同步确认版本、对应源码和运行时许可。
公开发布前仍需由项目所有者确认项目许可及运行时再分发要求；本轮仅生成本地便携包与 CI 构建产物，不发布 Release。
