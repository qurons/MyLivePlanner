package uz.mylive.planner.ai.application;

/** One model call. Implementations report the real token counts the provider billed. */
public interface LlmClient {

    record LlmReply(String text, int tokensIn, int tokensOut) {}

    /**
     * @param tools tool objects the model may call (scoped to the user), or null for none
     */
    LlmReply call(String model, String system, String user, Object tools, int maxTokens);
}
