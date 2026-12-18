package uz.mylive.planner.ai.application;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SpringAiLlmClientKeyTest {
    @Test
    void placeholdersAreNotKeys() {
        assertThat(SpringAiLlmClient.isRealKey("disabled")).isFalse();
        assertThat(SpringAiLlmClient.isRealKey("disabled-dev-key")).isFalse();
        assertThat(SpringAiLlmClient.isRealKey(" ")).isFalse();
        assertThat(SpringAiLlmClient.isRealKey(null)).isFalse();
        assertThat(SpringAiLlmClient.isRealKey("sk-ant-example")).isTrue();
    }
}
