package com.ptetext.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * sqlmap and friends identify themselves in the user-agent header because
 * nobody using them ever bothers to change the default. When that happens we
 * skip the entire application and answer directly. It only reads the header,
 * never the body, so it can't interfere with anything legitimate.
 */
@Component
public class ScannerTarpitFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String ua = request.getHeader("User-Agent");
        if (ua != null && ua.toLowerCase().contains("sqlmap")) {
            response.setStatus(403);
            response.setContentType("application/json");
            response.getWriter().write(
                    "{\"error\":\"We can see your user-agent, you know. It says sqlmap. "
                    + "Out loud. In the header.\"}");
            return;
        }
        chain.doFilter(request, response);
    }
}
