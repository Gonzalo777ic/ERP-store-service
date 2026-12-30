package com.valeerp.sales;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface RoleDiscountLimitRepository extends JpaRepository<RoleDiscountLimit, Long> {

    Optional<RoleDiscountLimit> findByRole(String role);
}
