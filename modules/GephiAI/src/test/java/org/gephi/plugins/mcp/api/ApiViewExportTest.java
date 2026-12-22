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
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * The view, the preview settings, and files in and out through the API: what is written to
 * disk, what a path that cannot be written says, and what an import or a generator leaves open.
 */
class ApiViewExportTest extends ApiTestBase {

    @BeforeEach
    void start() throws Exception {
        network();
    }

    private static String text(Path file) throws Exception {
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
    }

    private static String fileBody(Path file, String rest) {
        return "{'file': " + quoted(file) + rest + "}";
    }

    // ─── Exports ─────────────────────────────────────────────────────

    @Test
    void gexfIsWrittenToAFolderMadeForIt(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("made").resolve("here").resolve("net.gexf");

        JsonObject r = ok(post("/export/gexf", fileBody(file, ", 'inline': false")));

        assertEquals("visible", r.get("view").getAsString());
        assertFalse(r.has("content"));
        String gexf = text(file);
        assertTrue(gexf.contains("<gexf") && gexf.contains("Ada Fennimore"), gexf);
    }

    @Test
    void gexfComesBackInlineWhenNoFileIsNamedOrInlineIsAsked(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("net.gexf");

        JsonObject none = ok(post("/export/gexf", null));
        JsonObject empty = ok(post("/export/gexf", "{'visible': false}"));
        final JsonObject inline = ok(post("/export/gexf", fileBody(file, ", 'inline': true")));

        assertTrue(none.get("content").getAsString().contains("Ada Fennimore"));
        assertEquals("visible", none.get("view").getAsString());
        assertEquals("full", empty.get("view").getAsString());
        assertTrue(inline.get("content").getAsString().contains("<gexf"));
        assertFalse(Files.exists(file), "inline export also wrote the file");
    }

    @Test
    void visibleExportLeavesOutWhatAFilterHides(@TempDir Path dir) throws Exception {
        ok(post("/filter/apply", "{'name': 'Degree Range', 'params': {'range': [2, 100]}}"));

        JsonObject visible = ok(post("/export/gexf", "{'visible': true}"));
        JsonObject full = ok(post("/export/gexf", "{'visible': false}"));

        assertTrue(visible.get("filter_active").getAsBoolean());
        assertFalse(visible.get("content").getAsString().contains("id=\"e\""), "the isolate is hidden");
        assertTrue(full.get("content").getAsString().contains("id=\"e\""));
    }

    @Test
    void graphmlCsvSvgAndPdfAreWritten(@TempDir Path dir) throws Exception {
        Path graphml = dir.resolve("net.graphml");
        Path nodes = dir.resolve("nodes.csv");
        Path edges = dir.resolve("edges.tsv");
        final Path svg = dir.resolve("net.svg");
        final Path pdf = dir.resolve("net.pdf");

        ok(post("/export/graphml", fileBody(graphml, ", 'visible': false")));
        ok(post("/export/csv", fileBody(nodes, "")));
        ok(post("/export/csv", fileBody(edges, ", 'separator': ';', 'target': 'edges'")));
        ok(post("/export/svg", fileBody(svg, "")));
        final JsonObject pdfReply = ok(post("/export/pdf", fileBody(pdf, "")));

        assertTrue(text(graphml).contains("<graphml"));
        assertTrue(text(nodes).contains("Ada Fennimore"), text(nodes));
        assertTrue(text(edges).contains(";"), text(edges));
        assertEquals(5, text(edges).trim().split("\n").length, "a header and four edges");
        assertTrue(text(svg).contains("<svg"));
        assertTrue(text(pdf).startsWith("%PDF"));
        assertTrue(pdfReply.get("page").getAsString().startsWith("US Letter"), pdfReply.toString());
    }

    @Test
    void exportByFormatTakesAnExtensionWithOrWithoutItsDot(@TempDir Path dir) throws Exception {
        Path gml = dir.resolve("net.gml");
        Path gdf = dir.resolve("net.gdf");

        JsonObject first = ok(post("/export/format", fileBody(gml, ", 'format': 'gml'")));
        JsonObject second = ok(post("/export/format", fileBody(gdf, ", 'format': '.gdf', 'visible': false")));

        assertEquals("gml", first.get("format").getAsString());
        assertEquals("visible", first.get("view").getAsString());
        assertEquals("full", second.get("view").getAsString());
        assertTrue(text(gml).contains("graph"));
        assertTrue(text(gdf).contains("nodedef"), text(gdf));
    }

    @Test
    void unknownExportFormatIsNamedAndWritesNothing(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("net.xyz");

        String error = refused(post("/export/format", fileBody(file, ", 'format': 'xyz'")));

        assertTrue(error.startsWith("No exporter for format: xyz"), error);
        assertFalse(Files.exists(file));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
        "/export/gexf | net.gexf | - | Export failed: ",
        "/export/graphml | net.graphml | - | Export failed: ",
        "/export/svg | net.svg | - | Export failed: ",
        "/export/pdf | net.pdf | - | Export failed: ",
        "/export/csv | net.csv | - | CSV export failed: ",
        "/export/format | net.gml | , 'format': 'gml' | Export failed: ",
    })
    void exportToAPathThatCannotBeWrittenSaysSo(String path, String name, String rest, String expected)
        throws Exception {
        Path dir = Files.createTempDirectory("gephi-ai-export");
        Path blocker = Files.writeString(dir.resolve("a-file"), "not a folder");
        Path file = blocker.resolve("sub").resolve(name);

        String error = refused(post(path, fileBody(file, "-".equals(rest) ? "" : rest)));

        assertTrue(error.startsWith(expected), error);
        assertFalse(Files.exists(file));
        assertEquals("not a folder", text(blocker));
        Files.delete(blocker);
        Files.delete(dir);
    }

    @Test
    void pdfOfAnEmptyGraphIsRefused(@TempDir Path dir) throws Exception {
        ok(post("/graph/clear", null));
        Path pdf = dir.resolve("net.pdf");

        assertEquals("Cannot export PDF: graph has no nodes", refused(post("/export/pdf", fileBody(pdf, ""))));
        assertFalse(Files.exists(pdf));
    }

    @Test
    void pngExportFailsWithoutADisplayAndSaysItFailed(@TempDir Path dir) throws Exception {
        Path png = dir.resolve("net.png");

        String error = refused(post("/export/png", fileBody(png, ", 'width': 320, 'height': 200")));

        assertTrue(error.startsWith("Export failed"), error);
    }

    // ─── Imports and generated graphs ────────────────────────────────

    @Test
    void importOpensAWorkspaceOfItsOwnByDefaultAndAppendsWhenAsked(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("net.gexf");
        ok(post("/export/gexf", fileBody(file, "")));
        ok(post("/graph/node/add", "{'id': 'extra'}"));

        JsonObject fresh = ok(post("/import/gexf", fileBody(file, "")));

        assertEquals("new_workspace", fresh.get("import_mode").getAsString());
        assertEquals(5, fresh.get("node_count").getAsInt());
        JsonArray list = ok(get("/workspace/list")).getAsJsonArray("workspaces");
        assertEquals(2, list.size());
        assertEquals(6, list.get(0).getAsJsonObject().get("node_count").getAsInt());
        assertEquals("net.gexf", list.get(1).getAsJsonObject().get("name").getAsString());

        ok(post("/workspace/switch", "{'index': 0}"));
        JsonObject appended = ok(post("/import/file", fileBody(file, ", 'mode': 'append', 'max_node_size': 20")));

        assertEquals("append", appended.get("import_mode").getAsString());
        assertEquals(2, ok(get("/workspace/list")).getAsJsonArray("workspaces").size());
        assertEquals(6, graph().getNodeCount(), "the five imported nodes merged into the ones already there");
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"/import/gexf", "/import/graphml", "/import/csv", "/import/file"})
    void importOfAMissingFileNamesIt(String path) throws Exception {
        assertEquals("File not found: /nonexistent/net.gexf",
            refused(post(path, "{'file': '/nonexistent/net.gexf'}")));
        assertEquals(1, ok(get("/workspace/list")).getAsJsonArray("workspaces").size());
    }

    @Test
    void importWithAnUnknownModeOrAnUnreadableFileOpensNothing(@TempDir Path dir) throws Exception {
        Path notes = Files.writeString(dir.resolve("notes.txt"), "these are not a network");
        Path real = dir.resolve("net.gexf");
        ok(post("/export/gexf", fileBody(real, "")));

        String mode = refused(post("/import/gexf", fileBody(real, ", 'mode': 'sideways'")));
        String format = refused(post("/import/file", fileBody(notes, "")));

        assertTrue(mode.startsWith("Unknown import mode 'sideways'"), mode);
        assertTrue(format.startsWith("Import failed"), format);
        assertEquals(1, ok(get("/workspace/list")).getAsJsonArray("workspaces").size());
        assertEquals(5, graph().getNodeCount());
    }

    @Test
    void generatedGraphWithASeedIsTheSameEachTime() throws Exception {
        String body = "{'model': 'preferential_attachment', 'nodes': 20, 'edges_per_node': 2, 'seed': 7}";

        JsonObject first = ok(post("/graph/generate", body));
        JsonObject second = ok(post("/graph/generate", body));

        assertTrue(first.get("reproducible").getAsBoolean());
        assertEquals(20, first.get("node_count").getAsInt());
        assertEquals(first.get("edge_count").getAsInt(), second.get("edge_count").getAsInt());
        assertEquals(20, graph().getNodeCount());
        assertEquals(3, ok(get("/workspace/list")).getAsJsonArray("workspaces").size());
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
        "{'model': 'nope', 'nodes': 5} | Unknown model 'nope'",
        "{'model': 'random', 'nodes': 0} | nodes must be between 2 and 20000",
        "{'model': 'random', 'nodes': 5, 'wiring_probability': 7} | wiring_probability",
    })
    void generatorThatCannotRunSaysWhyAndOpensNothing(String body, String expected) throws Exception {
        String error = refused(post("/graph/generate", body));

        assertTrue(error.contains(expected), error);
        assertEquals(1, ok(get("/workspace/list")).getAsJsonArray("workspaces").size());
    }

    // ─── Preview settings ────────────────────────────────────────────

    @Test
    void previewSettingsAreSetAndReadBack() throws Exception {
        JsonObject r = ok(post("/preview/settings", "{'background-color': '#ff0000', 'edge.thickness': 2.5,"
            + " 'node.label.font': 'Serif 14 Italic', 'edge.color': 'source', 'node.opacity': '50',"
            + " 'node.label.show': 'true'}"));

        assertEquals(6, r.get("properties_set").getAsInt());
        assertFalse(r.has("unapplied_properties"));
        JsonObject settings = ok(get("/preview/settings")).getAsJsonObject("settings");
        assertEquals("#ff0000", settings.get("background.color").getAsString(), settings.toString());
        assertEquals(2.5, settings.get("edge.thickness").getAsDouble(), 1e-6);
        // A logical font: every JVM has it, so the family read back is the one asked for. A named
        // font such as Arial comes back as Dialog on a machine without it, as on CI's Linux.
        assertEquals("Serif 14 Italic", settings.get("node.label.font").getAsString());
        assertEquals("original", settings.get("edge.color").getAsString(), "source is stored as original");
        assertEquals(50.0, settings.get("node.opacity").getAsDouble(), 1e-6);
        assertTrue(settings.get("node.label.show").getAsBoolean());
    }

    @Test
    void previewValuesThatCannotBeReadAreNamedAndLeftUnchanged() throws Exception {
        final JsonObject before = ok(get("/preview/settings")).getAsJsonObject("settings");

        JsonObject r = ok(post("/preview/settings", "{'background-color': 'red', 'arrow.size': 'big',"
            + " 'node.label.font': 5, 'edge.curved': 'yes', 'nope.nope': 1}"));

        assertEquals(0, r.get("properties_set").getAsInt());
        assertEquals("[\"nope.nope\"]", r.getAsJsonArray("unknown_properties").toString());
        assertEquals(4, r.getAsJsonArray("unapplied_properties").size());
        assertEquals(before, ok(get("/preview/settings")).getAsJsonObject("settings"));
    }

    @Test
    void previewSettingsNestedUnderSettingsAreUnwrapped() throws Exception {
        JsonObject r = ok(post("/preview/settings", "{'settings': {'edge.thickness': 4}}"));

        assertEquals(1, r.get("properties_set").getAsInt());
        JsonObject settings = ok(get("/preview/settings")).getAsJsonObject("settings");
        assertEquals(4.0, settings.get("edge.thickness").getAsDouble(), 1e-6);
        assertFalse(settings.has("settings"));
    }

    @Test
    void emptyPreviewRequestSetsNothing() throws Exception {
        assertEquals(0, ok(post("/preview/settings", "{}")).get("properties_set").getAsInt());
    }

    // ─── View ────────────────────────────────────────────────────────

    @Test
    void selectionReportsTheStateOfTheCanvas() throws Exception {
        JsonObject r = ok(get("/selection"));

        assertTrue(r.get("listener_active").getAsBoolean());
        assertEquals(0, r.get("selected_count").getAsInt());
        assertEquals(0, r.getAsJsonArray("selected_now").size());
        assertEquals(r.getAsJsonArray("clicks").size(), r.get("click_count").getAsInt());
        assertTrue(r.has("zoom") && r.has("selection_enabled") && r.has("rectangle_selection"), r.toString());
        assertEquals(0, ok(get("/selection?clear=true")).get("click_count").getAsInt());
    }

    @Test
    void selectionModeIsSetAndReadBack() throws Exception {
        assertEquals("direct", ok(post("/view/selection", "{'mode': 'direct'}")).get("mode").getAsString());
        assertEquals("off", ok(post("/view/selection", "{'mode': 'OFF'}")).get("mode").getAsString());
        assertEquals("disable", ok(post("/view/selection", "{'mode': 'disable'}")).get("mode").getAsString());
        assertEquals("rectangle", ok(post("/view/selection", null)).get("mode").getAsString());
        assertTrue(ok(get("/selection")).get("rectangle_selection").getAsBoolean());
        assertEquals("Unknown selection mode: lasso (use rectangle|direct|disable)",
            refused(post("/view/selection", "{'mode': 'lasso'}")));
    }

    @Test
    void focusDefaultsToTheWholeGraphAndSetsTheZoomAsked() throws Exception {
        assertEquals("graph", ok(post("/view/focus", null)).get("mode").getAsString());
        assertEquals("zero", ok(post("/view/focus", "{'mode': 'zero', 'zoom': 2.0}")).get("mode").getAsString());

        assertEquals(2.0, ok(get("/selection")).get("zoom").getAsDouble(), 1e-3);
    }

    @Test
    void focusOnANodeAnEdgeOrARegionAnswersWithItsMode() throws Exception {
        assertEquals("node", ok(post("/view/focus", "{'mode': 'node', 'id': 'a'}")).get("mode").getAsString());
        assertEquals("edge", ok(post("/view/focus",
            "{'mode': 'edge', 'source': 'b', 'target': 'a'}")).get("mode").getAsString());
        assertEquals("region", ok(post("/view/focus",
            "{'mode': 'REGION', 'x': 0, 'y': 0, 'w': 100, 'h': 50}")).get("mode").getAsString());
    }

    @Test
    void focusWithASelectionCountsOnlyTheNodesThatExist() throws Exception {
        JsonObject cleared = ok(post("/view/focus", "{'select': []}"));
        JsonObject asked = ok(post("/view/focus", "{'select': ['a', 'zz']}"));

        assertEquals(0, cleared.get("selected").getAsInt());
        assertTrue(asked.get("selected").getAsInt() <= 1, asked.toString());
        assertFalse(ok(post("/view/focus", null)).has("selected"));
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
        "{'mode': 'node'} | Missing 'id' for mode=node",
        "{'mode': 'node', 'id': 'zz'} | Node not found: zz",
        "{'mode': 'edge', 'source': 'a'} | Missing 'source'/'target' for mode=edge",
        "{'mode': 'edge', 'source': 'a', 'target': 'zz'} | Edge endpoints not found",
        "{'mode': 'edge', 'source': 'a', 'target': 'e'} | Edge not found: a -> e",
        "{'mode': 'region', 'x': 1, 'y': 2, 'w': 3} | Missing x/y/w/h for mode=region",
        "{'mode': 'sideways'} | Unknown mode: sideways (use graph",
    })
    void focusThatCannotBeMadeSaysWhy(String body, String expected) throws Exception {
        assertTrue(refused(post("/view/focus", body)).startsWith(expected));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
        "{'mode': 'region', 'x': 'left', 'y': 0, 'w': 1, 'h': 1}",
        "{'zoom': 'close'}",
        "{'select': 'a'}",
    })
    void focusValueOfTheWrongTypeIsReported(String body) throws Exception {
        assertTrue(unreadable(post("/view/focus", body)).contains("POST /view/focus"));
    }

    @Test
    void perspectivesAreNotOfferedWithoutGephisWindow() throws Exception {
        assertEquals("No perspective controller (headless?)", refused(get("/perspective")));
        assertEquals("No perspective controller (headless?)",
            refused(post("/perspective/switch", "{'name': 'Preview'}")));
    }

    @Test
    void timelineOfAGraphWithoutTimeHasNoBounds() throws Exception {
        JsonObject r = ok(get("/timeline"));

        assertFalse(r.get("graph_is_dynamic").getAsBoolean());
        assertFalse(r.get("has_valid_bounds").getAsBoolean());
        assertFalse(r.get("timeline_enabled").getAsBoolean());
        assertEquals(0, r.getAsJsonArray("dynamic_columns").size());
    }

    // ─── Requests the server does not know ───────────────────────────

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource({"GET, /nope", "PUT, /graph/clear", "DELETE, /graph/clear", "POST, /graph/stats",
        "GET, /graph/node/get/", "DELETE, /graph/node/"})
    void unknownEndpointOrMethodIsNamed(String method, String path) throws Exception {
        String error = refused(call(method, path, "PUT".equals(method) ? "{}" : null));

        assertTrue(error.startsWith("Unknown endpoint: " + method + " " + path)
            || error.equals("Missing node ID"), error);
        assertEquals(5, graph().getNodeCount());
    }
}
