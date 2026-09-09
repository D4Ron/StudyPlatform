package com.studyplatform.core.spi;

/**
 * The small decisions every {@link SearchProvider} would otherwise make differently.
 *
 * <p>In the kernel rather than in whichever module implemented search first: an adapter
 * borrowing these from a peer module would be exactly the feature-to-feature dependency
 * the boundaries forbid. More practically, results only feel coherent if every module
 * ranks and truncates the same way.
 */
public final class SearchTerms {

    /** The escape character declared by every search query's {@code ESCAPE} clause. */
    public static final char ESCAPE = '!';

    private SearchTerms() {
    }

    /**
     * A user's query as a {@code LIKE} pattern.
     *
     * <p>Wildcards are escaped, so searching for "100%" looks for that text rather than
     * matching every row. The queries that consume this must declare
     * {@code ESCAPE '!'} — without it the escape characters are matched literally and
     * the pattern quietly stops working.
     */
    public static String like(String query) {
        String escaped = query.toLowerCase()
                // The escape character itself first, or it would double-escape the
                // sequences introduced below.
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
        return "%" + escaped + "%";
    }

    /**
     * How well a title answers the query. Higher is better; only meaningful relative to
     * other hits in the same search.
     *
     * <p>Title matches rank above body matches because someone searching
     * "photosynthesis" almost always wants the guide called that, not the twelve that
     * mention it in passing. A match found only in the body still scores something, so
     * it appears — below the titles.
     */
    public static int score(String title, String query) {
        if (title == null || title.isBlank()) {
            return 10;
        }
        String t = title.toLowerCase();
        String q = query.toLowerCase();
        if (t.equals(q)) {
            return 100;
        }
        if (t.startsWith(q)) {
            return 80;
        }
        if (t.contains(q)) {
            return 60;
        }
        // Matched somewhere other than the title.
        return 20;
    }

    /**
     * A short piece of text around the match, for context under the title.
     *
     * <p>Returns the opening of the text when the term is not in the body — which
     * happens whenever the title is what matched, and is more useful than showing
     * nothing.
     */
    public static String snippet(String content, String query) {
        if (content == null || content.isBlank()) {
            return null;
        }
        String flat = content.replaceAll("\\s+", " ").trim();
        int at = flat.toLowerCase().indexOf(query.toLowerCase());

        if (at < 0) {
            return flat.length() <= 140 ? flat : flat.substring(0, 140) + "…";
        }

        int from = Math.max(0, at - 50);
        int to = Math.min(flat.length(), at + query.length() + 90);
        return (from > 0 ? "…" : "") + flat.substring(from, to) + (to < flat.length() ? "…" : "");
    }
}
