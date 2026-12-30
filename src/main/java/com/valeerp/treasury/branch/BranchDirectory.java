package com.valeerp.treasury.branch;

/** Puerto hacia las sucursales que posee inventario. */
public interface BranchDirectory {

    Long companyOf(Long branchId);
}
