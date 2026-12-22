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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * The life of a workspace through the API, by its position in the list: made, duplicated,
 * switched to, renamed and deleted; and a project saved, reopened and replaced.
 */
class ApiWorkspaceTest extends ApiTestBase {

    @BeforeEach
    void start() throws Exception {
        network();
    }

    private static JsonArray workspaces() throws Exception {
        return ok(get("/workspace/list")).getAsJsonArray("workspaces");
    }

    private static JsonObject workspace(int index) throws Exception {
        return workspaces().get(index).getAsJsonObject();
    }

    private static int currentIndex() throws Exception {
        JsonArray list = workspaces();
        int current = -1;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).getAsJsonObject().get("current").getAsBoolean()) {
                assertEquals(-1, current, "two workspaces are marked current: " + list);
                current = i;
            }
        }
        return current;
    }

    @Test
    void newWorkspaceIsEmptyBecomesCurrentAndLeavesTheFirstAlone() throws Exception {
        JsonObject made = ok(post("/workspace/new", null));

        JsonArray list = workspaces();
        assertEquals(2, list.size());
        assertEquals(1, currentIndex());
        assertEquals(made.get("workspace_id").getAsInt(), workspace(1).get("id").getAsInt());
        assertEquals(0, workspace(1).get("node_count").getAsInt());
        assertEquals(5, workspace(0).get("node_count").getAsInt());
        assertEquals(4, workspace(0).get("edge_count").getAsInt());
        assertEquals(0, graph().getNodeCount(), "requests now reach the new workspace");
    }

    @Test
    void duplicateCopiesTheGraphAndIsIndependentOfTheOriginal() throws Exception {
        JsonObject copy = ok(post("/workspace/duplicate", "{'index': 0}"));

        assertEquals(2, workspaces().size());
        assertEquals(1, currentIndex());
        assertEquals(copy.get("workspace_id").getAsInt(), workspace(1).get("id").getAsInt());
        assertEquals(5, workspace(1).get("node_count").getAsInt());
        assertEquals(4, workspace(1).get("edge_count").getAsInt());
        assertEquals("x", graph().getNode("a").getAttribute("group"), "attributes came with the copy");

        ok(call("DELETE", "/graph/node/a", null));

        assertEquals(4, workspace(1).get("node_count").getAsInt());
        assertEquals(5, workspace(0).get("node_count").getAsInt(), "editing the copy changed the original");
    }

    @Test
    void switchMakesTheNamedWorkspaceTheOneRequestsReach() throws Exception {
        ok(post("/workspace/new", null));
        ok(post("/graph/node/add", "{'id': 'only'}"));

        ok(post("/workspace/switch", "{'index': 0}"));

        assertEquals(0, currentIndex());
        assertEquals(5, ok(get("/graph/stats")).get("node_count").getAsInt());
        ok(post("/workspace/switch", "{'index': 1}"));
        assertEquals(1, currentIndex());
        assertEquals(1, ok(get("/graph/stats")).get("node_count").getAsInt());
    }

    @Test
    void renameChangesOnlyTheNamedWorkspace() throws Exception {
        ok(post("/workspace/new", null));
        String firstName = workspace(0).get("name").getAsString();

        ok(post("/workspace/rename", "{'index': 1, 'name': 'Second sample'}"));

        assertEquals("Second sample", workspace(1).get("name").getAsString());
        assertEquals(firstName, workspace(0).get("name").getAsString());
        assertEquals(1, currentIndex(), "renaming switched workspace");
    }

    @Test
    void deleteRemovesTheNamedWorkspaceAndShiftsTheIndexesAfterIt() throws Exception {
        ok(post("/workspace/new", null));
        ok(post("/workspace/duplicate", "{'index': 0}"));
        final int keptId = workspace(2).get("id").getAsInt();
        ok(post("/workspace/switch", "{'index': 0}"));

        ok(call("DELETE", "/workspace/delete?index=1", null));

        assertEquals(2, workspaces().size());
        assertEquals(keptId, workspace(1).get("id").getAsInt(), "the workspace after the deleted one moved up");
        assertEquals(0, currentIndex());
        assertEquals(5, graph().getNodeCount());
    }

    @Test
    void deletingTheCurrentWorkspaceLeavesAnotherCurrent() throws Exception {
        ok(post("/workspace/new", null));

        ok(call("DELETE", "/workspace/delete?index=1", null));

        assertEquals(1, workspaces().size());
        assertEquals(0, currentIndex());
        assertEquals(5, ok(get("/graph/stats")).get("node_count").getAsInt());
    }

    @Test
    void deletingTheLastWorkspaceClosesTheProject() throws Exception {
        ok(call("DELETE", "/workspace/delete?index=0", null));

        assertFalse(ok(get("/project/info")).get("has_project").getAsBoolean());
        assertEquals("No project open", refused(get("/workspace/list")));
        assertNull(projects().getCurrentProject());
    }

    /** Each row: method, path, body ("-" for none). There is one workspace, at index 0. */
    @ParameterizedTest(name = "{0} {1} {2}")
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
        "POST | /workspace/switch | {'index': 1}",
        "POST | /workspace/switch | {'index': -1}",
        "POST | /workspace/duplicate | {'index': 9}",
        "POST | /workspace/duplicate | {'index': -1}",
        "POST | /workspace/rename | {'index': 7, 'name': 'x'}",
        "DELETE | /workspace/delete?index=7 | -",
    })
    void indexOutsideTheListIsRefusedAndChangesNothing(String method, String path, String body) throws Exception {
        String error = refused(call(method, path, "-".equals(body) ? null : body));

        assertTrue(error.startsWith("Workspace index out of range: "), error);
        assertEquals(1, workspaces().size());
        assertEquals(0, currentIndex());
        assertEquals("Workspace 1", workspace(0).get("name").getAsString());
        assertEquals(5, graph().getNodeCount());
    }

    @ParameterizedTest
    @CsvSource({"/workspace/delete?index=abc", "/workspace/delete?index=-3", "/workspace/delete?index=",
        "/workspace/delete"})
    void deleteWithoutAReadableIndexDeletesNothing(String path) throws Exception {
        assertEquals("Missing 'index' query parameter", refused(call("DELETE", path, null)));
        assertEquals(1, workspaces().size());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
        "/workspace/switch | {'index': 'first'}",
        "/workspace/duplicate | {'index': {'n': 0}}",
        "/workspace/rename | {'index': 0, 'name': {'text': 'x'}}",
    })
    void indexOrNameOfTheWrongTypeIsReported(String path, String body) throws Exception {
        String error = unreadable(post(path, body));

        assertTrue(error.contains("POST " + path), error);
        assertEquals(1, workspaces().size());
        assertEquals("Workspace 1", workspace(0).get("name").getAsString());
    }

    @Test
    void projectInfoDescribesTheCurrentWorkspace() throws Exception {
        JsonObject info = ok(get("/project/info"));

        assertTrue(info.get("has_project").getAsBoolean());
        assertEquals(projects().getCurrentWorkspace().getId(), info.get("workspace_id").getAsInt());
        assertEquals(5, info.get("node_count").getAsInt());
        assertEquals(4, info.get("edge_count").getAsInt());
        assertFalse(info.get("is_directed").getAsBoolean());
        assertFalse(info.get("is_mixed").getAsBoolean());

        ok(post("/graph/edge/add", "{'source': 'd', 'target': 'e'}"));

        assertTrue(ok(get("/project/info")).get("is_mixed").getAsBoolean());
    }

    @Test
    void newProjectReplacesTheOpenOne() throws Exception {
        ok(post("/workspace/new", null));

        JsonObject created = ok(post("/project/new", "{'name': 'Second study'}"));

        assertEquals(1, workspaces().size());
        assertEquals(created.get("workspace_id").getAsInt(), workspace(0).get("id").getAsInt());
        assertEquals(0, graph().getNodeCount());
    }

    @Test
    void savedProjectReopensWithItsGraph(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("made here").resolve("study.gephi");

        JsonObject saved = ok(post("/project/save", "{'file': " + quoted(file) + "}"));

        assertEquals(file.toString(), saved.get("file").getAsString());
        assertEquals(Files.size(file), saved.get("bytes").getAsLong());
        assertTrue(Files.size(file) > 0);

        ok(post("/graph/clear", null));
        JsonObject opened = ok(post("/project/open", "{'file': " + quoted(file) + "}"));

        assertEquals(5, opened.get("node_count").getAsInt());
        assertEquals(4, opened.get("edge_count").getAsInt());
        assertFalse(opened.has("warning"));
        assertEquals("Ada Fennimore", graph().getNode("a").getLabel());
        assertEquals(3.0, graph().getEdge(graph().getNode("c"), graph().getNode("a")).getWeight(), 1e-9);
    }

    @Test
    void projectSavedEmptyReopensWithAWarning(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("empty.gephi");
        ok(post("/graph/clear", null));
        ok(post("/project/save", "{'file': " + quoted(file) + "}"));

        JsonObject opened = ok(post("/project/open", "{'file': " + quoted(file) + "}"));

        assertEquals(0, opened.get("node_count").getAsInt());
        assertTrue(opened.get("warning").getAsString().contains("no nodes"), opened.toString());
    }

    @Test
    void saveIntoAFolderThatCannotBeMadeIsRefusedBeforeGephiIsAsked(@TempDir Path dir) throws Exception {
        Path blocker = Files.writeString(dir.resolve("a-file"), "not a folder");
        Path file = blocker.resolve("sub").resolve("study.gephi");

        String error = refused(post("/project/save", "{'file': " + quoted(file) + "}"));

        assertTrue(error.contains("does not exist and could not be created"), error);
        assertFalse(Files.exists(file));
    }

    @Test
    void fileThatIsNotAProjectIsReportedAsAFailedOpen(@TempDir Path dir) throws Exception {
        Path notAProject = Files.writeString(dir.resolve("notes.gephi"), "these are not the bytes of a project");

        String error = refused(post("/project/open", "{'file': " + quoted(notAProject) + "}"));

        assertTrue(error.startsWith("Failed to open project: "), error);
    }

    @Test
    void fileThatIsNotAProjectLeavesTheOpenProjectAsItWas(@TempDir Path dir) throws Exception {
        Path notAProject = Files.writeString(dir.resolve("notes.gephi"), "these are not the bytes of a project");

        String error = refused(post("/project/open", "{'file': " + quoted(notAProject) + "}"));

        assertTrue(error.contains("is not a Gephi project file"), error);
        assertTrue(projects().hasCurrentProject(), "the project that was open is still open");
        assertEquals(5, graph().getNodeCount());
        assertEquals(4, graph().getEdgeCount());
    }

    @Test
    void archiveWithoutAProjectInsideLeavesTheOpenProjectAsItWas(@TempDir Path dir) throws Exception {
        Path archive = dir.resolve("other.gephi");
        try (java.util.zip.ZipOutputStream zip = new java.util.zip.ZipOutputStream(Files.newOutputStream(archive))) {
            zip.putNextEntry(new java.util.zip.ZipEntry("readme.txt"));
            zip.write("an archive, but no project".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            zip.closeEntry();
        }

        String error = refused(post("/project/open", "{'file': " + quoted(archive) + "}"));

        assertTrue(error.contains("is not a Gephi project file"), error);
        assertEquals(5, graph().getNodeCount());
    }

    @Test
    void folderGivenAsAProjectLeavesTheOpenProjectAsItWas(@TempDir Path dir) throws Exception {
        String error = refused(post("/project/open", "{'file': " + quoted(dir) + "}"));

        assertTrue(error.contains("is not a Gephi project file"), error);
        assertEquals(5, graph().getNodeCount());
    }
}
