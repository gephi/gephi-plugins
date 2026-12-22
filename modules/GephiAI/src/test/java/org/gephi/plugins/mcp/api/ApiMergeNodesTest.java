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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import java.awt.Color;
import org.gephi.graph.api.Edge;
import org.gephi.graph.api.Node;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Merging nodes: one of the nodes named survives with its id, label, values and place, and the
 * edges of the others are moved to it.
 */
class ApiMergeNodesTest extends ApiTestBase {

    @BeforeEach
    void start() throws Exception {
        network();
    }

    private static Node node(String id) {
        return graph().getNode(id);
    }

    private static Edge edge(String source, String target) {
        for (Edge e : graph().getEdges().toArray()) {
            Object s = e.getSource().getId();
            Object t = e.getTarget().getId();
            if (s.equals(source) && t.equals(target) || s.equals(target) && t.equals(source)) {
                return e;
            }
        }
        return null;
    }

    @Test
    void firstNodeNamedSurvivesAsItWas() throws Exception {
        ok(post("/graph/node/position", "{'id': 'd', 'x': 40, 'y': -7}"));
        ok(post("/appearance/node/color", "{'id': 'd', 'r': 9, 'g': 8, 'b': 7}"));

        JsonObject r = ok(post("/datalab/merge-nodes", "{'ids': ['d', 'e']}"));

        assertEquals("d", r.get("into").getAsString());
        assertEquals(2, r.get("merged_count").getAsInt());
        assertNull(node("e"));
        assertEquals(4, graph().getNodeCount());
        Node d = node("d");
        assertNotNull(d, "the node the others were merged into is gone");
        assertEquals("d", d.getLabel());
        assertEquals("y", d.getAttribute("group"));
        assertEquals(4.0, ((Number) d.getAttribute("score")).doubleValue(), 1e-9);
        assertEquals(40f, d.x(), 1e-6);
        assertEquals(-7f, d.y(), 1e-6);
        assertEquals(new Color(9, 8, 7), d.getColor());
        assertEquals(4, graph().getEdgeCount());
        assertEquals(4.0, edge("c", "d").getWeight(), 1e-9);
    }

    @Test
    void nodeNamedByIntoSurvivesAndTakesTheEdgesOfTheOthers() throws Exception {
        ok(post("/graph/edge/label", "{'source': 'c', 'target': 'd', 'label': 'met'}"));
        ok(post("/graph/edge/attributes", "{'source': 'c', 'target': 'd', 'attributes': {'kind': 'kin'}}"));
        ok(post("/appearance/edge/color", "{'source': 'c', 'target': 'd', 'r': 5, 'g': 6, 'b': 7}"));

        JsonObject r = ok(post("/datalab/merge-nodes", "{'ids': ['d', 'e'], 'into': 'e'}"));

        assertEquals("e", r.get("into").getAsString());
        assertEquals(1, r.get("edges_moved").getAsInt());
        assertEquals(0, r.get("edges_dropped").getAsInt());
        assertNull(node("d"));
        assertEquals("x", node("e").getAttribute("group"));
        assertEquals(5.0, ((Number) node("e").getAttribute("score")).doubleValue(), 1e-9);
        Edge moved = edge("c", "e");
        assertNotNull(moved, "the edge of the merged node was not moved to the survivor");
        assertEquals(4.0, moved.getWeight(), 1e-9);
        assertFalse(moved.isDirected());
        assertEquals("met", moved.getLabel());
        assertEquals("kin", moved.getAttribute("kind"));
        assertEquals(new Color(5, 6, 7), moved.getColor());
        assertEquals(4, graph().getEdgeCount());
    }

    @Test
    void edgeTheSurvivorAlreadyHasIsNotDoubledAndOneBetweenTheMergedBecomesALoop() throws Exception {
        JsonObject r = ok(post("/datalab/merge-nodes", "{'ids': ['a', 'b']}"));

        assertEquals("a", r.get("into").getAsString());
        assertEquals("Ada Fennimore", node("a").getLabel());
        assertNull(node("b"));
        assertEquals(1, r.get("edges_moved").getAsInt(), "a-b becomes the loop a-a");
        assertEquals(1, r.get("edges_dropped").getAsInt(), "b-c would repeat c-a");
        assertEquals(3.0, edge("a", "c").getWeight(), 1e-9, "the survivor's own edge is kept as it was");
        assertEquals(1.0, edge("a", "a").getWeight(), 1e-9);
        assertEquals(3, graph().getEdgeCount());
    }

    @Test
    void directedEdgeKeepsItsDirectionWhenMoved() throws Exception {
        ok(post("/graph/edge/add", "{'source': 'e', 'target': 'b', 'weight': 6}"));

        ok(post("/datalab/merge-nodes", "{'ids': ['d', 'e'], 'into': 'd'}"));

        Edge moved = edge("d", "b");
        assertNotNull(moved);
        assertTrue(moved.isDirected());
        assertEquals("d", moved.getSource().getId());
        assertEquals("b", moved.getTarget().getId());
        assertEquals(6.0, moved.getWeight(), 1e-9);
    }

    @Test
    void nodeNamedByIntoNeedNotBeInTheList() throws Exception {
        ok(post("/datalab/merge-nodes", "{'ids': ['d'], 'into': 'e'}"));

        assertNull(node("d"));
        assertNotNull(edge("c", "e"));
        assertEquals(4, graph().getNodeCount());
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
        "{'ids': ['a']}",
        "{'ids': ['a', 'a']}",
        "{'ids': ['a'], 'into': 'a'}",
    })
    void mergeOfOneNodeIsRefusedAndTheNodeIsKept(String body) throws Exception {
        String error = refused(post("/datalab/merge-nodes", body));

        assertEquals("Give at least two different nodes to merge", error);
        assertEquals("Ada Fennimore", node("a").getLabel());
        assertEquals(5, graph().getNodeCount());
        assertEquals(4, graph().getEdgeCount());
    }
}
