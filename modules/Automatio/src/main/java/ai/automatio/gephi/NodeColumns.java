// Copyright (c) 2027 Automatio OÜ
// SPDX-License-Identifier: MIT

package ai.automatio.gephi;

import ai.automatio.gephi.AnswerTable.Row;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.StreamSupport;
import org.gephi.graph.api.Column;
import org.gephi.graph.api.Graph;
import org.gephi.graph.api.Node;
import org.gephi.graph.api.Table;
import org.openide.util.NbBundle;

/** Reads names from a column of the nodes and writes values to others. */
final class NodeColumns {

    private static final String LABEL = "label";

    private NodeColumns() {}

    /** The columns that hold text, the label first. */
    static List<Column> textColumns(Table table) {
        return StreamSupport.stream(table.spliterator(), false)
                .filter(column -> column.getTypeClass() == String.class)
                .sorted((a, b) -> Boolean.compare(LABEL.equals(b.getId()), LABEL.equals(a.getId())))
                .toList();
    }

    static List<String> names(Collection<Node> nodes, Column column) {
        return nodes.stream()
                .map(node -> name(node, column))
                .filter(name -> !name.isEmpty())
                .distinct()
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();
    }

    private static String name(Node node, Column column) {
        Object name = node.getAttribute(column);
        return name == null ? "" : name.toString().strip().replaceAll("\\s+", " ");
    }

    static String sourceColumn(String valueColumn) {
        return message("source", valueColumn);
    }

    /**
     * Writes the values to one column and their sources to a second one. When all values are
     * numbers, the column holds numbers.
     *
     * @return the number of nodes that got a value
     * @throws IllegalArgumentException with a text for the user, before anything is written
     */
    static int write(Graph graph, ResearchTask.Fill fill, Map<String, Row> rows) {
        Table table = graph.getModel().getNodeTable();
        Column names = table.getColumn(fill.nameColumn());
        if (names == null) {
            throw new IllegalArgumentException(message("noColumn", fill.nameColumn()));
        }
        boolean isNumeric = rows.values().stream().allMatch(row -> isNumber(row.value()));
        Class<?> type = isNumeric ? Double.class : String.class;
        String sourceColumn = sourceColumn(fill.valueColumn());
        check(table, fill.valueColumn(), type);
        check(table, sourceColumn, String.class);

        graph.writeLock();
        try {
            Map<Node, Row> targets = new LinkedHashMap<>();
            for (Node node : graph.getNodes().toArray()) {
                Row row = rows.get(name(node, names));
                if (row != null) {
                    targets.put(node, row);
                }
            }
            if (targets.isEmpty()) {
                throw new IllegalArgumentException(message("noNodes"));
            }
            Column values = create(table, fill.valueColumn(), type);
            Column sources = create(table, sourceColumn, String.class);
            targets.forEach(
                    (node, row) -> {
                        node.setAttribute(
                                values,
                                isNumeric ? (Object) Double.valueOf(row.value()) : row.value());
                        node.setAttribute(sources, row.source());
                    });
            return targets.size();
        } finally {
            graph.writeUnlock();
        }
    }

    private static boolean isNumber(String value) {
        return value.matches("[-+]?\\d+(\\.\\d+)?([eE][-+]?\\d+)?");
    }

    private static void check(Table table, String name, Class<?> type) {
        Column column = table.getColumn(name);
        if (column != null
                && (column.getTypeClass() != type || column.isReadOnly() || column.isProperty())) {
            throw new IllegalArgumentException(message("otherKind", name));
        }
    }

    private static Column create(Table table, String name, Class<?> type) {
        Column column = table.getColumn(name);
        return column == null ? table.addColumn(name, type) : column;
    }

    private static String message(String key, Object... values) {
        return NbBundle.getMessage(NodeColumns.class, "NodeColumns." + key, values);
    }
}
