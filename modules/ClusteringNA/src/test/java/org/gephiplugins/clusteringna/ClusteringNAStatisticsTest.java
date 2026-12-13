// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Felipe Castro
package org.gephiplugins.clusteringna;

import org.gephi.graph.GraphGenerator;
import org.gephi.graph.api.GraphModel;
import org.gephi.graph.api.Node;
import org.gephi.graph.api.Edge;
import org.junit.Test;
import static org.junit.Assert.*;

public final class ClusteringNAStatisticsTest {
    @Test
    public void distinguishesUndefinedFromZeroAndRecalculates() {
        GraphModel model = GraphGenerator.build().generateTinyUndirectedGraph().getGraphModel();
        Node a = model.getGraph().getNode(GraphGenerator.FIRST_NODE);
        Node b = model.getGraph().getNode(GraphGenerator.SECOND_NODE);
        Node c = model.factory().newNode("third");
        model.getGraph().addNode(c);
        Edge bc = model.factory().newEdge(b, c, false);
        assertTrue(model.getGraph().addEdge(bc));

        ClusteringNAStatistics stat = new ClusteringNAStatistics();
        stat.execute(model);
        check(a, null, "NA");
        check(b, 0.0, "0.0");
        check(c, null, "NA");
        assertEquals("0", stat.averageLabel());

        Edge ac = model.factory().newEdge(a, c, false);
        assertTrue(model.getGraph().addEdge(ac));
        stat.execute(model);
        check(a, 1.0, "1.0");
        check(b, 1.0, "1.0");
        check(c, 1.0, "1.0");

        model.getGraph().removeEdge(ac);
        model.getGraph().removeEdge(bc);
        stat.execute(model);
        check(a, null, "NA");
        check(b, null, "NA");
        check(c, null, "NA");
        assertEquals("NA", stat.averageLabel());
    }

    private static void check(Node node, Double numeric, String display) {
        assertEquals(numeric, node.getAttribute(ClusteringNAStatistics.NUMERIC_ID));
        assertEquals(display, node.getAttribute(ClusteringNAStatistics.DISPLAY_ID));
    }
}
