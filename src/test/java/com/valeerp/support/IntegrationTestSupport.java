package com.valeerp.support;

import com.valeerp.kernel.access.IdentityAccessDirectory;
import com.valeerp.kernel.access.IdentityAccessDirectory.IdentityAccess;
import com.valeerp.kernel.access.UserAccess;
import com.valeerp.kernel.access.WritePermission;
import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.partner.Partner;
import com.valeerp.pos.PosPricingClient;
import com.valeerp.reports.InventoryReportSource;
import com.valeerp.sales.CatalogClient;
import com.valeerp.sales.SalesCatalogClient;
import com.valeerp.sales.StockReservationClient;
import com.valeerp.store.service.ValeErpStoreApplication;
import com.valeerp.treasury.branch.BranchDirectory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Contexto de integración sobre PostgreSQL con identidad e inventario simulados. */
@SpringBootTest(classes = ValeErpStoreApplication.class)
@ActiveProfiles("test")
@Import(IntegrationTestSupport.ExternalServices.class)
public abstract class IntegrationTestSupport {

    public static final long COMPANY_ID = 900_001L;
    public static final long USER_ID = 1L;
    public static final long PRODUCT_ID = 501L;
    public static final BigDecimal PRODUCT_PRICE = new BigDecimal("100.00");
    public static final String CURRENCY = "PEN";
    public static final String ADMIN = "auth0|integration-admin";

    @Autowired
    protected StockReservationClient reservations;

    @Autowired
    private TransactionTemplate transaction;

    @BeforeEach
    void bindActor() {
        CompanyContext.bind(COMPANY_ID);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                ADMIN, null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
        clearInvocations(reservations);
    }

    @AfterEach
    void clearActor() {
        SecurityContextHolder.clearContext();
        CompanyContext.clear();
    }

    protected <T> T inTransaction(Supplier<T> action) {
        return transaction.execute(status -> action.get());
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class ExternalServices {

        @Bean
        @Primary
        IdentityAccessDirectory identityStub() {
            List<String> permissions = Arrays.stream(WritePermission.values()).map(WritePermission::code).toList();
            List<UserAccess.Membership> memberships =
                    List.of(new UserAccess.Membership(COMPANY_ID, "Compañía de prueba", "OWNER", true));
            IdentityAccess access = new IdentityAccess(USER_ID, "admin", "admin@valeerp.test", ADMIN, COMPANY_ID,
                    memberships, permissions);
            UserAccess user = new UserAccess(Set.copyOf(permissions), memberships, COMPANY_ID);
            IdentityAccessDirectory directory = mock(IdentityAccessDirectory.class);
            when(directory.accessOf(anyString(), anyList())).thenReturn(Optional.of(access));
            when(directory.accessOfUser(anyLong())).thenReturn(Optional.of(access));
            when(directory.companiesOf(any(Authentication.class))).thenReturn(user);
            when(directory.permissionsOf(any(Authentication.class))).thenReturn(user.permissions());
            when(directory.userIdOf(any(Authentication.class))).thenReturn(Optional.of(USER_ID));
            return directory;
        }

        @Bean
        @Primary
        JwtDecoder jwtDecoderStub() {
            return mock(JwtDecoder.class);
        }

        @Bean
        @Primary
        StockReservationClient reservationStub() {
            return mock(StockReservationClient.class);
        }

        @Bean
        @Primary
        CatalogClient catalogStub() {
            CatalogClient client = mock(CatalogClient.class);
            when(client.get(anyLong())).thenAnswer(call -> new CatalogClient.CatalogPrice(
                    call.getArgument(0), "Producto de prueba", PRODUCT_PRICE, null, null));
            return client;
        }

        @Bean
        @Primary
        SalesCatalogClient salesCatalogStub() {
            SalesCatalogClient client = mock(SalesCatalogClient.class);
            when(client.quote(anyCollection(), any(Partner.class))).thenAnswer(call -> {
                Collection<Long> ids = call.getArgument(0);
                Map<Long, SalesCatalogClient.Quote> quotes = new HashMap<>();
                ids.forEach(id -> quotes.put(id, new SalesCatalogClient.Quote(id, "Producto de prueba",
                        PRODUCT_PRICE, CURRENCY, new BigDecimal("60.00"), CURRENCY)));
                return quotes;
            });
            return client;
        }

        @Bean
        @Primary
        PosPricingClient posPricingStub() {
            return mock(PosPricingClient.class);
        }

        @Bean
        @Primary
        InventoryReportSource inventoryReportStub() {
            return mock(InventoryReportSource.class);
        }

        @Bean
        @Primary
        BranchDirectory branchDirectoryStub() {
            BranchDirectory directory = mock(BranchDirectory.class);
            when(directory.companyOf(anyLong())).thenReturn(COMPANY_ID);
            return directory;
        }
    }
}
