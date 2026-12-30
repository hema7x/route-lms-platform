package com.route.lms.common.security;

import com.route.lms.user.entity.Role;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Slf4j
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String PREFIX = "Bearer ";

    private final JwtDecoder jwtDecoder;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith(PREFIX)) {
            try {
                authenticate(jwtDecoder.decode(header.substring(PREFIX.length())));
            } catch (JwtException e) {
                log.debug("Rejected access token: {}", e.getMessage());
            }
        }
        chain.doFilter(request, response);
    }

    private void authenticate(Jwt jwt) {
        Role role = Role.valueOf(jwt.getClaimAsString("role"));
        AuthenticatedUser user = new AuthenticatedUser(Long.valueOf(jwt.getSubject()), role);
        List<SimpleGrantedAuthority> authorities = Boolean.TRUE.equals(jwt.getClaimAsBoolean("pending"))
                ? List.of() : List.of(new SimpleGrantedAuthority("ROLE_" + role));
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new UsernamePasswordAuthenticationToken(user, null, authorities));
        SecurityContextHolder.setContext(context);
    }
}
