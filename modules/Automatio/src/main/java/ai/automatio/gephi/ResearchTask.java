// Copyright (c) 2027 Automatio OÜ
// SPDX-License-Identifier: MIT

package ai.automatio.gephi;

import ai.automatio.gephi.AutomatioClient.Reply;

/**
 * A question and what became of it.
 *
 * @param fill where the answer can be written, {@code null} for a question without a table
 * @param goal what is sent, {@code null} once the server has it
 * @param jobId the server's id, {@code null} until the server has the question
 * @param note what to say while there is no answer, {@code null} for nothing
 */
record ResearchTask(
        String id,
        String question,
        Fill fill,
        String goal,
        String jobId,
        State state,
        String answer,
        int credits,
        String note) {

    enum State {
        RUNNING,
        DONE,
        FAILED
    }

    /**
     * @param nameColumn the id of the node column with the names that were sent
     * @param valueColumn the title of the column to fill
     */
    record Fill(String nameColumn, String valueColumn) {}

    static ResearchTask create(String id, String question, Fill fill, String goal) {
        return new ResearchTask(id, question, fill, goal, null, State.RUNNING, null, 0, null);
    }

    boolean isRunning() {
        return state == State.RUNNING;
    }

    ResearchTask after(Reply reply) {
        if (reply instanceof Reply.Running running) {
            return new ResearchTask(
                    id, question, fill, null, running.jobId(), state, null, 0, null);
        }
        if (reply instanceof Reply.Done done) {
            return new ResearchTask(
                    id,
                    question,
                    fill,
                    null,
                    done.jobId(),
                    State.DONE,
                    done.answer(),
                    done.credits(),
                    null);
        }
        if (reply instanceof Reply.Later later) {
            return new ResearchTask(id, question, fill, goal, jobId, state, null, 0, later.text());
        }
        String note = ((Reply.Failed) reply).text();
        return new ResearchTask(id, question, fill, null, jobId, State.FAILED, null, 0, note);
    }
}
