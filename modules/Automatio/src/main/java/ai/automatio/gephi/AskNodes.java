// Copyright (c) 2027 Automatio OÜ
// SPDX-License-Identifier: MIT

package ai.automatio.gephi;

import java.awt.EventQueue;
import java.util.List;
import javax.swing.Icon;
import org.gephi.datalab.spi.ContextMenuItemManipulator;
import org.gephi.datalab.spi.ManipulatorUI;
import org.gephi.datalab.spi.nodes.NodesManipulator;
import org.gephi.datalab.spi.nodes.NodesManipulatorBuilder;
import org.gephi.graph.api.Graph;
import org.gephi.graph.api.Node;
import org.gephi.visualization.spi.GraphContextMenuItem;
import org.openide.util.ImageUtilities;
import org.openide.util.NbBundle;
import org.openide.util.lookup.ServiceProvider;

/** The entry in the menu of the selected nodes, in the graph and in the Data Laboratory. */
@ServiceProvider(service = GraphContextMenuItem.class)
public class AskNodes implements GraphContextMenuItem, NodesManipulator {

    @ServiceProvider(service = NodesManipulatorBuilder.class)
    public static class Builder implements NodesManipulatorBuilder {

        @Override
        public NodesManipulator getNodesManipulator() {
            return new AskNodes();
        }
    }

    private Node[] nodes = {};

    @Override
    public void setup(Graph graph, Node[] nodes) {
        this.nodes = nodes;
    }

    @Override
    public void setup(Node[] nodes, Node clickedNode) {
        this.nodes = nodes;
    }

    @Override
    public void execute() {
        List<Node> asked = List.of(nodes);
        // Gephi calls this on a thread of its own.
        EventQueue.invokeLater(() -> AnswersTopComponent.openWindow().ask(asked));
    }

    @Override
    public boolean canExecute() {
        return nodes.length > 0;
    }

    @Override
    public boolean isAvailable() {
        return true;
    }

    @Override
    public String getName() {
        return NbBundle.getMessage(AskNodes.class, "AskNodes.name");
    }

    @Override
    public String getDescription() {
        return NbBundle.getMessage(AskNodes.class, "AskNodes.description");
    }

    @Override
    public Icon getIcon() {
        return ImageUtilities.loadImageIcon("Automatio/icon.svg", false);
    }

    @Override
    public int getType() {
        return 600;
    }

    @Override
    public int getPosition() {
        return 0;
    }

    @Override
    public ManipulatorUI getUI() {
        return null;
    }

    @Override
    public ContextMenuItemManipulator[] getSubItems() {
        return null;
    }

    @Override
    public Integer getMnemonicKey() {
        return null;
    }
}
