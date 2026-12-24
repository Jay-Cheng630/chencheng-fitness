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

第 2 阶段已完成：

- H2 文件数据库，数据保存在项目下的 `data/fitness.mv.db`
- 6 张业务表：admins、members、card_types、member_cards、transactions、check_ins
- 5 个数据对象：Member、CardType、MemberCard、TransactionRecord、CheckIn
- 后端分层：controller、service、repository、model，没有额外创建接口
- 基础接口：会员登记和查询、卡种新增和改价、办卡和续费、到店打卡、交易查询
- 11 个自动测试
- 首页更新为第 2 阶段说明

页面表单还没有接入，会员、卡种、办卡、打卡目前通过 `/api/...` 接口使用，首页统计仍为占位。管理员登录在后续阶段实现。

## 运行

要求本机已安装 JDK 17，项目自带 Maven Wrapper，不需要单独安装 Maven。

在项目根目录执行：

```powershell
.\mvnw.cmd test
.\mvnw.cmd spring-boot:run
```

启动后访问 http://localhost:8080 。

也可以用 IntelliJ IDEA 打开项目根目录的 `pom.xml`，等待右侧 Maven 依赖加载完成，运行 `ChenchengFitnessApplication` 的 `main` 方法。

## 主要接口

| 方法 | 地址 | 作用 |
| --- | --- | --- |
| GET / POST | `/api/members` | 查询或新增会员 |
| GET | `/api/members/{id}` | 查询会员详情 |
| POST | `/api/members/{id}/toggle` | 启用或停用会员 |
| GET / POST | `/api/card-types` | 查询或新增卡种 |
| POST | `/api/card-types/{id}` | 修改卡种 |
| POST | `/api/card-types/{id}/toggle` | 启用或停用卡种 |
| GET | `/api/member-cards?memberId=` | 查询会员的卡 |
| POST | `/api/member-cards/purchase` | 办卡或续费，同时生成交易记录 |
| POST / GET | `/api/check-ins` | 到店打卡或查询打卡记录 |
| GET | `/api/transactions?memberId=` | 查询办卡和续费记录 |

接口参数以表单参数方式提交，返回 JSON。具体参数可以看 `controller` 目录下的方法定义。

## 数据库

- 数据文件：`data/fitness.mv.db`，第一次启动时自动创建；`data/` 已加入 `.gitignore`。
- 建表脚本：`src/main/resources/schema.sql`，使用 `CREATE TABLE IF NOT EXISTS`，启动不会清空已有数据。
- 默认卡种：`src/main/resources/data.sql`，只有卡种表没有同名记录时才插入月卡、季卡、年卡、十次卡。
- 金额在数据库中按整数分保存，Java 中用 `BigDecimal` 把页面输入的元转换成分。
- 开发阶段 H2 控制台：http://localhost:8080/h2-console ，JDBC URL 填 `jdbc:h2:file:./data/fitness`，用户名 `sa`，密码留空。

## 目录

```text
src/main/java/com/chencheng/fitness/
  ChenchengFitnessApplication.java   启动类
  controller/                        接收 HTTP 请求、返回 JSON 或页面
  service/                           业务规则和事务
  repository/                        JdbcTemplate 数据库操作
  model/                             数据对象
  support/                           金额、时间、编号工具
src/main/resources/
  application.properties             端口、数据库和 Thymeleaf 配置
  schema.sql                         建表脚本
  data.sql                           默认卡种
  templates/index.html               首页
  static/css/app.css                 公共样式
src/test/java/com/chencheng/fitness/ 自动测试
```

数据库设计说明、需求分析、提示词记录、验收复习资料和演示截图放在仓库外的 `E:\deepseek-exerciseproject\陈程健身-课程材料`，不提交到 GitHub。