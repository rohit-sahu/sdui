package com.sdui.platform.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * S3 (in-app part): limits POSTs to the endpoints that cost money or storage, per client address.
 * Off by default (development and tests). On in application-deployed.yml. Set a value to 0 to leave one endpoint unlimited.
 *
 * The client address is request.getRemoteAddr(). Behind a proxy that is only correct when
 * server.forward-headers-strategy=native is set (deployed profile) AND the proxy has a private address.
 * Otherwise all users share the proxy's address and one bucket.
 *
 * Not covered: limits per authenticated user (needs S1), shared limits across instances, CORS headers on the 429
 * (this filter runs before Spring MVC's CORS handling, so a browser shows a generic network error).
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
public class RateLimitFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(RateLimitFilter.class);

    private static final Pattern START = Pattern.compile("^/api/v1/journeys/?$");
    private static final Pattern VALIDATE = Pattern.compile("^/api/v1/journeys/[^/]+/validate$");
    private static final Pattern UPLOAD = Pattern.compile("^/api/v1/journeys/[^/]+/documents$");
    private static final Pattern ACTION = Pattern.compile("^/api/v1/journeys/[^/]+/steps/[^/]+/actions/[^/]+$");

    private final boolean enabled;
    private final RateLimiter start;
    private final RateLimiter validate;
    private final RateLimiter upload;
    private final RateLimiter action;

    public RateLimitFilter(
            @Value("${sdui.rate-limit.enabled:false}") boolean enabled,
            @Value("${sdui.rate-limit.start-per-minute:20}") int startPerMinute,
            @Value("${sdui.rate-limit.validate-per-minute:60}") int validatePerMinute,
            @Value("${sdui.rate-limit.upload-per-minute:20}") int uploadPerMinute,
            @Value("${sdui.rate-limit.action-per-minute:10}") int actionPerMinute) {
        this.enabled = enabled;
        this.start = limiter(startPerMinute);
        this.validate = limiter(validatePerMinute);
        this.upload = limiter(uploadPerMinute);
        this.action = limiter(actionPerMinute);
    }

    private static RateLimiter limiter(int perMinute) {
        return perMinute > 0 ? new RateLimiter(perMinute, System::nanoTime) : null;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (enabled && "POST".equals(request.getMethod())) {
            String path = request.getRequestURI();
            RateLimiter limiter = limiterFor(path);
            if (limiter != null) {
                long waitSeconds = limiter.tryAcquire(request.getRemoteAddr());
                if (waitSeconds > 0) {
                    log.info("Rate limit exceeded on {}", kind(path));
                    reject(response, waitSeconds);
                    return;
                }
            }
        }
        chain.doFilter(request, response);
    }

    private RateLimiter limiterFor(String path) {
        if (START.matcher(path).matches()) {
            return start;
        }
        if (VALIDATE.matcher(path).matches()) {
            return validate;
        }
        if (UPLOAD.matcher(path).matches()) {
            return upload;
        }
        if (ACTION.matcher(path).matches()) {
            return action;
        }
        return null;
    }

    private static String kind(String path) {
        if (START.matcher(path).matches()) {
            return "start";
        }
        if (VALIDATE.matcher(path).matches()) {
            return "validate";
        }
        if (UPLOAD.matcher(path).matches()) {
            return "upload";
        }
        return "action";
    }

    private static void reject(HttpServletResponse response, long waitSeconds) throws IOException {
        response.setStatus(429);
        response.setHeader("Retry-After", String.valueOf(waitSeconds));
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setContentType("application/json");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"code\":\"RATE_LIMITED\",\"message\":\"Too many requests. Please try again shortly.\"}");
    }
}
