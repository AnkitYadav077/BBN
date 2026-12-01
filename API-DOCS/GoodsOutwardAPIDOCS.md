# Goods Outward API

Manages goods outward: sending goods out to the customer against an approved rent order, on a delivery challan. Pick an order with something left to send, load its lines, make a challan with what is sent now, and list and read challans.

Sending goods moves them from `reserved` to `inUse` on the stock (see [StockAPIDOCS.md](StockAPIDOCS.md)). The orders come from [RentOrderAPIDOCS.md](RentOrderAPIDOCS.md). Goods coming back are recorded on return challans in the Goods Inward API (see [GoodsInwardAPIDOCS.md](GoodsInwardAPIDOCS.md)).

- **Base URL:** `https://bbn-production-f421cfae.up.railway.app/api/v1/goods-outwards` - running it locally, the host is `http://localhost:8080` instead
- **Content-Type:** `application/json` (in Postman: Body → raw → **JSON**, not Text)
- **Authentication:** Required. Send `Authorization: Bearer <token>` on every request. Get the token from `POST /public/v1/auth/login` (see [AuthAPIDOCS.md](AuthAPIDOCS.md)).
- **Who can use it:** Only a logged-in `SUPER_ADMIN` or `ADMIN`. Every other role gets `403`.

## How it works

**The screen.** On the left: the order dropdown, the challan date (required), the vehicle no. and remarks. On the right: the picked order's lines with Item, Size, Ordered, Sent earlier, Remaining, a **Sending now** input, and **Left after**. Each call below feeds one part of it.

| Step | Call | What it gives / does |
|---|---|---|
| 1. Fill the order dropdown | `GET /api/v1/goods-outwards/pending-orders` | Just `id`, `uid` and `orderNo` (`SR-3`) of every order that still has something left to send |
| 2. An order is picked | `GET /api/v1/goods-outwards/orders/{ref}` | The order's lines: `lineUid`, item, size, `ordered`, `sentEarlier`, `remaining` |
| 3. Save | `POST /api/v1/goods-outwards` | `orderRef`, `challanDate`, `vehicleNo`, `remarks` and `items: [{lineUid, qty}]` — `qty` is "Sending now". Returns `201` with the challan and its new `challanNo` (`OUT-1`) |
| 4. Look back | `GET /api/v1/goods-outwards` (`?orderRef=SR-3` for one order), `GET /api/v1/goods-outwards/{ref}` | Challans, newest first, or one challan |

**Left after** is not sent or returned: the screen works it out as `remaining − sending now`.

**Which orders are in the dropdown.** Every order here is approved (an order exists only once its request is approved, see [RentOrderAPIDOCS.md](RentOrderAPIDOCS.md)). An order is listed while its lines' total `qty` is more than everything sent on challans against it. Once everything has gone out it drops off the list; if a change later raises a line above what was sent, it comes back.

**What a challan checks.**

- A line sent with `qty` `0` is **skipped** — not saved on the challan. At least one line must be above `0` (`400` otherwise). Lines you do not want to send can also simply be left out.
- A line cannot send more than its `remaining` (`ordered − sentEarlier`). Every line that asks for too much is listed in one message (`400`), and nothing is saved.
- Every `lineUid` must be a line of that order (`404` otherwise) and may appear only once (`400`).
- `challanDate` cannot be before the order's `orderDate` (`400`). It may be any later date; there is no check against today.
- `challanDate` cannot fall in a period the order has already been billed for (`400`), naming the bill: it would make that bill wrong. Delete the bill first, or date the challan outside it (see [BillAPIDOCS.md](BillAPIDOCS.md#a-billed-period-is-closed)).
- `vehicleNo` is cleaned up before it is saved: spaces at the ends removed, runs of spaces inside made one, and upper-cased — `gj 01  ab 1234` is saved as `GJ 01 AB 1234`. A blank `vehicleNo` or `remarks` is saved as `null`; `remarks` is saved with the spaces at the ends removed.

**The challan number.** Every challan gets `OUT-` followed by its database number, for example `OUT-1`. It is given by the server when the challan is saved and is **never sent**. The database keeps it unique. Challan numbers run across all orders: `OUT-1` and `OUT-2` can belong to different orders.

**Two challans at once.** While a challan is being made, its order is locked. A second challan for the same order waits for the first to finish and then sees what it sent, so two challans together can never send more than the line has — for example, both sending the last 15 road mats. Return challans (see [GoodsInwardAPIDOCS.md](GoodsInwardAPIDOCS.md)) and the approval of a change to the order take the same lock, so a change cannot be checked against what was sent while a challan is still sending more.

**No edit or delete yet.** A challan cannot be changed, cancelled or deleted once made: there is no `PUT`, `PATCH` or `DELETE` (`405`). Goods that come back are not taken off a challan; they go on a return challan (see [GoodsInwardAPIDOCS.md](GoodsInwardAPIDOCS.md)).

**Stock.** Making a challan works the stock of every item on it out again (see [StockAPIDOCS.md](StockAPIDOCS.md#how-the-figures-are-worked-out)):

| Field | Formula |
|---|---|
| `inUse` | Qty sent on challans `−` qty back on return challans ([GoodsInwardAPIDOCS.md](GoodsInwardAPIDOCS.md)) |
| `inStock` | `totalQty − inUse` |
| `reserved` | Qty on approved rent orders `−` qty sent on challans |
| `available` | `inStock − reserved` — **unchanged by sending**: what goes out leaves `inStock` and `reserved` by the same amount |

**Worked example** — a road mat with a total of 100. `SR-3` orders 40 and `SR-4` orders 10.

| Step | `totalQty` | `inStock` | `reserved` | `available` | `inUse` |
|---|---|---|---|---|---|
| Stock entered with a total of 100 | 100 | 100 | 0 | 100 | 0 |
| `SR-3` (40) and `SR-4` (10) approved | 100 | 100 | 50 | 50 | 0 |
| `OUT-1` sends 25 of `SR-3`'s 40 | 100 | 75 | 25 | 50 | 25 |
| `OUT-2` sends 15 more on `SR-3` | 100 | 60 | 10 | 50 | 40 |

After `OUT-2`, `SR-3` has sent all 40 of its road mats; the 10 still reserved are `SR-4`'s.

**Effect on rent orders.** Once anything has gone out on a line, a change to the order cannot remove that line, put another item on it, or cut its `qty` below what was sent; and an order with any challan cannot be deleted. See [Ask for a change](RentOrderAPIDOCS.md#3-ask-for-a-change-to-a-rent-order) and [Delete rent order](RentOrderAPIDOCS.md#4-delete-rent-order).

Every challan made is written to the audit log with `entityType` `Goods outward` and the challan number (`OUT-1`) as `entityName` — see [Audit log](#audit-log).

## Identifiers

| Field | Type | Example | Used by |
|---|---|---|---|
| `challanNo` | String | `"OUT-1"` | The challan number. Can be used as `{ref}` |
| `uid` | String (ULID, 26 chars) | `01K6H2A4B6C8D0E2F4G6H8J0KM` | The challan's uid. Can be used as `{ref}` |
| `orderNo` / `orderUid` | String | `"SR-3"` / `01K6G1A2B3C4D5E6F7G8H9J0KM` | The rent order. Either can be sent as `orderRef` or used in `/orders/{ref}` |
| `lineUid` | String (ULID, 26 chars) | `01K6G1A3C5D7E9F1G3H5J7K9MN` | A rent order line (`items[].uid` of the rent order). Sent as `items[].lineUid` on a challan |
| `items[].uid` (challan) | String (ULID, 26 chars) | `01K6H2A5B7C9D1E3F5G7H9J1KN` | The challan line's own uid (not used in any URL) |

All are generated by the server.

**`{ref}` for an order** (`/orders/{ref}`, `orderRef`) takes the order number or the order's uid. The number is matched ignoring case (`SR-3`, `sr-3`). Something that starts with `SR-` but is not followed by a number above 0 (for example `SR-abc`) is looked up as a uid.

**`{ref}` for a challan** (`/{ref}`) takes the challan number or the challan's uid. Anything that starts with `OUT-` in any case (`OUT-1`, `ch-1`) is looked up as a challan number; anything else as a uid, which must be sent exactly as returned.

## Endpoints

| # | Method | Path | Purpose |
|---|---|---|---|
| 1 | GET | `/api/v1/goods-outwards/pending-orders` | Orders with something left to send, for the dropdown |
| 2 | GET | `/api/v1/goods-outwards/orders/{ref}` | One order's lines: ordered, sent earlier, remaining |
| 3 | POST | `/api/v1/goods-outwards` | Make a challan |
| 4 | GET | `/api/v1/goods-outwards` | Get all challans, newest first; `?orderRef=` for one order |
| 5 | GET | `/api/v1/goods-outwards/{ref}` | Get one challan |

---

## Challan object (response)

Making, listing and reading challans return them in this shape.

```json
{
  "challanNo": "OUT-1",
  "uid": "01K6H2A4B6C8D0E2F4G6H8J0KM",
  "orderNo": "SR-3",
  "orderUid": "01K6G1A2B3C4D5E6F7G8H9J0KM",
  "customer": "Jaipur Rugs Co",
  "customerUid": "01K6C6K7M8N9P0QRSTVWXYZABC",
  "challanDate": "2026-11-28",
  "vehicleNo": "GJ 01 AB 1234",
  "remarks": "Deliver to hall B gate",
  "totalQty": 85.000,
  "items": [
    {
      "uid": "01K6H2A5B7C9D1E3F5G7H9J1KN",
      "lineUid": "01K6G1A3C5D7E9F1G3H5J7K9MN",
      "item": "Road Mat 3x1",
      "itemUid": "01K6C7T3VWXYZABCDEFGHJKMNP",
      "size": "3x1 m",
      "qty": 25.000
    },
    {
      "uid": "01K6H2A5B7C9D1E3F5G7H9J1KP",
      "lineUid": "01K6G1A3C5D7E9F1G3H5J7K9MP",
      "item": "Wooden Plank 8 ft",
      "itemUid": "01K6C7V4WXYZABCDEFGHJKMNPQ",
      "size": "8 ft",
      "qty": 60.000
    }
  ],
  "createdBy": "Super Admin",
  "createdDate": "2026-11-28T09:30:00"
}
```

`OUT-1` sends 25 of the 40 road mats and all 60 planks on `SR-3`: 25 + 60 = 85. The rug line was sent as `0`, so it is not on the challan.

| Field | Type | Description |
|---|---|---|
| `challanNo` | String | Challan number, `OUT-` plus the database number. Given by the server, unique |
| `uid` | String | Unique public id of the challan |
| `orderNo` | String | The rent order it was sent against, e.g. `SR-3` |
| `orderUid` | String | `uid` of that order |
| `customer` | String | Name of the order's customer |
| `customerUid` | String | `uid` of that customer |
| `challanDate` | Date | Date of the challan |
| `vehicleNo` | String / null | Vehicle number as saved (trimmed, single spaces, upper case); `null` if none |
| `remarks` | String / null | Remarks; `null` if none |
| `totalQty` | Number | Sum of `items[].qty` |
| `items` | Array | The lines sent, in the order they were sent. Never empty; lines sent as `0` are not here |
| `items[].uid` | String | Unique public id of this challan line |
| `items[].lineUid` | String | The rent order line it was sent against |
| `items[].item` | String | Name of the item |
| `items[].itemUid` | String | `uid` of that item |
| `items[].size` | String / null | Name of the item's size; `null` if the item has none |
| `items[].qty` | Number | Quantity sent on this challan (3 decimal places) |
| `createdBy` | String / null | Name of the user who made the challan |
| `createdDate` | DateTime | When the challan was made |

`qty` is stored with 3 decimal places, so a challan read back shows `25.000` even if you sent `25`. The response to the POST itself shows the quantities as you sent them.

---

## 1. Get orders with something to send

The order dropdown. Only `id`, `uid` and `orderNo` — the lines come from [Get an order's lines](#2-get-an-orders-lines) once one is picked. Oldest order first.

**Request**

```
GET /api/v1/goods-outwards/pending-orders
```

**Success: `200 OK`**

```json
[
  {
    "id": 1,
    "uid": "01K6D2A4B6C8D0E2F4G6H8J0KM",
    "orderNo": "SR-1"
  },
  {
    "id": 2,
    "uid": "01K6D4C6D8E0F2G4H6J8K0M2NP",
    "orderNo": "SR-2"
  },
  {
    "id": 3,
    "uid": "01K6G1A2B3C4D5E6F7G8H9J0KM",
    "orderNo": "SR-3"
  },
  {
    "id": 4,
    "uid": "01K6G1B3C4D5E6F7G8H9J0KMNP",
    "orderNo": "SR-4"
  }
]
```

| Field | Type | Description |
|---|---|---|
| `id` | Number | Database id of the order (the number in `orderNo`) |
| `uid` | String | `uid` of the order |
| `orderNo` | String | Order number, e.g. `SR-3` — show this in the dropdown |

The list only compares what was ordered with what went out on challans; it does not look at return dates. So `SR-2` is listed even though its return date is filled in, because nothing has been sent on a challan against it. `SR-3` is still listed after `OUT-1` because 15 road mats and 5 rugs are left; after `OUT-2` sends them it drops off.

Returns `[]` when every order has sent everything, or there are no orders.

The list is worked out from the order totals: an order is listed while the sum of its lines' `qty` is more than the sum sent on its challans. Since no line can send more than its own `qty`, that is the same as "at least one line has something remaining".

**Errors**

| Status | When | `message` |
|---|---|---|
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |

---

## 2. Get an order's lines

Every line of one order, with what was ordered, what went out on earlier challans and what is still to go — the right-hand side of the screen. Works for any order, including one with nothing left (every `remaining` is then `0`).

**Request** - by order number or by uid

```
GET /api/v1/goods-outwards/orders/SR-3
GET /api/v1/goods-outwards/orders/01K6G1A2B3C4D5E6F7G8H9J0KM
```

**Success: `200 OK`** — `SR-3` after `OUT-1`:

```json
{
  "orderNo": "SR-3",
  "orderUid": "01K6G1A2B3C4D5E6F7G8H9J0KM",
  "customer": "Jaipur Rugs Co",
  "customerUid": "01K6C6K7M8N9P0QRSTVWXYZABC",
  "orderDate": "2026-11-27",
  "remaining": 20.000,
  "items": [
    {
      "lineUid": "01K6G1A3C5D7E9F1G3H5J7K9MN",
      "item": "Road Mat 3x1",
      "itemUid": "01K6C7T3VWXYZABCDEFGHJKMNP",
      "size": "3x1 m",
      "sizeUid": "01K6C5K8M9N0PQRSTVWXYZABCD",
      "ordered": 40.000,
      "sentEarlier": 25.000,
      "remaining": 15.000
    },
    {
      "lineUid": "01K6G1A3C5D7E9F1G3H5J7K9MP",
      "item": "Wooden Plank 8 ft",
      "itemUid": "01K6C7V4WXYZABCDEFGHJKMNPQ",
      "size": "8 ft",
      "sizeUid": "01K6C5M9N0PQRSTVWXYZABCDEF",
      "ordered": 60.000,
      "sentEarlier": 60.000,
      "remaining": 0.000
    },
    {
      "lineUid": "01K6G1A3C5D7E9F1G3H5J7K9MQ",
      "item": "Durrie Floor Rug 10x14",
      "itemUid": "01K6C7R1STVWXYZABCDEFGHJKM",
      "size": "10x14 ft",
      "sizeUid": "01K6C5J7K8M9N0PQRSTVWXYZAB",
      "ordered": 5.000,
      "sentEarlier": 0,
      "remaining": 5.000
    }
  ]
}
```

15 road mats + 0 planks + 5 rugs = 20 left on the order. On the screen, typing 15 and 5 as "Sending now" makes every "Left after" `0`.

| Field | Type | Description |
|---|---|---|
| `orderNo` | String | Order number, e.g. `SR-3` |
| `orderUid` | String | `uid` of the order |
| `customer` | String | Name of the customer |
| `customerUid` | String | `uid` of that customer |
| `orderDate` | Date | The order's date; `challanDate` cannot be before it |
| `remaining` | Number | Sum of every line's `remaining` |
| `items` | Array | Every line of the order, in the order's line order |
| `items[].lineUid` | String | The order line's uid — send it back as `items[].lineUid` on the challan |
| `items[].item` | String | Name of the item |
| `items[].itemUid` | String | `uid` of that item |
| `items[].size` | String / null | Name of the item's size; `null` if none |
| `items[].sizeUid` | String / null | `uid` of that size |
| `items[].ordered` | Number | The line's `qty` on the order |
| `items[].sentEarlier` | Number | Sum of this line's `qty` on every challan so far; `0` if nothing went out yet |
| `items[].remaining` | Number | `ordered − sentEarlier`: the most a challan can send on this line now |

**Errors**

| Status | When | `message` |
|---|---|---|
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No order with this order number | `Rent order not found with orderNo: SR-99` |
| 404 | No order with this uid | `Rent order not found with uid: NOPE123` |

The message repeats `{ref}` exactly as you sent it.

---

## 3. Make a challan

Saves one challan with what is sent now. The order is locked while it is made, the stock of every item sent is worked out again, and the new challan is returned with its number.

**Request**

```
POST /api/v1/goods-outwards
```

```json
{
  "orderRef": "SR-3",
  "challanDate": "2026-11-28",
  "vehicleNo": "gj 01  ab 1234",
  "remarks": "Deliver to hall B gate",
  "items": [
    {
      "lineUid": "01K6G1A3C5D7E9F1G3H5J7K9MN",
      "qty": 25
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
| `challanDate` | Yes | A date like `2026-11-28`. Not before the order's `orderDate` |
| `vehicleNo` | No | Max 20 characters as sent (before the spaces are cleaned up). Saved trimmed, with single spaces, upper-cased; blank is saved as `null` |
| `remarks` | No | Max 500 characters. Saved trimmed; blank is saved as `null` |
| `items` | Yes | At least one line |
| `items[].lineUid` | Yes | `items[].lineUid` from [Get an order's lines](#2-get-an-orders-lines): a line of this order, at most once. Not blank. Max 64 characters |
| `items[].qty` | Yes | "Sending now". `0` or more; `0` skips the line. Up to 9 digits before the decimal point and 3 after. Not more than the line's `remaining`. At least one line must be above `0` |

There is no `challanNo` to send; the server gives it.

**Success: `201 Created`**

```json
{
  "challanNo": "OUT-1",
  "uid": "01K6H2A4B6C8D0E2F4G6H8J0KM",
  "orderNo": "SR-3",
  "orderUid": "01K6G1A2B3C4D5E6F7G8H9J0KM",
  "customer": "Jaipur Rugs Co",
  "customerUid": "01K6C6K7M8N9P0QRSTVWXYZABC",
  "challanDate": "2026-11-28",
  "vehicleNo": "GJ 01 AB 1234",
  "remarks": "Deliver to hall B gate",
  "totalQty": 85,
  "items": [
    {
      "uid": "01K6H2A5B7C9D1E3F5G7H9J1KN",
      "lineUid": "01K6G1A3C5D7E9F1G3H5J7K9MN",
      "item": "Road Mat 3x1",
      "itemUid": "01K6C7T3VWXYZABCDEFGHJKMNP",
      "size": "3x1 m",
      "qty": 25
    },
    {
      "uid": "01K6H2A5B7C9D1E3F5G7H9J1KP",
      "lineUid": "01K6G1A3C5D7E9F1G3H5J7K9MP",
      "item": "Wooden Plank 8 ft",
      "itemUid": "01K6C7V4WXYZABCDEFGHJKMNPQ",
      "size": "8 ft",
      "qty": 60
    }
  ],
  "createdBy": "Super Admin",
  "createdDate": "2026-11-28T09:30:00"
}
```

The rug line was sent as `0` and is skipped. Afterwards the road mat's stock shows `inUse` 25, `inStock` 75, `reserved` 25 and `available` 50 (see the [worked example](#how-it-works)).

The next challan on `SR-3`, `OUT-2` on 2026-11-29, sends the rest — 15 road mats and 5 rugs:

```json
{
  "orderRef": "SR-3",
  "challanDate": "2026-11-29",
  "vehicleNo": "GJ 01 AB 1234",
  "items": [
    { "lineUid": "01K6G1A3C5D7E9F1G3H5J7K9MN", "qty": 15 },
    { "lineUid": "01K6G1A3C5D7E9F1G3H5J7K9MQ", "qty": 5 }
  ]
}
```

It returns `OUT-2` with `totalQty` 20. Every line of `SR-3` now has `remaining` `0`, so `SR-3` leaves the [pending orders](#1-get-orders-with-something-to-send).

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | A required field missing, or any field invalid | `Validation failed` (details in `errors`, for example `"challanDate": "must not be null"`, `"items": "must not be empty"`, `"orderRef": "must not be blank"`, `"items[0].qty": "must be greater than or equal to 0"`, `"items[0].qty": "numeric value out of bounds (<9 digits>.<3 digits> expected)"`, `"vehicleNo": "size must be between 0 and 20"`) |
| 400 | Invalid JSON, `qty` not a number, or a date not like `2026-11-28` | `Malformed request body` |
| 400 | `challanDate` is before the order date | `challanDate 2026-11-26 is before the order date 2026-11-27 of SR-3` |
| 400 | The same `lineUid` on two lines | `Line 01K6G1A3C5D7E9F1G3H5J7K9MN is sent twice` |
| 400 | One or more lines send more than they have remaining | `Cannot send more than is remaining: Road Mat 3x1: sending 20 but only 15.000 is remaining; Durrie Floor Rug 10x14: sending 6 but only 5.000 is remaining` |
| 400 | Every line is `0` | `Nothing to send: give a quantity above 0 on at least one line` |
| 400 | An item sent has no stock entered (only if its stock row was removed; normally impossible, as approval needs stock and stock with anything reserved cannot be deleted) | `Not enough stock: Road Mat 3x1 has no stock entered` |
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No order with this `orderRef` | `Rent order not found with orderNo: SR-99` / `Rent order not found with uid: NOPE123` |
| 404 | A `lineUid` that is not a line of this order | `Line of SR-3 not found with uid: NOPE123` |
| 415 | Body not sent as JSON | `Content-Type text/plain is not supported by this API` |

The checks run in this order: the order, the date, then the lines one by one. A line sent twice or not on the order stops the check at once, even on a line sent as `0`. Lines that send too much are all collected and reported together, separated by `; `, in the order you sent them. In that message the quantity asked for is shown as you sent it and the remaining with 3 decimal places. Whenever a challan is refused, nothing is saved and the stock does not move.

---

## 4. Get all challans

Returns every challan, newest first, each with all its lines.

**Request**

```
GET /api/v1/goods-outwards
GET /api/v1/goods-outwards?orderRef=SR-3
```

| Parameter | Type | Default | Description |
|---|---|---|---|
| `orderRef` | String | any | Only the challans of this order: its order number (any case) or uid. Blank is the same as leaving it out |

**Success: `200 OK`** - an array of [challan objects](#challan-object-response), newest first. `?orderRef=SR-3`:

```json
[
  {
    "challanNo": "OUT-2",
    "uid": "01K6H3B5C7D9E1F3G5H7J9K1MN",
    "orderNo": "SR-3",
    "orderUid": "01K6G1A2B3C4D5E6F7G8H9J0KM",
    "customer": "Jaipur Rugs Co",
    "customerUid": "01K6C6K7M8N9P0QRSTVWXYZABC",
    "challanDate": "2026-11-29",
    "vehicleNo": "GJ 01 AB 1234",
    "remarks": null,
    "totalQty": 20.000,
    "items": [
      {
        "uid": "01K6H3B6C8D0E2F4G6H8J0K2MP",
        "lineUid": "01K6G1A3C5D7E9F1G3H5J7K9MN",
        "item": "Road Mat 3x1",
        "itemUid": "01K6C7T3VWXYZABCDEFGHJKMNP",
        "size": "3x1 m",
        "qty": 15.000
      },
      {
        "uid": "01K6H3B6C8D0E2F4G6H8J0K2MQ",
        "lineUid": "01K6G1A3C5D7E9F1G3H5J7K9MQ",
        "item": "Durrie Floor Rug 10x14",
        "itemUid": "01K6C7R1STVWXYZABCDEFGHJKM",
        "size": "10x14 ft",
        "qty": 5.000
      }
    ],
    "createdBy": "Super Admin",
    "createdDate": "2026-11-29T10:05:00"
  },
  {
    "challanNo": "OUT-1",
    "uid": "01K6H2A4B6C8D0E2F4G6H8J0KM",
    "orderNo": "SR-3",
    "orderUid": "01K6G1A2B3C4D5E6F7G8H9J0KM",
    "customer": "Jaipur Rugs Co",
    "customerUid": "01K6C6K7M8N9P0QRSTVWXYZABC",
    "challanDate": "2026-11-28",
    "vehicleNo": "GJ 01 AB 1234",
    "remarks": "Deliver to hall B gate",
    "totalQty": 85.000,
    "items": [
      {
        "uid": "01K6H2A5B7C9D1E3F5G7H9J1KN",
        "lineUid": "01K6G1A3C5D7E9F1G3H5J7K9MN",
        "item": "Road Mat 3x1",
        "itemUid": "01K6C7T3VWXYZABCDEFGHJKMNP",
        "size": "3x1 m",
        "qty": 25.000
      },
      {
        "uid": "01K6H2A5B7C9D1E3F5G7H9J1KP",
        "lineUid": "01K6G1A3C5D7E9F1G3H5J7K9MP",
        "item": "Wooden Plank 8 ft",
        "itemUid": "01K6C7V4WXYZABCDEFGHJKMNPQ",
        "size": "8 ft",
        "qty": 60.000
      }
    ],
    "createdBy": "Super Admin",
    "createdDate": "2026-11-28T09:30:00"
  }
]
```

Road mats sent on `SR-3`: 25 + 15 = 40, all of the line.

Returns `[]` when there are no challans, or the order has none.

**Errors**

| Status | When | `message` |
|---|---|---|
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No order with this `orderRef` | `Rent order not found with orderNo: SR-99` / `Rent order not found with uid: NOPE123` |

---

## 5. Get one challan

**Request** - by challan number or by uid

```
GET /api/v1/goods-outwards/OUT-1
GET /api/v1/goods-outwards/ch-1
GET /api/v1/goods-outwards/01K6H2A4B6C8D0E2F4G6H8J0KM
```

**Success: `200 OK`** - returns the [challan object](#challan-object-response).

**Errors**

| Status | When | `message` |
|---|---|---|
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No challan with this number (anything starting with `OUT-`) | `Goods outward not found with challanNo: OUT-99` |
| 404 | No challan with this uid | `Goods outward not found with uid: NOPE123` |

The message repeats `{ref}` exactly as you sent it. Unlike order numbers, something that starts with `OUT-` but is not a real number (for example `OUT-abc`) is still looked up as a challan number, so it gives `Goods outward not found with challanNo: OUT-abc`.

---

## Audit log

Every entry has `entityType` `Goods outward`, the challan's `uid` as `entityUid` and its challan number (`OUT-1`) as `entityName`. The user shown is whoever made the challan.

| Call | `action` | `changes` |
|---|---|---|
| Make a challan | `CREATE` | Empty |

Only making a challan is logged — there is no edit or delete to log. The stock recalculation that follows writes no `Stock` entry.

Look up a challan's entry with `GET /api/v1/audit-logs?entityUid=01K6H2A4B6C8D0E2F4G6H8J0KM`, or all challans with `GET /api/v1/audit-logs?entityType=Goods%20outward` (the space sent as `%20`; Postman does this for you).

---

## Common errors (all APIs)

| Status | When | `message` |
|---|---|---|
| 401 | Token missing, invalid or expired | `Authentication token is missing` / `Invalid or expired token` |
| 404 | Wrong URL, for example a typo in the path | `No API found for path: /api/v1/...` |
| 405 | Wrong HTTP method for the URL, for example `DELETE` or `PUT` on a challan (a challan cannot be changed or deleted) | `DELETE method is not supported for this API` |
| 409 | The database rejected the save because of a duplicate unique value (rare) | `Request conflicts with existing data` |
| 500 | Unexpected server error. Details are written to the server log, not returned | `Something went wrong` |

Errors use the same format as the other APIs: `status`, `message`, `errors` and `timestamp` (see [UserMasterAPIDOCS.md](UserMasterAPIDOCS.md#error-response-format)).
