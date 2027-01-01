// Copyright (c) 2027 Automatio OÜ
// SPDX-License-Identifier: MIT

package ai.automatio.gephi;

import ai.automatio.gephi.ResearchTask.Fill;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.List;
import java.util.stream.Stream;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import org.gephi.graph.api.Column;
import org.gephi.graph.api.Node;
import org.openide.DialogDescriptor;
import org.openide.DialogDisplayer;
import org.openide.NotificationLineSupport;
import org.openide.util.NbBundle;

/** The question and, for selected nodes, the names it is about. */
final class AskPanel extends JPanel {

    interface Listener {
        void ask(String question, Fill fill, String goal);
    }

    private static final int TABLE_LIMIT = 50;

    private final transient List<Node> nodes;
    private final JTextArea question = area(5);
    private final JTextArea names = area(7);
    private final JComboBox<Column> column = new JComboBox<>();
    private final JCheckBox isTable = new JCheckBox(message("fill"));
    private final JTextField valueColumn = new JTextField(20);

    private AskPanel(List<Node> nodes) {
        super(new GridBagLayout());
        this.nodes = nodes;
        setBorder(BorderFactory.createEmptyBorder(8, 8, 0, 8));

        Stream<String> keys =
                nodes.isEmpty()
                        ? Stream.of("choose", "free.1")
                        : Stream.of("choose", "nodes.1", "nodes.2", "nodes.3", "nodes.4");
        JComboBox<String> examples =
                new JComboBox<>(keys.map(key -> message("example." + key)).toArray(String[]::new));
        examples.setPrototypeDisplayValue("x".repeat(60));
        examples.addActionListener(
                e -> {
                    if (examples.getSelectedIndex() > 0) {
                        question.setText((String) examples.getSelectedItem());
                    }
                });

        name(examples, "examples");
        name(question, "question");
        name(names, "names");
        name(column, "column");
        name(isTable, "isTable");
        name(valueColumn, "valueColumn");

        row(message("examples"), examples, 0);
        row(message("question"), new JScrollPane(question), 1);
        if (!nodes.isEmpty()) {
            NodeColumns.textColumns(nodes.get(0).getTable()).forEach(column::addItem);
            column.setRenderer(new ColumnRenderer());
            column.addActionListener(e -> showNames());
            showNames();
            row(message("column"), column, 0);
            row(message("names"), new JScrollPane(names), 1);

            valueColumn.setEnabled(false);
            isTable.addActionListener(e -> valueColumn.setEnabled(isTable.isSelected()));
            JPanel fill = new JPanel(new BorderLayout(6, 0));
            fill.add(isTable, BorderLayout.WEST);
            fill.add(valueColumn, BorderLayout.CENTER);
            row("", fill, 0);
        }
        row("", new JLabel(message(nodes.isEmpty() ? "note.noNodes" : "note")), 0);
    }

    static void showDialog(List<Node> nodes, Listener listener) {
        AskPanel panel = new AskPanel(nodes);
        DialogDescriptor dialog = new DialogDescriptor(panel, message("title"));
        JButton ask = new JButton(message("ask"));
        dialog.setOptions(new Object[] {ask, DialogDescriptor.CANCEL_OPTION});
        dialog.setValue(ask);
        NotificationLineSupport line = dialog.createNotificationLineSupport();
        Runnable check =
                () -> {
                    String problem = panel.problem();
                    ask.setEnabled(problem == null);
                    if (problem == null) {
                        line.clearMessages();
                    } else {
                        line.setInformationMessage(problem);
                    }
                };
        Stream.of(panel.question, panel.names, panel.valueColumn)
                .forEach(field -> field.getDocument().addDocumentListener(new TextListener(check)));
        panel.isTable.addActionListener(e -> check.run());
        check.run();
        if (DialogDisplayer.getDefault().notify(dialog) == ask) {
            listener.ask(panel.question.getText().strip(), panel.fill(), panel.goal());
        }
    }

    private void showNames() {
        names.setText(
                String.join("\n", NodeColumns.names(nodes, (Column) column.getSelectedItem())));
        names.setCaretPosition(0);
    }

    private String goal() {
        return Goal.build(question.getText(), names.getText(), isTable.isSelected());
    }

    private Fill fill() {
        return isTable.isSelected()
                ? new Fill(
                        ((Column) column.getSelectedItem()).getId(), valueColumn.getText().strip())
                : null;
    }

    private String problem() {
        if (question.getText().isBlank()) {
            return message("problem.question");
        }
        if (!nodes.isEmpty() && names.getText().isBlank()) {
            return message("problem.names");
        }
        if (isTable.isSelected() && valueColumn.getText().isBlank()) {
            return message("problem.column");
        }
        if (isTable.isSelected() && names.getText().strip().lines().count() > TABLE_LIMIT) {
            return message("problem.tooMany", TABLE_LIMIT);
        }
        int length = goal().length();
        return length > Goal.MAX_LENGTH
                ? message("problem.tooLong", length, Goal.MAX_LENGTH)
                : null;
    }

    private void row(String label, JComponent field, double weight) {
        GridBagConstraints place = new GridBagConstraints();
        place.gridy = getComponentCount();
        place.insets = new Insets(4, 4, 4, 4);
        place.anchor = GridBagConstraints.NORTHWEST;
        add(new JLabel(label), place);
        place.gridx = 1;
        place.weightx = 1;
        place.weighty = weight;
        place.fill = GridBagConstraints.BOTH;
        add(field, place);
    }

    private static JTextArea area(int rows) {
        JTextArea area = new JTextArea(rows, 50);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        return area;
    }

    private static void name(JComponent component, String name) {
        component.setName("automatio." + name);
    }

    private static String message(String key, Object... values) {
        return NbBundle.getMessage(AskPanel.class, "AskPanel." + key, values);
    }

    private static final class ColumnRenderer extends DefaultListCellRenderer {

        @Override
        public Component getListCellRendererComponent(
                JList<?> list, Object value, int index, boolean isSelected, boolean hasFocus) {
            String title = value == null ? "" : ((Column) value).getTitle();
            return super.getListCellRendererComponent(list, title, index, isSelected, hasFocus);
        }
    }
}
