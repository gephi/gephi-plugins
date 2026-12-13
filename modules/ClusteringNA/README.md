# Clustering Coefficient (NA)

A Gephi statistics plugin that distinguishes undefined local clustering coefficients from legitimate zeros. For a node with fewer than two distinct neighbors, the usual local clustering coefficient has a zero denominator. Rather than treating these values as observed zeros, the plugin reports NA.

## Usage

1. Open an undirected graph containing a three-node path A—B—C.
2. In Statistics, run **Clustering Coefficient (NA)**.
3. In Data Laboratory → Nodes, A and C should show NA and B should show 0.0.
4. Add A—C and rerun. All three values should be 1.0.
5. Remove A—C and B—C and rerun. All values and the mean should be NA.

The display column contains strings (including NA); the numeric column contains doubles or null, for calculations and visual mapping. The mean includes valid zeros but excludes undefined values. Hidden nodes are outside the calculation and have both columns cleared.

## Definitions

For an undirected simple graph, the coefficient is the number of adjacent neighbor pairs divided by the number of possible neighbor pairs. For directed graphs, incoming and outgoing neighbors form one set; arcs among distinct neighbors are counted once per direction and divided by k(k−1). This is a weak-neighborhood arc-density convention, not every alternative directed clustering definition. Undirected edges in mixed graphs count as reciprocal arcs. Edge weights, loops, and repeated arcs are ignored. The metric is local clustering, not global transitivity.

The original native Gephi metric and its column are not modified.

## Build

From the root of a current fork of gephi/gephi-plugins (Gephi 0.11.4), run:

```sh
mvn clean package
mvn install
.github/contract-tests/run.sh modules/ClusteringNA
```

License: Apache 2.0. Author: Felipe Castro.
