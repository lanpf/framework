package com.cloud.framework.core.http;

import com.cloud.framework.kernel.error.FrameworkException;
import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

class RequestHeaderTest {
    @Test
    void shouldKeepPublishedHeaderNamesAndCategories() {
        assertThat(RequestHeader.values())
                .extracting(header -> header, RequestHeader::headerName, RequestHeader::headerType)
                .containsExactlyInAnyOrder(
                        tuple(RequestHeader.APP_ID, "X-App-Id", HeaderType.CONTEXT),
                        tuple(RequestHeader.APP_PLATFORM, "X-App-Platform", HeaderType.CONTEXT),
                        tuple(RequestHeader.APP_VERSION, "X-App-Version", HeaderType.CONTEXT),
                        tuple(RequestHeader.CLIENT_ID, "X-Client-Id", HeaderType.CONTEXT),
                        tuple(RequestHeader.USER_ID, "X-User-Id", HeaderType.CONTEXT),
                        tuple(RequestHeader.SESSION_ID, "X-Session-Id", HeaderType.CONTEXT),
                        tuple(RequestHeader.SESSION_TYPE, "X-Session-Type", HeaderType.CONTEXT),
                        tuple(RequestHeader.SIGNATURE, "X-Signature", HeaderType.SIGNATURE),
                        tuple(RequestHeader.TIMESTAMP, "X-Timestamp", HeaderType.SIGNATURE),
                        tuple(RequestHeader.NONCE, "X-Nonce", HeaderType.SIGNATURE),
                        tuple(RequestHeader.CREDENTIAL_ID, "X-Credential-Id", HeaderType.SIGNATURE)
                );
    }

    @Test void shouldResolveAllWireNamesWithoutCaseSensitivity() {
        for (RequestHeader header : RequestHeader.values()) {
            assertThat(RequestHeader.fromName(header.headerName())).contains(header);
            assertThat(RequestHeader.fromName(header.headerName().toUpperCase(Locale.ROOT))).contains(header);
            assertThat(RequestHeader.fromName(header.headerName().toLowerCase(Locale.ROOT))).contains(header);
            assertThat(header.getHeaderName()).isEqualTo(header.headerName());
            assertThat(header.getHeaderType()).isEqualTo(header.headerType());
        }
    }

    @Test void shouldDeriveImmutableCategories() {
        assertThat(RequestHeader.fromType(HeaderType.SIGNATURE)).containsExactlyInAnyOrder(
                RequestHeader.SIGNATURE, RequestHeader.TIMESTAMP, RequestHeader.NONCE, RequestHeader.CREDENTIAL_ID);
        assertThatThrownBy(() -> RequestHeader.fromType(HeaderType.CONTEXT).clear())
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test void shouldNormalizeIndependentlyOfDefaultLocale() {
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            assertThat(RequestHeader.fromName("X-CLIENT-ID")).contains(RequestHeader.CLIENT_ID);
        } finally {
            Locale.setDefault(previous);
        }
    }

    @Test
    void shouldClassifyInvalidStaticNamesAsConfigurationFailures() {
        for (String name : new String[]{null, "", "Bad:Name", "A".repeat(129)}) {
            assertThatThrownBy(() -> RequestHeader.registeredName(name))
                    .isInstanceOf(FrameworkException.class)
                    .hasFieldOrPropertyWithValue("errorCode", "100004")
                    .hasMessage("Registered header name must be a valid HTTP token");
        }
    }

    @Test void shouldRejectInvalidHeaderNamesWithIllegalArgumentError() {
        for (String name : List.of("", " X-App-Id", "X-App-Id ", "X:App", "X-App\r\nId", "A".repeat(129))) {
            assertThatThrownBy(() -> RequestHeader.normalizeName(name))
                    .isInstanceOf(FrameworkException.class)
                    .hasMessage("headerName must be a valid HTTP token of 1 to 128 characters")
                    .hasFieldOrPropertyWithValue("errorCode", "100001");
            assertThatThrownBy(() -> RequestHeader.fromName(name))
                    .isInstanceOf(FrameworkException.class)
                    .hasFieldOrPropertyWithValue("errorCode", "100001");
        }
    }

    @Test void shouldKeepNullAndUnknownHeaderNamesAbsent() {
        assertThat(RequestHeader.normalizeName(null)).isNull();
        assertThat(RequestHeader.fromName(null)).isEmpty();
        assertThat(RequestHeader.fromName("X-Unknown")).isEmpty();
    }
}
