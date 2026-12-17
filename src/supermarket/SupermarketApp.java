package supermarket;
 
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.UUID;
 
/** Offline classroom application. Requires Java 17 or newer; no external libraries. */
public final class SupermarketApp extends JPanel {
    private final Billing billing = new Billing();
    private final JTextField search = new JTextField(16);
    private final JComboBox<Billing.Product> products = new JComboBox<>();
    private final JSpinner quantity = new JSpinner(new SpinnerNumberModel(1, 1, 999, 1));
    private final JTextField customer = new JTextField(18);
    private final JTextField discount = new JTextField("0", 6);
    private final JTextField cash = new JTextField(10);
    private final DefaultTableModel rows = new DefaultTableModel(new Object[]{"Code", "Product", "Quantity", "Unit INR", "Total INR"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable table = new JTable(rows);
    private final JTextArea receipt = new JTextArea();
    private final JLabel subtotal = new JLabel(), savings = new JLabel(), payable = new JLabel();
    private final JLabel status = new JLabel("Ready. Search for a product and add it to the cart.");
    private final JButton checkout = new JButton("Complete sale"), save = new JButton("Save receipt"), print = new JButton("Print receipt");
    private String completedReceipt;
    private String invoiceId;
    private boolean completed;
 
    public SupermarketApp() {
        super(new BorderLayout(16, 16));
        setBorder(new EmptyBorder(20, 20, 16, 20));
        setBackground(new Color(243, 246, 250));
        JLabel title = new JLabel("SUPERMARKET  /  Billing desk");
        title.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 23));
        title.setForeground(new Color(26, 59, 88));
        JPanel header = new JPanel(new BorderLayout()); header.setOpaque(false);
        header.add(title, BorderLayout.NORTH);
        header.add(new JLabel("G10  |  Java Swing project  |  All amounts in INR"), BorderLayout.SOUTH);
        add(header, BorderLayout.NORTH);
 
        JPanel left = new JPanel(new BorderLayout(10, 12)); left.setOpaque(false);
        JPanel entry = new JPanel(new GridLayout(0, 1, 0, 6));
        entry.setBorder(BorderFactory.createTitledBorder("Choose products"));
        entry.add(field("Search by name or code", search));
        entry.add(field("Product", products));
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT));
        actions.add(new JLabel("Quantity")); actions.add(quantity);
        actions.add(button("Add to cart", this::addItem));
        actions.add(button("Update selected", this::updateItem));
        actions.add(button("Remove selected", this::removeItem)); entry.add(actions);
        left.add(entry, BorderLayout.NORTH);
        table.setRowHeight(30); table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getTableHeader().setReorderingAllowed(false);
        table.getColumnModel().getColumn(1).setPreferredWidth(190);
        JScrollPane cartScroll = new JScrollPane(table);
        cartScroll.setColumnHeaderView(table.getTableHeader());
        left.add(cartScroll, BorderLayout.CENTER);
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && table.getSelectedRow() >= 0)
                quantity.setValue(billing.lines().get(table.getSelectedRow()).quantity());
        });
 
        JPanel payment = new JPanel(new GridLayout(0, 2, 12, 8));
        payment.setBorder(BorderFactory.createTitledBorder("Payment"));
        payment.add(field("Customer (optional)", customer));
        payment.add(field("Discount % (0 to 100)", discount));
        payment.add(subtotal); payment.add(savings);
        payable.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 19));
        payment.add(payable); payment.add(field("Cash received INR", cash));
        checkout.addActionListener(e -> perform(this::completeSale));
        payment.add(checkout); payment.add(button("New bill", this::newBill));
        payment.add(new JLabel("Inclusive prices; no separate tax."));
        left.add(payment, BorderLayout.SOUTH);
 
        receipt.setEditable(false); receipt.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        receipt.setMargin(new Insets(12, 12, 12, 12));
        receipt.setText("Receipt appears here after checkout.\n\n1. Add products\n2. Enter discount and cash\n3. Complete sale\n4. Save or print the receipt");
        JPanel right = new JPanel(new BorderLayout(6, 6));
        right.setBorder(BorderFactory.createTitledBorder("Receipt preview"));
        right.add(new JScrollPane(receipt), BorderLayout.CENTER);
        JPanel receiptActions = new JPanel();
        save.addActionListener(e -> perform(this::saveReceipt));
        print.addActionListener(e -> perform(() -> { if (completedReceipt != null) receipt.print(); }));
        receiptActions.add(save); receiptActions.add(print); right.add(receiptActions, BorderLayout.SOUTH);
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, right);
        split.setResizeWeight(0.60); split.setDividerLocation(650); split.setBorder(null);
        add(split, BorderLayout.CENTER); add(status, BorderLayout.SOUTH);
        watch(search, this::filterProducts); watch(discount, this::refreshTotals);
        filterProducts(); refreshCart(); setCompleted(false);
    }
    private JPanel field(String label, JComponent component) {
        JPanel panel = new JPanel(new BorderLayout(8, 3));
        panel.add(new JLabel(label), BorderLayout.NORTH); panel.add(component, BorderLayout.CENTER); return panel;
    }
    private JButton button(String label, CheckedAction action) {
        JButton button = new JButton(label); button.addActionListener(e -> perform(action)); return button;
    }
    @FunctionalInterface private interface CheckedAction { void run() throws Exception; }
    private void perform(CheckedAction action) {
        try { action.run(); }
        catch (Exception ex) {
            status.setText("Action needs attention: " + ex.getMessage());
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Please check your input", JOptionPane.WARNING_MESSAGE);
        }
    }
    private void watch(JTextField field, Runnable action) {
        field.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { action.run(); }
            public void removeUpdate(DocumentEvent e) { action.run(); }
            public void changedUpdate(DocumentEvent e) { action.run(); }
        });
    }
    private void filterProducts() {
        String term = search.getText().strip().toLowerCase(Locale.ROOT);
        products.removeAllItems();
        Billing.PRODUCTS.stream().filter(p -> (p.code() + " " + p.name()).toLowerCase(Locale.ROOT).contains(term)).forEach(products::addItem);
    }
    private void editableSale() {
        if (completed) throw new IllegalStateException("This sale is complete. Click New bill to start another sale.");
    }
    private int enteredQuantity() throws java.text.ParseException { quantity.commitEdit(); return (Integer) quantity.getValue(); }
    private String selectedCode() {
        int row = table.getSelectedRow();
        if (row < 0) throw new IllegalArgumentException("Select a row in the cart first.");
        return billing.lines().get(row).product().code();
    }
    private void addItem() throws Exception {
        editableSale(); Billing.Product p = (Billing.Product) products.getSelectedItem();
        if (p == null) throw new IllegalArgumentException("No product matches your search.");
        billing.add(p, enteredQuantity()); refreshCart(); status.setText("Added " + p.name() + ".");
    }
    private void updateItem() throws Exception { editableSale(); billing.update(selectedCode(), enteredQuantity()); refreshCart(); }
    private void removeItem() { editableSale(); billing.remove(selectedCode()); refreshCart(); }
    private BigDecimal decimal(JTextField field, String name) {
        String value = field.getText().strip();
        if (!value.matches("\\d+(\\.\\d{1,2})?")) throw new IllegalArgumentException(name + " must be a number with at most two decimal places.");
        return new BigDecimal(value);
    }
    private void refreshCart() {
        rows.setRowCount(0);
        for (Billing.Line line : billing.lines()) rows.addRow(new Object[]{line.product().code(), line.product().name(), line.quantity(), Billing.money(line.product().price()), Billing.money(line.total())});
        refreshTotals();
    }
    private void refreshTotals() {
        try {
            Billing.Totals t = billing.totals(decimal(discount, "Discount"));
            subtotal.setText("Subtotal INR " + Billing.money(t.subtotal()));
            savings.setText("Discount INR " + Billing.money(t.discount()));
            payable.setText("Payable INR " + Billing.money(t.payable()));
            checkout.setEnabled(!completed && !billing.lines().isEmpty());
        } catch (IllegalArgumentException ex) {
            subtotal.setText("Check discount input"); savings.setText("Discount must be 0 to 100"); payable.setText("Payable unavailable"); checkout.setEnabled(false);
        }
    }
    private void setCompleted(boolean value) {
        completed = value; customer.setEditable(!value); discount.setEditable(!value); cash.setEditable(!value);
        save.setEnabled(value); print.setEnabled(value); refreshTotals();
    }
    private void completeSale() {
        editableSale();
        String name = customer.getText().strip();
        if (name.length() > 60 || name.chars().anyMatch(Character::isISOControl)) throw new IllegalArgumentException("Customer name must be at most 60 characters without control characters.");
        LocalDateTime now = LocalDateTime.now();
        String id = "INV-" + now.format(DateTimeFormatter.ofPattern("uuuuMMdd-HHmmss")) + "-" + UUID.randomUUID().toString().substring(0, 8);
        String text = billing.receipt(id, now, name, decimal(discount, "Discount"), decimal(cash, "Cash received"));
        invoiceId = id; completedReceipt = text; receipt.setText(text); receipt.setCaretPosition(0); setCompleted(true);
        status.setText("Sale complete. Save your receipt before starting a new bill.");
    }
    private void saveReceipt() throws IOException {
        if (completedReceipt == null) return;
        JFileChooser chooser = new JFileChooser(); chooser.setDialogTitle("Save receipt as UTF-8 text");
        chooser.setSelectedFile(new java.io.File(invoiceId + ".txt"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        Path file = chooser.getSelectedFile().toPath();
        if (Files.exists(file) && JOptionPane.showConfirmDialog(this, "Replace the existing file?", "Confirm replacement", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        Files.writeString(file, completedReceipt, StandardCharsets.UTF_8);
        status.setText("Receipt saved: " + file.toAbsolutePath());
    }
    private void newBill() {
        if (!billing.lines().isEmpty() && JOptionPane.showConfirmDialog(this, "Start a new bill? Save any receipt you need first.", "New bill", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        billing.clear(); completedReceipt = null; invoiceId = null;
        customer.setText(""); discount.setText("0"); cash.setText(""); quantity.setValue(1);
        receipt.setText("Ready for a new sale."); setCompleted(false); refreshCart(); status.setText("New bill started.");
    }
    // Used only by the reproducible screenshot smoke check; performs the same UI actions.
    void loadDemo() {
        try {
            customer.setText("Demo Customer");
            products.setSelectedIndex(0); quantity.setValue(2); addItem();
            products.setSelectedIndex(2); quantity.setValue(1); addItem();
            discount.setText("10"); cash.setText("200"); completeSale();
        } catch (Exception e) { throw new IllegalStateException(e); }
    }
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } catch (Exception ignored) { }
            JFrame frame = new JFrame("G10 | Supermarket Billing System");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE); frame.setContentPane(new SupermarketApp());
            frame.setSize(1200, 800); frame.setMinimumSize(new Dimension(1080, 720)); frame.setLocationRelativeTo(null); frame.setVisible(true);
        });
    }
}
