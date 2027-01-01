// Copyright (c) 2027 Automatio OÜ
// SPDX-License-Identifier: MIT

package ai.automatio.gephi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ai.automatio.gephi.AutomatioClient.Reply;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class AutomatioClientTest {

    @Test
    void readsTheStateOfAJob() {
        assertEquals(
                new Reply.Running("j1"),
                AutomatioClient.parse(202, "{\"jobId\":\"j1\",\"status\":\"running\"}"));
        assertEquals(
                new Reply.Done("j1", "Text", 14),
                AutomatioClient.parse(
                        200,
                        "{\"jobId\":\"j1\",\"status\":\"completed\",\"result\":\"Text\",\"creditsSpent\":14}"));
        assertEquals(
                new Reply.Done("j1", "Withheld because", 0),
                AutomatioClient.parse(
                        200,
                        "{\"jobId\":\"j1\",\"status\":\"completed\",\"result\":null,\"resultWithheld\":\"Withheld"
                                + " because\"}"));
        assertEquals(
                new Reply.Failed("The agent stopped: cancelled"),
                AutomatioClient.parse(200, "{\"jobId\":\"j1\",\"status\":\"cancelled\"}"));
    }

    @ParameterizedTest
    @ValueSource(ints = {400, 401, 402, 403, 404})
    void endsWhenTheServerRefuses(int status) {
        assertInstanceOf(Reply.Failed.class, AutomatioClient.parse(status, "{}"));
    }

    @ParameterizedTest
    @ValueSource(ints = {302, 429, 500, 503})
    void triesAgainWhenNothingIsDecided(int status) {
        assertInstanceOf(Reply.Later.class, AutomatioClient.parse(status, "{}"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "<html>Sign in to the network</html>", "[]", "{\"jobId\":1", "{}"})
    void triesAgainWhenTheAnswerIsNotOurs(String body) {
        Reply reply = AutomatioClient.parse(200, body);

        assertTrue(reply instanceof Reply.Later, body);
    }
}
