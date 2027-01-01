// Copyright (c) 2027 Automatio OÜ
// SPDX-License-Identifier: MIT

package ai.automatio.gephi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ai.automatio.gephi.AnswerTable.Row;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AnswerTableTest {

    @Test
    void readsValuesAndSources() {
        Map<String, Row> rows =
                AnswerTable.read(
                        """
                        Here is the table.

                        | Node | Value | Source |
                        |---|---|---|
                        | BRCA1 | 1994 | [article](https://example.com/1) |
                        | `RAD51` | **DNA** repair | https://example.com/2 |
                        | UNKNOWN |  |  |
                        | SHORT | 7 |
                        | TWO | x | https://example.com/3 · https://example.com/4 |

                        More text.
                        """);

        assertEquals(
                Map.of(
                        "BRCA1", new Row("1994", "https://example.com/1"),
                        "RAD51", new Row("DNA repair", "https://example.com/2"),
                        "SHORT", new Row("7", ""),
                        "TWO", new Row("x", "https://example.com/3 https://example.com/4")),
                rows);
    }

    @Test
    void readsNamesWithMarkdownCharacters() {
        Map<String, Row> rows =
                AnswerTable.read(
                        """
                        | Node | Value | Source |
                        |---|---|---|
                        | HLA_DRB1_x | 1 | |
                        | a\\|b | 2 | |
                        """);

        assertEquals(java.util.Set.of("HLA_DRB1_x", "a|b"), rows.keySet());
    }

    @Test
    void ignoresOtherTables() {
        assertTrue(AnswerTable.read("| Gene | Year |\n|---|---|\n| A | 1 |").isEmpty());
        assertTrue(AnswerTable.read("No table.").isEmpty());
    }
}
