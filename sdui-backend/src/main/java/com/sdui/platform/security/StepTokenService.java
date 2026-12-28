package com.sdui.platform.security;

import com.sdui.platform.config.SduiProperties;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;

/**
 * Signed token bound to (journeyId, taskId). The client must send it back on every mutation,
 * so it cannot skip steps, replay old steps or act on another journey.
 */
@Component
public class StepTokenService {

    private static final String ALG = "HmacSHA256";
    private static final Base64.Encoder B64 = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder D64 = Base64.getUrlDecoder();

    private final byte[] key;
    private final long ttlSeconds;

    public StepTokenService(SduiProperties props) {
        String secret = props.security().stepTokenSecret();
        if (secret == null || secret.length() < 32) {
            throw new IllegalStateException("sdui.security.step-token-secret must be at least 32 characters");
        }
        this.key = secret.getBytes(StandardCharsets.UTF_8);
        this.ttlSeconds = props.security().stepTokenTtl().toSeconds();
    }

    public String issue(String journeyId, String taskId) {
        long exp = Instant.now().getEpochSecond() + ttlSeconds;
        String payload = B64.encodeToString((journeyId + "|" + taskId + "|" + exp).getBytes(StandardCharsets.UTF_8));
        return payload + "." + B64.encodeToString(hmac(payload));
    }

    public boolean verify(String token, String journeyId, String taskId) {
        if (token == null) {
            return false;
        }
        int dot = token.indexOf('.');
        if (dot < 1) {
            return false;
        }
        String payloadPart = token.substring(0, dot);
        String decoded;
        byte[] signature;
        try {
            signature = D64.decode(token.substring(dot + 1));
            decoded = new String(D64.decode(payloadPart), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            return false;
        }
        if (!MessageDigest.isEqual(hmac(payloadPart), signature)) {
            return false;
        }
        String[] parts = decoded.split("\\|");
        if (parts.length != 3) {
            return false;
        }
        try {
            return parts[0].equals(journeyId)
                    && parts[1].equals(taskId)
                    && Long.parseLong(parts[2]) >= Instant.now().getEpochSecond();
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private byte[] hmac(String value) {
        try {
            Mac mac = Mac.getInstance(ALG);
            mac.init(new SecretKeySpec(key, ALG));
            return mac.doFinal(value.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Cannot compute step token signature", e);
        }
    }
}
