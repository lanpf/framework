package com.cloud.framework.audit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class AuditRecordTest {

    @Audit(resourceType = "order")
    void query() {}

    @Audit(resourceType = "order", policy = AuditPolicy.REQUIRED)
    void publish() {}

    @Test
    void shouldExposePolicyAtRuntime() throws NoSuchMethodException {
        assertEquals(AuditPolicy.BEST_EFFORT, getClass().getDeclaredMethod("query").getAnnotation(Audit.class).policy());
        assertEquals(AuditPolicy.REQUIRED, getClass().getDeclaredMethod("publish").getAnnotation(Audit.class).policy());
    }

    @Test
    void shouldDelegateCompactAccessorsToExistingGetters() {
        AuditRecord record = new Entry(AuditRecord.Outcome.SUCCESS, null);

        assertEquals(AuditPolicy.REQUIRED, record.policy());
        assertEquals(record.getPrincipal(), record.principal());
        assertEquals(record.getTimestamp(), record.timestamp());
        assertEquals(record.getResourceType(), record.resourceType());
        assertEquals(record.getAction(), record.action());
        assertEquals(record.getOutcome(), record.outcome());
        assertEquals(record.getCorrelationId(), record.correlationId());
        assertEquals(record.getInput(), record.input());
        assertEquals(record.getOutput(), record.output());
    }

    @Test
    void shouldExposeBothTerminalOutcomesAndFrozenSnapshotsToTypedRecorders() {
        List<Entry> records = new ArrayList<>();
        AuditRecorder<Entry> recorder = records::add;
        recorder.record(new Entry(AuditRecord.Outcome.SUCCESS, null));
        recorder.record(new Entry(AuditRecord.Outcome.FAILURE, "op-1"));

        assertEquals(List.of("SUCCESS", "FAILURE"), records.stream().map(r -> r.outcome().name()).toList());
        assertEquals("{}", records.get(0).input());
        assertEquals("{}", records.get(1).output());
        assertEquals(null, records.get(0).correlationId());
        assertEquals("op-1", records.get(1).correlationId());
    }

    @Test
    void shouldExposeWriteFailureSeparatelyFromTheOperationOutcome() {
        Entry entry = new Entry(AuditRecord.Outcome.SUCCESS, null);
        IllegalStateException failure = new IllegalStateException("audit write failed");
        AuditRecorder<Entry> recorder = record -> {
            throw failure;
        };

        assertSame(failure, assertThrows(IllegalStateException.class, () -> recorder.record(entry)));
        assertEquals(AuditRecord.Outcome.SUCCESS, entry.outcome());
    }

    private record Entry(Outcome getOutcome, String getCorrelationId) implements AuditRecord {
        @Override
        public AuditPolicy getPolicy() {
            return AuditPolicy.REQUIRED;
        }

        @Override
        public String getPrincipal() {
            return "operator";
        }

        @Override
        public Instant getTimestamp() {
            return Instant.EPOCH;
        }

        @Override
        public String getResourceType() {
            return "order";
        }

        @Override
        public String getAction() {
            return "publish";
        }

        @Override
        public String getInput() {
            return "{}";
        }

        @Override
        public String getOutput() {
            return "{}";
        }
    }
}
