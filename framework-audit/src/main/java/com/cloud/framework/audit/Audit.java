package com.cloud.framework.audit;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 声明方法审计。正常完成审计时生成一条 {@link AuditRecord}。尽力审计准备失败时跳过记录，强制审计准备失败时阻止调用。
 *
 * <p>Starter 在启动时解析声明。引用具名入参时使用 {@code #参数名}，
 * Java 编译时需通过 {@code -parameters} 保留参数名。
 *
 * <p>按需声明允许审计的字段，避免完整请求、响应及敏感明文。声明字段须可序列化，适配器在调用前将入参、结束时将所选出参或允许的错误字段分别冻结为 JSON 对象文本，适配器不提供脱敏。
 *
 * <p>只有正常返回时才求值 {@link #returnFailureWhen()} 并选择对应的出参字段。
 * 方法抛出异常时直接记为 {@link AuditRecord.Outcome#FAILURE}，
 * 由 Starter 的异常规则提取错误信息，跳过所有返回值表达式。
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.METHOD, ElementType.ANNOTATION_TYPE})
public @interface Audit {

    /**
     * 强制审计只保证故障传播。应用必须在执行前确认业务变更和审计记录可以原子生效。
     * @return 审计策略，默认为尽力审计
     */
    AuditPolicy policy() default AuditPolicy.BEST_EFFORT;

    /**
     * 审计关注的主要资源类型，必填。固定值可写 {@code gateway-config}，
     * 动态值可写 SpEL 模板 {@code #{#cmd.resourceType}}。
     *
     * @return 求值后非空白的资源类型声明
     */
    String resourceType();

    /**
     * 执行的动作标识，支持与 {@link #resourceType()} 相同的模板语法。
     * 留空时由 Starter 在启动扫描时补齐，例如使用 HTTP 方法映射的 {@code name}。
     * 无法补齐时启动失败。
     *
     * @return 动作标识声明，默认留空
     */
    String action() default "";

    /**
     * 可选的外部关联标识，使用普通 SpEL，例如 {@code #cmd.correlationId}。
     * 求值结果应为字符串或标量（数字、字符、布尔、{@code UUID}、枚举），标量转为字符串；
     * 留空、求值为 {@code null} 或空白字符串时记录的 {@link AuditRecord#correlationId()} 为 {@code null}。
     *
     * @return 关联标识的取值表达式，默认留空
     */
    String correlationId() default "";

    /**
     * 方法执行前从具名入参提取并冻结的字段。成功和失败记录都包含这份入参快照。
     *
     * @return 入参字段声明，默认不提取字段
     */
    Field[] input() default {};

    /**
     * 方法正常返回后，以原始返回值为根对象求值。结果为 {@code true} 时记为
     * {@link AuditRecord.Outcome#FAILURE}，否则记为 {@link AuditRecord.Outcome#SUCCESS}。
     * 留空时采用 Starter 为返回类型提供的默认条件，仍为空时正常返回即成功。
     *
     * @return 判定返回失败的布尔 SpEL 表达式，默认留空
     */
    String returnFailureWhen() default "";

    /**
     * 以成功返回值为根对象提取字段。例如从包装结果中读取版本可写 {@code data.version}。
     *
     * @return 返回成功时的出参字段声明，默认不提取字段
     */
    Field[] onReturnSuccess() default {};

    /**
     * 以被判定为失败的返回值为根对象提取字段。留空时采用 Starter 为返回类型提供的
     * 默认字段，显式声明时整体替换默认字段。方法抛出异常时不使用此映射。
     *
     * @return 返回失败时的出参字段声明，默认留空
     */
    Field[] onReturnFailure() default {};

    /** 声明一个审计字段，字段名和取值表达式均为必填项。 */
    @Documented
    @Retention(RetentionPolicy.RUNTIME)
    @Target({})
    @interface Field {

        /** @return 字段名，在所属的字段映射内唯一 */
        String name();

        /** @return 普通 SpEL 表达式，例如入参的 {@code #cmd.version} 或出参的 {@code data.version} */
        String value();
    }
}
