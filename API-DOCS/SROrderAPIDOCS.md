# SR Order API

Manages SR orders: create, list, read, update and delete.

- **Base URL:** `https://erp-production-2e6f.up.railway.app/api/v1/sr-orders` - running it locally, the host is `http://localhost:8080` instead
- **Content-Type:** `application/json` (in Postman: Body → raw → **JSON**, not Text)
- **Authentication:** Required. Send `Authorization: Bearer <token>` on every request. Get the token from `POST /public/v1/auth/login` (see [AuthAPIDOCS.md](AuthAPIDOCS.md)).
- **Who can use it:** Only a logged-in `SUPER_ADMIN` or `ADMIN`. Every other role gets `403`.

## How it works

An order points at one buyer, one currency and up to three users (merchandiser, marketing head, product head). All of them are chosen by `uid`, never by name or code:

| Field | Comes from |
|---|---|
| `buyerUid` | [BuyerMasterAPIDOCS.md](BuyerMasterAPIDOCS.md) - `GET /api/v1/buyers` |
| `currencyUid` | [CurrencyMasterAPIDOCS.md](CurrencyMasterAPIDOCS.md) - `GET /api/v1/currencies` |
| `merchandiserUid`, `marketingHeadUid`, `productHeadUid` | [UserMasterAPIDOCS.md](UserMasterAPIDOCS.md) - `GET /api/v1/users` |

Responses give both the name and the uid for each of them, so a list can be shown without a second call.

Every create, update and delete is written to the audit log (see [AuditLogAPIDOCS.md](AuditLogAPIDOCS.md)).

## Identifiers

| Field | Type | Example | Used by |
|---|---|---|---|
| `id` | Number | `5` | Internal database id (not used in any URL) |
| `ion` | String | `SR-1` | Internal order number, shown to people |
| `uid` | String (ULID, 26 chars) | `01M5H2KAK8TJ748AP9YSEDNGHG` | GET by uid, PATCH, DELETE |

**`ion` is the internal order number.** The server hands out 1, 2, 3 ... as orders are created and stores the plain number; the API puts `SR-` in front of it on the way out, so the first order reads as `SR-1`.

It is **unique and never reused**: deleting `SR-2` does not free that number up, the next order still gets `SR-4`. It never changes once set - a PATCH cannot touch it. It is separate from `id` on purpose, so the series can be renumbered later without touching the primary key.

Neither `id` nor `ion` is accepted in a URL - **every URL uses `uid`**.

## Dates

All three dates are **date only, no time**, sent and returned as `yyyy-MM-dd`:

```json
"deliveryBy": "2026-12-15"
```

A date picker showing `dd-mm-yyyy` must convert before sending: `15-12-2026` goes on the wire as `2026-12-15`.

## Endpoints

| # | Method | Path | Purpose |
|---|---|---|---|
| 1 | POST | `/api/v1/sr-orders` | Create an order |
| 2 | GET | `/api/v1/sr-orders` | Get all orders |
| 3 | GET | `/api/v1/sr-orders/{uid}` | Get one order |
| 4 | PATCH | `/api/v1/sr-orders/{uid}` | Update an order |
| 5 | DELETE | `/api/v1/sr-orders/{uid}` | Delete an order |

---

## Order object (response)

POST, GET and PATCH return orders in this shape (DELETE returns a message).

```json
{
  "id": 5,
  "ion": "SR-1",
  "uid": "01M5H2KAK8TJ748AP9YSEDNGHG",
  "buyer": "H and M",
  "buyerUid": "01M5H2K45DY0X8M3844N0ATC68",
  "currency": "USD",
  "currencyUid": "01M5HWFJ41EW8VT5HMMRVENH1Z",
  "buyerOrderNo": "PO-9001",
  "orderDate": "2026-10-22",
  "deliveryBy": "2026-12-15",
  "exFactory": "2026-12-01",
  "merchandiser": "Merch One",
  "merchandiserUid": "01M5H2K82Y5GTNQQW083ZC9125",
  "marketingHead": "Marketing Head",
  "marketingHeadUid": "01M5H2KADD7NYH4NCPH1CHPH5X",
  "productHead": null,
  "productHeadUid": null,
  "createdDate": "2026-10-22T11:21:00.200595",
  "lastModifiedDate": null
}
```

| Field | Type | Description |
|---|---|---|
| `id` | Number | Database id |
| `ion` | String | Internal order number with `SR-` in front, e.g. `SR-1` |
| `uid` | String | Unique public id, used in URLs |
| `buyer` | String | Name of the buyer |
| `buyerUid` | String | `uid` of the buyer |
| `currency` | String / null | Code of the currency, e.g. `USD` |
| `currencyUid` | String / null | `uid` of the currency |
| `buyerOrderNo` | String | The buyer's own PO number |
| `orderDate` | Date / null | When the order was placed |
| `deliveryBy` | Date | When it must be delivered |
| `exFactory` | Date / null | Ex-factory date |
| `merchandiser` | String / null | Name of the merchandiser |
| `merchandiserUid` | String / null | `uid` of the merchandiser |
| `marketingHead` | String / null | Name of the marketing head |
| `marketingHeadUid` | String / null | `uid` of the marketing head |
| `productHead` | String / null | Name of the product head |
| `productHeadUid` | String / null | `uid` of the product head |
| `createdDate` | DateTime | When the order was created |
| `lastModifiedDate` | DateTime / null | When it was last updated; `null` if never updated |

---

## 1. Create order

**Request**

```
POST /api/v1/sr-orders
```

```json
{
  "buyerUid": "01M5H2K45DY0X8M3844N0ATC68",
  "currencyUid": "01M5HWFJ41EW8VT5HMMRVENH1Z",
  "buyerOrderNo": "PO-9001",
  "orderDate": "2026-10-22",
  "deliveryBy": "2026-12-15",
  "exFactory": "2026-12-01",
  "merchandiserUid": "01M5H2K82Y5GTNQQW083ZC9125",
  "marketingHeadUid": "01M5H2KADD7NYH4NCPH1CHPH5X",
  "productHeadUid": null
}
```

| Field | Required | Rules |
|---|---|---|
| `buyerUid` | Yes | `uid` of an existing buyer; `404` if it does not exist |
| `currencyUid` | No | `uid` of an existing currency; `404` if it does not exist |
| `buyerOrderNo` | Yes | Max 100 characters |
| `orderDate` | No | `yyyy-MM-dd` |
| `deliveryBy` | Yes | `yyyy-MM-dd` |
| `exFactory` | No | `yyyy-MM-dd` |
| `merchandiserUid` | No | `uid` of an existing user; `404` if it does not exist |
| `marketingHeadUid` | No | `uid` of an existing user; `404` if it does not exist |
| `productHeadUid` | No | `uid` of an existing user; `404` if it does not exist |

**Success: `201 Created`** - returns the [order object](#order-object-response).

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | A required field is missing, or a value breaks its rules | `Validation failed` (details in `errors`) |
| 400 | Invalid JSON, or a date that is not `yyyy-MM-dd` | `Malformed request body` |
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No buyer with this `buyerUid` | `Buyer not found with uid: NOPE123` |
| 404 | No currency with this `currencyUid` | `Currency not found with uid: NOPE123` |
| 404 | No user with one of the three user uids | `User not found with uid: NOPE123` |
| 415 | Body not sent as JSON | `Content-Type must be application/json` |

---

## 2. Get all orders

**Request**

```
GET /api/v1/sr-orders
```

**Success: `200 OK`**

```json
[
  {
    "id": 5,
    "ion": "SR-1",
    "uid": "01M5H2KAK8TJ748AP9YSEDNGHG",
    "buyer": "H and M",
    "buyerUid": "01M5H2K45DY0X8M3844N0ATC68",
    "currency": "USD",
    "currencyUid": "01M5HWFJ41EW8VT5HMMRVENH1Z",
    "buyerOrderNo": "PO-9001",
    "orderDate": "2026-10-22",
    "deliveryBy": "2026-12-15",
    "exFactory": "2026-12-01",
    "merchandiser": "Merch One",
    "merchandiserUid": "01M5H2K82Y5GTNQQW083ZC9125",
    "marketingHead": "Marketing Head",
    "marketingHeadUid": "01M5H2KADD7NYH4NCPH1CHPH5X",
    "productHead": null,
    "productHeadUid": null,
    "createdDate": "2026-10-22T11:21:00.200595",
    "lastModifiedDate": null
  }
]
```

Returns `[]` when no order exists yet.

**Errors**

| Status | When | `message` |
|---|---|---|
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |

---

## 3. Get one order

**Request**

```
GET /api/v1/sr-orders/01M5H2KAK8TJ748AP9YSEDNGHG
```

Use the `uid`, not the `id` or the `SR-1` internal order number.

**Success: `200 OK`** - returns the [order object](#order-object-response).

**Errors**

| Status | When | `message` |
|---|---|---|
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No order with this uid | `SR order not found with uid: 01M5H2KAK8TJ748AP9YSEDNGHG` |

---

## 4. Update order

Send only the fields you want to change. A field left out stays as it is; **a field sent as `null` is also left as it is**, so this API cannot clear a value back to empty.

**Request**

```
PATCH /api/v1/sr-orders/01M5H2KAK8TJ748AP9YSEDNGHG
```

```json
{
  "currencyUid": "01M5HWFJBAX1838AXXBH2ATXHZ",
  "deliveryBy": "2027-01-20",
  "productHeadUid": "01M5H2K82Y5GTNQQW083ZC9125"
}
```

| Field | Required | Rules |
|---|---|---|
| every field | No | Same rules as create |

**Success: `200 OK`** - returns the updated [order object](#order-object-response).

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | A value breaks its rules | `Validation failed` (details in `errors`) |
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No order with this uid | `SR order not found with uid: 01M5H2KAK8TJ748AP9YSEDNGHG` |
| 404 | No buyer, currency or user with a uid you sent | `Buyer not found with uid: NOPE123` / `Currency not found with uid: NOPE123` / `User not found with uid: NOPE123` |

---

## 5. Delete order

Permanently deletes the order.

**Request**

```
DELETE /api/v1/sr-orders/01M5H2KAK8TJ748AP9YSEDNGHG
```

**Success: `200 OK`**

```json
{
  "status": 200,
  "message": "SR order deleted successfully with uid: 01M5H2KAK8TJ748AP9YSEDNGHG",
  "timestamp": "2026-10-22T11:21:42.824553"
}
```

**Errors**

| Status | When | `message` |
|---|---|---|
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No order with this uid | `SR order not found with uid: 01M5H2KAK8TJ748AP9YSEDNGHG` |

---

## Common errors (all APIs)

| Status | When | `message` |
|---|---|---|
| 401 | Token missing, invalid or expired | `Authentication token is missing` / `Invalid or expired token` |
| 404 | Wrong URL, for example a typo in the path | `No API found for path: /api/v1/...` |
| 405 | Wrong HTTP method for the URL, for example `PUT` | `PUT method is not supported for this API` |
| 409 | The database rejected the save, for example a row still referenced elsewhere | `Request conflicts with existing data` |
| 500 | Unexpected server error. Details are written to the server log, not returned | `Something went wrong` |

Errors use the same format as the other APIs: `status`, `message`, `errors` and `timestamp` (see [UserMasterAPIDOCS.md](UserMasterAPIDOCS.md#error-response-format)).
