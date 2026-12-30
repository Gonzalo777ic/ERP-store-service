package com.valeerp.accounting.asset;

import com.valeerp.kernel.access.RequiresPermission;
import com.valeerp.kernel.access.WritePermission;
import com.valeerp.accounting.AccountingRoles;
import com.valeerp.accounting.asset.FixedAssetDtos.AssetRequest;
import com.valeerp.accounting.asset.FixedAssetDtos.AssetView;
import com.valeerp.accounting.asset.FixedAssetDtos.RunRequest;
import com.valeerp.accounting.asset.FixedAssetDtos.RunResult;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/accounting/fixed-assets")
@PreAuthorize(AccountingRoles.READ)
public class FixedAssetController {

    private final FixedAssetService service;

    public FixedAssetController(FixedAssetService service) {
        this.service = service;
    }

    @GetMapping
    public List<AssetView> list(@RequestParam Long companyId) {
        return service.list(companyId);
    }

    @RequiresPermission(WritePermission.ACCOUNTING_FIXED_ASSET_CREATE)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(AccountingRoles.WRITE)
    public AssetView register(@RequestBody AssetRequest request) {
        return service.register(request);
    }

    @RequiresPermission(WritePermission.ACCOUNTING_FIXED_ASSET_WRITE)
    @PostMapping("/{id}/dispose")
    @PreAuthorize(AccountingRoles.WRITE)
    public AssetView dispose(@PathVariable Long id) {
        return service.dispose(id);
    }

    @RequiresPermission(WritePermission.ACCOUNTING_FIXED_ASSET_WRITE)
    @PostMapping("/depreciation")
    @PreAuthorize(AccountingRoles.WRITE)
    public RunResult depreciate(@RequestBody RunRequest request) {
        return service.depreciate(request);
    }
}
