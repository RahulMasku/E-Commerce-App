package com.ecommerce.gateway.web;

import com.ecommerce.gateway.common.web.CorrelationIdFilter;
import com.ecommerce.gateway.security.JwtValidationFilter.VerifiedUserDetails;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.*;

@Component
public class VerifiedUserHeaderFilter extends OncePerRequestFilter {

    private static final Set<String> STRIPPED_HEADERS = Set.of(
            "x-user-id",
            "x-user-email",
            "x-user-roles",
            "x-internal-service-token"
    );

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        Map<String, String> injectedHeaders = new LinkedHashMap<>();
        String cid = MDC.get(CorrelationIdFilter.CORRELATION_ID_MDC_KEY);
        if (cid != null) {
            injectedHeaders.put(CorrelationIdFilter.CORRELATION_ID_HEADER.toLowerCase(), cid);
        }

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getDetails() instanceof VerifiedUserDetails details) {
            if (details.userId() != null) {
                injectedHeaders.put("x-user-id", details.userId());
            }
            if (details.email() != null) {
                injectedHeaders.put("x-user-email", details.email());
            }
            if (details.roles() != null && !details.roles().isEmpty()) {
                injectedHeaders.put("x-user-roles", String.join(",", details.roles()));
            }
        }

        HttpServletRequest wrapped = new HttpServletRequestWrapper(request) {
            @Override
            public String getHeader(String name) {
                String lower = name.toLowerCase();
                if (injectedHeaders.containsKey(lower)) {
                    return injectedHeaders.get(lower);
                }
                if (STRIPPED_HEADERS.contains(lower)) {
                    return null;
                }
                return super.getHeader(name);
            }

            @Override
            public Enumeration<String> getHeaders(String name) {
                String lower = name.toLowerCase();
                if (injectedHeaders.containsKey(lower)) {
                    return Collections.enumeration(List.of(injectedHeaders.get(lower)));
                }
                if (STRIPPED_HEADERS.contains(lower)) {
                    return Collections.emptyEnumeration();
                }
                return super.getHeaders(name);
            }

            @Override
            public Enumeration<String> getHeaderNames() {
                Set<String> names = new LinkedHashSet<>();
                Enumeration<String> original = super.getHeaderNames();
                while (original.hasMoreElements()) {
                    String n = original.nextElement();
                    if (!STRIPPED_HEADERS.contains(n.toLowerCase())) {
                        names.add(n);
                    }
                }
                names.addAll(injectedHeaders.keySet());
                return Collections.enumeration(names);
            }
        };

        filterChain.doFilter(wrapped, response);
    }
}
