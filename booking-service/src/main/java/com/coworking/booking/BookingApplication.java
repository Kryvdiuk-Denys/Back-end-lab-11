package com.coworking.booking;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.context.annotation.Import;
import com.coworking.common.audit.AuditingConfiguration;

@SpringBootApplication
@EnableMethodSecurity
@EntityScan(basePackages = {"com.coworking.booking", "com.coworking.common.audit"})
@Import(AuditingConfiguration.class)
public class BookingApplication {

    public static void main(String[] args) {
        SpringApplication.run(BookingApplication.class, args);
    }
}
