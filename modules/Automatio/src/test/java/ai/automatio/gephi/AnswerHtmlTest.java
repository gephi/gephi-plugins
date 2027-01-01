// Copyright (c) 2027 Automatio OÜ
// SPDX-License-Identifier: MIT

package ai.automatio.gephi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AnswerHtmlTest {

    @Test
    void showsMarkupAsText() {
        String html =
                AnswerHtml.render("a <img src=\"https://x.test/p.png\"> b\n\n<script>1</script>");
        assertFalse(html.contains("<img"));
        assertFalse(html.contains("<script"));
        assertTrue(html.contains("&lt;img"));
    }

    @Test
    void turnsAPictureIntoALink() {
        assertEquals(
                "<p><a href=\"https://x.test/p.png\">chart</a></p>\n",
                AnswerHtml.render("![chart](https://x.test/p.png)"));
    }

    @Test
    void dropsLinksThatRunCode() {
        assertFalse(AnswerHtml.render("[x](javascript:alert(1))").contains("javascript"));
    }

    @Test
    void linksABareAddress() {
        assertEquals(
                "<p>see <a rel=\"nofollow\" href=\"https://x.test/1\">https://x.test/1</a>.</p>\n",
                AnswerHtml.render("see https://x.test/1."));
    }

    @Test
    void showsTables() {
        assertTrue(AnswerHtml.render("| a | b |\n|---|---|\n| 1 | 2 |").contains("<td>1</td>"));
    }
}
