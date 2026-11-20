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

### The lines of an order

An order has **lines**, one per SKU being ordered. The SKU brings the unchanging details; the quantity, rate and progress change from order to order, so they live on the line.

Lines have no API of their own - they are reached through the order:

| What you want | Call |
|---|---|
| Create an order together with its lines | `POST /api/v1/sr-orders` with `items` |
| Get just the lines of one order | `GET /api/v1/sr-orders/{uid}/items` |
| Add one line to an order that already exists | `POST /api/v1/sr-orders/{uid}/items` |
| Change one line | `PATCH /api/v1/sr-orders/{uid}/items/{itemUid}` |
| Remove one line | `DELETE /api/v1/sr-orders/{uid}/items/{itemUid}` |

**Each call touches only the line it names.** Adding a fifth line leaves the other four exactly as they were - same rows, same `uid`s - and updating one line does not rewrite the rest. The order's own `PATCH` does not accept `items` at all, so there is no way to wipe the table and write it back.

### Pictures on a line

Every line carries the picture of its SKU, as `imagePath` and `imageUrl`, so an order's items table can be drawn with thumbnails from the one response - no extra call per line. Both are `null` when that SKU has no picture.

`imageUrl` is the one to show. It needs the usual `Authorization: Bearer <token>` header, so fetch it and hand the browser a blob rather than pointing an `<img src>` straight at it:

```js
const res = await fetch(line.imageUrl, { headers: { Authorization: `Bearer ${token}` } });
img.src = URL.createObjectURL(await res.blob());
```

Pictures belong to the SKU, not to the order: they are uploaded and changed through the SKU APIs, and a change there shows up on every line using that SKU. See [SKUMasterAPIDOCS.md](SKUMasterAPIDOCS.md#images).

### Where the order came from

Every SR order carries `isByMail`.

```json
"isApprove": true,
"isByMail": true,
```

`true` means this order exists because an admin approved a mail; `false` means somebody typed it
in. It is on both the live order and the approved list, so a screen can tell the two apart
without opening anything.

**It cannot be set through the API.** It is not on the create request or the update request, and
no `PATCH` touches it. The mail approval writes it at the moment the order is made, and nothing
writes it afterwards - so an order can never claim an origin it does not have, and one that came
from a mail can never be made to look hand-typed.

**To go from the order back to the mail**, the link is the other way round:
`mail_order.sr_order_id`. `isByMail` only answers whether there was a mail, which is the question
a list of orders needs without reading a second table.

### Which BOM a line is made to

A SKU can have up to four bills of material, `A` to `D` (see [BomAPIDOCS.md](BomAPIDOCS.md)). Each
order line says which **one** of them it is made to, in `bomType`. **One only** - a line cannot be
`A` and `B` at once; the field holds a single letter.

**No BOM goes on an order until the order is approved.** A new order starts unapproved, so every
line on it starts with `bomType: null`, and sending a letter while it is still pending is refused:

```
bomType cannot be set until SR order SR-627 is approved
```

Nothing is chosen for a pending order either - it is not being made yet, so what it is to be made
to is not settled. Its material requirements come back empty until it is approved.

**Approving settles it.** The moment an order is approved, every line still without a BOM takes
its SKU's most recently made one. If 8PK has A, B and C, and C was made last, that line lands on
C. A SKU with no BOM at all leaves the line empty, which is the signal that one has to be made.

### The BOM made after the order was approved

The ordinary order of events is this: somebody makes a SKU, puts it on an order, approves the
order, and **then** works out how the thing is made. At approval there was no BOM, so the line
has none - and it used to stay that way until a person went back into the order and typed the
letter in, which, because `bomType` is one of the four fields that un-approve an order, also sent
the whole order back for approval. Two pieces of work to record a fact that had no alternative.

**Now the line takes it by itself, the moment the BOM is approved - but only when it is the
SKU's only BOM.**

```
approve the SKU's first BOM  ->  every line for that SKU with no bomType gets it
                             ->  the SR order stays approved
```

**Approved, not merely created.** A draft nobody has signed off settles nothing - material
requirements do not read it either - and a draft deleted and remade as a different letter would
otherwise leave lines pointing at a type that no longer exists.

The order does **not** go back for approval, and that is the point: with one BOM there is no
choice being made. Filling the null writes down the only possibility. It is applied to the live
lines and to the approved copies alike, so `/approved` shows it too.

| The SKU has | What happens to a line with no `bomType` |
|---|---|
| one BOM | it takes it, and the order stays approved |
| two or more, approved before the line was | nothing - a person chooses, with `availableTypes` to choose from |
| A pinned, then B approved later | stays A. A recipe added later never moves an order already being made |
| none | nothing, until one is approved |

**Changing it afterwards is still a real change.** Once A is on the line it stays there for good;
making B, C or D later never moves it. To move a line to B, `PATCH` it - and that **does** send
the SR order back for approval, because which recipe something is made to is part of what was
agreed. That is the difference between the two: filling a null decides nothing, changing a letter
decides something.

**For a BOM approved before this release**, press approve on it once more. Approving an approved
BOM is otherwise a no-op, and stays one - but the lines waiting on it are settled as it passes.

Guessing between two is how an order gets made to the wrong recipe, and nothing downstream would
question it - so that case waits for a person.

### `null` does not mean "no BOM"

A line with `bomType: null` whose SKU **does** have a BOM is already being made to it: material
requirements, the purchase screens and production all fall back to the SKU's most recent BOM when
the line names none. `GET /api/v1/sr-orders/{uid}/boms` falls back the same way and reports the
type it used, so every screen answers the same question the same way.

Only `bomType` on the order itself is the literal record of what was **pinned**. If it is null and
the BOM view shows `A`, that means "being made to A, nobody wrote it down" - which from this
release onward happens only when the SKU has more than one BOM.

From then on the line keeps that BOM, so making a new BOM later never moves an order that has
already been committed. On an approved order a letter that is sent must point at a BOM the SKU
actually has, otherwise the call is refused:

```
SKU 8PK has no BOM of type C
```

A `PATCH` that leaves `bomType` out means "do not change it".

To see every line of an order beside its BOM - and, for the lines that have not chosen yet, the
types available - use [GET /api/v1/sr-orders/{uid}/boms](#13-get-the-bom-of-every-line). That
shows each BOM **as it was last approved**, so the quantities on it are the signed off ones.

One difference from the material requirements screen is worth knowing. That call reads the
**live** order lines, because it is what the order is edited through - you have to be able to see
the line you just changed. Material requirements read the order **as it was last approved**. So
between an edit and its approval the two disagree on purpose: this call shows the new quantity,
the requirements still show the old one. Once the order is approved again they agree.

Deleting the order deletes its lines with it.

### Approval

A new order starts **unapproved** (`isApprove: false`). An admin or super admin approves it with section 6, and from then on it shows up in the approved list.

Approving also settles what each line is made to: every line still without a BOM takes its SKU's most recently made one, and keeps it from then on. Each is written to the audit log as its own `<itemCode>.bomType` entry. See [Which BOM a line is made to](#which-bom-a-line-is-made-to).

**An edit to what was agreed sends the order back.** Four line fields do it - `skuUid`, `qty`, `rate` and `bomType` - and so does adding or removing a line. Between them they are what the order is: what is being made, how much of it, for how much, and to which recipe. Any of them sets `isApprove` back to `false` on an approved order, and is written to the audit log as an `isApprove: true -> false` entry beside the change that caused it.

Everything else leaves the approval alone: a `remark`, a percentage, a production head, and the order's own fields like the buyer or the dates.

**An order edited after approval is on both lists at once.** This is the part worth building the screen around:

```
SR-1 approved on BOM A        approved list: SR-1 (BOM A)    pending list: -
line moved to BOM B           approved list: SR-1 (BOM A)    pending list: SR-1 (BOM B)
approved again                approved list: SR-1 (BOM B)    pending list: -
```

The approved list goes on saying what was signed off and is being made; the pending list says what is being asked for instead. Only approving swaps the first over to the second.

There is no way to unapprove **by hand** - no API sets the flag back on its own. Approving one that is already approved changes nothing and writes no second audit entry, so the button can safely be pressed twice.

Two things follow from this, worth knowing before building the screen:

- A line's `bomType` can only be changed on an **approved** order, and changing it makes the order pending. So moving a line from `A` to `B` and then to `C` means approving in between.
- `isApprove` on a row of the **approved** list is still the order's state right now, so an order edited since its approval reads `false` there. That is deliberate: it is how the screen can say "approved, revision pending" rather than hide the edit. Use the list it came from, not `isApprove`, to decide which version a row is.

Who approved it and when is in the audit log, as an `isApprove: false -> true` entry against that order.

Every create, update and delete is written to the audit log (see [AuditLogAPIDOCS.md](AuditLogAPIDOCS.md)).

## Identifiers

| Field | Type | Example | Used by |
|---|---|---|---|
| `id` | Number | `5` | Internal database id (not used in any URL) |
| `ion` | String | `SR-1` | Internal order number, shown to people |
| `uid` | String (ULID, 26 chars) | `01M5H2KAK8TJ748AP9YSEDNGHG` | GET by uid, PATCH, DELETE |

**`ion` is the internal order number.** The server hands out 1, 2, 3 ... as orders are created and stores the plain number; the API puts `SR-` in front of it on the way out, so the first order reads as `SR-1`.

It is **unique and never reused**: deleting `SR-2` does not free that number up, the next order still gets `SR-4`. It never changes once set - a PATCH cannot touch it. It is separate from `id` on purpose, so the series can be renumbered later without touching the primary key.

### Naming an order in a URL

Anywhere a URL asks for an order, **three forms all work**:

| Form | Example |
|---|---|
| The internal order number with its prefix | `/api/v1/sr-orders/SR-1` |
| The same number on its own | `/api/v1/sr-orders/1` |
| The uid | `/api/v1/sr-orders/01M5VQCBA1F2WSQ1DB6K3NC34F` |

`SR-1` and `sr-1` are the same; case does not matter. A uid is a 26 character ULID, so it can never be mistaken for a number, and the server works out which one you meant.

The plain database `id` is **not** accepted anywhere - it is in the response only so you can see it.

A wrong number gives `SR order not found with ion: SR-99`, a wrong uid gives `SR order not found with uid: ...`.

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
| 6 | PATCH | `/api/v1/sr-orders/{uid}/approve` | Approve an order |
| 7 | GET | `/api/v1/sr-orders/approved` | Get the approved orders |
| 8 | GET | `/api/v1/sr-orders/unapproved` | Get the orders still waiting |
| 9 | GET | `/api/v1/sr-orders/{uid}/items` | Get every line of one order |
| 10 | POST | `/api/v1/sr-orders/{uid}/items` | Add one line |
| 11 | PATCH | `/api/v1/sr-orders/{uid}/items/{itemUid}` | Update one line |
| 12 | DELETE | `/api/v1/sr-orders/{uid}/items/{itemUid}` | Remove one line |
| 13 | GET | `/api/v1/sr-orders/{uid}/boms` | Every line with the BOM it is made to |

---

## Order object (response)

POST, GET and PATCH return orders in this shape (DELETE returns a message).

```json
{
  "id": 5,
  "ion": "SR-1",
  "uid": "01M5H2KAK8TJ748AP9YSEDNGHG",
  "isApprove": false,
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
  "items": [
    {
      "uid": "01M5VPHX2YPHG10X8JF361GXJQ",
      "sku": "SK-2001",
      "skuUid": "01M5VPGTW9B0NE5HJFY8D7QT8X",
      "styleName": "Style 1",
      "bomType": "A",
      "imagePath": "01M5VPGTW9B0NE5HJFY8D7QT8X/rugs.webp",
      "imageUrl": "/api/v1/skus/01M5VPGTW9B0NE5HJFY8D7QT8X/image/file",
      "qty": 10.000,
      "rate": 1.0000,
      "prodHead": "Prod Head One",
      "prodHeadUid": "01M5VP8VFKJ2K6B2NDGEZN4N8A",
      "orderPercent": 60.00,
      "prodPercent": 25.00,
      "remarks": "First lot"
    }
  ],
  "createdDate": "2026-10-22T11:21:00.200595",
  "lastModifiedDate": null
}
```

| Field | Type | Description |
|---|---|---|
| `id` | Number | Database id |
| `ion` | String | Internal order number with `SR-` in front, e.g. `SR-1` |
| `uid` | String | Unique public id, used in URLs |
| `isApprove` | Boolean | `false` until an admin approves the order |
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
| `items` | Array | The [lines](#line-object-response) of the order, oldest first; `[]` when it has none |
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
  "productHeadUid": null,
  "items": [
    { "skuUid": "01M5VPGTW9B0NE5HJFY8D7QT8X", "qty": 10, "rate": 1 },
    { "skuUid": "01M5VPGTYRAYY6J1VKXT302QT0", "qty": 20, "rate": 2 }
  ]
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
| `items` | No | The lines to create with the order. Each one follows the rules in [section 10](#10-add-one-line). Leave it out for an order with no lines yet |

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
    "isApprove": true,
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

**`items` is not accepted here.** Lines are added, changed and removed one at a time through sections 10 to 12; anything sent as `items` is ignored.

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

## Line object (response)

Lines come back inside the order, in the order they were added:

```json
{
  "uid": "01M5VPHX2YPHG10X8JF361GXJQ",
  "sku": "SK-2001",
  "skuUid": "01M5VPGTW9B0NE5HJFY8D7QT8X",
  "styleName": "Style 1",
  "bomType": "A",
  "imagePath": "01M5VPGTW9B0NE5HJFY8D7QT8X/rugs.webp",
  "imageUrl": "/api/v1/skus/01M5VPGTW9B0NE5HJFY8D7QT8X/image/file",
  "qty": 10.000,
  "rate": 1.0000,
  "prodHead": "Prod Head One",
  "prodHeadUid": "01M5VP8VFKJ2K6B2NDGEZN4N8A",
  "orderPercent": 60.00,
  "prodPercent": 25.00,
  "remarks": "First lot"
}
```

| Field | Type | Description |
|---|---|---|
| `uid` | String | Unique id of the line, used in the line URLs |
| `sku` | String | Item code of the SKU |
| `skuUid` | String | `uid` of the SKU |
| `styleName` | String | Style name of the SKU, so the table can show it without another call |
| `bomType` | String / null | Which of the SKU's BOMs this line is made to - `A`, `B`, `C` or `D`; `null` when none has been chosen. See [BomAPIDOCS.md](BomAPIDOCS.md) |
| `imagePath` | String / null | Where the SKU's picture sits in storage; `null` when that SKU has none |
| `imageUrl` | String / null | The API path that serves the SKU's picture; `null` when it has none. **This is the one to show** - see [Pictures on a line](#pictures-on-a-line) |
| `qty` | Number / null | Quantity ordered |
| `rate` | Number / null | Rate for this order |
| `prodHead` | String / null | Name of the production head for this line |
| `prodHeadUid` | String / null | `uid` of that user |
| `orderPercent` | Number / null | Order percentage, 0 to 100 |
| `prodPercent` | Number / null | Production percentage, 0 to 100 |
| `remarks` | String / null | Free text |

---

## 6. Approve an order

Marks the order approved. Only `SUPER_ADMIN` and `ADMIN` can reach this API at all, so anyone who can call it may approve.

**Request**

```
PATCH /api/v1/sr-orders/SR-1/approve
```

No body. The order can be named by `SR-1`, `1` or its `uid`, like everywhere else.

**Success: `200 OK`** - returns the [order object](#order-object-response) with `isApprove` now `true`.

Approving an order that is already approved returns it unchanged and writes nothing to the audit log.

**Errors**

| Status | When | `message` |
|---|---|---|
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No order with this uid or number | `SR order not found with uid: NOPE123` |

---

## 7. Get the approved orders

**Request**

```
GET /api/v1/sr-orders/approved
```

**Success: `200 OK`** - an array of [order objects](#order-object-response). Returns `[]` when nothing has ever been approved.

Every order that has **ever** been approved, each shown **as it was approved** - its `items` come from the copy taken at that approval, not from the live lines. So an order edited since is still here with what was signed off, and is on section 8's list at the same time with what is being asked for instead.

Because of that, `isApprove` is **not** always `true` here: it is the order's state right now, so an order with an edit waiting reads `false`. Use the fact that the row came from this call, not the flag, to know it is the approved version. The flag tells you whether a revision is pending.

`items[].uid` is the live line each copy was taken from, so it can still be passed to section 12. A line removed since the last approval is still listed, and then that uid no longer exists.

**Errors**

| Status | When | `message` |
|---|---|---|
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |

---

## 8. Get the orders still waiting

**Request**

```
GET /api/v1/sr-orders/unapproved
```

**Success: `200 OK`** - an array of [order objects](#order-object-response), every one with `isApprove: false`. Returns `[]` when nothing is waiting.

These are shown **as they stand now**, live, because this is the queue of what is being asked for. An order that was approved and then edited appears here with the edit, and on section 7's list with what it was approved as.

**Errors**

| Status | When | `message` |
|---|---|---|
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |

---

## 9. Get the lines of one order

Returns just the lines, without the rest of the order. The whole order already carries them, so use this when the lines are all you need - filling the items table on their own, or refreshing it.

**Request**

```
GET /api/v1/sr-orders/01M5H2KAK8TJ748AP9YSEDNGHG/items
```

**Success: `200 OK`**

```json
[
  {
    "uid": "01M5VQ5FQGZX1BA81GVCR8HXMH",
    "sku": "DEMO-A",
    "skuUid": "01M5VQ5F933ZYZ7K6ZVYYHKRGH",
    "styleName": "Style A",
    "bomType": "A",
    "imagePath": "01M5VQ5F933ZYZ7K6ZVYYHKRGH/rug-a.webp",
    "imageUrl": "/api/v1/skus/01M5VQ5F933ZYZ7K6ZVYYHKRGH/image/file",
    "qty": 10.000,
    "rate": 1.5000,
    "prodHead": null,
    "prodHeadUid": null,
    "orderPercent": null,
    "prodPercent": null,
    "remarks": null
  },
  {
    "uid": "01M5VQ5FQMYY2ZXGQ9364R1VFD",
    "sku": "DEMO-B",
    "skuUid": "01M5VQ5FBPW5RPRGQ5EGVJKAS5",
    "styleName": "Style B",
    "bomType": null,
    "imagePath": null,
    "imageUrl": null,
    "qty": 20.000,
    "rate": 2.5000,
    "prodHead": null,
    "prodHeadUid": null,
    "orderPercent": null,
    "prodPercent": null,
    "remarks": null
  }
]
```

Oldest line first. Returns `[]` when the order has no lines.

**Errors**

| Status | When | `message` |
|---|---|---|
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No order with this uid | `SR order not found with uid: NOPE123` |

---

## 10. Add one line

Adds a line to an order that already exists. **Nothing else on the order is touched** - no line is deleted and written back.

**Request**

```
POST /api/v1/sr-orders/01M5H2KAK8TJ748AP9YSEDNGHG/items
```

```json
{
  "skuUid": "01M5VPGV7Z6T29030R38B8X3F1",
  "qty": 50,
  "rate": 5,
  "prodHeadUid": "01M5VP8VFKJ2K6B2NDGEZN4N8A",
  "orderPercent": 40,
  "prodPercent": 0,
  "remarks": "Added later"
}
```

| Field | Required | Rules |
|---|---|---|
| `skuUid` | Yes | `uid` of an existing SKU; `404` if it does not exist |
| `bomType` | No | Which BOM to make this line to: `A`, `B`, `C` or `D`, one only. **Only on an approved order** - sending it while the order is still pending is refused. **The SKU must already have a BOM of that type** or the call is refused. Left out, the line gets its BOM when the order is approved |
| `qty` | No | 0 or more, up to 3 decimals |
| `rate` | No | 0 or more, up to 4 decimals |
| `prodHeadUid` | No | `uid` of an existing user; `404` if it does not exist |
| `orderPercent` | No | 0 to 100, up to 2 decimals |
| `prodPercent` | No | 0 to 100, up to 2 decimals |
| `remarks` | No | Max 500 characters |

**Success: `201 Created`** - returns the whole [order object](#order-object-response) with the new line in `items`, so the table can be redrawn from one response.

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | `skuUid` missing, or a value breaks its rules | `Validation failed` (details in `errors`) |
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No order with this uid | `SR order not found with uid: 01M5H2KAK8TJ748AP9YSEDNGHG` |
| 404 | No SKU or user with a uid you sent | `SKU not found with uid: NOPE123` |

---

## 11. Update one line

Changes **only the line named in the URL**, and only the fields sent. Every other line is left exactly as it is.

**Request**

```
PATCH /api/v1/sr-orders/01M5H2KAK8TJ748AP9YSEDNGHG/items/01M5VPHX35GPWA1X8Z735G36MZ
```

```json
{
  "qty": 222,
  "remarks": "Revised"
}
```

| Field | Required | Rules |
|---|---|---|
| every field | No | Same rules as adding a line. A field left out, or sent as `null`, stays as it is |

Sending a different `skuUid` swaps the SKU on that line.

**Success: `200 OK`** - returns the whole [order object](#order-object-response).

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | A value breaks its rules | `Validation failed` (details in `errors`) |
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No order with this uid | `SR order not found with uid: 01M5H2KAK8TJ748AP9YSEDNGHG` |
| 404 | This order has no line with that uid | `SR order line not found with uid: NOPE123` |
| 404 | No SKU or user with a uid you sent | `SKU not found with uid: NOPE123` |

---

## 12. Remove one line

Removes **only that line**. The rest of the order stays as it is.

**Request**

```
DELETE /api/v1/sr-orders/01M5H2KAK8TJ748AP9YSEDNGHG/items/01M5VPHX38DDBCDJG73JGW8XEC
```

**Success: `200 OK`**

```json
{
  "status": 200,
  "message": "SR order line deleted successfully with uid: 01M5VPHX38DDBCDJG73JGW8XEC",
  "timestamp": "2026-10-26T14:22:42.802910"
}
```

**Errors**

| Status | When | `message` |
|---|---|---|
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No order with this uid | `SR order not found with uid: 01M5H2KAK8TJ748AP9YSEDNGHG` |
| 404 | This order has no line with that uid | `SR order line not found with uid: NOPE123` |

---

## 13. Get the BOM of every line

Every line of the order together with the bill of material it is made to. One call instead of
one per SKU.

**Request**

```
GET /api/v1/sr-orders/01M5H2KAK8TJ748AP9YSEDNGHG/boms
```

**Success: `200 OK`**

A line can be in one of three states, and the response says which without any guessing:

```json
[
  {
    "itemUid": "01M63S11CX11X3AYR8DXEWMJKX",
    "sku": "8PK",
    "skuUid": "01M63RT4R5NY48NG2VXG067RWQ",
    "styleName": "Eight Pack",
    "imagePath": null,
    "imageUrl": null,
    "qty": 5.000,
    "bomType": "A",
    "bom": {
      "uid": "01M63RC8CAKYMB7PYNX8YY5F23",
      "type": "A",
      "status": true,
      "remarks": null,
      "materials": [
        { "material": "Carton", "materialUid": "01M6862WR5F0EWFR5P3K1D8T7Y",
          "materialType": "ACCESSORIES", "colour": null, "size": "46X46X22 CM",
          "stage": "Packing", "dyed": false, "unitQty": 0.0500, "waste": 5.00,
          "reqdQty": 63.0000, "unit": "Pcs" }
      ]
    },
    "availableTypes": ["A", "B"]
  },
  {
    "itemUid": "01M63S11D36Z0TGP6WDST310W4",
    "sku": "9PK",
    "styleName": "Nine Pack",
    "qty": 7.000,
    "bomType": "B",
    "bom": { "uid": "...", "type": "B", "status": false, "remarks": null, "materials": [ ... ] },
    "availableTypes": ["A", "B"]
  },
  {
    "itemUid": "01M63S11D8QKQ3JYHSZ2B1TPGC",
    "sku": "10PK",
    "styleName": "Ten Pack",
    "qty": 9.000,
    "bomType": null,
    "bom": null,
    "availableTypes": []
  }
]
```

| The line | `bomType` | `bom` | `availableTypes` | What it means |
|---|---|---|---|---|
| is on a BOM | the letter | the whole BOM | every type the SKU has | `bom` holds every yarn, sub item and accessory. `availableTypes` is still filled, so the line can be moved to another |
| is on a pending order | `null` | `null` | every type the SKU has | Nothing is chosen until the order is approved. `availableTypes` still shows what it will be able to choose from |
| has no BOM to be on | `null` | `null` | `[]` | The SKU has no BOM at all - one has to be made first |

On an **approved** order a line is normally on a BOM already, because approving gives it the SKU's
most recent one. It is `null` there only when the SKU had no BOM at approval and still has none,
or when the BOM it was on has since been deleted. On a **pending** order it is always `null`.

| Field | Type | Description |
|---|---|---|
| `itemUid` | String | `uid` of the order line, for `PATCH /items/{itemUid}` |
| `sku` / `skuUid` | String | Item code and uid of the SKU |
| `styleName` | String | Style name of the SKU |
| `imagePath` / `imageUrl` | String / null | The SKU's picture; `null` when it has none |
| `qty` | Number / null | Quantity on the line |
| `bomType` | String / null | The chosen type, or `null` |
| `bom` | Object / null | The BOM **as it was last approved** when one was chosen |
| `bom.status` | Boolean | Whether the live BOM is approved right now. `false` means a change is waiting for approval and `materials` still holds the approved figures |
| `bom.materials` | Array | What the SKU needs, one row per material, with `reqdQty` already multiplied by this line's quantity. Empty when the BOM has never been approved. A sub item that is made here rather than bought in is followed by what **it** is made of, one `level` deeper - see [MaterialRequirementAPIDOCS.md](MaterialRequirementAPIDOCS.md#sub-items-that-are-made-here-not-bought) |
| `availableTypes` | Array | Every type the SKU has, whether or not the line is already on one, so the choice can always be offered. Empty when the SKU has no BOM |

The `bom` is the **approved** version, never a half-finished edit, so this screen and the
material requirements always agree. To see or change what someone is editing it to, open the BOM
itself at `GET /api/v1/boms/{uid}` - that one always shows the live lines, with their uids.

`bom.status` tells you whether a revision is waiting: `false` means the figures here are the
approved ones and something newer is pending.

**Errors**

| Status | When | `message` |
|---|---|---|
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No order with this uid | `SR order not found with uid: NOPE123` |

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
