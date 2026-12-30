package com.valeerp.partner;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PartnerEcommerceAccountRepository extends JpaRepository<PartnerEcommerceAccount, Long> {

    Optional<PartnerEcommerceAccount> findByAuth0Id(String auth0Id);
}
