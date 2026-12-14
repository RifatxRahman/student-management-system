package com.sms.studentmanagement.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sms.studentmanagement.config.ProxyProperties;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

/**
 * SEC-06 regression guard: client নিজে পাঠানো X-Forwarded-For দিয়ে IP বদলানো যাবে না।
 * শুধু trusted proxy থেকে এলে হেডার ব্যবহার হবে।
 */
class ClientIpResolverTest {

    private final ClientIpResolver resolver =
            new ClientIpResolver(new ProxyProperties(List.of("127.0.0.1", "::1", "172.28.0.0/16")));

    private MockHttpServletRequest request(String remoteAddr, String forwardedFor) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr(remoteAddr);
        if (forwardedFor != null) {
            request.addHeader("X-Forwarded-For", forwardedFor);
        }
        return request;
    }

    @Test
    void untrustedPeerCannotSpoofIp() {
        assertEquals("203.0.113.7", resolver.resolve(request("203.0.113.7", "9.9.9.9")));
    }

    @Test
    void trustedProxyForwardsRealClientIp() {
        assertEquals("9.9.9.9", resolver.resolve(request("172.28.0.5", "9.9.9.9")));
    }

    @Test
    void chainUsesClosestUntrustedHop() {
        assertEquals("9.9.9.9", resolver.resolve(request("172.28.0.5", "9.9.9.9, 172.28.0.9")));
    }

    @Test
    void wholeChainTrustedFallsBackToPeer() {
        assertEquals("172.28.0.5", resolver.resolve(request("172.28.0.5", "172.28.0.9")));
    }

    @Test
    void missingHeaderFallsBackToPeer() {
        assertEquals("172.28.0.5", resolver.resolve(request("172.28.0.5", null)));
    }

    @Test
    void invalidHeaderValueIsIgnored() {
        assertEquals("172.28.0.5", resolver.resolve(request("172.28.0.5", "not-an-ip")));
    }

    @Test
    void ipv6LoopbackIsTrusted() {
        assertEquals("9.9.9.9", resolver.resolve(request("0:0:0:0:0:0:0:1", "9.9.9.9")));
    }

    @Test
    void nullRequestReturnsLoopback() {
        assertEquals("127.0.0.1", resolver.resolve(null));
    }

    @Test
    void peerInsideTrustedSubnetIsTrusted() {
        assertTrue(resolver.isTrustedPeer(request("172.28.0.7", null)));
    }

    @Test
    void externalPeerIsNotTrustedEvenWithSpoofedHeader() {
        assertFalse(resolver.isTrustedPeer(request("8.8.8.8", "172.28.0.5")));
    }

    @Test
    void nullRequestIsNotTrusted() {
        assertFalse(resolver.isTrustedPeer(null));
    }
}
