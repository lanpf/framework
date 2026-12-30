package com.cloud.framework.message.integration.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** 仅约束批次目的地。集合、元素和事件属性的必填要求由各自的约束声明。 */
@Documented
@Constraint(validatedBy = SingleAggregateTypeValidator.class)
@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER,
        ElementType.ANNOTATION_TYPE, ElementType.TYPE_USE})
@Retention(RetentionPolicy.RUNTIME)
public @interface SingleAggregateType {
    String message() default "Integration events must have a single aggregate type";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
