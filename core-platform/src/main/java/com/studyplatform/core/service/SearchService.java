package com.studyplatform.core.service;

import com.studyplatform.core.spi.SearchProvider;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Global search, assembled from whatever modules are on the classpath.
 *
 * <p>The providers arrive by injection, so this class names no feature and gains no
 * dependency on one. Disabling a module removes its results and nothing else — which is
 * the same property the per-module feature flags rely on.
 */
@Service
@Slf4j
public class SearchService {

    /** Shortest query worth running. One character matches most of the database. */
    private static final int MIN_QUERY_LENGTH = 2;

    /** Per provider, before merging. Stops one module's results crowding out the rest. */
    private static final int PER_PROVIDER_LIMIT = 10;

    private final List<SearchProvider> providers;

    public SearchService(List<SearchProvider> providers) {
        this.providers = providers;
        log.info("Search covers: {}",
                providers.stream().map(SearchProvider::kind).sorted().toList());
    }

    /**
     * Searches every module and merges the results.
     *
     * <p>A provider that fails is logged and skipped rather than failing the search. One
     * module's bad query should cost the user that module's results, not all of them —
     * and a search box that returns nothing is indistinguishable from one that found
     * nothing, which is the worse outcome to be wrong about.
     *
     * @param kinds when non-empty, only these providers run — the client's filter chips
     */
    public SearchResults search(UUID userId, String rawQuery, List<String> kinds, int limit) {
        String query = rawQuery == null ? "" : rawQuery.trim();
        if (query.length() < MIN_QUERY_LENGTH) {
            return new SearchResults(query, List.of(), Map.of());
        }

        List<SearchProvider.SearchHit> hits = new ArrayList<>();
        for (SearchProvider provider : providers) {
            if (!kinds.isEmpty() && !kinds.contains(provider.kind())) {
                continue;
            }
            try {
                List<SearchProvider.SearchHit> found =
                        provider.search(userId, query, PER_PROVIDER_LIMIT);
                if (found != null) {
                    // Trimmed here as well as asked for in the contract: a provider that
                    // ignores the limit should not be able to skew the merged ranking.
                    hits.addAll(found.stream().limit(PER_PROVIDER_LIMIT).toList());
                }
            } catch (Exception e) {
                log.warn("Search provider '{}' failed: {}", provider.kind(), e.getMessage());
            }
        }

        Map<String, Long> countsByKind = hits.stream()
                .collect(Collectors.groupingBy(
                        SearchProvider.SearchHit::kind, Collectors.counting()));

        List<SearchProvider.SearchHit> ranked = hits.stream()
                .sorted(Comparator
                        .comparingInt(SearchProvider.SearchHit::score).reversed()
                        // Ties broken by title so repeating a search gives the same
                        // order. Without this the order follows provider iteration and
                        // shifts for no reason the user can see.
                        .thenComparing(h -> h.title() == null ? "" : h.title()))
                .limit(limit)
                .toList();

        return new SearchResults(query, ranked, countsByKind);
    }

    /** Which kinds this deployment can search, for the client's filter chips. */
    public List<String> availableKinds() {
        return providers.stream().map(SearchProvider::kind).sorted().toList();
    }

    /**
     * @param countsByKind totals before the overall limit was applied, so "12 notes"
     *                     stays true even when only three of them fit on screen
     */
    public record SearchResults(
            String query,
            List<SearchProvider.SearchHit> hits,
            Map<String, Long> countsByKind) {
    }
}
