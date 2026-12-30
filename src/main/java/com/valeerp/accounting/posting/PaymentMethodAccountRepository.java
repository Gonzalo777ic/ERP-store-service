package com.valeerp.accounting.posting;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PaymentMethodAccountRepository extends JpaRepository<PaymentMethodAccount, Long> {

    List<PaymentMethodAccount> findByCompanyId(Long companyId);

    Optional<PaymentMethodAccount> findByCompanyIdAndPaymentMethodId(Long companyId, Long paymentMethodId);
}
