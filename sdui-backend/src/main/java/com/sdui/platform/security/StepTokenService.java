package com.sdui.platform.security;

import com.sdui.platform.config.SduiProperties;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Signed token bound to (journeyId, taskId). The client must send it back on every mutation,
 * so it cannot skip steps, replay old steps or act on another journey.
 * Format: kid.payload.signature. The kid says which key of the ring signed it (S8), so keys can be rotated.
 * A token without a known kid (including the old two-part format) is invalid: the client gets 409 and reloads the step.
 */
@Component
public class StepTokenService {

    private static final String ALG = "HmacSHA256";
    private static final Base64.Encoder B64 = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder D64 = Base64.getUrlDecoder();

    private final StepKeyRing ring;
    private final long ttlSeconds;

    @Autowired
    public StepTokenService(StepKeyRing ring, SduiProperties props) {
        this.ring = ring;
        this.ttlSeconds = props.security().stepTokenTtl().toSeconds();
    }

    /** One key taken from the properties (tests). */
    public StepTokenService(SduiProperties props) {
        this(StepKeyRing.fixed(props.security().stepTokenSecret()), props);
    }

    public String issue(String journeyId, String taskId) {
        StepKeyRing.Snapshot s = ring.snapshot();
        long exp = Instant.now().getEpochSecond() + ttlSeconds;
        String payload = B64.encodeToString((journeyId + "|" + taskId + "|" + exp).getBytes(StandardCharsets.UTF_8));
        String signed = s.activeKid() + "." + payload;
        return signed + "." + B64.encodeToString(hmac(s.keys().get(s.activeKid()), signed));
    }

    public boolean verify(String token, String journeyId, String taskId) {
        if (token == null) {
            return false;
        }
        String[] p = token.split("\\.", -1);
        if (p.length != 3) {
            return false;
        }
        byte[] key = ring.snapshot().keys().get(p[0]);
        if (key == null) {
            return false;
        }
        String decoded;
        byte[] signature;
        try {
            signature = D64.decode(p[2]);
            decoded = new String(D64.decode(p[1]), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            return false;
        }
        if (!MessageDigest.isEqual(hmac(key, p[0] + "." + p[1]), signature)) {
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

    private static byte[] hmac(byte[] key, String value) {
        try {
            Mac mac = Mac.getInstance(ALG);
            mac.init(new SecretKeySpec(key, ALG));
            return mac.doFinal(value.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Cannot compute step token signature", e);
        }
    }
}
