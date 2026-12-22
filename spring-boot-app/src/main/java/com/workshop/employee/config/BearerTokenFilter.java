package com.workshop.employee.config;

import java.io.IOException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.workshop.employee.exception.ApiException;
import com.workshop.employee.service.TokenService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;
import org.springframework.web.util.ServletRequestPathUtils;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

@Component
public class BearerTokenFilter extends OncePerRequestFilter {

    private static final PathPattern API_PATH = PathPatternParser.defaultInstance.parse("/api/**");
    private static final Pattern BEARER_HEADER = Pattern.compile("Bearer +([A-Za-z0-9._~+/-]+=*)",
            Pattern.CASE_INSENSITIVE);

    private final TokenService tokens;
    private final HandlerExceptionResolver exceptionResolver;

    public BearerTokenFilter(TokenService tokens,
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver exceptionResolver) {
        this.tokens = tokens;
        this.exceptionResolver = exceptionResolver;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !API_PATH.matches(ServletRequestPathUtils.parseAndCache(request).pathWithinApplication());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {
        try {
            String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
            Matcher matcher = BEARER_HEADER.matcher(authorization == null ? "" : authorization);
            if (!matcher.matches()) {
                throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_TOKEN", "Missing or malformed bearer token");
            }
            tokens.validateToken(matcher.group(1));
        } catch (ApiException | DataAccessException exception) {
            if (exception instanceof ApiException) {
                response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
            }
            if (exceptionResolver.resolveException(request, response, null, exception) == null) {
                throw exception;
            }
            return;
        }
        chain.doFilter(request, response);
    }
}
