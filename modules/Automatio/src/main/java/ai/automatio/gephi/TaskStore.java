// Copyright (c) 2027 Automatio OÜ
// SPDX-License-Identifier: MIT

package ai.automatio.gephi;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/** The newest questions, kept in a file so that they survive a restart. */
class TaskStore {

    static final int MAX_TASKS = 50;

    private static final Logger LOGGER = Logger.getLogger(TaskStore.class.getName());
    private static final Gson GSON = new Gson();

    private final Path file;
    private final List<ResearchTask> tasks = new ArrayList<>();

    TaskStore(Path file) {
        this.file = file;
        if (Files.exists(file)) {
            try {
                ResearchTask[] saved =
                        GSON.fromJson(Files.readString(file), ResearchTask[].class);
                if (saved != null) {
                    tasks.addAll(List.of(saved));
                }
            } catch (IOException | JsonParseException e) {
                LOGGER.log(Level.WARNING, "Failed to read " + file, e);
            }
        }
    }

    synchronized List<ResearchTask> getAll() {
        return List.copyOf(tasks);
    }

    synchronized void add(ResearchTask task) {
        tasks.add(0, task);
        if (tasks.size() > MAX_TASKS) {
            tasks.remove(tasks.size() - 1);
        }
        write();
    }

    /** Does nothing when the task was removed in the meantime. */
    synchronized void update(ResearchTask task) {
        for (int i = 0; i < tasks.size(); i++) {
            ResearchTask current = tasks.get(i);
            if (current.id().equals(task.id())) {
                if (!current.equals(task)) {
                    tasks.set(i, task);
                    write();
                }
                return;
            }
        }
    }

    synchronized void remove(String id) {
        if (tasks.removeIf(task -> task.id().equals(id))) {
            write();
        }
    }

    private void write() {
        try {
            Files.createDirectories(file.getParent());
            Path part = file.resolveSibling(file.getFileName() + ".part");
            Files.writeString(part, GSON.toJson(tasks));
            Files.move(part, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            LOGGER.log(Level.WARNING, "Failed to write " + file, e);
        }
    }
}
