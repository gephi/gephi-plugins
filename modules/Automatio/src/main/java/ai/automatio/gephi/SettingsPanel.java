// Copyright (c) 2027 Automatio OÜ
// SPDX-License-Identifier: MIT

package ai.automatio.gephi;

import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.net.MalformedURLException;
import java.net.URL;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import org.openide.DialogDescriptor;
import org.openide.DialogDisplayer;
import org.openide.NotificationLineSupport;
import org.openide.awt.HtmlBrowser;
import org.openide.util.NbBundle;
import org.openide.util.NbPreferences;

/** The API key, and where to get one. */
final class SettingsPanel extends JPanel {

    private static final String KEYS_URL = "https://automatio.ai/integrations?tab=api-keys";
    private static final String API_KEY = "apiKey";

    private final JPasswordField key = new JPasswordField(getApiKey(), 32);

    private SettingsPanel() {
        super(new GridBagLayout());
        key.setName("automatio.apiKey");
        JLabel label = new JLabel(message("key"));
        label.setLabelFor(key);
        JButton make = new JButton(message("make"));
        make.setToolTipText(KEYS_URL);
        make.addActionListener(e -> openUrl(KEYS_URL));
        add(label, 0);
        add(key, 1);
        add(make, 2);
        add(new JLabel("<html><div width=\"380\">" + message("note") + "</div></html>"), 3);
    }

    private void add(JComponent part, int y) {
        GridBagConstraints place = new GridBagConstraints();
        place.gridy = y;
        place.weightx = 1;
        place.anchor = GridBagConstraints.WEST;
        place.fill = part instanceof JButton ? GridBagConstraints.NONE : GridBagConstraints.HORIZONTAL;
        place.insets = new Insets(4, 12, 4, 12);
        add(part, place);
    }

    static String getApiKey() {
        return NbPreferences.forModule(SettingsPanel.class).get(API_KEY, "");
    }

    static void showDialog() {
        SettingsPanel panel = new SettingsPanel();
        DialogDescriptor dialog = new DialogDescriptor(panel, message("title"));
        NotificationLineSupport problem = dialog.createNotificationLineSupport();
        Runnable check =
                () -> {
                    boolean isValid = panel.text().matches("[\\x21-\\x7e]*");
                    dialog.setValid(isValid);
                    if (isValid) {
                        problem.clearMessages();
                    } else {
                        problem.setErrorMessage(message("problem"));
                    }
                };
        panel.key.getDocument().addDocumentListener(new TextListener(check));
        if (DialogDisplayer.getDefault().notify(dialog) == DialogDescriptor.OK_OPTION) {
            NbPreferences.forModule(SettingsPanel.class).put(API_KEY, panel.text());
        }
    }

    static void openUrl(String url) {
        try {
            HtmlBrowser.URLDisplayer.getDefault().showURLExternal(new URL(url));
        } catch (MalformedURLException e) {
            throw new IllegalArgumentException(e);
        }
    }

    private String text() {
        return new String(key.getPassword()).strip();
    }

    private static String message(String key) {
        return NbBundle.getMessage(SettingsPanel.class, "SettingsPanel." + key);
    }
}
