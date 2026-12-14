package com.sms.studentmanagement.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * SEC-06: যে reverse proxy-গুলো থেকে আসলে তবেই X-Forwarded-For বিশ্বাস করা হবে।
 * মান CIDR (172.28.0.0/16) বা একক IP (127.0.0.1) হতে পারে।
 */
@ConfigurationProperties(prefix = "app.proxy")
public record ProxyProperties(List<String> trusted) {
}
