package com.moa.backend.global.config;

import com.moa.backend.domain.user.service.UserService;
import com.moa.backend.global.exception.ErrorCode;
import com.moa.backend.global.security.SecurityErrorWriter;
import com.moa.backend.global.security.jwt.JwtFilter;
import com.moa.backend.global.security.jwt.JwtProvider;
import com.moa.backend.global.security.oauth.WebexAuthorizationRequestRepository;
import com.moa.backend.global.security.oauth.WebexAuthorizationRequestResolver;
import com.moa.backend.global.security.oauth.WebexLoginSuccessHandler;
import jakarta.servlet.http.HttpSession;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.context.NullSecurityContextRepository;
import org.springframework.security.web.savedrequest.NullRequestCache;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.net.URI;
import java.util.List;
import java.util.regex.Pattern;

@Slf4j
@Configuration
class SecurityConfig {

    private static final Pattern WEBEX_ISSUER_CLAIM = Pattern.compile("(?:\\{|, )iss=(https://idbroker(?:-[a-z0-9-]+)?\\.webex\\.com/idb/?|null)(?=[,}])");

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, ClientRegistrationRepository registrations,
                                            WebexLoginSuccessHandler successHandler, JwtProvider jwtProvider,
                                            AuthProperties properties, SecurityErrorWriter errors, UserService users) {
        URI frontend = properties.getFrontendRedirectUri();
        String origin = frontend.getScheme() + "://" + frontend.getAuthority();
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(List.of(origin));
        cors.setAllowedMethods(List.of("GET", "POST", "PATCH", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        cors.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource corsSource = new UrlBasedCorsConfigurationSource();
        corsSource.registerCorsConfiguration("/**", cors);

        return http
                .cors(config -> config.configurationSource(corsSource))
                // API는 Bearer 토큰으로 인증하며 OAuth 콜백은 state로 요청을 검증한다.
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                // OAuth 트랜잭션만 세션을 사용하고 API 인증은 세션에 저장하지 않는다.
                .securityContext(config -> config.securityContextRepository(new NullSecurityContextRepository()))
                .requestCache(config -> config.requestCache(new NullRequestCache()))
                .authorizeHttpRequests(config -> config
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs",
                                "/v3/api-docs/**", "/v3/api-docs.yaml", "/error").permitAll()
                        .requestMatchers("/api/v1/auth/webex/start", "/api/v1/auth/webex/callback",
                                "/api/v1/auth/signup", "/api/v1/auth/login", "/oauth2/authorization/webex", "/login/oauth2/code/webex").permitAll()
                        // 봇 내부 연동은 사용자 JWT 가 아닌 내부 서비스 토큰을 컨트롤러에서 확인한다.
                        .requestMatchers("/internal/**").permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(config -> config
                        .authenticationEntryPoint((request, response, exception) ->
                                errors.write(response, ErrorCode.UNAUTHENTICATED))
                        .accessDeniedHandler((request, response, exception) ->
                                errors.write(response, ErrorCode.FORBIDDEN)))
                .oauth2Login(config -> config
                        .authorizationEndpoint(endpoint -> endpoint
                                .authorizationRequestResolver(new WebexAuthorizationRequestResolver(registrations))
                                .authorizationRequestRepository(new WebexAuthorizationRequestRepository()))
                        .redirectionEndpoint(endpoint -> endpoint
                                .baseUri("/api/v1/auth/webex/callback"))
                        .successHandler(successHandler)
                        .failureHandler((request, response, exception) -> {
                            HttpSession session = request.getSession(false);
                            if (session != null) {
                                session.invalidate();
                            }

                            errors.write(response, ErrorCode.WEBEX_LOGIN_FAILED);
                        }))
                .addFilterBefore(new JwtFilter(jwtProvider, errors, users),
                        UsernamePasswordAuthenticationFilter.class)
                .build();
    }
}
