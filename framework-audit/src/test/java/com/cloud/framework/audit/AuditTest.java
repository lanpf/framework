package com.cloud.framework.audit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class AuditTest {

    @Test
    void shouldRequireResourceTypeAndExplicitFieldNamesAndExpressions() throws NoSuchMethodException {
        assertNull(Audit.class.getMethod("resourceType").getDefaultValue());
        assertNull(Audit.Field.class.getMethod("name").getDefaultValue());
        assertNull(Audit.Field.class.getMethod("value").getDefaultValue());
    }

    @Test
    void shouldKeepOptionalDeclarationsEmptyOnComposedAnnotations() {
        Audit audit = Publish.class.getAnnotation(Audit.class);

        assertNotNull(audit);
        assertEquals("gateway-config", audit.resourceType());
        assertEquals("", audit.action());
        assertEquals("", audit.correlationId());
        assertEquals(0, audit.input().length);
        assertEquals("", audit.returnFailureWhen());
        assertEquals(0, audit.onReturnSuccess().length);
        assertEquals(0, audit.onReturnFailure().length);
    }

    @Test
    void shouldExposeInputAndSeparateReturnMappingsAtRuntime() throws NoSuchMethodException {
        Audit audit = Operations.class.getMethod("publish", Command.class).getAnnotation(Audit.class);

        assertNotNull(audit);
        assertEquals("#{#cmd.resourceType}", audit.resourceType());
        assertEquals("#{#cmd.action}", audit.action());
        assertEquals("#cmd.correlationId", audit.correlationId());
        assertEquals("!success", audit.returnFailureWhen());
        assertEquals(1, audit.input().length);
        assertField(audit.input()[0], "version", "#cmd.version");
        assertEquals(1, audit.onReturnSuccess().length);
        assertField(audit.onReturnSuccess()[0], "version", "data.version");
        assertEquals(2, audit.onReturnFailure().length);
        assertField(audit.onReturnFailure()[0], "errorCode", "code");
        assertField(audit.onReturnFailure()[1], "errorMessage", "message");
    }

    private static void assertField(Audit.Field field, String name, String value) {
        assertEquals(name, field.name());
        assertEquals(value, field.value());
    }

    @Audit(resourceType = "gateway-config")
    private @interface Publish {}

    private record Command(String resourceType, String action, String correlationId, long version) {}

    private record Response(boolean success, Command data, String code, String message) {}

    private interface Operations {

        @Audit(resourceType = "#{#cmd.resourceType}",
                action = "#{#cmd.action}",
                correlationId = "#cmd.correlationId",
                input = @Audit.Field(name = "version", value = "#cmd.version"),
                returnFailureWhen = "!success",
                onReturnSuccess = @Audit.Field(name = "version", value = "data.version"),
                onReturnFailure = {
                        @Audit.Field(name = "errorCode", value = "code"),
                        @Audit.Field(name = "errorMessage", value = "message")
                })
        Response publish(Command cmd);
    }
}
