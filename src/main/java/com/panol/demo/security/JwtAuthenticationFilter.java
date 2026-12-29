package com.panol.demo.security;

import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Date;
import java.util.List;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;

    public JwtAuthenticationFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")
                && SecurityContextHolder.getContext().getAuthentication() == null) {

            String token = authHeader.substring(7).trim();
            try {
                Claims claims = jwtService.extractAllClaims(token);
                Date expiration = claims.getExpiration();
                String username = claims.getSubject();
                String roleName = claims.get("role", String.class);

                if (expiration != null && expiration.after(new Date())
                        && username != null && !username.isBlank()
                        && roleName != null && !roleName.isBlank()) {

                    Role role = Role.valueOf(roleName);
                    var authorities = List.of(new SimpleGrantedAuthority(role.asAuthority()));
                    var authentication = new UsernamePasswordAuthenticationToken(username, null, authorities);
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            } catch (Exception ignored) {
                // Token inválido o expirado: no se autentica y SecurityConfig responderá 401 si la ruta es privada
            }
        }

        filterChain.doFilter(request, response);
    }
}