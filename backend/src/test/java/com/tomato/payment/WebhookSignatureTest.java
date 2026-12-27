package com.tomato.payment;

import com.tomato.common.ApiException;
import com.tomato.config.AppProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HexFormat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WebhookSignatureTest {

    private static final byte[] BODY = "{\"id\": \"evt_1\"}".getBytes(StandardCharsets.UTF_8);

    private final WebhookSignature signature = new WebhookSignature(new AppProperties(null, null,
            new AppProperties.Payment("whsec_test"), null, null, null, null));

    /** The expected value was worked out with: printf '1700000000.{"id": "evt_1"}' | openssl dgst -sha256 -hmac whsec_test */
    @Test
    void matchesAnIndependentImplementation() {
        assertThat(HexFormat.of().formatHex(signature.sign("1700000000", BODY))).isEqualTo("a0c091828640f0b68061abc7c03981ad1100ff7160c5dba6b656239494a2b537");
    }

    @Test
    void acceptsARecentSignatureInEitherCase() {
        assertThatCode(() -> signature.verify(header(0), BODY)).doesNotThrowAnyException();
        assertThatCode(() -> signature.verify(header(-290), BODY)).doesNotThrowAnyException();
        String[] parts = header(0).split("v1=");
        assertThatCode(() -> signature.verify(parts[0] + "v1=" + parts[1].toUpperCase(), BODY))
                .doesNotThrowAnyException();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"nonsense", "t=1700000000", "v1=abcd", "t=now,v1=abcd", "t=1700000000,v1=abcd"})
    void rejectsAMissingOrMalformedHeader(String header) {
        assertRejected("INVALID_SIGNATURE", header, BODY);
    }

    @Test
    void rejectsABodyChangedByEvenOneByte() {
        byte[] changed = BODY.clone();
        changed[changed.length - 3]++;
        assertRejected("INVALID_SIGNATURE", header(0), changed);
    }

    @Test
    void rejectsATimestampThatWasEditedToLookRecent() {
        String old = header(-3600);
        String edited = "t=" + Instant.now().getEpochSecond() + old.substring(old.indexOf(','));
        assertRejected("INVALID_SIGNATURE", edited, BODY);
    }

    @ParameterizedTest
    @ValueSource(longs = {-310, 310})
    void rejectsSignaturesFromTooLongAgoOrTheFuture(long secondsFromNow) {
        assertRejected("SIGNATURE_EXPIRED", header(secondsFromNow), BODY);
    }

    private String header(long secondsFromNow) {
        String timestamp = String.valueOf(Instant.now().getEpochSecond() + secondsFromNow);
        return "t=" + timestamp + ",v1=" + HexFormat.of().formatHex(signature.sign(timestamp, BODY));
    }

    private void assertRejected(String code, String header, byte[] body) {
        assertThatThrownBy(() -> signature.verify(header, body)).isInstanceOfSatisfying(ApiException.class,
                e -> assertThat(e.getCode()).isEqualTo(code));
    }
}
