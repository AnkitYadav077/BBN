# Bill API

Manages rent bills: what a customer owes for the goods they held on one rent order over one billing period. Pick an order, see its hiring detail for a period, add discount, GST and other expenses, save the bill, and list, print and delete bills.

The hiring detail is worked out from the order's delivery challans (see [GoodsOutwardAPIDOCS.md](GoodsOutwardAPIDOCS.md)) and return challans (see [GoodsInwardAPIDOCS.md](GoodsInwardAPIDOCS.md)); the rate is the order line's `ratePerDay` (see [RentOrderAPIDOCS.md](RentOrderAPIDOCS.md)).

- **Base URL:** `https://bbn-production-f421cfae.up.railway.app/api/v1/bills` - running it locally, the host is `http://localhost:8080` instead
- **Content-Type:** `application/json` (in Postman: Body → raw → **JSON**, not Text)
- **Authentication:** Required. Send `Authorization: Bearer <token>` on every request. Get the token from `POST /public/v1/auth/login` (see [AuthAPIDOCS.md](AuthAPIDOCS.md)).
- **Who can use it:** Only a logged-in `SUPER_ADMIN` or `ADMIN`. Every other role gets `403`.

## How it works

| Step | Call | What it gives / does |
|---|---|---|
| 1. Fill the order dropdown | `GET /api/v1/bills/orders` | Every rent order: `orderNo` (`SR-1`), `orderUid`, `customer`, `orderDate`, and `lastBilledTo` / `nextFrom` |
| 2. An order and period are picked | `GET /api/v1/bills/orders/{ref}?from=&to=` | The hiring detail for that period, the order's last bill, and the rental charges. Nothing is saved |
| 3. Generate bill | `POST /api/v1/bills` | `orderRef`, `periodFrom`, `periodTo`, discount, `gstPercent`, `expenses`. Returns `201` with the bill and its new `billNo` (`BL-1`) |
| 4. Bill register | `GET /api/v1/bills` (`?orderRef=SR-1` for one order) | Every bill, newest first |
| 5. Print | `GET /api/v1/bills/{ref}` | One bill with everything printed on it |
| 6. Delete | `DELETE /api/v1/bills/{ref}` | Removes the bill; its days can be billed again |

### The hiring rows

Every quantity sent on a delivery challan is billed from the day it went out until the day it came back, or until the end of the period if it is still out.

- **One row per challan line.** A line sent on `OUT-1` and again on `OUT-2` gives two rows, each with its own challan no., challan date and qty.
- **Returns come off the oldest challan first.** 2 ladders out on `OUT-1` and 10 on `OUT-2`, then 2 back on `IN-1`: the `OUT-1` row ends on the return date with **Remarks** `Returned IN-1` and **Return qty** `2`. A return bigger than one challan's qty runs on into the next challan, giving a row on each.
- **What is still out** at the end of the period gets a row to the period's last day, with Remarks and Return qty empty.
- **From date** is the challan date, or the period's first day if the goods went out earlier. **To date** is the return date, or the period's last day.
- **Hiring day** counts both ends: out on 28 Nov and back on 28 Nov is `1`; out on 28 Nov and still out on 30 Nov is `3`.
- **Per day rent** = qty × rate. **Rental charges** = per day rent × hiring days. Both are rounded to paise.
- A return before the period starts gives no row: that quantity was already back. A return after the period ends does not count yet: the quantity is still out for this period. A challan dated after the period gives nothing.
- Rows of one order line share a **Sr. no.** and end in a **Total** of qty, rental charges and return qty. Lines with nothing out in the period are left out, and the Sr. no. counts only the lines shown.

**Example: BL-1, SR-1, 28 Nov to 30 Nov 2026.** OUT-1 on 28 Nov sent U Jack 10, Adjustable Base Plate 10, Ladder 2, Base Plate 5; OUT-2 on 29 Nov sent Ladder 10, Base Plate 15; IN-1 and IN-2 on 28 Nov brought back Ladder 2 and Base Plate 5.

| Sr. | Material | Rate | Challan | Qty | From | To | Days | Per day | Rental | Remarks | Return |
|---|---|---|---|---|---|---|---|---|---|---|---|
| 1 | ADJUSTABLE U JACK | 10.00 | OUT-1 28 Nov | 10 | 28 Nov | 30 Nov | 3 | 100.00 | 300.00 | | |
| 2 | ADJUSTABLE BASE PLATE | 5.00 | OUT-1 28 Nov | 10 | 28 Nov | 30 Nov | 3 | 50.00 | 150.00 | | |
| 3 | ALUMINIUM LADDER | 5.00 | OUT-1 28 Nov | 2 | 28 Nov | 28 Nov | 1 | 10.00 | 10.00 | Returned IN-1 | 2 |
| | | | OUT-2 29 Nov | 10 | 29 Nov | 30 Nov | 2 | 50.00 | 100.00 | | |
| 4 | BASE PLATE | 5.00 | OUT-1 28 Nov | 5 | 28 Nov | 28 Nov | 1 | 25.00 | 25.00 | Returned IN-2 | 5 |
| | | | OUT-2 29 Nov | 15 | 29 Nov | 30 Nov | 2 | 75.00 | 150.00 | | |

Rental charges: **735.00**.

### The amounts

```
rental charges   = sum of every row's rental charges
discount amount  = PERCENT: discountValue % of rental charges   |   AMOUNT: discountValue rupees
taxable amount   = rental charges - discount amount
GST amount       = gstPercent % of taxable amount
bill total       = taxable amount + GST amount + other expenses
```

GST is on the rent after discount; other expenses are added after GST and carry no GST. Every amount is rounded to paise. Example: rental 5,425.00, 7% discount 379.75, taxable 5,045.25, 87% GST 4,389.37, no expenses: bill total **9,434.62**.

### Billing periods: one after another, up to today

An order is billed day after day, with no day left out and no day billed twice:

- The **first bill** starts on the order's `orderDate`.
- **Every next bill** starts on the day after the last bill ends. Billed 1 Nov to 20 Nov, the next bill must start on **21 Nov**:
  - 21 Nov to 1 Dec: accepted.
  - 24 Nov to 1 Dec: refused (`400`), because 21 to 23 Nov would be left unbilled: `SR-1 is billed up to 2026-11-20 on BL-1, so its next bill must start on 2026-11-21; starting on 2026-11-24 would leave 2026-11-21 to 2026-11-23 unbilled`.
  - 15 Nov to 1 Dec: refused (`400`), because 15 to 20 Nov would be billed twice.
- **No future days.** `periodTo` can be today at the latest. On 1 Dec, 21 Nov to 10 Dec is refused: `periodTo 2026-12-10 is in the future; a bill can run to today, 2026-12-01, at the latest`. "Today" is the date in India (IST), whatever the server's clock says.
- Once an order is billed up to today, there is nothing to bill until tomorrow: the preview and a new bill both say `Nothing to bill yet` (`400`).
- `lastBilledTo` is the last day billed on the order, `null` before the first bill. `nextFrom` is the day after it, or the order date before the first bill. Both are in the order dropdown and in the preview: the screen should fix the period's start at `nextFrom` and only let the end be picked, up to today.
- **Only the last bill of an order can be deleted.** Deleting an earlier one would leave a gap that could never be billed again, so it is refused (`400`), naming the last bill to delete first. Deleting the last bill frees its days, and the next bill starts at its `periodFrom` again.
- While a bill is being saved or deleted its order is locked, so two people billing the same order at once cannot both bill the same days.

### A billed period is closed

Once a bill covers some days of an order, no delivery or return challan of that order can be dated on those days: `POST /api/v1/goods-outwards` and `POST /api/v1/goods-inwards` refuse it with `400`, e.g. `returnDate 2026-12-15 falls in BL-2, which already bills SR-1 from 2026-12-01 to 2026-12-31; delete BL-2 first, or date the challan outside that period`. A saved bill therefore always matches its challans.

Challans dated after the order's last bill are accepted. The challan and the bill take the same lock on the order, so they cannot slip past each other.

### What else a bill checks

- `periodTo` cannot be before `periodFrom`, and a period can be at most 366 days long (`400`).
- A period in which nothing was with the customer cannot be billed (`400`). The preview shows it with no rows.
- `discountType` and `discountValue` go together: a value without a type, or a type without a value, is refused (`400`). A `PERCENT` discount is 0 to 100; an `AMOUNT` discount cannot be more than the rental charges.
- `gstPercent` is 0 to 100; left out, it is `0`.
- Each expense needs a `name` (up to 150 characters) and an `amount` of 0 or more. Up to 50 expenses.

### A bill does not change

Everything printed is copied into the bill when it is saved: the customer's name, address, GSTIN, phone and email, every row's item name, unit, rate, challan no. and dates, and every amount. Changing the customer master, the item, or the order's rate afterwards does not change a saved bill. To bill differently, delete it and make a new one.

**The bill number.** Every bill gets `BL-` followed by its database number, for example `BL-1`. It is given by the server when the bill is saved and is never sent. Bill numbers run across all orders; a deleted bill's number is not used again.

## Identifiers

| Where | Accepts |
|---|---|
| `{ref}` in `/orders/{ref}`, `orderRef` in the body and in `?orderRef=` | The order number (`SR-1`, any case) or the order's `uid` |
| `{ref}` in `/bills/{ref}` | The bill number (`BL-1`, any case) or the bill's `uid` |

## Endpoints

| # | Method | Path | Description |
|---|---|---|---|
| 1 | GET | `/api/v1/bills/orders` | Every rent order for the dropdown |
| 2 | GET | `/api/v1/bills/orders/{ref}` | Hiring detail for a period (preview, nothing saved) |
| 3 | POST | `/api/v1/bills` | Generate a bill |
| 4 | GET | `/api/v1/bills` | Bill register |
| 5 | GET | `/api/v1/bills/{ref}` | One bill |
| 6 | DELETE | `/api/v1/bills/{ref}` | Delete a bill |

---

## 1. Get orders for billing

```
GET /api/v1/bills/orders
```

Every rent order, newest first, with only what the dropdown needs.

**Success: `200 OK`**

```json
[
  {
    "orderNo": "SR-1",
    "orderUid": "01KB3Q8Z2Y6N9W1R4T7M5C0XHD",
    "customer": "Sharma Constructions",
    "orderDate": "2026-11-28",
    "lastBilledTo": "2026-11-30",
    "nextFrom": "2026-12-01"
  },
  {
    "orderNo": "SR-2",
    "orderUid": "01KB3QA4M1H8F2D6J9K3P7R5TV",
    "customer": "Gupta Builders",
    "orderDate": "2026-11-29",
    "lastBilledTo": null,
    "nextFrom": "2026-11-29"
  }
]
```

---

## 2. Get the hiring detail (preview)

```
GET /api/v1/bills/orders/{ref}?from=2026-12-01&to=2026-12-31
```

| Parameter | Required | Rules |
|---|---|---|
| `from` | No | `yyyy-MM-dd`. Left out: the order's `nextFrom`. If sent, it must be `nextFrom` |
| `to` | No | `yyyy-MM-dd`, today at the latest. Left out: the last day of `from`'s month, or today if that comes first |

Without either, the preview is the next period due: from the first unbilled day to the end of that month, or to today if the month is not over. The period is checked exactly as when saving (start at `nextFrom`, not in the future, length), so a wrong period shows up here already. Nothing is saved.

**Success: `200 OK`**

```json
{
  "orderNo": "SR-1",
  "orderUid": "01KB3Q8Z2Y6N9W1R4T7M5C0XHD",
  "customer": "Sharma Constructions",
  "customerUid": "01KB3Q7V5S2B8N4X1C6Z9M3L0K",
  "orderDate": "2026-11-28",
  "lastBill": {
    "billNo": "BL-1",
    "billUid": "01KB4F2H7J9K1L3M5N7P9Q1R3S",
    "periodFrom": "2026-11-28",
    "periodTo": "2026-11-30"
  },
  "nextFrom": "2026-12-01",
  "periodFrom": "2026-12-01",
  "periodTo": "2026-12-31",
  "items": [
    {
      "srNo": 1,
      "item": "ALUMINIUM LADDER",
      "itemUid": "01KB3Q6T4R2E0W8Q6A4S2D0F8G",
      "unit": "PCS.",
      "rate": 5.00,
      "rows": [
        {
          "challanNo": "OUT-2",
          "challanDate": "2026-11-29",
          "qty": 10.000,
          "fromDate": "2026-12-01",
          "toDate": "2026-12-31",
          "hiringDays": 31,
          "perDayRent": 50.00,
          "rentalCharges": 1550.00,
          "remarks": null,
          "returnQty": null
        }
      ],
      "totalQty": 10.000,
      "totalRentalCharges": 1550.00,
      "totalReturnQty": 0
    }
  ],
  "rentalCharges": 1550.00,
  "orderSummary": [
    {
      "lineUid": "01KB3Q9A1B2C3D4E5F6G7H8J9K",
      "item": "ALUMINIUM LADDER",
      "itemUid": "01KB3Q6T4R2E0W8Q6A4S2D0F8G",
      "unit": "PCS.",
      "orderQty": 12.000,
      "outQty": 12.000,
      "inQty": 2.000,
      "withCustomer": 10.000,
      "pendingToSend": 0.000
    }
  ]
}
```

| Field | Description |
|---|---|
| `lastBill` | The order's bill that reaches furthest; `null` before its first bill |
| `nextFrom` | The first day still to bill |
| `items[]` | One per order line with something out in the period; the bill's Sr. no. rows |
| `items[].rows[].remarks` / `returnQty` | `Returned IN-n` and the qty, on a row that ended with a return; `null` on a row still out |
| `rentalCharges` | Sum of every row; discount, GST and expenses are added when saving |
| `orderSummary[]` | **Every** line of the order, item-wise, even one with nothing out in the period |
| `orderSummary[].orderQty` | The qty on the order |
| `orderSummary[].outQty` | Sent on delivery challans (`OUT-n`) so far |
| `orderSummary[].inQty` | Back on return challans (`IN-n`) so far |
| `orderSummary[].withCustomer` | `outQty − inQty`: still with the customer today |
| `orderSummary[].pendingToSend` | `orderQty − outQty`: not sent yet |

`orderSummary` counts **every challan of the order to date**, not only those inside the period: it is where the order stands now, shown beside the bill.

**Errors:** `400` period not starting at `nextFrom`, ending in the future, or nothing to bill yet; `400` `from`/`to` not a date; `404` order not found.

---

## 3. Generate a bill

```
POST /api/v1/bills
```

```json
{
  "orderRef": "SR-1",
  "periodFrom": "2026-12-01",
  "periodTo": "2026-12-31",
  "discountType": "PERCENT",
  "discountValue": 7,
  "gstPercent": 18,
  "expenses": [
    { "name": "Transport", "amount": 500 },
    { "name": "Loading", "amount": 150 }
  ]
}
```

| Field | Required | Rules |
|---|---|---|
| `orderRef` | Yes | `SR-1` or the order's `uid` |
| `periodFrom`, `periodTo` | Yes | `yyyy-MM-dd`, both days included. See [Billing periods](#billing-periods-one-after-another-up-to-today) |
| `discountType` | No | `PERCENT` or `AMOUNT`. Leave it and `discountValue` out for no discount |
| `discountValue` | With `discountType` | 0 or more, 2 decimals. `PERCENT`: up to 100. `AMOUNT`: up to the rental charges |
| `gstPercent` | No | 0 to 100, 2 decimals. Left out: `0` |
| `expenses` | No | None, one or many `{ name, amount }`; up to 50 |

The hiring rows are worked out again on the server at the moment of saving; they are never sent.

**Success: `201 Created`** with the [bill object](#bill-object).

**Errors**

| Status | When |
|---|---|
| 400 | Validation failed (missing field, negative amount, GST over 100, …) |
| 400 | `periodFrom` is not the order's `nextFrom`: it would leave days unbilled or bill days twice (see [Billing periods](#billing-periods-one-after-another-up-to-today)) |
| 400 | `periodTo` is after today, or before `periodFrom`; period over 366 days; nothing to bill yet |
| 400 | Nothing was with the customer in the period |
| 400 | `discountType` without `discountValue` or the other way round; a `PERCENT` over 100; an `AMOUNT` over the rental charges |
| 404 | Order not found |

### Bill object

```json
{
  "billNo": "BL-2",
  "uid": "01KB5A1B2C3D4E5F6G7H8J9K0L",
  "orderNo": "SR-1",
  "orderUid": "01KB3Q8Z2Y6N9W1R4T7M5C0XHD",
  "orderDate": "2026-11-28",
  "billedTo": {
    "customer": "Sharma Constructions",
    "customerUid": "01KB3Q7V5S2B8N4X1C6Z9M3L0K",
    "billingAddress": "1012, Smart Home Sector 25 part 2",
    "billingCity": "Panipat",
    "billingState": "Haryana",
    "billingPin": "462044",
    "billingGstin": null,
    "phone": "7894561230",
    "email": "email@email.com"
  },
  "periodFrom": "2026-12-01",
  "periodTo": "2026-12-31",
  "items": [ "... same shape as in the preview ..." ],
  "rentalCharges": 5425.00,
  "discountType": "PERCENT",
  "discountValue": 7.00,
  "discountAmount": 379.75,
  "taxableAmount": 5045.25,
  "gstPercent": 18.00,
  "gstAmount": 908.15,
  "expenses": [
    { "uid": "01KB5A1B2C3D4E5F6G7H8J9K0M", "name": "Transport", "amount": 500.00 },
    { "uid": "01KB5A1B2C3D4E5F6G7H8J9K0N", "name": "Loading", "amount": 150.00 }
  ],
  "otherExpensesTotal": 650.00,
  "billTotal": 6603.40,
  "createdBy": "Super Admin",
  "createdDate": "2026-12-31T18:05:11"
}
```

`billedTo` is the customer as they were when the bill was saved, not as the master says now. `discountType` and `discountValue` are `null` on a bill with no discount, and `discountAmount` is `0`.

---

## 4. Bill register

```
GET /api/v1/bills
GET /api/v1/bills?orderRef=SR-1
```

Every bill, newest first; with `orderRef`, only that order's.

**Success: `200 OK`**

```json
[
  {
    "billNo": "BL-1",
    "uid": "01KB4F2H7J9K1L3M5N7P9Q1R3S",
    "orderNo": "SR-1",
    "orderUid": "01KB3Q8Z2Y6N9W1R4T7M5C0XHD",
    "customer": "Sharma Constructions",
    "periodFrom": "2026-11-28",
    "periodTo": "2026-11-30",
    "rentalCharges": 735.00,
    "discountAmount": 0.00,
    "otherExpensesTotal": 0.00,
    "gstPercent": 0.00,
    "gstAmount": 0.00,
    "billTotal": 735.00,
    "createdDate": "2026-11-30T11:07:42",
    "createdBy": "Super Admin"
  }
]
```

The register's footer (number of bills, total billed) is worked out by the screen from this list.

**Errors:** `404` if `orderRef` names an order that does not exist.

---

## 5. Get one bill

```
GET /api/v1/bills/{ref}
```

`{ref}` is `BL-1` or the bill's `uid`. Returns the [bill object](#bill-object), for printing.

**Errors:** `404` bill not found.

---

## 6. Delete a bill

```
DELETE /api/v1/bills/{ref}
```

Deletes the bill with its rows and expenses. Only the **last** bill of an order can be deleted; its days become free to bill again. The bill number is not reused.

**Success: `200 OK`**

```json
{ "status": 200, "message": "Bill BL-1 deleted successfully", "timestamp": "2026-12-01T10:15:00" }
```

**Errors:** `400` not the order's last bill (`Only the last bill of SR-1 can be deleted, which is BL-2 (...); delete BL-2 first, then BL-1`), `404` bill not found.

---

## Audit log

Making and deleting a bill are written to the audit log with the resource `Bill` and the bill number (see [AuditLogAPIDOCS.md](AuditLogAPIDOCS.md)).

## Common errors (all APIs)

| Status | When |
|---|---|
| 401 | No token, or an invalid or expired token |
| 403 | Logged in with a role other than `SUPER_ADMIN` or `ADMIN` |
| 405 | A method the path does not support, e.g. `PUT /api/v1/bills/BL-1` |
