通过获取官方下载链来获取干净的官方软件安装包

当前为 Swing 原型，尚未实现安装包下载、签名验证或安装功能。

## 构建与运行

使用 JDK 17 和 Maven 3.9，在项目根目录执行：

```powershell
mvn package
java -jar target/cleanhub-1.0-SNAPSHOT.jar
```

入口类为 `com.cleanhub.MainApp`，源码与构建编码为 UTF-8。
当前 JAR 需要 Java 17 运行环境，尚未制作自包含便携版。

如果 Maven 未加入 PATH，可使用 IntelliJ IDEA 自带 Maven 的完整路径：

```powershell
& '<IDEA安装目录>\plugins\maven-plugin\lib\maven3\bin\mvn.cmd' package
```

在 IntelliJ IDEA 中打开项目根目录的 `pom.xml`，选择已有 JDK 17；迁移前的旧目录不再用于开发。
