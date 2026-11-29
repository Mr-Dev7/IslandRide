package com.islandride.core.security;

import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletRequestWrapper;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.web.util.matcher.IpAddressMatcher;
import org.springframework.stereotype.Component;

import java.net.InetAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Resolves the client IP address from incoming HTTP servlet requests with strict
 * trusted-proxy validation.
 *
 * <p>Security Guarantees:
 * <ul>
 *   <li>Establishes proxy trust using the actual underlying TCP peer (unwrapping request wrappers).</li>
 *   <li>Never trusts forwarded headers from an untrusted direct peer.</li>
 *   <li>X-Forwarded-For is the ONLY accepted forwarding header from trusted proxies.</li>
 *   <li>X-Real-IP is completely ignored to prevent spoofing and bypasses.</li>
 *   <li>Traverses X-Forwarded-For right-to-left to locate the first untrusted peer behind the trusted chain.</li>
 *   <li>Strictly validates IPv4 and IPv6 format; halts immediately on malformed intermediate hops.</li>
 * </ul>
 */
@Component
public class ClientIpResolver {

    private static final Logger log = LoggerFactory.getLogger(ClientIpResolver.class);

    private static final Pattern IPV4_PATTERN = Pattern.compile(
            "^((25[0-5]|(2[0-4]|1\\d|[1-9]|)\\d)\\.){3}(25[0-5]|(2[0-4]|1\\d|[1-9]|)\\d)$");

    private final List<IpAddressMatcher> trustedProxyMatchers;

    public ClientIpResolver(
            @Value("${islandride.security.rate-limit.trusted-proxies:127.0.0.1,::1,0:0:0:0:0:0:0:1}")
            List<String> trustedProxiesConfig) {
        this.trustedProxyMatchers = new ArrayList<>();
        if (trustedProxiesConfig != null) {
            for (String entry : trustedProxiesConfig) {
                if (entry != null) {
                    for (String proxyCidr : entry.split(",")) {
                        String trimmed = proxyCidr.trim();
                        if (!trimmed.isEmpty()) {
                            try {
                                this.trustedProxyMatchers.add(new IpAddressMatcher(trimmed));
                            } catch (Exception e) {
                                log.warn("Invalid trusted proxy CIDR or IP configured: '{}'", trimmed);
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * Resolves the real client IP.
     *
     * @param request the HTTP servlet request
     * @return the resolved client IP, or "unknown" if invalid or unresolvable
     */
    public String resolveClientIp(HttpServletRequest request) {
        if (request == null) {
            return "unknown";
        }

        // Establish proxy trust using the actual connection peer (unwrapping any servlet wrappers)
        String rawPeer = extractRawRemoteAddr(request);
        if (rawPeer.isBlank() || !isValidIp(rawPeer)) {
            return "unknown";
        }

        // 1. Direct TCP connection is NOT from a trusted proxy: NEVER trust any forwarded headers!
        if (!isTrustedProxy(rawPeer)) {
            return rawPeer;
        }

        // 2. Direct TCP connection IS from a trusted proxy.
        // X-Forwarded-For is the ONLY accepted forwarding header.
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.isBlank()) {
            String[] hops = xForwardedFor.split(",");
            boolean malformedEncountered = false;
            // Traverse from right to left (closest upstream proxy back towards the client)
            for (int i = hops.length - 1; i >= 0; i--) {
                String candidate = hops[i].trim();
                if (!isValidIp(candidate)) {
                    // Malformed/forged hop encountered; halt traversal immediately to prevent bypass
                    malformedEncountered = true;
                    break;
                }
                if (!isTrustedProxy(candidate)) {
                    // First untrusted address immediately behind the trusted proxy chain
                    return candidate;
                }
            }
            if (malformedEncountered) {
                return rawPeer;
            }
            // If all hops in chain were valid trusted proxies, return the leftmost valid trusted proxy
            for (String hop : hops) {
                String candidate = hop.trim();
                if (isValidIp(candidate)) {
                    return candidate;
                }
            }
        }

        // 3. Fall back to verified TCP peer when X-Forwarded-For is absent or empty.
        // X-Real-IP is NOT accepted.
        return rawPeer;
    }

    /**
     * Unwraps any servlet request wrappers to obtain the actual underlying socket remote address.
     */
    public static String extractRawRemoteAddr(HttpServletRequest request) {
        ServletRequest current = request;
        while (current instanceof ServletRequestWrapper wrapper) {
            current = wrapper.getRequest();
        }
        String addr = current.getRemoteAddr();
        return (addr != null) ? addr.trim() : "";
    }

    /**
     * Determines whether the given IP address matches any configured trusted proxy CIDR or address.
     */
    public boolean isTrustedProxy(String ip) {
        if (ip == null || ip.isBlank()) {
            return false;
        }
        String normalized = ip.trim();
        for (IpAddressMatcher matcher : trustedProxyMatchers) {
            if (matcher.matches(normalized)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Validates whether a string is a syntactically valid IPv4 or IPv6 address.
     */
    public static boolean isValidIp(String ip) {
        if (ip == null || ip.isBlank()) {
            return false;
        }
        String trimmed = ip.trim();
        if (IPV4_PATTERN.matcher(trimmed).matches()) {
            return true;
        }
        if (trimmed.contains(":")) {
            try {
                InetAddress addr = InetAddress.getByName(trimmed);
                return addr instanceof java.net.Inet6Address;
            } catch (Exception ignored) {
                return false;
            }
        }
        return false;
    }
}
