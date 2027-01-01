// Copyright (c) 2027 Automatio OÜ
// SPDX-License-Identifier: MIT

package ai.automatio.gephi;

import java.util.LinkedHashMap;
import java.util.Map;
import org.commonmark.ext.gfm.tables.TableBlock;
import org.commonmark.ext.gfm.tables.TableBody;
import org.commonmark.ext.gfm.tables.TableRow;
import org.commonmark.node.AbstractVisitor;
import org.commonmark.node.Code;
import org.commonmark.node.CustomBlock;
import org.commonmark.node.Link;
import org.commonmark.node.Node;
import org.commonmark.node.SoftLineBreak;
import org.commonmark.node.Text;

/** Reads the table with the columns Node, Value and Source out of an answer. */
final class AnswerTable {

    record Row(String value, String source) {}

    private AnswerTable() {}

    /** The rows by name, empty when the answer has no such table. */
    static Map<String, Row> read(String markdown) {
        Map<String, Row> rows = new LinkedHashMap<>();
        AnswerHtml.parse(markdown)
                .accept(
                        new AbstractVisitor() {
                            @Override
                            public void visit(CustomBlock block) {
                                if (block instanceof TableBlock && rows.isEmpty()) {
                                    readTable(block, rows);
                                }
                            }
                        });
        return rows;
    }

    private static void readTable(Node table, Map<String, Row> rows) {
        Node header = table.getFirstChild().getFirstChild();
        if (!text(cell(header, 0)).equalsIgnoreCase("node")) {
            return;
        }
        for (Node part = table.getFirstChild(); part != null; part = part.getNext()) {
            if (part instanceof TableBody) {
                for (Node row = part.getFirstChild(); row != null; row = row.getNext()) {
                    if (row instanceof TableRow && !text(cell(row, 1)).isEmpty()) {
                        rows.put(
                                text(cell(row, 0)),
                                new Row(text(cell(row, 1)), link(cell(row, 2))));
                    }
                }
            }
        }
    }

    private static Node cell(Node row, int index) {
        Node cell = row.getFirstChild();
        for (int i = 0; i < index && cell != null; i++) {
            cell = cell.getNext();
        }
        return cell;
    }

    private static String text(Node cell) {
        StringBuilder text = new StringBuilder();
        if (cell != null) {
            cell.accept(
                    new AbstractVisitor() {
                        @Override
                        public void visit(Text node) {
                            text.append(node.getLiteral());
                        }

                        @Override
                        public void visit(Code node) {
                            text.append(node.getLiteral());
                        }

                        @Override
                        public void visit(SoftLineBreak node) {
                            text.append(' ');
                        }
                    });
        }
        return text.toString().strip();
    }

    private static String link(Node cell) {
        StringBuilder links = new StringBuilder();
        if (cell != null) {
            cell.accept(
                    new AbstractVisitor() {
                        @Override
                        public void visit(Link link) {
                            links.append(links.isEmpty() ? "" : " ").append(link.getDestination());
                        }
                    });
        }
        return links.isEmpty() ? text(cell) : links.toString();
    }
}
