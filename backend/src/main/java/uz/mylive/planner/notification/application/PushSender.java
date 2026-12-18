package uz.mylive.planner.notification.application;

import java.util.Map;

/** Delivers one notification to one device. */
public interface PushSender {

    enum Result { SENT, UNREGISTERED, FAILED }

    /** False until a provider key is configured; jobs then wait instead of failing. */
    boolean isConfigured();

    Result send(String deviceToken, String title, String body, Map<String, String> data);
}
