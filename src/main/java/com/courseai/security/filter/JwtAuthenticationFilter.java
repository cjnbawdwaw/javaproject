package com.courseai.security.filter;

import com.courseai.common.response.Result;
import com.courseai.common.response.ResultCode;
import com.courseai.security.utils.JwtUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtUtils jwtUtils;
    private final ObjectMapper objectMapper;

    private static final String[] PUBLIC_PATHS = {
            "/user/register", "/user/login", "/user/refresh",
            "/user/verify-code", "/image-proxy",
            "/course/list", "/course/detail", "/course/categories",
            "/course/search",
            "/bilibili/search", "/bilibili/video", "/bilibili/collection",
            "/coupon/available",
            "/learning/ranking",
            "/uploads",
    };

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull FilterChain filterChain) throws ServletException, IOException {
        String path = request.getRequestURI();

        // 静态资源放行
        if (path.contains("/public/") || path.contains("/static/")) {
            filterChain.doFilter(request, response);
            return;
        }

        // 先尝试从token中提取用户信息（无论是不是公开接口）
        String token = jwtUtils.extractTokenFromHeader(request.getHeader("Authorization"));
        if (StringUtils.hasText(token)) {
            try {
                if (jwtUtils.validateToken(token)) {
                    Long userId = jwtUtils.getUserIdFromToken(token);
                    String username = jwtUtils.getUsernameFromToken(token);
                    String role = jwtUtils.getRoleFromToken(token);
                    List<SimpleGrantedAuthority> authorities = List.of(new SimpleGrantedAuthority(role));
                    UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(userId, username, authorities);
                    authentication.setDetails(token);
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            } catch (JwtException ignored) {}
        }

        // 检查是否是公开路径（不需要认证就能访问）
        String pathWithoutPrefix = path.replaceFirst("^/api", "");
        for (String pub : PUBLIC_PATHS) {
            if (pathWithoutPrefix.startsWith(pub)) {
                filterChain.doFilter(request, response);
                return;
            }
        }

        // 非公开路径，必须已认证
        if (SecurityContextHolder.getContext().getAuthentication() == null) {
            writeError(response, ResultCode.UNAUTHORIZED);
            return;
        }

        filterChain.doFilter(request, response);
    }

    private void writeError(HttpServletResponse response, ResultCode code) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(objectMapper.writeValueAsString(Result.error(code)));
    }
}
