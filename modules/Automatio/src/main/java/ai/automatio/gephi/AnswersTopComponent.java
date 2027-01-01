// Copyright (c) 2027 Automatio OÜ
// SPDX-License-Identifier: MIT

package ai.automatio.gephi;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.EventQueue;
import java.awt.FlowLayout;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.ListSelectionModel;
import javax.swing.UIManager;
import javax.swing.event.HyperlinkEvent;
import org.gephi.datalab.api.datatables.DataTablesController;
import org.gephi.graph.api.GraphController;
import org.gephi.graph.api.GraphModel;
import org.gephi.graph.api.Node;
import org.gephi.visualization.api.VisualizationController;
import org.gephi.visualization.api.VisualizationModel;
import org.netbeans.api.settings.ConvertAsProperties;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.modules.Places;
import org.openide.util.Lookup;
import org.openide.util.NbBundle;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;

/** The window with the questions, and the chosen answer under them. */
@ConvertAsProperties(dtd = "-//ai.automatio.gephi//Answers//EN", autostore = false)
@TopComponent.Description(
        preferredID = AnswersTopComponent.ID,
        iconBase = "Automatio/icon.svg",
        persistenceType = TopComponent.PERSISTENCE_ALWAYS)
@TopComponent.Registration(
        mode = "filtersmode",
        openAtStartup = false,
        roles = {"overview", "datalab"})
@ActionID(category = "Window", id = "ai.automatio.gephi.AnswersTopComponent")
@ActionReference(path = "Menu/Window", position = 1600)
@TopComponent.OpenActionRegistration(
        displayName = "#AnswersTopComponent.name",
        preferredID = AnswersTopComponent.ID)
public final class AnswersTopComponent extends TopComponent {

    static final String ID = "AutomatioTopComponent";

    private final transient TaskStore store =
            new TaskStore(Places.getUserDirectory().toPath().resolve("automatio/questions.json"));
    private final transient TaskRunner runner =
            new TaskRunner(
                    store,
                    new AutomatioClient(),
                    SettingsPanel::getApiKey,
                    () -> EventQueue.invokeLater(this::showTasks));
    private final DefaultListModel<ResearchTask> model = new DefaultListModel<>();
    private final JList<ResearchTask> list =
            new JList<>(model) {
                @Override
                public boolean getScrollableTracksViewportWidth() {
                    return true;
                }
            };
    private final JEditorPane answer = new JEditorPane();
    private final JButton copy = button("copy", this::copy);
    private final JButton remove = button("remove", () -> runner.remove(shown().id()));
    private final JButton write = button("write", this::write);
    private transient ResearchTask shown;
    private boolean isUpdating;

    public AnswersTopComponent() {
        setName(message("name"));
        setToolTipText(message("hint"));
        setLayout(new BorderLayout());

        JButton ask = button("ask", () -> ask(selectedNodes()));
        ask.setToolTipText(message("ask.tooltip"));
        // Two short rows: this window is often narrow.
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(row(copy, remove), BorderLayout.NORTH);
        bottom.add(row(write), BorderLayout.SOUTH);

        list.setName("automatio.questions");
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setCellRenderer(new QuestionRenderer());
        list.addListSelectionListener(
                e -> {
                    if (!e.getValueIsAdjusting() && !isUpdating) {
                        show(list.getSelectedValue());
                    }
                });

        answer.setName("automatio.answer");
        answer.setEditable(false);
        answer.setContentType("text/html");
        answer.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE);
        answer.setFont(UIManager.getFont("Label.font"));
        answer.addHyperlinkListener(this::followLink);

        JSplitPane split =
                new JSplitPane(
                        JSplitPane.VERTICAL_SPLIT, new JScrollPane(list), new JScrollPane(answer));
        split.setDividerLocation(100);
        add(row(ask, button("settings", this::showSettings)), BorderLayout.NORTH);
        add(split, BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);
        setPreferredSize(new Dimension(360, 500));
        showTasks();
    }

    static AnswersTopComponent openWindow() {
        AnswersTopComponent window =
                (AnswersTopComponent) WindowManager.getDefault().findTopComponent(ID);
        window.open();
        window.requestActive();
        return window;
    }

    void ask(Collection<Node> nodes) {
        if (SettingsPanel.getApiKey().isEmpty()) {
            showSettings();
        }
        if (!SettingsPanel.getApiKey().isEmpty()) {
            AskPanel.showDialog(
                    List.copyOf(nodes),
                    (question, fill, goal) -> {
                        String id = runner.ask(question, fill, goal);
                        showTasks();
                        select(id);
                    });
        }
    }

    /** What is selected in the Data Laboratory, or else in the graph. */
    private static Collection<Node> selectedNodes() {
        DataTablesController tables = Lookup.getDefault().lookup(DataTablesController.class);
        if (tables.isDataTablesReady() && tables.isNodeTableMode()) {
            Node[] nodes = tables.getNodeTableSelection();
            if (nodes != null && nodes.length > 0) {
                return List.of(nodes);
            }
        }
        VisualizationModel graph =
                Lookup.getDefault().lookup(VisualizationController.class).getModel();
        return graph == null ? List.of() : graph.getSelectedNodes();
    }

    private void showSettings() {
        SettingsPanel.showDialog();
        runner.retryNow();
    }

    /** Shows the tasks as they are now, and keeps the chosen one. */
    private void showTasks() {
        ResearchTask chosen = list.getSelectedValue();
        isUpdating = true;
        model.clear();
        store.getAll().forEach(model::addElement);
        isUpdating = false;
        if (chosen != null) {
            select(chosen.id());
        }
        show(list.getSelectedValue());
    }

    private void select(String id) {
        for (int i = 0; i < model.size(); i++) {
            if (model.get(i).id().equals(id)) {
                list.setSelectedIndex(i);
                list.ensureIndexIsVisible(i);
            }
        }
    }

    private ResearchTask shown() {
        return shown;
    }

    private void show(ResearchTask task) {
        boolean isAnswered = task != null && task.state() == ResearchTask.State.DONE;
        copy.setEnabled(isAnswered);
        write.setEnabled(isAnswered && task.fill() != null);
        remove.setEnabled(task != null);
        if (task == null || !task.equals(shown)) {
            answer.setText("<html><body>" + body(task) + "</body></html>");
            answer.setCaretPosition(0);
            shown = task;
        }
    }

    private static String body(ResearchTask task) {
        if (task == null) {
            return paragraph(message("empty"));
        }
        String question = "<p><b>" + escape(task.question()).replace("\n", "<br>") + "</b></p>";
        if (task.state() == ResearchTask.State.DONE) {
            return question
                    + (task.answer().isBlank()
                            ? paragraph(message("noText"))
                            : AnswerHtml.render(task.answer()))
                    + paragraph(message("credits", task.credits()));
        }
        return question + paragraph(task.note() == null ? message("working") : task.note());
    }

    private static String paragraph(String text) {
        return "<p>" + escape(text) + "</p>";
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private void followLink(HyperlinkEvent event) {
        String url = event.getDescription();
        if (event.getEventType() == HyperlinkEvent.EventType.ACTIVATED) {
            if (url.matches("(?i)https?://.*")) {
                SettingsPanel.openUrl(url);
            }
        } else {
            answer.setToolTipText(
                    event.getEventType() == HyperlinkEvent.EventType.ENTERED ? url : null);
        }
    }

    private void copy() {
        Toolkit.getDefaultToolkit()
                .getSystemClipboard()
                .setContents(new StringSelection(shown.answer()), null);
    }

    private void write() {
        GraphModel graph = Lookup.getDefault().lookup(GraphController.class).getGraphModel();
        Map<String, AnswerTable.Row> rows = AnswerTable.read(shown.answer());
        try {
            if (graph == null) {
                throw new IllegalArgumentException(
                        NbBundle.getMessage(NodeColumns.class, "NodeColumns.noGraph"));
            }
            if (rows.isEmpty()) {
                throw new IllegalArgumentException(message("noTable"));
            }
            int count = NodeColumns.write(graph.getGraph(), shown.fill(), rows);
            String column = shown.fill().valueColumn();
            say(
                    message("written", count, column, NodeColumns.sourceColumn(column)),
                    NotifyDescriptor.INFORMATION_MESSAGE);
        } catch (IllegalArgumentException e) {
            say(e.getMessage(), NotifyDescriptor.WARNING_MESSAGE);
        }
    }

    private static void say(String text, int kind) {
        DialogDisplayer.getDefault().notify(new NotifyDescriptor.Message(text, kind));
    }

    private static JButton button(String name, Runnable action) {
        JButton button = new JButton(message(name));
        button.setName("automatio." + name);
        button.addActionListener(e -> action.run());
        return button;
    }

    private static JPanel row(JButton... buttons) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 4));
        for (JButton button : buttons) {
            row.add(button);
        }
        return row;
    }

    private static String message(String key, Object... values) {
        return NbBundle.getMessage(AnswersTopComponent.class, "AnswersTopComponent." + key, values);
    }

    /** Called by the window system, which needs both methods. */
    void writeProperties(Properties properties) {
        properties.setProperty("version", "1.0");
    }

    void readProperties(Properties properties) {}

    private static class QuestionRenderer extends DefaultListCellRenderer {

        @Override
        public Component getListCellRendererComponent(
                JList<?> questions, Object value, int index, boolean isSelected, boolean hasFocus) {
            ResearchTask task = (ResearchTask) value;
            JLabel label =
                    (JLabel)
                            super.getListCellRendererComponent(
                                    questions, "", index, isSelected, hasFocus);
            label.setText(
                    message("state." + task.state())
                            + "  "
                            + task.question().lines().findFirst().orElse(""));
            return label;
        }
    }
}
