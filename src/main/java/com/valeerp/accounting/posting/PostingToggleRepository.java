package com.valeerp.accounting.posting;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PostingToggleRepository extends JpaRepository<PostingToggle, Long> {

    List<PostingToggle> findByCompanyId(Long companyId);

    Optional<PostingToggle> findByCompanyIdAndKind(Long companyId, PostingKind kind);
}
