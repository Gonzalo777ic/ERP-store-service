package com.valeerp.store.service;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;

@SpringBootApplication(scanBasePackages = "com.valeerp")
@EntityScan(basePackages = "com.valeerp")
@EnableJpaRepositories(basePackages = "com.valeerp")
@EnableMethodSecurity
public class ValeErpStoreApplication {

    public static void main(String[] args) {
        SpringApplication.run(ValeErpStoreApplication.class, args);
    }

}
