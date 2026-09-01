package com.studyplatform.tournaments.code;

import java.util.List;

/**
 * Runs code an entrant wrote, against test cases an author wrote.
 *
 * <p>This is the only place in the platform that executes untrusted input, so the
 * contract is deliberately small and the implementation is deliberately not ours.
 * Sandboxing is a security-research problem — process isolation, memory and CPU and
 * wall-clock ceilings, no network, no filesystem escape, a cap on spawned processes —
 * and a hand-rolled attempt would be wrong in ways that are hard to see and expensive
 * to discover. The port exists so the backing service can be swapped, or self-hosted,
 * without touching tournament logic.
 *
 * <p>Execution is <b>disabled by default</b>. A deployment must opt in, and until it
 * does, code-challenge questions are accepted and left for review rather than run.
 */
public interface CodeRunner {

    /** Whether execution is available and switched on. */
    boolean isEnabled();

    /**
     * Compiles and runs {@code source} once per test case.
     *
     * <p>Implementations must never propagate a failure of the underlying service as a
     * pass. A runner that is down produces an errored {@link Result}, never a green one.
     */
    Result run(String language, String source, List<TestCase> testCases);

    /**
     * @param input    fed to the program on stdin
     * @param expected trimmed and compared against stdout
     */
    record TestCase(String input, String expected) {}

    /**
     * @param passed  how many test cases produced the expected output
     * @param total   how many were attempted
     * @param output  combined stdout/stderr, for showing the entrant what happened
     * @param error   set when the run could not be completed at all
     */
    record Result(int passed, int total, String output, String error) {

        public boolean isError() {
            return error != null;
        }

        public boolean allPassed() {
            return !isError() && total > 0 && passed == total;
        }

        public static Result errored(String message) {
            return new Result(0, 0, "", message);
        }
    }
}
