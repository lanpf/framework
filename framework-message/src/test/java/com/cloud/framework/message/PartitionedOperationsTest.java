package com.cloud.framework.message;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PartitionedOperationsTest {
    private record Source(String key, int body) {}

    @Test
    void shouldDelegateConvenienceOverloadsWithTheOriginalSourceAsBody() {
        Capture port = new Capture();
        Source source = new Source("a", 42);
        port.convertAndSend("orders", source, Source::key);
        assertThat(port.body).isSameAs(source);
        assertThat(port.headers).isNull();
        port.convertAndSend("orders", source, s -> Map.of("id", s.key()), Source::key);
        assertThat(port.headers).containsEntry("id", "a");
        port.convertAndSendBatch("orders", List.of(source), Source::key);
        assertThat(port.body).isSameAs(source);
        assertThat(port.headers).isNull();
        port.convertAndSendBatch("orders", List.of(source), s -> Map.of("id", s.key()), Source::key);
        assertThat(port.headers).containsEntry("id", "a");
        assertThat(port.key).isEqualTo("a");
    }

    @Test
    void shouldAcceptIndependentBodyAndContravariantExtractors() {
        Capture port = new Capture();
        Function<Object, ?> body = Object::toString;
        Source source = new Source("a", 42);
        port.convertAndSend("orders", source, body, s -> null, Source::key);
        assertThat(port.body).isEqualTo(source.toString());
        port.convertAndSendBatch("orders", List.of(source), Source::body, s -> null, Source::key);
        assertThat(port.body).isEqualTo(42);
        assertThat(port.key).isEqualTo("a");
    }

    private static class Capture implements PartitionedOperations {
        private Object body;
        private Object key;
        private Map<String, Object> headers;

        @Override
        public <T> void convertAndSend(String destination, T source, Function<? super T, ?> payloadSupplier,
                Function<? super T, Map<String, Object>> headersSupplier, Function<? super T, ?> partitionArgSupplier) {
            body = payloadSupplier.apply(source);
            headers = headersSupplier.apply(source);
            key = partitionArgSupplier.apply(source);
        }

        @Override
        public <T> void convertAndSendBatch(String destination, List<T> sources, Function<? super T, ?> payloadSupplier,
                Function<? super T, Map<String, Object>> headersSupplier, Function<? super T, ?> partitionArgSupplier) {
            sources.forEach(s -> convertAndSend(destination, s, payloadSupplier, headersSupplier, partitionArgSupplier));
        }
    }
}
