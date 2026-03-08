import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import java.awt.*;
import java.io.Serializable;
import java.net.InetAddress;
import java.net.URL;
import java.net.URLConnection;
import java.rmi.Remote;
import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.rmi.server.UnicastRemoteObject;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;

// --- 1. RMI INTERFACE ---
interface GameService extends Remote {
    List<JodRoyaleSwing.GameCharacter> getCharacters() throws RemoteException;
    void addCharacter(String name, int health, int attack) throws RemoteException;
}

// --- 2. RMI SERVER CLASS ---
class GameServer implements GameService {
    private final List<JodRoyaleSwing.GameCharacter> characterList = new ArrayList<>();

    public GameServer() {
        characterList.add(new JodRoyaleSwing.GameCharacter("Auron", 160, 20));
        characterList.add(new JodRoyaleSwing.GameCharacter("Lyra", 140, 28));
        characterList.add(new JodRoyaleSwing.GameCharacter("Zorin", 120, 40));
        characterList.add(new JodRoyaleSwing.GameCharacter("Nova", 150, 30));
        characterList.add(new JodRoyaleSwing.GameCharacter("Riven", 110, 45));
    }

    @Override
    public List<JodRoyaleSwing.GameCharacter> getCharacters() {
        return characterList;
    }

    @Override
    public void addCharacter(String name, int health, int attack) {
        characterList.add(new JodRoyaleSwing.GameCharacter(name, health, attack));
    }

    public static void main(String[] args) {
        try {
            GameServer server = new GameServer();
            GameService stub = (GameService) UnicastRemoteObject.exportObject(server, 0);
            Registry registry = LocateRegistry.createRegistry(1099);
            registry.rebind("JodGameService", stub);
            System.out.println("JodRoyale RMI Server is running...");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}

// --- 3. MAIN SWING CLIENT ---
public class JodRoyaleSwing extends JFrame {

    private GameService gameService;
    private GameCharacter player;
    private Enemy enemy;

    private final DefaultListModel<String> charListModel = new DefaultListModel<>();
    private final DefaultListModel<String> lootListModel = new DefaultListModel<>();

    private JLabel playerLabel, enemyLabel;
    private JProgressBar playerBar, enemyBar;
    private JTextArea logArea;
    private JLabel statusLabel;
    private JButton attackBtn, critBtn, healBtn;
    private JPanel cards;
    private CardLayout cardLayout;

    private final Color COLOR_BG_START = new Color(18, 0, 24);
    private final Color COLOR_BG_END = new Color(59, 10, 69);
    private final Color COLOR_ACCENT_1 = new Color(199, 125, 255);
    private final Color COLOR_ACCENT_2 = new Color(230, 57, 155);
    private final Color COLOR_TEXT = new Color(248, 239, 255);
    private final Color COLOR_SOLID_DARK = new Color(30, 10, 40);

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new JodRoyaleSwing().setVisible(true));
    }

    public JodRoyaleSwing() {
        initRMI();
        
        setTitle("JodRoyale: RMI Integrated");
        setSize(1000, 650);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        // Uses the new parameterized constructor, but standard Bean rules are met inside
        enemy = new Enemy("Goblin King", 200, 22);

        setContentPane(new GradientPanel());
        setLayout(new BorderLayout(10, 10));

        JLabel titleLabel = new JLabel("JODROYALE", SwingConstants.CENTER);
        titleLabel.setFont(new Font("Serif", Font.BOLD, 34));
        titleLabel.setForeground(COLOR_TEXT);
        titleLabel.setBorder(new EmptyBorder(15, 0, 15, 0));
        add(titleLabel, BorderLayout.NORTH);

        JPanel leftPanel = createTransparentPanel();
        leftPanel.setPreferredSize(new Dimension(260, 0));
        leftPanel.setBorder(new EmptyBorder(10, 10, 10, 10));

        JList<String> charList = new JList<>(charListModel);
        styleList(charList);
        JScrollPane charScroll = createStyledScrollPane(charList);
        
        refreshCharacterList();

        JPanel leftControls = createTransparentPanel();
        leftControls.setLayout(new GridLayout(6, 1, 0, 8));

        leftControls.add(new ModernButton("Select Character", COLOR_ACCENT_1, e -> selectCharacter(charList.getSelectedIndex())));
        leftControls.add(new ModernButton("Show Strong Allies", COLOR_ACCENT_2, e -> showStrongCharacters()));
        leftControls.add(new ModernButton("Sort by Attack", COLOR_ACCENT_1, e -> sortCharacters()));
        leftControls.add(new ModernButton("Team Stats", COLOR_ACCENT_2, e -> showTeamStats()));
        leftControls.add(new ModernButton("Add Random Ally", COLOR_ACCENT_1, e -> addRandomAlly()));
        leftControls.add(new ModernButton("Check Network Status", COLOR_ACCENT_2, e -> performNetworkCheck()));

        JPanel leftContainer = createTransparentPanel();
        leftContainer.setLayout(new BorderLayout(0, 10));
        leftContainer.add(charScroll, BorderLayout.CENTER);
        leftContainer.add(leftControls, BorderLayout.SOUTH);
        leftPanel.add(leftContainer);

        add(leftPanel, BorderLayout.WEST);

        JPanel rightPanel = createTransparentPanel();
        rightPanel.setPreferredSize(new Dimension(220, 0));
        rightPanel.setBorder(new EmptyBorder(10, 10, 10, 10));
        rightPanel.setLayout(new BorderLayout(0, 10));

        JLabel lootTitle = new JLabel("Loot Stash", SwingConstants.CENTER);
        lootTitle.setFont(new Font("SansSerif", Font.BOLD, 18));
        lootTitle.setForeground(COLOR_TEXT);

        JList<String> lootList = new JList<>(lootListModel);
        styleList(lootList);
        JScrollPane lootScroll = createStyledScrollPane(lootList);

        JButton sellBtn = new ModernButton("Sell Loot", COLOR_ACCENT_1, e -> {
            if (lootListModel.isEmpty()) return;
            JOptionPane.showMessageDialog(this, "Items sold for gold!");
            lootListModel.clear();
        });

        rightPanel.add(lootTitle, BorderLayout.NORTH);
        rightPanel.add(lootScroll, BorderLayout.CENTER);
        rightPanel.add(sellBtn, BorderLayout.SOUTH);

        add(rightPanel, BorderLayout.EAST);

        cardLayout = new CardLayout();
        cards = new JPanel(cardLayout);
        cards.setOpaque(false);

        JPanel selectionView = createTransparentPanel();
        selectionView.setLayout(new GridBagLayout());
        JLabel selText = new JLabel("<html><center><h1>Choose your Champion</h1><p>Select an ally to battle.</p></center></html>");
        selText.setForeground(COLOR_TEXT);
        selectionView.add(selText);

        JPanel battleView = createBattleView();

        cards.add(selectionView, "SELECT");
        cards.add(battleView, "BATTLE");

        add(cards, BorderLayout.CENTER);
    }

    private void initRMI() {
        try {
            Registry registry = LocateRegistry.getRegistry("localhost", 1099);
            gameService = (GameService) registry.lookup("JodGameService");
        } catch (Exception e) {
            System.err.println("Client could not connect to RMI server.");
        }
    }

    private JPanel createBattleView() {
        JPanel panel = createTransparentPanel();
        panel.setLayout(new BorderLayout(20, 20));
        panel.setBorder(new EmptyBorder(20, 20, 20, 20));

        JPanel statsPanel = createTransparentPanel();
        statsPanel.setLayout(new GridLayout(2, 2, 20, 10));

        playerLabel = new JLabel("Player: -");
        styleLabel(playerLabel, 16);
        enemyLabel = new JLabel("Enemy: -");
        styleLabel(enemyLabel, 16);

        playerBar = new JProgressBar(0, 100);
        styleProgressBar(playerBar, COLOR_ACCENT_1);
        
        enemyBar = new JProgressBar(0, 100);
        styleProgressBar(enemyBar, COLOR_ACCENT_2);

        statsPanel.add(playerLabel);
        statsPanel.add(enemyLabel);
        statsPanel.add(playerBar);
        statsPanel.add(enemyBar);

        panel.add(statsPanel, BorderLayout.NORTH);

        logArea = new JTextArea();
        logArea.setEditable(false);
        logArea.setBackground(COLOR_SOLID_DARK);
        logArea.setForeground(Color.WHITE);
        logArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
        JScrollPane logScroll = createStyledScrollPane(logArea);
        
        panel.add(logScroll, BorderLayout.CENTER);

        JPanel actionPanel = createTransparentPanel();
        actionPanel.setLayout(new FlowLayout(FlowLayout.CENTER, 15, 10));

        attackBtn = new ModernButton("Attack", COLOR_ACCENT_2, e -> playerAttack(false));
        critBtn = new ModernButton("Critical", COLOR_ACCENT_1, e -> playerAttack(true));
        healBtn = new ModernButton("Heal", COLOR_ACCENT_2, e -> playerHeal());
        JButton backBtn = new ModernButton("Retreat", Color.GRAY, e -> cardLayout.show(cards, "SELECT"));

        actionPanel.add(attackBtn);
        actionPanel.add(critBtn);
        actionPanel.add(healBtn);
        actionPanel.add(backBtn);

        statusLabel = new JLabel("Status: Ready", SwingConstants.CENTER);
        statusLabel.setForeground(Color.LIGHT_GRAY);
        
        JPanel bottomBox = createTransparentPanel();
        bottomBox.setLayout(new BorderLayout());
        bottomBox.add(actionPanel, BorderLayout.CENTER);
        bottomBox.add(statusLabel, BorderLayout.SOUTH);

        panel.add(bottomBox, BorderLayout.SOUTH);

        return panel;
    }

    private void performNetworkCheck() {
        new Thread(() -> {
            String status;
            try {
                InetAddress local = InetAddress.getLocalHost();
                URL url = new URL("http://www.google.com");
                URLConnection conn = url.openConnection();
                conn.setConnectTimeout(2000);
                conn.connect();
                status = "Local IP: " + local.getHostAddress() + "\nInternet: Online";
            } catch (Exception e) {
                status = "Internet: Offline";
            }
            final String msg = status;
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this, msg));
        }).start();
    }

    private void selectCharacter(int index) {
        if (index < 0 || gameService == null) {
            JOptionPane.showMessageDialog(this, "Connect to Server and select character.");
            return;
        }
        try {
            player = gameService.getCharacters().get(index);
            playerLabel.setText("Player: " + player.getName());
            
            // Changed direct access to getter
            enemyLabel.setText("Enemy: " + enemy.getName()); 
            
            logArea.setText("");
            updateBars();
            cardLayout.show(cards, "BATTLE");
            enableActions();
        } catch (Exception e) { e.printStackTrace(); }
    }

    private void playerAttack(boolean isCrit) {
        if (player == null) return;
        int dmg = isCrit ? (player.getAttack() + 10) * 2 : player.getAttack() + new Random().nextInt(10);
        
        // Changed to use setters/getters
        enemy.setHealth(Math.max(0, enemy.getHealth() - dmg));
        log(player.getName() + " hits for " + dmg);
        updateBars();
        
        if (enemy.getHealth() <= 0) {
            log("Victory!");
            collectLoot();
            return;
        }
        enemyTurn();
    }

    private void playerHeal() {
        if (player == null) return;
        player.heal(30);
        updateBars();
        log(player.getName() + " heals 30 HP.");
        enemyTurn();
    }

    private void enemyTurn() {
        // Changed to use getters
        int dmg = enemy.getAttack() + new Random().nextInt(5);
        player.damage(dmg);
        log(enemy.getName() + " attacks for " + dmg);
        updateBars();
        if (player.getHealth() <= 0) {
            log("Game Over!");
            disableActions();
        }
    }

    private void collectLoot() {
        lootListModel.addElement("Epic Crystal");
        // Changed to use setter
        enemy.setHealth(200);
        updateBars();
    }

    private void updateBars() {
        if (player != null) {
            playerBar.setValue((int)((double)player.getHealth() / player.getMaxHealth() * 100));
            playerBar.setString(player.getHealth() + "/" + player.getMaxHealth());
        }
        // Changed to use getter
        enemyBar.setValue((int)((double)enemy.getHealth() / 200.0 * 100));
        enemyBar.setString(enemy.getHealth() + "/200");
    }

    private void log(String s) {
        logArea.append(s + "\n");
        logArea.setCaretPosition(logArea.getDocument().getLength());
    }

    private void disableActions() {
        attackBtn.setEnabled(false); critBtn.setEnabled(false); healBtn.setEnabled(false);
    }
    private void enableActions() {
        attackBtn.setEnabled(true); critBtn.setEnabled(true); healBtn.setEnabled(true);
    }

    private void refreshCharacterList() {
        if (gameService == null) return;
        try {
            charListModel.clear();
            gameService.getCharacters().forEach(g -> charListModel.addElement(g.getName() + " [ATK: " + g.getAttack() + "]"));
        } catch (Exception e) { e.printStackTrace(); }
    }

    private void addRandomAlly() {
        if (gameService == null) return;
        try {
            gameService.addCharacter("Hero" + new Random().nextInt(100), 150, 25);
            refreshCharacterList();
        } catch (Exception e) { e.printStackTrace(); }
    }

    private void showStrongCharacters() {
        if (gameService == null) return;
        try {
            String s = gameService.getCharacters().stream().filter(g -> g.getAttack() >= 30).map(GameCharacter::getName).collect(Collectors.joining(", "));
            JOptionPane.showMessageDialog(this, "Strong: " + s);
        } catch (Exception e) { e.printStackTrace(); }
    }

    private void sortCharacters() {
        if (gameService == null) return;
        try {
            List<GameCharacter> list = new ArrayList<>(gameService.getCharacters());
            list.sort(Comparator.comparingInt(GameCharacter::getAttack));
            charListModel.clear();
            list.forEach(g -> charListModel.addElement(g.getName() + " [ATK: " + g.getAttack() + "]"));
        } catch (Exception e) { e.printStackTrace(); }
    }

    private void showTeamStats() {
        if (gameService == null) return;
        try {
            int hp = gameService.getCharacters().stream().mapToInt(GameCharacter::getHealth).sum();
            JOptionPane.showMessageDialog(this, "Total HP: " + hp);
        } catch (Exception e) { e.printStackTrace(); }
    }

    private void styleList(JList<String> list) {
        list.setBackground(COLOR_SOLID_DARK);
        list.setForeground(COLOR_TEXT);
        list.setSelectionBackground(COLOR_ACCENT_1);
        list.setFont(new Font("SansSerif", Font.PLAIN, 14));
    }

    private void styleLabel(JLabel lbl, int size) {
        lbl.setForeground(COLOR_TEXT);
        lbl.setFont(new Font("SansSerif", Font.BOLD, size));
    }
    
    private void styleProgressBar(JProgressBar bar, Color c) {
        bar.setStringPainted(true);
        bar.setForeground(c);
        bar.setBackground(COLOR_SOLID_DARK);
    }

    private JPanel createTransparentPanel() {
        JPanel p = new JPanel();
        p.setOpaque(false);
        return p;
    }
    
    private JScrollPane createStyledScrollPane(Component view) {
        JScrollPane sp = new JScrollPane(view);
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        sp.setBorder(new LineBorder(COLOR_ACCENT_1, 1));
        return sp;
    }

    class GradientPanel extends JPanel {
        protected void paintComponent(Graphics g) {
            Graphics2D g2d = (Graphics2D) g;
            GradientPaint gp = new GradientPaint(0, 0, COLOR_BG_START, 0, getHeight(), COLOR_BG_END);
            g2d.setPaint(gp);
            g2d.fillRect(0, 0, getWidth(), getHeight());
        }
    }

    class ModernButton extends JButton {
        public ModernButton(String text, Color bg, java.awt.event.ActionListener action) {
            super(text);
            setBackground(bg);
            setForeground(Color.BLACK);
            setFocusPainted(false);
            addActionListener(action);
        }
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setColor(getBackground());
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
            g2.dispose();
            super.paintComponent(g);
        }
        protected void paintBorder(Graphics g) {}
        public void setContentAreaFilled(boolean b) {}
    }

    // --- REFACTORED JAVA BEANS BELOW ---

    public static class GameCharacter implements Serializable {
        private static final long serialVersionUID = 1L;
        
        // 1. Fields are private and no longer final
        private String name;
        private int maxHealth;
        private int health;
        private int attack;

        // 2. Required Public No-Argument Constructor
        public GameCharacter() {}

        // Convenience Parameterized Constructor (Beans can have these as long as the no-arg is present)
        public GameCharacter(String name, int maxHealth, int attack) { 
            this.name = name; 
            this.maxHealth = maxHealth; 
            this.health = maxHealth; 
            this.attack = attack; 
        }

        // 3. Public Getters and Setters
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }

        public int getHealth() { return health; }
        public void setHealth(int health) { this.health = health; }

        public int getMaxHealth() { return maxHealth; }
        public void setMaxHealth(int maxHealth) { this.maxHealth = maxHealth; }

        public int getAttack() { return attack; }
        public void setAttack(int attack) { this.attack = attack; }

        // Utility Methods
        public void damage(int value) { this.health = Math.max(0, this.health - value); }
        public void heal(int value) { this.health = Math.min(maxHealth, this.health + value); }
    }

    public static class Enemy implements Serializable { // 1. Implements Serializable
        private static final long serialVersionUID = 2L;

        // 2. Private fields
        private String name;
        private int health;
        private int attack;

        // 3. Required Public No-Argument Constructor
        public Enemy() {}

        // Convenience Constructor
        public Enemy(String name, int health, int attack) { 
            this.name = name; 
            this.health = health; 
            this.attack = attack; 
        }

        // 4. Public Getters and Setters
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }

        public int getHealth() { return health; }
        public void setHealth(int health) { this.health = health; }

        public int getAttack() { return attack; }
        public void setAttack(int attack) { this.attack = attack; }
    }
}