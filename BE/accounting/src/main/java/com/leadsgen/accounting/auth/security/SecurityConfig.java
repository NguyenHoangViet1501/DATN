package com.leadsgen.accounting.auth.security;

import com.leadsgen.accounting.auth.domain.RoleCode;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Ma trận phân quyền toàn hệ thống.
 *
 * <p>Mô hình hiện tại chỉ có hai mức: <b>USER</b> là nhân viên nghiệp vụ (kế toán) — dùng được mọi
 * chức năng đối soát; <b>ADMIN</b> thêm quyền quản lý tài khoản người dùng.
 *
 * <p>Vì sao khai báo theo URL ở đây thay vì rải {@code @PreAuthorize} khắp 19 controller: endpoint
 * mới thêm sau này tự động nằm dưới luật chung, thay vì hở cho tới khi có người nhớ gắn annotation.
 *
 * <p>{@code PasswordEncoder} vẫn do {@code config/CryptoConfig} cung cấp — không khai báo lại ở
 * đây để tránh hai bean cùng loại.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@EnableConfigurationProperties(JwtProperties.class)
@RequiredArgsConstructor
public class SecurityConfig {

  /**
   * Đường public — chưa đăng nhập vẫn gọi được.
   *
   * <p>{@code /refresh} và {@code /logout} public vì cả hai đều được gọi ĐÚNG LÚC access token đã
   * hết hạn; danh tính chứng minh bằng chính refresh token trong body. Bắt buộc access token còn
   * sống mới cho đăng xuất thì người dùng mở lại tab sau vài giờ sẽ không đăng xuất nổi, và refresh
   * token của họ nằm lại Redis tới 7 ngày — đúng thứ mà chức năng đăng xuất sinh ra để tránh.
   */
  private static final String[] PUBLIC_ENDPOINTS = {
    "/api/v1/auth/login",
    "/api/v1/auth/refresh",
    "/api/v1/auth/logout",
    "/actuator/health",
    "/actuator/health/**"
  };

  private final JwtAuthenticationFilter jwtAuthenticationFilter;
  private final SecurityErrorWriter securityErrorWriter;

  @Bean
  public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
    http
        // API stateless dùng Bearer token, không có cookie phiên → CSRF không áp dụng được và
        // bật lên chỉ làm mọi POST bị chặn. (§2.15 CSRF chỉ liên quan khi auth bằng cookie.)
        .csrf(csrf -> csrf.disable())
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        // CORS không cấu hình: FE gọi same-origin qua rewrite của Next (xem next.config.ts),
        // trình duyệt không hề gửi cross-origin request tới BE.
        .exceptionHandling(
            e ->
                e.authenticationEntryPoint(securityErrorWriter)
                    .accessDeniedHandler(securityErrorWriter))
        .authorizeHttpRequests(
            auth ->
                auth.requestMatchers(PUBLIC_ENDPOINTS)
                    .permitAll()
                    // Quản lý tài khoản (tạo/xoá/đặt lại mật khẩu/xem danh sách) là việc của
                    // quản trị viên. Kể cả GET: danh sách người dùng không phải thứ để nhân viên
                    // nghiệp vụ xem.
                    .requestMatchers("/api/v1/users/**")
                    .hasRole(RoleCode.ADMIN.name())
                    // Mọi API còn lại: chỉ cần ĐĂNG NHẬP, chưa phân quyền theo vai trò.
                    // Quyết định của chủ dự án (2026-09-10): tạm chưa siết phân quyền cho các API
                    // nghiệp vụ. Khi cần siết (ví dụ "chỉ ADMIN được xoá"), thêm dòng
                    // .requestMatchers(HttpMethod.DELETE, "/api/**").hasRole(ADMIN) NGAY TRƯỚC
                    // dòng /api/** bên dưới — thứ tự khai báo quyết định luật nào thắng.
                    .anyRequest()
                    .authenticated())
        .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

    return http.build();
  }
}
