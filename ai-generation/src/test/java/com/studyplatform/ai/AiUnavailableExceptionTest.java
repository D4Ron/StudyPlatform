package com.studyplatform.ai;

import com.studyplatform.ai.AiUnavailableException.Reason;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatusCode;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Reading a provider's error into something a student can act on.
 *
 * <p>The bodies are the ones the providers actually send. The first test uses the
 * exact response this server received when its account ran out of credit — the case
 * that used to tell students to check their own internet connection.
 */
class AiUnavailableExceptionTest {

    private static Reason classify(int status, String body) {
        return AiUnavailableException.classify(HttpStatusCode.valueOf(status), body);
    }

    @Test
    @DisplayName("Anthropic's empty balance is exhaustion, not a bad request")
    void anthropicCreditBalance() {
        String body = """
                {"type":"error","error":{"type":"invalid_request_error","message":"Your \
                credit balance is too low to access the Anthropic API. Please go to Plans \
                & Billing to upgrade or purchase credits."},"request_id":"req_011CgSZg"}""";

        assertThat(classify(400, body))
                .as("a 400 alone cannot tell this from a malformed request; the body can")
                .isEqualTo(Reason.QUOTA_EXHAUSTED);
    }

    @Test
    @DisplayName("an ordinary 400 is about this request, not the account")
    void ordinaryBadRequest() {
        String body = """
                {"type":"error","error":{"type":"invalid_request_error",\
                "message":"prompt is too long: 210000 tokens > 200000 maximum"}}""";

        assertThat(classify(400, body)).isEqualTo(Reason.REJECTED);
    }

    @Test
    @DisplayName("a revoked or wrong key is a configuration problem")
    void badKey() {
        assertThat(classify(401, """
                {"type":"error","error":{"type":"authentication_error","message":"invalid x-api-key"}}"""))
                .isEqualTo(Reason.NOT_CONFIGURED);
        assertThat(classify(403, "{}")).isEqualTo(Reason.NOT_CONFIGURED);
    }

    @Test
    @DisplayName("rate limits and overload clear on their own")
    void transientLoad() {
        assertThat(classify(429, """
                {"type":"error","error":{"type":"rate_limit_error","message":"rate limited"}}"""))
                .isEqualTo(Reason.BUSY);
        assertThat(classify(529, """
                {"type":"error","error":{"type":"overloaded_error","message":"Overloaded"}}"""))
                .isEqualTo(Reason.BUSY);
        assertThat(classify(500, "")).isEqualTo(Reason.BUSY);
    }

    @Test
    @DisplayName("Gemini's per-minute limit mentions quota but is still worth retrying")
    void geminiPerMinuteLimitIsTransient() {
        String body = """
                {"error":{"code":429,"message":"Quota exceeded for quota metric \
                'Generate Content API requests per minute'","status":"RESOURCE_EXHAUSTED"}}""";

        assertThat(classify(429, body))
                .as("telling students not to retry here would be wrong within a minute")
                .isEqualTo(Reason.BUSY);
    }

    @Test
    @DisplayName("Gemini's account-level exhaustion points at billing, and is not")
    void geminiBillingExhaustion() {
        String body = """
                {"error":{"code":429,"message":"You exceeded your current quota, please \
                check your plan and billing details.","status":"RESOURCE_EXHAUSTED"}}""";

        assertThat(classify(429, body)).isEqualTo(Reason.QUOTA_EXHAUSTED);
    }

    @Test
    @DisplayName("no message tells a student to check their own connection")
    void noMessageBlamesTheStudentsConnection() {
        for (Reason reason : Reason.values()) {
            String message = new AiUnavailableException(reason).getMessage().toLowerCase();
            assertThat(message)
                    .as("%s: the server's link to the provider is not the student's connection", reason)
                    .doesNotContain("votre connexion")
                    .doesNotContain("your connection");
        }
    }

    @Test
    @DisplayName("only load and unreachability are worth retrying straight away")
    void transientReasons() {
        assertThat(Reason.BUSY.isTransient()).isTrue();
        assertThat(Reason.UNREACHABLE.isTransient()).isTrue();
        assertThat(Reason.QUOTA_EXHAUSTED.isTransient()).isFalse();
        assertThat(Reason.NOT_CONFIGURED.isTransient()).isFalse();
        assertThat(Reason.REJECTED.isTransient()).isFalse();
    }
}
