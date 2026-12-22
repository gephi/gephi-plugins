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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.google.gson.JsonObject;
import java.awt.Color;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Node ids written as JSON numbers. The endpoints that take one node have always read them;
 * the ones that take a list must read them the same way.
 */
class ApiNumericIdTest extends ApiTestBase {

    @BeforeEach
    void start() throws Exception {
        projects().closeCurrentProject();
        projects().newProject();
        ok(post("/graph/node/add", "{'id': 7}"));
        ok(post("/graph/node/add", "{'id': 8}"));
    }

    @Test
    void batchNodeAddReadsNumericIdsAndLabels() throws Exception {
        JsonObject r = ok(post("/graph/nodes/add", "{'nodes': [{'id': 9, 'label': 1987}, {'id': 7}]}"));

        assertEquals(1, r.get("added").getAsInt());
        assertEquals(1, r.get("skipped").getAsInt(), "7 is already there under the same id");
        assertNotNull(graph().getNode("9"));
        assertEquals("1987", graph().getNode("9").getLabel());
        assertEquals(3, graph().getNodeCount());
    }

    @Test
    void batchEdgeAddAndRemoveReadNumericEnds() throws Exception {
        JsonObject added = ok(post("/graph/edges/add", "{'edges': [{'source': 7, 'target': 8}]}"));

        assertEquals(1, added.get("added").getAsInt());
        assertEquals(1, graph().getEdgeCount());

        JsonObject removed = ok(post("/graph/edges/remove", "{'edges': [{'source': 7, 'target': 8}]}"));

        assertEquals(1, removed.get("removed").getAsInt());
        assertEquals(0, graph().getEdgeCount());
    }

    @Test
    void batchPositionsAttributesAndColoursReadNumericIds() throws Exception {
        JsonObject positions = ok(post("/graph/nodes/positions", "{'positions': [{'id': 7, 'x': 3, 'y': 4}]}"));
        JsonObject attributes = ok(post("/graph/nodes/attributes",
            "{'updates': [{'id': 8, 'attributes': {'group': 'x'}}]}"));
        JsonObject colours = ok(post("/appearance/nodes/color", "{'nodes': [{'id': 7, 'r': 1, 'g': 2, 'b': 3}]}"));

        assertEquals(1, positions.get("set").getAsInt());
        assertEquals(1, attributes.get("set").getAsInt());
        assertEquals(1, colours.get("set").getAsInt());
        assertEquals(3f, graph().getNode("7").x(), 1e-6);
        assertEquals(4f, graph().getNode("7").y(), 1e-6);
        assertEquals("x", graph().getNode("8").getAttribute("group"));
        assertEquals(new Color(1, 2, 3), graph().getNode("7").getColor());
    }

    @Test
    void bulkRemoveReadsNumericIds() throws Exception {
        JsonObject r = ok(post("/graph/nodes/remove", "{'ids': [7, 99]}"));

        assertEquals(1, r.get("removed").getAsInt());
        assertEquals(1, r.get("not_found").getAsInt());
        assertNull(graph().getNode("7"));
        assertNotNull(graph().getNode("8"));
    }

    @Test
    void mergeReadsNumericIds() throws Exception {
        ok(post("/datalab/merge-nodes", "{'ids': [7, 8]}"));

        assertEquals(1, graph().getNodeCount());
    }
}
