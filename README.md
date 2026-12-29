# 陈程健身

中小型健身房会员登记、办卡、续费和到店打卡管理系统，供前台在门店电脑的浏览器中使用。项目使用 Java 17 和 Spring Boot，数据保存在本机 H2 文件数据库中，不依赖 MySQL 或外部网络。

![工作台](docs/screenshots/dashboard.png)

## 功能

- 工作台：今日到店人数、有效会员人数、7 天内即将到期会员、本月办卡及续费收入、最近打卡记录和快捷入口，全部实时查库。
- 会员管理：新增、按姓名/手机号/会员编号搜索、分页、修改、查看详情、停用和恢复，手机号不能重复。
- 办卡续费：期限卡和次卡办理；同一会员首次办理不同卡种记为“办卡”，同一卡种再次办理才是“续费”；保存办理时的卡种名称和价格快照。
- 会员打卡：输入手机号或会员编号回车查询，显示会员姓名、卡种、有效期和剩余次数；确认后写入打卡记录，次卡在同一事务中扣 1 次。
- 打卡记录和收费记录：支持关键词、日期或类型筛选和分页。
- 卡种管理：新增、修改价格、停用和启用；改价只影响以后办理的会员卡。
- 演示模式：独立演示库首次启动生成 12 名虚构会员，覆盖正常月卡、正常年卡、即将到期、已过期、次卡剩余 1 次、次卡耗尽、未办卡、暂停会员、当天已打卡和可续费等情况。

### 会员卡和打卡规则

- 期限卡到期日 = 开始日期 + 有效天数 − 1，到期日当天仍然有效；未过期续费从原到期日次日开始，已过期续费从当天开始。
- 次卡续费在原卡上累加次数；次卡剩余 0 次或状态为“已用完”时不能打卡。
- 每位会员每天最多成功打卡一次，不区分卡种和会员卡数量；重复打卡不扣次数，也不重复计入到店人数。
- 会员停用、没有会员卡、会员卡停用、尚未生效、已经过期、次卡次数为 0 时均拒绝打卡。
- 扣次使用带条件的 `UPDATE`，并与写入 `check_ins` 放在同一个 `@Transactional` 方法中；`check_ins(member_id, check_in_date)` 唯一索引负责处理并发重复提交。
- 金额以整数分保存，收费记录只登记线下实收，不接入在线支付。

### 页面

![会员打卡](docs/screenshots/check-in.png)

![办卡续费](docs/screenshots/purchase.png)

![收费记录](docs/screenshots/transactions.png)

## 运行环境

- Windows 10/11 x64
- Java 17 或更高版本（命令行执行 `java -version` 可查看）
- 浏览器（Chrome、Edge 等）
- 源码构建使用项目自带的 Maven Wrapper，不要求单独安装 Maven；首次下载依赖需要网络，已打包的 JAR 可离线运行

## 启动

### 1. IDEA 运行

用 IntelliJ IDEA 打开项目根目录，等待 Maven 依赖加载完成，运行 `src/main/java/com/chencheng/fitness/ChenchengFitnessApplication.java` 的 `main` 方法，然后访问 `http://127.0.0.1:8080/`。

### 2. 双击 `start.bat`

- `start.bat`：正式模式，使用 `data/fitness.mv.db`。
- `start-demo.bat`：演示模式，使用独立的 `data-demo/fitness-demo.mv.db`。
- 命令行可指定端口：`start.bat 8081`、`start-demo.bat 8081` 或 `start.bat demo 8081`。

启动脚本先查找当前目录的 JAR，再查找 `target` 目录中的 JAR。交付目录中的 JAR 与脚本放在一起即可直接运行。

### 3. `java -jar`

```powershell
.\mvnw.cmd -B -ntp test
.\mvnw.cmd -B -DskipTests package
java -jar target\chencheng-fitness-0.1.0.jar
java -jar target\chencheng-fitness-0.1.0.jar --spring.profiles.active=demo
```

访问 `http://127.0.0.1:8080/`（默认只监听 `127.0.0.1`，H2 控制台关闭）。

## 配置和数据库

| 文件 | 说明 |
| --- | --- |
| `src/main/resources/application.properties` | 默认端口、本机监听地址、正式库 `data/fitness.mv.db` |
| `src/main/resources/application-demo.properties` | 演示配置，使用 `data-demo/fitness-demo.mv.db` 并启用 `DemoDataInitializer` |
| `src/main/resources/schema.sql` | 建表、索引和 `admins` 预留表 |
| `src/main/resources/data.sql` | 卡种表为空时插入 4 个默认卡种：月卡 199 元/30 天、季卡 499 元/90 天、年卡 1599 元/365 天、次卡 299 元/365 天/10 次 |
| `data/`、`data-demo/` | 运行时数据库目录，已加入 `.gitignore`，不会提交到仓库 |

数据库表：`members`、`card_types`、`member_cards`、`transactions`、`check_ins`、`admins`。其中 `admins` 是预留表，当前版本没有实现管理员登录。

## 项目结构

```text
src/main/java/com/chencheng/fitness/
  controller/    页面控制器和 JSON 接口
  service/       会员、办卡续费、打卡、卡种、统计和收费业务
  repository/    JdbcTemplate 数据访问
  model/         Member、CardType、MemberCard、TransactionRecord、CheckIn
  support/       金额、日期、编号和请求令牌工具
src/main/resources/
  templates/     Thymeleaf 页面
  static/        本地 CSS、JavaScript 和图标
  schema.sql / data.sql / application*.properties
src/test/java/   JUnit 5 测试
docs/screenshots 真实运行截图
legacy-python/   早期 Python/PySide6 桌面版源码与历史说明，已停止维护，保留以备查阅
```

## 边界

- 当前版本没有管理员登录、权限控制、CSV 导出、自动备份、线上支付和人脸识别。
- H2 文件数据库适合单机和小规模使用；程序运行时如果另一个进程要直接打开数据库文件，需要先停止程序。

## 许可证

MIT License，见 [LICENSE](LICENSE)。`legacy-python/` 中的旧版桌面程序同样采用 MIT 许可证，第三方依赖和图标许可见该目录下的说明文件。