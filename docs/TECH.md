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
| `framework-message` 的 `IntegrationEventPublisher` | 只调用端口时不需要 Guava 或校验实现。未启用方法校验时，适配器仍须执行[事件完整性校验](#事件完整性校验)。 |
| `ConsistentHashMessageQueueSelector.select` | 运行时调用 Guava 的 `Hashing`，消费方显式声明 `com.google.guava:guava`。只调用选择器时可用 runtime 作用域。 |
| message、lock、core 的校验 | 编译使用校验注解的代码及运行时解析约束需要 `jakarta.validation:jakarta.validation-api`。执行校验还需要实现，例如 `org.hibernate.validator:hibernate-validator`。core 的 `RestClientProperties` 和 lock 的 `LockContext` 使用该实现专有的 `@DurationMin`。方法校验须通过代理或显式调用 `ExecutableValidator`。 |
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

[消费样例](../framework-tests/src/it/consumers/)使用 Hibernate Validator 的 `ParameterMessageInterpolator`，无需 EL。若使用默认插值器，由消费方或容器提供兼容的 Jakarta EL 实现。

### 独立消费验证

[framework-tests](../framework-tests/README.md) 不在根 POM 模块列表中，只参与独立消费验证，不安装或部署，也不纳入对外 BOM。Invoker 将当前构建的父 POM、两个版本入口及能力制品暂存到模块的 `target/it-repo`，在 `target/it` 下分别构建两组[消费样例](../framework-tests/src/it/consumers/)。样例使用独立父 POM，每次只导入一个版本入口。

Failsafe 运行 [ConsumerIT](../framework-tests/src/test/java/com/cloud/framework/it/ConsumerIT.java)。每个样例在独立类加载器中只加载 JDK、样例自身及 Maven 解析出的运行时依赖。基础样例须从本次构建取得目标 JAR 和必要的 kernel，不能通过测试类路径获得额外实现。增加对外模块时，同步维护样例、根模块清单和 BOM。

## kernel 与 core 能力包

- kernel 的 `error` 持有错误码结构、`BaseException`、通用 `FrameworkError` 与 `FrameworkException`，`validation` 持有 `Require`。kernel 不使用 Lombok、Spring 或其他三方依赖。
- core 包边界：根包仅保留 package-info。`request` 持有 Request、App/Client/认证会话请求、SessionType 和 RequestError；`response` 持有 BaseResult、Result、PageResult；`pagination` 持有 Pagination、PageQueryRequest、PageQuery、PagedList；`http` 持有 RequestHeader、HeaderType 和 RestClientProperties。`naming`、`mapper`、`util` 保持各自职责。分页参数与内部查询条件放在同一能力包；PageResult 作为响应信封留在 response。

内部页数据 `PagedList` 与 `PageQuery` 归 `core.pagination`，响应信封 `PageResult` 归 `core.response`。这样可以在查询和持久化端口之间交换页数据，同时保持 domain 与 core 相互独立。

## 契约与运行时适配

- HTTP 绑定分两步完成。Web Starter 先反序列化请求，再回填可信上下文并触发校验。core 只定义可绑定类型和[共享请求头](PROTOCOL.md#http-请求头)。
- 锁方法的参数约束由接口声明。Bean Validation 用 `@NotEmpty` 校验键段数组，`LockContext` 在复制后逐项拒绝空白或缺失的键段。`@NotBlank` 直接标在可变参数上会对整个数组求值。构造器和执行器保留显式检查，覆盖无代理调用。
- 锁执行器将键段交给 `LockProvider`，由适配器解析实际资源名。仅在获锁后，执行器才将 `lock::unlock` 绑定到私有的 `LockRelease` 接口（继承 `AutoCloseable`），并在 `try-with-resources` 中执行回调和返回值检查。退出作用域时由当前线程释放锁，遵循[默认执行器的异常处理约定](SCOPE.md#framework-lock)。这样 lock 无需依赖 core 或 Redis 客户端。
- 原始领域事件通过 `DomainEventStore` 追加，由 EventStore 适配器在构造持久化信封时分配记录 ID。集成事件由独立的 message 契约表达，业务写入和 Outbox 的事务协作由使用方与适配器完成。
- audit 仅依赖 JDK。声明解析、调用拦截和记录构造的设计见 [Starter 方法审计](../../framework-starter/docs/TECH.md#actuator-方法审计)。

## 事件完整性校验

`IntegrationEvent` 的 getter 声明字段约束。发布和 Outbox 接口在参数上声明级联校验，批量参数分别约束容器、元素及元素内部字段。运行环境需要实际启用方法校验，不能依靠普通 Java 调用自动触发注解。

无方法校验的适配器在首次副作用前调用 [IntegrationEventValidator](../framework-message/src/main/java/com/cloud/framework/message/integration/IntegrationEventValidator.java) 的 `validate(event)` 或 `validateBatch(events)`。覆盖 `publishAll` 的实现也需执行整批检查。默认批量发布和消息头构造直接执行显式检查，非法输入抛出 `FrameworkException`（`100001`）。构造消息头时使用同一次读取并校验的身份字段，诊断只包含字段和约束。

通用检查不限制不同事件的聚合归属。可靠 Outbox 适配器另行检查同一聚合并维护批次顺序，沿用自己的批次错误码。Broker 确认、重试和事务提交信号属于适配器。

## 审计快照与确认

`AuditPolicy` 只定义失败处理。尽力审计保留业务结果。强制审计在方法正常返回但审计失败时传播异常，方法已抛异常时保留原异常并附加审计故障。写入器按记录的策略选择故障隔离或共同提交。强制审计故障由[核心适配器](../../framework-starter/docs/TECH.md#审计故障处理与限频)以技术错误码 `100540` 报告。业务异常禁用抑制时无法附加故障，应用不得仅凭附加异常为空决定提交。应用负责确保失败路径不会单独提交业务变更，包括外层捕获异常的场景。事务、存储原子操作等保障机制由应用按副作用选择。需要独立留存失败尝试时另行提供可靠通道。

声明解析与调用拦截由适配器实现。正常返回只选取成功或失败分支之一，抛出异常时跳过返回表达式，使用允许公开的错误码和消息。记录构造方在调用前冻结入参，结束时冻结出参。两份快照均为独立的 JSON 对象字符串，成功和失败共享调用前快照。由适配器序列化，写入端按需解析。写入器遵守[审计契约](SCOPE.md#framework-audit)，具体存储确认及故障处理由适配器定义。

## 技术校验

`Require.notNull(value, message)` 直接检查空值，其他断言用它校验回调及错误供应器，避免递归调用。`BaseException` 和 `ErrorCodePrefix` 位于断言失败时构造异常和错误码的路径，保留直接空值检查，保持 `validation` 到 `error` 的单向依赖。请求头校验的诊断只描述格式和长度限制，不回显输入。

## 框架错误归属

- 六位错误码的前三位按错误契约的所有者分配。`FRAMEWORK`（`100–199`）用于框架定义的错误，`EDGE`（`200–299`）用于网关及业务服务的入站 adapter 自己定义的接入错误，`SERVICE`（`300–899`）用于业务服务定义的领域、应用与基础设施错误。接入层返回框架或业务服务的错误时保留原码。
- `FrameworkError` 只保留 `INTERNAL_ERROR`、`ILLEGAL_ARGUMENT`、`ILLEGAL_STATE` 三个跨能力通用错误。
- 能够稳定识别和恢复的技术失败由能力所有者声明错误枚举，并统一通过 `FrameworkException` 抛出：Web 入口归 core，锁归 lock，消息归 message，Outbox 与事件存储归对应 starter，持久化能力归 persistence。
- 框架本地码按能力分段：通用 `000-009`、Web `020-029`、锁 `300-319`、消息 `400-419`、Outbox `500-519`、事件存储 `520-539`、持久化 `600-619`。新增错误只在真实调用场景存在时追加。
- 未分类的 JDK 或三方异常不在来源处无差别包装；统一边界记录后返回 `INTERNAL_ERROR`。框架技术异常在 Web 边界返回服务端错误和稳定枚举消息，不暴露调用点诊断文本。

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
- `NamespacedResourceNameResolver` 在构造时通过 `Require.notNull` 校验解析器和载体，缺失时抛出错误码为 `100001` 的框架异常。命名空间值为空时由解析器决定回退策略。
- 资源名解析支持注入命名空间与不注入命名空间两种策略，framework 内部不引入业务场景 KeyResolver 层级。
- `Result<T>` 的 payload 为透明引用，框架不按运行时类型复制或转换，不声称其整体不可变；`PageResult`、`PagedList` 明确拥有列表容器，各自在构造边界完成不可修改浅复制。
- 请求绑定与 Header 回填需要分步赋值，请求载体保持可变 JavaBean；具备完整状态的分页条件使用 record。此处只记录选型原因，通用类型选择政策由共享规范维护。

## 共享规范入口

[工程任务路由](../AGENTS.md) 指向本地同步的规则。共享约定由以下规范维护。

- [依赖](../../engineering-guidance-publisher/standards/bp_dependencies.md)、[Java 与集合所有权](../../engineering-guidance-publisher/standards/bp_java.md#集合所有权与防御性复制)、[通用工具](../../engineering-guidance-publisher/standards/bp_common_tools.md)
- [校验](../../engineering-guidance-publisher/standards/bp_validation.md)、[错误码](../../engineering-guidance-publisher/standards/bp_error_codes.md)、[命名](../../engineering-guidance-publisher/standards/bp_naming.md)、[单元测试](../../engineering-guidance-publisher/standards/bp_unit_testing.md)
- [锁](../../engineering-guidance-publisher/standards/bp_lock.md)、[消息](../../engineering-guidance-publisher/standards/bp_messaging.md)
