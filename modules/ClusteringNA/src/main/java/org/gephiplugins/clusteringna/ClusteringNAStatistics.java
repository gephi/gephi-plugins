// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Felipe Castro
package org.gephiplugins.clusteringna;

import java.text.DecimalFormat;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CancellationException;
import org.gephi.graph.api.Column;
import org.gephi.graph.api.Edge;
import org.gephi.graph.api.Graph;
import org.gephi.graph.api.GraphModel;
import org.gephi.graph.api.Node;
import org.gephi.graph.api.Table;
import org.gephi.statistics.spi.Statistics;
import org.gephi.utils.longtask.spi.LongTask;
import org.gephi.utils.progress.Progress;
import org.gephi.utils.progress.ProgressTicket;
import org.openide.util.NbBundle;

public final class ClusteringNAStatistics implements Statistics, LongTask {
    public static final String DISPLAY_ID = "clustering_na_display";
    public static final String NUMERIC_ID = "clustering_na_numeric";
    static String displayName() {
        return NbBundle.getMessage(ClusteringNAStatistics.class, "ClusteringNAStatistics.name");
    }

    private ProgressTicket progress;
    private volatile boolean cancelled;
    private boolean computing;
    private ClusteringResult result;
    private int visibleNodes;

    @Override
    public void execute(GraphModel model) {
        synchronized (this) {
            computing = true;
            cancelled = false;
            result = null;
        }
        Progress.start(progress);
        Graph graph = model.getGraphVisible();
        graph.writeLock();
        try {
            Node[] nodes = graph.getNodes().toArray();
            Map<Node, Integer> ordinals = new HashMap<>();
            for (int i = 0; i < nodes.length; i++) {
                ordinals.put(nodes[i], i);
            }
            boolean directed = !graph.isUndirected();
            int[][] outgoing = outgoingEdges(graph, ordinals, directed);
            ClusteringResult calculated = ClusteringResult.compute(outgoing, directed, () -> cancelled);
            synchronized (this) {
                checkCancelled();
                // Once both columns start updating, complete the entire commit.
                computing = false;
            }
            writeValues(model, nodes, ordinals, calculated);
            visibleNodes = nodes.length;
            result = calculated;
        } catch (CancellationException ex) {
            // No attribute is created or modified before the commit.
        } finally {
            synchronized (this) {
                computing = false;
            }
            graph.writeUnlock();
            Progress.finish(progress);
        }
    }

    private int[][] outgoingEdges(Graph graph, Map<Node, Integer> ordinals, boolean directed) {
        Edge[] edges = graph.getEdges().toArray();
        int[] sizes = new int[ordinals.size()];
        for (Edge edge : edges) {
            checkCancelled();
            sizes[ordinals.get(edge.getSource())]++;
            if (directed && !edge.isDirected()) {
                sizes[ordinals.get(edge.getTarget())]++;
            }
        }
        int[][] outgoing = new int[sizes.length][];
        for (int i = 0; i < sizes.length; i++) {
            outgoing[i] = new int[sizes[i]];
        }
        int[] positions = new int[sizes.length];
        for (Edge edge : edges) {
            checkCancelled();
            int source = ordinals.get(edge.getSource());
            int target = ordinals.get(edge.getTarget());
            outgoing[source][positions[source]++] = target;
            if (directed && !edge.isDirected()) {
                outgoing[target][positions[target]++] = source;
            }
        }
        return outgoing;
    }

    private void writeValues(GraphModel model, Node[] nodes, Map<Node, Integer> ordinals,
                             ClusteringResult calculated) {
        Table table = model.getNodeTable();
        Column numeric = checkedColumn(table, NUMERIC_ID, Double.class);
        Column display = checkedColumn(table, DISPLAY_ID, String.class);
        if (numeric == null) {
            numeric = table.addColumn(NUMERIC_ID, NbBundle.getMessage(ClusteringNAStatistics.class, "ClusteringNAStatistics.numericColumn"), Double.class, null);
        }
        if (display == null) {
            display = table.addColumn(DISPLAY_ID, displayName(), String.class, null);
        }
        for (int i = 0; i < nodes.length; i++) {
            double coefficient = calculated.value(i);
            if (Double.isNaN(coefficient)) {
                nodes[i].removeAttribute(numeric);
                nodes[i].setAttribute(display, "NA");
            } else {
                nodes[i].setAttribute(numeric, coefficient);
                nodes[i].setAttribute(display, Double.toString(coefficient));
            }
        }
        // A node hidden by the current filter is outside this calculation.
        for (Node node : model.getGraph().getNodes()) {
            if (!ordinals.containsKey(node)) {
                node.removeAttribute(numeric);
                node.removeAttribute(display);
            }
        }
    }

    private static Column checkedColumn(Table table, String id, Class<?> type) {
        Column column = table.getColumn(id);
        if (column != null && (column.getTypeClass() != type || column.isReadOnly()
                || column.getDefaultValue() != null)) {
            throw new IllegalStateException(NbBundle.getMessage(ClusteringNAStatistics.class, "ClusteringNAStatistics.incompatibleColumn", id));
        }
        return column;
    }

    private void checkCancelled() {
        if (cancelled) {
            throw new CancellationException();
        }
    }

    @Override
    public synchronized boolean cancel() {
        if (!computing) {
            return false;
        }
        cancelled = true;
        return true;
    }

    @Override
    public void setProgressTicket(ProgressTicket ticket) {
        progress = ticket;
    }

    String averageLabel() {
        if (result == null || Double.isNaN(result.average())) {
            return "NA";
        }
        return new DecimalFormat("0.###").format(result.average());
    }

    @Override
    public String getReport() {
        if (result == null) {
            return "<html><body><p>"
                    + NbBundle.getMessage(ClusteringNAStatistics.class, "ClusteringNAStatistics.cancelled")
                    + "</p></body></html>";
        }
        return "<html><body><h1>" + displayName() + "</h1>"
                + "<p>" + NbBundle.getMessage(ClusteringNAStatistics.class, "ClusteringNAStatistics.average", averageLabel()) + "</p>"
                + "<p>" + NbBundle.getMessage(ClusteringNAStatistics.class, "ClusteringNAStatistics.defined", result.definedCount()) + "</p>"
                + "<p>" + NbBundle.getMessage(ClusteringNAStatistics.class, "ClusteringNAStatistics.undefined", visibleNodes - result.definedCount()) + "</p></body></html>";
    }
}
