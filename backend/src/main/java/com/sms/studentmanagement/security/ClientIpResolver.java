package com.sms.studentmanagement.security;

import com.sms.studentmanagement.config.ProxyProperties;
import jakarta.servlet.http.HttpServletRequest;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * SEC-06: client IP কেবল trusted proxy-এর কাছ থেকে এলে হেডার দেখে নির্ধারণ করে।
 * অন্য কেউ X-Forwarded-For পাঠালে সেটা পুরোপুরি উপেক্ষা করা হয়, তাই fake IP দিয়ে
 * rate limit bypass বা ভুয়া audit log আর সম্ভব নয়।
 */
@Slf4j
@Component
public class ClientIpResolver {

    private static final String FALLBACK_IP = "127.0.0.1";

    /** hostname resolve হয়ে DNS lookup যেন না হয়, তাই শুধু IP অক্ষরগুলোই অনুমোদিত। */
    private static final Pattern IP_LITERAL = Pattern.compile("^[0-9a-fA-F:.%\\[\\]]+$");

    private final List<IpRange> trustedProxies;

    public ClientIpResolver(ProxyProperties props) {
        this.trustedProxies = parseRanges(props == null ? null : props.trusted());
    }

    public String currentIp() {
        return resolve(HttpRequestContext.getCurrentRequest());
    }

    public String resolve(HttpServletRequest request) {
        if (request == null) {
            return FALLBACK_IP;
        }

        InetAddress peer = toAddress(request.getRemoteAddr());
        if (peer == null) {
            return FALLBACK_IP;
        }

        // peer নিজেই trusted proxy নয় → ক্লায়েন্টের পাঠানো হেডার বিশ্বাস করা হয় না।
        if (!isTrusted(peer)) {
            return peer.getHostAddress();
        }

        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (forwardedFor == null || forwardedFor.isBlank()) {
            return peer.getHostAddress();
        }

        String[] hops = forwardedFor.split(",");
        // ডান দিক থেকে বাঁয়ে: প্রথম যে IP trusted নয়, সেটাই আসল ক্লায়েন্ট।
        for (int i = hops.length - 1; i >= 0; i--) {
            InetAddress candidate = toAddress(hops[i]);
            if (candidate != null && !isTrusted(candidate)) {
                return candidate.getHostAddress();
            }
        }

        return peer.getHostAddress();
    }

    /**
     * SEC-08: request-এর peer trusted network-এর (যেমন Docker subnet) ভিতরে কি না।
     * এখানে X-Forwarded-For মোটেই পড়া হয় না — শুধু আসল remote address, তাই spoof করা যায় না।
     */
    public boolean isTrustedPeer(HttpServletRequest request) {
        if (request == null) {
            return false;
        }

        InetAddress peer = toAddress(request.getRemoteAddr());
        return peer != null && isTrusted(peer);
    }

    private boolean isTrusted(InetAddress address) {
        for (int i = 0; i < trustedProxies.size(); i++) {
            if (trustedProxies.get(i).contains(address)) {
                return true;
            }
        }
        return false;
    }

    private static InetAddress toAddress(String raw) {
        if (raw == null) {
            return null;
        }

        String value = raw.trim();
        if (value.startsWith("[")) {
            int end = value.indexOf(']');
            if (end == -1) {
                return null;
            }
            value = value.substring(1, end);
        } else if (value.indexOf(':') != -1 && value.indexOf(':') == value.lastIndexOf(':')) {
            // IPv4:port ফরম্যাট হলে পোর্ট বাদ
            value = value.substring(0, value.indexOf(':'));
        }

        if (value.isEmpty() || !IP_LITERAL.matcher(value).matches()) {
            return null;
        }

        try {
            return InetAddress.getByName(value);
        } catch (UnknownHostException ex) {
            return null;
        }
    }

    private static List<IpRange> parseRanges(List<String> configured) {
        List<String> entries = new ArrayList<>();
        if (configured != null) {
            for (int i = 0; i < configured.size(); i++) {
                String entry = configured.get(i);
                if (entry != null && !entry.isBlank()) {
                    entries.add(entry.trim());
                }
            }
        }
        if (entries.isEmpty()) {
            // কিছু কনফিগার না থাকলে শুধু loopback (dev) trusted।
            entries.add("127.0.0.1");
            entries.add("::1");
        }

        List<IpRange> ranges = new ArrayList<>();
        for (int i = 0; i < entries.size(); i++) {
            IpRange range = IpRange.parse(entries.get(i));
            if (range != null) {
                ranges.add(range);
            } else {
                log.warn("SEC-06: app.proxy.trusted-এ অবৈধ entry বাদ দেওয়া হলো: {}", entries.get(i));
            }
        }
        return ranges;
    }

    private record IpRange(byte[] network, int prefixBits) {

        static IpRange parse(String text) {
            if (text == null || text.isBlank()) {
                return null;
            }

            String value = text.trim();
            String addressPart = value;
            String prefixPart = null;
            int slash = value.indexOf('/');
            if (slash != -1) {
                addressPart = value.substring(0, slash);
                prefixPart = value.substring(slash + 1);
            }

            InetAddress address = toAddress(addressPart);
            if (address == null) {
                return null;
            }

            byte[] bytes = address.getAddress();
            int prefix = bytes.length * 8;
            if (prefixPart != null) {
                try {
                    prefix = Integer.parseInt(prefixPart.trim());
                } catch (NumberFormatException ex) {
                    return null;
                }
                if (prefix < 0 || prefix > bytes.length * 8) {
                    return null;
                }
            }

            return new IpRange(bytes, prefix);
        }

        boolean contains(InetAddress address) {
            byte[] actual = address.getAddress();
            if (actual.length != network.length) {
                return false;
            }

            int fullBytes = prefixBits / 8;
            for (int i = 0; i < fullBytes; i++) {
                if (actual[i] != network[i]) {
                    return false;
                }
            }

            int remainingBits = prefixBits % 8;
            if (remainingBits == 0) {
                return true;
            }

            int mask = 0xFF << (8 - remainingBits);
            return (actual[fullBytes] & mask) == (network[fullBytes] & mask);
        }
    }
}
