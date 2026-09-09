package com.studyplatform.core.controller;

import com.studyplatform.core.security.CurrentUser;
import com.studyplatform.core.security.UserPrincipal;
import com.studyplatform.core.service.SearchService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/search")
@RequiredArgsConstructor
public class SearchController {

    /** Enough to fill a screen and scroll a little. Past this, refine the query. */
    private static final int MAX_RESULTS = 40;

    private final SearchService searchService;

    /**
     * Searches everything the caller can see.
     *
     * <p>Results are scoped per provider, never here — see {@code SearchProvider}. This
     * endpoint requires a session for the same reason: there is no anonymous search,
     * because there is no anonymous view of anyone's notes or guides.
     *
     * @param kind repeatable filter, e.g. {@code ?kind=note&kind=guide}. Absent means all.
     */
    @GetMapping
    public ResponseEntity<Map<String, Object>> search(
            @CurrentUser UserPrincipal principal,
            @RequestParam("q") String query,
            @RequestParam(value = "kind", required = false) List<String> kind,
            @RequestParam(value = "limit", required = false) Integer limit) {

        int cap = limit == null ? MAX_RESULTS : Math.min(Math.max(limit, 1), MAX_RESULTS);

        SearchService.SearchResults results = searchService.search(
                principal.getId(), query, kind == null ? List.of() : kind, cap);

        return ResponseEntity.ok(Map.of(
                "query", results.query(),
                "hits", results.hits(),
                "countsByKind", results.countsByKind()));
    }

    /** What this deployment can search. Lets a client draw filters it knows will work. */
    @GetMapping("/kinds")
    public ResponseEntity<List<String>> kinds() {
        return ResponseEntity.ok(searchService.availableKinds());
    }
}
