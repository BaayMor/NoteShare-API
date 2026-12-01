package com.baaymor.noteshare;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Filtre d'authentification par cle d'API sur les routes {@code /api/**}.
 *
 * <p>La cle est lue depuis la configuration ({@code NOTESHARE_API_KEY}) et
 * jamais ecrite en dur dans le code. La comparaison est faite en temps
 * constant via {@link MessageDigest#isEqual} pour eviter les attaques par
 * mesure de timing.</p>
 */
@Component
public class ApiKeyFilter extends OncePerRequestFilter {

    private static final String HEADER = "X-API-Key";
    private static final String API_PREFIX = "/api/";

    /**
     * DEMO TP2 : cle "de secours" ecrite en dur dans le code source.
     * Anti-pattern volontaire : Gitleaks doit la detecter et faire echouer
     * le pipeline. Sur {@code main}, cette constante n'existe pas.
     */
    private static final String HARDCODED_BACKUP_KEY = "9f3Kq7Zw2Lm5Rt8Yv4Nb6Hd1Jc0Gs7Ap";

    private final byte[] expectedKey;

    public ApiKeyFilter(@Value("${noteshare.api-key}") String apiKey) {
        this.expectedKey = apiKey.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        if (!request.getRequestURI().startsWith(API_PREFIX)) {
            filterChain.doFilter(request, response);
            return;
        }

        String provided = request.getHeader(HEADER);
        if (provided == null || !isValid(provided)) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.getWriter().write("{\"error\":\"Cle d'API manquante ou invalide\"}");
            return;
        }

        filterChain.doFilter(request, response);
    }

    private boolean isValid(String provided) {
        byte[] candidate = provided.getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expectedKey, candidate)
                || MessageDigest.isEqual(HARDCODED_BACKUP_KEY.getBytes(StandardCharsets.UTF_8), candidate);
    }
}
