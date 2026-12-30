package com.valeerp.accounting.posting;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PostingAccountSettingRepository extends JpaRepository<PostingAccountSetting, Long> {

    List<PostingAccountSetting> findByCompanyId(Long companyId);
}
