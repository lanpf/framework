# framework 技术设计

本文维护本工程专属的技术边界；公开能力与保证见 [SCOPE.md](SCOPE.md)。通用工程约定以 AGENTS.md 路由的共享规范为准，不在此重复定义。

## 模块与依赖

- `framework-kernel` 是只依赖 JDK 的最内层 module，提供错误码基础、异常和 `Require`；其他生产 module 可按实际使用单向依赖 kernel，kernel 不依赖任何其他 framework module。
- 除对 `framework-kernel` 的单向依赖外，其他 `framework-*` 生产 module 之间不得相互依赖；每个 module 独立声明自身契约及所需三方依赖。
- 能力模块的生产代码以 `provided` 声明三方依赖。使用方须显式组装所需运行能力，框架 JAR 不捆绑这些实现，也不会将它们传递给使用方。
- 每个 module 只声明实现当前契约所需的最小依赖，不通过聚合型 starter 获取基础类型。
- `framework-dependencies` 默认导入与自身同版本的 `framework-bom`。BOM 内的能力模块统一使用 `revision.version`，默认取 BOM 的 `project.version`。两个版本管理模块均不承载运行时代码。
- 新增能力模块时，同步登记根 POM 的 `modules`、BOM 的 `dependencyManagement` 和 README 模块地图。验证时分别导入两个版本管理入口，检查不指定版本的能力模块能否解析到预期版本。

### 消费方依赖

版本管理只提供版本号。下表中的依赖由消费工程或明确约定的运行环境提供。仅使用已编译的 getter 等方法无需 Lombok。

| 使用路径 | 编译与运行条件 |
| --- | --- |
| `framework-message` 的 `IntegrationEventPublisher` | 事件端口不依赖 Guava。应用需提供 Bean Validation 实现并启用[方法校验](#事件完整性校验)。 |
| `ConsistentHashMessageQueueSelector.select` | 运行时调用 Guava 的 `Hashing`，消费方显式声明 `com.google.guava:guava`。只调用选择器时可用 runtime 作用域。 |
| message、core 的校验 | 编译使用校验注解的代码及运行时解析约束需要 `jakarta.validation:jakarta.validation-api`。执行校验还需要实现，例如 `org.hibernate.validator:hibernate-validator`。core 的 `RestClientProperties` 使用该实现专有的 `@DurationMin`。方法校验须通过代理或显式调用 `ExecutableValidator`。 |
| core 的 `MapStructConfig` | 消费方编译时声明 `org.mapstruct:mapstruct`，在注解处理路径提供同版本的 `org.mapstruct:mapstruct-processor`。生成类使用 Spring 组件模型，编译和容器装配需有 `org.springframework:spring-context`。处理器无需进入运行类路径。 |

例如，已导入 `framework-dependencies` 的消费工程使用一致性哈希时，在 `dependencies` 中加入以下声明。

```xml
<dependency>
    <groupId>com.cloud</groupId>
    <artifactId>framework-message</artifactId>
</dependency>
<dependency>
    <groupId>com.google.guava</groupId>
    <artifactId>guava</artifactId>
    <scope>runtime</scope>
</dependency>
```

[请求属性校验](../framework-tests/src/it/consumers/core-validation/src/main/java/Probe.java)与[消息方法校验](../framework-tests/src/it/consumers/message-validation/src/main/java/Probe.java)使用 Hibernate Validator 的 `ParameterMessageInterpolator`，无需 EL。若使用默认插值器，由消费方或容器提供兼容的 Jakarta EL 实现。

### 独立消费验证

[framework-tests](../framework-tests/README.md) 不在根 POM 模块列表中，只参与独立消费验证，不安装或部署，也不纳入对外 BOM。Invoker 将当前构建的父 POM、两个版本入口及能力制品暂存到模块的 `target/it-repo`，在 `target/it` 下分别构建两组[消费样例](../framework-tests/src/it/consumers/)。样例使用独立父 POM，每次只导入一个版本入口。

Failsafe 运行 [ConsumerIT](../framework-tests/src/test/java/com/cloud/framework/it/ConsumerIT.java)。每个样例在独立类加载器中只加载 JDK、样例自身及 Maven 解析出的运行时依赖。基础样例须从本次构建取得目标 JAR 和必要的 kernel，不能通过测试类路径获得额外实现。增加对外模块时，同步维护样例、根模块清单和 BOM。

## 本地限频

只需声明 `com.cloud:framework-ratelimiter`，生产依赖只有 `framework-kernel`。复用同一个限频器实例，避免每次调用都重建额度。例如对每个诊断键每分钟最多放行一次，可使用以下字段。

```java
private final RateLimiter<String> limiter =
        new IntervalRateLimiter<>(Duration.ofMinutes(1), 64);
```

### 并发放行与容量回收

本地实现使用单调时间 `System.nanoTime()`，测试通过包内构造器注入时间。无后台线程。键的哈希和相等判断必须快速、无阻塞且不重入。各实现的拒绝语义见[公开契约](SCOPE.md#framework-ratelimiter)。

[`IntervalRateLimiter`](../framework-ratelimiter/src/main/java/com/cloud/framework/ratelimiter/local/IntervalRateLimiter.java) 在最多 64 个键时使用按成功时间排列的不可变数组。所有键间隔相同，过期项必定位于数组前缀。满额且最老项未到期时可立即拒绝。其他情况下检查有效项是否包含当前键，拒绝前复核快照身份。放行时只复制有效后缀并追加当前键，通过 CAS 同时发布过期清理和放行结果。竞争失败后重新读时间和快照，重试中不输出日志。每次尝试最多检查 64 项，成功写入以及 CAS 失败的候选快照都会产生分配。该路径不获取桶锁，不保证单个线程的重试次数或延迟上限。

其他场景使用[按键原子更新](../framework-ratelimiter/src/main/java/com/cloud/framework/ratelimiter/local/AbstractLocalRateLimiter.java)。快速拒绝只读取不可变摘要并复核版本身份。成功路径在 `ConcurrentHashMap.compute` 内重新判断，哈希冲突时可能存在桶级竞争。新键通过 `Semaphore.tryAcquire()` 预留槽位，初始化失败时归还。满额后由一个线程在按键更新之外尝试回收，其余申请不等待清理。只有按版本条件删除成功才归还槽位，避免误删并发续期状态或重复归还。

- 最多 64 个键时，找到一个可回收状态就停止。全部槽位占用且均未到期时缓存下一次可能恢复的时间。该路径避免每次成功都维护排序索引。
- 超过 64 个键时，`ConcurrentSkipListMap` 按恢复全部额度的时间排序，以序号区分同一时刻的不同键。时间相对实例起点计算，以无符号顺序比较，支持跨越纳秒计时符号边界。每个键稳定时只有一个索引项，恢复时间变化时登记新项再移除旧项。回收只检查最早候选，核对索引、状态版本和实际额度后才删除。观察到尚未发布或正被替换的版本时保留状态。索引占 O(maxKeys) 空间，变更的期望成本为 O(log maxKeys)。零散过期不再扫描全表，集中续期会增加写入成本和临时分配。

最小间隔、固定窗口和令牌桶每键占常量空间。

### 令牌桶精度与回收

[`TokenBucketRateLimiter`](../framework-ratelimiter/src/main/java/com/cloud/framework/ratelimiter/local/TokenBucketRateLimiter.java) 用最大公约数约分 `refillTokens / refillPeriodNanos`。约分后分子是每纳秒增加的单位数，分母是每枚令牌的成本。每键只保存完整令牌数、低于一枚成本的整数余量和上次成功时间。空桶只需比较补足一枚所需的时间。拒绝不改状态，放行时先补充再扣一枚，到达容量时丢弃超额部分及余量。

乘加前检查 `long` 上界。增量超界且缺口可用 `long` 表示时可直接判定满桶。无法安全计算的乘加或缺口使用 JDK `BigInteger` 临时计算，先比较容量再转换商和余数。普通配置使用 `long`，极端配置会增加临时对象分配。正数向上取整用 `(缺口 - 1) / 每纳秒增加量 + 1`，避免加法溢出。

只有恢复全部额度后才能回收。小容量先扣除已过时间，再将下次检查的等待时间限制在 `Long.MAX_VALUE` 纳秒以内。大容量按相对实例起点的无符号偏移排序，超过 64 位无符号上界时排到末尾。这样超长恢复时间不会挡住恰在 `Long.MAX_VALUE` 纳秒到期的键。单调时钟的计时差按不超过 `Long.MAX_VALUE` 纳秒使用，允许跨越符号边界。

[令牌桶测试](../framework-ratelimiter/src/test/java/com/cloud/framework/ratelimiter/local/TokenBucketRateLimiterTest.java) 用未约分的整数余额模型逐次核对放行结果，并覆盖最大参数和两种回收路径。

### 精确滑动窗口

[`SlidingWindowRateLimiter`](../framework-ratelimiter/src/main/java/com/cloud/framework/ratelimiter/local/SlidingWindowRateLimiter.java) 为每个键维护一个环形时间队列。同一纳秒内成功的许可分别入队。队列满且最早记录仍在窗口内时直接拒绝。放行时移除所有距当前时间至少一个窗口的记录，再把当前时间追加到队尾。如果最新记录也已到期，直接重置队首和长度。

只有同键 `ConcurrentHashMap.compute` 回调访问可变队列。每次放行都发布新的 `Window` 对象，锁外判断只使用其中的最早时间、最新时间和满额标志。快速拒绝与条件删除复核外层版本身份，旧版本无法删除并发续期后的队列。

数组从一个槽位开始，空间不足时按倍数增长，最多分配 `permits` 个槽位。仅扩容时按时间顺序复制队尾和回绕到数组开头的两段。单键连续填入 N 条记录的累计数组分配为 O(N)，稳定容量下不再复制数组，每次成功仍分配一个固定大小的状态摘要。每条记录至多出队一次，队列维护均摊 O(1)，单次扩容或批量移除部分过期记录最坏 O(permits)。数组不会随过期缩小，容量按历史峰值增长，所有键的当前数组合计最多 `maxKeys × permits` 个 long 槽位。扩容期间新旧数组会短暂共存。

[滑动窗口测试](../framework-ratelimiter/src/test/java/com/cloud/framework/ratelimiter/local/SlidingWindowRateLimiterTest.java) 覆盖回绕后扩容、非二次幂额度、单调时间跨符号边界和大额度按需分配。并发测试还验证部分过期时的精确放行数，以及旧键续期和新键回收竞争时的额度归属。

### 限频性能复验

按[容量预算](SCOPE.md#framework-ratelimiter)估算常驻数组。部分过期和扩容发生在同键更新内，哈希碰撞会让其他键一起等待。所有记录都过期时只重置队列位置。下面的[独立入口](../framework-ratelimiter/src/test/java/com/cloud/framework/ratelimiter/local/RateLimiterBenchmark.java)使用 JDK 17，在根目录安装当前工作区后执行。不会进入默认测试或生产 JAR。

```bash
mvn install
mvn -f framework-ratelimiter/pom.xml dependency:build-classpath -Dmdep.outputFile=target/probe.cp -DincludeScope=test
cd framework-ratelimiter
java -Xms384m -Xmx384m -cp "target/test-classes:target/classes:$(cat target/probe.cp)" com.cloud.framework.ratelimiter.local.RateLimiterBenchmark > target/ratelimiter.csv
```

分别用 1、8、32 个线程对单键、32 键及同哈希 32 键写满滑动窗口。间隔限频器预填 64 或 65 个键，分别冻结时钟持续拒绝新键、每次推进一纳秒并按 128 纳秒间隔回收。结束后再次验证可用容量。计数器在同样的步进时钟下轮换并清算校验总量。并发回收允许保守拒绝，吞吐按申请数统计。

每组预热两轮、记录五轮，每轮 65,536 次操作，每线程每 127 次采样一次。比较相同机器、JDK、堆大小和负载下各列中位数。Mops 为每秒百万次，P50、P99 为纳秒，分配量为工作线程字节/次（不可用时为 -1）。`observed` 表示放行次数，计数器场景为最终清算前已输出的计数。回收场景需同时比较放行次数，避免将快速拒绝误读为有效吞吐提升。包含并发协调和模拟时钟成本，准备及清算不计时。先检查进程退出码和 120 行数据，再比较结果。普通回归不设吞吐门槛。

### 间隔计数器

[`IntervalCounter`](../framework-ratelimiter/src/main/java/com/cloud/framework/ratelimiter/counter/IntervalCounter.java) 位于 `com.cloud.framework.ratelimiter.counter`。只需要判断能否执行时使用 `RateLimiter`。需要统计被合并的次数时，每次都调用计数器，在得到摘要后执行日志等外部操作。两者的状态相互独立，先过滤再统计会漏掉被过滤的调用。

```java
private final IntervalCounter ignored = new IntervalCounter(Duration.ofMinutes(1));

void recordIgnored(long batchSize) {
    ignored.record(batchSize).ifPresent(summary ->
            log.info("Ignored count={} windowMs={}", summary.count(), summary.elapsed().toMillis()));
}
```

时间由 `System.nanoTime()` 提供，测试用包内构造器注入单调时钟。相邻轮换的时间差应不超过 `Long.MAX_VALUE` 纳秒，允许跨越符号边界。到期调用将新窗口通过 CAS 发布，只有成功者可以领取旧窗口的计数。首次调用按创建时间计算时长，后续以实际轮换时刻为准，空闲跨越多个间隔也只返回一份摘要。详见[计数契约](SCOPE.md#间隔计数器)。

普通调用按线程 ID 低四位选择 16 个计数槽之一，用 CAS 累加正整数。槽位之间相距 128 字节，减少缓存行竞争。线程映射到同一槽仍可安全写入。轮换者逐槽原子交换为封存标记 `-1` 并求和。与轮换重叠的旧窗口写入如果先成功，次数由该槽的交换操作领取。如果先封存，写入者重新读取窗口和时间。槽内累加、跨槽汇总和加入触发批次均先检查剩余范围，超过上限时保留 `Long.MAX_VALUE`。不同轮换的摘要可能因调用线程调度而乱序返回。

每个活跃窗口的计数数组占用 2 KiB 数据空间，普通累加复用数组。轮换需要扫描 16 个槽并分配新窗口，竞争失败的候选窗口会产生额外分配。极短间隔、大量实例或线程 ID 集中在同一槽时需评估成本。重试不执行日志或业务回调，不保证公平性或单次调用延迟上限。

[间隔计数器测试](../framework-ratelimiter/src/test/java/com/cloud/framework/ratelimiter/counter/IntervalCounterTest.java) 验证时间边界、批量精度、饱和恢复、延迟写入及并发轮换的计数守恒。性能复核时对比短同步区、每次复制状态的 CAS、单槽 CAS 和分槽 CAS。使用单实例、1 至 32 个线程，分别测量长窗口和频繁轮换时的吞吐、延迟分位数和每次分配量。计数器之外的日志输出不计入测试。

### 本地限频验证

[容量索引测试](../framework-ratelimiter/src/test/java/com/cloud/framework/ratelimiter/local/IndexedCapacityTest.java) 验证 64 与 65 键的实现分界、等时到期、零散回收、部分恢复和时间溢出边界。[并发契约测试](../framework-ratelimiter/src/test/java/com/cloud/framework/ratelimiter/local/LocalRateLimiterContractTest.java) 检查同键竞争、哈希碰撞、快速拒绝与回收交错、并发清理时的保守拒绝和异常恢复。[边界测试](../framework-ratelimiter/src/test/java/com/cloud/framework/ratelimiter/local/RateLimiterBoundaryTest.java) 通过注入单调时间模拟跨符号边界、持续满额下逐键恢复和大额度滑动窗口，用固定种子的独立参考模型核对四种算法。运行 `mvn -pl framework-ratelimiter -am test` 可同时验证四种算法的时间边界。

## kernel 与 core 能力包

- kernel 的 `error` 持有错误码结构、`BaseException`、通用 `FrameworkError` 与 `FrameworkException`，`validation` 持有 `Require`。kernel 不使用 Lombok、Spring 或其他三方依赖。
- core 包边界：根包仅保留 package-info。`request` 持有 Request、App/Client/认证会话请求、SessionType 和 RequestError；`response` 持有 BaseResult、Result、PageResult；`pagination` 持有 Pagination、PageQueryRequest、PageQuery、PagedList；`http` 持有 RequestHeader、HeaderType 和 RestClientProperties。`naming`、`mapper`、`util` 保持各自职责。分页参数与内部查询条件放在同一能力包；PageResult 作为响应信封留在 response。

内部页数据 `PagedList` 与 `PageQuery` 归 `core.pagination`，响应信封 `PageResult` 归 `core.response`。这样可以在查询和持久化端口之间交换页数据，同时保持 domain 与 core 相互独立。

## 契约与运行时适配

- HTTP 绑定分两步完成。Web Starter 先反序列化请求，再回填可信上下文并触发校验。core 只定义可绑定类型和[共享请求头](PROTOCOL.md#http-请求头)。
- `ClientContext` 和 `AuthenticatedSessionContext` 在 Getter 声明属性约束。实现类不重复标记字段。校验结果按实际违规条目检查，不能先按路径去重。`AppRequest.appId` 保留自身约束。
- `RequestHeader` 注册表的名称非法或忽略大小写后冲突属于静态声明错误（`100004`）。运行时传入非法名称使用 `100001`，空引用和合法但未登记的名称仍允许查询未命中。
- [锁独立消费样例](../framework-tests/src/it/consumers/lock/src/main/java/Probe.java)仅使用 lock、kernel 和 JDK。`LockContext` 在构造时检查等待时间，复制数组后逐项检查键段。执行器在获取锁前检查上下文和回调。自定义 `LockProvider` 也可能被直接调用，必须在资源名归一化前拒绝无效键段。
- 锁执行器将键段交给 `LockProvider`，由适配器解析实际资源名。仅在获锁后，执行器才将 `lock::unlock` 绑定到私有的 `LockRelease` 接口（继承 `AutoCloseable`），并在 `try-with-resources` 中执行回调和返回值检查。退出作用域时由当前线程释放锁，遵循[默认执行器的异常处理约定](SCOPE.md#framework-lock)。这样 lock 无需依赖 core 或 Redis 客户端。
- 原始领域事件通过 `DomainEventStore` 追加，由 EventStore 适配器在构造持久化信封时分配记录 ID。集成事件由独立的 message 契约表达，业务写入和 Outbox 的事务协作由使用方与适配器完成。
- audit 仅依赖 JDK。声明解析、调用拦截和记录构造的设计见 [Starter 方法审计](../../framework-starter/docs/TECH.md#actuator-方法审计)。

## 分区发送

`PartitionedOperations` 和 `DelayedOperations` 的所有重载在接口上声明参数约束。通过注入的 `@Validated` 实现调用，方法校验先检查目的地、非空来源或正文及各提取函数。批量参数用 `@NotEmpty List<@NotNull T>`，空元素保留违规索引。普通消息不级联到业务属性。实现不得重复声明约束，也不能依靠重载间的自调用触发校验。

[分区选择器](../framework-message/src/main/java/com/cloud/framework/message/support/MessageQueueSelector.java) 是普通 Java 抽象，无需方法校验。两种算法先用 `Require` 检查分区数为正，再解析直接键或消息头。缺失键和非法分区数均为 `100001`，不改变哈希或路由规则。

`convertAndSend` 和 `convertAndSendBatch` 的 `Function<? super T, ?> payloadSupplier` 可以返回与来源不同类型的正文。便捷重载使用 `Function.identity()`。每次发送尝试按输入位置分别将同一原始来源传给三个提取函数，每个函数最多执行一次。来源、正文和分区参数均不得为 null，消息头为 null 表示无自定义头。

首次发送前完成整批提取、结果检查、[分区键解析](PROTOCOL.md#集成事件头和分区键)、路由及可预先完成的转换。准备失败时零发送。开始投递后可能部分成功，重试须处理重复消息。

## 分区发送确认

`PartitionedOperations` 由适配器保障确认，调用方以正常返回为成功依据。客户端排队不算确认，发送确认也不代表消费完成。批量准备失败时零发送，开始发送后不保证原子性。中断须恢复线程标记，未知结果按失败处理，重试时应考虑重复投递。

[MessageError](../framework-message/src/main/java/com/cloud/framework/message/error/MessageError.java) 只定义下列四项中间件结果。消息模块使用前缀 `100`、本地码段 `400–419`，其余 `404–419` 保留。

| 完整码 | 错误 | 标准消息 |
| --- | --- | --- |
| `100400` | `SEND_CONFIRMATION_INTERRUPTED` | Message send confirmation was interrupted |
| `100401` | `SEND_CONFIRMATION_TIMEOUT` | Message send confirmation timed out |
| `100402` | `SEND_CONFIRMATION_FAILED` | Message send confirmation failed |
| `100403` | `MESSAGE_UNROUTABLE` | Message could not be routed |

适配器按[通用错误](#框架错误归属)处理其他技术故障。必需组件缺失使用 `100003`，确认机制未正确启用、目的地未配置或静态延迟配置非法使用 `100004`。调用方提供的提取函数返回非法正文、分区键或延迟（缺失、负值、超出支持范围）使用 `100001`。选择器返回越界分区等依赖结果违约使用 `100002`。方法约束违规保留原始路径和索引。诊断信息不得替换标准消息。

## 事件完整性校验

可靠 Outbox 检查快照后直接将持久化记录作为来源，逐条通过 `convertAndSend` 提取正文、身份头和分区键。每次发送前检查剩余租约和预算。只有全部确认成功后才能提交完成状态。分区适配器负责落实确认契约，缺少确认能力时禁止启用可靠发布。

`IntegrationEvent<T>` 的默认 getter 委托给 record 风格访问器，属性约束只声明在 getter 上。`getPayload()` 使用 `@NotNull @Valid` 递归校验业务对象。扩展实现须保证两种访问方式返回一致。发布和 Outbox 接口在参数上声明级联校验，批量参数分别约束容器、元素及元素内部字段。运行环境需要实际启用方法校验，不能依靠普通 Java 调用自动触发注解。

调用方注入启用方法校验的端口。代理在进入方法前检查整批，默认违规抛出 `ConstraintViolationException`。默认 `publishAll` 仅按序调用 `publish`，内部自调用不依赖再次拦截。消息头工具仅映射身份字段。

`@SingleAggregateType` 逐项比较非空白聚合类型，比较状态仅保留在本次调用内。空批次、空元素与空白属性分别交给容器、元素和属性约束。入口聚合类型不一致保留约束违规。可靠 Outbox 适配器独立检查已保存信封及批次顺序。Broker 确认、重试和事务提交信号属于适配器。

[独立消费校验](../framework-tests/src/it/consumers/message-validation/src/main/java/Probe.java) 使用 Bean Validation 的方法校验入口验证发布和追加契约。相同聚合类型允许不同聚合 ID 和载荷类型。跨聚合类型、缺失载荷或业务对象违反嵌套约束时应报告违规。

## 审计快照与确认

`AuditPolicy` 只定义失败处理。尽力审计保留业务结果。强制审计在方法正常返回但审计失败时传播异常，方法已抛异常时保留原异常并附加审计故障。写入器按记录的策略选择故障隔离或共同提交。强制审计故障由[核心适配器](../../framework-starter/docs/TECH.md#审计故障处理与限频)以技术错误码 `100540` 报告。业务异常禁用抑制时无法附加故障，应用不得仅凭附加异常为空决定提交。应用负责确保失败路径不会单独提交业务变更，包括外层捕获异常的场景。事务、存储原子操作等保障机制由应用按副作用选择。需要独立留存失败尝试时另行提供可靠通道。

声明解析与调用拦截由适配器实现。正常返回只选取成功或失败分支之一，抛出异常时跳过返回表达式，使用允许公开的错误码和消息。记录构造方在调用前冻结入参，结束时冻结出参。两份快照均为独立的 JSON 对象字符串，成功和失败共享调用前快照。由适配器序列化，写入端按需解析。写入器遵守[审计契约](SCOPE.md#framework-audit)，具体存储确认及故障处理由适配器定义。

## 技术校验

普通抽象的默认方法校验自身的技术前提及依赖返回值。`LongIdGenerator.nextLongId` 拒绝空白或缺失的名称，`Repository.existsById` 拒绝空 ID（`100001`）。发号返回 null 或查询返回 null 而非 Optional 时使用 `100002`。领域标识的业务有效性仍由具体领域定义。

`Require.notNull(value, message)` 直接检查空值，其他断言用它校验回调及错误供应器，避免递归调用。`BaseException` 和 `ErrorCodePrefix` 位于断言失败时构造异常和错误码的路径，保留直接空值检查，保持 `validation` 到 `error` 的单向依赖。请求头校验的诊断只描述格式和长度限制，不回显输入。

## 框架错误归属

- 六位错误码的前三位按错误契约的所有者分配。`FRAMEWORK`（`100–199`）用于框架定义的错误，`EDGE`（`200–299`）用于网关及业务服务的入站 adapter 自己定义的接入错误，`SERVICE`（`300–899`）用于业务服务定义的领域、应用与基础设施错误。接入层返回框架或业务服务的错误时保留原码。

`framework-kernel` 的 [FrameworkError](../framework-kernel/src/main/java/com/cloud/framework/kernel/error/FrameworkError.java) 使用前缀 `100`，启用本地码 `000–006`，保留 `007–009`。对外消息在表中标准消息前加 `FRAMEWORK: `。

| 完整码 | 错误 | 标准消息 | 使用场景 |
| --- | --- | --- | --- |
| `100000` | `INTERNAL_ERROR` | Internal error | 统一边界无法分类的内部故障 |
| `100001` | `ILLEGAL_ARGUMENT` | Illegal argument | 非法技术入参或调用方提供的无效提取值 |
| `100002` | `ILLEGAL_STATE` | Illegal state | 执行条件不成立或依赖返回值违约 |
| `100003` | `DEPENDENCY_MISSING` | Missing dependency | 缺失必需的类、Bean 或 Provider |
| `100004` | `CONFIGURATION_INVALID` | Invalid configuration | 已有组件的配置或静态声明非法 |
| `100005` | `SERIALIZATION_FAILED` | Serialization failed | 对象写出为数据失败 |
| `100006` | `DESERIALIZATION_FAILED` | Deserialization failed | 数据还原为对象失败 |

[FrameworkException](../framework-kernel/src/main/java/com/cloud/framework/kernel/error/FrameworkException.java) 的七个同名小驼峰工厂均支持无参、诊断消息、诊断消息加原因。保留安全的原因链，内部诊断由 `getMessage()` 获取，对外使用 `getErrorMessage()`。请求正文解析和持久化信封损坏遵循各自协议。

[Require](../framework-kernel/src/main/java/com/cloud/framework/kernel/validation/Require.java) 的普通参数检查使用 `illegalArgument`，状态检查的字符串重载使用 `illegalState`。其他语义通过供应器按需创建异常，成功时不调用供应器。调用方传入空供应器或供应器返回空异常均属于非法参数。

```java
Require.notNull(clock, () -> FrameworkException.dependencyMissing("Clock bean is missing"));
Require.state(timeout > 0, () -> FrameworkException.configurationInvalid("Timeout must be positive"));
```

- 新错误枚举首项本地码以零结尾，有表示整体无效的通用 `*_INVALID` 时将其放在首位。不得调整已发布编号。
- 能够稳定识别和恢复的技术失败由能力所有者声明错误枚举，并统一通过 `FrameworkException` 抛出。
- 未分类的 JDK 或三方异常不在来源处无差别包装；统一边界记录后返回 `INTERNAL_ERROR`。框架技术异常在 Web 边界返回服务端错误和稳定枚举消息，不暴露调用点诊断文本。

### 跨工程错误码登记

两个工程共用 `FRAMEWORK` 前缀 `100`。下表登记三位本地码，完整错误码由 `BaseError` 生成。当前无已发布后停用的编号。新增能力错误前须同时核对两个工程的启用项与保留段。

| 能力 | 所属模块 | 已启用 | 保留 |
| --- | --- | --- | --- |
| 通用技术错误 | `framework-kernel` | `000–006` | `007–009` |
| Web 请求 | `framework-core` | `020–022` | `023–029` |
| 锁 | `framework-lock` | 无 | `300–319` |
| [消息发送结果](#分区发送确认) | `framework-message` | `400–403` | `404–419` |
| [Outbox 信封](../../framework-starter/docs/TECH.md#outbox-错误分类) | `framework-starter-outbox` | `500` | `501–519` |
| [领域事件存储](../../framework-starter/docs/TECH.md#技术接口校验与错误分类) | `framework-starter-domain-eventstore` | 无 | `520–539` |
| [强制审计](../../framework-starter/docs/TECH.md#审计故障处理与限频) | `framework-starter-audit` | `540` | 无 |
| 持久化 | `framework-persistence` | `600` | `601–619` |

锁适配器发现静态配置冲突时调用 `FrameworkException.configurationInvalid(message)`，复用 `100004`。具体配置项只出现在内部诊断中。领域事件存储和审计快照写入 JSON 失败共用 `100005`，快照读取失败使用 `100006`。持久化 Outbox 信封违反完整性约束使用 `100500`。

[Core 独立消费样例](../framework-tests/src/it/consumers/core/src/main/java/Probe.java)在两个版本入口下检查通用错误和请求错误到普通及分页响应的转换。全部能力的编号、归属、公开消息和保留段由 [starter 跨工程错误码验收](../../framework-starter/docs/TECH.md#跨工程错误码验收)统一核对。新增错误时同步更新本表和验收清单。framework 的构建保持独立。

## 异常与响应转换

错误码命名空间标识契约所有者。异常类型决定消息来源。例如业务服务的数据库错误可以使用 `SERVICE` 前缀并实现 `TechError`。错误定义应保持稳定，错误码在构造时保存。技术异常的公开消息取自构造时传入的原始错误对象，业务异常的公开消息取自构造时保存的业务消息。子类覆盖 `getError()` 或 `getMessage()` 不会改变这两个分支的 `getErrorMessage()`。

普通和分页响应调用同一组异常访问器，无需依赖具体异常类型。新技术异常继承 `TechException`，业务异常继承 `BizException`。后者仅接受业务错误及可选原因，避免调用点替换业务消息。

`BaseError` 和 `BaseException` 使用 Java 17 的 `sealed` 限制直接子类型。技术和业务分支均为 `non-sealed`，允许其他模块扩展。两条异常分支分别以 `final` 方法实现基类的公开抽象方法 `getErrorMessage()`。`FrameworkException` 构造器只接受 `TechError`。

## 公开 Java 契约

- 公共契约以 JavaBean 风格 `getX()` 为规范访问器，同时提供紧凑风格 `x()` 委托；record 数据载体以紧凑访问器为规范并补充 `getX()` 委托。两类访问器语义一致、成对维护，不承载不同含义。
- `PageQuery` 和 `LockContext` 的 Bean 访问器委托给 record 组件访问器。`AuditRecord` 的紧凑访问器委托给对应 getter。实现方须提供 `getPolicy()`、`getCorrelationId()`、`getInput()` 和 `getOutput()`，已移除旧的 `getPayload()`。自定义实现须同步更新并重新编译。
- `EntityId.validate()` 在基类构造期间执行。子类只能依赖已规范化的标识值，追加规则时先调用 `super.validate()`，避免跳过上层校验。
- 常量容器和纯静态工具类使用显式 final class 与 private 构造器，不用 Lombok 隐藏这一类简单结构。
- HTTP 请求头由 `RequestHeader` 枚举声明规范 headerName；消息头单独维护线上键，二者不因形式统一而改名。枚举方法值不能用作 Java 注解的字符串编译期常量。
- Header 名称比较键使用 Locale.ROOT 转小写，避免默认区域设置改变匹配结果。
- `NamespacedResourceNameResolver` 在构造时通过 `Require.notNull` 校验解析器和载体，缺失时抛出错误码为 `100001` 的框架异常。命名空间值为空时由解析器决定回退策略。最终返回空白或 null 前缀属于非法状态（`100002`），避免生成错误的资源名。
- 资源名解析支持注入命名空间与不注入命名空间两种策略，framework 内部不引入业务场景 KeyResolver 层级。
- `Result<T>` 的 payload 为透明引用，框架不按运行时类型复制或转换，不声称其整体不可变；`PageResult`、`PagedList` 明确拥有列表容器，各自在构造边界完成不可修改浅复制。
- 请求绑定与 Header 回填需要分步赋值，请求载体保持可变 JavaBean；具备完整状态的分页条件使用 record。此处只记录选型原因，通用类型选择政策由共享规范维护。

## 共享规范入口

[工程任务路由](../AGENTS.md) 指向本地同步的规则。共享约定由以下规范维护。

- [依赖](../../engineering-guidance-publisher/standards/bp_dependencies.md)、[Java 与集合所有权](../../engineering-guidance-publisher/standards/bp_java.md#集合所有权与防御性复制)、[通用工具](../../engineering-guidance-publisher/standards/bp_common_tools.md)
- [校验](../../engineering-guidance-publisher/standards/bp_validation.md)、[错误码](../../engineering-guidance-publisher/standards/bp_error_codes.md)、[命名](../../engineering-guidance-publisher/standards/bp_naming.md)、[单元测试](../../engineering-guidance-publisher/standards/bp_unit_testing.md)
- [锁](../../engineering-guidance-publisher/standards/bp_lock.md)、[消息](../../engineering-guidance-publisher/standards/bp_messaging.md)
