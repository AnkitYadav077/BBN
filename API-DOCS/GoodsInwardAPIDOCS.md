# Goods Inward API

Manages goods inward: goods coming back from the customer against a rent order, on a return challan. Pick an order with material still out, load what is with the customer, make a return challan with what comes back now, and list and read return challans.

Goods go out on delivery challans (see [GoodsOutwardAPIDOCS.md](GoodsOutwardAPIDOCS.md)); what comes back here leaves `inUse` on the stock, so `inStock` and `available` go back up (see [StockAPIDOCS.md](StockAPIDOCS.md)).

- **Base URL:** `https://bbn-production-f421cfae.up.railway.app/api/v1/goods-inwards` - running it locally, the host is `http://localhost:8080` instead
- **Content-Type:** `application/json` (in Postman: Body → raw → **JSON**, not Text)
- **Authentication:** Required. Send `Authorization: Bearer <token>` on every request. Get the token from `POST /public/v1/auth/login` (see [AuthAPIDOCS.md](AuthAPIDOCS.md)).
- **Who can use it:** Only a logged-in `SUPER_ADMIN` or `ADMIN`. Every other role gets `403`.

## How it works

**The screen.** On the left: the order dropdown, the return date (required), the vehicle no. and remarks. On the right: the order's lines with Item, Size, Total out, Returned earlier, With customer, a **Return qty** input, and **Still out**. Underneath, a footer with Total out, Returned earlier, With customer and Returning now, and the **Create return challan** button. Each call below feeds one part of it.

| Step | Call | What it gives / does |
|---|---|---|
| 1. Fill the order dropdown | `GET /api/v1/goods-inwards/pending-orders` | Just `id`, `uid` and `orderNo` (`SR-3`) of every order with material still out with the customer |
| 2. An order is picked | `GET /api/v1/goods-inwards/orders/{ref}` | The lines that went out: `lineUid`, item, size, `totalOut`, `returnedEarlier`, `withCustomer`, and the three footer totals |
| 3. Create return challan | `POST /api/v1/goods-inwards` | `orderRef`, `returnDate`, `vehicleNo`, `remarks` and `items: [{lineUid, qty}]` — `qty` is "Return qty". Returns `201` with the return challan and its new `challanNo` (`IN-1`) |
| 4. Look back | `GET /api/v1/goods-inwards` (`?orderRef=SR-3` for one order), `GET /api/v1/goods-inwards/{ref}` | Return challans, newest first, or one return challan |

**Still out** and the footer's **Returning now** are not sent or returned: the screen works them out — Still out is `withCustomer − return qty` per line, Returning now is the sum of the return qty typed.

**Which orders are in the dropdown.** An order is listed while more has been sent on its delivery challans than has come back on its return challans, oldest order first. An order nothing was ever sent on is never listed. Once everything sent has come back it drops off; if more is sent later, it comes back.

**Which lines are shown.** Only the lines that have gone out on at least one delivery challan. A line that never went out is left out of [Get an order's lines](#2-get-an-orders-lines) — it has `0` with the customer, so nothing can be returned on it. A line whose goods have all come back is still shown, with `withCustomer` `0`.

**What a return challan checks.**

- A line sent with `qty` `0` is **skipped** — not saved on the return challan. At least one line must be above `0` (`400` otherwise). Lines with nothing coming back can also simply be left out.
- A line cannot bring back more than is with the customer (`totalOut − returnedEarlier`); a line that never went out has `0` with the customer. Every line that asks for too much is listed in one message (`400`), and nothing is saved.
- Every `lineUid` must be a line of that order (`404` otherwise) and may appear only once (`400`).
- `returnDate` cannot be before the order's `orderDate` (`400`). It is not compared with the delivery challan dates or with today.
- `returnDate` cannot fall in a period the order has already been billed for (`400`), naming the bill: it would make that bill wrong. Delete the bill first, or date the return outside it (see [BillAPIDOCS.md](BillAPIDOCS.md#a-billed-period-is-closed)).
- `vehicleNo` is cleaned up as on a delivery challan: spaces at the ends removed, runs of spaces inside made one, and upper-cased — `hr 06  cd 5678` is saved as `HR 06 CD 5678`. A blank `vehicleNo` or `remarks` is saved as `null`; `remarks` is saved with the spaces at the ends removed.

**The challan number.** Every return challan gets `IN-` followed by its database number, for example `IN-1`. It is given by the server when the return challan is saved and is **never sent**. The database keeps it unique. Return challan numbers are separate from delivery challan numbers (`OUT-1`) and run across all orders.

**Two challans at once.** While a return challan is being made, its order is locked — the same lock a delivery challan and the approval of a change to the order take. A second challan for the same order waits for the first to finish and then sees what it did, so two return challans together can never bring back more than is out.

**No edit or cancel yet.** A return challan cannot be changed, cancelled or deleted once made: there is no `PUT`, `PATCH` or `DELETE` (`405`). The same is true of delivery challans for now.

**Stock.** Making a return challan works the stock of every item on it out again (see [StockAPIDOCS.md](StockAPIDOCS.md#how-the-figures-are-worked-out)). It is never refused because of stock: returns can only raise what is available.

| Field | Formula | Effect of a return |
|---|---|---|
| `inUse` | Qty sent on delivery challans `−` qty back on return challans | Goes **down** by what comes back |
| `reserved` | Qty on approved rent orders `−` qty sent on delivery challans | **Unchanged**: returns do not touch it |
| `inStock` | `totalQty − inUse` | Goes **up** by what comes back |
| `available` | `inStock − reserved` | Goes **up** by what comes back |

**Worked example** — a road mat with a total of 100 and one order on it, `SR-3` for 40, which has all gone out (`OUT-1` 25 + `OUT-2` 15):

| Step | `totalQty` | `inStock` | `reserved` | `available` | `inUse` |
|---|---|---|---|---|---|
| All 40 on `SR-3` sent out | 100 | 60 | 0 | 60 | 40 |
| `IN-1` brings 15 back | 100 | 75 | 0 | 75 | 25 |
| `IN-2` brings the other 25 back | 100 | 100 | 0 | 100 | 0 |

With a second order still reserving some (for example `SR-4`'s 10 in the [Goods Outward example](GoodsOutwardAPIDOCS.md#how-it-works)), `reserved` stays at 10 throughout and `available` is 10 lower at every step.

**Effect on rent orders.** Returns change nothing on the order. A change to the order still cannot cut a line below what was **sent** on delivery challans, even if some of it has come back, and an order with any delivery challan still cannot be deleted (see [RentOrderRequestAPIDOCS.md](RentOrderRequestAPIDOCS.md#goods-already-sent-out)). The order's `returnDate` is not filled in by a return challan; set it with a change request.

Every return challan made is written to the audit log with `entityType` `Goods inward` and the challan number (`IN-1`) as `entityName` — see [Audit log](#audit-log).

## Identifiers

| Field | Type | Example | Used by |
|---|---|---|---|
| `challanNo` | String | `"IN-1"` | The return challan number. Can be used as `{ref}` |
| `uid` | String (ULID, 26 chars) | `01K6J4C6D8E0F2G4H6J8K0M2NP` | The return challan's uid. Can be used as `{ref}` |
| `orderNo` / `orderUid` | String | `"SR-3"` / `01K6G1A2B3C4D5E6F7G8H9J0KM` | The rent order. Either can be sent as `orderRef` or used in `/orders/{ref}` |
| `lineUid` | String (ULID, 26 chars) | `01K6G1A3C5D7E9F1G3H5J7K9MN` | A rent order line (`items[].uid` of the rent order). Sent as `items[].lineUid` on a return challan |
| `items[].uid` (return challan) | String (ULID, 26 chars) | `01K6J4C7D9E1F3G5H7J9K1M3NQ` | The return challan line's own uid (not used in any URL) |

All are generated by the server.

**`{ref}` for an order** (`/orders/{ref}`, `orderRef`) takes the order number or the order's uid. The number is matched ignoring case (`SR-3`, `sr-3`). Something that starts with `SR-` but is not followed by a number above 0 (for example `SR-abc`) is looked up as a uid.

**`{ref}` for a return challan** (`/{ref}`) takes the challan number or the uid. Anything that starts with `IN-` in any case (`IN-1`, `rc-1`) is looked up as a challan number; anything else as a uid, which must be sent exactly as returned.

## Endpoints

| # | Method | Path | Purpose |
|---|---|---|---|
| 1 | GET | `/api/v1/goods-inwards/pending-orders` | Orders with material still out, for the dropdown |
| 2 | GET | `/api/v1/goods-inwards/orders/{ref}` | One order's lines that went out: total out, returned earlier, with customer |
| 3 | POST | `/api/v1/goods-inwards` | Make a return challan |
| 4 | GET | `/api/v1/goods-inwards` | Get all return challans, newest first; `?orderRef=` for one order |
| 5 | GET | `/api/v1/goods-inwards/{ref}` | Get one return challan |

---

## Return challan object (response)

Making, listing and reading return challans return them in this shape.

```json
{
  "challanNo": "IN-1",
  "uid": "01K6J4C6D8E0F2G4H6J8K0M2NP",
  "orderNo": "SR-3",
  "orderUid": "01K6G1A2B3C4D5E6F7G8H9J0KM",
  "customer": "Jaipur Rugs Co",
  "customerUid": "01K6C6K7M8N9P0QRSTVWXYZABC",
  "returnDate": "2026-12-02",
  "vehicleNo": "HR 06 CD 5678",
  "remarks": "Hall B cleared first",
  "totalQty": 75.000,
  "items": [
    {
      "uid": "01K6J4C7D9E1F3G5H7J9K1M3NQ",
      "lineUid": "01K6G1A3C5D7E9F1G3H5J7K9MN",
      "item": "Road Mat 3x1",
      "itemUid": "01K6C7T3VWXYZABCDEFGHJKMNP",
      "size": "3x1 m",
      "qty": 15.000
    },
    {
      "uid": "01K6J4C7D9E1F3G5H7J9K1M3NR",
      "lineUid": "01K6G1A3C5D7E9F1G3H5J7K9MP",
      "item": "Wooden Plank 8 ft",
      "itemUid": "01K6C7V4WXYZABCDEFGHJKMNPQ",
      "size": "8 ft",
      "qty": 60.000
    }
  ],
  "createdBy": "Super Admin",
  "createdDate": "2026-12-02T16:20:00"
}
```

`IN-1` brings back 15 of the 40 road mats and all 60 planks sent on `SR-3`: 15 + 60 = 75. The rug line was sent as `0`, so it is not on the return challan.

| Field | Type | Description |
|---|---|---|
| `challanNo` | String | Return challan number, `IN-` plus the database number. Given by the server, unique |
| `uid` | String | Unique public id of the return challan |
| `orderNo` | String | The rent order the goods came back against, e.g. `SR-3` |
| `orderUid` | String | `uid` of that order |
| `customer` | String | Name of the order's customer |
| `customerUid` | String | `uid` of that customer |
| `returnDate` | Date | Date the goods came back |
| `vehicleNo` | String / null | Vehicle number as saved (trimmed, single spaces, upper case); `null` if none |
| `remarks` | String / null | Remarks; `null` if none |
| `totalQty` | Number | Sum of `items[].qty` |
| `items` | Array | The lines returned, in the order they were sent. Never empty; lines sent as `0` are not here |
| `items[].uid` | String | Unique public id of this return challan line |
| `items[].lineUid` | String | The rent order line it came back against |
| `items[].item` | String | Name of the item |
| `items[].itemUid` | String | `uid` of that item |
| `items[].size` | String / null | Name of the item's size; `null` if the item has none |
| `items[].qty` | Number | Quantity back on this return challan (3 decimal places) |
| `createdBy` | String / null | Name of the user who made the return challan |
| `createdDate` | DateTime | When the return challan was made |

`qty` is stored with 3 decimal places, so a return challan read back shows `15.000` even if you sent `15`. The response to the POST itself shows the quantities as you sent them.

---

## 1. Get orders with material out

The order dropdown. Only `id`, `uid` and `orderNo` — the lines come from [Get an order's lines](#2-get-an-orders-lines) once one is picked. Oldest order first.

**Request**

```
GET /api/v1/goods-inwards/pending-orders
```

**Success: `200 OK`** — after `IN-1`:

```json
[
  {
    "id": 3,
    "uid": "01K6G1A2B3C4D5E6F7G8H9J0KM",
    "orderNo": "SR-3"
  }
]
```

| Field | Type | Description |
|---|---|---|
| `id` | Number | Database id of the order (the number in `orderNo`) |
| `uid` | String | `uid` of the order |
| `orderNo` | String | Order number, e.g. `SR-3` — show this in the dropdown |

Only `SR-3` has had anything sent, and 25 road mats and 5 rugs of it are still with the customer. After `IN-2` brings those back, the list is `[]`.

The list is worked out from order totals: an order is listed while the sum sent on its delivery challans is more than the sum back on its return challans. Since no line can bring back more than it sent, that is the same as "at least one line has something with the customer". It does not look at the order's `returnDate`.

Returns `[]` when nothing is out with any customer.

**Errors**

| Status | When | `message` |
|---|---|---|
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |

---

## 2. Get an order's lines

The lines of one order that have gone out, with how much went out, how much came back on earlier return challans, and how much is still with the customer — the right-hand side of the screen — plus the footer totals. Works for any order: one nothing was sent on gives `items` `[]` and every total `0`.

**Request** - by order number or by uid

```
GET /api/v1/goods-inwards/orders/SR-3
GET /api/v1/goods-inwards/orders/01K6G1A2B3C4D5E6F7G8H9J0KM
```

**Success: `200 OK`** — `SR-3` after `IN-1`:

```json
{
  "orderNo": "SR-3",
  "orderUid": "01K6G1A2B3C4D5E6F7G8H9J0KM",
  "customer": "Jaipur Rugs Co",
  "customerUid": "01K6C6K7M8N9P0QRSTVWXYZABC",
  "orderDate": "2026-11-27",
  "totalOut": 105.000,
  "returnedEarlier": 75.000,
  "withCustomer": 30.000,
  "items": [
    {
      "lineUid": "01K6G1A3C5D7E9F1G3H5J7K9MN",
      "item": "Road Mat 3x1",
      "itemUid": "01K6C7T3VWXYZABCDEFGHJKMNP",
      "size": "3x1 m",
      "sizeUid": "01K6C5K8M9N0PQRSTVWXYZABCD",
      "totalOut": 40.000,
      "returnedEarlier": 15.000,
      "withCustomer": 25.000
    },
    {
      "lineUid": "01K6G1A3C5D7E9F1G3H5J7K9MP",
      "item": "Wooden Plank 8 ft",
      "itemUid": "01K6C7V4WXYZABCDEFGHJKMNPQ",
      "size": "8 ft",
      "sizeUid": "01K6C5M9N0PQRSTVWXYZABCDEF",
      "totalOut": 60.000,
      "returnedEarlier": 60.000,
      "withCustomer": 0.000
    },
    {
      "lineUid": "01K6G1A3C5D7E9F1G3H5J7K9MQ",
      "item": "Durrie Floor Rug 10x14",
      "itemUid": "01K6C7R1STVWXYZABCDEFGHJKM",
      "size": "10x14 ft",
      "sizeUid": "01K6C5J7K8M9N0PQRSTVWXYZAB",
      "totalOut": 5.000,
      "returnedEarlier": 0,
      "withCustomer": 5.000
    }
  ]
}
```

Out: 40 + 60 + 5 = 105. Back: 15 + 60 + 0 = 75. With the customer: 25 + 0 + 5 = 30. On the screen, typing 25 and 5 as "Return qty" makes every "Still out" `0` and the footer's Returning now 30.

| Field | Type | Description |
|---|---|---|
| `orderNo` | String | Order number, e.g. `SR-3` |
| `orderUid` | String | `uid` of the order |
| `customer` | String | Name of the customer |
| `customerUid` | String | `uid` of that customer |
| `orderDate` | Date | The order's date; `returnDate` cannot be before it |
| `totalOut` | Number | Footer: sum of the lines' `totalOut` |
| `returnedEarlier` | Number | Footer: sum of the lines' `returnedEarlier` |
| `withCustomer` | Number | Footer: sum of the lines' `withCustomer` |
| `items` | Array | Every line of the order that has gone out, in the order's line order. Lines never sent are left out |
| `items[].lineUid` | String | The order line's uid — send it back as `items[].lineUid` on the return challan |
| `items[].item` | String | Name of the item |
| `items[].itemUid` | String | `uid` of that item |
| `items[].size` | String / null | Name of the item's size; `null` if none |
| `items[].sizeUid` | String / null | `uid` of that size |
| `items[].totalOut` | Number | Sum of this line's `qty` on every delivery challan |
| `items[].returnedEarlier` | Number | Sum of this line's `qty` on every return challan so far; `0` if nothing came back yet |
| `items[].withCustomer` | Number | `totalOut − returnedEarlier`: the most a return challan can bring back on this line now |

**Errors**

| Status | When | `message` |
|---|---|---|
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No order with this order number | `Rent order not found with orderNo: SR-99` |
| 404 | No order with this uid | `Rent order not found with uid: NOPE123` |

The message repeats `{ref}` exactly as you sent it.

---

## 3. Make a return challan

Saves one return challan with what comes back now. The order is locked while it is made, the stock of every item returned is worked out again, and the new return challan is returned with its number.

**Request**

```
POST /api/v1/goods-inwards
```

```json
{
  "orderRef": "SR-3",
  "returnDate": "2026-12-02",
  "vehicleNo": "hr 06  cd 5678",
  "remarks": "Hall B cleared first",
  "items": [
    {
      "lineUid": "01K6G1A3C5D7E9F1G3H5J7K9MN",
      "qty": 15
    },
    {
      "lineUid": "01K6G1A3C5D7E9F1G3H5J7K9MP",
      "qty": 60
    },
    {
      "lineUid": "01K6G1A3C5D7E9F1G3H5J7K9MQ",
      "qty": 0
    }
  ]
}
```

| Field | Required | Rules |
|---|---|---|
| `orderRef` | Yes | The order number (`SR-3`, any case) or the order's uid. Not blank. Max 64 characters |
| `returnDate` | Yes | A date like `2026-12-02`. Not before the order's `orderDate` |
| `vehicleNo` | No | Max 20 characters as sent (before the spaces are cleaned up). Saved trimmed, with single spaces, upper-cased; blank is saved as `null` |
| `remarks` | No | Max 500 characters. Saved trimmed; blank is saved as `null` |
| `items` | Yes | At least one line |
| `items[].lineUid` | Yes | `items[].lineUid` from [Get an order's lines](#2-get-an-orders-lines): a line of this order, at most once. Not blank. Max 64 characters |
| `items[].qty` | Yes | "Return qty". `0` or more; `0` skips the line. Up to 9 digits before the decimal point and 3 after. Not more than the line's `withCustomer`. At least one line must be above `0` |

There is no `challanNo` to send; the server gives it.

**Success: `201 Created`**

```json
{
  "challanNo": "IN-1",
  "uid": "01K6J4C6D8E0F2G4H6J8K0M2NP",
  "orderNo": "SR-3",
  "orderUid": "01K6G1A2B3C4D5E6F7G8H9J0KM",
  "customer": "Jaipur Rugs Co",
  "customerUid": "01K6C6K7M8N9P0QRSTVWXYZABC",
  "returnDate": "2026-12-02",
  "vehicleNo": "HR 06 CD 5678",
  "remarks": "Hall B cleared first",
  "totalQty": 75,
  "items": [
    {
      "uid": "01K6J4C7D9E1F3G5H7J9K1M3NQ",
      "lineUid": "01K6G1A3C5D7E9F1G3H5J7K9MN",
      "item": "Road Mat 3x1",
      "itemUid": "01K6C7T3VWXYZABCDEFGHJKMNP",
      "size": "3x1 m",
      "qty": 15
    },
    {
      "uid": "01K6J4C7D9E1F3G5H7J9K1M3NR",
      "lineUid": "01K6G1A3C5D7E9F1G3H5J7K9MP",
      "item": "Wooden Plank 8 ft",
      "itemUid": "01K6C7V4WXYZABCDEFGHJKMNPQ",
      "size": "8 ft",
      "qty": 60
    }
  ],
  "createdBy": "Super Admin",
  "createdDate": "2026-12-02T16:20:00"
}
```

The rug line was sent as `0` and is skipped. Afterwards the road mat's `inUse` is 25 and its `inStock` and `available` are each 15 higher (see the [worked example](#how-it-works)).

The next return challan on `SR-3`, `IN-2` on 2026-12-03, brings back the rest — 25 road mats and 5 rugs:

```json
{
  "orderRef": "SR-3",
  "returnDate": "2026-12-03",
  "vehicleNo": "HR 06 CD 5678",
  "items": [
    { "lineUid": "01K6G1A3C5D7E9F1G3H5J7K9MN", "qty": 25 },
    { "lineUid": "01K6G1A3C5D7E9F1G3H5J7K9MQ", "qty": 5 }
  ]
}
```

It returns `IN-2` with `totalQty` 30. Every line of `SR-3` now has `withCustomer` `0`, so `SR-3` leaves the [pending orders](#1-get-orders-with-material-out).

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | A required field missing, or any field invalid | `Validation failed` (details in `errors`, for example `"returnDate": "must not be null"`, `"items": "must not be empty"`, `"orderRef": "must not be blank"`, `"items[0].qty": "must be greater than or equal to 0"`, `"items[0].qty": "numeric value out of bounds (<9 digits>.<3 digits> expected)"`, `"vehicleNo": "size must be between 0 and 20"`) |
| 400 | Invalid JSON, `qty` not a number, or a date not like `2026-12-02` | `Malformed request body` |
| 400 | `returnDate` is before the order date | `returnDate 2026-11-26 is before the order date 2026-11-27 of SR-3` |
| 400 | The same `lineUid` on two lines | `Line 01K6G1A3C5D7E9F1G3H5J7K9MN is sent twice` |
| 400 | One or more lines bring back more than is with the customer | `Cannot return more than is with the customer: Road Mat 3x1: returning 30 but only 25.000 is with the customer; Durrie Floor Rug 10x14: returning 6 but only 5.000 is with the customer` |
| 400 | A line that never went out, with a `qty` above `0` (here the chair line of `SR-1`, sent with `orderRef` `SR-1`) | `Cannot return more than is with the customer: Banquet Chair White: returning 2 but only 0 is with the customer` |
| 400 | Every line is `0` | `Nothing to return: give a quantity above 0 on at least one line` |
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No order with this `orderRef` | `Rent order not found with orderNo: SR-99` / `Rent order not found with uid: NOPE123` |
| 404 | A `lineUid` that is not a line of this order | `Line of SR-3 not found with uid: NOPE123` |
| 415 | Body not sent as JSON | `Content-Type text/plain is not supported by this API` |

The checks run in this order: the order, the date, then the lines one by one. A line sent twice or not on the order stops the check at once, even on a line sent as `0`. Lines that bring back too much are all collected and reported together, separated by `; `, in the order you sent them. In that message the quantity asked for is shown as you sent it, and what is with the customer with 3 decimal places (or `0` for a line that never went out). Whenever a return challan is refused, nothing is saved and the stock does not move.

---

## 4. Get all return challans

Returns every return challan, newest first, each with all its lines.

**Request**

```
GET /api/v1/goods-inwards
GET /api/v1/goods-inwards?orderRef=SR-3
```

| Parameter | Type | Default | Description |
|---|---|---|---|
| `orderRef` | String | any | Only the return challans of this order: its order number (any case) or uid. Blank is the same as leaving it out |

**Success: `200 OK`** - an array of [return challan objects](#return-challan-object-response), newest first. `?orderRef=SR-3`:

```json
[
  {
    "challanNo": "IN-2",
    "uid": "01K6J5D7E9F1G3H5J7K9M1N3PQ",
    "orderNo": "SR-3",
    "orderUid": "01K6G1A2B3C4D5E6F7G8H9J0KM",
    "customer": "Jaipur Rugs Co",
    "customerUid": "01K6C6K7M8N9P0QRSTVWXYZABC",
    "returnDate": "2026-12-03",
    "vehicleNo": "HR 06 CD 5678",
    "remarks": null,
    "totalQty": 30.000,
    "items": [
      {
        "uid": "01K6J5D8E0F2G4H6J8K0M2N4PR",
        "lineUid": "01K6G1A3C5D7E9F1G3H5J7K9MN",
        "item": "Road Mat 3x1",
        "itemUid": "01K6C7T3VWXYZABCDEFGHJKMNP",
        "size": "3x1 m",
        "qty": 25.000
      },
      {
        "uid": "01K6J5D8E0F2G4H6J8K0M2N4PS",
        "lineUid": "01K6G1A3C5D7E9F1G3H5J7K9MQ",
        "item": "Durrie Floor Rug 10x14",
        "itemUid": "01K6C7R1STVWXYZABCDEFGHJKM",
        "size": "10x14 ft",
        "qty": 5.000
      }
    ],
    "createdBy": "Super Admin",
    "createdDate": "2026-12-03T11:45:00"
  },
  {
    "challanNo": "IN-1",
    "uid": "01K6J4C6D8E0F2G4H6J8K0M2NP",
    "orderNo": "SR-3",
    "orderUid": "01K6G1A2B3C4D5E6F7G8H9J0KM",
    "customer": "Jaipur Rugs Co",
    "customerUid": "01K6C6K7M8N9P0QRSTVWXYZABC",
    "returnDate": "2026-12-02",
    "vehicleNo": "HR 06 CD 5678",
    "remarks": "Hall B cleared first",
    "totalQty": 75.000,
    "items": [
      {
        "uid": "01K6J4C7D9E1F3G5H7J9K1M3NQ",
        "lineUid": "01K6G1A3C5D7E9F1G3H5J7K9MN",
        "item": "Road Mat 3x1",
        "itemUid": "01K6C7T3VWXYZABCDEFGHJKMNP",
        "size": "3x1 m",
        "qty": 15.000
      },
      {
        "uid": "01K6J4C7D9E1F3G5H7J9K1M3NR",
        "lineUid": "01K6G1A3C5D7E9F1G3H5J7K9MP",
        "item": "Wooden Plank 8 ft",
        "itemUid": "01K6C7V4WXYZABCDEFGHJKMNPQ",
        "size": "8 ft",
        "qty": 60.000
      }
    ],
    "createdBy": "Super Admin",
    "createdDate": "2026-12-02T16:20:00"
  }
]
```

Road mats back on `SR-3`: 15 + 25 = 40, everything that went out.

Returns `[]` when there are no return challans, or the order has none.

**Errors**

| Status | When | `message` |
|---|---|---|
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No order with this `orderRef` | `Rent order not found with orderNo: SR-99` / `Rent order not found with uid: NOPE123` |

---

## 5. Get one return challan

**Request** - by challan number or by uid

```
GET /api/v1/goods-inwards/IN-1
GET /api/v1/goods-inwards/rc-1
GET /api/v1/goods-inwards/01K6J4C6D8E0F2G4H6J8K0M2NP
```

**Success: `200 OK`** - returns the [return challan object](#return-challan-object-response).

**Errors**

| Status | When | `message` |
|---|---|---|
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No return challan with this number (anything starting with `IN-`) | `Goods inward not found with challanNo: IN-99` |
| 404 | No return challan with this uid | `Goods inward not found with uid: NOPE123` |

The message repeats `{ref}` exactly as you sent it. Something that starts with `IN-` but is not a real number (for example `IN-abc`) is still looked up as a challan number, so it gives `Goods inward not found with challanNo: IN-abc`. A delivery challan number such as `OUT-1` is looked up as a uid here and gives `Goods inward not found with uid: OUT-1`.

---

## Audit log

Every entry has `entityType` `Goods inward`, the return challan's `uid` as `entityUid` and its challan number (`IN-1`) as `entityName`. The user shown is whoever made the return challan.

| Call | `action` | `changes` |
|---|---|---|
| Make a return challan | `CREATE` | Empty |

Only making a return challan is logged — there is no edit or cancel to log. The stock recalculation that follows writes no `Stock` entry.

Look up a return challan's entry with `GET /api/v1/audit-logs?entityUid=01K6J4C6D8E0F2G4H6J8K0M2NP`, or all return challans with `GET /api/v1/audit-logs?entityType=Goods%20inward` (the space sent as `%20`; Postman does this for you).

---

## Common errors (all APIs)

| Status | When | `message` |
|---|---|---|
| 401 | Token missing, invalid or expired | `Authentication token is missing` / `Invalid or expired token` |
| 404 | Wrong URL, for example a typo in the path | `No API found for path: /api/v1/...` |
| 405 | Wrong HTTP method for the URL, for example `DELETE` or `PUT` on a return challan (a return challan cannot be changed or cancelled) | `DELETE method is not supported for this API` |
| 409 | The database rejected the save because of a duplicate unique value (rare) | `Request conflicts with existing data` |
| 500 | Unexpected server error. Details are written to the server log, not returned | `Something went wrong` |

Errors use the same format as the other APIs: `status`, `message`, `errors` and `timestamp` (see [UserMasterAPIDOCS.md](UserMasterAPIDOCS.md#error-response-format)).
