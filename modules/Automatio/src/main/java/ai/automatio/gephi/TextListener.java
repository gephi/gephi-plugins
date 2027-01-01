// Copyright (c) 2027 Automatio OÜ
// SPDX-License-Identifier: MIT

package ai.automatio.gephi;

import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

record TextListener(Runnable onChange) implements DocumentListener {

    @Override
    public void insertUpdate(DocumentEvent event) {
        onChange.run();
    }

    @Override
    public void removeUpdate(DocumentEvent event) {
        onChange.run();
    }

    @Override
    public void changedUpdate(DocumentEvent event) {
        onChange.run();
    }
}
