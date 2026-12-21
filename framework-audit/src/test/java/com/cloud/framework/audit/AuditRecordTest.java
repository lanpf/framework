package com.cloud.framework.audit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AuditRecordTest {

    @Test
    void shouldDelegateCompactAccessorsToExistingGetters() {
        AuditRecord record = new Entry(AuditRecord.Outcome.SUCCESS, null);

        assertEquals(record.getPrincipal(), record.principal());
        assertEquals(record.getTimestamp(), record.timestamp());
        assertEquals(record.getResourceType(), record.resourceType());
        assertEquals(record.getAction(), record.action());
        assertEquals(record.getOutcome(), record.outcome());
        assertSame(record.getPayload(), record.payload());
    }

    @Test
    void shouldExposeBothTerminalOutcomesAndStablePayloadKeysToTypedRecorders() {
        List<Entry> records = new ArrayList<>();
        AuditRecorder<Entry> recorder = records::add;
        recorder.record(new Entry(AuditRecord.Outcome.SUCCESS, null));
        recorder.record(new Entry(AuditRecord.Outcome.FAILURE, "op-1"));

        assertEquals(List.of("SUCCESS", "FAILURE"), records.stream().map(r -> r.outcome().name()).toList());
        assertEquals(Map.of("input", Map.of(), "output", Map.of()), records.get(0).payload());
        assertEquals(Map.of("input", Map.of(), "output", Map.of(), "correlationId", "op-1"),
                records.get(1).payload());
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

    private static final class Entry implements AuditRecord {
        private final Outcome outcome;
        private final Map<String, Object> payload;

        private Entry(Outcome outcome, String correlationId) {
            this.outcome = outcome;
            this.payload = correlationId == null
                    ? Map.of(INPUT, Map.of(), OUTPUT, Map.of())
                    : Map.of(INPUT, Map.of(), OUTPUT, Map.of(), CORRELATION_ID, correlationId);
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
        public Outcome getOutcome() {
            return outcome;
        }

        @Override
        public Map<String, Object> getPayload() {
            return payload;
        }
    }
}
