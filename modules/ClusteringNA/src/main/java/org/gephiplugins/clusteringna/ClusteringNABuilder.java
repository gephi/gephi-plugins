// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Felipe Castro
package org.gephiplugins.clusteringna;

import org.gephi.statistics.spi.Statistics;
import org.gephi.statistics.spi.StatisticsBuilder;
import org.openide.util.lookup.ServiceProvider;

@ServiceProvider(service = StatisticsBuilder.class)
public final class ClusteringNABuilder implements StatisticsBuilder {
    @Override
    public Statistics getStatistics() {
        return new ClusteringNAStatistics();
    }

    @Override
    public Class<? extends Statistics> getStatisticsClass() {
        return ClusteringNAStatistics.class;
    }

    @Override
    public String getName() {
        return ClusteringNAStatistics.displayName();
    }
}
