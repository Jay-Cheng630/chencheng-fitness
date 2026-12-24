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

第 6 轮页面优化已完成：

- H2 文件数据库，数据保存在项目下的 `data/fitness.mv.db`
- 6 张业务表：admins、members、card_types、member_cards、transactions、check_ins
- 5 个数据对象：Member、CardType、MemberCard、TransactionRecord、CheckIn
- 后端分层：controller、service、repository、model，没有额外创建接口
- 会员管理页面：列表、按姓名/手机号/会员编号搜索、分页、新增、修改、详情、停用/恢复，详情可看持卡和打卡记录
- 卡种管理页面：新增、修改、停用/启用，默认卡种为月卡 199 元/30 天、季卡 499 元/90 天、年卡 1599 元/365 天、次卡 299 元/365 天/10 次
- 办卡与续费页面：选择会员、查看当前会员卡和状态、办理期限卡/次卡、续费并登记交易
- 收费记录页面（原“收支记录”，因只有收入没有支出改名）：按会员、卡号、交易号、卡种搜索，按办卡/续费筛选，分页显示，按实际登记金额统计办卡、续费、累计和本月实收
- 工作台：今日到店人数、有效会员人数、7 天内即将到期会员、本月办卡及续费收入、最近 8 条打卡记录、即将到期会员列表和快捷办卡/打卡入口，全部实时查库
- 期限卡日期规则、未到期顺延、过期从当天算、次卡续费在原卡上增加次数
- 停用会员和停用卡种不能办理；金额、持卡和交易在同一个数据库事务中完成
- 会员打卡页面：按手机号或完整会员编号查找，显示会员信息和会员卡，多张卡时明确选择一张卡确认打卡，成功后显示姓名、时间、本次卡和剩余次数
- 打卡规则：会员停用、无卡、卡停用、未生效、已过期、次卡剩余 0 次都不能打卡；每位会员每天最多成功打卡一次（演示规则），重复打卡不扣次数、不重复写记录；次卡在打卡时扣 1 次，剩余次数为 0 时状态改为“已用完”
- 打卡防重和一致性：条件更新扣次与写打卡记录在同一事务里；数据库唯一索引 `uq_check_ins_member_date(member_id, check_in_date)` 兜底当天重复和并发；页面 Session 一次性令牌拦截快速重复点击
- 打卡记录页面：按姓名/手机号/会员编号/卡号/卡种关键词和日期筛选，分页只读显示打卡时间、会员、手机号、卡号、卡种、类型和剩余次数
- 统一的前台页面：7 个菜单（工作台、会员管理、办卡续费、会员打卡、打卡记录、卡种管理、收费记录），深灰侧栏、浅色内容区、绿色主色和橙色强调，CSS/JS/图标全部本地化，适配 1366×768 和 1920×1080
- 37 个自动测试通过

## 运行

要求本机已安装 JDK 17，项目自带 Maven Wrapper，不需要单独安装 Maven。

在项目根目录执行：

```powershell
.\mvnw.cmd test
.\mvnw.cmd spring-boot:run
```

启动后访问 http://localhost:8080 。常用页面：工作台 `/`、会员管理 `/members`、卡种管理 `/card-types`、办卡续费 `/purchase`、会员打卡 `/check-in`、打卡记录 `/records/check-ins`、收费记录 `/records/transactions`。

还没有完成的部分：管理员登录、收费记录和打卡记录的 CSV 导出、数据备份恢复。

也可以用 IntelliJ IDEA 打开项目根目录的 `pom.xml`，等待右侧 Maven 依赖加载完成，运行 `ChenchengFitnessApplication` 的 `main` 方法。

## 页面

| 地址 | 作用 |
| --- | --- |
| `/` | 工作台：真实统计、最近打卡、即将到期会员、快捷办卡和打卡入口 |
| `/members` | 会员列表、搜索、分页 |
| `/members/new` | 新增会员表单（GET 显示表单，POST 提交） |
| `/members/{id}` | 会员详情、持卡记录、打卡记录、停用/恢复 |
| `/members/{id}/edit` | 修改会员资料表单（GET 显示表单，POST 提交） |
| `POST /members/{id}/toggle` | 停用或恢复会员 |
| `/card-types` | 卡种列表、新增、修改、停用/启用 |
| `/card-types/new` | 新增卡种表单（GET 显示表单，POST 提交） |
| `/card-types/{id}/edit` | 修改卡种表单（GET 显示表单，POST 提交） |
| `POST /card-types/{id}/toggle` | 停用或启用卡种 |
| `/purchase` | 选择会员，办理会员卡或续费（GET 显示，POST 提交） |
| `/check-in` | 会员打卡：输入手机号或会员编号查找，选卡并确认打卡（GET 显示，POST 提交） |
| `/records/check-ins` | 打卡记录查询、关键词/日期筛选、分页（只读） |
| `/records/transactions` | 收费记录查询、分页和累计/办卡/续费/本月实收统计 |

页面只显示普通中文提示，例如“会员资料已保存”“该手机号已经登记”“表单已经提交过，请勿重复提交”“办卡成功，会员卡已生成”“续费成功，会员卡已更新”“打卡成功”“请勿重复提交打卡”“该会员今天已经打过卡，请勿重复打卡”“会员卡已过期”“次卡剩余次数为 0，请先续费”。系统不提供物理删除会员按钮或接口，已有历史记录的会员通过停用/恢复处理；卡种也只停用不删除。

## 后端接口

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
| POST / GET | `/api/check-ins` | 会员打卡或查询打卡记录 |
| GET | `/api/transactions?memberId=` | 查询办卡和续费记录 |

接口参数以表单参数方式提交，返回 JSON。具体参数可以看 `controller` 目录下的方法定义。

## 数据库

- 数据文件：`data/fitness.mv.db`，第一次启动时自动创建；`data/` 已加入 `.gitignore`。
- 建表脚本：`src/main/resources/schema.sql`，使用 `CREATE TABLE IF NOT EXISTS`，启动不会清空已有数据。
- 默认卡种：`src/main/resources/data.sql`，只有卡种表没有同名记录时才插入月卡（199 元/30 天）、季卡（499 元/90 天）、年卡（1599 元/365 天）、次卡（299 元/365 天/10 次）。
- 会员卡和交易保存办理时的卡种名称、类型、价格等快照，修改卡种价格不影响历史记录；次卡续费在原卡上累加次数并追加交易，`transactions.card_id` 不设唯一约束。
- 打卡记录 `check_ins` 除了 `request_token` 唯一外，还有 `day_key`（会员ID:日期）唯一约束和 `uq_check_ins_member_date(member_id, check_in_date)` 唯一索引，保证同一会员同一天只有一条成功打卡记录。
- 金额在数据库中按整数分保存，Java 中用 `BigDecimal` 把页面输入的元转换成分。
- 开发阶段 H2 控制台：http://localhost:8080/h2-console ，JDBC URL 填 `jdbc:h2:file:./data/fitness`，用户名 `sa`，密码留空。

## 目录

```text
src/main/java/com/chencheng/fitness/
  ChenchengFitnessApplication.java   启动类
  controller/                        接收 HTTP 请求，返回页面或 JSON
  service/                           业务规则、校验和事务
  repository/                        JdbcTemplate 数据库操作
  model/                             数据对象
  support/                           金额、时间、编号工具
src/main/resources/
  application.properties             端口、会话、数据库和 Thymeleaf 配置
  schema.sql                         建表脚本
  data.sql                           默认卡种
  templates/index.html               工作台真实统计、最近打卡和即将到期会员
  templates/fragments/sidebar.html   公共侧边栏（7 个菜单和本地内联 SVG 图标）
  templates/members/list.html        会员列表、搜索和分页
  templates/members/form.html        新增/修改会员表单
  templates/members/detail.html      会员详情、持卡、打卡和启停
  templates/card-types/list.html     卡种列表、启停
  templates/card-types/form.html     新增/修改卡种表单
  templates/purchase/index.html      选择会员、办卡与续费
  templates/check-in/index.html      会员打卡、选卡和结果提示
  templates/check-ins/list.html      打卡记录查询、筛选和分页
  templates/transactions/list.html   收费记录和累计/办卡/续费/本月实收统计
  static/css/app.css                 公共样式
  static/js/member-form.js           会员表单即时提示
  static/js/card-type-form.js        卡种类别切换显示总次数
  static/js/purchase-form.js         卡种联动金额和提交防连点
  static/js/checkin-form.js          打卡输入框自动聚焦、选卡校验和提交防连点
src/test/java/com/chencheng/fitness/ 自动测试
```

数据库设计说明、需求分析、提示词记录、验收复习资料和演示截图放在仓库外的 `E:\deepseek-exerciseproject\陈程健身-课程材料`，不提交到 GitHub。