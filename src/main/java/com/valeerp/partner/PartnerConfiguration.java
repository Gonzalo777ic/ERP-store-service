package com.valeerp.partner;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties({PartnerProperties.class, PartnerDocumentPolicyProperties.class})
public class PartnerConfiguration {
}
