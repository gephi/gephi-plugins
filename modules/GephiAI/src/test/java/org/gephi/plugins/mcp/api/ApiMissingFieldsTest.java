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

import com.google.gson.JsonObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Requests that leave out what an endpoint needs, whether by sending no body at all or a body
 * with only some of the fields: each is refused by name before anything is changed. And the
 * values an endpoint falls back on when an optional field is left out or sent as null.
 */
class ApiMissingFieldsTest extends ApiTestBase {

    @BeforeEach
    void start() throws Exception {
        network();
    }

    /** Each row: path, the fields sent ("-" for no body at all), the refusal. */
    @ParameterizedTest(name = "{0} {1}")
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
        "/perspective/switch | - | Missing 'name'",
        "/perspective/switch | {} | Missing 'name'",
        "/project/open | - | Missing 'file' parameter",
        "/project/save | - | Missing 'file' parameter",
        "/project/save | {'name': 'x'} | Missing 'file' parameter",
        "/workspace/switch | - | Missing 'index'",
        "/workspace/switch | {} | Missing 'index'",
        "/workspace/duplicate | - | Missing 'index'",
        "/workspace/duplicate | {} | Missing 'index'",
        "/workspace/rename | - | Missing 'index' or 'name'",
        "/workspace/rename | {'index': 0} | Missing 'index' or 'name'",
        "/workspace/rename | {'name': 'x'} | Missing 'index' or 'name'",
        "/graph/node/add | - | Missing 'id' parameter",
        "/graph/node/add | {'label': 'x'} | Missing 'id' parameter",
        "/graph/nodes/add | - | Missing 'nodes' array",
        "/graph/nodes/add | {} | Missing 'nodes' array",
        "/graph/nodes/remove | - | Missing 'ids' array",
        "/graph/nodes/remove | {} | Missing 'ids' array",
        "/graph/node/label | - | Missing 'id' or 'label'",
        "/graph/node/label | {'id': 'a'} | Missing 'id' or 'label'",
        "/graph/node/label | {'label': 'x'} | Missing 'id' or 'label'",
        "/graph/node/position | - | Missing 'id'",
        "/graph/node/position | {'x': 1, 'y': 2} | Missing 'id'",
        "/graph/nodes/positions | - | Missing 'positions' array",
        "/graph/nodes/positions | {} | Missing 'positions' array",
        "/graph/edge/add | - | Missing 'source' or 'target'",
        "/graph/edge/add | {'source': 'd'} | Missing 'source' or 'target'",
        "/graph/edge/add | {'target': 'e'} | Missing 'source' or 'target'",
        "/graph/edges/add | - | Missing 'edges' array",
        "/graph/edges/add | {} | Missing 'edges' array",
        "/graph/edge/remove | - | Missing 'source' or 'target'",
        "/graph/edge/remove | {'source': 'a'} | Missing 'source' or 'target'",
        "/graph/edge/remove | {'target': 'b'} | Missing 'source' or 'target'",
        "/graph/edges/remove | - | Missing 'edges' array",
        "/graph/edges/remove | {} | Missing 'edges' array",
        "/graph/edge/weight | - | Missing 'source', 'target', or 'weight'",
        "/graph/edge/weight | {'target': 'b', 'weight': 2} | Missing 'source', 'target', or 'weight'",
        "/graph/edge/weight | {'source': 'a', 'weight': 2} | Missing 'source', 'target', or 'weight'",
        "/graph/edge/weight | {'source': 'a', 'target': 'b'} | Missing 'source', 'target', or 'weight'",
        "/graph/edge/label | - | Missing 'source', 'target', or 'label'",
        "/graph/edge/label | {'target': 'b', 'label': 'x'} | Missing 'source', 'target', or 'label'",
        "/graph/edge/label | {'source': 'a', 'label': 'x'} | Missing 'source', 'target', or 'label'",
        "/graph/edge/label | {'source': 'a', 'target': 'b'} | Missing 'source', 'target', or 'label'",
        "/graph/columns/add | - | Missing 'name' or 'type'",
        "/graph/columns/add | {'name': 'n'} | Missing 'name' or 'type'",
        "/graph/columns/add | {'type': 'string'} | Missing 'name' or 'type'",
        "/graph/node/attributes | - | Missing 'id' or 'attributes'",
        "/graph/node/attributes | {'id': 'a'} | Missing 'id' or 'attributes'",
        "/graph/node/attributes | {'attributes': {'group': 'q'}} | Missing 'id' or 'attributes'",
        "/graph/nodes/attributes | - | Missing 'updates' array",
        "/graph/nodes/attributes | {} | Missing 'updates' array",
        "/graph/edge/attributes | - | Missing 'source', 'target', or 'attributes'",
        "/graph/edge/attributes | {'target': 'b', 'attributes': {}} | Missing 'source', 'target', or 'attributes'",
        "/graph/edge/attributes | {'source': 'a', 'attributes': {}} | Missing 'source', 'target', or 'attributes'",
        "/graph/edge/attributes | {'source': 'a', 'target': 'b'} | Missing 'source', 'target', or 'attributes'",
        "/appearance/node/color | - | Missing 'id'",
        "/appearance/node/color | {'r': 1} | Missing 'id'",
        "/appearance/node/size | - | Missing 'id' or 'size'",
        "/appearance/node/size | {'id': 'a'} | Missing 'id' or 'size'",
        "/appearance/node/size | {'size': 3} | Missing 'id' or 'size'",
        "/appearance/edge/color | - | Missing 'source' or 'target'",
        "/appearance/edge/color | {'source': 'a'} | Missing 'source' or 'target'",
        "/appearance/edge/color | {'target': 'b'} | Missing 'source' or 'target'",
        "/appearance/nodes/color | - | Missing 'nodes' array",
        "/appearance/nodes/color | {} | Missing 'nodes' array",
        "/appearance/partition/color | - | Missing 'column'",
        "/appearance/partition/color | {} | Missing 'column'",
        "/appearance/edge/partition-color | - | Missing 'column'",
        "/appearance/edge/partition-color | {} | Missing 'column'",
        "/appearance/ranking/color | - | Missing 'column'",
        "/appearance/ranking/color | {} | Missing 'column'",
        "/appearance/ranking/size | - | Missing 'column'",
        "/appearance/ranking/size | {} | Missing 'column'",
        "/layout/run | - | Missing 'algorithm'",
        "/layout/run | {'iterations': 5} | Missing 'algorithm'",
        "/layout/properties | - | Missing 'algorithm' or 'properties'",
        "/layout/properties | {'algorithm': 'forceatlas2'} | Missing 'algorithm' or 'properties'",
        "/layout/properties | {'properties': {}} | Missing 'algorithm' or 'properties'",
        "/statistics/run | - | Missing 'name'",
        "/statistics/run | {} | Missing 'name'",
        "/filter/ego-network | - | Missing 'node_id'",
        "/filter/ego-network | {'depth': 1} | Missing 'node_id'",
        "/filter/apply | - | Missing 'name'",
        "/filter/apply | {'params': {}} | Missing 'name'",
        "/filter/combine | - | Missing 'filters' list",
        "/filter/combine | {} | Missing 'filters' list",
        "/time/from-columns | - | Missing body",
        "/time/slice | - | Missing 'start' or 'end'",
        "/time/slice | {'start': 1} | Missing 'start' or 'end'",
        "/time/slice | {'end': 2} | Missing 'start' or 'end'",
        "/graph/shortest-path | - | Missing 'source' or 'target'",
        "/graph/shortest-path | {'source': 'a'} | Missing 'source' or 'target'",
        "/graph/shortest-path | {'target': 'd'} | Missing 'source' or 'target'",
        "/datalab/column/edit | - | Missing 'column' or 'action'",
        "/datalab/column/edit | {'column': 'group'} | Missing 'column' or 'action'",
        "/datalab/column/edit | {'action': 'delete'} | Missing 'column' or 'action'",
        "/datalab/frequencies | - | Missing 'column'",
        "/datalab/frequencies | {} | Missing 'column'",
        "/datalab/duplicates | - | Missing 'column'",
        "/datalab/duplicates | {} | Missing 'column'",
        "/datalab/merge-nodes | - | Missing 'ids'",
        "/datalab/merge-nodes | {'into': 'a'} | Missing 'ids'",
        "/datalab/regex-column | - | Missing 'column', 'new_column', or 'regex'",
        "/datalab/regex-column | {'new_column': 'n', 'regex': 'x'} | Missing 'column', 'new_column', or 'regex'",
        "/datalab/regex-column | {'column': 'label', 'regex': 'x'} | Missing 'column', 'new_column', or 'regex'",
        "/datalab/regex-column | {'column': 'label', 'new_column': 'n'} | Missing 'column', 'new_column', or 'regex'",
        "/preview/settings | - | Missing request body",
        "/export/format | - | Missing 'file' or 'format'",
        "/export/format | {'file': '/tmp/gephi-ai-test-never-written.gml'} | Missing 'file' or 'format'",
        "/export/format | {'format': 'gml'} | Missing 'file' or 'format'",
        "/export/png | - | Missing 'file'",
        "/export/png | {'width': 10} | Missing 'file'",
        "/export/screenshot | - | Missing 'file'",
        "/export/screenshot | {'scale': 1} | Missing 'file'",
        "/export/pdf | - | Missing 'file'",
        "/export/pdf | {} | Missing 'file'",
        "/export/svg | - | Missing 'file'",
        "/export/svg | {} | Missing 'file'",
        "/export/graphml | - | Missing 'file'",
        "/export/graphml | {'visible': true} | Missing 'file'",
        "/export/csv | - | Missing 'file'",
        "/export/csv | {'target': 'edges'} | Missing 'file'",
        "/import/gexf | - | Missing 'file'",
        "/import/gexf | {'mode': 'append'} | Missing 'file'",
        "/import/graphml | - | Missing 'file'",
        "/import/graphml | {} | Missing 'file'",
        "/import/csv | - | Missing 'file'",
        "/import/csv | {} | Missing 'file'",
        "/import/file | - | Missing 'file'",
        "/import/file | {} | Missing 'file'",
        "/graph/generate | - | Missing 'model' or 'nodes'",
        "/graph/generate | {'model': 'random'} | Missing 'model' or 'nodes'",
        "/graph/generate | {'nodes': 5} | Missing 'model' or 'nodes'",
    })
    void requestWithoutWhatItNeedsIsRefusedByNameAndChangesNothing(String path, String body, String expected)
        throws Exception {
        String error = refused(post(path, "-".equals(body) ? null : body));

        assertEquals(expected, error);
        assertEquals(5, graph().getNodeCount());
        assertEquals(4, graph().getEdgeCount());
        assertEquals("Ada Fennimore", graph().getNode("a").getLabel());
        assertEquals(1, ok(get("/workspace/list")).getAsJsonArray("workspaces").size());
    }

    @Test
    void deleteOfANodeWithoutAnIdIsNotAnEndpoint() throws Exception {
        assertTrue(refused(call("DELETE", "/graph/node/", null)).startsWith("Unknown endpoint"));
        assertEquals(5, graph().getNodeCount());
    }

    @Test
    void optionalFieldsSentAsNullAreReadAsLeftOut() throws Exception {
        ok(post("/appearance/node/size", "{'id': 'a', 'size': 40}"));

        ok(post("/appearance/reset", "{'size': null}"));
        JsonObject sized = ok(post("/appearance/ranking/size", "{'column': 'score', 'cap': null}"));
        JsonObject made = ok(post("/graph/generate",
            "{'model': 'random', 'nodes': 4, 'wiring_probability': null, 'seed': null, 'edges_per_node': null}"));

        assertFalse(sized.has("cap"), sized.toString());
        assertEquals(4, made.get("node_count").getAsInt());
        assertFalse(made.get("reproducible").getAsBoolean());
    }

    @Test
    void rankingSizeDefaultsRunFromFiveToFifty() throws Exception {
        ok(post("/appearance/ranking/size", "{'column': 'score'}"));

        assertEquals(5f, graph().getNode("a").size(), 1e-4);
        assertEquals(50f, graph().getNode("e").size(), 1e-4);
    }

    @Test
    void rankingColourDefaultsRunFromPaleYellowToRed() throws Exception {
        ok(post("/appearance/ranking/color", "{'column': 'score'}"));

        assertEquals(new java.awt.Color(255, 255, 200), graph().getNode("a").getColor());
        assertEquals(new java.awt.Color(255, 0, 0), graph().getNode("e").getColor());
    }

    @Test
    void nodeColourWithoutChannelsIsOpaqueBlack() throws Exception {
        ok(post("/appearance/node/color", "{'id': 'a'}"));

        assertEquals(new java.awt.Color(0, 0, 0, 255), graph().getNode("a").getColor());
    }

    @Test
    void layoutRunsWithoutAnIterationCountOrProperties() throws Exception {
        JsonObject r = ok(post("/layout/run", "{'algorithm': 'Random Layout'}"));

        assertEquals("Random Layout", r.get("layout").getAsString());
        assertEquals(1000, r.get("iterations").getAsInt());
        ok(post("/layout/stop", null));
    }

    @Test
    void edgeThicknessDefaultsRunFromOneToFive() throws Exception {
        JsonObject r = ok(post("/appearance/edge/thickness-by-weight", null));

        assertEquals(1.0, r.get("min_thickness").getAsDouble(), 1e-6);
        assertEquals(5.0, r.get("max_thickness").getAsDouble(), 1e-6);
        assertEquals(1.0, ok(post("/appearance/edge/thickness-by-weight", "{'max_thickness': 9}"))
            .get("min_thickness").getAsDouble(), 1e-6);
    }

    @Test
    void modularityRunsWithNoBodyAtResolutionOne() throws Exception {
        JsonObject r = ok(post("/statistics/modularity", null));

        assertTrue(r.get("report_html").getAsString().contains("Resolution:  1.0"), r.toString());
    }

    @Test
    void egoNetworkDefaultsToTheNodeAndItsNeighbours() throws Exception {
        JsonObject r = ok(post("/filter/ego-network", "{'node_id': 'a'}"));

        assertEquals(3, r.get("kept_nodes").getAsInt());
        assertEquals(3, graph().getNodeCount());
    }

    @Test
    void pagingReadsLimitAndOffsetAndIgnoresWhatItCannotRead() throws Exception {
        assertEquals(5, ok(get("/graph/nodes")).get("count").getAsInt());
        assertEquals(2, ok(get("/graph/nodes?limit=2&offset=1")).get("count").getAsInt());
        assertEquals(5, ok(get("/graph/nodes?limit=abc&offset=xyz")).get("count").getAsInt());
        assertEquals(0, ok(get("/graph/nodes?offset=99")).get("count").getAsInt());
        assertEquals(4, ok(get("/graph/edges")).get("count").getAsInt());
        assertEquals(1, ok(get("/graph/edges?limit=1&offset=3&visible=true")).get("count").getAsInt());
        assertEquals(5, ok(get("/graph/nodes?min=abc&max=")).get("count").getAsInt());
    }

    @Test
    void nodeQueriesFilterSortAndChooseColumns() throws Exception {
        JsonObject byValue = ok(get("/graph/nodes?column=group&value=y"));
        JsonObject byRange = ok(get("/graph/nodes?column=score&min=2&max=4&sort_by=score&descending=false"));
        final JsonObject byText = ok(get("/graph/nodes?column=label&contains=fenn&columns=score"));

        assertEquals(2, byValue.get("matches").getAsInt());
        assertEquals(3, byRange.get("matches").getAsInt());
        assertEquals("b", byRange.getAsJsonArray("nodes").get(0).getAsJsonObject().get("id").getAsString());
        assertEquals(1, byText.get("matches").getAsInt());
        JsonObject attributes = byText.getAsJsonArray("nodes").get(0).getAsJsonObject().getAsJsonObject("attributes");
        assertTrue(attributes.has("score") && !attributes.has("group"), attributes.toString());
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(delimiter = '|', value = {
        "/graph/nodes?value=x | Name the column to search with 'column'",
        "/graph/nodes?column=nope&value=x | Column not found",
        "/graph/nodes?sort_by=nope | Column not found for sort_by: nope",
    })
    void nodeQueryThatCannotBeRunSaysWhy(String path, String expected) throws Exception {
        assertTrue(refused(get(path)).startsWith(expected));
    }
}
