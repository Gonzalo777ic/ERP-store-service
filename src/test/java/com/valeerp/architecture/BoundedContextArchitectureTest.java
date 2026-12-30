package com.valeerp.architecture;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/** Dependencias permitidas entre los contextos de valeerp-commercial. */
class BoundedContextArchitectureTest {

    private static final String ROOT = "com.valeerp.";
    private static final List<String> COMMERCIAL = List.of("sales", "store", "receivable");
    private static final List<String> OPERATIONS = List.of("crm", "helpdesk", "project", "dispatch", "order", "pos");
    private static final List<String> FINANCE = List.of("accounting", "treasury", "payable");
    private static final List<String> MASTERS = List.of("partner", "customer");
    private static final List<String> CONTEXTS = concat(MASTERS, COMMERCIAL, FINANCE, OPERATIONS);
    private static final List<String> COMPOSITION =
            List.of("search", "dashboard", "collaboration", "reports", "notification.scan", "demo");
    private static final String[] STORE_MODEL = {pkg("store.service.model"), pkg("store.service.repository")};
    private static final List<String> PAYMENT_CONTRACT =
            List.of("PaymentMethod", "PaymentMethodKind", "PaymentMethodService", "SettlementEvent");

    private static JavaClasses classes;

    @BeforeAll
    static void importClasses() {
        classes = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("com.valeerp");
    }

    @Test
    void kernelDoesNotDependOnAnyOtherPackage() {
        forbid("kernel", concat(CONTEXTS, COMPOSITION, List.of("outbox", "notification")));
    }

    @Test
    void infrastructureDoesNotDependOnContexts() {
        check(noClasses().that().resideInAnyPackage(pkg("outbox"), ROOT + "notification")
                .should().dependOnClassesThat().resideInAnyPackage(pkgs(concat(CONTEXTS, COMPOSITION))));
    }

    @Test
    void contextsDoNotDependOnCompositionModules() {
        check(noClasses().that().resideInAnyPackage(pkgs(CONTEXTS))
                .should().dependOnClassesThat().resideInAnyPackage(pkgs(COMPOSITION)));
    }

    @Test
    void partnerDoesNotDependOnOtherContexts() {
        forbid("partner", except(CONTEXTS, "partner"));
    }

    @Test
    void customerOnlyDependsOnPartner() {
        forbid("customer", except(CONTEXTS, "customer", "partner"));
    }

    @Test
    void salesAndReceivablesDoNotDependOnFinanceOrOperations() {
        check(noClasses().that().resideInAnyPackage(pkg("sales"), pkg("receivable"))
                .should().dependOnClassesThat().resideInAnyPackage(pkgs(concat(FINANCE, OPERATIONS))));
    }

    @Test
    void storeDoesNotDependOnFinanceOrOperations() {
        forbid("store", concat(OPERATIONS, List.of("accounting", "payable")));
    }

    @Test
    void legacyStoreModelsOnlyUseTheTreasuryCashContract() {
        onlyUse(List.of("store"), "treasury",
                List.of("PaymentMethod", "PaymentMethodKind", "CashChannel", "TreasuryPolicy"));
        check(noClasses().that().resideInAPackage(pkg("store")).and().resideOutsideOfPackages(STORE_MODEL)
                .should().dependOnClassesThat().resideInAPackage(pkg("treasury")));
    }

    @Test
    void financeDoesNotDependOnOperations() {
        check(noClasses().that().resideInAnyPackage(pkgs(FINANCE))
                .should().dependOnClassesThat().resideInAnyPackage(pkgs(OPERATIONS)));
    }

    @Test
    void treasuryAndPayableDoNotDependOnAccounting() {
        forbid("treasury", List.of("accounting"));
        forbid("payable", concat(COMMERCIAL, MASTERS, List.of("accounting")));
    }

    @Test
    void accountingOnlyConsumesSalesEvents() {
        onlyUse(List.of("accounting"), "sales", List.of("SaleConfirmed", "SaleCancelled", "SaleLedgerEvent"));
        onlyUse(List.of("treasury"), "sales", List.of("SaleCancelled"));
        onlyUse(FINANCE, "receivable", List.of("ReceivableDescriptor"));
    }

    @Test
    void otherContextsOnlyUseTheTreasuryPaymentContract() {
        onlyUse(List.of("accounting", "payable"), "treasury", PAYMENT_CONTRACT);
    }

    @Test
    void accountingOnlyUsesPayableRecordsAndPorts() {
        onlyUse(List.of("accounting"), "payable", List.of("AccountsPayable", "AccountsPayableRepository",
                "PayableInstallment", "PayableInstallmentStatus", "PayableStatus", "SupplierInvoices"));
    }

    @Test
    void operationsAreIndependentOfEachOther() {
        for (String context : OPERATIONS) {
            List<String> others = except(OPERATIONS, context);
            if (context.equals("dispatch")) {
                others = except(others, "order");
            }
            forbid(context, others);
        }
    }

    @Test
    void serviceOperationsOnlyDependOnMasters() {
        for (String context : List.of("helpdesk", "project")) {
            forbid(context, concat(COMMERCIAL, FINANCE));
        }
        forbid("crm", concat(FINANCE, List.of("store", "receivable")));
        onlyUse(List.of("crm"), "sales", List.of("OpportunityDirectory"));
    }

    @Test
    void fulfillmentUsesPublishedSalesContracts() {
        forbid("dispatch", concat(FINANCE, List.of("receivable")));
        forbid("order", concat(FINANCE, List.of("receivable", "partner")));
        onlyUse(List.of("dispatch"), "sales", List.of("SaleOrder", "SaleOrderRepository"));
        onlyUse(List.of("order"), "sales", List.of("CatalogClient", "RegisterSale", "SaleRegistrar"));
    }

    @Test
    void posUsesPublishedContracts() {
        forbid("pos", List.of("payable", "receivable", "customer"));
        onlyUse(List.of("pos"), "accounting", List.of("Journal", "JournalRepository"));
        onlyUse(List.of("pos"), "sales", List.of("StockClient", "StockSource", "SaleLedgerEvent"));
    }

    @Test
    void otherContextsOnlyUseTheStoreModel() {
        check(noClasses().that().resideInAnyPackage(pkgs(concat(FINANCE, OPERATIONS, COMPOSITION)))
                .should().dependOnClassesThat(resideInAnyPackage(pkg("store"))
                        .and(not(resideInAnyPackage(STORE_MODEL)))));
    }

    @Test
    void controllersAreNotUsedByOtherClasses() {
        DescribedPredicate<JavaClass> controller = DescribedPredicate.describe("REST controllers",
                type -> outer(type).isAnnotatedWith(RestController.class));
        check(noClasses().that(not(controller)).should().dependOnClassesThat(controller));
    }

    private static JavaClass outer(JavaClass type) {
        return type.getEnclosingClass().map(BoundedContextArchitectureTest::outer).orElse(type);
    }

    private static void onlyUse(List<String> sources, String target, List<String> allowed) {
        Set<String> names = allowed.stream().map(name -> ROOT + target + "." + name).collect(Collectors.toSet());
        DescribedPredicate<JavaClass> published = DescribedPredicate.describe("published " + target + " contracts",
                type -> names.contains(outer(type).getName()));
        check(noClasses().that().resideInAnyPackage(pkgs(sources))
                .should().dependOnClassesThat(resideInAnyPackage(pkg(target)).and(not(published))));
    }

    private static void forbid(String source, List<String> targets) {
        check(noClasses().that().resideInAPackage(pkg(source))
                .should().dependOnClassesThat().resideInAnyPackage(pkgs(targets)));
    }

    private static void check(ArchRule rule) {
        rule.check(classes);
    }

    private static String pkg(String name) {
        return ROOT + name + "..";
    }

    private static String[] pkgs(List<String> names) {
        return names.stream().map(BoundedContextArchitectureTest::pkg).toArray(String[]::new);
    }

    @SafeVarargs
    private static List<String> concat(List<String>... groups) {
        return Stream.of(groups).flatMap(List::stream).toList();
    }

    private static List<String> except(List<String> names, String... excluded) {
        List<String> skip = Arrays.asList(excluded);
        return names.stream().filter(name -> !skip.contains(name)).toList();
    }
}
