package com.studyplatform.tournaments.code;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.*;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Runs code through <a href="https://github.com/engineer-man/piston">Piston</a>.
 *
 * <p>Piston is a general-purpose sandboxed execution engine: each run happens in an
 * isolated container with its own CPU, memory, process-count and wall-clock limits and
 * no network. Using it rather than building an equivalent is a deliberate call — the
 * failure modes of a homemade sandbox are silent and severe, and this is the one part
 * of the platform where being wrong means running an attacker's code on our
 * infrastructure.
 *
 * <p>Point {@code app.code-runner.url} at a self-hosted instance for anything beyond
 * light use: the public endpoint is rate-limited and shared, and hosting it yourself
 * also keeps entrants' submissions off a third party.
 */
@Slf4j
public class PistonCodeRunner implements CodeRunner {

    /**
     * Piston needs an exact runtime version. These track its published runtimes; a
     * version it does not recognise is rejected outright rather than guessed at.
     */
    private static final Map<String, String> VERSIONS = Map.of(
            "java", "15.0.2",
            "python", "3.10.0",
            "javascript", "18.15.0",
            "c++", "10.2.0",
            "cpp", "10.2.0");

    private final RestTemplate restTemplate;
    private final String baseUrl;
    private final int runTimeoutMillis;
    private final int maxTestCases;

    public PistonCodeRunner(String baseUrl, int runTimeoutMillis, int maxTestCases,
                            Duration httpTimeout) {
        this.baseUrl = baseUrl;
        this.runTimeoutMillis = runTimeoutMillis;
        this.maxTestCases = maxTestCases;

        var factory = new org.springframework.http.client.SimpleClientHttpRequestFactory();
        factory.setConnectTimeout((int) httpTimeout.toMillis());
        factory.setReadTimeout((int) httpTimeout.toMillis());
        this.restTemplate = new RestTemplate(factory);
    }

    @Override
    public boolean isEnabled() {
        return true;
    }

    @Override
    public Result run(String language, String source, List<TestCase> testCases) {
        String version = VERSIONS.get(language == null ? "" : language.toLowerCase());
        if (version == null) {
            return Result.errored("Unsupported language: " + language);
        }
        if (testCases == null || testCases.isEmpty()) {
            return Result.errored("This question has no test cases to run against.");
        }

        // Bounded so one submission cannot occupy the runner indefinitely.
        List<TestCase> cases = testCases.size() > maxTestCases
                ? testCases.subList(0, maxTestCases)
                : testCases;

        int passed = 0;
        StringBuilder output = new StringBuilder();

        for (int i = 0; i < cases.size(); i++) {
            TestCase testCase = cases.get(i);
            ExecuteResponse response;
            try {
                response = execute(language, version, source, testCase.input());
            } catch (RestClientException e) {
                // A runner failure must never read as a pass.
                log.error("Code runner unavailable: {}", e.getMessage());
                return Result.errored("The code runner is unavailable. Please try again.");
            }

            String stdout = response.getRun() == null ? "" : safe(response.getRun().getStdout());
            String stderr = response.getRun() == null ? "" : safe(response.getRun().getStderr());
            boolean ok = stdout.trim().equals(safe(testCase.expected()).trim());
            if (ok) {
                passed++;
            }

            output.append("Test ").append(i + 1).append(ok ? " passed" : " failed");
            if (!ok) {
                output.append(" — expected '").append(safe(testCase.expected()).trim())
                        .append("', got '").append(stdout.trim()).append('\'');
                if (!stderr.isBlank()) {
                    output.append(" (").append(stderr.trim()).append(')');
                }
            }
            output.append('\n');
        }

        return new Result(passed, cases.size(), output.toString(), null);
    }

    private ExecuteResponse execute(String language, String version, String source, String stdin) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        ExecuteRequest request = new ExecuteRequest();
        request.setLanguage(language);
        request.setVersion(version);
        request.setFiles(List.of(new SourceFile(source)));
        request.setStdin(stdin == null ? "" : stdin);
        request.setRunTimeout(runTimeoutMillis);
        request.setCompileTimeout(runTimeoutMillis);

        return restTemplate.exchange(
                baseUrl + "/api/v2/execute",
                HttpMethod.POST,
                new HttpEntity<>(request, headers),
                ExecuteResponse.class).getBody();
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }

    // ── Wire shapes ───────────────────────────────────────────

    @Data
    @JsonInclude(JsonInclude.Include.NON_NULL)
    static class ExecuteRequest {
        private String language;
        private String version;
        private List<SourceFile> files;
        private String stdin;
        private Integer runTimeout;
        private Integer compileTimeout;
    }

    @Data
    static class SourceFile {
        private String content;

        SourceFile() {
        }

        SourceFile(String content) {
            this.content = content;
        }
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    static class ExecuteResponse {
        private RunOutput run;
        private RunOutput compile;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    static class RunOutput {
        private String stdout;
        private String stderr;
        private Integer code;
    }
}
