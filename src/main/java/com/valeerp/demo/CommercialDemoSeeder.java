package com.valeerp.demo;

import com.valeerp.demo.DemoInventoryClient.Inventory;
import com.valeerp.demo.DemoPrerequisites.Setup;
import com.valeerp.demo.DemoSales.Issued;
import com.valeerp.demo.DemoScenarioData.Sale;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.access.IdentityAccessDirectory;
import com.valeerp.kernel.access.IdentityAccessDirectory.IdentityAccess;
import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.kernel.company.DefaultCompanyResolver;
import com.valeerp.kernel.error.ApiProblemException;
import com.valeerp.outbox.OutboxDispatcher;
import com.valeerp.sales.SalesPolicy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Carga la parte comercial del escenario de demostración en la compañía por defecto.
 * Confirma primero los requisitos que inventario necesita y después espera su escenario.
 */
@Component
@ConditionalOnProperty(name = CommercialDemoSeeder.ENABLED, havingValue = "true")
public class CommercialDemoSeeder {

    static final String ENABLED = "valeerp.demo.enabled";

    private static final Logger LOG = LoggerFactory.getLogger(CommercialDemoSeeder.class);

    private final DemoPrerequisites prerequisites;
    private final DemoInventoryClient inventoryClient;
    private final DemoMasters masters;
    private final DemoSales sales;
    private final DemoLedger ledger;
    private final OutboxDispatcher outbox;
    private final DefaultCompanyResolver defaultCompany;
    private final IdentityAccessDirectory identity;
    private final String actor;
    private final String sellerSubject;
    private volatile boolean ready;
    private volatile boolean finished;
    private Setup setup;
    private List<Issued> issued;

    CommercialDemoSeeder(DemoPrerequisites prerequisites, DemoInventoryClient inventoryClient,
                                DemoMasters masters, DemoSales sales, DemoLedger ledger, OutboxDispatcher outbox,
                                DefaultCompanyResolver defaultCompany, IdentityAccessDirectory identity,
                                @Value("${valeerp.demo.actor}") String actor,
                                @Value("${valeerp.company.default-reference-subject}") String sellerSubject) {
        this.prerequisites = prerequisites;
        this.inventoryClient = inventoryClient;
        this.masters = masters;
        this.sales = sales;
        this.ledger = ledger;
        this.outbox = outbox;
        this.defaultCompany = defaultCompany;
        this.identity = identity;
        this.actor = actor;
        this.sellerSubject = sellerSubject;
    }

    @EventListener(ApplicationReadyEvent.class)
    public synchronized void start() {
        ready = true;
        guarded(this::prepare);
    }

    private void prepare(Long companyId) {
        if (setup != null || issued != null) {
            return;
        }
        issued = completedSales();
        if (issued == null) {
            setup = prerequisites.ensure(companyId);
            LOG.info("Requisitos del escenario de demostración listos en la compañía {}", companyId);
        }
    }

    @Scheduled(fixedDelayString = "${valeerp.demo.retry-interval}",
            initialDelayString = "${valeerp.demo.retry-interval}")
    public synchronized void attempt() {
        if (!ready || finished) {
            return;
        }
        guarded(this::seed);
        if (issued != null && !finished) {
            outbox.dispatch();
            guarded(this::verify);
        }
    }

    private void seed(Long companyId) {
        prepare(companyId);
        if (issued != null) {
            return;
        }
        Optional<Inventory> found = inventoryClient.find();
        if (found.isEmpty()) {
            LOG.info("Escenario de demostración en espera: inventario aún no publica {} y {} en {}",
                    DemoScenarioData.BRANCH_CODE, String.join(", ", DemoScenarioData.SKUS),
                    DemoScenarioData.WAREHOUSE_CODE);
            return;
        }
        Inventory inventory = found.get();
        Long sellerId = identity.accessOf(sellerSubject, List.of()).map(IdentityAccess::userId)
                .orElseThrow(() -> new DomainException("Identidad no informó el usuario " + sellerSubject));
        Map<String, Long> customers = masters.ensure(companyId, inventory.branchId());
        List<Issued> result = new ArrayList<>();
        for (Sale sale : DemoScenarioData.SALES) {
            result.add(sales.complete(sale, customers.get(sale.customer().document()), sellerId, setup,
                    inventory));
        }
        issued = List.copyOf(result);
        LOG.info("Ventas de demostración emitidas en la compañía {}", companyId);
    }

    private void verify(Long companyId) {
        List<String> missing = ledger.missing(companyId, issued);
        if (!missing.isEmpty()) {
            LOG.info("Escenario de demostración en espera de asientos: {}", String.join(", ", missing));
            return;
        }
        finished = true;
        LOG.info("Escenario de demostración comercial completo en la compañía {}", companyId);
    }

    private List<Issued> completedSales() {
        List<Issued> result = new ArrayList<>();
        for (Sale sale : DemoScenarioData.SALES) {
            Optional<Issued> done = sales.completed(sale);
            if (done.isEmpty()) {
                return null;
            }
            result.add(done.get());
        }
        return List.copyOf(result);
    }

    private void guarded(Consumer<Long> step) {
        Long companyId = defaultCompany.require();
        SecurityContext previous = SecurityContextHolder.getContext();
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(actor, null,
                List.of(new SimpleGrantedAuthority(SalesPolicy.ADMIN_ROLE))));
        SecurityContextHolder.setContext(context);
        try {
            CompanyContext.run(companyId, () -> step.accept(companyId));
        } catch (ApiProblemException ex) {
            LOG.warn("Escenario de demostración en espera: {}", ex.getMessage());
        } catch (RuntimeException ex) {
            finished = true;
            LOG.error("No se pudo cargar el escenario de demostración comercial", ex);
        } finally {
            SecurityContextHolder.setContext(previous);
        }
    }
}
