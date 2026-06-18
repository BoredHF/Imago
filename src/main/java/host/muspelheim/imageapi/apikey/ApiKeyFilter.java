package host.muspelheim.imageapi.apikey;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Map;
import java.util.Optional;

/**
 * Checks the X-API-Key header and meters monthly usage per key.
 */
@Component
@Order(1)
public class ApiKeyFilter extends OncePerRequestFilter {

    private static final String API_KEY_HEADER = "X-API-Key";

    private final ApiKeyService apiKeyService;
    private final ObjectMapper mapper = new ObjectMapper();

    public ApiKeyFilter(ApiKeyService apiKeyService) {
        this.apiKeyService = apiKeyService;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return request.getRequestURI().startsWith("/actuator");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        Optional<ApiKeyRecord> found = apiKeyService.find(request.getHeader(API_KEY_HEADER));
        if (found.isEmpty()) {
            write(response, HttpStatus.UNAUTHORIZED,
                    "Missing or invalid API key. Send it in the X-API-Key header.");
            return;
        }

        ApiKeyRecord rec = found.get();
        if (!rec.tryConsume()) {
            response.setHeader("X-RateLimit-Limit", String.valueOf(rec.monthlyLimit()));
            write(response, HttpStatus.TOO_MANY_REQUESTS, "Monthly quota exceeded for this key.");
            return;
        }

        if (rec.monthlyLimit() > 0) {
            response.setHeader("X-RateLimit-Limit", String.valueOf(rec.monthlyLimit()));
            response.setHeader("X-RateLimit-Remaining",
                    String.valueOf(Math.max(0, rec.monthlyLimit() - rec.used())));
        }

        chain.doFilter(request, response);
    }

    private void write(HttpServletResponse response, HttpStatus status, String message) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        mapper.writeValue(response.getWriter(), Map.of(
                "error", status.getReasonPhrase(),
                "status", status.value(),
                "message", message
        ));
    }
}
