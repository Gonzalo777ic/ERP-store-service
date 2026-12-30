package com.valeerp.accounting;

import com.valeerp.kernel.DomainException;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/** Cuenta imputable referenciada por código desde presupuestos, activos y plantillas. */
@Embeddable
public class LedgerAccount {

    public static final int NAME_MAX_LENGTH = 160;

    @Column(name = "account_code", nullable = false, length = AccountingPolicy.ACCOUNT_CODE_MAX_LENGTH)
    private String code;

    @Column(name = "account_name", nullable = false, length = NAME_MAX_LENGTH)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_class", nullable = false, length = 32)
    private AccountClass accountClass;

    protected LedgerAccount() {
    }

    public static LedgerAccount of(String code, String name, AccountClass accountClass) {
        if (accountClass == null) {
            throw new DomainException("La clase de cuenta es obligatoria");
        }
        LedgerAccount account = new LedgerAccount();
        account.code = AccountingPolicy.requireText(code, AccountingPolicy.ACCOUNT_CODE_MAX_LENGTH, "El código de cuenta");
        account.name = AccountingPolicy.requireText(name, NAME_MAX_LENGTH, "El nombre de cuenta");
        account.accountClass = accountClass;
        return account;
    }

    public LedgerAccount requireClass(AccountClass expected, String label) {
        if (accountClass != expected) {
            throw new DomainException(label + " debe ser una cuenta de " + expected.label().toLowerCase());
        }
        return this;
    }

    public String code() {
        return code;
    }

    public String name() {
        return name;
    }

    public AccountClass accountClass() {
        return accountClass;
    }

    public Ref ref() {
        return new Ref(code, name, accountClass);
    }

    public record Ref(String code, String name, AccountClass accountClass) {
    }
}
