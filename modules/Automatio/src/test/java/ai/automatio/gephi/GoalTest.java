// Copyright (c) 2027 Automatio OÜ
// SPDX-License-Identifier: MIT

package ai.automatio.gephi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class GoalTest {

    @Test
    void isOnlyTheQuestionWithoutNames() {
        assertEquals("What is new?", Goal.build(" What is new? ", "", false));
    }

    @Test
    void endsWithTheNames() {
        String goal = Goal.build("Why?", "BRCA1\nRAD51\n", false);

        assertTrue(goal.startsWith("Why?\n\nThe question is about the names below"));
        assertTrue(goal.endsWith("\n\nBRCA1\nRAD51"));
        assertFalse(goal.contains("Markdown table"));
    }

    @Test
    void asksForATableToFillAColumn() {
        assertTrue(
                Goal.build("Year?", "BRCA1", true)
                        .contains("columns Node, Value and Source"));
    }
}
