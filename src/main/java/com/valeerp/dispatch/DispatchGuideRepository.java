package com.valeerp.dispatch;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface DispatchGuideRepository extends JpaRepository<DispatchGuide, Long>, JpaSpecificationExecutor<DispatchGuide> {

    List<DispatchGuide> findBySaleOrderIdOrderByIdAsc(Long saleOrderId);

    @Query("select max(g.number) from DispatchGuide g where g.series = :series")
    Optional<String> findMaxNumber(@Param("series") String series);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select g from DispatchGuide g where g.id = :id")
    Optional<DispatchGuide> lockById(@Param("id") Long id);
}
