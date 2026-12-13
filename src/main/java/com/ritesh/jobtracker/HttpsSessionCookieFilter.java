package com.ritesh.jobtracker;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletResponseWrapper;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
public class HttpsSessionCookieFilter extends OncePerRequestFilter {
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        boolean secureRequest = request.isSecure() || "https".equalsIgnoreCase(request.getHeader("X-Forwarded-Proto"));
        HttpServletResponseWrapper wrapped = new HttpServletResponseWrapper(response) {
            @Override public void addCookie(Cookie cookie) {
                if (secureRequest && "JSESSIONID".equalsIgnoreCase(cookie.getName())) cookie.setSecure(true);
                super.addCookie(cookie);
            }
            @Override public void addHeader(String name, String value) {
                super.addHeader(name, secureHeader(name, value));
            }
            @Override public void setHeader(String name, String value) {
                super.setHeader(name, secureHeader(name, value));
            }
            private String secureHeader(String name, String value) {
                if (!secureRequest || !"Set-Cookie".equalsIgnoreCase(name) || value == null
                        || !value.regionMatches(true, 0, "JSESSIONID=", 0, 10)
                        || value.toLowerCase(java.util.Locale.ROOT).contains("; secure")) return value;
                return value + "; Secure";
            }
        };
        chain.doFilter(request, wrapped);
    }
}
