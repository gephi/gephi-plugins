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

import com.google.gson.JsonObject;
import org.gephi.graph.api.Column;
import org.gephi.graph.api.Edge;
import org.gephi.graph.api.Node;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Requests that carry a list of entries. Every entry is read before any is applied: one that
 * cannot be read is named by its place in the list and nothing in the graph changes, though
 * the entries before it were good.
 */
class ApiBatchValidationTest extends ApiTestBase {

    @BeforeEach
    void start() throws Exception {
        network();
    }

    /** Everything a batch request can change, as text. */
    private static String state() {
        StringBuilder sb = new StringBuilder();
        Column[] columns = model().getNodeTable().toArray();
        for (Node n : graph().getNodes().toArray()) {
            sb.append(n.getId()).append(' ').append(n.x()).append(' ').append(n.y()).append(' ').append(n.getColor());
            for (Column c : columns) {
                sb.append(' ').append(n.getAttribute(c));
            }
            sb.append('\n');
        }
        for (Edge e : graph().getEdges().toArray()) {
            sb.append(e.getSource().getId()).append('-').append(e.getTarget().getId()).append(' ')
                .append(e.getWeight()).append('\n');
        }
        return sb.toString();
    }

    /** Each row: the endpoint, a list whose first entry is good, and what is said of the bad one. */
    @ParameterizedTest(name = "{0} {1}")
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
        "/graph/nodes/add | {'nodes': [{'id': 'n1'}, 'n2']} | nodes[1] is not an object",
        "/graph/nodes/add | {'nodes': [{'id': 'n1'}, null]} | nodes[1] is not an object",
        "/graph/nodes/add | {'nodes': [{'id': 'n1'}, {'id': {'x': 1}}]} | nodes[1]: 'id' must be text or a number",
        "/graph/nodes/add | {'nodes': [{'id': 'n1'}, {'id': 'n2', 'label': ['L']}]}"
            + " | nodes[1]: 'label' must be text or a number",
        "/graph/nodes/add | {'nodes': [{'id': 'n1'}, {'id': 'n2', 'attributes': 'kind'}]}"
            + " | nodes[1]: 'attributes' must be an object",
        "/graph/nodes/positions | {'positions': [{'id': 'a', 'x': 1, 'y': 2}, {'id': 'b', 'x': 'left', 'y': 2}]}"
            + " | positions[1]: 'x' must be a number",
        "/graph/nodes/positions | {'positions': [{'id': 'a', 'x': 1, 'y': 2}, {'id': 'b', 'x': 3}]}"
            + " | positions[1] has no 'y'",
        "/graph/nodes/positions | {'positions': [{'id': 'a', 'x': 1, 'y': 2}, 5]} | positions[1] is not an object",
        "/graph/edges/add | {'edges': [{'source': 'd', 'target': 'e'}, "
            + "{'source': 'a', 'target': 'e', 'weight': 'heavy'}]}"
            + " | edges[1]: 'weight' must be a number",
        "/graph/edges/add | {'edges': [{'source': 'd', 'target': 'e'}, "
            + "{'source': 'a', 'target': 'e', 'directed': 'yes'}]}"
            + " | edges[1]: 'directed' must be true or false",
        "/graph/edges/add | {'edges': [{'source': 'd', 'target': 'e'}, "
            + "{'source': 'a', 'target': 'e', 'attributes': [1]}]}"
            + " | edges[1]: 'attributes' must be an object",
        "/graph/edges/add | {'edges': [{'source': 'd', 'target': 'e'}, {'source': ['a'], 'target': 'e'}]}"
            + " | edges[1]: 'source' must be text or a number",
        "/graph/edges/remove | {'edges': [{'source': 'a', 'target': 'b'}, 7]} | edges[1] is not an object",
        "/graph/edges/remove | {'edges': [{'source': 'a', 'target': 'b'}, {'source': 'b', 'target': {'id': 'c'}}]}"
            + " | edges[1]: 'target' must be text or a number",
        "/graph/nodes/attributes | {'updates': [{'id': 'a', 'attributes': {'group': 'q'}}, "
            + "{'id': 'b', 'attributes': 'q'}]}"
            + " | updates[1]: 'attributes' must be an object",
        "/graph/nodes/attributes | {'updates': [{'id': 'a', 'attributes': {'group': 'q'}}, 'b']}"
            + " | updates[1] is not an object",
        "/appearance/nodes/color | {'nodes': [{'id': 'a', 'r': 1, 'g': 2, 'b': 3}, {'id': 'b', 'r': 1, 'g': 2}]}"
            + " | nodes[1] has no 'b'",
        "/appearance/nodes/color | {'nodes': [{'id': 'a', 'r': 1, 'g': 2, 'b': 3}, "
            + "{'id': 'b', 'r': 300, 'g': 2, 'b': 3}]}"
            + " | nodes[1]: 'r' must be a whole number from 0 to 255",
        "/appearance/nodes/color | {'nodes': [{'id': 'a', 'r': 1, 'g': 2, 'b': 3}, "
            + "{'id': 'b', 'r': 1, 'g': 2, 'b': 3, 'a': 'half'}]}"
            + " | nodes[1]: 'a' must be a whole number from 0 to 255",
        "/graph/nodes/remove | {'ids': ['a', {'id': 'b'}]} | ids[1] must be text or a number",
        "/datalab/merge-nodes | {'ids': ['a', ['b']]} | ids[1] must be text or a number",
    })
    void entryThatCannotBeReadIsNamedAndNothingIsChanged(String path, String body, String problem) throws Exception {
        final String before = state();

        String error = refused(post(path, body));

        assertEquals(problem + ". Nothing was changed.", error);
        assertEquals(before, state());
    }

    @Test
    void valueGivenAsNullIsReadAsLeftOut() throws Exception {
        JsonObject edges = ok(post("/graph/edges/add",
            "{'edges': [{'source': 'd', 'target': 'e', 'weight': null, 'label': null, 'attributes': null}]}"));
        JsonObject colours = ok(post("/appearance/nodes/color",
            "{'nodes': [{'id': 'a', 'r': 1, 'g': 2, 'b': 3, 'a': null}]}"));

        assertEquals(1, edges.get("added").getAsInt());
        assertEquals(1, colours.get("set").getAsInt());
        assertEquals(new java.awt.Color(1, 2, 3), graph().getNode("a").getColor());
    }
}
