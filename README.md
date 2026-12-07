# 附近生活圈

一个面向本地生活发现与社区互动的 Java Web 项目。用户可以查看附近地点、关联地点发布动态、关注作者、点赞评论并举报内容；管理员可以审核举报、下架或恢复动态以及维护地点目录。

## 技术栈

- Java 17、Spring Boot 2.7、Spring MVC
- MyBatis-Plus、MySQL 8
- Redis、Spring Data Redis
- Maven、JUnit 5、Mockito
- 原生 HTML、CSS、JavaScript；高德地图 Web JS API 由本机配置加载

## 已实现功能

- 地点分类、详情、名称搜索及按坐标查询附近地点。
- 管理员新增/更新地点后同步更新 GEO；应用启动时重建 GEO 索引，并定时执行全量校正。
- 短信验证码演示登录，token 存储在 Redis。
- 发布动态并关联本地地点或高德地图 POI；标题、正文、图片长度和坐标均由服务端校验。
- 关注、动态 Feed 游标读取、评论、动态 UV 统计和动态软删除。
- MySQL 点赞关系表和唯一约束作为点赞状态准据；重复 PUT/DELETE 不会重复增减计数。
- 动态创建与粉丝 Feed 投递使用同一 MySQL 事务写入 outbox；定时发布器幂等写入 Redis ZSet，失败后指数退避重试。
- 举报和管理员审核闭环；管理员可查看动态/举报、下架动态及恢复公开。
- 图片上传限制 5 MB 和扩展名，文件保存在配置目录并通过 `/blogs/**` 访问。
- 旧 `/shop`、`/blog`、`/follow` 等接口保留为兼容别名，新功能使用 `/api/v1`。

优惠券和秒杀业务已经从运行时代码、接口、Mapper、Lua 脚本及 Redisson 配置中移除。`src/main/resources/db/legacy-schema-snapshot.sql` 仍是改造前的初始化快照，不是当前项目的迁移脚本；不要在已有数据库上执行它。

## 环境和启动

- JDK 17
- Maven 3.8+
- MySQL 8
- Redis 6+

数据库名为 `nearby_circle`。首次搭库有两种方式：

- **全新环境**：建库后执行 `src/main/resources/db/legacy-schema-snapshot.sql`（改造前的结构快照），再按下面顺序执行 V2/V3/V4 迁移。
- **已有旧库**：先改库名，再执行迁移：

```powershell
mysqldump -u root -p <旧库名> --single-transaction | mysql -u root -p nearby_circle
```

迁移顺序（同一库内串行执行，不可跳过）：

1. 检查并处理重复关注关系，执行 `docs/sql/V2__follow_unique_index.sql`。
2. 执行 `docs/sql/V3__blog_external_place.sql`，为地图地点字段做准备。
3. 备份数据库后执行 `docs/sql/V4__nearby_circle_domain_and_social.sql`。

V4 会将 `tb_shop`、`tb_shop_type`、`tb_blog`、`tb_blog_comments` 改名为新领域表；创建点赞关系、Feed outbox、举报表；添加用户角色和动态状态。旧数据只有聚合点赞数，没有可恢复的用户点赞关系，因此迁移会把旧动态的 `liked` 计数归零，之后由关系表准确维护。MySQL DDL 会隐式提交，执行前必须有可恢复的备份。迁移脚本不会自动删除旧优惠券数据表，避免误删历史数据。

```powershell
$env:DB_USERNAME = "root"
$env:DB_PASSWORD = "<本机数据库密码>"
$env:UPLOAD_DIR = "D:\data\nearby-circle\uploads"
mvn spring-boot:run
```

服务默认端口为 `8081`。浏览器首页：`http://localhost:8081/`；管理员控制台：`http://localhost:8081/admin.html`。管理员账号通过 SQL 将指定用户的 `tb_user.role` 设置为 `ADMIN`，然后退出并重新登录。数据库和 Redis 配置见 `src/main/resources/application.yaml`；不要提交密码或 `amap-config.local.js`。

本地验证码仅写入 Redis 并输出到服务日志，不会发送真实短信。地图功能需要在 `src/main/resources/static/js/amap-config.local.js` 中提供高德 Web Key 与安全配置。

## API 与设计

- [接口文档](docs/api.md)：认证方式、参数、权限、请求路径和管理操作。
- [详细设计说明](docs/附近生活圈-详细设计说明.md)：领域模型、Redis 使用和业务边界。
- SQL 迁移脚本：`docs/sql/`

新接口使用 `/api/v1`。所有业务 API 使用统一 `Result` 响应；登录后请求需发送 `authorization` 请求头。MySQL 是关注和点赞关系的权威来源，Redis 用于登录会话、地点缓存、GEO 和 Feed 索引；Feed 索引由 outbox 重试投递。

## 验证

在 JDK 17 下运行：

```powershell
mvn test
```

当前单元测试覆盖评论权限和计数更新、关注重复提交、地点参数校验、点赞重复请求和其他既有服务逻辑。本次执行结果：测试通过。自动测试使用 Mockito，不连接真实 MySQL/Redis；迁移后的数据库和多实例 Redis 故障恢复仍需在部署环境验收。
