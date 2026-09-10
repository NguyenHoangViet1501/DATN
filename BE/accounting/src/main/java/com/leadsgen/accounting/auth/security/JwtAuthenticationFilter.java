package com.leadsgen.accounting.auth.security;

import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Đọc {@code Authorization: Bearer <access token>} và nạp danh tính vào SecurityContext.
 *
 * <p>Không có header, hoặc token hỏng/hết hạn → filter đi tiếp với SecurityContext rỗng, để
 * {@code SecurityConfig} quyết định (endpoint public thì vẫn qua, endpoint cần quyền thì
 * {@link RestAuthenticationEntryPoint} trả 401). Filter KHÔNG tự trả lỗi, tránh chặn nhầm các
 * đường public.
 */
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

  private static final String BEARER = "Bearer ";

  private final JwtService jwtService;

  @Override
  protected void doFilterInternal(
      @NonNull HttpServletRequest request,
      @NonNull HttpServletResponse response,
      @NonNull FilterChain chain)
      throws ServletException, IOException {

    String token = bearerToken(request);
    if (token != null && SecurityContextHolder.getContext().getAuthentication() == null) {
      Claims claims = jwtService.parse(token, TokenType.ACCESS);
      if (claims != null) {
        authenticate(request, claims);
      }
    }
    chain.doFilter(request, response);
  }

  private static void authenticate(HttpServletRequest request, Claims claims) {
    List<String> roles = claims.get(JwtService.CLAIM_ROLES, List.class);
    AuthenticatedUser principal =
        new AuthenticatedUser(
            UUID.fromString(claims.getSubject()),
            claims.get(JwtService.CLAIM_EMAIL, String.class),
            roles == null ? List.of() : roles.stream().map(String::valueOf).toList());

    var authentication =
        new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
    authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
    SecurityContextHolder.getContext().setAuthentication(authentication);
  }

  private static String bearerToken(HttpServletRequest request) {
    String header = request.getHeader(HttpHeaders.AUTHORIZATION);
    if (header == null || !header.startsWith(BEARER)) {
      return null;
    }
    String token = header.substring(BEARER.length()).trim();
    return token.isEmpty() ? null : token;
  }
}
