package com.valeerp.kernel.access;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.valeerp.kernel.error.ApiProblemException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Consulta permisos y compañías en identidad mediante el endpoint interno de integración. */
@Component
public class IdentityAccessDirectory implements AccessDirectory {

    static final String UNAVAILABLE_CODE = "IDENTITY_UNAVAILABLE";
    private static final Logger LOG = LoggerFactory.getLogger(IdentityAccessDirectory.class);
    private static final String INTEGRATION_HEADER = "X-ValeERP-Integration";
    private static final String ROLE_PREFIX = "ROLE_";

    private final RestClient client;
    private final IdentityAccessProperties properties;
    private final Clock clock;
    private final Map<String, Cached> cache = new ConcurrentHashMap<>();

    public IdentityAccessDirectory(IdentityAccessProperties properties, Clock clock,
                                   @Value("${valeerp.integration.token}") String token) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(properties.timeout());
        factory.setReadTimeout(properties.timeout());
        this.client = RestClient.builder().baseUrl(properties.baseUrl()).requestFactory(factory)
                .defaultHeader(INTEGRATION_HEADER, token).build();
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    public Set<String> permissionsOf(Authentication authentication) {
        return companiesOf(authentication).permissions();
    }

    @Override
    public UserAccess companiesOf(Authentication authentication) {
        return accessOf(authentication.getName(), rolesOf(authentication)).map(IdentityAccess::toUserAccess)
                .orElse(new UserAccess(Set.of(), List.of(), null));
    }

    @Override
    public Optional<Long> userIdOf(Authentication authentication) {
        return accessOf(authentication.getName(), rolesOf(authentication)).map(IdentityAccess::userId);
    }

    private static List<String> rolesOf(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(role -> role != null && role.startsWith(ROLE_PREFIX))
                .sorted()
                .toList();
    }

    /** Vacío si identidad no conoce al usuario. */
    public Optional<IdentityAccess> accessOf(String subject, List<String> roles) {
        return cached("s:" + subject + "|" + String.join(",", roles), "subject", subject, roles);
    }

    public Optional<IdentityAccess> accessOfUser(Long userId) {
        return cached("u:" + userId, "userId", userId.toString(), List.of());
    }

    private Optional<IdentityAccess> cached(String key, String param, String value, List<String> roles) {
        Instant now = clock.instant();
        Cached hit = cache.get(key);
        if (hit != null && hit.expiresAt().isAfter(now)) {
            return hit.access();
        }
        Optional<IdentityAccess> access = fetch(param, value, roles);
        if (cache.size() >= properties.cacheSize()) {
            cache.values().removeIf(entry -> !entry.expiresAt().isAfter(now));
            if (cache.size() >= properties.cacheSize()) {
                cache.clear();
            }
        }
        cache.put(key, new Cached(access, now.plus(properties.cacheTtl())));
        return access;
    }

    private Optional<IdentityAccess> fetch(String param, String value, List<String> roles) {
        try {
            IdentityAccess body = client.get()
                    .uri(builder -> {
                        builder.path(properties.accessPath()).queryParam(param, "{value}");
                        if (!roles.isEmpty()) {
                            builder.queryParam("roles", String.join(",", roles));
                        }
                        return builder.build(value);
                    })
                    .retrieve()
                    .body(IdentityAccess.class);
            if (body == null) {
                throw unavailable();
            }
            return Optional.of(body);
        } catch (HttpClientErrorException.NotFound ex) {
            return Optional.empty();
        } catch (RestClientException ex) {
            LOG.warn("No se pudo consultar el acceso en identidad: {}", ex.getMessage());
            throw unavailable();
        }
    }

    public static ApiProblemException unavailable() {
        return new ApiProblemException(HttpStatus.SERVICE_UNAVAILABLE, UNAVAILABLE_CODE,
                "No se pudo validar el acceso del usuario en identidad. Inténtalo de nuevo.");
    }

    private record Cached(Optional<IdentityAccess> access, Instant expiresAt) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record IdentityAccess(Long userId, String username, String email, String auth0Id, Long defaultCompanyId,
                                 List<UserAccess.Membership> memberships, List<String> permissions) {

        public List<UserAccess.Membership> companies() {
            return memberships == null ? List.of() : memberships;
        }

        UserAccess toUserAccess() {
            return new UserAccess(permissions == null ? Set.of() : Set.copyOf(permissions),
                    List.copyOf(companies()), defaultCompanyId);
        }
    }
}
