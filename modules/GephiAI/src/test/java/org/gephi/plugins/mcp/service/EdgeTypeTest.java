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

package org.gephi.plugins.mcp.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.gephi.graph.api.Edge;
import org.gephi.graph.api.Graph;
import org.gephi.graph.api.GraphController;
import org.gephi.graph.api.GraphModel;
import org.gephi.project.api.ProjectController;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openide.util.Lookup;

/**
 * Edge types: the edge listing names each edge's type, and an edge added without a type has none,
 * whatever its direction, so it is never mistaken for a named type.
 */
class EdgeTypeTest {

    private final GephiControlService service = GephiControlService.getInstance();
    private GraphModel gm;

    @BeforeEach
    void nodes() {
        ProjectController pc = Lookup.getDefault().lookup(ProjectController.class);
        pc.closeCurrentProject();
        pc.newProject();
        gm = Lookup.getDefault().lookup(GraphController.class).getGraphModel();
        for (String id : new String[] {"a", "b", "c", "d"}) {
            service.addNode(id, id, null);
        }
    }

    private static Map<String, Object> edge(String s, String t, String type, boolean directed) {
        Map<String, Object> e = new HashMap<>();
        e.put("source", s);
        e.put("target", t);
        e.put("directed", directed);
        if (type != null) {
            e.put("edge_type", type);
        }
        return e;
    }

    /** source-target, mapped to the edge's listed type, or "-" when the listing gives none. */
    private Map<String, String> listedTypes() {
        JsonObject r = service.queryEdges(100, 0);
        assertTrue(r.get("success").getAsBoolean(), r.toString());
        JsonArray edges = r.getAsJsonArray("edges");
        Map<String, String> types = new HashMap<>();
        for (JsonElement el : edges) {
            JsonObject e = el.getAsJsonObject();
            String key = e.get("source").getAsString() + "-" + e.get("target").getAsString();
            types.put(key, e.has("type") ? e.get("type").getAsString() : "-");
        }
        return types;
    }

    @Test
    void theListingNamesEachEdgesType() {
        service.addEdges(List.of(edge("a", "b", "kin", false), edge("b", "c", "work", false)));
        Map<String, String> types = listedTypes();
        assertEquals("kin", types.get("a-b"));
        assertEquals("work", types.get("b-c"));
    }

    @Test
    void untypedDirectedEdgeIsNotGivenTheFirstNamedType() {
        // The first named type takes id 1. An untyped directed edge used to be stored with type
        // id 1 too, so it read back as "kin".
        service.addEdges(List.of(edge("a", "b", "kin", true), edge("b", "c", null, true)));
        service.addEdge("c", "d", 1.0, true);
        Map<String, String> types = listedTypes();
        assertEquals("kin", types.get("a-b"));
        assertEquals("-", types.get("b-c"));
        assertEquals("-", types.get("c-d"));
    }

    @Test
    void untypedEdgesOfEitherDirectionShareTheDefaultType() {
        service.addEdge("a", "b", 1.0, true);
        service.addEdge("b", "c", 1.0, false);
        service.addEdges(List.of(edge("c", "d", null, true)));
        Set<Integer> types = new HashSet<>();
        for (Edge e : gm.getGraph().getEdges().toArray()) {
            types.add(e.getType());
        }
        assertEquals(Set.of(0), types);
        assertFalse(listedTypes().containsValue("kin"));
    }

    @Test
    void untypedEdgeCanJoinTypedOneBetweenTheSamePair() {
        service.addEdges(List.of(edge("a", "b", "kin", true)));
        JsonObject added = service.addEdge("a", "b", 1.0, true);
        assertTrue(added.get("success").getAsBoolean(), added.toString());
        assertEquals(2, gm.getGraph().getEdgeCount());
    }

    private static void assertRefused(JsonObject r) {
        assertFalse(r.get("success").getAsBoolean(), r.toString());
        assertTrue(r.get("error").getAsString().matches("Edge (of type .* )?exists"), r.toString());
    }

    private static void assertSkipped(JsonObject r, int added, int skipped) {
        assertTrue(r.get("success").getAsBoolean(), r.toString());
        assertEquals(added, r.get("added").getAsInt(), r.toString());
        assertEquals(skipped, r.get("skipped").getAsInt(), r.toString());
    }

    @Test
    void secondUntypedEdgeBetweenThePairIsStillRefused() {
        service.addEdge("a", "b", 1.0, true);
        assertRefused(service.addEdge("a", "b", 2.0, true));
        assertSkipped(service.addEdges(List.of(edge("a", "b", null, true))), 0, 1);
        assertEquals(1, gm.getGraph().getEdgeCount());
    }

    @Test
    void undirectedEdgeOppositeADirectedOneIsRefusedCleanly() {
        // Gephi refuses an undirected b-a of the same type beside a directed a->b. The plugin
        // says so instead of failing, and a batch goes on with the edges after it.
        service.addEdge("a", "b", 1.0, true);
        assertRefused(service.addEdge("b", "a", 1.0, false));
        assertSkipped(service.addEdges(List.of(edge("b", "a", null, false), edge("c", "d", null, true))), 1, 1);
        service.addEdges(List.of(edge("a", "c", "kin", true)));
        assertRefused(service.addEdge("c", "a", 1.0, false, "kin"));
        assertSkipped(service.addEdges(List.of(edge("c", "a", "kin", false), edge("b", "d", "kin", true))), 1, 1);
        assertEquals(4, gm.getGraph().getEdgeCount());
    }

    @Test
    void directedEdgesBothWaysAreBothKept() {
        assertTrue(service.addEdge("a", "b", 1.0, true).get("success").getAsBoolean());
        assertTrue(service.addEdge("b", "a", 1.0, true).get("success").getAsBoolean());
        assertEquals(2, gm.getGraph().getEdgeCount());
    }

    @Test
    void typeNamedLikeANumberIsStillAType() {
        // Layers or waves are often named "1", "2", ...; the first gets id 1.
        service.addEdges(List.of(edge("a", "b", "1", true), edge("b", "c", "7", true)));
        assertEquals(Map.of("a-b", "1", "b-c", "7"), listedTypes());
        JsonObject added = service.addEdge("a", "b", 1.0, true);
        assertTrue(added.get("success").getAsBoolean(), added.toString());
    }

    @Test
    void typeIdNothingRegisteredHasNoName() {
        assertEquals(null, GephiControlService.edgeTypeName(gm, 7));
        assertEquals(null, GephiControlService.edgeTypeName(gm, 0));
        int kin = gm.addEdgeType("kin");
        assertEquals("kin", GephiControlService.edgeTypeName(gm, kin));
    }

    @Test
    void edgeOfAnyNamedTypeCanBeRemoved() {
        // "work" is the second named type; the lookup used to try only type ids 1 and 0.
        service.addEdges(List.of(edge("a", "b", "kin", false), edge("c", "d", "work", false)));
        JsonObject removed = service.removeEdge("c", "d");
        assertTrue(removed.get("success").getAsBoolean(), removed.toString());
        assertEquals(Map.of("a-b", "kin"), listedTypes());
    }

    @Test
    void removingAPairPrefersItsUntypedEdge() {
        service.addEdges(List.of(edge("a", "b", "kin", true)));
        service.addEdge("a", "b", 1.0, true);
        assertTrue(service.removeEdge("a", "b").get("success").getAsBoolean());
        assertEquals(Map.of("a-b", "kin"), listedTypes());
    }

    @Test
    void typedUndirectedEdgeIsFoundFromEitherEnd() {
        service.addEdges(List.of(edge("a", "b", "kin", true), edge("c", "d", "work", false)));
        JsonObject weighted = service.setEdgeWeight("d", "c", 5.0);
        assertTrue(weighted.get("success").getAsBoolean(), weighted.toString());
        JsonObject removed = service.removeEdge("d", "c");
        assertTrue(removed.get("success").getAsBoolean(), removed.toString());
        assertEquals(Map.of("a-b", "kin"), listedTypes());
    }

    @Test
    void removingAPairTwiceRemovesBothOfItsTypedEdges() {
        service.addEdges(List.of(edge("a", "b", "kin", true), edge("a", "b", "work", true)));
        Map<String, Object> pair = Map.of("source", "a", "target", "b");
        JsonObject r = service.removeEdges(List.of(pair, pair));
        assertTrue(r.get("success").getAsBoolean(), r.toString());
        assertEquals(0, gm.getGraph().getEdgeCount(), r.toString());
    }

    @Test
    void namingAPairBothWaysRoundRemovesEveryTieOfAMixedPair() {
        // gephi_extract_backbone relies on this: a directed and an undirected tie of different
        // types join a and b, and either request may take the undirected one.
        for (String directedType : new String[] {"kin", "work"}) {
            String undirectedType = "kin".equals(directedType) ? "work" : "kin";
            service.addEdges(List.of(edge("a", "b", directedType, true),
                edge("b", "a", undirectedType, false), edge("c", "d", "kin", true)));
            assertEquals(3, gm.getGraph().getEdgeCount());
            Map<String, Object> there = Map.of("source", "a", "target", "b");
            Map<String, Object> back = Map.of("source", "b", "target", "a");
            JsonObject r = service.removeEdges(List.of(there, back, back, there));
            assertEquals(2, r.get("removed").getAsInt(), r.toString());
            assertEquals(Map.of("c-d", "kin"), listedTypes());
            service.removeEdge("c", "d");
        }
    }

    @Test
    void addingEdgesToAHubStaysLinear() {
        // The duplicate check is one lookup per edge, not a walk over the hub's edges.
        List<Map<String, Object>> nodes = new java.util.ArrayList<>();
        List<Map<String, Object>> batch = new java.util.ArrayList<>();
        for (int i = 0; i < 20000; i++) {
            nodes.add(Map.of("id", "n" + i));
            batch.add(edge("a", "n" + i, null, true));
        }
        service.addNodes(nodes);
        long start = System.nanoTime();
        assertSkipped(service.addEdges(batch), 20000, 0);
        long ms = (System.nanoTime() - start) / 1_000_000;
        assertTrue(ms < 3000, "20000 edges onto one hub took " + ms + " ms");
    }
}
