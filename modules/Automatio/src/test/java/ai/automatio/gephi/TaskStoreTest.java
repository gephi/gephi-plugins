// Copyright (c) 2027 Automatio OÜ
// SPDX-License-Identifier: MIT

package ai.automatio.gephi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ai.automatio.gephi.AutomatioClient.Reply;
import ai.automatio.gephi.ResearchTask.Fill;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TaskStoreTest {

    private static final ResearchTask TASK =
            ResearchTask.create("1", "Year?", new Fill("label", "year"), "Year? BRCA1");

    private Path file;

    @BeforeEach
    void setUp(@TempDir Path folder) {
        file = folder.resolve("new/questions.json");
    }

    @Test
    void keepsTasksInTheFile() {
        TaskStore store = new TaskStore(file);
        store.add(TASK);
        ResearchTask done = TASK.after(new Reply.Done("j1", "1994", 14));
        store.update(done);

        TaskStore again = new TaskStore(file);

        assertEquals(List.of(done), again.getAll());
    }

    @Test
    void keepsTheNewestTasks() {
        TaskStore store = new TaskStore(file);
        for (int i = 0; i <= TaskStore.MAX_TASKS; i++) {
            store.add(ResearchTask.create("" + i, "?", null, "?"));
        }

        assertEquals(TaskStore.MAX_TASKS, store.getAll().size());
        assertEquals("" + TaskStore.MAX_TASKS, store.getAll().get(0).id());
    }

    @Test
    void doesNotBringARemovedTaskBack() {
        TaskStore store = new TaskStore(file);
        store.add(TASK);
        store.remove("1");
        store.update(TASK.after(new Reply.Running("j1")));

        assertTrue(store.getAll().isEmpty());
    }

    @Test
    void startsEmptyWithADamagedFile() throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, "[{\"id\":");

        assertTrue(new TaskStore(file).getAll().isEmpty());
    }
}
