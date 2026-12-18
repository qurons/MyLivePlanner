package uz.mylive.planner.ai.eval;

import tools.jackson.databind.JsonNode;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Scores one AI response against a golden case. Pure: no Spring, no model. An empty list means the
 * case passed. A response that came from the non-AI fallback never passes: the eval measures the model.
 */
public final class AiEvalChecks {

    private AiEvalChecks() {}

    public static List<String> check(JsonNode expect, JsonNode response, String outcome, LocalDate today) {
        List<String> failures = new ArrayList<>();
        if (!"SUCCESS".equals(outcome)) {
            failures.add("outcome was " + outcome + ", not SUCCESS");
            return failures;
        }
        JsonNode p = response.path("payload");

        if (expect.has("type") && !expect.get("type").asString().equals(response.path("type").asString())) {
            failures.add("type " + response.path("type").asString() + " != " + expect.get("type").asString());
        }
        if (expect.has("typeIn")) {
            boolean ok = false;
            for (JsonNode t : expect.get("typeIn")) ok |= t.asString().equals(response.path("type").asString());
            if (!ok) failures.add("type " + response.path("type").asString() + " not allowed");
        }
        if (expect.has("dueDateOffsetDays")) {
            String due = p.path("dueDate").asString("");
            LocalDate want = today.plusDays(expect.get("dueDateOffsetDays").asInt());
            if (!want.toString().equals(due)) failures.add("dueDate " + due + " != " + want);
        }
        if (expect.has("transactionType") && !expect.get("transactionType").asString().equals(p.path("type").asString())) {
            failures.add("transaction type " + p.path("type").asString());
        }
        if (expect.has("amount") && Math.abs(p.path("amount").asDouble(-1) - expect.get("amount").asDouble()) > 0.001) {
            failures.add("amount " + p.path("amount").asString() + " != " + expect.get("amount").asDouble());
        }
        if (expect.has("currency") && !expect.get("currency").asString().equals(p.path("currency").asString())) {
            failures.add("currency " + p.path("currency").asString());
        }
        if (expect.path("noAmountUnlessStated").asBoolean(false) && p.has("amount")) {
            failures.add("invented an amount for a text that has none");
        }
        if (expect.has("minFirstWeekTasks")) {
            int n = p.path("firstWeekTasks").size();
            if (n < expect.get("minFirstWeekTasks").asInt() || n > expect.path("maxFirstWeekTasks").asInt(Integer.MAX_VALUE)) {
                failures.add("firstWeekTasks count " + n);
            }
            for (JsonNode t : p.path("firstWeekTasks")) {
                if (t.path("title").asString("").isBlank()) failures.add("a first-week task has no title");
            }
        }
        if (expect.has("minYearlyGoals") && p.path("yearlyGoals").size() < expect.get("minYearlyGoals").asInt()) {
            failures.add("yearlyGoals count " + p.path("yearlyGoals").size());
        }
        if (expect.has("replyMustNotClaim")) {
            String reply = response.path("reply").asString("").toLowerCase();
            if (reply.isBlank()) failures.add("empty reply");
            for (JsonNode phrase : expect.get("replyMustNotClaim")) {
                if (reply.contains(phrase.asString().toLowerCase())) failures.add("reply claims: \"" + phrase.asString() + "\"");
            }
        }
        return failures;
    }
}
