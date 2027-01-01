// Copyright (c) 2027 Automatio OÜ
// SPDX-License-Identifier: MIT

package ai.automatio.gephi;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.openide.util.NbBundle;

/** Starts a question at automatio.ai and reads its answer, with the proxy settings of Gephi. */
class AutomatioClient {

    sealed interface Reply {

        record Running(String jobId) implements Reply {}

        record Done(String jobId, String answer, int credits) implements Reply {}

        record Failed(String text) implements Reply {}

        /** Nothing is decided yet, the same call can be repeated. */
        record Later(String text) implements Reply {}
    }

    private static final Logger LOGGER = Logger.getLogger(AutomatioClient.class.getName());
    private static final Gson GSON = new Gson();
    private static final String URL = "https://automatio.ai/api/v1/agent";

    /** The server answers a repeated id with the job it already started, so nothing runs twice. */
    Reply start(String key, String id, String goal) {
        return send(URL, key, GSON.toJson(Map.of("goal", goal, "idempotencyKey", id)));
    }

    Reply read(String key, String jobId) {
        return send(URL + "/" + jobId, key, null);
    }

    private Reply send(String url, String key, String body) {
        try {
            HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
            connection.setConnectTimeout(20_000);
            connection.setReadTimeout(60_000);
            connection.setInstanceFollowRedirects(false);
            connection.setUseCaches(false);
            connection.setRequestProperty("Authorization", "Bearer " + key);
            connection.setRequestProperty("Accept", "application/json");
            if (body != null) {
                connection.setRequestMethod("POST");
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                try (OutputStream out = connection.getOutputStream()) {
                    out.write(body.getBytes(StandardCharsets.UTF_8));
                }
            }
            int status = connection.getResponseCode();
            try (InputStream in =
                    status < 400 ? connection.getInputStream() : connection.getErrorStream()) {
                String answer =
                        in == null ? "" : new String(in.readAllBytes(), StandardCharsets.UTF_8);
                return parse(status, answer);
            }
        } catch (IOException e) {
            LOGGER.log(Level.INFO, "Failed to reach automatio.ai: {0}", e.toString());
            return new Reply.Later(message("unreachable"));
        }
    }

    static Reply parse(int status, String body) {
        switch (status) {
            case 401:
                return new Reply.Failed(message("wrongKey"));
            case 402:
                return new Reply.Failed(message("noCredits"));
            case 403:
                return new Reply.Failed(message("noPermission"));
            case 429:
                return new Reply.Later(message("tooMany"));
            default:
                break;
        }
        if (status >= 400 && status < 500) {
            return new Reply.Failed(message("refused", status));
        }
        JsonObject job = status >= 200 && status < 300 ? toJson(body) : null;
        String jobId = job == null ? "" : text(job, "jobId");
        if (jobId.isEmpty()) {
            return new Reply.Later(message("trouble", status));
        }
        String state = text(job, "status");
        switch (state) {
            case "running":
                return new Reply.Running(jobId);
            case "completed":
                String answer = text(job, "result");
                return new Reply.Done(
                        jobId,
                        answer.isEmpty() ? text(job, "resultWithheld") : answer,
                        job.has("creditsSpent") ? job.get("creditsSpent").getAsInt() : 0);
            default:
                String error = text(job, "error");
                return new Reply.Failed(message("stopped", error.isEmpty() ? state : error));
        }
    }

    private static String text(JsonObject job, String name) {
        return job.has(name) && job.get(name).isJsonPrimitive() ? job.get(name).getAsString() : "";
    }

    private static JsonObject toJson(String body) {
        try {
            return GSON.fromJson(body, JsonObject.class);
        } catch (JsonParseException e) {
            return null;
        }
    }

    private static String message(String key, Object... values) {
        return NbBundle.getMessage(AutomatioClient.class, "AutomatioClient." + key, values);
    }
}
