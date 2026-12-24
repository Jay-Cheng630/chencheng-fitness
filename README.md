# 陈程健身

中小型健身房会员办卡与打卡管理系统，供前台和店长在店内电脑的浏览器中使用。

项目名称：陈程健身
项目全称：中小型健身房会员办卡与打卡管理系统
英文仓库名：chencheng-fitness

## 技术栈

- Java 17
- Spring Boot 3.5.16
- Spring MVC
- Thymeleaf
- Spring JDBC / JdbcTemplate
- H2 文件数据库
- HTML、CSS、原生 JavaScript
- Maven Wrapper
- JUnit 5

## 当前进度

第 1 阶段已完成：

- 环境检查和需求分析
- 数据库表结构（admins、members、plans、cards、sales、visits）
- 页面布局规划
- Spring Boot 工程骨架和首页
- 4 个自动测试

会员管理、套餐管理、办卡续费、到店打卡、记录查询等业务功能会在后续阶段实现。当前首页只展示布局和阶段说明，统计数字还没有接入业务查询。

## 运行

要求本机已安装 JDK 17，项目自带 Maven Wrapper，不需要单独安装 Maven。

在项目根目录执行：

```powershell
.\mvnw.cmd test
.\mvnw.cmd spring-boot:run
```

启动后访问 http://localhost:8080 。

也可以用 IntelliJ IDEA 打开项目根目录的 `pom.xml`，等待右侧 Maven 依赖加载完成，运行 `ChenchengFitnessApplication` 的 `main` 方法。

## 数据库

- 数据文件：`data/fitness.mv.db`，第一次启动时自动创建，`data/` 已加入 `.gitignore`。
- 建表脚本：`src/main/resources/schema.sql`。
- 默认套餐：`src/main/resources/data.sql`，只在套餐表没有同名套餐时插入。
- 开发阶段 H2 控制台：http://localhost:8080/h2-console ，JDBC URL 填 `jdbc:h2:file:./data/fitness`，用户名 `sa`，密码留空。

## 目录

```text
src/main/java/com/chencheng/fitness/
  ChenchengFitnessApplication.java   启动类
  controller/HomeController.java     首页控制器
src/main/resources/
  application.properties             端口、数据库和 Thymeleaf 配置
  schema.sql                         建表脚本
  data.sql                           默认套餐
  templates/index.html               首页
  static/css/app.css                 公共样式
src/test/java/com/chencheng/fitness/ 自动测试
```

需求分析、提示词记录、验收复习资料和演示截图放在仓库外的 `E:\deepseek-exerciseproject\陈程健身-课程材料`，不提交到 GitHub。