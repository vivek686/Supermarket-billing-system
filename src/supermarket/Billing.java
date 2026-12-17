package supermarket;
 
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
 
/** Billing rules are independent of Swing, so they can be tested separately. */
public final class Billing {
    public record Product(String code, String name, BigDecimal price) {
        @Override public String toString() { return code + "  " + name + "  INR " + money(price); }
    }
    public record Line(Product product, int quantity) {
        public BigDecimal total() { return product.price().multiply(BigDecimal.valueOf(quantity)); }
    }
    public record Totals(BigDecimal subtotal, BigDecimal discount, BigDecimal payable) {}
 
    public static final List<Product> PRODUCTS = List.of(
        product("P001", "Rice 1 kg", "65.00"), product("P002", "Wheat Flour 1 kg", "48.00"),
        product("P003", "Milk 1 litre", "60.00"), product("P004", "Bread 400 g", "45.00"),
        product("P005", "Sugar 1 kg", "46.00"), product("P006", "Tea 250 g", "140.00"),
        product("P007", "Coffee 100 g", "180.00"), product("P008", "Cooking Oil 1 litre", "155.00"),
        product("P009", "Biscuits 200 g", "30.00"), product("P010", "Soap 100 g", "38.00"),
        product("P011", "Shampoo 180 ml", "165.00"), product("P012", "Toothpaste 150 g", "95.00")
    );
    private final Map<String, Line> cart = new LinkedHashMap<>();
 
    private static Product product(String code, String name, String price) {
        return new Product(code, name, new BigDecimal(price));
    }
    public static String money(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
    private static void validQuantity(int quantity) {
        if (quantity < 1 || quantity > 999) throw new IllegalArgumentException("Quantity must be from 1 to 999.");
    }
    public void add(Product product, int quantity) {
        if (!PRODUCTS.contains(product)) throw new IllegalArgumentException("Select a catalogue product.");
        validQuantity(quantity);
        Line old = cart.get(product.code());
        int combined = quantity + (old == null ? 0 : old.quantity());
        validQuantity(combined);
        cart.put(product.code(), new Line(product, combined));
    }
    public void update(String code, int quantity) {
        validQuantity(quantity);
        Line old = cart.get(code);
        if (old == null) throw new IllegalArgumentException("Select an item in the cart.");
        cart.put(code, new Line(old.product(), quantity));
    }
    public void remove(String code) { cart.remove(code); }
    public void clear() { cart.clear(); }
    public List<Line> lines() { return new ArrayList<>(cart.values()); }
    public Totals totals(BigDecimal discountPercent) {
        if (discountPercent == null || discountPercent.compareTo(BigDecimal.ZERO) < 0
                || discountPercent.compareTo(new BigDecimal("100")) > 0)
            throw new IllegalArgumentException("Discount must be between 0 and 100 percent.");
        BigDecimal subtotal = cart.values().stream().map(Line::total).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal discount = subtotal.multiply(discountPercent).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
        return new Totals(subtotal.setScale(2), discount, subtotal.subtract(discount).setScale(2));
    }
    public String receipt(String invoice, LocalDateTime date, String customer, BigDecimal discountPercent, BigDecimal cash) {
        if (cart.isEmpty()) throw new IllegalArgumentException("Add at least one product before checkout.");
        Totals totals = totals(discountPercent);
        if (cash == null || cash.signum() < 0 || cash.scale() > 2)
            throw new IllegalArgumentException("Enter a non-negative cash amount with at most two decimal places.");
        if (cash.compareTo(totals.payable()) < 0) throw new IllegalArgumentException("Cash received is less than the amount payable.");
        StringBuilder out = new StringBuilder("SUPERMARKET BILLING SYSTEM\n");
        out.append("Invoice: ").append(invoice).append('\n');
        out.append("Date: ").append(date.format(DateTimeFormatter.ofPattern("dd MMM uuuu HH:mm:ss"))).append('\n');
        out.append("Customer: ").append(customer == null || customer.isBlank() ? "Walk-in customer" : customer.strip()).append('\n');
        out.append("----------------------------------------------------\n");
        out.append(String.format("%-23s %4s %10s %10s%n", "Product", "Qty", "Unit INR", "Total INR"));
        for (Line line : cart.values()) out.append(String.format("%-23s %4d %10s %10s%n",
            line.product().name(), line.quantity(), money(line.product().price()), money(line.total())));
        out.append("----------------------------------------------------\n");
        out.append("Subtotal INR:       ").append(money(totals.subtotal())).append('\n');
        out.append("Discount (").append(discountPercent.stripTrailingZeros().toPlainString()).append("%) INR: ").append(money(totals.discount())).append('\n');
        out.append("PAYABLE INR:        ").append(money(totals.payable())).append('\n');
        out.append("Cash received INR:  ").append(money(cash)).append('\n');
        out.append("Change INR:         ").append(money(cash.subtract(totals.payable()))).append('\n');
        out.append("\nPrices are inclusive. No separate tax is calculated.\nThank you for shopping with us!\n");
        return out.toString();
    }
}
