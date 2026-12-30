package com.valeerp.partner;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PartnerCustomerProfileRepository extends JpaRepository<PartnerCustomerProfile, Long> {

    List<PartnerCustomerProfile> findByDocumentKindAndAlternateDocument(CustomerDocumentKind kind, String document);
}
