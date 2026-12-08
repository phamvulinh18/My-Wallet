package com.mywallet.security;

import com.mywallet.admin.service.ServerMonitorService;
import com.mywallet.modules.users.UserEntity;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Filter theo dõi toàn bộ kết nối Client-to-Server gửi tới REST API và ghi vào ServerMonitorService.
 */
@Component
public class ClientConnectionTrackerFilter extends OncePerRequestFilter {

    private final ServerMonitorService monitorService;

    public ClientConnectionTrackerFilter(ServerMonitorService monitorService) {
        this.monitorService = monitorService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String path = request.getRequestURI();
        if (path == null || !path.startsWith("/api/")) {
            filterChain.doFilter(request, response);
            return;
        }

        long startNs = System.nanoTime();
        try {
            filterChain.doFilter(request, response);
        } finally {
            long latencyMs = Math.max(1L, (System.nanoTime() - startNs) / 1_000_000L);
            Long userId = null;
            String username = "guest";
            String role = "GUEST";
            String avatarUrl = null;

            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.getPrincipal() instanceof UserEntity user) {
                userId = user.getId();
                username = user.getUsername();
                role = user.getRole();
                avatarUrl = user.getAvatarUrl();
            }

            String ip = extractClientIp(request);
            String ua = request.getHeader("User-Agent");
            // Không flood log buffer bởi chính polling của Admin Monitor (nhưng vẫn cập nhật lastSeen kết nối)
            boolean isMonitorPolling = "GET".equalsIgnoreCase(request.getMethod())
                    && (path.equals("/api/v1/admin/logs")
                    || path.equals("/api/v1/admin/connections")
                    || path.equals("/api/v1/admin/overview"));

            monitorService.recordRequest(
                    userId,
                    username,
                    role,
                    avatarUrl,
                    ip,
                    ua,
                    request.getMethod(),
                    path,
                    response.getStatus(),
                    latencyMs,
                    !isMonitorPolling
            );
        }
    }

    private String extractClientIp(HttpServletRequest req) {
        String xff = req.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            return xff.split(",")[0].trim();
        }
        String addr = req.getRemoteAddr();
        return "0:0:0:0:0:0:0:1".equals(addr) ? "127.0.0.1" : addr;
    }
}
