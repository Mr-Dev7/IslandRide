package com.islandride.core.security;

import jakarta.servlet.http.HttpServletRequestWrapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ClientIpResolverTest {

    private ClientIpResolver resolver;

    @BeforeEach
    void setUp() {
        // Narrowed trusted proxies: loopback + local Docker subnet
        resolver = new ClientIpResolver(List.of(
                "127.0.0.1",
                "::1",
                "0:0:0:0:0:0:0:1",
                "172.16.0.0/12"
        ));
    }

    @Test
    @DisplayName("Untrusted direct connection peer completely ignores X-Forwarded-For and X-Real-IP")
    void untrustedDirectPeerIgnoresAllForwardedHeaders() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("203.0.113.195"); // Direct public peer
        request.addHeader("X-Forwarded-For", "8.8.8.8, 1.1.1.1");
        request.addHeader("X-Real-IP", "9.9.9.9");

        String clientIp = resolver.resolveClientIp(request);

        assertThat(clientIp).isEqualTo("203.0.113.195");
    }

    @Test
    @DisplayName("Forged leftmost X-Forwarded-For values are safely disregarded")
    void forgedLeftmostForwardedValuesDisregarded() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("172.20.0.2"); // Trusted Nginx proxy
        // Attacker injected "10.0.0.1, 1.2.3.4", Nginx appended the real peer "198.51.100.42"
        request.addHeader("X-Forwarded-For", "10.0.0.1, 1.2.3.4, 198.51.100.42");

        String clientIp = resolver.resolveClientIp(request);

        assertThat(clientIp).isEqualTo("198.51.100.42");
    }

    @Test
    @DisplayName("Multiple trusted proxies in chain are traversed backwards to real client")
    void multipleTrustedProxiesTraversedBackwards() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("127.0.0.1"); // Trusted proxy 1
        // Chain: real client (203.0.113.55) -> trusted proxy 3 (172.18.0.4) -> trusted proxy 2 (172.18.0.3)
        request.addHeader("X-Forwarded-For", "203.0.113.55, 172.18.0.4, 172.18.0.3");

        String clientIp = resolver.resolveClientIp(request);

        assertThat(clientIp).isEqualTo("203.0.113.55");
    }

    @Test
    @DisplayName("Untrusted intermediate address halts right-to-left traversal immediately")
    void untrustedIntermediateAddressHaltsTraversal() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("127.0.0.1"); // Trusted proxy
        // Chain: forged (1.1.1.1) -> untrusted intermediate (198.51.100.99) -> trusted proxy (172.20.0.5)
        request.addHeader("X-Forwarded-For", "1.1.1.1, 198.51.100.99, 172.20.0.5");

        String clientIp = resolver.resolveClientIp(request);

        // Traversal stops at 198.51.100.99 because it is the first untrusted hop behind the trusted chain;
        // it does NOT look left to 1.1.1.1 which could be forged by 198.51.100.99.
        assertThat(clientIp).isEqualTo("198.51.100.99");
    }

    @Test
    @DisplayName("X-Forwarded-For is authoritative and conflicting X-Real-IP is completely ignored")
    void xForwardedForIsAuthoritativeOverConflictingXRealIp() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("172.20.0.2"); // Trusted proxy
        request.addHeader("X-Forwarded-For", "203.0.113.10");
        request.addHeader("X-Real-IP", "198.51.100.77"); // Conflicting header

        String clientIp = resolver.resolveClientIp(request);

        // X-Forwarded-For is the only accepted header; X-Real-IP is completely ignored
        assertThat(clientIp).isEqualTo("203.0.113.10");
    }

    @Test
    @DisplayName("X-Real-IP supplied without X-Forwarded-For is ignored and returns verified TCP peer")
    void xRealIpSuppliedWithoutXForwardedForIsIgnored() {
        // Trusted proxy peer
        MockHttpServletRequest trustedRequest = new MockHttpServletRequest();
        trustedRequest.setRemoteAddr("172.20.0.2"); // Trusted proxy
        trustedRequest.addHeader("X-Real-IP", "198.51.100.77");

        String clientIpTrusted = resolver.resolveClientIp(trustedRequest);
        assertThat(clientIpTrusted).isEqualTo("172.20.0.2");

        // Untrusted direct peer
        MockHttpServletRequest untrustedRequest = new MockHttpServletRequest();
        untrustedRequest.setRemoteAddr("203.0.113.195"); // Untrusted direct connection
        untrustedRequest.addHeader("X-Real-IP", "198.51.100.77");

        String clientIpUntrusted = resolver.resolveClientIp(untrustedRequest);
        assertThat(clientIpUntrusted).isEqualTo("203.0.113.195");
    }

    @Test
    @DisplayName("Malformed X-Forwarded-For hops halt traversal and fall back to verified TCP peer")
    void malformedForwardedForFallsBackToVerifiedTcpPeer() {
        // 1. IP out of bounds
        MockHttpServletRequest request1 = new MockHttpServletRequest();
        request1.setRemoteAddr("127.0.0.1");
        request1.addHeader("X-Forwarded-For", "999.999.999.999, not-an-ip, 172.20.0.2");
        assertThat(resolver.resolveClientIp(request1)).isEqualTo("127.0.0.1");

        // 2. Non-numeric string injection
        MockHttpServletRequest request2 = new MockHttpServletRequest();
        request2.setRemoteAddr("127.0.0.1");
        request2.addHeader("X-Forwarded-For", "malformed-ip, 127.0.0.1");
        assertThat(resolver.resolveClientIp(request2)).isEqualTo("127.0.0.1");

        // 3. HTML/script injection attempt
        MockHttpServletRequest request3 = new MockHttpServletRequest();
        request3.setRemoteAddr("172.20.0.2");
        request3.addHeader("X-Forwarded-For", "<script>alert(1)</script>, 172.20.0.2");
        assertThat(resolver.resolveClientIp(request3)).isEqualTo("172.20.0.2");
    }

    @Test
    @DisplayName("Untrusted direct connection never trusts any forwarded headers")
    void untrustedDirectConnectionNeverTrustsForwardedHeaders() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("198.51.100.5"); // Untrusted direct connection
        // Attacker attempts to spoof loopback proxy or trusted client
        request.addHeader("X-Forwarded-For", "127.0.0.1, 10.0.0.1");
        request.addHeader("X-Real-IP", "127.0.0.1");

        String clientIp = resolver.resolveClientIp(request);
        assertThat(clientIp).isEqualTo("198.51.100.5");
    }

    @Test
    @DisplayName("Valid IPv6 addresses are correctly resolved")
    void validIpv6ResolvedCorrectly() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("::1"); // Trusted IPv6 loopback
        request.addHeader("X-Forwarded-For", "2001:db8:85a3::8a2e:370:7334");

        String clientIp = resolver.resolveClientIp(request);

        assertThat(clientIp).isEqualTo("2001:db8:85a3::8a2e:370:7334");
    }

    @Test
    @DisplayName("Request wrappers are unwrapped to inspect the true socket peer address")
    void requestWrappersUnwrappedToTruePeerAddress() {
        MockHttpServletRequest rawRequest = new MockHttpServletRequest();
        rawRequest.setRemoteAddr("203.0.113.99"); // Raw untrusted socket peer
        rawRequest.addHeader("X-Forwarded-For", "8.8.8.8");

        // Double-wrap the request (simulating filters)
        HttpServletRequestWrapper wrapper1 = new HttpServletRequestWrapper(rawRequest);
        HttpServletRequestWrapper wrapper2 = new HttpServletRequestWrapper(wrapper1);

        String rawPeer = ClientIpResolver.extractRawRemoteAddr(wrapper2);
        assertThat(rawPeer).isEqualTo("203.0.113.99");

        // The resolver establishes proxy trust against the unwrapped peer
        String resolved = resolver.resolveClientIp(wrapper2);
        assertThat(resolved).isEqualTo("203.0.113.99");
    }

    @Test
    @DisplayName("Null or empty request returns unknown safely")
    void nullOrEmptyRequestReturnsUnknown() {
        assertThat(resolver.resolveClientIp(null)).isEqualTo("unknown");

        MockHttpServletRequest emptyRequest = new MockHttpServletRequest();
        emptyRequest.setRemoteAddr("");
        assertThat(resolver.resolveClientIp(emptyRequest)).isEqualTo("unknown");
    }
}
