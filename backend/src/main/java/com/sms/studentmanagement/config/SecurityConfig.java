package com.sms.studentmanagement.config;

import com.sms.studentmanagement.repository.UserRepository;
import com.sms.studentmanagement.security.AdminActionAuditFilter;
import com.sms.studentmanagement.security.ClientIpResolver;
import com.sms.studentmanagement.security.CurrentUserCheckFilter;
import com.sms.studentmanagement.security.SameOriginFilter;
import com.sms.studentmanagement.service.AuditService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import java.util.ArrayList;
import java.util.List;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    // SEC-05: permission code-গুলো DB-র `permissions.code` (V19 migration)-এর সঙ্গে হুবহু মিলতে হবে।
    private static final String STUDENT_MANAGE = "STUDENT_MANAGE";
    private static final String USER_MANAGE = "USER_MANAGE";
    private static final String ATTENDANCE_MANAGE = "ATTENDANCE_MANAGE";
    private static final String EXAM_MANAGE = "EXAM_MANAGE";
    private static final String RESULT_PUBLISH = "RESULT_PUBLISH";
    private static final String FEES_MANAGE = "FEES_MANAGE";
    private static final String FEES_COLLECT = "FEES_COLLECT";
    private static final String EXPENSE_MANAGE = "EXPENSE_MANAGE";
    private static final String ACCOUNTS_REPORT = "ACCOUNTS_REPORT";
    private static final String SMS_BROADCAST = "SMS_BROADCAST";

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http, UserRepository userRepository, AuditService auditService,
            ClientIpResolver clientIpResolver)
            throws Exception {
        http
                // টোকেন Authorization হেডারে যায় (কুকিতে নয়), তাই সাধারণ CSRF দরকার নেই।
                // কুকি-ভিত্তিক /refresh ও /logout-কে SameSite=Strict রক্ষা করছে।
                .csrf(csrf -> csrf.disable())
                .headers(headers -> headers
                        .frameOptions(frame -> frame.deny())
                        .contentTypeOptions(content -> {})
                        .httpStrictTransportSecurity(hsts -> hsts
                                .includeSubDomains(true)
                                .maxAgeInSeconds(31536000))
                        .contentSecurityPolicy(csp -> csp
                                .policyDirectives("default-src 'self'; script-src 'self' 'unsafe-inline'; style-src 'self' 'unsafe-inline'; img-src 'self' data: blob:; font-src 'self' data:; connect-src 'self'")))
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // SEC-07: কুকি-নির্ভর login/refresh/logout-এ Origin header যাচাই
                .addFilterBefore(new SameOriginFilter(clientIpResolver), AuthorizationFilter.class)
                .authorizeHttpRequests(auth -> auth
                        // ১) সবার জন্য খোলা
                        .requestMatchers("/api/ping").permitAll()
                        .requestMatchers("/api/public/verify/**").permitAll()
                        .requestMatchers("/api/auth/login", "/api/auth/refresh", "/api/auth/logout",
                                "/api/auth/forgot-password", "/api/auth/reset-password").permitAll()
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        // SEC-08: health/info খোলা থাকে; বাকি actuator শুধু trusted internal network থেকে।
                        .requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info").permitAll()
                        .requestMatchers("/actuator/prometheus").access((authentication, context) ->
                                new AuthorizationDecision(clientIpResolver.isTrustedPeer(context.getRequest())))
                        // ২) লগইন করা যে কেউ
                        .requestMatchers("/api/auth/me", "/api/auth/me/phone", "/api/auth/session",
                                "/api/auth/change-password").authenticated()
                        // পেমেন্ট ইতিহাস: শুধু ফি/হিসাব কর্তৃপক্ষ (অন্য শিক্ষার্থীর তথ্য দেখা বন্ধ)
                        .requestMatchers(HttpMethod.GET, "/api/payments/query/**", "/api/payments/invoice/**")
                        .hasAnyRole("ADMIN", "ACCOUNTANT", "STAFF")
                        .requestMatchers("/api/payments/**")
                        .hasAnyRole("ADMIN", "ACCOUNTANT", "STAFF")
                        // ৩) শিক্ষক শুধু নিজের তথ্য দেখতে পারেন
                        .requestMatchers("/api/teachers/me/**").authenticated()
                        // ৩খ) অভিভাবক পোর্টাল: শুধু GUARDIAN; শিক্ষার্থী পোর্টাল: শুধু STUDENT
                        .requestMatchers("/api/portal/**").hasRole("GUARDIAN")
                        .requestMatchers("/api/student/**").hasRole("STUDENT")
                        .requestMatchers("/api/exam-routine/**").hasAnyRole("ADMIN", "TEACHER")
                        // ৩খ) শিক্ষক নিজের হাজিরা ও ছুটির আবেদন
                        .requestMatchers("/api/teacher-attendance/me", "/api/teacher-attendance/me/**",
                                "/api/leaves/me", "/api/leaves/me/**").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/leaves/*/cancel").authenticated()
                        // ৩গ) শিক্ষক/স্টাফ হাজিরা ও ছুটি প্রশাসন
                        .requestMatchers("/api/teacher-attendance/**", "/api/leaves/**").hasRole("ADMIN")
                        // ৩ঘ) ড্যাশবোর্ড: Admin ও Teacher
                        .requestMatchers("/api/dashboard/**").hasAnyRole("ADMIN", "TEACHER")
                        // ৪) SEC-05: হাজিরা — permission-ভিত্তিক (কোন সেকশন, সেটা Service যাচাই করে)
                        .requestMatchers("/api/attendance/**")
                        .hasAnyAuthority("ROLE_ADMIN", ATTENDANCE_MANAGE)
                        // ৪ক) মার্কস জমা করা খুলে দেওয়া (reopen) শুধু Admin
                        .requestMatchers("/api/marks/reopen").hasRole("ADMIN")
                        // ৪ক) মার্কস এন্ট্রি — permission-ভিত্তিক (কোন সেকশন-বিষয়, Service যাচাই করে)
                        .requestMatchers("/api/marks/**")
                        .hasAnyAuthority("ROLE_ADMIN", EXAM_MANAGE)
                        // ৪খ) রেজাল্ট প্রিভিউ ও প্রকাশ: RESULT_PUBLISH। প্রকাশিত ফল: Admin ও Teacher (নিজের সেকশন)
                        .requestMatchers("/api/exams/*/preview", "/api/exams/*/publish")
                        .hasAnyAuthority("ROLE_ADMIN", RESULT_PUBLISH)
                        .requestMatchers("/api/exams/*/results", "/api/exams/*/analysis").hasAnyRole("ADMIN", "TEACHER")
                        // সিট প্ল্যান ও প্রবেশপত্র প্রিন্ট শুধু Admin-এর কাজ
                        .requestMatchers("/api/exams/*/seat-plan", "/api/exams/*/seat-plan/**").hasRole("ADMIN")
                        .requestMatchers("/api/documents/exams/*/admit-bundle").hasRole("ADMIN")
                        .requestMatchers("/api/documents/students/*/photo")
                        .hasAnyRole("ADMIN", "TEACHER", "STAFF", "ACCOUNTANT")
                        .requestMatchers("/api/documents/due-list", "/api/documents/due-list/sms-reminders",
                                "/api/documents/invoices/*/receipt-bundle")
                        .hasAnyRole("ADMIN", "ACCOUNTANT", "STAFF")
                        .requestMatchers("/api/documents/id-cards")
                        .hasAnyRole("ADMIN", "TEACHER", "STAFF")
                        .requestMatchers("/api/certificates/**").hasAnyRole("ADMIN", "STAFF")
                        .requestMatchers("/api/documents/teacher-attendance-report").hasRole("ADMIN")
                        .requestMatchers("/api/documents/**")
                        .hasAnyRole("ADMIN", "TEACHER")
                        // ৪খ) পরীক্ষা, রুটিন, ক্যালেন্ডার ও ক্লাস রুম-পিরিয়ড: Admin ও Teacher
                        .requestMatchers(HttpMethod.GET, "/api/exams", "/api/exams/*")
                        .hasAnyRole("ADMIN", "TEACHER")
                        .requestMatchers(HttpMethod.GET, "/api/timetable/**", "/api/time-slots/**",
                                "/api/calendar/**", "/api/academic-events/**")
                        .hasAnyRole("ADMIN", "TEACHER")
                        .requestMatchers(HttpMethod.GET, "/api/rooms/**").hasRole("ADMIN")
                        // নোটিশের পূর্ণ তালিকা শুধু Admin; সক্রিয় নোটিশ সবার জন্য খোলা
                        .requestMatchers(HttpMethod.GET, "/api/notices").hasRole("ADMIN")
                        // ৪গ) প্রতিষ্ঠান প্রোফাইল ও ডকুমেন্ট টেমপ্লেট: পড়া সবাই (লগইন), বদলানো শুধু Admin
                        .requestMatchers(HttpMethod.GET, "/api/institutions/**", "/api/document-templates/**").authenticated()
                        .requestMatchers("/api/institutions/**", "/api/document-templates/**").hasRole("ADMIN")
                        // ৫) SEC-05: ব্যক্তিগত তথ্য ও ইউজার প্রশাসন — permission-ভিত্তিক
                        // OPS-01: পুরো ডেটাবেস ডাম্প ও রিস্টোর — শুধু ADMIN (USER_MANAGE থাকলেই যথেষ্ট নয়)
                        .requestMatchers("/api/admin/backup/**").hasRole("ADMIN")
                        .requestMatchers("/api/admin/**")
                        .hasAnyAuthority("ROLE_ADMIN", USER_MANAGE)
                        .requestMatchers("/api/teachers/**")
                        .hasAnyAuthority("ROLE_ADMIN", USER_MANAGE)
                        // ফি আদায় পাতায় শিক্ষার্থী বাছাইয়ের জন্য ACCOUNTANT শুধু তালিকা দেখতে পারেন (বিস্তারিত নয়)
                        .requestMatchers(HttpMethod.GET, "/api/students").hasAnyRole("ADMIN", "ACCOUNTANT", "STAFF")
                        .requestMatchers("/api/students/**", "/api/guardians/**", "/api/enrollments/**")
                        .hasAnyAuthority("ROLE_ADMIN", STUDENT_MANAGE)
                        // ৫খ) ফি ও একাউন্টস: দেখা শুধু Admin, Accountant ও Staff (শিক্ষকের নয়), বদলানো permission-ভিত্তিক
                        .requestMatchers(HttpMethod.GET, "/api/fee-heads/**", "/api/fee-structures/**",
                                "/api/invoices/**", "/api/fee-payments/**", "/api/fee-waivers/**",
                                "/api/expense-categories/**", "/api/expenses/**", "/api/accounts/**",
                                "/api/reports/export/**")
                        .hasAnyRole("ADMIN", "ACCOUNTANT", "STAFF")
                        .requestMatchers("/api/expenses/**", "/api/expense-categories/**")
                        .hasAnyAuthority("ROLE_ADMIN", EXPENSE_MANAGE)
                        .requestMatchers("/api/accounts/**")
                        .hasAnyAuthority("ROLE_ADMIN", ACCOUNTS_REPORT)
                        .requestMatchers("/api/fee-heads/**", "/api/fee-structures/**",
                                "/api/invoices/**", "/api/fee-payments/**", "/api/fee-waivers/**")
                        .hasAnyAuthority("ROLE_ADMIN", FEES_MANAGE, FEES_COLLECT)
                        // ৫গ) নোটিফিকেশন ও এসএমএস ক্যাম্পেইন: শুধু Admin / SMS_BROADCAST (শিক্ষক নয়)
                        .requestMatchers("/api/notification-templates/**", "/api/notification-campaigns/**")
                        .hasAnyAuthority("ROLE_ADMIN", SMS_BROADCAST)
                                                // ৫গ২) ড্রপডাউনের স্কোপড তালিকা: শিক্ষক নিজের বরাদ্দ, STAFF/ACCOUNTANT পুরো তালিকা
                        .requestMatchers("/api/lookups/**")
                        .hasAnyRole("ADMIN", "TEACHER", "STAFF", "ACCOUNTANT")
                        // ৫ঘ) সেশন, ক্লাস, সেকশন, বিষয়, ছুটি ও গ্রেড স্কেলের পড়া শুধু Admin; স্কোপড তথ্য /api/teachers/me/** ও /api/lookups/** থেকে
                        .requestMatchers(HttpMethod.GET, "/api/sessions/**", "/api/classes/**", "/api/sections/**",
                                "/api/subjects/**", "/api/holidays/**", "/api/grade-scale/**").hasRole("ADMIN")
                        // ৬) সাধারণ তথ্য পড়া: লগইন করা যে কেউ
                        .requestMatchers(HttpMethod.GET, "/api/**").authenticated()
                        // ৭) বাকি সব (বদলানো, যেমন ছুটি যোগ/মোছা): ডিফল্টভাবে শুধু Admin
                        .anyRequest().hasRole("ADMIN"))
                .oauth2ResourceServer(oauth -> oauth
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter())))
                .addFilterAfter(new CurrentUserCheckFilter(userRepository), BearerTokenAuthenticationFilter.class)
                .addFilterAfter(new AdminActionAuditFilter(auditService), CurrentUserCheckFilter.class);
        return http.build();
    }

    private JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            List<String> list = jwt.getClaimAsStringList("authorities");
            if (list == null || list.isEmpty()) {
                String role = jwt.getClaimAsString("role");
                if (role != null) {
                    return List.of(new SimpleGrantedAuthority("ROLE_" + role));
                }
                return List.of();
            }
            List<GrantedAuthority> authorities = new ArrayList<>();
            for (int i = 0; i < list.size(); i++) {
                authorities.add(new SimpleGrantedAuthority(list.get(i)));
            }
            return authorities;
        });
        return converter;
    }
}
