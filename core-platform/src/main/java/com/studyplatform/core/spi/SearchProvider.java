package com.studyplatform.core.spi;

import java.util.List;
import java.util.UUID;

/**
 * One module's contribution to global search.
 *
 * <p>Search is the one feature that genuinely spans every module, and the obvious
 * implementation — a service that queries each feature's repositories — is exactly the
 * dependency the module boundaries exist to prevent. So it inverts: the kernel declares
 * what a searchable module must be able to answer, each module implements it over its
 * own data, and {@code SearchService} collects the implementations without knowing what
 * any of them are.
 *
 * <p>The consequence worth naming: adding a searchable module means adding an adapter in
 * that module and nothing else. No registry to update, no switch to extend, and no way
 * for search to grow a dependency on a feature.
 *
 * <p><b>Every implementation must scope its results to {@code userId}.</b> There is no
 * filtering above this: whatever a provider returns is what the caller sees. A provider
 * that searches rows the user cannot otherwise read turns search into a way to read
 * them.
 */
public interface SearchProvider {

    /**
     * What this provider searches, for grouping results and for the client's filter
     * chips. Lower-case, stable, and used as a wire value — renaming one is a breaking
     * change.
     */
    String kind();

    /**
     * Matches for {@code query}, most relevant first, at most {@code limit} of them.
     *
     * <p>Called on every search, so it must be cheap. Implementations should push the
     * match into the database rather than loading rows to filter in memory.
     *
     * @param query already trimmed and non-blank; case-insensitive matching is expected
     * @param limit hard cap — returning more is a bug, not a courtesy
     */
    List<SearchHit> search(UUID userId, String query, int limit);

    /**
     * One result, in terms the kernel defines rather than any module's DTO.
     *
     * @param kind     which provider produced this, matching {@link #kind()}
     * @param id       the record's id, for the client to open it
     * @param title    what to show as the result's heading
     * @param snippet  a short piece of surrounding context, or null when there is none
     * @param route    where the clients should navigate, as a path they both understand
     *                 (for example {@code /guides/<id>}). A path rather than a URL: the
     *                 web and the app render it differently and neither should be
     *                 parsing a scheme out of it.
     * @param score    higher is more relevant; only compared against hits from the same
     *                 search, never stored or shown
     */
    record SearchHit(
            String kind,
            UUID id,
            String title,
            String snippet,
            String route,
            int score) {
    }
}
