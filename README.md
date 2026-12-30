# framework

`framework` 定义与具体运行技术无关的基础契约、领域抽象和通用能力，为业务服务和 `framework-starter` 提供稳定的技术中立契约层。

## 当前交付

[0.7.0-SNAPSHOT](pom.xml) 面向 JDK 17。使用方导入 [framework-dependencies](framework-dependencies/pom.xml) 管理三方和框架版本，或单独导入 [framework-bom](framework-bom/pom.xml) 管理框架版本，再显式声明所需模块。

| 状态 | 能力与验证范围 |
| --- | --- |
| 可用 | kernel、core、domain、id、message、persistence、lock、ratelimiter 提供下表所列契约和本地实现。模块测试覆盖[错误码](framework-kernel/src/test/java/com/cloud/framework/kernel/error/FrameworkErrorTest.java)、[响应载荷](framework-core/src/test/java/com/cloud/framework/core/response/ResponsePayloadContractTest.java)、[消息头](framework-message/src/test/java/com/cloud/framework/message/integration/IntegrationEventHeadersTest.java)、[发布与 Outbox 参数校验](framework-message/src/test/java/com/cloud/framework/message/integration/IntegrationEventValidationTest.java)和[锁执行](framework-lock/src/test/java/com/cloud/framework/lock/DefaultLockExecutorTest.java)等行为。 |
| 预览 | audit 提供审计注解、终态记录接口和写入接口。[注解测试](framework-audit/src/test/java/com/cloud/framework/audit/AuditTest.java)覆盖必填项、组合注解默认值和返回映射声明。[记录契约测试](framework-audit/src/test/java/com/cloud/framework/audit/AuditRecordTest.java)覆盖终态、载荷键和写入失败示例。相邻 [Starter](../framework-starter/docs/SCOPE.md#framework-starter-audit-actuator) 工作区已实现同步方法拦截和 Actuator 写入。[独立集成场景](../framework-starter/framework-starter-tests/framework-starter-audit-actuator-test/docs/MethodAuditIT.md)覆盖快照隔离、写入确认及失败交接。该验证由 Starter 单独执行，正式支持范围以所选版本为准。 |
| 跨工程限制 | [异常与响应测试](framework-core/src/test/java/com/cloud/framework/core/response/ResultTest.java)覆盖技术诊断隔离和业务消息。升级前须将直接实现 `BaseError` 或继承 `BaseException` 的类型迁移到[技术或业务分支](docs/SCOPE.md#framework-kernel)，将 `FrameworkException` 的错误参数改为 `TechError` 并重新编译。WebMVC、WebFlux 的 HTTP 状态及响应内容仍需在 Starter 联合验证。 |

使用方须将 `ErrorCodeNamespace.BIZ` 迁移至 `ErrorCodeNamespace.SERVICE` 并重新编译，同时检查按枚举名保存的配置和数据。六位错误码保持不变，`BaseError` 生成的默认消息前缀随枚举名变为 `SERVICE: `。

[消息模块](docs/SCOPE.md#framework-message)的事件发布、Outbox 追加、分区与延迟发送端口依赖有效的[方法校验](docs/TECH.md#事件完整性校验)。消息头工具只映射已校验的身份字段。使用[四项消息错误码](docs/TECH.md#分区发送确认)的适配器须同步调整依赖、配置和参数错误处理并重新编译。

升级[响应契约](docs/SCOPE.md#framework-core)时，检查直接构造和反序列化的响应是否包含非空白响应码。所有 `failure` 入口都拒绝成功码 `0`，成功响应请使用 `success`。

升级[锁执行器](docs/SCOPE.md#framework-lock)时，等待时间超过 `Long.MAX_VALUE` 纳秒会在构造 `LockContext` 时被拒绝。请将只执行操作并返回 `null` 的回调改用 `ThrowingRunnable`。需要表示业务结果缺失时，可让回调返回 `Optional.empty()`，外层 `Optional` 表示是否获锁。

## 消费依赖

只使用哈希取模分区算法、普通响应或锁上下文时，声明对应能力模块即可。使用下列功能时，消费方还需按[依赖说明](docs/TECH.md#消费方依赖)显式声明三方库。单独导入 `framework-bom` 时，三方版本由消费方管理。

- 一致性哈希分区需要 `com.google.guava:guava`。
- 方法校验需要 `jakarta.validation:jakarta.validation-api` 和校验实现。锁上下文和执行器通过 `Require` 直接检查，不需要校验代理。REST 超时约束使用 `org.hibernate.validator:hibernate-validator`。
- 复用 `MapStructConfig` 需要 `org.mapstruct:mapstruct`、编译期处理器 `org.mapstruct:mapstruct-processor` 和 Spring 组件支持。

## 构建与验证

使用 JDK 17 和 Maven 3.9，在工程根目录运行。工程只交付类库，无独立启动入口。

- `mvn test` 运行各能力模块的单元和契约测试，报告位于各模块的 `target/surefire-reports/`。
- `mvn verify` 运行模块测试，无需预先执行 `install`。独立消费验证位于 [`framework-tests`](framework-tests/README.md)，不在根 POM 模块列表中，需先 `mvn install` 再执行 `mvn -f framework-tests/pom.xml verify`。验证范围不含真实中间件或下游工程迁移。
- `mvn clean verify` 从干净的构建目录回归全部模块。使用 `mvn dependency:tree` 核对依赖版本和作用域。
- `mvn install` 将构件安装到本地 Maven 仓库，供其他工程联调。

## 模块地图

| module | 职责 |
| --- | --- |
| [`framework-dependencies`](docs/SCOPE.md#framework-dependencies) | 统一导入的 dependency management，集中声明三方依赖版本 |
| [`framework-bom`](docs/SCOPE.md#framework-bom) | 工程内基础 module 的版本约束，不承载运行时代码 |
| [`framework-kernel`](docs/SCOPE.md#framework-kernel) | 只依赖 JDK 的错误码基础、异常与 `Require` 技术断言 |
| [`framework-audit`](docs/SCOPE.md#framework-audit) | 审计声明、终态记录与写入契约 |
| [`framework-core`](docs/SCOPE.md#framework-core) | 请求/响应契约、分页条件与 `PagedList`、请求头、命名空间与资源命名等基础能力 |
| [`framework-domain`](docs/SCOPE.md#framework-domain) | 领域 ID、聚合根、领域事件、事件存储端口、Repository 契约 |
| [`framework-id`](docs/SCOPE.md#framework-id) | `IdGenerator`/`LongIdGenerator` 发号抽象，按 generator name 取号 |
| [`framework-message`](docs/SCOPE.md#framework-message) | 集成事件契约、统一消息 header、分区选择、发布与 outbox 端口 |
| [`framework-persistence`](docs/SCOPE.md#framework-persistence) | 技术中立的持久化配置与表命名 prefix/suffix 处理 |
| [`framework-ratelimiter`](docs/SCOPE.md#framework-ratelimiter) | 按键获取许可，提供最小间隔、固定窗口、精确滑动窗口和令牌桶四种[本地实现](docs/TECH.md#本地限频)，另提供[间隔计数器](docs/TECH.md#间隔计数器) |
| [`framework-lock`](docs/SCOPE.md#framework-lock) | 锁上下文、锁执行器、锁提供者抽象（`LockContext`/`LockExecutor`/`LockProvider`） |

## 文档路由

- [SCOPE.md](docs/SCOPE.md) 定义工程职责、各模块公开契约、协作方和保证边界。
- [PROTOCOL.md](docs/PROTOCOL.md) 定义共享 HTTP 请求头、集成事件头及分区键，链接 Gateway 和 Starter 的协议说明。
- [TECH.md](docs/TECH.md) 说明模块依赖、包边界、错误归属和技术取舍。
- [AGENTS.md](AGENTS.md) 路由共享规范与开发任务，由 engineering-guidance-publisher 托管。

本工程提供领域抽象，具体业务模型和规则由使用方维护，因此不单设领域文档。
