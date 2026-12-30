# 共享请求头与消息头

本文定义跨工程使用的字段名称、值的含义及兼容边界。模块职责见 [SCOPE.md](SCOPE.md)。字段常量以链接的 Java 声明为准。

## HTTP 请求头

[RequestHeader](../framework-core/src/main/java/com/cloud/framework/core/http/RequestHeader.java) 声明线上名称和用途分类。字段名比较不区分大小写。以下必填性适用于声明了相应上下文的请求。

| 请求头 | 字段或用途 | 约束 |
| --- | --- | --- |
| `X-App-Id` | `AppRequest.appId` | 必填 |
| `X-App-Platform`、`X-App-Version` | `appPlatform`、`appVersion` | 可选 |
| `X-Client-Id` | `ClientContext.clientId` | 必填 |
| `X-User-Id`、`X-Session-Id` | `AuthenticatedSessionContext.userId`、`sessionId` | 均必填 |
| `X-Session-Type` | [SessionType](../framework-core/src/main/java/com/cloud/framework/core/request/SessionType.java) | `HOST_SESSION` 为宿主登录会话，`BROWSER_SESSION` 为受限浏览器会话。缺失或未知值不得默认按宿主会话处理。 |
| `X-Signature`、`X-Timestamp`、`X-Nonce`、`X-Credential-Id` | 签名相关字段 | 适用条件及签名算法见 [Gateway 协议](../../gateway/docs/PROTOCOL.md) |

会话类型来自入口认证结果，按路由策略转发。字段登记本身不授予信任。可信上下文的写入、覆盖和校验职责见 [core 协作边界](SCOPE.md#framework-core)。HTTP 状态码和异常响应由 [WebMVC](../../framework-starter/docs/SCOPE.md#framework-starter-webmvc) 和 [WebFlux](../../framework-starter/docs/SCOPE.md#framework-starter-webflux) 适配器定义。

## 集成事件头和分区键

[IntegrationEventHeaders](../framework-message/src/main/java/com/cloud/framework/message/integration/IntegrationEventHeaders.java) 从 [IntegrationEvent](../framework-message/src/main/java/com/cloud/framework/message/integration/IntegrationEvent.java) 提取四个字符串身份字段。线上名称见 [IntegrationEventMessageHeaders](../framework-message/src/main/java/com/cloud/framework/message/integration/IntegrationEventMessageHeaders.java)。

| 消息头 | 事件字段 |
| --- | --- |
| `x-event-id` | `eventId` |
| `x-event-type` | `eventType` |
| `x-aggregate-type` | `aggregateType` |
| `x-aggregate-id` | `aggregateId` |

四个身份字段均为必填字符串，不能为 `null`、空串或纯空白。构造消息头时保留原值。发生时间 `occurredAt` 必须为非空 `Instant`，仅随事件正文传输。业务数据 `payload` 必须非空，可随事件携带顶层扩展属性。可靠 Outbox 快照保存整个事件的 JSON 原文。事件创建方通过 `eventType()` 显式声明稳定的业务类型，例如 `order.created`。`IntegrationEventHeaders.from(eventId, eventType, aggregateType, aggregateId)` 从快照身份构造相同的四个头。二进制正文使用 `MessageHeaders.CONTENT_TYPE` 和 `CONTENT_ENCODING` 声明传输属性，可靠快照分别指定 `application/json` 和 `UTF-8`。批量发布以共同的 `aggregateType` 指定目的地，逐条使用各自的 `aggregateId` 作为分区键。

分区发送另用 [MessageHeaders.PARTITION_KEY](../framework-message/src/main/java/com/cloud/framework/message/support/MessageHeaders.java) 声明的 `x-partition-key`。[PartitionKeyResolver](../framework-message/src/main/java/com/cloud/framework/message/support/PartitionKeyResolver.java) 接受直接传入的键或从映射中读取该字段。直接入参为 `null`、映射缺少该键或对应值为 `null` 时拒绝分区选择，错误码为 `100001`。内部诊断区分直接入参和头字段，不回显原始值。消息编码与投递由[消息适配器](../../framework-starter/docs/SCOPE.md#framework-starter-message)负责。

已发布字段的名称和含义保持稳定。变更前需核对生产方、消费方及在途消息的兼容性。
