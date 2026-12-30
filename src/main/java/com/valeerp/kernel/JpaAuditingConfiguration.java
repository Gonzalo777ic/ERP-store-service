package com.valeerp.kernel;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

import java.util.Optional;

@Configuration
@EnableJpaAuditing(auditorAwareRef = "actorAuditor")
public class JpaAuditingConfiguration {

    @Bean
    public AuditorAware<String> actorAuditor() {
        return () -> Optional.of(Actors.current());
    }
}
