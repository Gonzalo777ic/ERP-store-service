package com.valeerp.demo;

import com.valeerp.accounting.AccountClass;
import com.valeerp.partner.DocumentType;
import com.valeerp.treasury.PaymentMethodKind;

import java.math.BigDecimal;
import java.util.List;

/** Datos fijos del escenario comercial descrito en valeerp-docs/demo-data.md. */
final class DemoScenarioData {

    static final String BRANCH_CODE = "DEMO-LIM";
    static final String WAREHOUSE_CODE = "ALM-DEMO";
    static final String ORIGIN_ADDRESS = "Av. Argentina 1500, Cercado de Lima";
    static final String SENDER_NAME = "Ferretería Demo";
    static final String PURCHASE_CONCEPT = "Compra DEMO-F001-0001";
    static final List<String> SKUS = List.of("DEMO-001", "DEMO-002", "DEMO-003", "DEMO-004",
            "DEMO-005", "DEMO-006", "DEMO-007", "DEMO-008");

    static final BigDecimal IGV_RATE = new BigDecimal("0.18");

    static final String CASH_REGISTER_CODE = "DEMO-CAJA-LIM";
    static final String CASH_REGISTER_NAME = "Caja Demo Lima";

    static final String CREDIT_TERM_CODE = "DEMO-NET30";
    static final String CREDIT_TERM_NAME = "Crédito 30 días Demo";
    static final int CREDIT_DAYS = 30;

    static final String CITY = "Lima";
    static final String COUNTRY = "PE";
    static final String TAG = "DEMO";
    static final String PERIOD_PREFIX = "DEMO-";

    static final List<Group> ACCOUNT_GROUPS = List.of(
            new Group("1", "Activo disponible y exigible", AccountClass.ASSET),
            new Group("2", "Activo realizable", AccountClass.ASSET),
            new Group("4", "Pasivo", AccountClass.LIABILITY),
            new Group("6", "Gastos por naturaleza", AccountClass.EXPENSE),
            new Group("7", "Ingresos", AccountClass.INCOME));

    static final Method CASH = new Method("DEMO-EFECTIVO", "Efectivo Demo", PaymentMethodKind.CASH, false);
    static final Method TRANSFER = new Method("DEMO-TRANSFERENCIA", "Transferencia Demo",
            PaymentMethodKind.TRANSFER, true);
    static final Method CARD = new Method("DEMO-TARJETA", "Tarjeta Demo", PaymentMethodKind.CARD, true);
    static final List<Method> METHODS = List.of(CASH, TRANSFER, CARD);

    static final List<Sale> SALES = List.of(
            new Sale("DEMO-PV-001",
                    new Customer(DocumentType.DNI, "Rosa Quispe Demo", "79990001", "rosa@demo-ferreteria.test",
                            "999000101", "Jr. Huallaga 320, Cercado de Lima", false),
                    List.of(new Line("DEMO-001", 4), new Line("DEMO-002", 2), new Line("DEMO-003", 1)),
                    CASH, BigDecimal.ONE),
            new Sale("DEMO-PV-002",
                    new Customer(DocumentType.RUC, "Demo Constructora del Rímac S.A.C.", "20999900110",
                            "compras@demo-rimac.test", "014000102", "Av. Tacna 540, Rímac", true),
                    List.of(new Line("DEMO-004", 10), new Line("DEMO-005", 3), new Line("DEMO-006", 20)),
                    TRANSFER, new BigDecimal("0.50")),
            new Sale("DEMO-PV-003",
                    new Customer(DocumentType.RUC, "Demo Instalaciones Lima Norte E.I.R.L.", "20999900128",
                            "pagos@demo-limanorte.test", "014000103", "Av. Túpac Amaru 2100, Independencia", true),
                    List.of(new Line("DEMO-007", 5), new Line("DEMO-008", 1)),
                    null, BigDecimal.ZERO));

    private DemoScenarioData() {
    }

    record Group(String code, String name, AccountClass accountClass) {
    }

    record Method(String code, String name, PaymentMethodKind kind, boolean requiresReference) {
    }

    record Customer(DocumentType documentType, String name, String document, String email, String phone,
                    String address, boolean credit) {
    }

    record Line(String sku, int quantity) {
    }

    /** {@code collectedShare} es la fracción del total que se cobra. */
    record Sale(String reference, Customer customer, List<Line> lines, Method method, BigDecimal collectedShare) {
        boolean collects() {
            return method != null && collectedShare.signum() > 0;
        }
    }
}
