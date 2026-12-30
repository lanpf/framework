package com.cloud.framework.message.integration.validation;

import com.cloud.framework.message.integration.IntegrationEvent;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.Collection;

public final class SingleAggregateTypeValidator implements ConstraintValidator<SingleAggregateType, Collection<?>> {
    @Override
    public boolean isValid(Collection<?> events, ConstraintValidatorContext context) {
        if (events == null) {
            return true;
        }
        String destination = null;
        for (Object element : events) {
            if (element == null) {
                continue;
            }
            if (!(element instanceof IntegrationEvent<?> event)) {
                return false;
            }
            String type = event.aggregateType();
            if (type == null || type.isBlank()) {
                continue;
            }
            if (destination == null) {
                destination = type;
            } else if (!destination.equals(type)) {
                return false;
            }
        }
        return true;
    }
}
