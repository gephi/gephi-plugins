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

package org.gephi.plugins.mcp.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.GraphicsEnvironment;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JTextField;
import org.gephi.plugins.mcp.Installer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.openide.util.NbPreferences;

/**
 * The server control dialog's panel and the module entry points behind it, without a display:
 * the server is started, stopped and moved to another port through the same buttons the user
 * presses, and a port that is taken or unusable is reported in the panel.
 */
class ServerControlPanelTest {

    private static final long WAIT_MS = 15_000;

    /** The module is restored once; its delayed start is over before any test runs. */
    @BeforeAll
    static void restoreTheModule() throws Exception {
        int port = freePort();
        Installer.setPreferredPort(port);
        new Installer().restored();
        await(Installer::isServerRunning, "the delayed start after restored()");
        assertEquals(port, Installer.getRunningPort());
        Installer.requestStop();
        assertFalse(Installer.isServerRunning());
    }

    @AfterEach
    void stopTheServer() {
        Installer.requestStop();
    }

    @AfterAll
    static void forgetThePort() {
        Installer.requestStop();
        NbPreferences.forModule(Installer.class).remove("port");
    }

    private static int freePort() throws Exception {
        try (ServerSocket s = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            return s.getLocalPort();
        }
    }

    private static void await(BooleanSupplier condition, String what) throws Exception {
        long deadline = System.currentTimeMillis() + WAIT_MS;
        while (!condition.getAsBoolean()) {
            assertTrue(System.currentTimeMillis() < deadline, "timed out waiting for " + what);
            Thread.sleep(20);
        }
    }

    private static <T extends Component> List<T> parts(ServerControlPanel panel, Class<T> type) {
        List<T> found = new ArrayList<>();
        for (Component c : panel.getComponents()) {
            if (type.isInstance(c)) {
                found.add(type.cast(c));
            }
        }
        return found;
    }

    /** The panel's controls, found by where the panel puts them. */
    private static final class Controls {
        final JLabel status;
        final JLabel message;
        final JTextField port;
        final JButton start;
        final JButton stop;

        Controls(ServerControlPanel panel) {
            List<JLabel> labels = parts(panel, JLabel.class);
            final List<JButton> buttons = parts(panel, JButton.class);
            status = labels.get(0);
            message = labels.get(labels.size() - 1);
            port = parts(panel, JTextField.class).get(0);
            start = buttons.get(0);
            stop = buttons.get(1);
            assertEquals("Start", start.getText());
            assertEquals("Stop", stop.getText());
        }
    }

    @Test
    void panelOfAStoppedServerOffersStartAndShowsThePreferredPort() throws Exception {
        int port = freePort();
        Installer.setPreferredPort(port);

        Controls c = new Controls(new ServerControlPanel());

        assertEquals("Server stopped", c.status.getText());
        assertEquals(Integer.toString(port), c.port.getText());
        assertTrue(c.start.isEnabled());
        assertFalse(c.stop.isEnabled());
        assertTrue(c.message.getText().isBlank());
    }

    @Test
    void startButtonStartsTheServerOnThePortTypedAndStopButtonStopsIt() throws Exception {
        final int port = freePort();
        Controls c = new Controls(new ServerControlPanel());
        c.port.setText(" " + port + " ");

        c.start.doClick();

        await(() -> c.stop.isEnabled() && !c.start.isEnabled(), "the panel to show the server running");
        assertTrue(Installer.isServerRunning());
        assertEquals(port, Installer.getRunningPort());
        assertEquals(port, Installer.getPreferredPort(), "the port typed is remembered");
        assertEquals("Server running at http://127.0.0.1:" + port, c.status.getText());
        assertTrue(c.port.isEnabled());
        try (Socket s = new Socket("127.0.0.1", port)) {
            assertTrue(s.isConnected());
        }

        Controls second = new Controls(new ServerControlPanel());
        assertEquals("Server running at http://127.0.0.1:" + port, second.status.getText());
        assertFalse(second.start.isEnabled());

        c.stop.doClick();

        await(() -> c.start.isEnabled() && !c.stop.isEnabled(), "the panel to show the server stopped");
        assertFalse(Installer.isServerRunning());
        assertEquals(-1, Installer.getRunningPort());
        assertEquals("Server stopped", c.status.getText());
    }

    @Test
    void portThatIsNotUsableIsRefusedInThePanelAndNothingStarts() throws Exception {
        final int before = Installer.getPreferredPort();
        Controls c = new Controls(new ServerControlPanel());

        for (String bad : new String[]{"abc", "80", "65536", ""}) {
            c.port.setText(bad);
            c.start.doClick();

            assertEquals("Enter a port number between 1024 and 65535.", c.message.getText(), bad);
            assertTrue(c.start.isEnabled(), bad);
        }
        assertFalse(Installer.isServerRunning());
        assertEquals(before, Installer.getPreferredPort());
    }

    @Test
    void portAlreadyTakenIsReportedInThePanel() throws Exception {
        try (ServerSocket taken = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            final int port = taken.getLocalPort();
            Controls c = new Controls(new ServerControlPanel());
            c.port.setText(Integer.toString(port));

            c.start.doClick();

            await(() -> !c.message.getText().isBlank() && c.start.isEnabled(), "the bind failure to be shown");
            assertTrue(c.message.getText().startsWith("The Gephi AI server could not start on port " + port + ":"),
                c.message.getText());
            assertFalse(Installer.isServerRunning());
            assertEquals("Server stopped", c.status.getText());
            assertFalse(c.stop.isEnabled());
        }
    }

    @Test
    void startRequestedTwiceKeepsTheOneServer() throws Exception {
        final int port = freePort();
        Installer.setPreferredPort(port);

        assertNull(Installer.requestStart());
        Installer.setPreferredPort(freePort());
        assertNull(Installer.requestStart());

        assertEquals(port, Installer.getRunningPort(), "a second start moved a running server");
    }

    @Test
    void startupFailureIsNotShownWithoutADisplay() {
        BindFailureNotifier.notifyStartupFailure("The Gephi AI server could not start on port 8080");

        assertTrue(GraphicsEnvironment.isHeadless(), "a dialog would have been queued");
    }
}
