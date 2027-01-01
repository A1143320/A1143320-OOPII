import java.awt.*;
import java.io.*;
import java.net.*;
import java.util.concurrent.*;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import static java.nio.charset.StandardCharsets.UTF_8;

public class DiceTable {
    // Singleton 只保留全桌共用的設定。
    enum Settings {
        INSTANCE;
        final int port = 2525, initial = 100, sides = 6;
    }
    static final Settings CFG = Settings.INSTANCE;

    record Hand(int a, int b) {
        boolean pair() { return a == b; }
        int total() { return a + b; }
        static Hand roll() {
            var random = ThreadLocalRandom.current();
            return new Hand(random.nextInt(1, CFG.sides+1), random.nextInt(1, CFG.sides+1));
        }
    }

    // Strategy 將一手牌換成分數。兩方分數相同就平手。
    interface Scoring { int points(Hand h); }
    static class Sum implements Scoring {
        public int points(Hand h) { return h.total(); }
    }
    static class Doubles implements Scoring {
        public int points(Hand h) {
            return h.total() + (h.pair() ? 2 * CFG.sides : 0);
        }
    }
    enum Mode {
        SIMPLE("總點數", Sum.class), PAIR("豹子優先", Doubles.class);
        final String title;
        final Scoring rule;
        Mode(String title, Class<? extends Scoring> type) {
            this.title = title;
            // Reflection 只建立列在此處的策略。
            try { rule = type.getDeclaredConstructor().newInstance(); }
            catch (ReflectiveOperationException ex) { throw new IllegalStateException(ex); }
        }
        public String toString() { return title; }
    }

    static class Player {
        int chips = CFG.initial;
        Mode mode = Mode.SIMPLE;
        String settle(Hand user, Hand house, int bet) {
            int sign = Integer.compare(mode.rule.points(user), mode.rule.points(house));
            chips += sign * bet;
            String result = sign > 0 ? "WIN" : sign < 0 ? "LOSE" : "TIE";
            return user.a()+","+user.b()+","+house.a()+","+house.b()+","+result+","+chips;
        }
        String reply(String request) {
            String[] args = request.trim().split("\\s+");
            if (args.length == 2 && "MODE".equalsIgnoreCase(args[0])) {
                for (Mode option : Mode.values()) {
                    if (option.name().equalsIgnoreCase(args[1])) {
                        mode = option;
                        return "OK " + mode.name();
                    }
                }
                return "ERROR 無此規則";
            }
            if (!"ROLL".equalsIgnoreCase(args[0]) || args.length > 2)
                return "ERROR 請輸入 ROLL 或 ROLL 20";
            int bet = 0;
            if (args.length == 2) {
                try { bet = Integer.parseInt(args[1]); }
                catch (NumberFormatException e) { return "ERROR 請輸入整數"; }
                if (bet <= 0 || bet > chips) return "ERROR 下注須大於零且不可超過餘額";
                if (bet > Integer.MAX_VALUE - chips) return "ERROR 超過計分上限";
            }
            return settle(Hand.roll(), Hand.roll(), bet);
        }
    }

    static class Link implements Closeable {
        final Socket socket;
        final BufferedReader input;
        final PrintWriter output;
        Link(Socket socket) throws IOException {
            this.socket = socket;
            input = new BufferedReader(new InputStreamReader(socket.getInputStream(), UTF_8));
            output = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), UTF_8), true);
        }
        String ask(String command) throws IOException {
            output.println(command);
            String response = input.readLine();
            if (response == null) throw new EOFException("連線已結束");
            return response;
        }
        public void close() throws IOException { socket.close(); }
    }
    static void handle(Socket s) {
        Player player = new Player();
        try (s; Link link = new Link(s)) {
            String cmd;
            while ((cmd = link.input.readLine()) != null && !cmd.trim().equalsIgnoreCase("BYE"))
                link.output.println(player.reply(cmd));
        } catch (IOException ex) { System.err.println(ex.getMessage()); }
    }
    static void listen(ServerSocket server) {
        var pool = Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r);
            t.setDaemon(true);
            return t;
        });
        try {
            while (!server.isClosed()) {
                Socket s = server.accept();
                pool.execute(() -> handle(s));
            }
        } catch (IOException ex) {
            if (!server.isClosed()) throw new UncheckedIOException(ex);
        } finally { pool.shutdown(); }
    }
    static Link connect(String host, int port) throws IOException {
        Socket s = new Socket();
        s.connect(new InetSocketAddress(host, port), 5000);
        s.setSoTimeout(5000);
        return new Link(s);
    }

    static void showTable(Link link) {
        JFrame frame = new JFrame("雙骰對戰");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setContentPane(board(link));
        frame.pack();
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }
    static JPanel board(Link link) {
        JPanel root = new JPanel(new BorderLayout(8,12));
        root.setBorder(BorderFactory.createEmptyBorder(16,16,16,16));
        JLabel balance = new JLabel("可用籌碼   " + CFG.initial);
        balance.setFont(balance.getFont().deriveFont(Font.BOLD,22f));
        balance.setForeground(new Color(15,95,112));
        JComboBox<Mode> rules = new JComboBox<>(Mode.values());
        JPanel header = new JPanel(new BorderLayout());
        header.add(balance);
        header.add(rules, BorderLayout.EAST);
        root.add(header, BorderLayout.NORTH);
        var history = new DefaultTableModel(new String[]{"局次","規則","下注","玩家","莊家","結果","餘額"},0) {
            public boolean isCellEditable(int row,int column) { return false; }
        };
        JTable table = new JTable(history);
        table.setRowHeight(29);
        table.setPreferredScrollableViewportSize(new Dimension(630,290));
        root.add(new JScrollPane(table));
        JTextField amount = new JTextField("20",6);
        JButton play = new JButton("下注擲骰"), free = new JButton("免費試擲");
        JLabel status = new JLabel("雙方各擲兩顆骰子，平手不扣籌碼。");
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT));
        actions.add(new JLabel("下注額"));
        actions.add(amount);
        actions.add(play);
        actions.add(free);
        JPanel footer = new JPanel(new BorderLayout());
        footer.add(actions);
        footer.add(status, BorderLayout.SOUTH);
        root.add(footer, BorderLayout.SOUTH);
        java.awt.event.ActionListener submit = event -> {
            boolean practice = event.getSource() == free;
            String stake = practice ? "0" : amount.getText().trim();
            if (!practice && stake.isEmpty()) { status.setText("請填寫下注額"); return; }
            Mode selected = (Mode)rules.getSelectedItem();
            for (Component c : new Component[]{play,free,rules,amount}) c.setEnabled(false);
            new SwingWorker<String,Void>() {
                protected String doInBackground() throws IOException {
                    if (!link.ask("MODE "+selected.name()).equals("OK "+selected.name()))
                        throw new IOException("切換失敗");
                    return link.ask(practice ? "ROLL" : "ROLL "+stake);
                }
                protected void done() {
                    try {
                        String reply = get();
                        for (Component c : new Component[]{play,free,rules,amount}) c.setEnabled(true);
                        if (reply.startsWith("ERROR")) { status.setText(reply.substring(6)); return; }
                        String[] f = reply.split(",");
                        String result = switch(f[4]) {
                            case "WIN" -> "勝"; case "LOSE" -> "敗"; default -> "平手";
                        };
                        history.insertRow(0,new Object[]{history.getRowCount()+1,selected,stake,
                            f[0]+" + "+f[1],f[2]+" + "+f[3],result,f[5]});
                        balance.setText("可用籌碼   "+f[5]);
                        status.setText(f[5].equals("0") ? "籌碼用完，仍可免費試擲。" : "本局結果　"+result);
                    } catch (Exception e) {
                        play.setEnabled(false);
                        free.setEnabled(false);
                        status.setText("連線異常，請重新開啟程式。");
                    }
                }
            }.execute();
        };
        play.addActionListener(submit);
        free.addActionListener(submit);
        return root;
    }

    static void check(boolean passed) {
        if (!passed) throw new AssertionError();
    }
    static void test(int port) throws IOException {
        Player p = new Player();
        Hand low = new Hand(2,2), high = new Hand(5,6);
        check(p.settle(low,high,20).endsWith("LOSE,80"));
        check(p.reply("MODE PAIR").equals("OK PAIR"));
        check(p.settle(low,high,20).endsWith("WIN,100"));
        check(p.settle(low,new Hand(1,1),10).endsWith("WIN,110"));
        check(p.settle(low,low,10).endsWith("TIE,110"));
        check(p.settle(high,low,110).endsWith("LOSE,0"));
        check(p.reply("ROLL 1").startsWith("ERROR") && p.reply("ROLL").endsWith(",0"));
        System.out.println("PASS rules, balances, free roll");
        try (Link a = connect("127.0.0.1",port); Link b = connect("127.0.0.1",port)) {
            for (String cmd : new String[]{"ROLL 0","ROLL -1","ROLL 101","ROLL abc","ROLL 2 3","ROLL 99999999999","MODE X"})
                check(a.ask(cmd).startsWith("ERROR"));
            check(a.ask("MODE PAIR").equals("OK PAIR"));
            String[] f = a.ask("ROLL 20").split(",");
            check(f[5].equals(switch(f[4]) { case "WIN" -> "120"; case "LOSE" -> "80"; default -> "100"; }));
            check(b.ask("ROLL").endsWith(",100"));
            a.output.println("BYE");
            check(a.input.readLine()==null);
            check(b.ask("ROLL").endsWith(",100"));
        }
        System.out.println("PASS commands, sockets, BYE");
    }
    public static void main(String[] args) throws IOException {
        String action = args.length == 0 ? "local" : args[0];
        if (action.equals("server")) {
            try (ServerSocket server = new ServerSocket(CFG.port)) {
                System.out.println("Listening on "+CFG.port);
                listen(server);
            }
            return;
        }
        int port = CFG.port;
        String host = args.length > 1 ? args[1] : "127.0.0.1";
        if (!action.equals("client")) {
            host = "127.0.0.1";
            ServerSocket local = new ServerSocket(0,10,InetAddress.getByName(host));
            Thread listener = new Thread(() -> listen(local));
            listener.setDaemon(true);
            listener.start();
            port = local.getLocalPort();
            if (action.equals("test")) {
                try (local) { test(port); }
                return;
            }
        }
        Link link = connect(host,port);
        SwingUtilities.invokeLater(() -> showTable(link));
    }
}
