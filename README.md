# Supermarket Billing System

A Java Swing desktop application for preparing supermarket bills. A cashier searches a product catalogue, builds a cart, applies a discount, records the cash received, and generates an itemized receipt that can be saved or printed.

All currency maths uses `BigDecimal`, so totals are exact.

## Screenshots

| Before a sale | Completed sale |
|---|---|
| ![Billing desk](screenshots/1-billing-desk.png) | ![Completed sale](screenshots/2-completed-sale.png) |

## Features

- Search the catalogue by product name or code (12 sample products)
- Add items to a cart; repeated additions of the same product are merged
- Update quantities or remove items
- Percentage discount (0-100, up to two decimal places)
- Cash received and change calculation
- Input validation for quantity, discount, customer name and cash
- Itemized receipt with invoice number, date, customer and totals
- Save the receipt as a UTF-8 text file, or send it to the system print dialog
- No external libraries and no database

## Requirements

- JDK 17 or newer
- Windows, macOS or Linux with a graphical desktop

## Run

Download `SupermarketBilling.jar` from the [Releases](../../releases) page, then:

```
java -jar SupermarketBilling.jar
```

Or double-click `run.bat` (Windows), or run `sh run.command` (macOS/Linux).

### Build from source

```
javac --release 17 -d build src/supermarket/*.java
java -cp build supermarket.SupermarketApp
```

## How the maths works

| Item | Formula |
|---|---|
| Line total | unit price x quantity |
| Subtotal | sum of line totals |
| Discount | subtotal x discount % / 100, rounded to 2 decimals (`HALF_UP`) |
| Payable | subtotal - discount |
| Change | cash received - payable |

**Example:** Rice 1 kg (INR 65.00) x 2 + Milk 1 litre (INR 60.00) x 1 = INR 190.00. A 10% discount is INR 19.00, so the payable amount is INR 171.00. With INR 200.00 cash, the change is INR 29.00.

## Project structure

```
src/supermarket/
  Billing.java          Billing rules (products, cart, totals, receipt). No Swing code.
  SupermarketApp.java   Swing user interface
```

Keeping the billing logic separate from the UI makes it easy to test on its own.

## Customizing

To change the product list or prices, edit `Billing.PRODUCTS` in `Billing.java`.

## Limitations

- The catalogue is fixed in the source code (sample data)
- Cart data is kept in memory only
- No stock tracking, database, user accounts, returns or sales history
- Prices are treated as tax-inclusive; no separate tax is calculated

## Future improvements

- Store products and completed sales in a database
- Stock tracking and product editing
- Barcode-based product search
- Configurable tax and discount rules
- User accounts, sales history and returns
