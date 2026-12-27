package com.tomato.payment;

import com.tomato.common.ApiException;
import com.tomato.config.AppProperties;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Checks the header {@code X-Signature: t=<unix seconds>,v1=<hex HMAC-SHA256 of "<t>.<raw body>">}. */
@Component
public class WebhookSignature {

    private static final Pattern HEADER = Pattern.compile("t=(\\d{1,12}),\\s*v1=([0-9a-fA-F]{64})");

    /** Older events are refused, so a captured request cannot be replayed later. */
    private static final Duration MAX_AGE = Duration.ofMinutes(5);

    private final String secret;

    public WebhookSignature(AppProperties properties) {
        this.secret = properties.payment().webhookSecret();
    }

    public void verify(String header, byte[] rawBody) {
        Matcher parts = HEADER.matcher(header == null ? "" : header.trim());
        if (!parts.matches()) {
            throw rejected("INVALID_SIGNATURE", "The X-Signature header is missing or malformed");
        }
        String timestamp = parts.group(1);
        byte[] received = HexFormat.of().parseHex(parts.group(2));

        // isEqual takes the same time wherever the first difference is, so it leaks nothing.
        if (!MessageDigest.isEqual(sign(timestamp, rawBody), received)) {
            throw rejected("INVALID_SIGNATURE", "The signature does not match the request body");
        }
        Duration age = Duration.between(Instant.ofEpochSecond(Long.parseLong(timestamp)), Instant.now()).abs();
        if (age.compareTo(MAX_AGE) > 0) {
            throw rejected("SIGNATURE_EXPIRED", "The signature timestamp is too old or in the future");
        }
    }

    byte[] sign(String timestamp, byte[] rawBody) {
        try {
            Mac hmac = Mac.getInstance("HmacSHA256");
            hmac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            hmac.update((timestamp + ".").getBytes(StandardCharsets.UTF_8));
            return hmac.doFinal(rawBody);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 is always available in Java", e);
        }
    }

    private ApiException rejected(String code, String message) {
        return new ApiException(HttpStatus.UNAUTHORIZED, code, message);
    }
}
