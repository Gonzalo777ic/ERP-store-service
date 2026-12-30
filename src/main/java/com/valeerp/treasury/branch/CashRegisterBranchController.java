package com.valeerp.treasury.branch;

import com.valeerp.kernel.access.RequiresPermission;
import com.valeerp.kernel.access.WritePermission;
import com.valeerp.treasury.branch.CashRegisterBranchService.CashRegisterBranch;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/treasury/cash-register-branches")
@PreAuthorize("hasAuthority('ROLE_ADMIN')")
public class CashRegisterBranchController {

    private final CashRegisterBranchService service;

    public CashRegisterBranchController(CashRegisterBranchService service) {
        this.service = service;
    }

    @GetMapping
    public List<CashRegisterBranch> list(@RequestParam Long companyId) {
        return service.list(companyId);
    }

    @RequiresPermission(WritePermission.ACCOUNTING_CASH_REGISTER_WRITE)
    @PutMapping("/{cashRegisterId}")
    public CashRegisterBranch assign(@PathVariable Long cashRegisterId, @RequestBody AssignBranchRequest request) {
        return service.assign(cashRegisterId, request.branchId());
    }

    public record AssignBranchRequest(Long branchId) {
    }
}
