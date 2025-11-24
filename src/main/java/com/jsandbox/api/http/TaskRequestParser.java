package com.jsandbox.api.http;

import com.jsandbox.model.EntryType;
import com.jsandbox.model.LogMode;
import com.jsandbox.model.TaskRequest;
import com.jsandbox.model.TaskType;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Minimal JSON parser for TaskRequest to avoid external dependencies.
 * Expects a flat JSON object with quoted string fields and numeric weight/timeoutMs.
 */
public final class TaskRequestParser {
    private static final Pattern STRING_FIELD = Pattern.compile("\"%s\"\\s*:\\s*\"((?:\\\\.|[^\\\\\"])*)\"");
    private static final Pattern NUMBER_FIELD = Pattern.compile("\"%s\"\\s*:\\s*(\\d+)");

    public TaskRequest parse(String body) {
        String taskId = extractString(body, "taskId");
        String typeRaw = extractString(body, "type");
        String content = extractString(body, "content");
        String entryMethod = extractString(body, "entryMethod");
        String entryTypeRaw = extractString(body, "entryType");
        String logModeRaw = extractString(body, "logMode");
        Integer timeoutMs = extractInt(body, "timeoutMs");
        Integer weight = extractInt(body, "weight");
        List<String> entryArgs = extractArray(body, "entryArgs");

        TaskType type = typeRaw == null ? TaskType.JAVA_SOURCE : TaskType.valueOf(typeRaw);
        EntryType entryType = entryTypeRaw == null ? EntryType.MAIN_METHOD : EntryType.valueOf(entryTypeRaw);
        LogMode logMode = logModeRaw == null ? LogMode.STREAM : LogMode.valueOf(logModeRaw);

        TaskRequest.Builder builder = TaskRequest.builder()
                .taskId(taskId == null ? generateId() : taskId)
                .type(type)
                .content(content == null ? "" : content)
                .entryMethod(entryMethod == null ? "main" : entryMethod)
                .entryType(entryType)
                .logMode(logMode)
                .entryArgs(entryArgs);
        if (timeoutMs != null) {
            builder.timeoutMs(timeoutMs);
        }
        if (weight != null) {
            builder.weight(weight);
        }
        return builder.build();
    }

    private String extractString(String body, String key) {
        Pattern p = Pattern.compile(String.format(STRING_FIELD.pattern(), key));
        Matcher m = p.matcher(body);
        return m.find() ? unescape(m.group(1)) : null;
    }

    private Integer extractInt(String body, String key) {
        Pattern p = Pattern.compile(String.format(NUMBER_FIELD.pattern(), key));
        Matcher m = p.matcher(body);
        return m.find() ? Integer.parseInt(m.group(1)) : null;
    }

    private List<String> extractArray(String body, String key) {
        Pattern p = Pattern.compile("\"" + key + "\"\\s*:\\s*\\[(.*?)\\]");
        Matcher m = p.matcher(body);
        if (!m.find()) {
            return List.of();
        }
        String inside = m.group(1).trim();
        if (inside.isEmpty()) {
            return List.of();
        }
        String[] parts = inside.split(",");
        List<String> values = new ArrayList<>();
        for (String part : parts) {
            String trimmed = part.trim();
            if (trimmed.startsWith("\"") && trimmed.endsWith("\"") && trimmed.length() >= 2) {
                values.add(trimmed.substring(1, trimmed.length() - 1));
            }
        }
        return values;
    }

    private String unescape(String input) {
        return input.replace("\\\"", "\"")
                .replace("\\n", "\n")
                .replace("\\t", "\t")
                .replace("\\\\", "\\");
    }

    private String generateId() {
        return "task-" + System.nanoTime();
    }
}
