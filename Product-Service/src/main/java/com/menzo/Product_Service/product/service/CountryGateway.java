package com.menzo.Product_Service.product.service;

import com.menzo.Product_Service.global.exception.ErrorCode;
import com.menzo.Product_Service.global.feignclient.CountryClient;
import com.menzo.Product_Service.global.feignclient.CountryClient.CreateCountry;
import com.menzo.Product_Service.global.feignclient.CountryClient.Envelope;
import com.menzo.Product_Service.global.feignclient.CountryClient.Suggestions;
import com.menzo.Product_Service.global.feignclient.CountryClient.Country;
import com.menzo.Product_Service.global.exception.CatalogException;
import com.menzo.Product_Service.global.config.CatalogProperties;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Country of origin: present in user-service
 * validate/create must reach user-service through feign
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CountryGateway {

    private final CountryClient client;
    private final CatalogProperties properties;
    private final Map<UUID, Cached> cache = new ConcurrentHashMap<>();


    /**
     * Provide country suggestions: fetched from user-service (safe)
     */
    public Suggestions suggestCountries(String query, Integer limit) {
        return call(() -> unwrap(client.suggest(query, limit)));
    }


    /**
     * Create new country or find
     * When admin types the country that isn't listed: user-service either,
     *  - finds the country (or)
     *  - creates it
     * (same normalization as address countries)
     * cache it and return
     */
    public Country createCountry(String name) {
        //  fetch & unwrap countries (safe)
        Country country = call(() -> unwrap(client.create(new CreateCountry(name))));
        //  cache it & return
        cache.put(
                country.countryId(),
                new Cached(country.name(), Instant.now().plus(properties.countryCacheTtl()))
        );
        return country;
    }


    /**
     * Provide country by country ID
     * throws a field error if the ID is unknown.
     */
    public Country require(UUID countryId, String field) {
        Map<UUID, String> names = lookupStrict(List.of(countryId));
        //  throw if country ID doesn't match (unknown country)
        if (!names.containsKey(countryId)) {
            throw CatalogException.invalid(field, "Unknown country. Pick one from the list or add it.");
        }
        return new Country(countryId, names.get(countryId));
    }


    /**
     * Lookup & provide countries by country IDs (Best effort) for display
     * If fails: just adds the countries present in the cache and skips the rest
     */
    public Map<UUID, String> namesQuietly(Collection<UUID> countryIds) {
        try {
            return lookupStrict(countryIds);
        } catch (CatalogException ex) {
            log.warn("Country names unavailable: {}", ex.getMessage());
            Map<UUID, String> partial = new HashMap<>();
            countryIds.forEach(id -> Optional.ofNullable(cache.get(id)).ifPresent(c -> partial.put(id, c.name())));
            return partial;
        }
    }


    //  TODO: review the caching, probably redundant checks/lookups
    //  -------------------------------------------------------------- helpers

    /**
     * lookup & provide countries by country IDs
     *  - either from cache
     *  - or from user-service
     */
    //  TODO: review the fetch/lookup & caching again. try to consolidate
    private Map<UUID, String> lookupStrict(Collection<UUID> countryIds) {
        Instant now = Instant.now();
        Map<UUID, String> result = new HashMap<>();
        List<UUID> missing = new ArrayList<>();

        //  lookup in cache ? add to 'result' if present : add to 'missing' if not
        for (UUID countryId : new LinkedHashSet<>(countryIds)) {
            Cached c = cache.get(countryId);
            if (c != null && c.expires().isAfter(now)) {
                result.put(countryId, c.name());
            } else {
                missing.add(countryId);
            }
        }
        //  lookup 'missing' IDs in user-service, cache them & add to 'result'
        if (!missing.isEmpty()) {
            String joinedIds = String.join(",", missing.stream().map(UUID::toString).toList());
            List<Country> foundCountries = call(() -> unwrap(client.lookup(joinedIds)));
            Instant expires = now.plus(properties.countryCacheTtl());
            for (Country c : foundCountries) {
                result.put(c.countryId(), c.name());
                cache.put(c.countryId(), new Cached(c.name(), expires));
            }
        }
        return result;
    }


    /**
     * Unwrap country envelope (check the country response from the user-service & provide data safely)
     */
    private <T> T unwrap(Envelope<T> env) {
        //  throw if response fails
        if (env == null || !env.success() || env.data() == null) {
            throw new CatalogException(ErrorCode.COUNTRY_SERVICE_UNAVAILABLE, "Countries are temporarily unavailable. Please try again.");
        }
        return env.data();
    }


    /**
     * Execute supplier action (with error handling)
     */
    private <T> T call(Supplier<T> action) {
        try {
            return action.get();
        } catch (CatalogException ex) {
            throw ex;
        } catch (FeignException.BadRequest ex) {
            throw CatalogException.invalid("country", "Invalid country.");
        } catch (RuntimeException ex) {
            log.error("user-service country call failed", ex);
            throw new CatalogException(ErrorCode.COUNTRY_SERVICE_UNAVAILABLE, "Countries are temporarily unavailable. Please try again.", ex);
        }
    }


    //  ----------------------------------------------------------- DTOs

    private record Cached(String name, Instant expires) {
    }
}
