/*
 * Copyright 2026 Matt Artz
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.gephi.plugins.mcp.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import org.gephi.graph.api.Graph;
import org.gephi.graph.api.GraphController;
import org.gephi.graph.api.GraphModel;
import org.gephi.project.api.ProjectController;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.openide.util.Lookup;

/**
 * What the API tests share: one server on a free port for the class, a client that sends a
 * request over a real connection, and the small network most tests start from.
 */
abstract class ApiTestBase {

    private static GephiAPIServer server;
    private static int port;

    @BeforeAll
    static void startServer() throws Exception {
        server = new GephiAPIServer(0);
        server.startServer();
        port = server.getListeningPort();
    }

    @AfterAll
    static void stopServer() {
        server.stop();
    }

    /** A reply: its status code and its JSON body. */
    static final class Reply {
        final int status;
        final JsonObject json;

        Reply(int status, JsonObject json) {
            this.status = status;
            this.json = json;
        }

        @Override
        public String toString() {
            return status + " " + json;
        }
    }

    /** Sends a request; {@code body} is JSON written with single quotes, or null for none. */
    static Reply call(String method, String path, String body) throws Exception {
        StringBuilder r = new StringBuilder(method + " " + path + " HTTP/1.1\r\nHost: 127.0.0.1\r\n");
        byte[] bytes = body == null ? new byte[0] : body.replace('\'', '"').getBytes(StandardCharsets.UTF_8);
        if (body != null) {
            r.append("Content-Type: application/json; charset=utf-8\r\n")
                .append("Content-Length: ").append(bytes.length).append("\r\n");
        }
        r.append("Connection: close\r\n\r\n");
        try (Socket s = new Socket("127.0.0.1", port)) {
            s.setSoTimeout(60_000);
            OutputStream out = s.getOutputStream();
            out.write(r.toString().getBytes(StandardCharsets.UTF_8));
            out.write(bytes);
            out.flush();
            InputStream in = s.getInputStream();
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            int n;
            while ((n = in.read(b)) > 0) {
                buf.write(b, 0, n);
            }
            String response = new String(buf.toByteArray(), StandardCharsets.UTF_8);
            int status = Integer.parseInt(response.split(" ", 3)[1]);
            String json = response.substring(response.indexOf("\r\n\r\n") + 4);
            return new Reply(status, JsonParser.parseString(json).getAsJsonObject());
        }
    }

    static Reply get(String path) throws Exception {
        return call("GET", path, null);
    }

    static Reply post(String path, String body) throws Exception {
        return call("POST", path, body);
    }

    /** The body of a request that must have succeeded. */
    static JsonObject ok(Reply r) {
        assertEquals(200, r.status, r.toString());
        assertTrue(r.json.get("success").getAsBoolean(), r.toString());
        return r.json;
    }

    /** The error text of a request the tool refused: status 400, success false, a non-empty error. */
    static String refused(Reply r) {
        assertEquals(400, r.status, r.toString());
        return errorOf(r);
    }

    /** The error text of a request whose values could not be read: status 500, saying so. */
    static String unreadable(Reply r) {
        assertEquals(500, r.status, r.toString());
        String error = errorOf(r);
        assertTrue(error.contains("wrong type"), error);
        return error;
    }

    private static String errorOf(Reply r) {
        assertFalse(r.json.get("success").getAsBoolean(), r.toString());
        assertTrue(r.json.has("error") && !r.json.get("error").isJsonNull(), "no error text: " + r);
        String error = r.json.get("error").getAsString();
        assertFalse(error.isBlank(), r.toString());
        return error;
    }

    static ProjectController projects() {
        return Lookup.getDefault().lookup(ProjectController.class);
    }

    static GraphModel model() {
        return Lookup.getDefault().lookup(GraphController.class).getGraphModel();
    }

    static Graph graph() {
        return model().getGraph();
    }

    /** A path as a JSON string, for a request body. */
    static String quoted(Path p) {
        JsonArray a = new JsonArray();
        a.add(p.toString());
        return a.get(0).toString();
    }

    /** Leaves Gephi with no project open. */
    static void noProject() {
        projects().closeCurrentProject();
    }

    /**
     * A fresh project holding a triangle a-b-c with d hanging off c, and e alone. Each node has
     * a group (x or y) and a score (1 to 5); the four undirected edges weigh 1 to 4.
     */
    static void network() throws Exception {
        ProjectController pc = projects();
        pc.closeCurrentProject();
        pc.newProject();
        ok(post("/graph/nodes/add", "{'nodes': ["
            + "{'id': 'a', 'label': 'Ada Fennimore', 'attributes': {'group': 'x', 'score': 1}},"
            + "{'id': 'b', 'attributes': {'group': 'x', 'score': 2}},"
            + "{'id': 'c', 'attributes': {'group': 'y', 'score': 3}},"
            + "{'id': 'd', 'attributes': {'group': 'y', 'score': 4}},"
            + "{'id': 'e', 'attributes': {'group': 'x', 'score': 5}}]}"));
        ok(post("/graph/edges/add", "{'edges': ["
            + "{'source': 'a', 'target': 'b', 'directed': false, 'weight': 1},"
            + "{'source': 'b', 'target': 'c', 'directed': false, 'weight': 2},"
            + "{'source': 'c', 'target': 'a', 'directed': false, 'weight': 3},"
            + "{'source': 'c', 'target': 'd', 'directed': false, 'weight': 4}]}"));
    }
}
