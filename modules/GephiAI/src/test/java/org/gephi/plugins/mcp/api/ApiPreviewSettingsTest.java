/*
 * Copyright 2026 Matt Artz
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.gephi.plugins.mcp.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.awt.Color;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Preview settings one value at a time: a value its setting can read is stored and read back,
 * and one it cannot read is named and leaves the setting as it was.
 */
class ApiPreviewSettingsTest extends ApiTestBase {

    @BeforeEach
    void start() throws Exception {
        network();
    }

    private static JsonObject settings() throws Exception {
        return ok(get("/preview/settings")).getAsJsonObject("settings");
    }

    /** Each row: the setting, the JSON value sent, the value read back. */
    @ParameterizedTest(name = "{0} = {1}")
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
        "edge.color | 'mixed' | mixed",
        "edge.color | 'Original' | original",
        "edge.color | '#00ff00' | #00ff00",
        "node.border.color | 'parent' | parent",
        "node.border.color | 'DARKER' | darker",
        "node.border.color | '#102030' | #102030",
        "node.label.color | 'original' | original",
        "node.label.color | 'parent' | parent",
        "node.label.color | '#102030' | #102030",
        "node.label.outline.color | '#0a0b0c' | #0a0b0c",
        "node.label.max-char | 12 | 12",
        "node.label.max-char | '14' | 14",
        "node.label.show | true | true",
        "node.label.show | 'TRUE' | true",
        "edge.curved | false | false",
        "edge.curved | ' false ' | false",
        "edge.thickness | 3.5 | 3.5",
        "edge.thickness | '4.25' | 4.25",
        "node.opacity | 40 | 40.0",
        "node.label.font | 'Monospaced 14 Bold Italic' | Monospaced 14 BoldItalic",
        "node.label.font | 'Serif 9 Italic' | Serif 9 Italic",
        "node.label.font | 'SansSerif' | SansSerif 12 Plain",
    })
    void valueItsSettingCanReadIsStoredAndReadBack(String key, String value, String expected) throws Exception {
        JsonObject r = ok(post("/preview/settings", "{'" + key + "': " + value + "}"));

        assertEquals(1, r.get("properties_set").getAsInt(), r.toString());
        assertFalse(r.has("unapplied_properties"), r.toString());
        assertFalse(r.has("warning"), r.toString());
        assertEquals(expected, settings().get(key).getAsString());
    }

    /** Each row: the setting and a JSON value it cannot read. */
    @ParameterizedTest(name = "{0} = {1}")
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
        "edge.color | 'sideways'",
        "edge.color | '00ff00'",
        "edge.color | 5",
        "node.border.color | 'custom'",
        "node.border.color | 'original'",
        "node.label.color | 'darker'",
        "node.label.color | true",
        "node.label.outline.color | '#zzzzzz'",
        "node.label.outline.color | '#fff'",
        "node.label.outline.color | 7",
        "node.label.max-char | 12.5",
        "node.label.max-char | 'many'",
        "node.label.max-char | 99999999999",
        "node.label.show | 'yes'",
        "node.label.show | 1",
        "edge.thickness | 'thick'",
        "node.label.font | 12",
        "background.color | 'red'",
    })
    void valueItsSettingCannotReadIsNamedAndTheSettingKept(String key, String value) throws Exception {
        final JsonElement before = settings().get(key);

        JsonObject r = ok(post("/preview/settings", "{'" + key + "': " + value + "}"));

        assertEquals(0, r.get("properties_set").getAsInt(), r.toString());
        assertEquals("[\"" + key + "\"]", r.getAsJsonArray("unapplied_properties").toString());
        assertEquals("Values that could not be read for their setting, left unchanged: [" + key + "].",
            r.get("warning").getAsString());
        assertEquals(before, settings().get(key));
    }

    @Test
    void edgeColourBySourceOrTargetPaintsEachEdgeFromItsNode() throws Exception {
        ok(post("/appearance/node/color", "{'id': 'c', 'r': 10, 'g': 20, 'b': 30}"));
        ok(post("/appearance/node/color", "{'id': 'd', 'r': 200, 'g': 100, 'b': 50}"));

        ok(post("/preview/settings", "{'edge.color': 'target'}"));

        assertEquals("original", settings().get("edge.color").getAsString());
        assertEquals(new Color(200, 100, 50), edgeFromCToD().getColor());

        ok(post("/preview/settings", "{'edge.color': 'SOURCE'}"));

        assertEquals(new Color(10, 20, 30), edgeFromCToD().getColor());
    }

    private static org.gephi.graph.api.Edge edgeFromCToD() {
        for (org.gephi.graph.api.Edge e : graph().getEdges().toArray()) {
            if ("c".equals(e.getSource().getId()) && "d".equals(e.getTarget().getId())) {
                return e;
            }
        }
        throw new AssertionError("no edge from c to d");
    }

    @Test
    void backgroundColourIsReadUnderEitherSpellingWithOrWithoutItsHash() throws Exception {
        ok(post("/preview/settings", "{'backgroundColor': '00ff00'}"));

        assertEquals("#00ff00", settings().get("background.color").getAsString());

        ok(post("/preview/settings", "{'background.color': ' #0000FF '}"));

        assertEquals("#0000ff", settings().get("background.color").getAsString());
    }

    @Test
    void nullValueIsSkippedAndAnUnknownNameIsNamedBesideAValueThatWasSet() throws Exception {
        JsonObject r = ok(post("/preview/settings",
            "{'edge.thickness': null, 'nope.nope': 1, 'node.opacity': 30, 'arrow.size': 'big'}"));

        assertEquals(1, r.get("properties_set").getAsInt());
        assertEquals("[\"nope.nope\"]", r.getAsJsonArray("unknown_properties").toString());
        assertEquals("[\"arrow.size\"]", r.getAsJsonArray("unapplied_properties").toString());
        assertEquals("Not preview properties (see gephi_get_preview_settings for the names): [nope.nope]."
            + " Values that could not be read for their setting, left unchanged: [arrow.size].",
            r.get("warning").getAsString());
        assertEquals(30.0, settings().get("node.opacity").getAsDouble(), 1e-6);
    }

    @Test
    void settingsOfOneWorkspaceDoNotFollowIntoAnother() throws Exception {
        ok(post("/preview/settings", "{'edge.thickness': 7}"));

        ok(post("/workspace/new", null));

        assertEquals(1.0, settings().get("edge.thickness").getAsDouble(), 1e-6);
        ok(post("/workspace/switch", "{'index': 0}"));
        assertEquals(7.0, settings().get("edge.thickness").getAsDouble(), 1e-6);
    }
}
