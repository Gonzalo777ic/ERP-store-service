package com.valeerp.customer;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

    Optional<Customer> findByAuth0Id(String auth0Id);

    Page<Customer> findAll(Pageable pageable);

    List<Customer> findByPartnerIdOrderByIdAsc(Long partnerId);

    List<Customer> findByPartnerIdIsNullOrderByIdAsc();

    @Query(value = "select * from customers where partner_id is null and deleted_at is not null order by id",
            nativeQuery = true)
    List<Customer> findRetiredUnlinked();
}
