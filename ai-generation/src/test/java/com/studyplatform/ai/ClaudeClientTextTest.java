package com.studyplatform.ai;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ClaudeClientTextTest {

    private static ClaudeClient.ContentBlock block(String type, String text) {
        ClaudeClient.ContentBlock b = new ClaudeClient.ContentBlock();
        b.setType(type);
        b.setText(text);
        return b;
    }

    @Test
    @DisplayName("a reply that opens with a thinking block still yields its text")
    void skipsThinking() {
        ClaudeClient.ClaudeResponse r = new ClaudeClient.ClaudeResponse();
        r.setContent(List.of(block("thinking", null), block("text", "{\"title\":"), block("text", "\"Guide\"}")));

        assertThat(ClaudeClient.textOf(r)).isEqualTo("{\"title\":\"Guide\"}");
    }

    @Test
    @DisplayName("a reply with no text block yields nothing rather than failing")
    void noText() {
        ClaudeClient.ClaudeResponse r = new ClaudeClient.ClaudeResponse();
        r.setContent(List.of(block("thinking", null)));

        assertThat(ClaudeClient.textOf(r)).isEmpty();
    }
}
