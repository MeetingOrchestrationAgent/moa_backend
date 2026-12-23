package com.moa.backend.global.security.jwt;

import com.moa.backend.domain.user.service.UserService;
import com.moa.backend.global.exception.ErrorCode;
import com.moa.backend.global.security.SecurityErrorWriter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@RequiredArgsConstructor
public class JwtFilter extends OncePerRequestFilter {

    private final JwtProvider jwtProvider;

    private final SecurityErrorWriter errors;
    private final UserService users;

    // 봇 내부 연동(/internal/**)의 Authorization 은 사용자 JWT 가 아니라 내부 서비스 토큰이다.
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return request.getRequestURI().startsWith(request.getContextPath() + "/internal/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null) {
            if (!header.regionMatches(true, 0, "Bearer ", 0, 7)) {
                errors.write(response, ErrorCode.JWT_NOT_VALID);
                return;
            }

            Long userId = jwtProvider.findUserId(header.substring(7)).orElse(null);
            if (userId == null || !users.hasCompletedSignup(userId)) {
                errors.write(response, ErrorCode.JWT_NOT_VALID);
                return;
            }

            UsernamePasswordAuthenticationToken authentication = UsernamePasswordAuthenticationToken.authenticated(userId, null, List.of());
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(authentication);
            SecurityContextHolder.setContext(context);
        }
        chain.doFilter(request, response);
    }
}
