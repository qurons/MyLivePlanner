package uz.mylive.planner.ai.application;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Calls Claude through Spring AI. Active only when a real ANTHROPIC_API_KEY is configured;
 * otherwise {@link #enabled()} is false and features use their non-AI fallback.
 */
@Component
public class SpringAiLlmClient implements LlmClient {

    private final ChatClient chatClient;
    private final boolean enabled;

    public SpringAiLlmClient(ObjectProvider<ChatClient.Builder> builderProvider,
                             @Value("${spring.ai.anthropic.api-key:disabled-dev-key}") String apiKey) {
        ChatClient.Builder builder = builderProvider.getIfAvailable();
        this.chatClient = builder != null ? builder.build() : null;
        this.enabled = chatClient != null && isRealKey(apiKey);
    }

    /** Placeholders ("disabled", "disabled-dev-key", blank) mean no key: features use their fallback. */
    static boolean isRealKey(String apiKey) {
        return apiKey != null && !apiKey.isBlank() && !apiKey.startsWith("disabled");
    }

    public boolean enabled() {
        return enabled;
    }

    @Override
    public LlmReply call(String model, String system, String user, Object tools, int maxTokens) {
        if (!enabled) throw new IllegalStateException("LLM is not configured");
        ChatClient.ChatClientRequestSpec spec = chatClient.prompt()
                .options(ChatOptions.builder().model(model).maxTokens(maxTokens))
                .system(system)
                .user(user);
        if (tools != null) spec = spec.tools(tools);
        ChatResponse response = spec.call().chatResponse();
        String text = response == null || response.getResult() == null ? null : response.getResult().getOutput().getText();
        Usage usage = response == null ? null : response.getMetadata().getUsage();
        int in = usage == null || usage.getPromptTokens() == null ? 0 : usage.getPromptTokens();
        int out = usage == null || usage.getCompletionTokens() == null ? 0 : usage.getCompletionTokens();
        return new LlmReply(text, in, out);
    }
}
