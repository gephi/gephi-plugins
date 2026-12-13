// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Felipe Castro
package org.gephiplugins.clusteringna;

import javax.swing.JPanel;
import org.gephi.statistics.spi.Statistics;
import org.gephi.statistics.spi.StatisticsUI;
import org.openide.util.NbBundle;
import org.openide.util.lookup.ServiceProvider;

@ServiceProvider(service = StatisticsUI.class)
public final class ClusteringNAUI implements StatisticsUI {
    @Override
    public JPanel getSettingsPanel() {
        return null;
    }

    @Override
    public void setup(Statistics statistics) {
    }

    @Override
    public void unsetup() {
    }

    @Override
    public Class<? extends Statistics> getStatisticsClass() {
        return ClusteringNAStatistics.class;
    }

    @Override
    @Deprecated
    public String getValue() {
        return "";
    }

    @Override
    public String getValue(Statistics statistics) {
        return ((ClusteringNAStatistics) statistics).averageLabel();
    }

    @Override
    public String getDisplayName() {
        return ClusteringNAStatistics.displayName();
    }

    @Override
    public String getShortDescription() {
        return NbBundle.getMessage(ClusteringNAUI.class, "ClusteringNAUI.description");
    }

    @Override
    public String getCategory() {
        return CATEGORY_NODE_OVERVIEW;
    }

    @Override
    public int getPosition() {
        return 301;
    }
}
