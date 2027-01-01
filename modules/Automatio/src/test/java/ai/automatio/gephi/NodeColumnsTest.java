// Copyright (c) 2027 Automatio OÜ
// SPDX-License-Identifier: MIT

package ai.automatio.gephi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import ai.automatio.gephi.AnswerTable.Row;
import ai.automatio.gephi.ResearchTask.Fill;
import java.util.List;
import java.util.Map;
import org.gephi.graph.GraphGenerator;
import org.gephi.graph.api.Column;
import org.gephi.graph.api.Graph;
import org.gephi.graph.api.Node;
import org.gephi.graph.api.Table;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class NodeColumnsTest {

    private static final Fill FILL = new Fill("label", "Founded");

    private Graph graph;
    private Table table;
    private Node first;
    private Node second;

    @BeforeEach
    void setUp() {
        graph = GraphGenerator.build().generateTinyGraph().getGraph();
        table = graph.getModel().getNodeTable();
        Node[] nodes = graph.getNodes().toArray();
        first = nodes[0];
        second = nodes[1];
        first.setLabel("ETH  Zurich ");
        second.setLabel("CERN");
    }

    @Test
    void offersTheLabelFirst() {
        table.addColumn("Country", String.class);
        table.addColumn("Size", Integer.class);

        assertEquals(
                List.of("label", "id", "country"),
                NodeColumns.textColumns(table).stream().map(Column::getId).toList());
    }

    @Test
    void readsEachNameOnce() {
        first.setLabel("CERN");
        Node third = graph.getModel().factory().newNode("3");

        assertEquals(
                List.of("CERN"),
                NodeColumns.names(List.of(first, second, third), table.getColumn("label")));
    }

    @Test
    void writesNumbersAndSources() {
        int count =
                NodeColumns.write(
                        graph,
                        FILL,
                        Map.of(
                                "ETH Zurich", new Row("1855", "https://example.com/1"),
                                "Unknown", new Row("1900", "")));

        assertEquals(1, count);
        assertEquals(1855.0, first.getAttribute("Founded"));
        assertEquals("https://example.com/1", first.getAttribute("Founded source"));
        assertNull(second.getAttribute("Founded"));
    }

    @Test
    void writesTextWhenOneValueIsNoNumber() {
        NodeColumns.write(
                graph,
                FILL,
                Map.of("ETH Zurich", new Row("1855", ""), "CERN", new Row("about 1954", "")));

        assertEquals("1855", first.getAttribute("Founded"));
        assertEquals("about 1954", second.getAttribute("Founded"));
    }

    @Test
    void writesAgainToTheSameColumn() {
        NodeColumns.write(graph, FILL, Map.of("CERN", new Row("1950", "")));
        NodeColumns.write(graph, FILL, Map.of("CERN", new Row("1954", "")));

        assertEquals(1954.0, second.getAttribute("Founded"));
    }

    @Test
    void changesNothingWhenItCannotWrite() {
        int columns = table.countColumns();
        Map<String, Row> rows = Map.of("CERN", new Row("1954", ""));

        assertThrows(
                IllegalArgumentException.class,
                () -> NodeColumns.write(graph, FILL, Map.of("Unknown", new Row("1", ""))));
        assertThrows(
                IllegalArgumentException.class,
                () -> NodeColumns.write(graph, new Fill("label", "Label"), rows));
        assertThrows(
                IllegalArgumentException.class,
                () -> NodeColumns.write(graph, new Fill("gone", "Founded"), rows));
        assertEquals(columns, table.countColumns());
    }
}
