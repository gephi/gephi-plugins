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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Every endpoint with no project open in Gephi: the ones that need a graph say that none is
 * open and open none themselves, and the ones that do not need one still answer.
 */
class ApiNoProjectTest extends ApiTestBase {

    @BeforeEach
    void closeTheProject() {
        noProject();
    }

    /** Each row: method, path, body ("-" for none). The bodies are complete: only the project is missing. */
    @ParameterizedTest(name = "{0} {1}")
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
        "GET | /workspace/list | -",
        "POST | /workspace/new | -",
        "POST | /workspace/switch | {'index': 0}",
        "DELETE | /workspace/delete?index=0 | -",
        "POST | /workspace/duplicate | {'index': 0}",
        "POST | /workspace/rename | {'index': 0, 'name': 'x'}",
        "POST | /graph/node/add | {'id': 'a'}",
        "POST | /graph/nodes/add | {'nodes': [{'id': 'a'}]}",
        "DELETE | /graph/node/a | -",
        "POST | /graph/nodes/remove | {'ids': ['a']}",
        "GET | /graph/nodes | -",
        "GET | /graph/node/get/a | -",
        "POST | /graph/node/label | {'id': 'a', 'label': 'x'}",
        "POST | /graph/node/position | {'id': 'a', 'x': 1, 'y': 2}",
        "POST | /graph/nodes/positions | {'positions': [{'id': 'a', 'x': 1, 'y': 2}]}",
        "POST | /graph/edge/add | {'source': 'a', 'target': 'b'}",
        "POST | /graph/edges/add | {'edges': [{'source': 'a', 'target': 'b'}]}",
        "POST | /graph/edge/remove | {'source': 'a', 'target': 'b'}",
        "POST | /graph/edges/remove | {'edges': [{'source': 'a', 'target': 'b'}]}",
        "POST | /graph/edge/weight | {'source': 'a', 'target': 'b', 'weight': 1}",
        "POST | /graph/edge/label | {'source': 'a', 'target': 'b', 'label': 'l'}",
        "GET | /graph/edges | -",
        "GET | /graph/stats | -",
        "GET | /graph/type | -",
        "GET | /graph/columns | -",
        "POST | /graph/columns/add | {'name': 'n', 'type': 'string'}",
        "POST | /graph/node/attributes | {'id': 'a', 'attributes': {'k': 1}}",
        "POST | /graph/nodes/attributes | {'updates': [{'id': 'a', 'attributes': {'k': 1}}]}",
        "POST | /graph/edge/attributes | {'source': 'a', 'target': 'b', 'attributes': {'k': 1}}",
        "POST | /appearance/node/color | {'id': 'a', 'r': 1, 'g': 2, 'b': 3}",
        "POST | /appearance/node/size | {'id': 'a', 'size': 1}",
        "POST | /appearance/edge/color | {'source': 'a', 'target': 'b'}",
        "POST | /appearance/nodes/color | {'nodes': [{'id': 'a', 'r': 1, 'g': 2, 'b': 3}]}",
        "POST | /appearance/reset | -",
        "POST | /appearance/partition/color | {'column': 'group'}",
        "POST | /appearance/edge/partition-color | {'column': 'kind'}",
        "POST | /appearance/ranking/color | {'column': 'score'}",
        "POST | /appearance/ranking/size | {'column': 'score'}",
        "POST | /appearance/edge/thickness-by-weight | -",
        "POST | /layout/run | {'algorithm': 'random'}",
        "POST | /layout/properties | {'algorithm': 'forceatlas2', 'properties': {'gravity': 2}}",
        "POST | /statistics/modularity | -",
        "POST | /statistics/run | {'name': 'Degree'}",
        "POST | /statistics/degree | -",
        "POST | /statistics/betweenness | -",
        "POST | /statistics/pagerank | -",
        "POST | /statistics/connected-components | -",
        "POST | /statistics/clustering-coefficient | -",
        "POST | /statistics/avg-path-length | -",
        "POST | /statistics/hits | -",
        "POST | /statistics/eigenvector | -",
        "POST | /graph/clear | -",
        "POST | /filter/degree | {'min': 1}",
        "POST | /filter/edge-weight | {'min': 1}",
        "POST | /filter/remove-isolates | -",
        "POST | /filter/ego-network | {'node_id': 'a'}",
        "POST | /filter/giant-component | -",
        "POST | /filter/reset | -",
        "GET | /filter/list | -",
        "POST | /filter/apply | {'name': 'Degree Range', 'params': {'range': [1, 2]}}",
        "POST | /filter/combine | {'filters': [{'name': 'Degree Range', 'params': {'range': [1, 2]}}]}",
        "POST | /time/from-columns | {'start': 'score'}",
        "POST | /time/slice | {'start': 1, 'end': 2}",
        "POST | /graph/shortest-path | {'source': 'a', 'target': 'b'}",
        "POST | /datalab/column/edit | {'column': 'group', 'action': 'clear'}",
        "POST | /datalab/frequencies | {'column': 'group'}",
        "POST | /datalab/duplicates | {'column': 'group'}",
        "POST | /datalab/merge-nodes | {'ids': ['a', 'b']}",
        "POST | /datalab/regex-column | {'column': 'group', 'new_column': 'n', 'regex': 'x'}",
        "GET | /timeline | -",
        "GET | /preview/settings | -",
        "POST | /preview/settings | {'node.label.show': true}",
        "POST | /export/gexf | -",
        "POST | /export/gexf | {'file': '/tmp/gephi-ai-test-never-written.gexf'}",
        "POST | /export/format | {'file': '/tmp/gephi-ai-test-never-written.gml', 'format': 'gml'}",
        "POST | /export/png | {'file': '/tmp/gephi-ai-test-never-written.png'}",
        "POST | /export/screenshot | {'file': '/tmp/gephi-ai-test-never-written-shot.png'}",
        "POST | /export/pdf | {'file': '/tmp/gephi-ai-test-never-written.pdf'}",
        "POST | /export/svg | {'file': '/tmp/gephi-ai-test-never-written.svg'}",
        "POST | /export/graphml | {'file': '/tmp/gephi-ai-test-never-written.graphml'}",
        "POST | /export/csv | {'file': '/tmp/gephi-ai-test-never-written.csv'}",
        "POST | /project/save | {'file': '/tmp/gephi-ai-test-never-written.gephi'}",
    })
    void endpointThatNeedsAGraphSaysNoneIsOpen(String method, String path, String body) throws Exception {
        String error = refused(call(method, path, "-".equals(body) ? null : body));

        assertTrue(error.equals("No project open") || error.equals("No workspace open"), error);
        assertNull(projects().getCurrentProject(), "a refused request opened a project");
    }

    @Test
    void refusedExportsWriteNoFile() throws Exception {
        java.io.File never = new java.io.File("/tmp/gephi-ai-test-never-written.gexf");

        refused(post("/export/gexf", "{'file': '/tmp/gephi-ai-test-never-written.gexf'}"));

        assertFalse(never.exists());
    }

    @Test
    void healthSaysThereIsNoGraphToLock() throws Exception {
        JsonObject r = ok(get("/health"));

        assertEquals("none", r.get("graph_lock").getAsString());
        assertEquals(-1, r.getAsJsonObject("graph_lock_stats").get("readers").getAsInt());
        assertEquals(-1, r.getAsJsonObject("graph_lock_stats").get("queued").getAsInt());
        assertFalse(r.getAsJsonObject("graph_lock_stats").get("write_locked").getAsBoolean());
        assertEquals("not_started", r.getAsJsonObject("renderer").get("state").getAsString());
    }

    @Test
    void projectInfoReportsNoProject() throws Exception {
        JsonObject r = ok(get("/project/info"));

        assertFalse(r.get("has_project").getAsBoolean());
        assertFalse(r.has("node_count"));
    }

    @Test
    void listingsThatNeedNoGraphStillAnswer() throws Exception {
        assertTrue(ok(get("/layout/available")).getAsJsonArray("layouts").toString().contains("ForceAtlas 2"));
        assertTrue(ok(get("/statistics/available")).getAsJsonArray("statistics").toString().contains("Modularity"));
        assertFalse(ok(get("/layout/status")).get("running").getAsBoolean());
        assertEquals("No layout running", ok(post("/layout/stop", null)).get("message").getAsString());
        JsonObject stop = ok(post("/statistics/stop", null));
        assertEquals("No statistic is running", stop.get("message").getAsString());
        assertEquals(0, stop.getAsJsonArray("stopped").size());
        JsonObject props = ok(get("/layout/properties?algorithm=forceatlas2"));
        assertTrue(props.getAsJsonArray("properties").toString().contains("\"key\":\"gravity\""), props.toString());
    }

    @Test
    void missingFilesAreNamedBeforeAnyProjectIsNeeded() throws Exception {
        assertEquals("File not found: /nonexistent/net.gexf",
            refused(post("/import/file", "{'file': '/nonexistent/net.gexf'}")));
        assertEquals("File not found: /nonexistent/p.gephi",
            refused(post("/project/open", "{'file': '/nonexistent/p.gephi'}")));
        assertNull(projects().getCurrentProject());
    }

    @Test
    void newProjectOpensOneWithAnEmptyWorkspace() throws Exception {
        JsonObject created = ok(post("/project/new", null));

        assertEquals(projects().getCurrentWorkspace().getId(), created.get("workspace_id").getAsInt());
        JsonObject info = ok(get("/project/info"));
        assertTrue(info.get("has_project").getAsBoolean());
        assertEquals(0, info.get("node_count").getAsInt());
        assertEquals(0, info.get("edge_count").getAsInt());
        assertEquals("ok", ok(get("/health")).get("graph_lock").getAsString());
    }

    @Test
    void generatingAGraphOpensAProjectForIt() throws Exception {
        JsonObject r = ok(post("/graph/generate", "{'model': 'random', 'nodes': 6, 'wiring_probability': 1.0}"));

        assertEquals(6, r.get("node_count").getAsInt());
        assertEquals(15, r.get("edge_count").getAsInt());
        assertEquals(6, graph().getNodeCount());
        assertEquals(15, graph().getEdgeCount());
    }
}
