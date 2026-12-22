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
 * Edits to nodes, edges and their values through the API: what each one changes in the graph,
 * and what a request naming something that is not there leaves alone.
 */
class ApiGraphEditTest extends ApiTestBase {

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

    // ─── Nodes ───────────────────────────────────────────────────────

    @Test
    void addedNodeCarriesItsLabelAndAttributes() throws Exception {
        ok(post("/graph/node/add", "{'id': 'f', 'label': 'Fen', 'attributes': {'group': 'y', 'score': 6}}"));

        assertEquals("Fen", node("f").getLabel());
        assertEquals("y", node("f").getAttribute("group"));
        assertEquals(6.0, ((Number) node("f").getAttribute("score")).doubleValue(), 1e-9);
        assertEquals(6, graph().getNodeCount());
    }

    @Test
    void nodeAddedWithoutALabelIsLabelledByItsId() throws Exception {
        ok(post("/graph/node/add", "{'id': 'f'}"));

        assertEquals("f", node("f").getLabel());
    }

    @Test
    void addingANodeThatExistsIsRefusedAndKeepsTheOriginal() throws Exception {
        assertEquals("Node exists: a", refused(post("/graph/node/add", "{'id': 'a', 'label': 'Imposter'}")));

        assertEquals("Ada Fennimore", node("a").getLabel());
        assertEquals(5, graph().getNodeCount());
    }

    @Test
    void batchAddCountsTheNodesItSkipped() throws Exception {
        JsonObject r = ok(post("/graph/nodes/add",
            "{'nodes': [{'id': 'a'}, {'id': 'f', 'label': 'Fen'}, {'label': 'no id'}, {'id': 'g'}]}"));

        assertEquals(2, r.get("added").getAsInt());
        assertEquals(2, r.get("skipped").getAsInt());
        assertEquals(7, graph().getNodeCount());
        assertEquals("Fen", node("f").getLabel());
        assertEquals("Ada Fennimore", node("a").getLabel());
    }

    @Test
    void removingANodeReportsTheEdgesThatWentWithIt() throws Exception {
        JsonObject r = ok(call("DELETE", "/graph/node/c", null));

        assertEquals(3, r.get("edges_removed").getAsInt());
        assertNull(node("c"));
        assertEquals(1, graph().getEdgeCount());
    }

    @Test
    void removingAnUnknownNodeChangesNothing() throws Exception {
        assertEquals("Node not found: zz", refused(call("DELETE", "/graph/node/zz", null)));

        assertEquals(5, graph().getNodeCount());
        assertEquals(4, graph().getEdgeCount());
    }

    @Test
    void bulkRemoveTakesTheNodesItFindsAndCountsTheRest() throws Exception {
        JsonObject r = ok(post("/graph/nodes/remove", "{'ids': ['a', 'zz', 'e', 'a']}"));

        assertEquals(2, r.get("removed").getAsInt());
        assertEquals(2, r.get("not_found").getAsInt());
        assertNull(node("a"));
        assertNull(node("e"));
        assertEquals(3, graph().getNodeCount());
        assertEquals(2, graph().getEdgeCount(), "the edges of a went with it");
    }

    @Test
    void bulkRemoveOfNothingRemovesNothing() throws Exception {
        JsonObject r = ok(post("/graph/nodes/remove", "{'ids': []}"));

        assertEquals(0, r.get("removed").getAsInt());
        assertEquals(5, graph().getNodeCount());
    }

    @Test
    void labelAndPositionAreSetOnTheNamedNode() throws Exception {
        ok(post("/graph/node/label", "{'id': 'b', 'label': 'Bea'}"));
        ok(post("/graph/node/position", "{'id': 'b', 'x': 12.5, 'y': -40}"));

        assertEquals("Bea", node("b").getLabel());
        assertEquals(12.5f, node("b").x(), 1e-6);
        assertEquals(-40f, node("b").y(), 1e-6);
        assertEquals("Ada Fennimore", node("a").getLabel());
    }

    @Test
    void positionWithoutCoordinatesPutsTheNodeAtTheOrigin() throws Exception {
        ok(post("/graph/node/position", "{'id': 'b'}"));

        assertEquals(0f, node("b").x(), 1e-6);
        assertEquals(0f, node("b").y(), 1e-6);
    }

    @Test
    void batchPositionsMoveTheNodesFoundAndCountTheRest() throws Exception {
        final float cx = node("c").x();
        JsonObject r = ok(post("/graph/nodes/positions", "{'positions': ["
            + "{'id': 'a', 'x': 1, 'y': 2}, {'id': 'zz', 'x': 3, 'y': 4}, {'id': 'b', 'x': -5.5, 'y': 6}]}"));

        assertEquals(2, r.get("set").getAsInt());
        assertEquals(1, r.get("not_found").getAsInt());
        assertEquals(1f, node("a").x(), 1e-6);
        assertEquals(2f, node("a").y(), 1e-6);
        assertEquals(-5.5f, node("b").x(), 1e-6);
        assertEquals(6f, node("b").y(), 1e-6);
        assertEquals(cx, node("c").x(), 1e-6);
    }

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
        "/graph/node/label | {'id': 'zz', 'label': 'x'}",
        "/graph/node/position | {'id': 'zz', 'x': 1, 'y': 2}",
        "/graph/node/attributes | {'id': 'zz', 'attributes': {'group': 'q'}}",
        "/appearance/node/color | {'id': 'zz', 'r': 1, 'g': 2, 'b': 3}",
        "/appearance/node/size | {'id': 'zz', 'size': 3}",
    })
    void editOfAnUnknownNodeNamesIt(String path, String body) throws Exception {
        assertEquals("Node not found: zz", refused(post(path, body)));
        assertEquals(5, graph().getNodeCount());
    }

    @Test
    void unknownNodeIsReportedWhenRead() throws Exception {
        assertEquals("Node not found: zz", refused(get("/graph/node/get/zz")));
    }

    // ─── Edges ───────────────────────────────────────────────────────

    @Test
    void addedEdgeHasItsWeightAndDirection() throws Exception {
        ok(post("/graph/edge/add", "{'source': 'd', 'target': 'e', 'weight': 2.5, 'directed': false}"));

        Edge e = edge("d", "e");
        assertNotNull(e);
        assertEquals(2.5, e.getWeight(), 1e-9);
        assertFalse(e.isDirected());
        assertEquals(5, graph().getEdgeCount());
    }

    @Test
    void edgeAddedWithoutAWeightOrDirectionIsDirectedWithWeightOne() throws Exception {
        ok(post("/graph/edge/add", "{'source': 'd', 'target': 'e'}"));

        Edge e = edge("d", "e");
        assertNotNull(e);
        assertTrue(e.isDirected());
        assertEquals("d", e.getSource().getId());
        assertEquals(1.0, e.getWeight(), 1e-9);
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
        "{'source': 'zz', 'target': 'a'} | Source not found: zz",
        "{'source': 'a', 'target': 'zz'} | Target not found: zz",
        "{'source': 'a', 'target': 'b'} | Edge exists",
    })
    void edgeThatCannotBeAddedSaysWhy(String body, String expected) throws Exception {
        String error = refused(post("/graph/edge/add", body));

        assertTrue(error.startsWith(expected), error);
        assertEquals(4, graph().getEdgeCount());
    }

    @Test
    void secondEdgeOfANamedTypeIsAddedBesideTheFirstAndOnlyOnce() throws Exception {
        ok(post("/graph/edge/add", "{'source': 'a', 'target': 'b', 'edge_type': 'kin', 'directed': false}"));

        assertEquals(5, graph().getEdgeCount());

        String error = refused(post("/graph/edge/add",
            "{'source': 'a', 'target': 'b', 'edge_type': 'kin', 'directed': false}"));

        assertTrue(error.contains("kin"), error);
        assertEquals(5, graph().getEdgeCount());
    }

    @Test
    void batchEdgeAddCountsTheEdgesItSkipped() throws Exception {
        JsonObject r = ok(post("/graph/edges/add", "{'edges': ["
            + "{'source': 'd', 'target': 'e', 'weight': 7, 'directed': false, 'label': 'met',"
            + " 'attributes': {'kind': 'kin'}},"
            + "{'source': 'a', 'target': 'b'},"
            + "{'source': 'a', 'target': 'zz'},"
            + "{'source': 'zz', 'target': 'a'},"
            + "{'target': 'a'},"
            + "{'source': 'a', 'target': 'e', 'edge_type': 'kin'},"
            + "{'source': 'a', 'target': 'e', 'edge_type': 'kin'}]}"));

        assertEquals(2, r.get("added").getAsInt());
        assertEquals(5, r.get("skipped").getAsInt());
        assertEquals(6, graph().getEdgeCount());
        Edge de = edge("d", "e");
        assertEquals(7.0, de.getWeight(), 1e-9);
        assertEquals("met", de.getLabel());
        assertEquals("kin", de.getAttribute("kind"));
    }

    @Test
    void edgeRemovedByItsEndsInEitherOrder() throws Exception {
        ok(post("/graph/edge/remove", "{'source': 'b', 'target': 'a'}"));

        assertNull(edge("a", "b"));
        assertEquals(3, graph().getEdgeCount());
    }

    @Test
    void batchEdgeRemoveTakesTheEdgesFoundAndCountsTheRest() throws Exception {
        JsonObject r = ok(post("/graph/edges/remove", "{'edges': ["
            + "{'source': 'a', 'target': 'b'}, {'source': 'a', 'target': 'e'},"
            + "{'source': 'zz', 'target': 'a'}, {'source': 'a'}, {'source': 'c', 'target': 'd'}]}"));

        assertEquals(2, r.get("removed").getAsInt());
        assertEquals(3, r.get("not_found").getAsInt());
        assertEquals(2, graph().getEdgeCount());
        assertNull(edge("c", "d"));
        assertNotNull(edge("b", "c"));
    }

    @Test
    void weightLabelColourAndAttributesAreSetOnTheNamedEdge() throws Exception {
        ok(post("/graph/edge/weight", "{'source': 'a', 'target': 'b', 'weight': 9.5}"));
        ok(post("/graph/edge/label", "{'source': 'a', 'target': 'b', 'label': 'siblings'}"));
        ok(post("/appearance/edge/color", "{'source': 'a', 'target': 'b', 'r': 10, 'g': 20, 'b': 30, 'a': 40}"));
        ok(post("/graph/edge/attributes",
            "{'source': 'a', 'target': 'b', 'attributes': {'kind': 'kin', 'since': 1987, 'close': true}}"));

        Edge e = edge("a", "b");
        assertEquals(9.5, e.getWeight(), 1e-9);
        assertEquals("siblings", e.getLabel());
        assertEquals(new Color(10, 20, 30, 40), e.getColor());
        assertEquals("kin", e.getAttribute("kind"));
        assertEquals(1987.0, ((Number) e.getAttribute("since")).doubleValue(), 1e-9);
        assertEquals(Boolean.TRUE, e.getAttribute("close"));
        assertEquals(2.0, edge("b", "c").getWeight(), 1e-9);
        assertNull(edge("b", "c").getAttribute("kind"));
    }

    @Test
    void edgeColourWithoutChannelsIsOpaqueBlack() throws Exception {
        ok(post("/appearance/edge/color", "{'source': 'a', 'target': 'b'}"));

        assertEquals(new Color(0, 0, 0, 255), edge("a", "b").getColor());
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
        "/graph/edge/remove | {'source': 'A', 'target': 'B'}",
        "/graph/edge/weight | {'source': 'A', 'target': 'B', 'weight': 2}",
        "/graph/edge/label | {'source': 'A', 'target': 'B', 'label': 'x'}",
        "/graph/edge/attributes | {'source': 'A', 'target': 'B', 'attributes': {'kind': 'kin'}}",
        "/appearance/edge/color | {'source': 'A', 'target': 'B', 'r': 1, 'g': 2, 'b': 3}",
    })
    void edgeEditSaysWhetherTheNodeOrTheEdgeIsMissing(String path, String template) throws Exception {
        String unknownNode = template.replace("'A'", "'a'").replace("'B'", "'zz'");
        String noEdge = template.replace("'A'", "'a'").replace("'B'", "'e'");

        assertEquals("Node not found", refused(post(path, unknownNode)));
        assertEquals("Edge not found", refused(post(path, noEdge)));
        assertEquals(4, graph().getEdgeCount());
        assertEquals(1.0, edge("a", "b").getWeight(), 1e-9);
    }

    // ─── Attributes and columns ──────────────────────────────────────

    @Test
    void nodeAttributesAreSetClearedAndMakeTheirColumns() throws Exception {
        ok(post("/graph/node/attributes",
            "{'id': 'a', 'attributes': {'group': 'z', 'role': 'elder', 'active': true, 'score': null}}"));

        assertEquals("z", node("a").getAttribute("group"));
        assertEquals("elder", node("a").getAttribute("role"));
        assertEquals(Boolean.TRUE, node("a").getAttribute("active"));
        assertNull(node("a").getAttribute("score"));
        assertNull(node("b").getAttribute("role"));
        assertEquals(Boolean.class, model().getNodeTable().getColumn("active").getTypeClass());
    }

    @Test
    void labelKeySetsTheLabelAndIdIsReadOnly() throws Exception {
        ok(post("/graph/node/attributes", "{'id': 'b', 'attributes': {'label': 'Bea'}}"));

        assertEquals("Bea", node("b").getLabel());

        String error = refused(post("/graph/node/attributes", "{'id': 'b', 'attributes': {'id': 'renamed'}}"));

        assertTrue(error.contains("read-only"), error);
        assertNotNull(node("b"));
        assertNull(node("renamed"));
    }

    @Test
    void batchAttributesUpdateTheNodesFoundAndCountTheRest() throws Exception {
        JsonObject r = ok(post("/graph/nodes/attributes", "{'updates': ["
            + "{'id': 'a', 'attributes': {'group': 'q', 'role': 'elder'}},"
            + "{'id': 'zz', 'attributes': {'group': 'q'}},"
            + "{'id': 'b'},"
            + "{'id': 'c', 'attributes': {'score': 30}}]}"));

        assertEquals(3, r.get("set").getAsInt());
        assertEquals(1, r.get("not_found").getAsInt());
        assertEquals("q", node("a").getAttribute("group"));
        assertEquals("elder", node("a").getAttribute("role"));
        assertEquals("x", node("b").getAttribute("group"));
        assertEquals(30.0, ((Number) node("c").getAttribute("score")).doubleValue(), 1e-9);
        assertEquals(4.0, ((Number) node("d").getAttribute("score")).doubleValue(), 1e-9);
    }

    @Test
    void columnsAreListedForNodesAndForEdges() throws Exception {
        String nodeColumns = ok(get("/graph/columns")).getAsJsonArray("columns").toString();
        String edgeColumns = ok(get("/graph/columns?target=edge")).getAsJsonArray("columns").toString();

        assertTrue(nodeColumns.contains("group") && nodeColumns.contains("score"), nodeColumns);
        assertFalse(edgeColumns.contains("group"), edgeColumns);
        assertTrue(edgeColumns.toLowerCase().contains("weight"), edgeColumns);
    }

    @Test
    void addedColumnAppearsOnTheTableItWasAddedTo() throws Exception {
        ok(post("/graph/columns/add", "{'name': 'since', 'type': 'integer', 'target': 'edge'}"));
        ok(post("/graph/columns/add", "{'name': 'born', 'type': 'double'}"));

        assertEquals(Integer.class, model().getEdgeTable().getColumn("since").getTypeClass());
        assertNull(model().getNodeTable().getColumn("since"));
        assertEquals(Double.class, model().getNodeTable().getColumn("born").getTypeClass());
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
        "{'name': 'group', 'type': 'string'}",
        "{'name': 'fresh', 'type': 'blob'}",
        "{'name': '', 'type': 'string'}",
    })
    void columnThatCannotBeAddedIsRefusedAndAddsNothing(String body) throws Exception {
        final int before = model().getNodeTable().countColumns();

        refused(post("/graph/columns/add", body));

        assertEquals(before, model().getNodeTable().countColumns());
    }

    // ─── Colour, size and clearing ───────────────────────────────────

    @Test
    void nodeColourAndSizeAreSetOnTheNamedNode() throws Exception {
        final Color other = node("b").getColor();
        ok(post("/appearance/node/color", "{'id': 'a', 'r': 200, 'g': 100, 'b': 50, 'a': 128}"));
        ok(post("/appearance/node/size", "{'id': 'a', 'size': 33.5}"));

        assertEquals(new Color(200, 100, 50, 128), node("a").getColor());
        assertEquals(33.5f, node("a").size(), 1e-6);
        assertEquals(other, node("b").getColor());
        assertEquals(10f, node("b").size(), 1e-6);
    }

    @Test
    void colourOutsideTheRangeIsRefusedAndLeavesTheNodeAsItWas() throws Exception {
        final Color before = node("a").getColor();

        String error = refused(post("/appearance/node/color", "{'id': 'a', 'r': 300, 'g': 0, 'b': 0}"));

        assertTrue(error.contains("outside of expected range"), error);
        assertEquals(before, node("a").getColor());
    }

    @Test
    void batchColoursPaintTheNodesFoundAndCountTheRest() throws Exception {
        final Color untouched = node("c").getColor();
        JsonObject r = ok(post("/appearance/nodes/color", "{'nodes': ["
            + "{'id': 'a', 'r': 1, 'g': 2, 'b': 3},"
            + "{'id': 'zz', 'r': 1, 'g': 2, 'b': 3},"
            + "{'id': 'b', 'r': 4, 'g': 5, 'b': 6, 'a': 7}]}"));

        assertEquals(2, r.get("set").getAsInt());
        assertEquals(1, r.get("not_found").getAsInt());
        assertEquals(new Color(1, 2, 3, 255), node("a").getColor());
        assertEquals(new Color(4, 5, 6, 7), node("b").getColor());
        assertEquals(untouched, node("c").getColor());
    }

    @Test
    void resetGivesEveryNodeOneColourAndKeepsSizesUnlessOneIsGiven() throws Exception {
        ok(post("/appearance/node/size", "{'id': 'a', 'size': 40}"));

        ok(post("/appearance/reset", "{'r': 9, 'g': 8, 'b': 7}"));

        for (Node n : graph().getNodes().toArray()) {
            assertEquals(new Color(9, 8, 7), n.getColor(), String.valueOf(n.getId()));
        }
        assertEquals(40f, node("a").size(), 1e-6);

        ok(post("/appearance/reset", "{'size': 12}"));

        assertEquals(new Color(153, 153, 153), node("a").getColor());
        for (Node n : graph().getNodes().toArray()) {
            assertEquals(12f, n.size(), 1e-6, String.valueOf(n.getId()));
        }
    }

    @Test
    void clearEmptiesTheGraphAndSaysHowMuchWent() throws Exception {
        JsonObject r = ok(post("/graph/clear", null));

        assertEquals(5, r.get("nodes_removed").getAsInt());
        assertEquals(4, r.get("edges_removed").getAsInt());
        assertEquals(0, graph().getNodeCount());
        assertEquals(0, graph().getEdgeCount());
        JsonObject stats = ok(get("/graph/stats"));
        assertEquals(0, stats.get("node_count").getAsInt());
        assertEquals(0, stats.get("edge_count").getAsInt());

        JsonObject again = ok(post("/graph/clear", null));

        assertEquals(0, again.get("nodes_removed").getAsInt());
    }

    // ─── Values of the wrong type ────────────────────────────────────

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
        "/graph/node/position | {'id': 'a', 'x': 'left', 'y': 2}",
        "/graph/edge/add | {'source': 'd', 'target': 'e', 'weight': 'heavy'}",
        "/graph/edge/weight | {'source': 'a', 'target': 'b', 'weight': 'heavy'}",
        "/appearance/node/color | {'id': 'a', 'r': 'red', 'g': 0, 'b': 0}",
        "/appearance/node/size | {'id': 'a', 'size': 'big'}",
        "/appearance/edge/color | {'source': 'a', 'target': 'b', 'r': 'red'}",
        "/appearance/reset | {'r': 'red'}",
        "/graph/node/label | {'id': 'a', 'label': {'text': 'x'}}",
    })
    void valueOfTheWrongTypeIsReportedAndChangesNothing(String path, String body) throws Exception {
        final Color colour = node("a").getColor();
        final float x = node("a").x();

        String error = unreadable(post(path, body));

        assertTrue(error.contains("POST " + path), error);
        assertEquals(colour, node("a").getColor());
        assertEquals(x, node("a").x(), 1e-6);
        assertEquals(10f, node("a").size(), 1e-6);
        assertEquals("Ada Fennimore", node("a").getLabel());
        assertEquals(4, graph().getEdgeCount());
        assertEquals(1.0, edge("a", "b").getWeight(), 1e-9);
    }
}
