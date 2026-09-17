package D.A.P.ERP.logging;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Runs before Spring Security for every request:
 * <ul>
 *   <li>puts a request id and the logged-in user into the MDC, so every log line of the request shows them
 *   (see logging.pattern.level in application.properties)</li>
 *   <li>returns the request id in the X-Request-Id response header</li>
 *   <li>writes one summary line per request: method, path, status and time taken</li>
 * </ul>
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestLoggingFilter extends OncePerRequestFilter {

    public static final String MDC_REQUEST_ID = "requestId";
    public static final String MDC_USER = "user";
    public static final String REQUEST_ID_HEADER = "X-Request-Id";

    private static final String ANONYMOUS = "anonymous";
    private static final Pattern SAFE_REQUEST_ID = Pattern.compile("^[A-Za-z0-9-]{1,64}$");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        String requestId = resolveRequestId(request.getHeader(REQUEST_ID_HEADER));
        MDC.put(MDC_REQUEST_ID, requestId);
        MDC.put(MDC_USER, ANONYMOUS);
        response.setHeader(REQUEST_ID_HEADER, requestId);

        long start = System.nanoTime();
        try {
            chain.doFilter(request, response);
        } finally {
            logSummary(request, response.getStatus(), (System.nanoTime() - start) / 1_000_000);
            MDC.remove(MDC_REQUEST_ID);
            MDC.remove(MDC_USER);
        }
    }

    /**
     * Called once the user is known (JWT filter or login), so later log lines of this request show who made it.
     */
    public static void setUser(String loginId) {
        MDC.put(MDC_USER, loginId);
    }

    // reuse the caller's id (e.g. from a frontend or gateway) only if it is safe to write into logs
    private String resolveRequestId(String headerValue) {
        if (headerValue != null && SAFE_REQUEST_ID.matcher(headerValue).matches()) {
            return headerValue;
        }
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private void logSummary(HttpServletRequest request, int status, long durationMs) {
        String path = request.getQueryString() == null
                ? request.getRequestURI()
                : request.getRequestURI() + "?" + request.getQueryString();

        if (status >= 400) {
            log.warn("{} {} -> {} ({} ms)", request.getMethod(), path, status, durationMs);
        } else {
            log.info("{} {} -> {} ({} ms)", request.getMethod(), path, status, durationMs);
        }
    }
}
