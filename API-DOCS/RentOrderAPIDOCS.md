# Rent Order API

Shows approved rent orders: items a customer takes on rent, each order with one or more lines. List and read orders, ask for a change to one, and (admins only) delete one.

Orders are **not created or edited here**. A new order, and every change to an order, is first a request that waits for approval (see [RentOrderRequestAPIDOCS.md](RentOrderRequestAPIDOCS.md)). Only when an `ADMIN` or `SUPER_ADMIN` approves the request does it become an order here, or change the order here.

- **Base URL:** `https://erp-production-2e6f.up.railway.app/api/v1/rent-orders` - running it locally, the host is `http://localhost:8080` instead
- **Content-Type:** `application/json` (in Postman: Body → raw → **JSON**, not Text)
- **Authentication:** Required. Send `Authorization: Bearer <token>` on every request. Get the token from `POST /public/v1/auth/login` (see [AuthAPIDOCS.md](AuthAPIDOCS.md)).
- **Who can use it:** Any logged-in user can list and read orders and ask for a change. Only a `SUPER_ADMIN` or `ADMIN` can delete an order; every other role gets `403` there.

## How it works

A rent order belongs to one customer and has an estimated number of days, an order date, a return date and its **lines**. Each line is one item, with a quantity, a rate per day, its own number of days and its own return date.

**Every order here is approved.** An order only appears here once the request for it has been approved, so `isApproved` is always `true`. `approvedBy`, `approvedByUid` and `approvedAt` say who approved the version of the order you see, and when. Each approved change moves them on: after a change is approved they show that change's approver and time, not the first approval. The full history of an order is its requests: `GET /api/v1/rent-order-requests` (see [RentOrderRequestAPIDOCS.md](RentOrderRequestAPIDOCS.md)).

**The order number.** Every order is known by its order number: `SR-` followed by its database number, for example `SR-1`. This is what the response gives as `id` — the bare number is never returned. There is no separate counter, so numbers can have gaps when an order is deleted. The number is given when the order is approved, not when it is requested; requests have their own numbers (`RQ-1`).

**`{ref}` in a path** takes either the order's `uid` or its order number. The order number is matched ignoring case, so `/api/v1/rent-orders/SR-1`, `/api/v1/rent-orders/sr-1` and `/api/v1/rent-orders/01K6D2A4B6C8D0E2F4G6H8J0KM` all reach the same order. The uid must be sent exactly as returned.

**Links.** The customer and each line's item come from:

| Field | Comes from |
|---|---|
| `customerUid` | [CustomerMasterAPIDOCS.md](CustomerMasterAPIDOCS.md) - `GET /api/v1/customers` |
| `items[].itemUid` | [ItemMasterAPIDOCS.md](ItemMasterAPIDOCS.md) - `GET /api/v1/items` |

Responses give both the name and the uid, so an order can be shown without a second call. Renaming the customer or an item changes what every order shows. A switched-off customer or item (`"status": false`) stays on the orders it is already on, but cannot be newly put on an order or a line. A customer or an item that is on any rent order or any rent order request **cannot be deleted** (`400`); switch it off instead.

**What a line takes from elsewhere.** When a request is raised, only `itemUid` and `qty` are required on a line. What is left out is filled in from:

| Field | When left out |
|---|---|
| `ratePerDay` | The item's `defaultRate`. If the item has no default rate, `ratePerDay` must be sent (`400` otherwise) |
| `estimatedDays` | The order's `estimatedDays` |
| `returnDate` | The order's `returnDate` (often still empty) |

These are filled in when the request is raised (or replaced), and the order gets exactly what the approved request holds. The full rules for the request body are in [RentOrderRequestAPIDOCS.md](RentOrderRequestAPIDOCS.md#request-body).

**The amount** of a line is never sent. It is always `qty × ratePerDay × estimatedDays`, rounded to 2 decimal places, so it can never disagree with them. The order's `totalAmount` is the sum of its lines' amounts.

**Dates** are returned as `YYYY-MM-DD`, for example `2026-11-25`. `returnDate` is optional, on the order and on each line, and is usually filled in later, with a change request, when the goods come back. No return date, on the order or on any line, is before the order date.

**Every order has at least one line.** A request must have at least one line, so an approved order always does too. The same item may be on more than one line of an order. The lines are listed in the order they were added; a line kept by a change keeps its place and its `uid`.

**Goods sent out lock what was sent.** Goods go out against an order on goods outward challans (see [GoodsOutwardAPIDOCS.md](GoodsOutwardAPIDOCS.md)). Once anything has gone out on a line, a change to the order cannot remove that line, cannot put another item on it, and cannot cut its `qty` below what was sent (`400`) — even if some of it has since come back on a return challan (see [GoodsInwardAPIDOCS.md](GoodsInwardAPIDOCS.md)). This is checked when the change is asked for, when it is replaced, and again when it is approved, since more may have gone out while it waited. Raising the line's `qty` above what was sent is fine — the order then has something left to send again and comes back into the challan screen's order list. Lines with nothing sent can be changed or removed as before. An order with any challan **cannot be deleted** (`400`).

**Deleting an order** deletes its lines with it. Its requests are kept as history, but stop pointing at it: their `orderNo` and `orderUid` become `null`, and their lines' `lineUid` too. The stock the order reserved is freed: `reserved` and `available` of its items are worked out again (see [StockAPIDOCS.md](StockAPIDOCS.md)).

Every approval and delete is written to the audit log with `entityType` `Rent order` and the order number (`SR-1`) as `entityName` (see [AuditLogAPIDOCS.md](AuditLogAPIDOCS.md) and [Audit log](#audit-log)).

## Identifiers

| Field | Type | Example | Used by |
|---|---|---|---|
| `id` | String | `"SR-1"` | The order number. Can be used as `{ref}` |
| `uid` | String (ULID, 26 chars) | `01K6D2A4B6C8D0E2F4G6H8J0KM` | The order's uid. Can be used as `{ref}` |
| `items[].uid` | String (ULID, 26 chars) | `01K6D2A5B7C9D1E3F5G7H9J1KN` | A line's uid: sent as `lineUid` in a change request to keep that line |

All are generated by the server.

## Endpoints

| # | Method | Path | Purpose |
|---|---|---|---|
| 1 | GET | `/api/v1/rent-orders` | Get all orders |
| 2 | GET | `/api/v1/rent-orders/{ref}` | Get one order |
| 3 | POST | `/api/v1/rent-orders/{ref}/change-requests` | Ask for a change to an order |
| 4 | DELETE | `/api/v1/rent-orders/{ref}` | Delete an order and its lines (admins only) |

To ask for a **new** order, use `POST /api/v1/rent-order-requests` (see [RentOrderRequestAPIDOCS.md](RentOrderRequestAPIDOCS.md#1-request-a-new-order)).

---

## Rent order object (response)

The GET calls return orders in this shape. Asking for a change returns a [request](RentOrderRequestAPIDOCS.md#rent-order-request-object-response); DELETE returns a message.

```json
{
  "id": "SR-1",
  "uid": "01K6D2A4B6C8D0E2F4G6H8J0KM",
  "customer": "Jaipur Rugs Co",
  "customerUid": "01K6C6K7M8N9P0QRSTVWXYZABC",
  "estimatedDays": 3,
  "orderDate": "2026-11-25",
  "returnDate": null,
  "totalAmount": 19000.00,
  "isApproved": true,
  "approvedBy": "Super Admin",
  "approvedByUid": "01K5B8Z3Q4M7X9V2N6T8R1C0DE",
  "approvedAt": "2026-11-25T11:00:00",
  "items": [
    {
      "uid": "01K6D2A5B7C9D1E3F5G7H9J1KN",
      "item": "Shamiana Tent 20x40",
      "itemUid": "01K6C7Q0RSTVWXYZABCDEFGHJK",
      "qty": 2.000,
      "ratePerDay": 1500.00,
      "amount": 9000.00,
      "estimatedDays": 3,
      "returnDate": null
    },
    {
      "uid": "01K6D2A5B7C9D1E3F5G7H9J1KP",
      "item": "Durrie Floor Rug 10x14",
      "itemUid": "01K6C7R1STVWXYZABCDEFGHJKM",
      "qty": 10.000,
      "ratePerDay": 200.00,
      "amount": 10000.00,
      "estimatedDays": 5,
      "returnDate": null
    }
  ],
  "createdDate": "2026-11-25T11:00:00",
  "lastModifiedDate": null
}
```

Here the tent line took the item's default rate (`1500.00`) and the order's 3 days: 2 × 1500.00 × 3 = 9000.00. The rug line was sent with its own rate and 5 days: 10 × 200.00 × 5 = 10000.00. The total is 9000.00 + 10000.00 = 19000.00.

| Field | Type | Description |
|---|---|---|
| `id` | String | Order number, `SR-` plus the database number |
| `uid` | String | Unique public id of the order |
| `customer` | String | Name of the customer |
| `customerUid` | String | `uid` of that customer |
| `estimatedDays` | Number | Days the goods are expected to be out |
| `orderDate` | Date | Date of the order |
| `returnDate` | Date / null | When the goods came back; `null` until set |
| `totalAmount` | Number | Sum of every line's `amount` |
| `isApproved` | Boolean | Always `true`: an order only exists here once approved |
| `approvedBy` | String | Name of the user who approved the version shown |
| `approvedByUid` | String | `uid` of that user |
| `approvedAt` | DateTime | When the version shown was approved; moves on with each approved change |
| `items` | Array | The lines, in the order they were added. Never empty |
| `items[].uid` | String | Unique public id of the line; send it as `lineUid` in a change request to keep this line |
| `items[].item` | String | Name of the item |
| `items[].itemUid` | String | `uid` of that item |
| `items[].qty` | Number | Quantity (3 decimal places) |
| `items[].ratePerDay` | Number | Rent for one unit for one day (2 decimal places) |
| `items[].amount` | Number | `qty × ratePerDay × estimatedDays`, 2 decimal places |
| `items[].estimatedDays` | Number | Days for this line |
| `items[].returnDate` | Date / null | When this line came back; `null` until set |
| `createdDate` | DateTime | When the order was created, which is when its first request was approved |
| `lastModifiedDate` | DateTime / null | When an approved change last rewrote the order; `null` if never changed |

`qty` is stored with 3 decimal places and `ratePerDay` with 2, so an order shows `2.000` and `200.00` even if the request sent `2` and `200`. `amount` and `totalAmount` always have 2 decimal places.

---

## 1. Get all rent orders

Returns every approved rent order, each with all its lines. Orders waiting for approval are not here; see `GET /api/v1/rent-order-requests?status=PENDING`.

**Request**

```
GET /api/v1/rent-orders
```

**Success: `200 OK`**

```json
[
  {
    "id": "SR-1",
    "uid": "01K6D2A4B6C8D0E2F4G6H8J0KM",
    "customer": "Jaipur Rugs Co",
    "customerUid": "01K6C6K7M8N9P0QRSTVWXYZABC",
    "estimatedDays": 3,
    "orderDate": "2026-11-25",
    "returnDate": null,
    "totalAmount": 19000.00,
    "isApproved": true,
    "approvedBy": "Super Admin",
    "approvedByUid": "01K5B8Z3Q4M7X9V2N6T8R1C0DE",
    "approvedAt": "2026-11-25T11:00:00",
    "items": [
      {
        "uid": "01K6D2A5B7C9D1E3F5G7H9J1KN",
        "item": "Shamiana Tent 20x40",
        "itemUid": "01K6C7Q0RSTVWXYZABCDEFGHJK",
        "qty": 2.000,
        "ratePerDay": 1500.00,
        "amount": 9000.00,
        "estimatedDays": 3,
        "returnDate": null
      },
      {
        "uid": "01K6D2A5B7C9D1E3F5G7H9J1KP",
        "item": "Durrie Floor Rug 10x14",
        "itemUid": "01K6C7R1STVWXYZABCDEFGHJKM",
        "qty": 10.000,
        "ratePerDay": 200.00,
        "amount": 10000.00,
        "estimatedDays": 5,
        "returnDate": null
      }
    ],
    "createdDate": "2026-11-25T11:00:00",
    "lastModifiedDate": null
  },
  {
    "id": "SR-2",
    "uid": "01K6D4C6D8E0F2G4H6J8K0M2NP",
    "customer": "Panipat Home Textiles",
    "customerUid": "01K6C6M8N9P0QRSTVWXYZABCDE",
    "estimatedDays": 2,
    "orderDate": "2026-11-20",
    "returnDate": "2026-11-22",
    "totalAmount": 1250.00,
    "isApproved": true,
    "approvedBy": "Super Admin",
    "approvedByUid": "01K5B8Z3Q4M7X9V2N6T8R1C0DE",
    "approvedAt": "2026-11-22T18:40:00",
    "items": [
      {
        "uid": "01K6D4C7D9E1F3G5H7J9K1M3NQ",
        "item": "Durrie Floor Rug 10x14",
        "itemUid": "01K6C7R1STVWXYZABCDEFGHJKM",
        "qty": 2.500,
        "ratePerDay": 250.00,
        "amount": 1250.00,
        "estimatedDays": 2,
        "returnDate": "2026-11-22"
      }
    ],
    "createdDate": "2026-11-20T09:15:00",
    "lastModifiedDate": "2026-11-22T18:40:00"
  }
]
```

`SR-2` was approved on 2026-11-20 and changed later (its return date filled in); that change was approved on 2026-11-22 at 18:40, so `approvedAt` and `lastModifiedDate` show that time.

Returns `[]` when no rent order has been approved yet.

**Errors** - only the [common errors](#common-errors-all-apis).

---

## 2. Get one rent order

**Request** - by order number or by uid

```
GET /api/v1/rent-orders/SR-1
GET /api/v1/rent-orders/01K6D2A4B6C8D0E2F4G6H8J0KM
```

**Success: `200 OK`** - returns the [rent order object](#rent-order-object-response).

**Errors**

| Status | When | `message` |
|---|---|---|
| 404 | No order with this order number | `Rent order not found with orderNo: SR-99` |
| 404 | No order with this uid | `Rent order not found with uid: NOPE123` |

The message repeats `{ref}` exactly as you sent it. Something that starts with `SR-` but is not followed by a number above 0 (for example `SR-abc`) is looked up as a uid.

---

## 3. Ask for a change to a rent order

Raises a request to change an approved order. **The order is not touched** until an admin approves the request; until then `GET /api/v1/rent-orders/SR-1` shows it as it was. Only one change per order can wait at a time.

Send the **whole order as it should be afterwards** — header and every line — in the same body as a new order request, with `lineUid` on each line that keeps an approved line. A line with `lineUid` rewrites that approved line in place (it keeps its `uid`); a line without one is added; an approved line left out is removed when the request is approved. See [How an UPDATE request works](RentOrderRequestAPIDOCS.md#how-an-update-request-works) for the details and the body rules.

**Request**

```
POST /api/v1/rent-orders/SR-1/change-requests
```

```json
{
  "customerUid": "01K6C6K7M8N9P0QRSTVWXYZABC",
  "estimatedDays": 3,
  "orderDate": "2026-11-25",
  "items": [
    {
      "lineUid": "01K6D2A5B7C9D1E3F5G7H9J1KN",
      "itemUid": "01K6C7Q0RSTVWXYZABCDEFGHJK",
      "qty": 3,
      "ratePerDay": 1500.00
    },
    {
      "lineUid": "01K6D2A5B7C9D1E3F5G7H9J1KP",
      "itemUid": "01K6C7R1STVWXYZABCDEFGHJKM",
      "qty": 10,
      "ratePerDay": 200.00,
      "estimatedDays": 5
    },
    {
      "itemUid": "01K6C7S2TVWXYZABCDEFGHJKMN",
      "qty": 50
    }
  ]
}
```

This asks for the tent line to go from 2 to 3 pieces, keeps the rug line as it is, and adds 50 banquet chairs.

**Success: `201 Created`** - returns the new request, with `requestType` `UPDATE`, `status` `PENDING` and this order's number in `orderNo`. See the [rent order request object](RentOrderRequestAPIDOCS.md#rent-order-request-object-response) for the shape, and [Get one request](RentOrderRequestAPIDOCS.md#3-get-one-request) for this exact request as an approver sees it.

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | A change to this order is already waiting | `A change to SR-1 is already waiting for approval; change that request instead of raising another` |
| 400 | A line sends the same `lineUid` as another | `Line 01K6D2A5B7C9D1E3F5G7H9J1KN is sent twice` |
| 400 | The change would undo goods already sent out — a line with goods out left out, given another item, or cut below what was sent | `Goods already sent out on SR-3: Road Mat 3x1 cannot be cut to 20: 25.000 has already gone out` (see [Goods already sent out](RentOrderRequestAPIDOCS.md#goods-already-sent-out)) |
| 400 | Any rule of the request body broken | See [request body errors](RentOrderRequestAPIDOCS.md#request-body) |
| 404 | No order with this `{ref}` | `Rent order not found with orderNo: SR-99` / `Rent order not found with uid: NOPE123` |
| 404 | A `lineUid` is not a line of this order | `Line of SR-1 not found with uid: NOPE123` |

---

## 4. Delete rent order

Permanently deletes an order **and all its lines**. `SUPER_ADMIN` and `ADMIN` only.

Refused while a change to the order is waiting for approval: approve, reject or cancel that request first. Also refused once any goods outward challan has been made against the order (see [GoodsOutwardAPIDOCS.md](GoodsOutwardAPIDOCS.md)) — challans cannot be deleted yet, so such an order cannot be deleted at all. The order's requests are kept as history but stop pointing at it (`orderNo`, `orderUid` and every `lineUid` become `null`). Because the requests still name the customer and the items, those still cannot be deleted afterwards; switch them off instead.

Deleting the order frees the stock it reserved: for `SR-1` with 3 tents, 10 rugs and 50 chairs, those items' `reserved` drops by 3, 10 and 50 and their `available` rises by the same (see [StockAPIDOCS.md](StockAPIDOCS.md)).

**Request**

```
DELETE /api/v1/rent-orders/SR-1
```

**Success: `200 OK`**

```json
{
  "status": 200,
  "message": "Rent order SR-1 deleted successfully",
  "timestamp": "2026-11-25T10:30:00"
}
```

The message repeats `{ref}` as you sent it: deleting by uid gives `Rent order 01K6D2A4B6C8D0E2F4G6H8J0KM deleted successfully`, and `sr-1` gives `Rent order sr-1 deleted successfully`.

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | A change to the order is waiting for approval | `Cannot delete SR-1 because a change to it is waiting for approval; approve, reject or cancel it first` |
| 400 | A goods outward challan has been made against the order | `Cannot delete SR-3 because goods have already been sent out against it` |
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No order with this `{ref}` | `Rent order not found with orderNo: SR-99` / `Rent order not found with uid: NOPE123` |

---

## Audit log

Every entry has `entityType` `Rent order`, the order's `uid` as `entityUid` and its order number (`SR-1`) as `entityName`. The user shown is whoever approved or deleted. The requests themselves are logged separately, as `Rent order request` (see [RentOrderRequestAPIDOCS.md](RentOrderRequestAPIDOCS.md#audit-log)).

| What happened | `action` | `changes` |
|---|---|---|
| A new order request approved | `CREATE` | Empty |
| A change request approved | `UPDATE` | One entry, field `order (RQ-2)` (the request number), with the order summed up before and after, e.g. `Jaipur Rugs Co, 3 days from 2026-11-25, 2 lines, total 19000.00` → `Jaipur Rugs Co, 3 days from 2026-11-25, 3 lines, total 26500.00`. A return date shows as `, returned 2026-11-28` after the date |
| Order deleted | `DELETE` | Empty |

Look up an order's history with `GET /api/v1/audit-logs?entityUid=01K6D2A4B6C8D0E2F4G6H8J0KM`, or all rent orders with `GET /api/v1/audit-logs?entityType=Rent%20order` (the space sent as `%20`; Postman does this for you).

---

## Common errors (all APIs)

| Status | When | `message` |
|---|---|---|
| 401 | Token missing, invalid or expired | `Authentication token is missing` / `Invalid or expired token` |
| 404 | Wrong URL, for example a typo in the path | `No API found for path: /api/v1/...` |
| 405 | Wrong HTTP method for the URL, for example `PATCH` | `PATCH method is not supported for this API` |
| 409 | The database rejected the save because of a duplicate unique value (rare, for example two identical requests at the same moment) | `Request conflicts with existing data` |
| 500 | Unexpected server error. Details are written to the server log, not returned | `Something went wrong` |

Errors use the same format as the other APIs: `status`, `message`, `errors` and `timestamp` (see [UserMasterAPIDOCS.md](UserMasterAPIDOCS.md#error-response-format)).
