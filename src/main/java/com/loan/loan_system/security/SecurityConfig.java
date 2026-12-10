package com.loan.loan_system.security;

import tools.jackson.databind.ObjectMapper;
import com.loan.loan_system.dto.response.ApiResponse;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
public class SecurityConfig {

  @Autowired
  private JwtAuthenticationFilter jwtAuthenticationFilter;

  @Autowired
  private ObjectMapper objectMapper;

  @Bean
  public PasswordEncoder passwordEncoder() {
    return new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder();
  }

  @Value("${app.cors.allowed-origins:http://localhost:5173,http://localhost:3000}")
  private String allowedOrigins;

  @Value("${springdoc.api-docs.enabled:true}")
  private boolean springdocEnabled;

  @Bean
  public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
    http
        .csrf(csrf -> csrf.disable())
        .cors(cors -> cors.configurationSource(corsConfigurationSource()))
        .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(auth -> {
          auth.requestMatchers(HttpMethod.OPTIONS, "/**").permitAll();
          auth.requestMatchers("/api/auth/**", "/api/v1/auth/**", "/auth/**").permitAll();
          auth.requestMatchers("/error").permitAll();
          if (springdocEnabled) {
            auth.requestMatchers(
                "/v3/api-docs",
                "/v3/api-docs/**",
                "/swagger-ui.html",
                "/swagger-ui/**",
                "/webjars/swagger-ui/**").permitAll();
          }
          // Decisions are finance/admin only; submitting a proposal is any authenticated user.
          auth.requestMatchers(HttpMethod.PATCH, "/api/approvals/*/approve", "/api/approvals/*/reject")
              .hasAnyAuthority("admin", "finance");
          // Admin/finance direct loan status override (bypasses approval flow).
          auth.requestMatchers(HttpMethod.PATCH, "/api/loans/*/status").hasAnyAuthority("admin", "finance");
          // Allow finance to create disbursement directly from dashboard flow.
          auth.requestMatchers(HttpMethod.POST, "/api/disbursements").hasAnyAuthority("admin", "finance", "staff");
          // Finance is read-only on business data except allowed dashboard actions.
          // These rules come after specific allow-rules so finance keeps allowed actions.
          auth.requestMatchers(HttpMethod.POST, "/api/**")
              .hasAnyAuthority("admin", "staff", "user");
          auth.requestMatchers(HttpMethod.PUT, "/api/**")
              .hasAnyAuthority("admin", "staff", "user");
          auth.requestMatchers(HttpMethod.PATCH, "/api/**")
              .hasAnyAuthority("admin", "staff", "user");
          auth.requestMatchers(HttpMethod.DELETE, "/api/**")
              .hasAnyAuthority("admin", "staff", "user");
          auth.requestMatchers("/api/approvals/**", "/api/audit-logs/**").authenticated();
          // Loan status endpoints now only stage a request; the decision happens above.
          auth.requestMatchers(
              HttpMethod.PATCH,
              "/api/loans/*/approve",
              "/api/loans/*/reject",
              "/api/loans/*/disburse").authenticated();
          auth.anyRequest().authenticated();
        })
        .exceptionHandling(exceptions -> exceptions
            .authenticationEntryPoint((request, response, authException) ->
                writeError(response, HttpStatus.UNAUTHORIZED, "Belum login atau token tidak valid"))
            .accessDeniedHandler((request, response, accessDeniedException) ->
                writeError(response, HttpStatus.FORBIDDEN,
                    "Akses ditolak: Anda tidak memiliki izin untuk resource ini")))
        .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
    return http.build();
  }

  private void writeError(HttpServletResponse response, HttpStatus status, String message) throws IOException {
    response.setStatus(status.value());
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    response.setCharacterEncoding("UTF-8");
    objectMapper.writeValue(response.getWriter(), ApiResponse.failure(message));
  }

  @Bean
  public CorsConfigurationSource corsConfigurationSource() {
    CorsConfiguration configuration = new CorsConfiguration();
    List<String> origins = java.util.Arrays.stream(allowedOrigins.split(","))
        .map(String::trim)
        .filter(s -> !s.isEmpty())
        .toList();
    configuration.setAllowedOrigins(origins);
    configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH"));
    configuration.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-Requested-With", "Accept"));
    configuration.setExposedHeaders(List.of("Authorization"));
    configuration.setAllowCredentials(true);

    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/**", configuration);
    return source;
  }

}
