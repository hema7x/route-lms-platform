package com.route.lms.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/** For the listeners that send emails, so requests do not wait for the mail server. */
@Configuration
@EnableAsync
public class AsyncConfig {
}
