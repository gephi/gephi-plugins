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

import org.gephi.graph.api.Node;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Values a request can carry that make no sense for their field: an empty id or name, a size
 * below zero, a smallest size above the largest, and text where an object of settings belongs.
 * Each is refused by name and leaves the graph and the workspaces as they were.
 */
class ApiRefusedValuesTest extends ApiTestBase {

    @BeforeEach
    void start() throws Exception {
        network();
    }

    private static String state() throws Exception {
        StringBuilder sb = new StringBuilder(ok(get("/workspace/list")).toString());
        for (Node n : graph().getNodes().toArray()) {
            sb.append('\n').append(n.getId()).append(' ').append(n.size()).append(' ').append(n.getColor())
                .append(' ').append(n.x()).append(' ').append(n.y());
        }
        return sb.toString();
    }

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
        "/graph/node/add | {'id': ''} | Node id must not be empty",
        "/graph/node/add | {'id': '   ', 'label': 'Nobody'} | Node id must not be empty",
        "/graph/nodes/add | {'nodes': [{'id': 'n1'}, {'id': ''}]}"
            + " | nodes[1]: 'id' must not be empty. Nothing was changed.",
        "/appearance/node/size | {'id': 'a', 'size': -3} | 'size' must be 0 or more, not -3.0",
        "/appearance/reset | {'r': 1, 'g': 2, 'b': 3, 'size': -1} | 'size' must be 0 or more, not -1.0",
        "/appearance/ranking/size | {'column': 'score', 'min_size': -1} | 'min_size' must be 0 or more, not -1.0",
        "/appearance/ranking/size | {'column': 'score', 'min_size': 30, 'max_size': 10}"
            + " | 'min_size' (30.0) must not be greater than 'max_size' (10.0)",
        "/workspace/rename | {'index': 0, 'name': ''} | Workspace name must not be empty",
        "/workspace/rename | {'index': 0, 'name': '   '} | Workspace name must not be empty",
        "/graph/node/add | {'id': 'n9', 'attributes': 'kind'} | 'attributes' must be an object",
        "/appearance/partition/color | {'column': 'group', 'colors': 'bright'} | 'colors' must be an object",
        "/appearance/edge/partition-color | {'column': 'weight', 'colors': [1, 2]} | 'colors' must be an object",
        "/statistics/run | {'name': 'Degree', 'params': 'x'} | 'params' must be an object",
        "/layout/run | {'algorithm': 'forceatlas2', 'iterations': 5, 'properties': 'fast'}"
            + " | 'properties' must be an object",
    })
    void valueThatMakesNoSenseIsRefusedByNameAndNothingIsChanged(String path, String body, String expected)
        throws Exception {
        final String before = state();

        String error = refused(post(path, body));

        assertEquals(expected, error);
        assertEquals(before, state());
    }
}
