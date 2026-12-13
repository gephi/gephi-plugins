// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Felipe Castro
package org.gephiplugins.clusteringna;

import java.util.Arrays;
import java.util.concurrent.CancellationException;
import java.util.function.BooleanSupplier;

/** Local clustering on a snapshot whose nodes have contiguous integer indices. */
public final class ClusteringResult {
    private final double[] values;
    private final int definedCount;
    private final double average;

    private ClusteringResult(double[] values, int definedCount, double average) {
        this.values = values;
        this.definedCount = definedCount;
        this.average = average;
    }

    /**
     * Each row lists outgoing targets, with a null row equivalent to an empty row.
     * In undirected mode, either or both orientations of an edge may be supplied.
     * Loops and repeated arcs are ignored. In directed mode each reciprocal pair
     * supplies two possible arcs between a node's distinct weak neighbors.
     */
    public static ClusteringResult compute(int[][] outgoing, boolean directed, BooleanSupplier cancelled) {
        checkCancelled(cancelled);
        long[] pairs = sortedArcs(outgoing, cancelled);
        int[] degrees = new int[outgoing.length];
        int pairCount = compactPairs(pairs, degrees, directed, cancelled);
        ForwardGraph graph = new ForwardGraph(pairs, pairCount, degrees, cancelled);
        long[] counts = graph.countTriangles(cancelled);

        double[] values = new double[degrees.length];
        int definedCount = 0;
        double sum = 0;
        for (int node = 0; node < degrees.length; node++) {
            int degree = degrees[node];
            if (degree < 2) {
                values[node] = Double.NaN;
            } else {
                double possibleArcs = (double) degree * (degree - 1);
                values[node] = counts[node] / possibleArcs * (directed ? 1 : 2);
                sum += values[node];
                definedCount++;
            }
        }
        checkCancelled(cancelled);
        return new ClusteringResult(values, definedCount, definedCount == 0 ? Double.NaN : sum / definedCount);
    }

    /** Returns NaN if this node has fewer than two distinct neighbors. */
    public double value(int node) {
        return values[node];
    }

    /** Mean over defined nodes, including defined zeros. NaN when none are defined. */
    public double average() {
        return average;
    }

    public int definedCount() {
        return definedCount;
    }

    private static long[] sortedArcs(int[][] outgoing, BooleanSupplier cancelled) {
        int capacity = 0;
        for (int[] targets : outgoing) {
            if (targets != null) {
                capacity = Math.addExact(capacity, targets.length);
            }
        }
        long[] arcs = new long[capacity];
        int used = 0;
        for (int source = 0; source < outgoing.length; source++) {
            checkCancelled(cancelled);
            int[] targets = outgoing[source];
            if (targets == null) {
                continue;
            }
            for (int target : targets) {
                if (target < 0 || target >= outgoing.length) {
                    throw new IllegalArgumentException("Target index outside snapshot: " + target);
                }
                if (source != target) {
                    int low = Math.min(source, target);
                    int high = Math.max(source, target);
                    // 31 bits per endpoint, plus a bit for the arc's original direction.
                    arcs[used++] = ((long) low << 32) | ((long) high << 1) | (source == low ? 0 : 1);
                }
            }
        }
        if (used != capacity) {
            arcs = Arrays.copyOf(arcs, used);
        }
        Arrays.sort(arcs);
        return arcs;
    }

    private static int compactPairs(long[] arcs, int[] degrees, boolean directed, BooleanSupplier cancelled) {
        int written = 0;
        int index = 0;
        while (index < arcs.length) {
            checkCancelled(cancelled);
            long first = arcs[index++];
            long pair = first & ~1L;
            while (index < arcs.length && (arcs[index] & ~1L) == pair) {
                index++;
            }
            // Directions sort together. If distinct, the first and last arc differ.
            boolean reciprocal = directed && first != arcs[index - 1];
            arcs[written++] = pair | (reciprocal ? 1 : 0);
            degrees[(int) (pair >>> 32)]++;
            degrees[otherEndpoint(pair)]++;
        }
        return written;
    }

    private static int otherEndpoint(long pair) {
        return ((int) pair) >>> 1;
    }

    private static void checkCancelled(BooleanSupplier cancelled) {
        if (cancelled.getAsBoolean()) {
            throw new CancellationException();
        }
    }

    /**
     * Orient the underlying simple graph from lower to higher degree, breaking
     * ties by node index. Every triangle has exactly one ordered path u -> v -> w
     * with u -> w. A star is processed in linear time after the initial sort.
     */
    private static final class ForwardGraph {
        private final int[] offsets;
        private final int[] targets;
        private final byte[] weights;

        private ForwardGraph(long[] pairs, int pairCount, int[] degrees, BooleanSupplier cancelled) {
            offsets = new int[degrees.length + 1];
            targets = new int[pairCount];
            weights = new byte[pairCount];
            for (int edge = 0; edge < pairCount; edge++) {
                int low = (int) (pairs[edge] >>> 32);
                int high = otherEndpoint(pairs[edge]);
                int source = degrees[low] <= degrees[high] ? low : high;
                offsets[source + 1]++;
            }
            for (int i = 1; i < offsets.length; i++) {
                offsets[i] += offsets[i - 1];
            }
            checkCancelled(cancelled);
            int[] cursor = offsets.clone();
            for (int edge = 0; edge < pairCount; edge++) {
                int low = (int) (pairs[edge] >>> 32);
                int high = otherEndpoint(pairs[edge]);
                boolean lowFirst = degrees[low] <= degrees[high];
                int position = cursor[lowFirst ? low : high]++;
                targets[position] = lowFirst ? high : low;
                weights[position] = (byte) (1 + (pairs[edge] & 1));
            }
        }

        private long[] countTriangles(BooleanSupplier cancelled) {
            int nodes = offsets.length - 1;
            long[] counts = new long[nodes];
            byte[] markedWeights = new byte[nodes];
            for (int node = 0; node < nodes; node++) {
                checkCancelled(cancelled);
                int start = offsets[node];
                int end = offsets[node + 1];
                if (end - start < 2) {
                    continue;
                }
                for (int edge = start; edge < end; edge++) {
                    markedWeights[targets[edge]] = weights[edge];
                }
                for (int edge = start; edge < end; edge++) {
                    checkCancelled(cancelled);
                    int neighbor = targets[edge];
                    for (int next = offsets[neighbor]; next < offsets[neighbor + 1]; next++) {
                        int third = targets[next];
                        if (markedWeights[third] != 0) {
                            // Each vertex receives the number of arcs on the opposite side.
                            counts[node] += weights[next];
                            counts[neighbor] += markedWeights[third];
                            counts[third] += weights[edge];
                        }
                    }
                }
                for (int edge = start; edge < end; edge++) {
                    markedWeights[targets[edge]] = 0;
                }
            }
            return counts;
        }
    }
}
