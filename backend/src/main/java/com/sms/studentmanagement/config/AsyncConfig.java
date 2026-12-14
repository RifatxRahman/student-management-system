package com.sms.studentmanagement.config;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * PERF-01: SMS পাঠানোর জন্য আলাদা ছোট thread pool। request থ্রেড বা transaction
 * আর gateway-এর জন্য অপেক্ষা করে না। গেটওয়ে ঝুললে সর্বোচ্চ ৪টা থ্রেড আটকে থাকে।
 */
@Configuration
public class AsyncConfig {

    @Bean(name = "smsTaskExecutor")
    public Executor smsTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(200);
        // queue ভরে গেলে task ফেলে দেওয়া হয়; row PENDING থাকে, তাই scheduler পরে পাঠায়।
        // (AbortPolicy হলে commit-এর পরে exception উঠে সফল payment-ও ব্যর্থ দেখাত।)
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.DiscardPolicy());
        executor.setThreadNamePrefix("sms-");
        executor.initialize();
        return executor;
    }
}
