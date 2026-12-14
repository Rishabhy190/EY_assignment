package com.hybridtrack.common.security;

import com.hybridtrack.common.config.DemoProperties;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

/**
 * Resolves the caller's public IP for the office-network check.
 *
 * <p>{@code request.getRemoteAddr()} is already the real client address: with
 * {@code server.forward-headers-strategy=native}, Tomcat applies {@code X-Forwarded-For} only when the
 * request arrives from a trusted internal proxy (our nginx). A client on the internet cannot forge it.
 *
 * <p>In demo mode only, {@value #DEMO_HEADER} overrides the address so reviewers can simulate
 * "office Wi-Fi", "home" or "VPN" networks from anywhere.
 */
@Component
public class ClientIpResolver {

    public static final String DEMO_HEADER = "X-Demo-Client-Ip";

    private final DemoProperties demo;

    public ClientIpResolver(DemoProperties demo) {
        this.demo = demo;
    }

    public String resolve(HttpServletRequest request) {
        if (demo.enabled()) {
            String simulated = request.getHeader(DEMO_HEADER);
            if (simulated != null && !simulated.isBlank()) {
                return simulated.trim();
            }
        }
        return request.getRemoteAddr();
    }
}
