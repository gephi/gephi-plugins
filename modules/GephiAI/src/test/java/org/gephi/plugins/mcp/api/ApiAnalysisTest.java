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

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.gephi.graph.api.Column;
import org.gephi.graph.api.Edge;
import org.gephi.graph.api.Node;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Layouts, statistics, filters, time, paths and the Data Laboratory through the API: what a
 * request that cannot be carried out says, and what one that can leaves in the graph.
 */
class ApiAnalysisTest extends ApiTestBase {

    @BeforeEach
    void start() throws Exception {
        network();
    }

    private static Node node(String id) {
        return graph().getNode(id);
    }

    /** A node's value in the column with this title, which a statistic names differently from its id. */
    private static Object value(String id, String title) {
        for (Column c : model().getNodeTable().toArray()) {
            if (title.equals(c.getTitle())) {
                return node(id).getAttribute(c);
            }
        }
        throw new AssertionError("no node column titled " + title);
    }

    private static double number(String id, String title) {
        return ((Number) value(id, title)).doubleValue();
    }

    // ─── Layout ──────────────────────────────────────────────────────

    @ParameterizedTest(name = "{0} {1} {2}")
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
        "POST | /layout/run | {'algorithm': 'nope'}",
        "GET | /layout/properties?algorithm=nope | -",
        "POST | /layout/properties | {'algorithm': 'nope', 'properties': {}}",
    })
    void unknownLayoutIsNamed(String method, String path, String body) throws Exception {
        assertEquals("Layout not found: nope", refused(call(method, path, "-".equals(body) ? null : body)));
    }

    @Test
    void layoutPropertiesNeedAnAlgorithm() throws Exception {
        assertEquals("Missing 'algorithm' parameter", refused(get("/layout/properties?algorithm=")));
        assertEquals("Missing 'algorithm' parameter", refused(get("/layout/properties")));
    }

    @Test
    void layoutRunReportsTheSettingsThatMatchNoProperty() throws Exception {
        JsonObject r = ok(post("/layout/run",
            "{'algorithm': 'Random Layout', 'iterations': 1, 'properties': {'bogus': 1}}"));

        assertEquals("Random Layout", r.get("layout").getAsString());
        assertEquals(1, r.get("iterations").getAsInt());
        assertEquals("[\"bogus\"]", r.getAsJsonArray("unapplied_params").toString());
        assertTrue(r.get("warning").getAsString().contains("NOT applied"), r.toString());
    }

    @Test
    void stagedLayoutPropertiesSayWhichWereTakenAndWhichWereNot() throws Exception {
        JsonObject r = ok(post("/layout/properties",
            "{'algorithm': 'forceatlas2', 'properties': {'gravity': 3, 'bogus': 1}, 'iterations': 7}"));

        assertTrue(r.get("configured").getAsBoolean());
        assertFalse(r.get("running").getAsBoolean());
        assertEquals(3.0, r.getAsJsonObject("staged").get("gravity").getAsDouble(), 1e-9);
        assertFalse(r.getAsJsonObject("staged").has("bogus"));
        assertEquals("[\"bogus\"]", r.getAsJsonArray("unapplied_params").toString());
    }

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
        "/layout/run | {'algorithm': 'random', 'iterations': 'many'}",
        "/layout/properties | {'algorithm': 'forceatlas2', 'properties': 'x'}",
        "/statistics/modularity | {'resolution': 'high'}",
        "/filter/degree | {'min': 'x'}",
        "/filter/edge-weight | {'max': 'x'}",
        "/filter/ego-network | {'node_id': 'a', 'depth': 'deep'}",
        "/filter/combine | {'filters': ['x']}",
        "/time/slice | {'start': 'early', 'end': 2}",
        "/appearance/ranking/size | {'column': 'score', 'min_size': 'small'}",
        "/appearance/ranking/color | {'column': 'score', 'r_min': 'red'}",
        "/appearance/edge/thickness-by-weight | {'min_thickness': 'thin'}",
    })
    void valueOfTheWrongTypeIsReportedAndRemovesNothing(String path, String body) throws Exception {
        String error = unreadable(post(path, body));

        assertTrue(error.contains("POST " + path), error);
        assertEquals(5, graph().getNodeCount());
        assertEquals(4, graph().getEdgeCount());
    }

    // ─── Statistics ──────────────────────────────────────────────────

    @Test
    void unknownStatisticIsNamed() throws Exception {
        assertEquals("Statistics not found: nope", refused(post("/statistics/run", "{'name': 'nope'}")));
    }

    @Test
    void degreeWritesADegreeForEveryNode() throws Exception {
        JsonObject r = ok(post("/statistics/degree", null));

        assertEquals(1.6, r.get("average_degree").getAsDouble(), 1e-9);
        assertEquals(3.0, number("c", "Degree"), 1e-9);
        assertEquals(0.0, number("e", "Degree"), 1e-9);
    }

    @Test
    void namedStatisticIsRefusedWhenItsParametersAreNotAnObject() throws Exception {
        String error = refused(post("/statistics/run", "{'name': 'Degree', 'params': 'x'}"));

        assertEquals("'params' must be an object", error);
        assertNull(model().getNodeTable().getColumn("degree"), "the statistic did not run");
    }

    @Test
    void modularityTakesAResolutionAndWritesAClassForEveryNode() throws Exception {
        JsonObject r = ok(post("/statistics/modularity", "{'resolution': 0.5, 'timeout_ms': 60000}"));

        assertEquals("Modularity", r.get("statistic").getAsString());
        assertTrue(r.get("report_html").getAsString().contains("Resolution:  0.5"), r.toString());
        for (Node n : graph().getNodes().toArray()) {
            assertNotNull(value(String.valueOf(n.getId()), "Modularity Class"), String.valueOf(n.getId()));
        }
    }

    @Test
    void pathAndClusteringStatisticsReportTheirFigures() throws Exception {
        JsonObject distance = ok(post("/statistics/avg-path-length", null));
        JsonObject clustering = ok(post("/statistics/clustering-coefficient", null));
        final JsonObject betweenness = ok(post("/statistics/betweenness", null));

        assertEquals(1.3333333333, distance.get("average_path_length").getAsDouble(), 1e-6);
        assertEquals(2.0, distance.get("diameter").getAsDouble(), 1e-9);
        assertEquals(0.7777777777, clustering.get("average_clustering_coefficient").getAsDouble(), 1e-6);
        assertEquals("Graph Distance", betweenness.get("statistic").getAsString());
        assertEquals(1.0, number("a", "Clustering Coefficient"), 1e-9);
        assertTrue(number("c", "Betweenness Centrality") > 0);
        assertEquals(0.0, number("a", "Betweenness Centrality"), 1e-9);
    }

    @ParameterizedTest(name = "{0} writes {2}")
    @CsvSource(delimiter = '|', value = {
        "/statistics/pagerank | Page Rank | PageRank",
        "/statistics/hits | HITS | Authority",
        "/statistics/eigenvector | Eigenvector Centrality | Eigenvector Centrality",
    })
    void centralityStatisticWritesItsColumn(String path, String name, String column) throws Exception {
        JsonObject r = ok(post(path, null));

        assertEquals(name, r.get("statistic").getAsString());
        double hub = number("c", column);
        double leaf = number("d", column);
        assertTrue(hub > leaf, column + ": c " + hub + " should outrank d " + leaf);
    }

    @Test
    void componentsCountTheIsolateAsItsOwn() throws Exception {
        JsonObject r = ok(post("/statistics/connected-components", null));

        assertTrue(r.toString().contains("2"), r.toString());
        assertEquals(value("a", "Component ID"), value("d", "Component ID"));
        assertFalse(value("a", "Component ID").equals(value("e", "Component ID")));
    }

    // ─── Appearance by column ────────────────────────────────────────

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
        "/appearance/partition/color | {'column': 'nope'} | Column not found: nope",
        "/appearance/edge/partition-color | {'column': 'nope'} | Edge column not found: nope",
        "/appearance/ranking/color | {'column': 'nope'} | nope",
        "/appearance/ranking/size | {'column': 'nope'} | nope",
        "/appearance/ranking/color | {'column': 'group'} | No numeric values in column group",
        "/appearance/ranking/size | {'column': 'group'} | No numeric values in column group",
    })
    void appearanceByAColumnThatCannotServeSaysWhy(String path, String body, String expected) throws Exception {
        final java.awt.Color before = node("a").getColor();
        final float size = node("a").size();

        String error = refused(post(path, body));

        assertTrue(error.contains(expected), error);
        assertEquals(before, node("a").getColor());
        assertEquals(size, node("a").size(), 1e-6);
    }

    @Test
    void partitionColourGivesEachGroupTheColourNamedForIt() throws Exception {
        ok(post("/appearance/partition/color",
            "{'column': 'group', 'colors': {'x': [255, 0, 0], 'y': [0, 0, 255]}}"));

        assertEquals(new java.awt.Color(255, 0, 0), node("a").getColor());
        assertEquals(new java.awt.Color(255, 0, 0), node("e").getColor());
        assertEquals(new java.awt.Color(0, 0, 255), node("c").getColor());
    }

    @Test
    void partitionColourWithoutAPaletteStillSeparatesTheGroups() throws Exception {
        JsonObject r = ok(post("/appearance/partition/color", "{'column': 'group', 'colors': null}"));

        assertEquals(2, r.get("partitions").getAsInt());
        assertEquals(node("a").getColor(), node("b").getColor());
        assertFalse(node("a").getColor().equals(node("c").getColor()));
    }

    @Test
    void edgePartitionColourPaintsEdgesByTheirValue() throws Exception {
        ok(post("/graph/edge/attributes", "{'source': 'a', 'target': 'b', 'attributes': {'kind': 'kin'}}"));
        ok(post("/graph/edge/attributes", "{'source': 'b', 'target': 'c', 'attributes': {'kind': 'kin'}}"));
        ok(post("/graph/edge/attributes", "{'source': 'c', 'target': 'd', 'attributes': {'kind': 'work'}}"));

        JsonObject r = ok(post("/appearance/edge/partition-color",
            "{'column': 'kind', 'colors': {'kin': [10, 20, 30], 'work': [200, 100, 0]}}"));

        assertEquals(2, r.get("partitions").getAsInt());
        assertTrue(r.get("message").getAsString().startsWith("Colored 3 edges by kind"), r.toString());
        assertEquals(new java.awt.Color(10, 20, 30), edge("a", "b").getColor());
        assertEquals(new java.awt.Color(10, 20, 30), edge("b", "c").getColor());
        assertEquals(new java.awt.Color(200, 100, 0), edge("c", "d").getColor());
    }

    @Test
    void edgePartitionColourWithoutAPaletteSeparatesTheValues() throws Exception {
        ok(post("/graph/edge/attributes", "{'source': 'a', 'target': 'b', 'attributes': {'kind': 'kin'}}"));
        ok(post("/graph/edge/attributes", "{'source': 'c', 'target': 'd', 'attributes': {'kind': 'work'}}"));

        JsonObject r = ok(post("/appearance/edge/partition-color", "{'column': 'kind'}"));

        assertEquals(2, r.get("partitions").getAsInt());
        assertFalse(edge("a", "b").getColor().equals(edge("c", "d").getColor()));
    }

    @Test
    void edgePartitionColourOnWeightIsRefusedAsGephiOffersNone() throws Exception {
        String error = refused(post("/appearance/edge/partition-color", "{'column': 'Weight'}"));

        assertTrue(error.contains("offers no edge partition colouring"), error);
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
    void rankingSizeRunsFromTheSmallestToTheLargestValue() throws Exception {
        ok(post("/appearance/ranking/size", "{'column': 'score', 'min_size': 4, 'max_size': 20}"));

        assertEquals(4f, node("a").size(), 1e-4);
        assertEquals(20f, node("e").size(), 1e-4);
        assertEquals(12f, node("c").size(), 1e-4);
    }

    @Test
    void rankingSizeCapPutsEveryValueAboveItAtTheLargestSize() throws Exception {
        JsonObject r = ok(post("/appearance/ranking/size",
            "{'column': 'score', 'min_size': 4, 'max_size': 20, 'cap': 3}"));

        assertEquals(3.0, r.get("cap").getAsDouble(), 1e-9);
        assertEquals(3, r.get("nodes_at_cap").getAsInt());
        assertEquals(20f, node("c").size(), 1e-4);
        assertEquals(20f, node("e").size(), 1e-4);
        assertEquals(4f, node("a").size(), 1e-4);
    }

    @Test
    void rankingColourRunsBetweenTheTwoColoursGiven() throws Exception {
        ok(post("/appearance/ranking/color", "{'column': 'score',"
            + " 'r_min': 0, 'g_min': 0, 'b_min': 0, 'r_max': 200, 'g_max': 100, 'b_max': 40}"));

        assertEquals(new java.awt.Color(0, 0, 0), node("a").getColor());
        assertEquals(new java.awt.Color(200, 100, 40), node("e").getColor());
        assertEquals(100, node("c").getColor().getRed(), 1);
    }

    @Test
    void edgeThicknessRunsFromTheLightestToTheHeaviestEdge() throws Exception {
        ok(post("/appearance/edge/thickness-by-weight", "{'min_thickness': 2, 'max_thickness': 8}"));

        JsonObject settings = ok(get("/preview/settings")).getAsJsonObject("settings");
        assertTrue(settings.get("edge.rescale-weight").getAsBoolean());
        assertEquals(2.0, settings.get("edge.rescale-weight.min").getAsDouble(), 1e-6);
        assertEquals(8.0, settings.get("edge.rescale-weight.max").getAsDouble(), 1e-6);
        assertEquals(1.0, edge("a", "b").getWeight(), 1e-9, "the weights themselves are not changed");
    }

    // ─── Filters ─────────────────────────────────────────────────────

    @Test
    void degreeFilterWithNoBoundsRemovesNothing() throws Exception {
        JsonObject r = ok(post("/filter/degree", null));

        assertEquals(0, r.get("removed").getAsInt());
        assertEquals(5, graph().getNodeCount());
    }

    @Test
    void degreeFilterDryRunCountsWithoutRemoving() throws Exception {
        JsonObject r = ok(post("/filter/degree", "{'min': 2, 'dry_run': true}"));

        assertTrue(r.get("dry_run").getAsBoolean());
        assertEquals(2, r.get("would_remove").getAsInt());
        assertEquals(3, r.get("would_remain").getAsInt());
        assertEquals(5, graph().getNodeCount());
    }

    @Test
    void degreeFilterRemovesTheNodesOutsideItsBounds() throws Exception {
        JsonObject r = ok(post("/filter/degree", "{'min': 2, 'max': 2}"));

        assertEquals(3, r.get("removed").getAsInt());
        assertEquals(2, r.get("remaining_nodes").getAsInt());
        assertNotNull(node("a"));
        assertNotNull(node("b"));
        assertNull(node("c"));
    }

    @Test
    void edgeWeightFilterDryRunCountsAndTheRealOneRemoves() throws Exception {
        JsonObject dry = ok(post("/filter/edge-weight", "{'min': 2, 'max': 3, 'dry_run': true}"));

        assertEquals(2, dry.get("would_remove").getAsInt());
        assertEquals(2, dry.get("would_remain").getAsInt());
        assertEquals(4, graph().getEdgeCount());

        JsonObject r = ok(post("/filter/edge-weight", "{'min': 2.5}"));

        assertEquals(2, r.get("removed").getAsInt());
        assertEquals(2, r.get("remaining_edges").getAsInt());
        assertNull(edge("a", "b"));
        assertNotNull(edge("c", "d"));
        assertEquals(5, graph().getNodeCount());
    }

    @Test
    void removeIsolatesDryRunCountsAndTheRealOneRemoves() throws Exception {
        JsonObject dry = ok(post("/filter/remove-isolates", "{'dry_run': true}"));

        assertEquals(5, graph().getNodeCount(), dry.toString());

        JsonObject r = ok(post("/filter/remove-isolates", null));

        assertEquals(1, r.get("removed").getAsInt());
        assertEquals(4, r.get("remaining_nodes").getAsInt());
        assertNull(node("e"));
    }

    @Test
    void egoNetworkKeepsTheNodeAndItsNeighboursToTheDepthGiven() throws Exception {
        assertEquals("Node not found: zz", refused(post("/filter/ego-network", "{'node_id': 'zz'}")));
        assertEquals(5, graph().getNodeCount());

        JsonObject r = ok(post("/filter/ego-network", "{'node_id': 'd', 'depth': 1}"));

        assertEquals(2, r.get("kept_nodes").getAsInt());
        assertEquals(3, r.get("removed_nodes").getAsInt());
        assertNotNull(node("d"));
        assertNotNull(node("c"));
        assertNull(node("a"));
    }

    @Test
    void giantComponentDropsTheNodesOutsideIt() throws Exception {
        ok(post("/filter/giant-component", null));

        assertEquals(4, graph().getNodeCount());
        assertNull(node("e"));
        assertEquals(4, graph().getEdgeCount());
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
        "{'name': 'nope'} | Filter not found: nope (gephi_list_filters lists them)",
        "{'name': 'Degree Range', 'params': {'range': [2, 100]}, 'action': 'sideways'}"
            + " | Unknown action: sideways (use select|new_workspace|column)",
        "{'name': 'Degree Range', 'params': {'range': [2, 100]}, 'action': 'column'}"
            + " | action=column requires a 'column' name",
        "{'name': 'Degree Range', 'params': {'range': 'x'}} | Could not coerce 'range' to Range",
        "{'name': 'Degree Range', 'params': {'bogus': 1}} | Unknown filter property 'bogus' for Degree Range",
    })
    void filterThatCannotBeAppliedSaysWhyAndHidesNothing(String body, String expected) throws Exception {
        String error = refused(post("/filter/apply", body));

        assertTrue(error.startsWith(expected), error);
        assertFalse(ok(get("/graph/stats")).get("filter_active").getAsBoolean());
    }

    @Test
    void appliedFilterHidesNodesUntilItIsReset() throws Exception {
        JsonObject r = ok(post("/filter/apply", "{'name': 'Degree Range', 'params': {'range': [2, 100]}}"));

        assertEquals(5, r.get("nodes_before").getAsInt());
        assertEquals(3, r.get("nodes_after").getAsInt());
        JsonObject stats = ok(get("/graph/stats"));
        assertTrue(stats.get("filter_active").getAsBoolean());
        assertEquals(5, stats.get("full_node_count").getAsInt());
        assertEquals(3, stats.get("visible_node_count").getAsInt());
        assertEquals(3, ok(get("/graph/stats?visible=true")).get("node_count").getAsInt());
        assertEquals(3, ok(get("/graph/nodes?visible=true")).get("total").getAsInt());
        assertEquals(5, ok(get("/graph/nodes?visible=false")).get("total").getAsInt());
        assertEquals(5, graph().getNodeCount(), "a selection filter removed nodes");

        ok(post("/filter/reset", null));

        JsonObject after = ok(get("/graph/stats"));
        assertFalse(after.get("filter_active").getAsBoolean());
        assertEquals(5, ok(get("/graph/stats?visible=true")).get("node_count").getAsInt());
    }

    @Test
    void filterWrittenToAColumnMarksTheNodesThatPass() throws Exception {
        ok(post("/filter/apply",
            "{'name': 'Degree Range', 'params': {'range': [2, 100]}, 'action': 'column', 'column': 'core'}"));

        assertEquals(Boolean.TRUE, value("c", "core"));
        assertFalse(Boolean.TRUE.equals(value("e", "core")));
        assertFalse(ok(get("/graph/stats")).get("filter_active").getAsBoolean());
    }

    @Test
    void filterIntoANewWorkspaceLeavesTheSourceWhole() throws Exception {
        final JsonObject made = ok(post("/filter/apply",
            "{'name': 'Degree Range', 'params': {'range': [2, 100]}, 'action': 'new_workspace'}"));

        // Gephi makes the workspace and copies the subgraph into it on a thread of its own, so
        // the workspace may not be listed yet when the call returns.
        JsonArray list = ok(get("/workspace/list")).getAsJsonArray("workspaces");
        long deadline = System.currentTimeMillis() + 10_000;
        while ((list.size() < 2 || list.get(1).getAsJsonObject().get("node_count").getAsInt() != 3)
            && System.currentTimeMillis() < deadline) {
            Thread.sleep(50);
            list = ok(get("/workspace/list")).getAsJsonArray("workspaces");
        }
        assertEquals(2, list.size());
        assertEquals(5, list.get(0).getAsJsonObject().get("node_count").getAsInt());
        assertEquals(3, list.get(1).getAsJsonObject().get("node_count").getAsInt(), made + " " + list);
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
        "{'filters': []} | Give at least one filter in 'filters'",
        "{'filters': [{'name': 'Degree Range', 'params': {'range': [1, 100]}}], 'combine': 'sideways'}"
            + " | combine must be",
        "{'filters': [{'name': 'Degree Range', 'params': {'range': [1, 100]}}], 'action': 'sideways'}"
            + " | Unknown action: sideways",
        "{'filters': [{'name': 'Degree Range', 'params': {'range': [1, 100]}}], 'action': 'column'}"
            + " | action=column requires a 'column' name",
        "{'filters': [{'params': {}}]} | Each filter needs a 'name'",
        "{'filters': 'Degree Range'} | Missing 'filters' list",
        "{'filters': [{'name': 'nope'}]} | Filter not found: nope",
    })
    void combinedFiltersThatCannotBeAppliedSayWhy(String body, String expected) throws Exception {
        String error = refused(post("/filter/combine", body));

        assertTrue(error.startsWith(expected), error);
        assertFalse(ok(get("/graph/stats")).get("filter_active").getAsBoolean());
        assertEquals(5, graph().getNodeCount());
    }

    @Test
    void combinedFiltersDryRunHidesNothingAndTheRealOneDoes() throws Exception {
        String filters = "'filters': [{'name': 'Degree Range', 'params': {'range': [2, 100]}}]";

        ok(post("/filter/combine", "{" + filters + ", 'dry_run': true}"));

        assertFalse(ok(get("/graph/stats")).get("filter_active").getAsBoolean());

        ok(post("/filter/combine", "{" + filters + ", 'combine': 'all'}"));

        JsonObject stats = ok(get("/graph/stats"));
        assertTrue(stats.get("filter_active").getAsBoolean());
        assertEquals(3, stats.get("visible_node_count").getAsInt());
    }

    @Test
    void filterListNamesTheDegreeRangeFilter() throws Exception {
        assertTrue(ok(get("/filter/list")).toString().contains("Degree Range"));
    }

    // ─── Time ────────────────────────────────────────────────────────

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
        "{} | Name a 'start' column, an 'end' column, or both",
        "{'start': 'nope'} | Column not found: nope",
        "{'start': 'score', 'end': 'nope'} | Column not found: nope",
        "{'start': 'score', 'target': 'edge'} | Column not found: score",
        "{'start': 'group'} | The columns hold text, so give 'date_format'",
        "{'start': 'group', 'date_format': 'QQQQ{'} | Not a date pattern: QQQQ{",
    })
    void timeThatCannotBeSetSaysWhyAndSetsNone(String body, String expected) throws Exception {
        String error = refused(post("/time/from-columns", body));

        assertTrue(error.startsWith(expected), error);
        assertFalse(ok(get("/timeline")).get("graph_is_dynamic").getAsBoolean());
    }

    @Test
    void timeCheckSaysReadyAndSetsNone() throws Exception {
        JsonObject r = ok(post("/time/from-columns", "{'start': 'score', 'check_only': true}"));

        assertEquals("Ready", r.get("message").getAsString());
        JsonObject timeline = ok(get("/timeline"));
        assertFalse(timeline.get("graph_is_dynamic").getAsBoolean());
        assertFalse(timeline.get("has_valid_bounds").getAsBoolean());
    }

    @Test
    void timeSetFromAColumnGivesTheTimelineItsBounds() throws Exception {
        JsonObject r = ok(post("/time/from-columns", "{'start': 'score'}"));

        assertEquals(5, r.get("with_time").getAsInt());
        assertEquals(1.0, r.get("time_min").getAsDouble(), 1e-9);
        assertEquals(5.0, r.get("time_max").getAsDouble(), 1e-9);
        JsonObject timeline = ok(get("/timeline"));
        assertTrue(timeline.get("graph_is_dynamic").getAsBoolean());
        assertTrue(timeline.get("has_valid_bounds").getAsBoolean());
        assertEquals(1.0, timeline.get("time_min").getAsDouble(), 1e-9);
        assertEquals(5.0, timeline.get("time_max").getAsDouble(), 1e-9);
    }

    @Test
    void timeSliceOpensAWorkspaceHoldingTheNetworkOfThatSpan() throws Exception {
        ok(post("/time/from-columns", "{'start': 'score'}"));

        assertEquals("'start' must not be after 'end'", refused(post("/time/slice", "{'start': 3, 'end': 2}")));
        assertEquals(1, ok(get("/workspace/list")).getAsJsonArray("workspaces").size());

        JsonObject r = ok(post("/time/slice", "{'start': 2, 'end': 3}"));

        assertEquals(5, r.get("source_node_count").getAsInt());
        assertEquals(r.get("node_count").getAsInt(), graph().getNodeCount());
        assertTrue(r.get("node_count").getAsInt() < 5, r.toString());
        JsonArray list = ok(get("/workspace/list")).getAsJsonArray("workspaces");
        assertEquals(2, list.size());
        assertEquals(5, list.get(0).getAsJsonObject().get("node_count").getAsInt());
        assertTrue(list.get(1).getAsJsonObject().get("current").getAsBoolean());
    }

    // ─── Paths ───────────────────────────────────────────────────────

    @Test
    void shortestPathNamesTheNodesItPassesThrough() throws Exception {
        JsonObject r = ok(post("/graph/shortest-path", "{'source': 'a', 'target': 'd'}"));

        assertTrue(r.get("found").getAsBoolean());
        assertEquals(2, r.get("steps").getAsInt());
        assertEquals("none", r.get("weighting").getAsString());
        JsonArray path = r.getAsJsonArray("path");
        assertEquals("a", path.get(0).getAsJsonObject().get("id").getAsString());
        assertEquals("c", path.get(1).getAsJsonObject().get("id").getAsString());
        assertEquals("d", path.get(2).getAsJsonObject().get("id").getAsString());
    }

    @Test
    void shortestPathByStrengthAddsTheInverseWeights() throws Exception {
        JsonObject r = ok(post("/graph/shortest-path", "{'source': 'a', 'target': 'd', 'weighting': 'strength'}"));

        assertEquals(1.0 / 3 + 1.0 / 4, r.get("length").getAsDouble(), 1e-9);
    }

    @Test
    void shortestPathByDistanceAddsTheWeights() throws Exception {
        JsonObject r = ok(post("/graph/shortest-path", "{'source': 'a', 'target': 'c', 'weighting': 'distance'}"));

        assertEquals(3.0, r.get("length").getAsDouble(), 1e-9, "a-b-c costs 1 + 2, the same as a-c");
    }

    @Test
    void shortestPathToAnUnreachableNodeIsFoundFalseNotAnError() throws Exception {
        JsonObject r = ok(post("/graph/shortest-path", "{'source': 'a', 'target': 'e'}"));

        assertFalse(r.get("found").getAsBoolean());
        assertFalse(r.has("path"));
    }

    @Test
    void shortestPathFromANodeToItselfHasNoSteps() throws Exception {
        JsonObject r = ok(post("/graph/shortest-path", "{'source': 'a', 'target': 'a'}"));

        assertEquals(0, r.get("steps").getAsInt());
        assertEquals(1, r.getAsJsonArray("path").size());
    }

    @Test
    void shortestPathCanMarkItsNodesInAColumn() throws Exception {
        ok(post("/graph/shortest-path", "{'source': 'a', 'target': 'd', 'mark_column': 'on_path'}"));

        assertEquals(Boolean.TRUE, node("c").getAttribute("on_path"));
        assertFalse(Boolean.TRUE.equals(node("b").getAttribute("on_path")));
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
        "{'source': 'zz', 'target': 'a'} | Node not found: zz",
        "{'source': 'a', 'target': 'zz'} | Node not found: zz",
        "{'source': 'a', 'target': 'd', 'weighting': 'sideways'} | weighting must be",
    })
    void shortestPathThatCannotBeSoughtSaysWhy(String body, String expected) throws Exception {
        assertTrue(refused(post("/graph/shortest-path", body)).startsWith(expected));
    }

    // ─── Data Laboratory ─────────────────────────────────────────────

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
        "{'column': 'nope', 'action': 'delete'} | Column not found: nope",
        "{'column': 'group', 'action': 'sideways'} | Unknown action: sideways",
        "{'column': 'group', 'action': 'rename'} | Give the new name in 'new_name'",
        "{'column': 'group', 'action': 'rename', 'new_name': 'score'} | A column named score already exists",
        "{'column': 'group', 'action': 'convert', 'type': 'blob'} | Give 'type': string, integer, long",
        "{'column': 'group', 'action': 'convert'} | Give 'type': string, integer, long",
        "{'column': 'group', 'action': 'fill_empty'} | Give the value to write in 'value'",
        "{'column': 'id', 'action': 'clear'} | The 'Id' column cannot be cleared",
        "{'column': 'id', 'action': 'fill_empty', 'value': 'x'} | The 'Id' column cannot be changed",
        "{'column': 'label', 'action': 'delete'} | Gephi keeps the 'Label' column; it cannot be deleted",
        "{'column': 'label', 'action': 'rename', 'new_name': 'n'} | Gephi",
        "{'column': 'label', 'action': 'convert', 'type': 'integer'} | Gephi",
        "{'column': 'weight', 'action': 'clear', 'target': 'edge'} | The 'Weight' column cannot be cleared",
    })
    void columnEditThatCannotBeMadeSaysWhyAndChangesNothing(String body, String expected) throws Exception {
        final int columns = model().getNodeTable().countColumns();

        String error = refused(post("/datalab/column/edit", body));

        assertTrue(error.startsWith(expected), error);
        assertEquals(columns, model().getNodeTable().countColumns());
        assertEquals("x", node("a").getAttribute("group"));
        assertEquals("Ada Fennimore", node("a").getLabel());
        assertEquals(1.0, edge("a", "b").getWeight(), 1e-9);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
        "{'column': 'group', 'action': 'clear', 'check_only': true}",
        "{'column': 'group', 'action': 'delete', 'check_only': true}",
        "{'column': 'group', 'action': 'rename', 'new_name': 'team', 'check_only': true}",
        "{'column': 'group', 'action': 'convert', 'type': 'integer', 'check_only': true}",
        "{'column': 'group', 'action': 'fill_empty', 'value': 'q', 'check_only': true}",
    })
    void columnEditCheckSaysReadyAndChangesNothing(String body) throws Exception {
        assertEquals("Ready", ok(post("/datalab/column/edit", body)).get("message").getAsString());

        assertEquals("x", node("a").getAttribute("group"));
        assertNull(model().getNodeTable().getColumn("team"));
        assertEquals(String.class, model().getNodeTable().getColumn("group").getTypeClass());
    }

    @Test
    void columnIsClearedFilledRenamedConvertedAndDeleted() throws Exception {
        ok(post("/graph/node/attributes", "{'id': 'a', 'attributes': {'group': null}}"));

        JsonObject filled = ok(post("/datalab/column/edit",
            "{'column': 'group', 'action': 'fill_empty', 'value': 'q'}"));

        assertEquals(1, filled.get("filled").getAsInt());
        assertEquals("q", node("a").getAttribute("group"));
        assertEquals("x", node("b").getAttribute("group"));

        ok(post("/datalab/column/edit", "{'column': 'group', 'action': 'rename', 'new_name': 'team'}"));

        assertFalse(ok(get("/graph/columns")).toString().contains("\"group\""));
        assertEquals("q", value("a", "team"));

        ok(post("/graph/node/attributes", "{'id': 'c', 'attributes': {'year': '1987'}}"));
        JsonObject converted = ok(post("/datalab/column/edit",
            "{'column': 'year', 'action': 'convert', 'type': 'integer'}"));

        assertEquals(0, converted.get("values_lost").getAsInt());
        assertEquals(1987, value("c", "year"));

        JsonObject lossy = ok(post("/datalab/column/edit",
            "{'column': 'team', 'action': 'convert', 'type': 'integer'}"));

        assertEquals(5, lossy.get("values_lost").getAsInt());
        assertTrue(lossy.get("warning").getAsString().contains("could not be read as Integer"), lossy.toString());

        ok(post("/datalab/column/edit", "{'column': 'year', 'action': 'clear'}"));

        assertNull(value("c", "year"));

        ok(post("/datalab/column/edit", "{'column': 'team', 'action': 'delete'}"));

        assertFalse(ok(get("/graph/columns")).toString().contains("team"));
    }

    @Test
    void frequenciesCountEachValueOnNodesAndOnEdges() throws Exception {
        JsonObject nodes = ok(post("/datalab/frequencies", "{'column': 'group'}"));

        assertEquals(5, nodes.get("total").getAsInt());
        assertEquals(2, nodes.get("distinct_values").getAsInt());
        assertEquals(3, nodes.getAsJsonObject("frequencies").get("x").getAsInt());
        assertEquals(2, nodes.getAsJsonObject("frequencies").get("y").getAsInt());

        ok(post("/graph/edge/attributes", "{'source': 'a', 'target': 'b', 'attributes': {'kind': 'kin'}}"));
        JsonObject edges = ok(post("/datalab/frequencies", "{'column': 'kind', 'target': 'edge'}"));

        assertEquals("edge", edges.get("target").getAsString());
        assertEquals(1, edges.getAsJsonObject("frequencies").get("kin").getAsInt());
    }

    @Test
    void duplicatesGroupTheRowsThatShareAValue() throws Exception {
        ok(post("/graph/node/label", "{'id': 'b', 'label': 'ada fennimore'}"));

        JsonObject loose = ok(post("/datalab/duplicates", "{'column': 'label'}"));
        JsonObject strict = ok(post("/datalab/duplicates", "{'column': 'label', 'case_sensitive': true}"));

        assertEquals(1, loose.get("group_count").getAsInt());
        assertEquals("[[\"a\",\"b\"]]", loose.getAsJsonArray("duplicate_groups").toString());
        assertEquals(0, strict.get("group_count").getAsInt());
    }

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
        "/datalab/frequencies | {'column': 'nope'} | Column not found: nope",
        "/datalab/duplicates | {'column': 'nope'} | Column not found: nope",
        "/datalab/regex-column | {'column': 'nope', 'new_column': 'n', 'regex': 'x'} | Column not found: nope",
        "/datalab/regex-column | {'column': 'label', 'new_column': 'n', 'regex': '('} | Invalid regex: ",
        "/datalab/merge-nodes | {'ids': []} | Missing 'ids'",
        "/datalab/merge-nodes | {'ids': ['a', 'zz']} | Node not found: zz",
        "/datalab/merge-nodes | {'ids': ['a', 'b'], 'into': 'zz'} | Merge target node not found: zz",
    })
    void dataLaboratoryRequestThatCannotBeMetSaysWhy(String path, String body, String expected) throws Exception {
        final int columns = model().getNodeTable().countColumns();

        String error = refused(post(path, body));

        assertTrue(error.startsWith(expected), error);
        assertEquals(columns, model().getNodeTable().countColumns());
        assertEquals(5, graph().getNodeCount());
        assertEquals(4, graph().getEdgeCount());
    }

    @Test
    void regexColumnMarksTheRowsThatMatch() throws Exception {
        JsonObject r = ok(post("/datalab/regex-column",
            "{'column': 'label', 'new_column': 'named', 'regex': 'Ada.*'}"));

        assertEquals(1, r.get("matched").getAsInt());
        assertEquals(5, r.get("rows").getAsInt());
        assertFalse(r.has("warning"));
        assertEquals(Boolean.TRUE, value("a", "named"));
        assertEquals(Boolean.FALSE, value("b", "named"));
    }

    @Test
    void regexColumnUnderANameAlreadyTakenIsRefusedAndTheColumnIsKept() throws Exception {
        ok(post("/datalab/regex-column", "{'column': 'label', 'new_column': 'named', 'regex': 'Ada.*'}"));
        final int columns = model().getNodeTable().countColumns();

        String error = refused(post("/datalab/regex-column",
            "{'column': 'label', 'new_column': 'named', 'regex': 'b'}"));
        String existing = refused(post("/datalab/regex-column",
            "{'column': 'label', 'new_column': 'group', 'regex': 'b'}"));

        assertEquals("A column named named already exists", error);
        assertEquals("A column named group already exists", existing);
        assertEquals(columns, model().getNodeTable().countColumns());
        assertEquals(Boolean.TRUE, value("a", "named"), "the first column's values were replaced");
        assertEquals(Boolean.FALSE, value("b", "named"));
        assertEquals("x", value("a", "group"));
    }

    @Test
    void regexColumnThatMatchesNothingWarnsThatTheWholeValueMustMatch() throws Exception {
        JsonObject r = ok(post("/datalab/regex-column",
            "{'column': 'label', 'new_column': 'named', 'regex': 'Fenn'}"));

        assertEquals(0, r.get("matched").getAsInt());
        assertTrue(r.get("warning").getAsString().contains("whole value"), r.toString());
    }
}
