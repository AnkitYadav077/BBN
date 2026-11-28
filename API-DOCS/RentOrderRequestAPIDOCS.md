# Rent Order Request API

Manages rent order requests: a new rent order, or a change to an approved one, waiting for an admin to approve it. Raise, list, read, replace and cancel requests, and (admins only) approve or reject them.

Nothing is written to the rent orders (see [RentOrderAPIDOCS.md](RentOrderAPIDOCS.md)) until a request is approved.

- **Base URL:** `https://erp-production-2e6f.up.railway.app/api/v1/rent-order-requests` - running it locally, the host is `http://localhost:8080` instead
- **Content-Type:** `application/json` (in Postman: Body → raw → **JSON**, not Text)
- **Authentication:** Required. Send `Authorization: Bearer <token>` on every request. Get the token from `POST /public/v1/auth/login` (see [AuthAPIDOCS.md](AuthAPIDOCS.md)).
- **Who can use it:** Any logged-in user can raise requests and read them. Replacing or cancelling a request is for whoever raised it, or a `SUPER_ADMIN` or `ADMIN`. Approving and rejecting are for a `SUPER_ADMIN` or `ADMIN` only. Everyone else gets `403` on those.

## How the approval works

**Two kinds of request.** A request is either a new order (`requestType` `CREATE`, raised with `POST /api/v1/rent-order-requests`) or a change to an approved order (`UPDATE`, raised with `POST /api/v1/rent-orders/{ref}/change-requests`). Both hold the **whole order as it should be** — header and every line — so the approver sees exactly what they are signing off, and approving is one copy.

**Lifecycle.**

| `status` | Meaning | How it gets there |
|---|---|---|
| `PENDING` | Waiting for an admin | Every request starts here |
| `APPROVED` | Applied: a `CREATE` made the order, an `UPDATE` rewrote it | `POST /{ref}/approve` |
| `REJECTED` | Refused, with a reason; nothing was applied | `POST /{ref}/reject` |
| `CANCELLED` | Withdrawn before anyone decided; nothing was applied | `POST /{ref}/cancel` |

`PENDING` → `APPROVED`, `REJECTED` or `CANCELLED`. Those three are **final**: a decided request cannot be replaced, cancelled, approved or rejected again (`400`). Decided requests are kept as the order's history; to ask again, raise a new request.

**Who can do what.**

| Action | Who |
|---|---|
| Raise a new order request, ask for a change, list and read requests | Any logged-in user |
| Replace or cancel a pending request | Whoever raised it, or a `SUPER_ADMIN` / `ADMIN` |
| Approve or reject a pending request | `SUPER_ADMIN` / `ADMIN` only |
| Delete an approved order | `SUPER_ADMIN` / `ADMIN` only (see [RentOrderAPIDOCS.md](RentOrderAPIDOCS.md#4-delete-rent-order)) |

Anyone logged in can read every request, not only their own. An admin may approve a request they raised themselves.

**One pending change per order.** While a change to an order is `PENDING`, a second change to the same order is refused (`400`): replace the pending request with `PUT` instead. The order also cannot be deleted while a change to it is pending. There is no limit on new-order (`CREATE`) requests.

### How an UPDATE request works

Send the **full order**, exactly as it should be after the change — not just the fields that change:

- A line **with `lineUid`** set to an approved line's `uid` (`items[].uid` from `GET /api/v1/rent-orders/{ref}`) keeps that line: on approval the line is rewritten in place, so its `uid` survives.
- A line **without `lineUid`** is a new line, added on approval.
- An approved line that **no request line points at** is removed on approval.

Every field is taken from what you send, so a kept line is not merged with its old values. In particular, on a kept line:

- leaving out `ratePerDay` gives it the item's **current** `defaultRate`, not the rate the line has now;
- leaving out `estimatedDays` or `returnDate` gives it the request's `estimatedDays` / `returnDate`, not the line's own.

And on the header: leaving out `orderDate` makes it **today**, and leaving out `returnDate` makes it empty. So copy the order as it is now, change what you need, and send it all. Because the whole order is sent, an UPDATE can also clear a return date back to `null`.

A `lineUid` must be a line of the order being changed (`404` otherwise), may appear only once (`400`), and is only allowed on an UPDATE (`400` on a new order).

### Switched-off customers and items

A switched-off customer or item (`"status": false`) **cannot be newly added**: not as the customer of a new order or a different customer on a change, and not on a new line or as a different item on a kept line (`400`). It **may stay where it already is**: a change that keeps the order's own customer, or keeps a line with its own item, is accepted even if that customer or item has since been switched off.

### Goods already sent out

Goods go out against an approved order on goods outward challans (see [GoodsOutwardAPIDOCS.md](GoodsOutwardAPIDOCS.md)). A change cannot undo what has already gone out. For every line of the order that has sent anything, the change:

| Cannot | Problem in the message |
|---|---|
| Leave the line out (no request line has its `lineUid`) | `Wooden Plank 8 ft cannot be removed: 60.000 has already gone out` |
| Put another item on it (`itemUid` different from the line's item) | `Road Mat 3x1 cannot be changed to another item: 25.000 has already gone out` |
| Cut its `qty` below what was sent | `Road Mat 3x1 cannot be cut to 20: 25.000 has already gone out` |

Every line with a problem is listed in one `400` message, in the order's line order, separated by `; `:

`Goods already sent out on SR-3: Road Mat 3x1 cannot be cut to 20: 25.000 has already gone out; Wooden Plank 8 ft cannot be removed: 60.000 has already gone out`

The name is the line's current item. The quantity sent shows 3 decimal places; the `qty` asked for shows as you sent it when you raise or replace the request, and with 3 decimal places (`20.000`) when the check fails at approval.

**What is allowed.** Keeping the line at exactly what was sent, or raising it above — the order then has something left to send again and comes back into the challan screen's order list. Changing a kept line's rate, days or return date. Changing or removing lines that have sent nothing, and adding new lines.

**When it is checked.** When a change is asked for (`POST /api/v1/rent-orders/{ref}/change-requests`), when a pending change is replaced (`PUT`), and again when it is approved — a challan may have sent more while the request waited. At approval the order is locked before this check (the same lock a challan takes), so no challan can send goods between the check and the change being written. What was sent counts even if some of it has since come back on a return challan (see [GoodsInwardAPIDOCS.md](GoodsInwardAPIDOCS.md)). It never applies to a new-order (`CREATE`) request, which has nothing sent yet. An order with any challan also cannot be deleted (see [RentOrderAPIDOCS.md](RentOrderAPIDOCS.md#4-delete-rent-order)).

### Approval re-validates

The request may have waited a while. When it is approved, the customer and every item are checked again with the rule above, so a customer or item switched off since the request was raised stops the approval (`400`); switch it back on or replace the request. For an `UPDATE`, the [goods already sent out](#goods-already-sent-out) are checked again too. The approval then copies the request as it is — header, lines, rates, days, return dates and amounts — onto the order, and the order's `approvedBy`, `approvedByUid` and `approvedAt` become the approver and now.

### Approval reserves stock

Approving is what reserves stock (see [StockAPIDOCS.md](StockAPIDOCS.md)); a **pending** request reserves nothing, and nor does a rejected or cancelled one. When a request is approved, `reserved` and `available` are worked out again for every item on it — and, for an `UPDATE`, every item the order had before, so a line dropped or made smaller frees its quantity. `reserved` is counted afresh from all approved order lines, so an `UPDATE` replaces the order's old quantities rather than adding to them.

The approval is **refused (`400`)** if, after it, any item on it would have `available` below `0`, or if an item on it has no stock entered. All the problems are listed in one message, for example `Not enough stock: Shamiana Tent 20x40 is short by 1.000 (in stock 4.000, reserved 5.000)`. Nothing is applied: the order is not written or changed, and the request stays `PENDING`. Enter or raise the stock, replace the request with smaller quantities, or reject it.

Stock rows are locked while an approval works them out, so two approvals of the same item at the same moment run one after the other and cannot together promise more than there is.

### Numbers and links

**The request number.** Every request is known by its request number: `RQ-` followed by its database number, for example `RQ-1`. This is what the response gives as `id`. Request numbers are separate from order numbers: approving `RQ-1` might make `SR-1`, and `RQ-2` might be a change to `SR-1`.

**`{ref}` in a path** takes either the request's `uid` or its request number. The number is matched ignoring case, so `/api/v1/rent-order-requests/RQ-1`, `/api/v1/rent-order-requests/rq-1` and `/api/v1/rent-order-requests/01K6D29X3Y5Z7A9B1C3D5E7F9G` all reach the same request. Something that starts with `RQ-` but is not followed by a number above 0 (for example `RQ-abc`) is looked up as a uid.

**`orderNo` / `orderUid`** say which order the request belongs to. For an `UPDATE`, it is the order being changed. For a `CREATE`, it is `null` until the request is approved, then the order it made. If that order is later deleted, both become `null`; the request keeps its own copy of what it asked for.

**`items[].lineUid`** on a request line is the approved line it keeps, or `null` for a new line. It stays `null` on a new line even after approval. If that approved line is later removed by another change, or the order is deleted, it becomes `null`.

**The amount** of each line is worked out when the request is raised or replaced: `qty × ratePerDay × estimatedDays`, rounded to 2 decimal places. `totalAmount` is the sum of the request's lines.

Every raise, replace, approve, reject and cancel is written to the audit log with `entityType` `Rent order request` and the request number (`RQ-1`) as `entityName` — see [Audit log](#audit-log).

## Identifiers

| Field | Type | Example | Used by |
|---|---|---|---|
| `id` | String | `"RQ-1"` | The request number. Can be used as `{ref}` |
| `uid` | String (ULID, 26 chars) | `01K6D29X3Y5Z7A9B1C3D5E7F9G` | The request's uid. Can be used as `{ref}` |
| `items[].uid` | String (ULID, 26 chars) | `01K6D29Y4Z6A8B0C2D4E6F8G0H` | The request line's own uid (not used in any URL) |
| `items[].lineUid` | String (ULID, 26 chars) / null | `01K6D2A5B7C9D1E3F5G7H9J1KN` | The approved order line this one keeps (`items[].uid` of the rent order) |

All are generated by the server.

## Endpoints

| # | Method | Path | Purpose |
|---|---|---|---|
| 1 | POST | `/api/v1/rent-order-requests` | Request a new order |
| 2 | GET | `/api/v1/rent-order-requests` | Get all requests, newest first; `?status=` to filter |
| 3 | GET | `/api/v1/rent-order-requests/{ref}` | Get one request |
| 4 | PUT | `/api/v1/rent-order-requests/{ref}` | Replace a pending request |
| 5 | POST | `/api/v1/rent-order-requests/{ref}/cancel` | Cancel a pending request |
| 6 | POST | `/api/v1/rent-order-requests/{ref}/approve` | Approve a pending request (admins only) |
| 7 | POST | `/api/v1/rent-order-requests/{ref}/reject` | Reject a pending request (admins only) |

A change to an approved order is raised at `POST /api/v1/rent-orders/{ref}/change-requests` (see [RentOrderAPIDOCS.md](RentOrderAPIDOCS.md#3-ask-for-a-change-to-a-rent-order)); it takes the same [request body](#request-body) and returns the same object.

---

## Rent order request object (response)

Every call returns requests in this shape.

```json
{
  "id": "RQ-1",
  "uid": "01K6D29X3Y5Z7A9B1C3D5E7F9G",
  "requestType": "CREATE",
  "status": "APPROVED",
  "orderNo": "SR-1",
  "orderUid": "01K6D2A4B6C8D0E2F4G6H8J0KM",
  "customer": "Jaipur Rugs Co",
  "customerUid": "01K6C6K7M8N9P0QRSTVWXYZABC",
  "estimatedDays": 3,
  "orderDate": "2026-11-25",
  "returnDate": null,
  "totalAmount": 19000.00,
  "items": [
    {
      "uid": "01K6D29Y4Z6A8B0C2D4E6F8G0H",
      "lineUid": null,
      "item": "Shamiana Tent 20x40",
      "itemUid": "01K6C7Q0RSTVWXYZABCDEFGHJK",
      "qty": 2.000,
      "ratePerDay": 1500.00,
      "amount": 9000.00,
      "estimatedDays": 3,
      "returnDate": null
    },
    {
      "uid": "01K6D29Y4Z6A8B0C2D4E6F8G0J",
      "lineUid": null,
      "item": "Durrie Floor Rug 10x14",
      "itemUid": "01K6C7R1STVWXYZABCDEFGHJKM",
      "qty": 10.000,
      "ratePerDay": 200.00,
      "amount": 10000.00,
      "estimatedDays": 5,
      "returnDate": null
    }
  ],
  "requestedBy": "Rahul Sharma",
  "requestedByUid": "01K6B9M2N4P6Q8R0S2T4V6W8XY",
  "requestedAt": "2026-11-25T10:30:00",
  "decidedBy": "Super Admin",
  "decidedByUid": "01K5B8Z3Q4M7X9V2N6T8R1C0DE",
  "decidedAt": "2026-11-25T11:00:00",
  "rejectionReason": null,
  "currentOrder": null,
  "lastModifiedDate": "2026-11-25T11:00:00"
}
```

This is the request that made `SR-1`: raised by a staff user, approved by the super admin half an hour later. The tent line took the item's default rate and the order's 3 days (2 × 1500.00 × 3 = 9000.00); the rug line was sent with its own rate and days (10 × 200.00 × 5 = 10000.00).

| Field | Type | Description |
|---|---|---|
| `id` | String | Request number, `RQ-` plus the database number |
| `uid` | String | Unique public id of the request |
| `requestType` | String | `CREATE` (a new order) or `UPDATE` (a change to an approved order) |
| `status` | String | `PENDING`, `APPROVED`, `REJECTED` or `CANCELLED` |
| `orderNo` | String / null | `UPDATE`: the order being changed. `CREATE`: `null` until approved, then the order it made. `null` if that order was deleted |
| `orderUid` | String / null | `uid` of that order |
| `customer` | String | Name of the customer asked for |
| `customerUid` | String | `uid` of that customer |
| `estimatedDays` | Number | Days asked for |
| `orderDate` | Date | Order date asked for |
| `returnDate` | Date / null | Return date asked for |
| `totalAmount` | Number | Sum of every line's `amount` |
| `items` | Array | The lines asked for, in the order sent. Never empty |
| `items[].uid` | String | Unique public id of this request line |
| `items[].lineUid` | String / null | The approved order line this one keeps; `null` for a new line |
| `items[].item` | String | Name of the item |
| `items[].itemUid` | String | `uid` of that item |
| `items[].qty` | Number | Quantity (3 decimal places) |
| `items[].ratePerDay` | Number | Rent for one unit for one day (2 decimal places) |
| `items[].amount` | Number | `qty × ratePerDay × estimatedDays`, 2 decimal places |
| `items[].estimatedDays` | Number | Days for this line |
| `items[].returnDate` | Date / null | Return date for this line |
| `requestedBy` | String / null | Name of the user who raised the request |
| `requestedByUid` | String / null | `uid` of that user |
| `requestedAt` | DateTime | When the request was raised |
| `decidedBy` | String / null | Who approved, rejected or cancelled it; `null` while pending |
| `decidedByUid` | String / null | `uid` of that user |
| `decidedAt` | DateTime / null | When it was decided; `null` while pending |
| `rejectionReason` | String / null | Why it was rejected; `null` unless `REJECTED` |
| `currentOrder` | Object / null | Only in [Get one request](#3-get-one-request), and only for a pending `UPDATE`: the order as it is now, in the [rent order shape](RentOrderAPIDOCS.md#rent-order-object-response). `null` everywhere else |
| `lastModifiedDate` | DateTime / null | When the request was last replaced or decided; `null` if neither |

`qty` is stored with 3 decimal places and `ratePerDay` with 2, so a request read back shows `2.000` and `200.00` even if you sent `2` and `200`. The response to the POST or PUT itself shows the numbers as you sent them. `amount` and `totalAmount` always have 2 decimal places.

---

## Request body

Raising a new order (`POST /api/v1/rent-order-requests`), asking for a change (`POST /api/v1/rent-orders/{ref}/change-requests`) and replacing a request (`PUT /api/v1/rent-order-requests/{ref}`) all take this body: the whole order as it should be.

| Field | Required | Rules |
|---|---|---|
| `customerUid` | Yes | `uid` of an existing customer; `404` if it does not exist, `400` if it is switched off (unless it is already the order's customer). Max 64 characters |
| `estimatedDays` | Yes | Whole number, 1 to 3650 |
| `orderDate` | No | A date like `2026-11-25`. Defaults to today (on the server) |
| `returnDate` | No | A date; must not be before the order date. Left out, it is empty |
| `items` | Yes | At least one line |
| `items[].lineUid` | No | Only on a change: the `uid` of the approved line this one keeps. Must be a line of that order, at most once per body. Leave it out for a new line, and always on a new order. 1 to 64 characters |
| `items[].itemUid` | Yes | `uid` of an existing item; `404` if it does not exist, `400` if it is switched off (unless the kept line already has it). Max 64 characters |
| `items[].qty` | Yes | More than `0`. Up to 9 digits before the decimal point and 3 after |
| `items[].ratePerDay` | No | `0` or more. Up to 10 digits before the decimal point and 2 after. Defaults to the item's `defaultRate`; required if the item has none |
| `items[].estimatedDays` | No | Whole number, 1 to 3650. Defaults to the body's `estimatedDays` |
| `items[].returnDate` | No | A date; must not be before the order date. Defaults to the body's `returnDate` |

There is no `amount` or `totalAmount` to send; both are worked out by the server.

**Errors for the body** (on all three calls)

| Status | When | `message` |
|---|---|---|
| 400 | A required field missing, or any field invalid | `Validation failed` (details in `errors`, for example `"items": "must not be empty"`, `"estimatedDays": "must be greater than or equal to 1"`, `"items[0].qty": "must be greater than 0"`) |
| 400 | Invalid JSON, a number field that is not a number, or a date not like `2026-11-25` | `Malformed request body` |
| 400 | The customer is switched off | `Customer Jaipur Rugs Co is switched off` |
| 400 | An item is switched off | `Item Shamiana Tent 20x40 is switched off` |
| 400 | A line has no `ratePerDay` and its item has no default rate | `Item Shamiana Tent 20x40 has no default rate, so ratePerDay has to be sent` |
| 400 | The body's `returnDate` is before the order date | `returnDate 2026-11-24 is before the order date 2026-11-25` |
| 400 | A line's `returnDate` is before the order date | `returnDate of Durrie Floor Rug 10x14 2026-11-24 is before the order date 2026-11-25` |
| 400 | `lineUid` sent on a new order | `lineUid is only for a change to an approved order; leave it out on a new order` |
| 400 | The same `lineUid` on two lines | `Line 01K6D2A5B7C9D1E3F5G7H9J1KN is sent twice` |
| 400 | A change (not a new order) would undo goods already sent out on a line | `Goods already sent out on SR-3: Road Mat 3x1 cannot be cut to 20: 25.000 has already gone out` — see [Goods already sent out](#goods-already-sent-out) |
| 404 | No customer with `customerUid` | `Customer not found with uid: NOPE123` |
| 404 | No item with an `itemUid` you sent | `Item not found with uid: NOPE123` |
| 404 | A `lineUid` that is not a line of the order being changed | `Line of SR-1 not found with uid: NOPE123` |
| 415 | Body not sent as JSON | `Content-Type text/plain is not supported by this API` |

---

## 1. Request a new order

Raises a `CREATE` request. No order exists until it is approved.

**Request**

```
POST /api/v1/rent-order-requests
```

```json
{
  "customerUid": "01K6C6K7M8N9P0QRSTVWXYZABC",
  "estimatedDays": 3,
  "orderDate": "2026-11-25",
  "items": [
    {
      "itemUid": "01K6C7Q0RSTVWXYZABCDEFGHJK",
      "qty": 2
    },
    {
      "itemUid": "01K6C7R1STVWXYZABCDEFGHJKM",
      "qty": 10,
      "ratePerDay": 200.00,
      "estimatedDays": 5
    }
  ]
}
```

The body follows the [request body](#request-body) rules; `lineUid` is not allowed here.

**Success: `201 Created`**

```json
{
  "id": "RQ-1",
  "uid": "01K6D29X3Y5Z7A9B1C3D5E7F9G",
  "requestType": "CREATE",
  "status": "PENDING",
  "orderNo": null,
  "orderUid": null,
  "customer": "Jaipur Rugs Co",
  "customerUid": "01K6C6K7M8N9P0QRSTVWXYZABC",
  "estimatedDays": 3,
  "orderDate": "2026-11-25",
  "returnDate": null,
  "totalAmount": 19000.00,
  "items": [
    {
      "uid": "01K6D29Y4Z6A8B0C2D4E6F8G0H",
      "lineUid": null,
      "item": "Shamiana Tent 20x40",
      "itemUid": "01K6C7Q0RSTVWXYZABCDEFGHJK",
      "qty": 2,
      "ratePerDay": 1500.00,
      "amount": 9000.00,
      "estimatedDays": 3,
      "returnDate": null
    },
    {
      "uid": "01K6D29Y4Z6A8B0C2D4E6F8G0J",
      "lineUid": null,
      "item": "Durrie Floor Rug 10x14",
      "itemUid": "01K6C7R1STVWXYZABCDEFGHJKM",
      "qty": 10,
      "ratePerDay": 200.00,
      "amount": 10000.00,
      "estimatedDays": 5,
      "returnDate": null
    }
  ],
  "requestedBy": "Rahul Sharma",
  "requestedByUid": "01K6B9M2N4P6Q8R0S2T4V6W8XY",
  "requestedAt": "2026-11-25T10:30:00",
  "decidedBy": null,
  "decidedByUid": null,
  "decidedAt": null,
  "rejectionReason": null,
  "currentOrder": null,
  "lastModifiedDate": null
}
```

**Errors** - the [body errors](#request-body).

---

## 2. Get all requests

Returns requests newest first, each with all its lines. `currentOrder` is always `null` here; get one request to see it.

**Request**

```
GET /api/v1/rent-order-requests
GET /api/v1/rent-order-requests?status=PENDING
```

| Parameter | Type | Default | Description |
|---|---|---|---|
| `status` | String | any | `PENDING`, `APPROVED`, `REJECTED` or `CANCELLED`. Case does not matter. `?status=PENDING` is the approval queue |

**Success: `200 OK`** - an array of [rent order request objects](#rent-order-request-object-response), newest first:

```json
[
  {
    "id": "RQ-2",
    "uid": "01K6E1F3G5H7J9K1M3N5P7Q9RS",
    "requestType": "UPDATE",
    "status": "PENDING",
    "orderNo": "SR-1",
    "orderUid": "01K6D2A4B6C8D0E2F4G6H8J0KM",
    "customer": "Jaipur Rugs Co",
    "customerUid": "01K6C6K7M8N9P0QRSTVWXYZABC",
    "estimatedDays": 3,
    "orderDate": "2026-11-25",
    "returnDate": null,
    "totalAmount": 26500.00,
    "items": [
      {
        "uid": "01K6E1F4G6H8J0K2M4N6P8Q0RT",
        "lineUid": "01K6D2A5B7C9D1E3F5G7H9J1KN",
        "item": "Shamiana Tent 20x40",
        "itemUid": "01K6C7Q0RSTVWXYZABCDEFGHJK",
        "qty": 3.000,
        "ratePerDay": 1500.00,
        "amount": 13500.00,
        "estimatedDays": 3,
        "returnDate": null
      },
      {
        "uid": "01K6E1F4G6H8J0K2M4N6P8Q0RV",
        "lineUid": "01K6D2A5B7C9D1E3F5G7H9J1KP",
        "item": "Durrie Floor Rug 10x14",
        "itemUid": "01K6C7R1STVWXYZABCDEFGHJKM",
        "qty": 10.000,
        "ratePerDay": 200.00,
        "amount": 10000.00,
        "estimatedDays": 5,
        "returnDate": null
      },
      {
        "uid": "01K6E1F4G6H8J0K2M4N6P8Q0RW",
        "lineUid": null,
        "item": "Banquet Chair White",
        "itemUid": "01K6C7S2TVWXYZABCDEFGHJKMN",
        "qty": 50.000,
        "ratePerDay": 20.00,
        "amount": 3000.00,
        "estimatedDays": 3,
        "returnDate": null
      }
    ],
    "requestedBy": "Rahul Sharma",
    "requestedByUid": "01K6B9M2N4P6Q8R0S2T4V6W8XY",
    "requestedAt": "2026-11-26T09:15:00",
    "decidedBy": null,
    "decidedByUid": null,
    "decidedAt": null,
    "rejectionReason": null,
    "currentOrder": null,
    "lastModifiedDate": null
  },
  {
    "id": "RQ-1",
    "uid": "01K6D29X3Y5Z7A9B1C3D5E7F9G",
    "requestType": "CREATE",
    "status": "APPROVED",
    "orderNo": "SR-1",
    "orderUid": "01K6D2A4B6C8D0E2F4G6H8J0KM",
    "customer": "Jaipur Rugs Co",
    "customerUid": "01K6C6K7M8N9P0QRSTVWXYZABC",
    "estimatedDays": 3,
    "orderDate": "2026-11-25",
    "returnDate": null,
    "totalAmount": 19000.00,
    "items": [
      {
        "uid": "01K6D29Y4Z6A8B0C2D4E6F8G0H",
        "lineUid": null,
        "item": "Shamiana Tent 20x40",
        "itemUid": "01K6C7Q0RSTVWXYZABCDEFGHJK",
        "qty": 2.000,
        "ratePerDay": 1500.00,
        "amount": 9000.00,
        "estimatedDays": 3,
        "returnDate": null
      },
      {
        "uid": "01K6D29Y4Z6A8B0C2D4E6F8G0J",
        "lineUid": null,
        "item": "Durrie Floor Rug 10x14",
        "itemUid": "01K6C7R1STVWXYZABCDEFGHJKM",
        "qty": 10.000,
        "ratePerDay": 200.00,
        "amount": 10000.00,
        "estimatedDays": 5,
        "returnDate": null
      }
    ],
    "requestedBy": "Rahul Sharma",
    "requestedByUid": "01K6B9M2N4P6Q8R0S2T4V6W8XY",
    "requestedAt": "2026-11-25T10:30:00",
    "decidedBy": "Super Admin",
    "decidedByUid": "01K5B8Z3Q4M7X9V2N6T8R1C0DE",
    "decidedAt": "2026-11-25T11:00:00",
    "rejectionReason": null,
    "currentOrder": null,
    "lastModifiedDate": "2026-11-25T11:00:00"
  }
]
```

`RQ-2` asks to change `SR-1`: the tent line from 2 to 3 pieces (3 × 1500.00 × 3 = 13500.00), the rug line kept as it is (10000.00), and 50 banquet chairs added at their default rate of `20.00` for the order's 3 days (50 × 20.00 × 3 = 3000.00). Total: 13500.00 + 10000.00 + 3000.00 = 26500.00.

Returns `[]` when nothing matches.

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | `status` is not one of the four | `status must be one of PENDING, APPROVED, REJECTED, CANCELLED` |

---

## 3. Get one request

**Request** - by request number or by uid

```
GET /api/v1/rent-order-requests/RQ-2
GET /api/v1/rent-order-requests/01K6E1F3G5H7J9K1M3N5P7Q9RS
```

**Success: `200 OK`** - returns the [rent order request object](#rent-order-request-object-response).

For a **pending `UPDATE`**, `currentOrder` holds the order as it is now, so the approver can compare it with what is asked for side by side. For every other request (a `CREATE`, or a decided `UPDATE`) it is `null`.

```json
{
  "id": "RQ-2",
  "uid": "01K6E1F3G5H7J9K1M3N5P7Q9RS",
  "requestType": "UPDATE",
  "status": "PENDING",
  "orderNo": "SR-1",
  "orderUid": "01K6D2A4B6C8D0E2F4G6H8J0KM",
  "customer": "Jaipur Rugs Co",
  "customerUid": "01K6C6K7M8N9P0QRSTVWXYZABC",
  "estimatedDays": 3,
  "orderDate": "2026-11-25",
  "returnDate": null,
  "totalAmount": 26500.00,
  "items": [
    {
      "uid": "01K6E1F4G6H8J0K2M4N6P8Q0RT",
      "lineUid": "01K6D2A5B7C9D1E3F5G7H9J1KN",
      "item": "Shamiana Tent 20x40",
      "itemUid": "01K6C7Q0RSTVWXYZABCDEFGHJK",
      "qty": 3.000,
      "ratePerDay": 1500.00,
      "amount": 13500.00,
      "estimatedDays": 3,
      "returnDate": null
    },
    {
      "uid": "01K6E1F4G6H8J0K2M4N6P8Q0RV",
      "lineUid": "01K6D2A5B7C9D1E3F5G7H9J1KP",
      "item": "Durrie Floor Rug 10x14",
      "itemUid": "01K6C7R1STVWXYZABCDEFGHJKM",
      "qty": 10.000,
      "ratePerDay": 200.00,
      "amount": 10000.00,
      "estimatedDays": 5,
      "returnDate": null
    },
    {
      "uid": "01K6E1F4G6H8J0K2M4N6P8Q0RW",
      "lineUid": null,
      "item": "Banquet Chair White",
      "itemUid": "01K6C7S2TVWXYZABCDEFGHJKMN",
      "qty": 50.000,
      "ratePerDay": 20.00,
      "amount": 3000.00,
      "estimatedDays": 3,
      "returnDate": null
    }
  ],
  "requestedBy": "Rahul Sharma",
  "requestedByUid": "01K6B9M2N4P6Q8R0S2T4V6W8XY",
  "requestedAt": "2026-11-26T09:15:00",
  "decidedBy": null,
  "decidedByUid": null,
  "decidedAt": null,
  "rejectionReason": null,
  "currentOrder": {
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
  "lastModifiedDate": null
}
```

Match the lines by `items[].lineUid` = `currentOrder.items[].uid`: the tent line changes (qty 2.000 → 3.000), the rug line is the same, and the chair line (no `lineUid`) is new. An approved line that no `lineUid` points at would be removed.

**Errors**

| Status | When | `message` |
|---|---|---|
| 404 | No request with this request number | `Rent order request not found with requestNo: RQ-99` |
| 404 | No request with this uid | `Rent order request not found with uid: NOPE123` |

The message repeats `{ref}` exactly as you sent it.

---

## 4. Replace a pending request

Replaces everything a pending request asks for — header and all lines — with the body. Only whoever raised the request, or a `SUPER_ADMIN` / `ADMIN`, can do this. The request keeps its number, its uid, its type and the order it belongs to; its lines get new uids.

For an `UPDATE`, `lineUid` still points at the lines of the order being changed, as in [How an UPDATE request works](#how-an-update-request-works). For a `CREATE`, `lineUid` is not allowed.

**Request**

```
PUT /api/v1/rent-order-requests/RQ-2
```

The body follows the [request body](#request-body) rules. For example, to drop the chairs from `RQ-2` and keep the tent at 3 pieces, send the tent and rug lines only.

**Success: `200 OK`** - returns the [rent order request object](#rent-order-request-object-response) as it is now, still `PENDING`, with `lastModifiedDate` set.

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | Any rule of the body broken | See [body errors](#request-body) |
| 400 | The request is no longer pending | `RQ-2 is already approved and cannot change` (or `rejected` / `cancelled`) |
| 403 | Not the user who raised it, and not a `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No request with this `{ref}` | `Rent order request not found with requestNo: RQ-99` / `Rent order request not found with uid: NOPE123` |

---

## 5. Cancel a pending request

Withdraws a pending request; nothing is applied. Only whoever raised it, or a `SUPER_ADMIN` / `ADMIN`. No body.

**Request**

```
POST /api/v1/rent-order-requests/RQ-2/cancel
```

**Success: `200 OK`** - returns the request with `status` `CANCELLED`, and `decidedBy`, `decidedByUid` and `decidedAt` set to whoever cancelled it and when.

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | The request is no longer pending | `RQ-2 is already cancelled and cannot change` (or `approved` / `rejected`) |
| 403 | Not the user who raised it, and not a `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No request with this `{ref}` | `Rent order request not found with requestNo: RQ-99` / `Rent order request not found with uid: NOPE123` |

---

## 6. Approve a request

Applies a pending request. `SUPER_ADMIN` and `ADMIN` only. No body.

- A `CREATE` makes a new rent order with the request's header and lines; its order number appears in `orderNo`.
- An `UPDATE` rewrites the order to match the request exactly: the header, every kept line in place (its `uid` survives), the new lines added, and the approved lines the request left out removed.

Either way the order's `approvedBy`, `approvedByUid` and `approvedAt` become the approver and now. The customer and items are [checked again](#approval-re-validates) first, and the approval then [reserves stock](#approval-reserves-stock): if any item would be short, or has no stock entered, nothing is applied and the request stays `PENDING`.

**Request**

```
POST /api/v1/rent-order-requests/RQ-2/approve
```

**Success: `200 OK`** - returns the request with `status` `APPROVED`, and `decidedBy`, `decidedByUid` and `decidedAt` set. For `RQ-2`:

```json
{
  "id": "RQ-2",
  "uid": "01K6E1F3G5H7J9K1M3N5P7Q9RS",
  "requestType": "UPDATE",
  "status": "APPROVED",
  "orderNo": "SR-1",
  "orderUid": "01K6D2A4B6C8D0E2F4G6H8J0KM",
  "customer": "Jaipur Rugs Co",
  "customerUid": "01K6C6K7M8N9P0QRSTVWXYZABC",
  "estimatedDays": 3,
  "orderDate": "2026-11-25",
  "returnDate": null,
  "totalAmount": 26500.00,
  "items": [
    {
      "uid": "01K6E1F4G6H8J0K2M4N6P8Q0RT",
      "lineUid": "01K6D2A5B7C9D1E3F5G7H9J1KN",
      "item": "Shamiana Tent 20x40",
      "itemUid": "01K6C7Q0RSTVWXYZABCDEFGHJK",
      "qty": 3.000,
      "ratePerDay": 1500.00,
      "amount": 13500.00,
      "estimatedDays": 3,
      "returnDate": null
    },
    {
      "uid": "01K6E1F4G6H8J0K2M4N6P8Q0RV",
      "lineUid": "01K6D2A5B7C9D1E3F5G7H9J1KP",
      "item": "Durrie Floor Rug 10x14",
      "itemUid": "01K6C7R1STVWXYZABCDEFGHJKM",
      "qty": 10.000,
      "ratePerDay": 200.00,
      "amount": 10000.00,
      "estimatedDays": 5,
      "returnDate": null
    },
    {
      "uid": "01K6E1F4G6H8J0K2M4N6P8Q0RW",
      "lineUid": null,
      "item": "Banquet Chair White",
      "itemUid": "01K6C7S2TVWXYZABCDEFGHJKMN",
      "qty": 50.000,
      "ratePerDay": 20.00,
      "amount": 3000.00,
      "estimatedDays": 3,
      "returnDate": null
    }
  ],
  "requestedBy": "Rahul Sharma",
  "requestedByUid": "01K6B9M2N4P6Q8R0S2T4V6W8XY",
  "requestedAt": "2026-11-26T09:15:00",
  "decidedBy": "Super Admin",
  "decidedByUid": "01K5B8Z3Q4M7X9V2N6T8R1C0DE",
  "decidedAt": "2026-11-26T12:40:00",
  "rejectionReason": null,
  "currentOrder": null,
  "lastModifiedDate": "2026-11-26T12:40:00"
}
```

`SR-1` now has `totalAmount` 26500.00, three lines (the tent and rug lines with their old uids, plus a new chair line), `approvedAt` `2026-11-26T12:40:00` and `lastModifiedDate` set. The chair line's `lineUid` stays `null` on the request; read the order to get the new line's uid.

The stock moves with it: with 4 tents, 25 rugs and 200 chairs entered, the tents go from 2 to 3 reserved (1 available), the rugs stay at 10 reserved (15 available) and the chairs go from 0 to 50 reserved (150 available) — see [Get all stock](StockAPIDOCS.md#2-get-all-stock).

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | The request is no longer pending | `RQ-2 is already approved and cannot change` (or `rejected` / `cancelled`) |
| 400 | The customer was switched off while the request waited (and is not already the order's customer) | `Customer Jaipur Rugs Co is switched off` |
| 400 | An item was switched off while the request waited (and is not already on the kept line) | `Item Banquet Chair White is switched off` |
| 400 | An `UPDATE` would undo goods sent out on a line — for example a challan sent more while the request waited | `Goods already sent out on SR-3: Road Mat 3x1 cannot be cut to 20.000: 25.000 has already gone out` — see [Goods already sent out](#goods-already-sent-out) |
| 400 | An item would have less than nothing available after approval | `Not enough stock: Shamiana Tent 20x40 is short by 1.000 (in stock 4.000, reserved 5.000)` |
| 400 | An item on the request has no stock entered | `Not enough stock: Banquet Chair White has no stock entered` |
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No request with this `{ref}` | `Rent order request not found with requestNo: RQ-99` / `Rent order request not found with uid: NOPE123` |

The checks run in this order: switched-off customer and items, goods already sent out, then stock. On any of them nothing is applied and the request stays `PENDING`. All stock problems are reported in one message, separated by `; `, in item-name order — for example `Not enough stock: Banquet Chair White has no stock entered; Shamiana Tent 20x40 is short by 1.000 (in stock 4.000, reserved 5.000)`. `reserved` in the message is what it would be after the approval. On a stock refusal nothing is applied and the request stays `PENDING` (see [Approval reserves stock](#approval-reserves-stock) and [StockAPIDOCS.md](StockAPIDOCS.md)).

---

## 7. Reject a request

Refuses a pending request, with a reason shown to whoever raised it. Nothing is applied. `SUPER_ADMIN` and `ADMIN` only.

**Request**

```
POST /api/v1/rent-order-requests/RQ-3/reject
```

```json
{
  "reason": "Only 1 Shamiana Tent 20x40 is free that week; please ask for 1"
}
```

| Field | Required | Rules |
|---|---|---|
| `reason` | Yes | Not blank. Max 500 characters. Saved with the spaces at the ends removed |

**Success: `200 OK`** - returns the request with `status` `REJECTED`, `rejectionReason` set to the reason, and `decidedBy`, `decidedByUid` and `decidedAt` set to the admin and now.

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | `reason` missing, blank or too long | `Validation failed` (details in `errors`, for example `"reason": "must not be blank"`) |
| 400 | No body, or invalid JSON | `Malformed request body` |
| 400 | The request is no longer pending | `RQ-3 is already rejected and cannot change` (or `approved` / `cancelled`) |
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No request with this `{ref}` | `Rent order request not found with requestNo: RQ-99` / `Rent order request not found with uid: NOPE123` |
| 415 | Body not sent as JSON | `Content-Type text/plain is not supported by this API` |

---

## Audit log

Every entry has `entityType` `Rent order request`, the request's `uid` as `entityUid` and its request number (`RQ-1`) as `entityName`. The user shown is whoever made the call.

| Call | `action` | `changes` |
|---|---|---|
| Request a new order / ask for a change | `CREATE` | Empty |
| Replace a pending request | `UPDATE` | One entry: field `request`, old value `null`, new value `replaced` |
| Approve | `UPDATE` | `status`: `PENDING` → `APPROVED` |
| Reject | `UPDATE` | `status`: `PENDING` → `REJECTED` |
| Cancel | `UPDATE` | `status`: `PENDING` → `CANCELLED` |

Approving also writes an entry on the order itself (`entityType` `Rent order`: a `CREATE` for a new order, an `UPDATE` for a change); see [RentOrderAPIDOCS.md](RentOrderAPIDOCS.md#audit-log).

Look up a request's history with `GET /api/v1/audit-logs?entityUid=01K6E1F3G5H7J9K1M3N5P7Q9RS`, or all requests with `GET /api/v1/audit-logs?entityType=Rent%20order%20request`.

---

## Common errors (all APIs)

| Status | When | `message` |
|---|---|---|
| 401 | Token missing, invalid or expired | `Authentication token is missing` / `Invalid or expired token` |
| 404 | Wrong URL, for example a typo in the path | `No API found for path: /api/v1/...` |
| 405 | Wrong HTTP method for the URL, for example `DELETE` | `DELETE method is not supported for this API` |
| 409 | The database rejected the save because of a duplicate unique value (rare, for example two identical requests at the same moment) | `Request conflicts with existing data` |
| 500 | Unexpected server error. Details are written to the server log, not returned | `Something went wrong` |

Errors use the same format as the other APIs: `status`, `message`, `errors` and `timestamp` (see [UserMasterAPIDOCS.md](UserMasterAPIDOCS.md#error-response-format)).
