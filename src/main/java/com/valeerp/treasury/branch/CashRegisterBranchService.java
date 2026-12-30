package com.valeerp.treasury.branch;

import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.DomainExceptionHandler;
import com.valeerp.treasury.CashRegister;
import com.valeerp.treasury.CashRegisterRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CashRegisterBranchService {

    private final CashRegisterRepository cashRegisterRepository;
    private final BranchDirectory branchDirectory;

    public CashRegisterBranchService(CashRegisterRepository cashRegisterRepository, BranchDirectory branchDirectory) {
        this.cashRegisterRepository = cashRegisterRepository;
        this.branchDirectory = branchDirectory;
    }

    @Transactional(readOnly = true)
    public List<CashRegisterBranch> list(Long companyId) {
        return cashRegisterRepository.findByCompanyId(companyId, Pageable.unpaged(Sort.by("code"))).stream()
                .filter(register -> !register.isRetired())
                .map(CashRegisterBranch::from)
                .toList();
    }

    @Transactional
    public CashRegisterBranch assign(Long cashRegisterId, Long branchId) {
        CashRegister register = cashRegisterRepository.findById(cashRegisterId)
                .filter(found -> !found.isRetired())
                .orElseThrow(() -> new DomainException(DomainExceptionHandler.NOT_FOUND_CODE, "Caja no encontrada"));
        Long branchCompanyId = branchId == null ? null : branchDirectory.companyOf(branchId);
        register.assignBranch(branchId, branchCompanyId);
        return CashRegisterBranch.from(cashRegisterRepository.save(register));
    }

    public record CashRegisterBranch(Long id, String code, String name, Long branchId) {
        static CashRegisterBranch from(CashRegister register) {
            return new CashRegisterBranch(register.getId(), register.getCode(), register.getName(), register.getBranchId());
        }
    }
}
