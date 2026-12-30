# framework 职责与公开契约

本文定义 `framework` 对使用方交付的职责、公开契约及保证与限制。项目专属技术设计见 [TECH.md](TECH.md)，版本支持与验证范围见 [README](../README.md#当前交付)。

## 工程职责

`framework` 定义与具体运行技术无关的基础契约、领域抽象和通用能力，基于 Java 17 构建。服务通过 `framework-bom` 获取 module 版本约束，通过 `framework-dependencies` 获取完整依赖版本约束。

## 外部职责

- Spring Boot 自动配置与具体中间件适配：由 `framework-starter` 工程负责。
- 业务领域规则、服务领域模型：由各业务服务工程负责。
- 持久化技术实现、消息 broker 实现：由 `framework-starter` 对应 starter 与服务的技术适配 module 负责。

## 协作契约

- 本工程与 `framework-starter` 的契约：`framework-*` 契约由本工程定义并保持稳定，`framework-starter` 依赖这些契约完成技术适配；契约需要变更时两侧同步更新，对方负责的适配契约见 [framework-starter 职责](../../framework-starter/docs/SCOPE.md)，不复制其内容。

## 公开能力与保证

各模块的“扩展实现”仅列出直接实现该模块契约或为其提供运行时适配的 Starter。

### `framework-dependencies`

- 提供所有工程统一导入的 dependency management，聚合三方依赖和 `framework-bom` 的版本约束。
- 只在此集中声明三方依赖版本，功能 module 不自行覆盖。

[模块目录](../framework-dependencies/)

### `framework-bom`

- 提供 `framework` 工程内除 `framework-dependencies` 外的全部基础 module 版本约束：kernel、core、audit、domain、message、id、persistence、lock、ratelimiter。

[模块目录](../framework-bom/)

### `framework-kernel`

- 提供只依赖 JDK 的错误码结构、`BaseException`、`FrameworkException` 与 `Require`。
- `BaseError` 只允许 `TechError` 和 `BizError` 直接继承，`BaseException` 只允许 `TechException` 和 `BizException` 直接继承。使用方通过这四个开放分支扩展错误和异常。
- `BaseException.getErrorCode()` 保留构造时的错误码，`getError()` 返回原始错误对象，`getErrorMessage()` 提供对外消息。
- `TechException` 及其子类 `FrameworkException` 对外返回技术错误的标准消息，`getMessage()` 可保留内部诊断。`BizException` 的异常消息和对外消息均来自业务错误定义。业务服务应通过自己的子类表达具体业务拒绝。
- `FrameworkError` 定义[七项跨能力通用技术错误](TECH.md#框架错误归属)，覆盖内部错误、非法参数、非法状态、依赖缺失、配置非法、序列化和反序列化失败。具有独立处置语义的错误由所属能力声明。

[模块目录](../framework-kernel/)

### `framework-audit`

- 提供方法审计的声明、记录和写入契约，具体的注解解析、调用拦截和存储由适配器负责。
- `@Audit` 声明资源类型、操作、可选的关联标识和需要记录的字段。方法正常返回时，`returnFailureWhen` 决定使用 `onReturnSuccess` 还是 `onReturnFailure` 提取出参。方法抛出异常时直接记为失败，跳过返回值规则。
- `@Audit.policy` 默认 `AuditPolicy.BEST_EFFORT`，普通审计故障允许可观测降级。选择 `REQUIRED` 时，准备失败阻止执行，执行后的审计失败须传递至应用的一致性边界。两种策略均不能替代认证与授权。
- 应用负责隔离尽力审计写入故障。强制审计要求业务变更和审计记录原子生效，应用须在执行前确认保障条件，不满足时拒绝操作，并通过真实入口验证最终持久化结果。注解和写入确认本身无法提供原子性。
- `AuditRecord` 的实现须通过 `getPolicy()` 提供本次声明的非空策略，写入器可用 `policy()` 选择保障方式。`AuditRecord` 记录一次调用的操作者、时间、资源类型、操作和最终结果（`SUCCESS` 或 `FAILURE`）。可选的 `correlationId` 缺省为 null。`input` 与 `output` 是非空 JSON 对象文本，无选取字段时为 `{}`，显式选择的 null 值保留。
- 使用方只声明审计所需字段，并保证写入的值适合审计留存；适配器不做脱敏。适配器负责从可信来源取得操作者，避免记录完整请求、响应或内部异常诊断。构造方须在各自的提取时点将选取字段序列化为独立快照，后续修改不得改变记录。
- `AuditRecorder<R extends AuditRecord>` 通过受控通道逐条写入，不采样或静默丢弃。正常返回表示写入已按实现约定得到确认，失败时抛出异常。写入失败与被审计操作的终态分别处理。

[模块目录](../framework-audit/) · 方法拦截 [`framework-starter-audit`](../../framework-starter/docs/SCOPE.md#framework-starter-audit) · 写入实现 [`framework-starter-audit-actuator`](../../framework-starter/docs/SCOPE.md#framework-starter-audit-actuator) · [审计技术设计](../../framework-starter/docs/TECH.md#actuator-方法审计)

### `framework-core`

- 提供请求、响应、分页、HTTP 请求头、命名空间与资源命名等基础契约，以及 REST 客户端参数和 MapStruct 公共配置。
- `Request` 是请求标记接口。使用方按需用 `ClientAppRequest`、`AuthenticatedSessionAppRequest` 或 `AuthenticatedSessionClientAppRequest` 组合应用、客户端和会话上下文。客户端与会话必填约束由上下文接口的 Getter 声明，数据绑定后统一校验。字段、必填性与会话类型见[共享请求头](PROTOCOL.md#http-请求头)。
- Web starter 在请求体反序列化后、参数校验前，从受保护的请求头绑定上述上下文字段。请求头缺失时，对应字段也会覆盖为 `null`。`framework-core` 定义共享契约，Gateway 负责验证入口上下文、清除外部声明并按策略写入可信请求头。业务目标使用独立字段，例如 `targetAppId`，以区别于入口上下文的 `appId`。详见 [Gateway 职责文档](../../gateway/docs/SCOPE.md)。
- `RequestHeader` 统一声明已登记的 App、Client、用户、会话和签名请求头，`headerName()` 返回线上的规范名称，`HeaderType` 表示用途分类。`normalizeName()` 校验 HTTP 字段名并生成小写比较键，遇到空白或其他非法字符时拒绝。`fromName()` 对 `null` 或合法但未登记的名称返回空，`fromType()` 返回相应分类的不可变集合。
- 分页请求通过 `Pagination` 声明页码和页大小，默认值分别为 1 和 20，页大小上限为 200。只含分页参数时可用 `PageQueryRequest`，需要其他字段时由请求类型实现 `Pagination`。`PageQuery` 是解析默认值后的不可变查询条件，提供从零开始的页号及偏移量换算，并拒绝非法页码或页大小。
- 内部分页数据：core 提供 `PagedList<T>`，适用于领域、application 和持久化端口的页数据交换，不携带 API 响应码。null 列表归一为空；列表结构与输入隔离且不可修改，元素引用共享，null 元素使用框架技术错误拒绝。
- 响应契约：API 响应信封使用 `Result<T>`、`PageResult<T>`，共同契约由 `BaseResult` 表达（成功码 `0`、成功消息 `SUCCESS`）。响应码不能为 null 或空白。所有 `failure` 工厂都拒绝成功码 `0`，失败响应不得携带数据。`Result<T>` 保留原始 payload 引用，不接管其状态所有权，不承诺快照或深层不可变；使用方按 payload 自身契约负责所需的隔离及发布期间稳定性。`PageResult<T>` 成功时缺失的列表归一为空，隔离原列表的结构变更，元素引用仍共享；失败时数据为 null。
- `Result.failure(BaseException)` 和 `PageResult.failure(BaseException)` 使用异常捕获的错误码和对外消息。直接传入字符串时，由调用方保证消息适合公开。
- `RequestError` 定义请求校验失败、请求体格式错误和请求被拒绝的共享错误码，复用 `framework-kernel` 的错误码契约。
- `NullSafe` 适用于 `null` 与空容器等价的场景。`visit()` 跳过 `null` 容器，`copyTo*()` 返回不可修改的浅复制，并将 `null` 容器归一为空。`copyToOrderedSet()` 和 `copyToOrderedMap()` 保留输入的迭代顺序。遍历和复制均拒绝 `null` 元素、键和值。
- 命名空间与资源命名：`Namespaced` 声明命名空间载体，载体必须非空，其命名空间值允许为空，`NamespaceResolver` 解析命名空间前缀，`ResourceNameResolver` 把业务键段解析为最终资源名（分隔符 `:`，跳过空白键段）；`DefaultResourceNameResolver` 只拼接键段，`NamespacedResourceNameResolver` 在键段前注入命名空间，解析结果必须是非空白前缀。
- 其它基础能力：`RestClientProperties` 提供连接/读取超时的配置默认值与约束；`MapStructConfig` 提供组件模型为 Spring、未映射目标字段按 ERROR 校验的公共 Mapper 配置。

[模块目录](../framework-core/) · 扩展实现 [`framework-starter-autoconfigure`](../../framework-starter/docs/SCOPE.md#framework-starter-autoconfigure)、[`framework-starter-webmvc`](../../framework-starter/docs/SCOPE.md#framework-starter-webmvc)、[`framework-starter-webflux`](../../framework-starter/docs/SCOPE.md#framework-starter-webflux)

### `framework-domain`

- 提供领域 ID、聚合根、领域事件、领域事件存储端口和 Repository 契约。
- `EntityId` 是按值判等的强类型 ID 基类，构造时先用 `normalize(value)` 规范化，再调用 `validate()` 校验。默认保留原值，具体约束和业务异常由使用方定义；`AggregateRoot` 表达聚合根身份；`Repository` 声明 `nextId`、`save`、`findById`、`existsById` 仓储契约。`existsById` 要求非空 ID，`findById` 未命中时返回 `Optional.empty()`，返回 `null` 属于实现违约。
- 原始 `DomainEvent` 只表达已经发生的业务事实，不携带持久化记录 ID，也不依赖 ID 生成端口；EventStore 在构造持久化 Envelope 时分配事件记录 ID。
- 领域事件的 `occurredAt` 使用 `Instant`，由事件创建者显式传入，`AbstractDomainEvent` 在构造时拒绝缺失，不在事件模型内部获取当前时间；事件类型默认取类名。
- `DomainEventStore` 是领域事件追加端口；`DomainEffect` 表达携带领域事件的处理效果，`getEvents()` 委托给原有的 `events()`。

[模块目录](../framework-domain/) · 扩展实现 [`framework-starter-domain-eventstore`](../../framework-starter/docs/SCOPE.md#framework-starter-domain-eventstore)

### `framework-id`

- 提供通用 `IdGenerator<T>`、`LongIdGenerator` 发号抽象，按稳定、非空白的 generator name 取号，不绑定 JDBC、Zookeeper 或其他运行技术。
- 每个聚合根使用独立 generator name；领域事件 ID 适配同样使用独立 generator name。

[模块目录](../framework-id/) · 扩展实现 [`framework-starter-id-cosid`](../../framework-starter/docs/SCOPE.md#framework-starter-id-cosid)

### `framework-persistence`

- 提供与具体持久化技术无关的持久化配置和表命名等基础能力。
- `PersistenceProperties` 承载数据库类型（默认 `mysql`）与表命名 prefix、suffix（默认 `_d_o`）的配置默认值。
- `PersistenceTableNaming` 只做先剥离既有 suffix、再幂等补全 prefix 的命名处理，不承担具体技术的名称转换；技术差异由对应 starter 适配。

[模块目录](../framework-persistence/) · 扩展实现 [`framework-starter-persistence-jpa`](../../framework-starter/docs/SCOPE.md#framework-starter-persistence-jpa)、[`framework-starter-persistence-mybatisplus`](../../framework-starter/docs/SCOPE.md#framework-starter-persistence-mybatisplus)

### `framework-lock`

- 锁适配器的配置错误统一使用 [FrameworkError.CONFIGURATION_INVALID](TECH.md#框架错误归属)（`100004`）。显式传入配置冲突的诊断消息，对外返回 `FRAMEWORK: Invalid configuration`。
- 提供与存储技术无关的锁上下文、锁执行器和锁提供者抽象。应用通过注入使用。接口实现通过 `Require` 执行技术检查，无需 Spring 方法代理或 Bean Validation。
- `LockContext` 提供锁上下文：构造时校验等待时间（非空、非负，最大为 `Long.MAX_VALUE` 纳秒，缺省零等待）与锁键段（非空、无空白项），非法输入直接拒绝。
- `LockProvider` 在归一化前拒绝空数组、缺失或空白键段，返回非空 JDK `Lock`；`LockExecutor` 负责获取、执行和释放锁，支持有返回值与无返回值回调，未获取到锁时通过空 Optional 或 false 表示未执行；`DefaultLockExecutor` 为默认实现。
- `Callable` 必须返回非空值。只有未获锁时才返回空 `Optional`。回调返回 `null` 时，默认执行器释放锁并抛出 `FrameworkException`（`100002`）。此时回调已经运行，不能按未获锁重试。无返回值操作使用 `ThrowingRunnable`，成功执行返回 `true`。
- 默认执行器在回调结束后释放锁。仅释放失败时直接抛出释放异常。回调或返回值检查与释放同时失败时，遵循 JDK 的异常抑制规则。通常保留前者为主异常，可通过 `getSuppressed()` 查看释放异常。若两次抛出同一个异常实例，JDK 禁止自抑制，会抛出 `IllegalArgumentException`。
- `LockContext` 在构造时复制键段数组，`lockNames()` 和 `getLockNames()` 每次均返回副本。

[模块目录](../framework-lock/) · 扩展实现 [`framework-starter-lock-redis`](../../framework-starter/docs/SCOPE.md#framework-starter-lock-redis)

### `framework-ratelimiter`

[`RateLimiter<K>`](../framework-ratelimiter/src/main/java/com/cloud/framework/ratelimiter/RateLimiter.java) 每次通过 `tryAcquire(key)` 申请一个许可。成功返回 `true` 并立即消费许可，后续操作失败也不归还。策略拒绝返回 `false`，不消耗额度，不等待新额度。实现故障以异常传播。调用方负责执行业务、记录日志和汇总次数。

本地实现位于 `com.cloud.framework.ratelimiter.local`，线程安全，按实例隔离。同一实例内相等的键共享额度，键必须非空、不可变或保持稳定的相等性和哈希值。优先使用字符串、标识值或轻量的不可变组合键。`equals` 和 `hashCode` 必须快速且无阻塞，不做 I/O、不等待外部锁、不重入限频器。

`tryAcquire` 不排队等待未来额度，但不保证无锁、无等待进度、公平性或固定延迟。调用线程可能参与桶级竞争和满额回收。`maxKeys` 只限制键数量，不限制内存字节数。被保留的键可能引用整个对象图，过期状态也可能留到下一次容量回收。精确滑动窗口的环形队列按需分配，每键最多容纳 `permits` 个时间点。过期后复用已分配的数组，直到移除该键。大额度时应评估[内存与更新成本](TECH.md#精确滑动窗口)。

| 构造器 | 每键放行规则 |
| --- | --- |
| `IntervalRateLimiter(interval, maxKeys)` | 首次立即允许，此后两次成功至少相隔 interval，拒绝不延长间隔。 |
| `FixedWindowRateLimiter(permits, window, maxKeys)` | 以实例创建时刻为共同起点，每个左闭右开窗口允许 permits 次。边界两侧可各用一整份额度。 |
| `SlidingWindowRateLimiter(permits, window, maxKeys)` | 任意连续窗口 `(now - window, now]` 最多允许 permits 次，同一纳秒内成功的申请分别计数。 |
| `TokenBucketRateLimiter(capacity, refillTokens, refillPeriod, maxKeys)` | 初始满桶，按每 refillPeriod 补充 refillTokens 个的速率连续恢复，保留小数余量，最多 capacity 个。 |

**精确滑动窗口容量预算**。按所有键都曾用满额度且仍保留估算，时间数组数据区最多占用 `8 × permits × maxKeys` 字节。以下数值按二进制单位换算，不含键及其引用、对象头、索引、状态和扩容时尚未释放的旧数组。它们不能直接作为 JVM 堆上限。

| 每键额度 | 最大键数 | 时间数组数据区 |
| ---: | ---: | ---: |
| 1,000 | 1,000 | 7.63 MiB |
| 10,000 | 1,000 | 76.29 MiB |
| 200,000 | 1,000 | 1.49 GiB |
| 200,000 | 10,000 | 14.90 GiB |

只有需要严格约束任意连续窗口时才选精确滑动窗口。若允许固定边界两侧分别用满额度，可用固定窗口。若需要限制突发并连续恢复额度，可用令牌桶。只约束两次成功的最小间隔时可用间隔限频器。后三者都无需为每次成功保留时间点。大额度上线前应按活跃键峰值核算堆余量，并在目标并发度下[复验延迟](TECH.md#限频性能复验)。

数量参数均为正 `int`，时间参数均为能转换为正 `long` 纳秒数的 `Duration`。令牌桶的容量、补充数量和周期可在各自范围内独立配置，容量与周期纳秒数的乘积可以超过 `Long.MAX_VALUE`。例如 `new TokenBucketRateLimiter<String>(200_000, 200_000, Duration.ofDays(1), 64)` 允许每键初始突发 20 万次，此后每 432 毫秒恢复一枚令牌。详见[令牌桶精度与回收](TECH.md#令牌桶精度与回收)。参数或键非法时抛出 `FrameworkException`。

每个实例最多跟踪 `maxKeys` 个键，只回收已恢复全部额度的状态。实例重建后额度重置，不跨进程共享。

- 最小间隔限频在 `maxKeys ≤ 64` 时使用[按时间排列的快照](TECH.md#并发放行与容量回收)。过期项移除和当前放行一次生效。并发更新冲突后重新判断，不因另一个线程正在回收而直接拒绝。有效组合占满时拒绝新键。
- 其余场景在槽位不足时尝试回收一个键，再申请一次。并发清理、索引更新或其他申请抢先占用槽位时，新键可能保守拒绝。拒绝不预留未来额度，后续请求重新判断。已有键不因其他键占满容量而失去剩余额度。

#### 间隔计数器

[`IntervalCounter`](../framework-ratelimiter/src/main/java/com/cloud/framework/ratelimiter/counter/IntervalCounter.java) 按实例聚合次数，独立于 `RateLimiter`，不决定是否执行业务。每个统计维度复用一个实例。构造参数 `interval` 必须能转换为正 `long` 纳秒数。`record()` 等价于 `record(1)`，`record(long count)` 接受正数。非法输入抛出 `FrameworkException`，不改变计数。

- 返回值为 `Optional<IntervalCounter.Summary>`。首次立即返回本次计数，`elapsed` 从创建时算起。此后未到间隔时累计并返回空，达到间隔的调用将自身计数和待汇总次数一起返回，下一段从本次轮换起算。
- 同一次轮换仅一个调用方领取摘要。累计超过 `Long.MAX_VALUE` 时饱和至该值，不提前轮换。摘要中的最大值可能表示已超出范围。下一窗口重新从零累计。
- 无后台刷新、关闭清算或输出失败恢复。没有后续调用时尾部计数不会自动输出。调用方负责处理摘要，适合诊断汇总，需精确持久化或保证关停清算时应另行管理。

[模块目录](../framework-ratelimiter/) · [实现及成本](TECH.md#本地限频)

### `framework-message`

- 提供通用消息契约、统一消息 header、分区选择和消息能力抽象。
- 系统间集成事件实现 `IntegrationEvent<T>`。可直接使用 [`DefaultIntegrationEvent<T>`](../framework-message/src/main/java/com/cloud/framework/message/integration/DefaultIntegrationEvent.java)，也可用自定义 record 或普通类扩展顶层属性。实现六个访问器 `eventId()`、`eventType()`、`occurredAt()`、`aggregateType()`、`aggregateId()`、`payload()`，接口提供同值的默认 JavaBean getter。默认 record 仅浅不可变，调用方须保持非空业务载荷稳定。
- 可靠 Outbox 使用 `PartitionedOperations` 发送持久化的完整事件 JSON。所有分区发送都要求中间件确认。单条确认或整批全部确认后才能正常返回。发送失败或结果未知时抛出异常，已成功的消息可能重复投递。
- 事件创建方保证 `eventId` 全局唯一，发布及写入期间保持事件稳定。字段要求见[共享协议](PROTOCOL.md#集成事件头和分区键)。
- `publishAll` 和 `appendAll` 通过 [@SingleAggregateType](../framework-message/src/main/java/com/cloud/framework/message/integration/validation/SingleAggregateType.java) 要求批内 `aggregateType` 完全相同。不同 `aggregateId` 可以路由到不同分区，允许混合事件类型和载荷类型。
- 通过依赖注入获取启用[方法校验](TECH.md#事件完整性校验)的发布和追加端口。代理先校验整个非空批次，`IntegrationEventPublisher.publishAll` 默认实现按输入顺序逐条发布。发现无效事件时不发送任何一条。发送过程中抛出的异常直接传播，后续事件停止发送，已发事件不会自动撤回。
- `IntegrationEventOutbox.appendAll` 与批量发布遵循相同的聚合类型约束，保留输入顺序。适配器负责校验批次，使用方和适配器共同保证业务写入与可靠 Outbox 追加处于同一事务。
- 生产者和消费者遵守[集成事件头和分区键](PROTOCOL.md#集成事件头和分区键)约定。业务事件的内容和版本由事件定义方维护。
- [PartitionedOperations](../framework-message/src/main/java/com/cloud/framework/message/PartitionedOperations.java) 的单条和批量核心方法只声明来源类型 `T`。按目的地、来源（批量为列表）、正文、消息头、分区参数提取函数的顺序传参。三参和四参重载以来源本身为正文。自定义实现须实现两个五参方法并重新编译。详见[分区发送](TECH.md#分区发送)。
- 分区与延迟发送端口由受管实现启用方法校验，批量重载要求非空列表且每个元素非空。普通正文不级联校验业务属性。提取值由适配器检查。确认与路由结果见[消息错误码](TECH.md#分区发送确认)。
- 分区选择通过 `MessageQueueSelector` 表达，内置哈希取模（`HashMessageQueueSelector`）与一致性哈希（`ConsistentHashMessageQueueSelector`）实现；分区和延迟消息分别通过 `PartitionedOperations`、`DelayedOperations` 表达，不绑定 RabbitMQ、RocketMQ 或 Kafka。
- 消息转换默认名称由 `MessageConverterNames` 声明。

[模块目录](../framework-message/) · 扩展实现 [`framework-starter-message`](../../framework-starter/docs/SCOPE.md#framework-starter-message)、[`framework-starter-message-rabbitmq`](../../framework-starter/docs/SCOPE.md#framework-starter-message-rabbitmq)、[`framework-starter-outbox`](../../framework-starter/docs/SCOPE.md#framework-starter-outbox)

## 保证边界

- 生产能力 module 提供契约与局部技术实现，BOM 与 dependencies 仅管理版本；不包含可启动服务。
- 不提供真实数据库、消息 broker、分布式锁存储或发号实现，运行环境及相应实现由 starter 和使用方组装。
- 锁执行器只围绕回调获取和释放锁，不检测外围数据库事务是否已完成，也不替代数据一致性保护。
- 消息端口不独立保证数据库原子性、消费幂等、ACK、重试或补偿恢复；这些保证属于具体适配实现及使用方。
