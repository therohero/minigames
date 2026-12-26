package dev.minigames.panel;

import com.formdev.flatlaf.FlatClientProperties;
import com.google.gson.*;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import javax.swing.text.*;
import java.awt.*;
import java.awt.event.*;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.List;
import java.util.function.*;

import static dev.minigames.panel.Ui.*;

/** The control panel: replaces the Paper window and covers games, players, sharing and settings. */
final class Window extends JFrame {
    private final Settings settings = Settings.load();
    private final Server server = new Server(settings, this::log, s -> SwingUtilities.invokeLater(() -> status(s)));
    private final Tunnel tunnel = new Tunnel(settings, l -> SwingUtilities.invokeLater(() -> tunnelLine(l)), () -> SwingUtilities.invokeLater(this::showTunnel));
    private final Link e4mc = new E4mc(l -> SwingUtilities.invokeLater(() -> tunnelLine(l)), () -> SwingUtilities.invokeLater(this::showTunnel));
    private final JComboBox<String> via = new JComboBox<>(new String[]{"e4mc: friends only need the address", "Cloudflare: friends need a join file"});
    private final JLabel shareHelp = label("", 13, false, DIM);
    private final JPanel own = card(new BorderLayout(0, 10));

    private final CardLayout cards = new CardLayout();
    private final JPanel pages = new JPanel(cards);
    private final Map<String, JToggleButton> nav = new LinkedHashMap<>();
    private final JLabel statusText = label("Stopped", 13, true, DIM), message = label(" ", 13, false, DIM);
    private final JButton startStop = primary("Start server", this::toggleServer), restart = button("Restart", server::restart);
    private final javax.swing.Timer clearMessage = new javax.swing.Timer(6000, e -> message.setText(" "));

    // overview
    private final JLabel vPlayers = value(), vTps = value(), vMspt = value(), vMem = value(), vAddress = label("", 15, true, TEXT);
    private final Chart tps = new Chart(0, 20, GOOD), online = new Chart(0, 10, ACCENT);
    // console
    private final JTextPane console = new JTextPane();
    private final JTextField command = new JTextField();
    private final List<String> history = new ArrayList<>();
    private int historyAt;
    // tables
    private final DefaultTableModel players = model("Name", "Where", "Health", "Ping", "Mode", "Op", "Wins", "Coins"), matches = model("ID", "Game", "State", "Time", "Alive", "Players");
    private final JTable playerTable = table(players), matchTable = table(matches);
    private final DefaultListModel<String> banned = new DefaultListModel<>(), whitelisted = new DefaultListModel<>();
    private final JPanel types = new JPanel(new GridLayout(0, 2, 12, 12));
    private String typesShown = "";
    // share
    private final JTextArea tunnelLog = new JTextArea();
    private final JLabel tunnelState = label("", 15, true, DIM), tunnelHost = label("", 18, true, TEXT);
    private final JButton tunnelButton = primary("Open to friends", this::toggleTunnel), copyAddress = button("Copy address", this::copyAddress), copyCommand = button("Copy join command", this::copyJoin), saveScripts = button("Save join files...", this::saveScripts);

    Window() {
        super("Minigames");
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setMinimumSize(new Dimension(980, 640));
        setSize(1180, 760);
        setLocationRelativeTo(null);
        addWindowListener(new WindowAdapter() { @Override public void windowClosing(WindowEvent e) { quit(); } });
        Runtime.getRuntime().addShutdownHook(new Thread(() -> { tunnel.stop(); e4mc.stop(); server.stopAndWait(); }));
        clearMessage.setRepeats(false);

        JPanel side = new JPanel(new BorderLayout());
        side.setBackground(SIDE);
        side.setPreferredSize(new Dimension(190, 0));
        side.setBorder(new EmptyBorder(20, 12, 16, 12));
        JLabel logo = label("Minigames", 20, true, ACCENT);
        logo.setBorder(new EmptyBorder(0, 10, 18, 0));
        side.add(logo, BorderLayout.NORTH);
        JPanel links = clear(new GridLayout(0, 1, 0, 4));
        ButtonGroup group = new ButtonGroup();
        page("Overview", overview(), links, group);
        page("Games", games(), links, group);
        page("Players", players(), links, group);
        page("Console", console(), links, group);
        page("Share", share(), links, group);
        page("Settings", settingsPage(), links, group);
        JPanel top = clear(new BorderLayout());
        top.add(links, BorderLayout.NORTH);
        side.add(top, BorderLayout.CENTER);
        side.add(button("Open server folder", this::openFolder), BorderLayout.SOUTH);

        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(BG);
        bar.setBorder(new EmptyBorder(16, 24, 10, 24));
        bar.add(row(14, statusText, message), BorderLayout.CENTER);
        bar.add(row(8, restart, startStop), BorderLayout.EAST);

        JPanel main = new JPanel(new BorderLayout());
        main.add(bar, BorderLayout.NORTH);
        main.add(pages, BorderLayout.CENTER);
        add(side, BorderLayout.WEST);
        add(main, BorderLayout.CENTER);
        show("Overview");
        status(Server.Status.STOPPED);
        showTunnel();
        Thread.ofVirtual().start(this::poll);
    }

    void show(String page) { nav.get(page).setSelected(true); cards.show(pages, page); }

    private void page(String name, JPanel p, JPanel links, ButtonGroup g) {
        JToggleButton b = new JToggleButton(name);
        b.setHorizontalAlignment(SwingConstants.LEFT);
        b.setFont(b.getFont().deriveFont(14f));
        b.putClientProperty(FlatClientProperties.STYLE, "margin: 9,12,9,12; borderWidth: 0; focusWidth: 0; background: #111318; hoverBackground: #1c1f27; selectedBackground: #2a2320; selectedForeground: #ff8a4c");
        b.addActionListener(e -> show(name));
        g.add(b);
        links.add(b);
        nav.put(name, b);
        pages.add(p, name);
    }

    // ---- helpers ----
    private static JLabel value() { return label("–", 26, true, TEXT); }
    private static DefaultTableModel model(String... cols) { return new DefaultTableModel(cols, 0) { @Override public boolean isCellEditable(int r, int c) { return false; } }; }
    private static JTable table(DefaultTableModel m) {
        JTable t = new JTable(m);
        t.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        t.setFillsViewportHeight(true);
        t.setBackground(CARD);
        return t;
    }
    private void say(String s, boolean error) { message.setText(s); message.setForeground(error ? BAD : GOOD); clearMessage.restart(); }
    private static JsonObject json(Object... kv) {
        JsonObject o = new JsonObject();
        for (int i = 0; i < kv.length; i += 2) if (kv[i + 1] instanceof Number n) o.addProperty((String) kv[i], n); else o.addProperty((String) kv[i], String.valueOf(kv[i + 1]));
        return o;
    }
    private void act(String done, Object... kv) {
        JsonObject o = json(kv);
        Thread.ofVirtual().start(() -> { String err = server.action(o); SwingUtilities.invokeLater(() -> {
            say(err == null ? done : err, err != null);
            if (err != null) typesShown = ""; // redraw the settings the server really has
        }); });
    }
    private void tunnelLine(String l) { append(tunnelLog, l); }
    private static void append(JTextArea a, String l) {
        a.append(l + "\n");
        if (a.getLineCount() > 500) try { a.replaceRange("", 0, a.getLineEndOffset(50)); } catch (BadLocationException ignored) {}
        a.setCaretPosition(a.getDocument().getLength());
    }

    // ---- server state ----
    private void toggleServer() {
        if (server.status() != Server.Status.STOPPED) { server.stop(); return; }
        if (!Server.eulaAccepted()) {
            Object[] options = {"I accept", "Read the EULA", "Cancel"};
            int r = JOptionPane.showOptionDialog(this, "Running a Minecraft server requires accepting the Minecraft EULA.\nhttps://aka.ms/MinecraftEULA", "Minecraft EULA", JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, options, options[2]);
            if (r == 1) browse("https://aka.ms/MinecraftEULA");
            if (r != 0) return;
            try { Server.acceptEula(); } catch (IOException e) { say("Could not write eula.txt: " + e.getMessage(), true); return; }
        }
        server.start();
    }
    private void browse(String url) { try { Desktop.getDesktop().browse(URI.create(url)); } catch (Exception e) { say("Open " + url + " in your browser", false); } }
    private void openFolder() {
        try { Files.createDirectories(Settings.SERVER); Desktop.getDesktop().open(Settings.SERVER.toFile()); } catch (Exception e) { say("Folder: " + Settings.SERVER, false); }
    }
    private void quit() {
        if (server.status() != Server.Status.STOPPED && JOptionPane.showConfirmDialog(this, "Close the panel and stop the server?", "Minigames", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        say("Stopping...", false);
        startStop.setEnabled(false);
        Thread.ofPlatform().start(() -> { tunnel.stop(); e4mc.stop(); server.stopAndWait(); System.exit(0); });
    }
    private void status(Server.Status s) {
        statusText.setText("●  " + switch (s) { case STOPPED -> "Stopped"; case INSTALLING -> "Installing"; case STARTING -> "Starting"; case RUNNING -> "Running"; case STOPPING -> "Stopping"; });
        statusText.setForeground(switch (s) { case RUNNING -> GOOD; case STOPPED -> DIM; default -> WARN; });
        startStop.setText(s == Server.Status.STOPPED ? "Start server" : "Stop server");
        startStop.setEnabled(s == Server.Status.STOPPED || s == Server.Status.RUNNING || s == Server.Status.STARTING);
        restart.setEnabled(s == Server.Status.RUNNING);
        vAddress.setText("localhost" + (Props.port() == 25565 ? "" : ":" + Props.port()));
        if (s == Server.Status.RUNNING && settings.startTunnelWithServer && !shared().running()) shared().start();
        if (s == Server.Status.STOPPED) { for (JLabel l : List.of(vPlayers, vTps, vMspt, vMem)) l.setText("–"); players.setRowCount(0); matches.setRowCount(0); typesShown = ""; tps.clear(); online.clear(); }
    }
    private void poll() {
        while (true) {
            JsonObject o = server.state();
            if (o != null) SwingUtilities.invokeLater(() -> update(o));
            try { Thread.sleep(1000); } catch (InterruptedException e) { return; }
        }
    }
    void update(JsonObject o) {
        JsonArray ps = o.getAsJsonArray("players");
        double t = o.get("tps").getAsDouble();
        vPlayers.setText(ps.size() + " / " + o.get("maxPlayers").getAsInt());
        vTps.setText("%.1f".formatted(t));
        vTps.setForeground(t > 18 ? GOOD : t > 14 ? WARN : BAD);
        vMspt.setText("%.1f ms".formatted(o.get("mspt").getAsDouble()));
        vMem.setText("%.1f / %.1f GB".formatted(o.get("memUsed").getAsInt() / 1024.0, o.get("memMax").getAsInt() / 1024.0));
        tps.add(t);
        online.max(Math.max(10, o.get("maxPlayers").getAsInt()));
        online.add(ps.size());
        fill(playerTable, players, ps, "name", "where", "health", "ping", "mode", "op", "wins", "coins");
        fill(matchTable, matches, o.getAsJsonArray("games"), "id", "name", "state", "time", "alive", "players");
        list(banned, o.getAsJsonArray("banned"));
        list(whitelisted, o.getAsJsonArray("whitelisted"));
        String ts = o.get("types").toString();
        if (typesShown.isEmpty()) { typesShown = ts; showTypes(o.getAsJsonArray("types")); }
    }
    private static void fill(JTable table, DefaultTableModel m, JsonArray rows, String... keys) {
        int sel = table.getSelectedRow();
        Object key = sel < 0 || sel >= m.getRowCount() ? null : m.getValueAt(sel, 0);
        m.setRowCount(0);
        for (JsonElement e : rows) {
            JsonObject r = e.getAsJsonObject();
            m.addRow(Arrays.stream(keys).map(k -> k.equals("time") ? "%d:%02d".formatted(r.get(k).getAsInt() / 60, r.get(k).getAsInt() % 60) : k.equals("op") ? (r.get(k).getAsBoolean() ? "yes" : "") : r.get(k).getAsString()).toArray());
            if (r.get(keys[0]).getAsString().equals(key)) table.setRowSelectionInterval(m.getRowCount() - 1, m.getRowCount() - 1);
        }
    }
    private static void list(DefaultListModel<String> m, JsonArray a) {
        List<String> l = new ArrayList<>();
        a.forEach(e -> l.add(e.getAsString()));
        if (!l.equals(Collections.list(m.elements()))) { m.clear(); m.addAll(l); }
    }

    // ---- overview ----
    private JPanel overview() {
        JPanel p = Ui.page("Overview"), body = clear(new BorderLayout(0, 14)), stats = clear(new GridLayout(1, 4, 14, 0));
        stats.add(stat("Players online", vPlayers));
        stats.add(stat("TPS (20 is perfect)", vTps));
        stats.add(stat("Time per tick", vMspt));
        stats.add(stat("Memory", vMem));
        body.add(stats, BorderLayout.NORTH);
        JPanel charts = clear(new GridLayout(1, 2, 14, 0));
        charts.add(chart("TPS, last 5 minutes", tps));
        charts.add(chart("Players, last 5 minutes", online));
        body.add(charts, BorderLayout.CENTER);
        JPanel south = clear(new GridLayout(1, 2, 14, 0));
        JPanel join = card(new BorderLayout(0, 8));
        join.add(label("Join from this computer", 13, false, DIM), BorderLayout.NORTH);
        join.add(vAddress, BorderLayout.CENTER);
        join.add(row(8, button("Copy address", () -> { Ui.copy(vAddress.getText()); say("Address copied", false); }), button("Invite friends", () -> show("Share"))), BorderLayout.SOUTH);
        JPanel say = card(new BorderLayout(0, 8));
        say.add(label("Announce to everyone", 13, false, DIM), BorderLayout.NORTH);
        JTextField f = new JTextField();
        Runnable send = () -> { if (!f.getText().isBlank()) { act("Announced", "do", "broadcast", "value", f.getText()); f.setText(""); } };
        f.addActionListener(e -> send.run());
        say.add(f, BorderLayout.CENTER);
        say.add(row(0, button("Send", send)), BorderLayout.SOUTH);
        south.add(join);
        south.add(say);
        body.add(south, BorderLayout.SOUTH);
        p.add(body, BorderLayout.CENTER);
        return p;
    }
    private static JPanel stat(String name, JLabel v) { JPanel c = card(new BorderLayout(0, 4)); c.add(label(name, 13, false, DIM), BorderLayout.NORTH); c.add(v, BorderLayout.CENTER); return c; }
    private static JPanel chart(String name, Chart ch) { JPanel c = card(new BorderLayout(0, 8)); c.add(label(name, 13, false, DIM), BorderLayout.NORTH); c.add(ch, BorderLayout.CENTER); return c; }

    // ---- games ----
    private JPanel games() {
        JPanel p = Ui.page("Games"), live = card(new BorderLayout(0, 10));
        matchTable.getColumnModel().getColumn(5).setPreferredWidth(360);
        JScrollPane s = scroll(matchTable);
        s.setPreferredSize(new Dimension(0, 150));
        live.add(label("Live matches", 14, true, TEXT), BorderLayout.NORTH);
        live.add(s, BorderLayout.CENTER);
        live.add(row(8, button("Start now", () -> match("start", "Match started")), button("Stop match", () -> match("stop", "Match stopped")), button("Stop all", () -> act("All matches stopped", "do", "stopall"))), BorderLayout.SOUTH);
        types.setBackground(BG);
        types.add(label("Start the server to change game settings.", 14, false, DIM));
        JPanel hold = new JPanel(new BorderLayout());
        hold.setBackground(BG);
        hold.add(types, BorderLayout.NORTH);
        JPanel body = clear(new BorderLayout(0, 14));
        body.add(live, BorderLayout.NORTH);
        body.add(scroll(hold), BorderLayout.CENTER);
        p.add(body, BorderLayout.CENTER);
        return p;
    }
    private void match(String what, String done) {
        int r = matchTable.getSelectedRow();
        if (r < 0) { say("Select a match first", true); return; }
        act(done, "do", what, "game", Integer.parseInt((String) matches.getValueAt(r, 0)));
    }
    private static String pretty(String k) { String s = k.replaceAll("([A-Z])", " $1").toLowerCase(); return Character.toUpperCase(s.charAt(0)) + s.substring(1); }
    private void showTypes(JsonArray a) {
        types.removeAll();
        for (JsonElement e : a) {
            JsonObject t = e.getAsJsonObject();
            String id = t.get("id").getAsString(), name = t.get("name").getAsString();
            JPanel c = card(new BorderLayout(0, 10)), head = clear(new BorderLayout());
            JCheckBox on = new JCheckBox("Enabled", t.get("enabled").getAsBoolean());
            on.setOpaque(false);
            on.addActionListener(x -> act(name + (on.isSelected() ? " enabled" : " disabled"), "do", "toggle", "type", id));
            JPanel names = clear(new GridLayout(2, 1));
            names.add(label(name, 15, true, TEXT));
            names.add(label(t.get("desc").getAsString(), 12, false, DIM));
            head.add(names, BorderLayout.CENTER);
            head.add(on, BorderLayout.EAST);
            c.add(head, BorderLayout.NORTH);
            JPanel opts = clear(new GridLayout(0, 2, 10, 6));
            for (var o : t.getAsJsonObject("opts").entrySet()) {
                JPanel r = clear(new BorderLayout(8, 0));
                JSpinner sp = new JSpinner(new SpinnerNumberModel(o.getValue().getAsInt(), 0, 100000, 1));
                sp.setPreferredSize(new Dimension(78, 28));
                sp.addChangeListener(x -> act(name + ": " + pretty(o.getKey()).toLowerCase() + " is now " + sp.getValue() + ", from the next match", "do", "option", "type", id, "key", o.getKey(), "value", sp.getValue()));
                r.add(label(pretty(o.getKey()), 12, false, DIM), BorderLayout.CENTER);
                r.add(sp, BorderLayout.EAST);
                opts.add(r);
            }
            JPanel hold = clear(new BorderLayout());
            hold.add(opts, BorderLayout.NORTH);
            c.add(hold, BorderLayout.CENTER);
            types.add(c);
        }
        types.revalidate();
        types.repaint();
    }

    // ---- players ----
    private JPanel players() {
        JPanel p = Ui.page("Players"), list = card(new BorderLayout(0, 10));
        list.add(scroll(playerTable), BorderLayout.CENTER);
        JComboBox<String> mode = new JComboBox<>(new String[]{"adventure", "survival", "creative", "spectator"});
        JPanel a = row(8, button("Kick", () -> player("Kicked", "do", "kick")), button("Ban", () -> { String n = selected(); if (n != null) { server.command("ban " + n); say("Banned " + n, false); } }),
                button("Heal", () -> player("Healed", "do", "heal")), button("To lobby", () -> player("Sent to the lobby", "do", "lobby")), button("Op / deop", () -> player("Operator changed", "do", "op")),
                mode, button("Set mode", () -> player("Game mode set", "do", "gamemode", "value", mode.getSelectedItem())), button("Give coins", () -> {
                    String v = JOptionPane.showInputDialog(this, "How many coins?", "100");
                    if (v != null && v.trim().matches("-?\\d{1,7}")) player("Coins given", "do", "coins", "value", Integer.parseInt(v.trim()));
                }));
        list.add(a, BorderLayout.SOUTH);
        JPanel lists = clear(new GridLayout(1, 2, 14, 0));
        lists.add(names("Whitelist", whitelisted, "whitelist add ", "whitelist remove "));
        lists.add(names("Banned players", banned, "ban ", "pardon "));
        lists.setPreferredSize(new Dimension(0, 210));
        JPanel body = clear(new BorderLayout(0, 14));
        body.add(list, BorderLayout.CENTER);
        body.add(lists, BorderLayout.SOUTH);
        p.add(body, BorderLayout.CENTER);
        return p;
    }
    private String selected() {
        int r = playerTable.getSelectedRow();
        if (r < 0) { say("Select a player first", true); return null; }
        return (String) players.getValueAt(r, 0);
    }
    private void player(String done, Object... kv) {
        String n = selected();
        if (n == null) return;
        Object[] all = Arrays.copyOf(kv, kv.length + 2);
        all[kv.length] = "player";
        all[kv.length + 1] = n;
        act(done + ": " + n, all);
    }
    private JPanel names(String title, DefaultListModel<String> m, String add, String remove) {
        JPanel c = card(new BorderLayout(0, 8));
        JList<String> l = new JList<>(m);
        l.setBackground(CARD);
        JTextField f = new JTextField();
        f.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Player name");
        Runnable run = () -> {
            String n = f.getText().trim();
            if (!n.matches("[A-Za-z0-9_]{1,16}")) { say("That is not a valid player name", true); return; }
            server.command(add + n);
            f.setText("");
        };
        f.addActionListener(e -> run.run());
        JPanel south = clear(new BorderLayout(8, 0));
        south.add(f, BorderLayout.CENTER);
        south.add(row(8, button("Add", run), button("Remove", () -> { if (l.getSelectedValue() != null) server.command(remove + l.getSelectedValue()); })), BorderLayout.EAST);
        c.add(label(title, 14, true, TEXT), BorderLayout.NORTH);
        c.add(scroll(l), BorderLayout.CENTER);
        c.add(south, BorderLayout.SOUTH);
        return c;
    }

    // ---- console ----
    private JPanel console() {
        JPanel p = Ui.page("Console"), c = card(new BorderLayout(0, 10));
        console.setEditable(false);
        console.setBackground(CARD);
        console.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        JPanel south = clear(new BorderLayout(8, 0));
        command.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Type a command, for example: say hello");
        command.setFont(console.getFont());
        Runnable run = () -> {
            String s = command.getText().trim();
            if (s.isEmpty()) return;
            history.add(s);
            historyAt = history.size();
            command.setText("");
            log("> " + s);
            server.command(s.startsWith("/") ? s.substring(1) : s);
        };
        command.addActionListener(e -> run.run());
        command.addKeyListener(new KeyAdapter() {
            @Override public void keyPressed(KeyEvent e) {
                int d = e.getKeyCode() == KeyEvent.VK_UP ? -1 : e.getKeyCode() == KeyEvent.VK_DOWN ? 1 : 0;
                if (d == 0 || history.isEmpty()) return;
                historyAt = Math.clamp(historyAt + d, 0, history.size());
                command.setText(historyAt == history.size() ? "" : history.get(historyAt));
            }
        });
        south.add(command, BorderLayout.CENTER);
        south.add(row(8, button("Run", run), button("Clear", () -> console.setText(""))), BorderLayout.EAST);
        c.add(scroll(console), BorderLayout.CENTER);
        c.add(south, BorderLayout.SOUTH);
        p.add(c, BorderLayout.CENTER);
        return p;
    }
    void log(String line) {
        SwingUtilities.invokeLater(() -> {
            StyledDocument d = console.getStyledDocument();
            SimpleAttributeSet a = new SimpleAttributeSet();
            StyleConstants.setForeground(a, line.contains("ERROR") || line.contains("Exception") || line.startsWith("\tat ") ? BAD : line.contains("WARN") ? WARN : line.startsWith("[Panel]") || line.startsWith("> ") ? ACCENT : TEXT);
            try {
                d.insertString(d.getLength(), line + "\n", a);
                if (d.getLength() > 400_000) d.remove(0, 50_000);
            } catch (BadLocationException ignored) {}
            console.setCaretPosition(d.getLength());
        });
    }

    // ---- share ----
    private JPanel share() {
        JPanel p = Ui.page("Share"), body = clear(new BorderLayout(0, 14)), c = card(new BorderLayout(0, 12));
        JPanel text = clear(new GridLayout(0, 1, 0, 4));
        text.add(tunnelState);
        text.add(tunnelHost);
        c.add(text, BorderLayout.NORTH);
        c.add(shareHelp, BorderLayout.CENTER);
        c.add(row(8, tunnelButton, copyAddress, saveScripts, copyCommand, via), BorderLayout.SOUTH);
        JPanel fields = clear(new GridLayout(2, 2, 10, 8));
        JTextField host = new JTextField(settings.tunnelHostname);
        JPasswordField token = new JPasswordField(settings.tunnelToken);
        fields.add(label("Public hostname, such as mc.example.com", 13, false, DIM));
        fields.add(host);
        fields.add(label("Tunnel token", 13, false, DIM));
        fields.add(token);
        own.add(label("<html><b>Your own domain (optional)</b><br><font color='#979ba6'>Free links change every time. With a Cloudflare tunnel whose public hostname points to tcp://localhost and this server's port, the address stays the same.</font></html>", 13, false, TEXT), BorderLayout.NORTH);
        own.add(fields, BorderLayout.CENTER);
        own.add(row(0, button("Save", () -> {
            String h = host.getText().trim(), t = new String(token.getPassword()).trim();
            if (!t.isEmpty() && !Tunnel.HOST.matcher(h).matches()) { say("Enter a valid hostname", true); return; }
            settings.tunnelHostname = h;
            settings.tunnelToken = t;
            settings.save();
            say(tunnel.running() ? "Saved, share again to use it" : "Saved", false);
        })), BorderLayout.SOUTH);
        JPanel top = clear(new BorderLayout(0, 14));
        top.add(c, BorderLayout.NORTH);
        top.add(own, BorderLayout.SOUTH);
        via.setSelectedIndex(settings.shareWith.equals("cloudflare") ? 1 : 0);
        via.addActionListener(e -> { settings.shareWith = via.getSelectedIndex() == 1 ? "cloudflare" : "e4mc"; settings.save(); showTunnel(); });
        tunnelLog.setEditable(false);
        tunnelLog.setBackground(CARD);
        tunnelLog.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        JPanel logs = card(new BorderLayout(0, 8));
        logs.add(label("Connection log", 13, false, DIM), BorderLayout.NORTH);
        logs.add(scroll(tunnelLog), BorderLayout.CENTER);
        body.add(top, BorderLayout.NORTH);
        body.add(logs, BorderLayout.CENTER);
        p.add(body, BorderLayout.CENTER);
        return p;
    }
    private void toggleTunnel() {
        if (shared().running()) { shared().stop(); return; }
        if ("false".equals(Props.load().getProperty("online-mode")) && JOptionPane.showConfirmDialog(this, "Account checks are off, so anyone with the link can join under any name, including an operator's.\nOpen it anyway?", "Offline mode", JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.OK_OPTION) return;
        shared().start();
    }
    private Link shared() { return settings.shareWith.equals("cloudflare") ? tunnel : e4mc; }
    private void copyAddress() { String h = shared().host(); if (h != null) { Ui.copy(h); say("Copied. Friends add it as a server in Minecraft", false); } }
    private void showTunnel() {
        Link l = shared();
        boolean cf = l == tunnel, ready = l.host() != null && l.connected();
        tunnelState.setText(!l.running() ? "Closed. Friends can't join over the internet." : ready ? "Open. Friends can join." : "Connecting...");
        tunnelState.setForeground(!l.running() ? DIM : ready ? GOOD : WARN);
        tunnelHost.setText(l.host() == null ? " " : l.host());
        tunnelButton.setText(l.running() ? "Stop sharing" : "Open to friends");
        shareHelp.setText(cf ? "<html>Cloudflare carries the connection and hides your IP address.<br>Friends start the join file you send them, then join <b>localhost:25570</b> in Minecraft.</html>"
                : "<html>Friends add the address as a server in Minecraft. They need nothing else.<br>You get a new address each time you open this. The free e4mc relay carries the connection and hides your IP address.</html>");
        copyAddress.setVisible(!cf);
        copyAddress.setEnabled(ready);
        copyCommand.setVisible(cf);
        copyCommand.setEnabled(ready);
        saveScripts.setVisible(cf);
        saveScripts.setEnabled(ready);
        own.setVisible(cf);
        via.setEnabled(!l.running());
    }
    private void copyJoin() {
        String h = tunnel.host();
        if (h == null) return;
        Ui.copy("cloudflared access tcp --hostname " + h + " --url 127.0.0.1:25570");
        say("Copied. Friends run it, then join localhost:25570", false);
    }
    private void saveScripts() {
        String h = tunnel.host();
        if (h == null) return;
        JFileChooser fc = new JFileChooser(System.getProperty("user.home"));
        fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        fc.setDialogTitle("Where should the join files go?");
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        Path dir = fc.getSelectedFile().toPath().resolve("minigames-join");
        try { Tunnel.writeJoinScripts(dir, h); say("Saved to " + dir, false); } catch (IOException e) { say("Could not save: " + e.getMessage(), true); }
    }

    // ---- settings ----
    private JPanel settingsPage() {
        JPanel p = Ui.page("Settings"), form = card(new GridBagLayout());
        Properties pr = Props.load();
        JTextField motd = new JTextField(pr.getProperty("motd", "\u00a76\u00a7lMinigames \u00a78| \u00a77BedWars, SkyWars, Duels and more"));
        JSpinner ram = spin(settings.ramMb, 1024, 65536, 512), port = spin(num(pr, "server-port", 25565), 1024, 65535, 1), max = spin(num(pr, "max-players", 50), 1, 500, 1), view = spin(num(pr, "view-distance", 8), 3, 32, 1);
        JCheckBox onlineMode = check("Check Minecraft accounts (keep this on when sharing)", !"false".equals(pr.getProperty("online-mode"))), white = check("Only let whitelisted players join", "true".equals(pr.getProperty("white-list"))),
                lan = check("Let devices on your home network join directly", pr.containsKey("server-ip") && !"127.0.0.1".equals(pr.getProperty("server-ip"))), via = check("Let other Minecraft versions join (ViaVersion)", settings.otherVersions),
                auto = check("Restart automatically after a crash", settings.autoRestart), tun = check("Open to friends when the server starts", settings.startTunnelWithServer);
        int[] y = {0};
        BiConsumer<String, JComponent> add = (n, c) -> {
            GridBagConstraints g = new GridBagConstraints();
            g.gridy = y[0]++; g.insets = new Insets(6, 0, 6, 16); g.anchor = GridBagConstraints.WEST;
            if (n == null) g.gridwidth = 2; else { form.add(label(n, 13, false, DIM), g); g.gridx = 1; }
            g.weightx = 1; g.fill = GridBagConstraints.HORIZONTAL;
            form.add(c, g);
        };
        add.accept("Server list text", motd);
        add.accept("Memory (MB)", ram);
        add.accept("Player limit", max);
        add.accept("View distance (chunks)", view);
        add.accept("Port", port);
        for (JCheckBox b : List.of(onlineMode, white, lan, via, auto, tun)) add.accept(null, b);
        add.accept(null, row(0, primary("Save settings", () -> {
            settings.ramMb = (int) ram.getValue();
            settings.otherVersions = via.isSelected();
            settings.autoRestart = auto.isSelected();
            settings.startTunnelWithServer = tun.isSelected();
            settings.save();
            try {
                Files.createDirectories(Settings.SERVER);
                Properties n = Props.load();
                if (n.isEmpty()) for (var d : Map.of("level-type", "minecraft:flat", "generate-structures", "false", "spawn-protection", "0", "allow-flight", "true", "simulation-distance", "5", "allow-nether", "false").entrySet()) n.setProperty(d.getKey(), d.getValue());
                n.setProperty("motd", motd.getText());
                n.setProperty("server-port", String.valueOf(port.getValue()));
                n.setProperty("max-players", String.valueOf(max.getValue()));
                n.setProperty("view-distance", String.valueOf(view.getValue()));
                n.setProperty("online-mode", String.valueOf(onlineMode.isSelected()));
                n.setProperty("white-list", String.valueOf(white.isSelected()));
                n.setProperty("enforce-whitelist", String.valueOf(white.isSelected()));
                n.setProperty("server-ip", lan.isSelected() ? "" : "127.0.0.1");
                Props.save(n);
                vAddress.setText("localhost" + (Props.port() == 25565 ? "" : ":" + Props.port()));
                say(server.status() == Server.Status.STOPPED ? "Saved" : "Saved. Restart the server to apply it", false);
            } catch (IOException e) { say("Could not save: " + e.getMessage(), true); }
        })));
        JPanel hold = new JPanel(new BorderLayout());
        hold.setBackground(BG);
        hold.add(form, BorderLayout.NORTH);
        p.add(scroll(hold), BorderLayout.CENTER);
        return p;
    }
    private static int num(Properties p, String k, int d) { try { return Integer.parseInt(p.getProperty(k, "" + d).trim()); } catch (NumberFormatException e) { return d; } }
    private static JSpinner spin(int v, int min, int max, int step) {
        JSpinner s = new JSpinner(new SpinnerNumberModel(Math.clamp(v, min, max), min, max, step));
        s.setEditor(new JSpinner.NumberEditor(s, "0"));
        return s;
    }
    private static JCheckBox check(String s, boolean v) { JCheckBox c = new JCheckBox(s, v); c.setOpaque(false); return c; }
}
