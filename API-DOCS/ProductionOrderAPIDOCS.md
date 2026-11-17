# Production Order API

Giving out the work an SR order needs doing, one production stage at a time. Pick a buyer, pick
one of its orders, pick a stage, and cut an order on a vendor for some or all of the pieces still
to be made at that stage.

- **Base URL:** `https://erp-production-2e6f.up.railway.app/api/v1/production-orders` - running it locally, the host is `http://localhost:8080` instead
- **Authentication:** Required. Send `Authorization: Bearer <token>` on every request. Get the token from `POST /public/v1/auth/login` (see [AuthAPIDOCS.md](AuthAPIDOCS.md)).
- **Who can use it:** Only a logged-in `SUPER_ADMIN` or `ADMIN`. Every other role gets `403`.

| # | Method | Path | Purpose |
|---|---|---|---|
| 1 | GET | `/api/v1/production-orders/buyers/{buyerUid}/sr-orders` | **Start here.** That buyer's SR orders |
| 2 | GET | `/api/v1/production-orders/plan/{srOrderUid}` | **Then this.** Its SKUs, their stages, what is left and what each takes |
| 3 | POST | `/api/v1/production-orders` | **Cut an order** |
| 4 | GET | `/api/v1/production-orders` | All of them |
| 5 | GET | `/api/v1/production-orders/approved` | The approved ones |
| 6 | GET | `/api/v1/production-orders/unapproved` | The ones still waiting |
| 7 | GET | `/api/v1/production-orders/by-sr-order/{srOrderUid}` | Every order cut against one SR |
| 8 | GET | `/api/v1/production-orders/{uid}` | One |
| 9 | PATCH | `/api/v1/production-orders/{uid}/approve` | Approve one |
| 10 | PATCH | `/api/v1/production-orders/{uid}` | Change its header |
| 11 | DELETE | `/api/v1/production-orders/{uid}` | Delete one |

---

## How this differs from the Purchase Order API

They are two halves of the same job and they are deliberately built the same way, so what you
know about one carries over. The differences are worth stating once:

| | Purchase order | Production order |
|---|---|---|
| What is bought | **material** - yarn, sub items, accessories | **work** - a stage done on a SKU |
| Keyed by | material + colour + unit | SR order + SKU + stage |
| Vendor | on the **line**; one save splits into one order per vendor | on the **order**; one save is one order |
| Stage | optional, on the line | **required, on the order.** One order, one stage |
| Number | `PO/2627/000001` | `PPO/2627/000001` - its own count, never shared |
| Raw material going out | on a `JOB_WORK` sub item line | on `JOB_WORK` and `PURCHASE_WITH_RAW_MATERIAL` |

---

## The three kinds of production order

`type` on the request. They differ in one thing that matters: **whether raw material leaves our
stores with the order.**

| `type` | Who finds the material | Raw material recorded | What the rate is for |
|---|---|---|---|
| `JOB_WORK` | we do | **yes** | the work only |
| `PURCHASE` | the vendor does | no | the whole finished piece |
| `PURCHASE_WITH_RAW_MATERIAL` | we do | **yes** | the whole finished piece |

**The raw material is worked out and kept.** When the type is `JOB_WORK` or
`PURCHASE_WITH_RAW_MATERIAL`, cutting the order writes down what went out with it: the SKU's BOM
lines **standing at that stage**, times the pieces being given out, as the BOM stood when it was
last approved. That list is **kept as it was** - revising the BOM afterwards does not change what
a vendor was already handed. It comes back on every read of the order as `items[].materials`.

A SKU with **no approved BOM** cannot be given out on either of those two types, because nothing
says what to send:

```
Cannot give out ABC-101 (Cotton Rug 4x6) as job work: it has no approved BOM, so there is
nothing to say what material to send
```

It can still be given out as a plain `PURCHASE`. `bomApproved` on each SKU of the plan is how a
screen knows to grey the option out.

A stage the BOM says **nothing** about is fine and saves no material. Plenty of stages are pure
labour - checking, packing - and an empty `materials` list is the right answer, not an error.

---

## 1. The buyer's SR orders

```
GET /api/v1/production-orders/buyers/{buyerUid}/sr-orders
```

Only orders that have **ever been approved** are listed. One still waiting for its first approval
is not being made yet, so no work can be given out for it. One edited since its last approval is
listed with the figures that were signed off, not the edited ones.

**200 OK**

```json
[
  {
    "uid": "01M6862X3QBT7VZVB1S0782G0Q",
    "srNo": "SR-4",
    "buyerOrderNo": "KM-99812",
    "orderDate": "2026-09-02",
    "exFactory": "2026-10-26",
    "deliveryBy": "2026-11-20",
    "styles": 3,
    "orderQty": 344.000
  }
]
```

`exFactory` is what the screen shows under the form as *Ex-factory 26 Oct 2026*.

---

## 2. The plan: SKUs, stages, balances, and what each stage takes

```
GET /api/v1/production-orders/plan/{srOrderUid}
GET /api/v1/production-orders/plan/{srOrderUid}?pstageUid=01M5...
```

**Every stage comes back unless you narrow it.** That is on purpose: changing the stage dropdown
on the screen needs no second call. Pass `pstageUid` when you want one stage only.

**200 OK**

```json
{
  "srUid": "01M6862X3QBT7VZVB1S0782G0Q",
  "srNo": "SR-4",
  "buyerOrderNo": "KM-99812",
  "buyerUid": "01M4...",
  "buyerCode": "KMT",
  "buyerName": "Kmart",
  "orderDate": "2026-09-02",
  "exFactory": "2026-10-26",
  "deliveryBy": "2026-11-20",
  "styles": 3,
  "orderQty": 344.000,
  "skus": [
    {
      "skuUid": "01M60H...",
      "itemCode": "42819493",
      "itemName": "CORAL FLEECE THROW",
      "barcodeNo": "9312345678901",
      "colour": "BLUE",
      "size": "NO SIZE",
      "imagePath": "01M60H.../a1b2.webp",
      "imageUrl": "/api/v1/skus/01M60H.../image/file",
      "orderQty": 84.0000,
      "bomType": "A",
      "bomApproved": true,
      "pstages": [
        {
          "pstageUid": "01M5W1...",
          "pstage": "Weaving",
          "sequence": 1,
          "orderQty": 84.0000,
          "given": 0.0000,
          "balance": 84.0000,
          "materials": [
            {
              "material": "2/6 Cotton",
              "materialUid": "01M5Y2...",
              "materialType": "YARN",
              "colour": "BLUE",
              "size": null,
              "unit": "Kg",
              "stage": "Weaving",
              "unitQty": 0.4200
            }
          ]
        },
        {
          "pstageUid": "01M5W2...",
          "pstage": "Yarn Purchase",
          "sequence": 2,
          "orderQty": 84.0000,
          "given": 0.0000,
          "balance": 84.0000,
          "materials": []
        }
      ]
    }
  ]
}
```

### The three quantity columns

| Field | What it is |
|---|---|
| `orderQty` | How many pieces the SR order was **approved** for |
| `given` | How many have already been given out **at this stage**, on this SR order |
| `balance` | `orderQty - given`, never below zero. This is the most you may put on a new order |

**Pending orders count towards `given`.** Pieces already committed to a vendor are not available
to commit again, approved or not. Deleting the order is what gives them back.

Each stage has **its own** balance. Giving out 84 pieces of weaving takes nothing off washing.

### `unitQty` is per **one piece**

The waste on the BOM line is already in it. So the screen's "Raw material required" panel is

```
required = unitQty x pieces entered
```

and nothing further has to be added. That is exactly what the save writes down, so the panel
someone looked at and the order that was saved agree to the last digit.

### Which BOM the materials come from

The one the SR order was approved with - `bomType` says which. A SKU approved without one had no
BOM at the time, and its most recent BOM is used if one has been made since. This is the same
rule the Material Requirement API follows, so the two screens never read different recipes for
the same SKU.

### Which lines land under which stage

A BOM line carries the stage it is consumed at. It appears under the stage **whose name it
matches**, ignoring case and surrounding spaces. A line with **no stage on it** belongs to no
stage and appears under none - it cannot be given out with work nobody said it was for. If a
stage's `materials` is empty when you expected lines, that is the thing to check first: the BOM
lines probably have no stage set.

### Sub items are not opened

If the BOM asks for a sub item at this stage, the sub item itself is what goes out - not the yarn
it is made from. That is the opposite of what the Material Requirement API does, and it is right
for both: requirements are about what has to be **bought**, production is about what is **handed
over**.

---

## 3. Cut an order

```
POST /api/v1/production-orders
```

One save is **one order with one number**, because a production order carries one vendor and one
stage. Both are on the request, not on its lines.

```json
{
  "poDate": "2026-11-17",
  "vendorUid": "01M5V7...",
  "pstageUid": "01M5W1...",
  "type": "JOB_WORK",
  "deliveryDate": "2026-12-10",
  "purchaseConcernUid": "01M4U1...",
  "deliverToUid": "01M4P2...",
  "remarks": "Run the blue first",
  "items": [
    { "srOrderUid": "01M686...", "skuUid": "01M60H...", "qty": 84,  "rate": 120, "gstPercent": 5 },
    { "srOrderUid": "01M686...", "skuUid": "01M60J...", "qty": 180, "rate": 120, "gstPercent": 5 },
    { "srOrderUid": "01M686...", "skuUid": "01M60K...", "qty": 80,  "rate": 145, "gstPercent": 5 }
  ]
}
```

**Three SKUs, one save, one order.** That is the screen: put a quantity and a rate against the
first SKU, then the second, then the third, and press Save order once.

| Field | Required | Notes |
|---|---|---|
| `vendorUid` | yes | One order, one vendor |
| `pstageUid` | yes | One order, one stage |
| `type` | yes | `JOB_WORK`, `PURCHASE` or `PURCHASE_WITH_RAW_MATERIAL`, any case |
| `poDate` | no | Decides the financial year in the number. Today if left out |
| `deliveryDate` | no | One date, not a window - a stage is wanted by a day |
| `items[].srOrderUid` | yes | Which SR order these pieces are for |
| `items[].skuUid` | yes | Must be a SKU the SR order was **approved** for |
| `items[].qty` | yes | Pieces. More than 0, and never more than `balance` |
| `items[].rate` | no | Per piece |
| `items[].gstPercent` | no | 0 - 100 |

**It does not have to cover everything.** Leave a SKU out, or give out 40 of the 84 today; 44
shows as left tomorrow. What cannot be done is give out more than a stage has left.

**201 Created** - the order, in the same shape every read of it gives (see below).

### What gets refused

| Problem | Message |
|---|---|
| More than the balance | `Cannot give out 100 pieces of 42819493 (CORAL FLEECE THROW) at Weaving on SR-4: only 84 left (ordered 84, already given 0)` |
| SKU not on the order | `SR order SR-4 has no approved line for SKU 01M60H..., so nothing can be given out for it` |
| SKU does not run through the stage | `42819493 (CORAL FLEECE THROW) does not go through Washing, so no work can be given out for it at that stage` |
| Job work with no approved BOM | `Cannot give out 42819493 (CORAL FLEECE THROW) as job work: it has no approved BOM, so there is nothing to say what material to send` |
| Bad `type` | `type must be JOB_WORK, PURCHASE or PURCHASE_WITH_RAW_MATERIAL` |

**The whole save is refused, or none of it.** Two lines of one save naming the same SKU are added
together before the check, so they cannot slip past it one at a time. And the balance is read
after the SR order is locked, so two people saving at the same moment queue rather than both
passing the same check.

---

## 4 - 8. Reading them back

```
GET /api/v1/production-orders
GET /api/v1/production-orders/approved
GET /api/v1/production-orders/unapproved
GET /api/v1/production-orders/by-sr-order/{srOrderUid}
GET /api/v1/production-orders/{uid}
```

All five give the same shape - a list for the first four, one object for the last.

```json
{
  "id": 12,
  "uid": "01M6A3...",
  "poNo": "PPO/2627/000001",
  "srNos": ["SR-4"],
  "vendor": "Acme Weavers",
  "vendorUid": "01M5V7...",
  "vendorCode": "AW-01",
  "pstage": "Weaving",
  "pstageUid": "01M5W1...",
  "type": "JOB_WORK",
  "poDate": "2026-11-17",
  "deliveryDate": "2026-12-10",
  "purchaseConcern": "Kashyap",
  "purchaseConcernUid": "01M4U1...",
  "deliverTo": "Unit 2",
  "deliverToUid": "01M4P2...",
  "remarks": "Run the blue first",
  "isApprove": false,
  "items": [
    {
      "uid": "01M6A4...",
      "srUid": "01M686...",
      "srNo": "SR-4",
      "buyerOrderNo": "KM-99812",
      "skuUid": "01M60H...",
      "itemCode": "42819493",
      "itemName": "CORAL FLEECE THROW",
      "colour": "BLUE",
      "size": "NO SIZE",
      "imageUrl": "/api/v1/skus/01M60H.../image/file",
      "qty": 84.0000,
      "rate": 120.0000,
      "gstPercent": 5.00,
      "amount": 10080.00,
      "gstAmount": 504.00,
      "totalAmount": 10584.00,
      "materials": [
        {
          "uid": "01M6A5...",
          "material": "2/6 Cotton",
          "materialUid": "01M5Y2...",
          "materialType": "YARN",
          "colour": "BLUE",
          "size": null,
          "unit": "Kg",
          "stage": "Weaving",
          "forSku": "42819493",
          "qty": 35.2800
        }
      ]
    }
  ],
  "pieces": 84.0000,
  "amount": 10080.00,
  "gstAmount": 504.00,
  "totalAmount": 10584.00,
  "createdDate": "2026-11-17T12:49:03.118",
  "lastModifiedDate": null
}
```

`pieces`, `amount` and `totalAmount` are the screen's footer. `items[].materials` is what went out
with the line - empty on a plain `PURCHASE`, which sends nothing.

---

## 9. Approve

```
PATCH /api/v1/production-orders/{uid}/approve
```

No body. Approving one that is already approved changes nothing and writes no audit entry, so the
button can be pressed twice safely.

**Approval is not what reserves the pieces.** An unapproved order already counts towards `given`,
the same way an unapproved purchase order counts towards `ordered`. Deleting it is what gives the
pieces back.

---

## 10. Change its header

```
PATCH /api/v1/production-orders/{uid}
```

Only what you send changes.

```json
{ "deliveryDate": "2026-12-15", "remarks": "Hold the grey" }
```

| Can be changed | Cannot be changed |
|---|---|
| `vendorUid`, `poDate`, `deliveryDate`, `purchaseConcernUid`, `deliverToUid`, `remarks` | the stage, the type, the lines |

The three that cannot are what the balance and the stores were worked out from. Changing them
means **deleting the order and cutting it again** - that way the pieces are given back first and
checked again.

---

## 11. Delete

```
DELETE /api/v1/production-orders/{uid}
```

Deletes the order, its lines and the raw material recorded against them, which gives the pieces
back to the balance.

```json
{ "status": 200, "message": "Production order deleted successfully with uid: 01M6A3..." }
```

---

## Knock-on effects on the masters

A master cannot be deleted out from under a production order:

| Master | Refused when |
|---|---|
| Vendor | any production order is on it - *"Set status false to retire it instead"* |
| Plant unit | any production order is delivered to it |
| Production stage | any production order has been cut for it |
| SKU | any production order covers it |

The SKU check is asked on its own rather than left to the SR order check, because a production
order can outlive the live SR line it was cut from: it is the **approved copy** that the order was
checked against, and that copy survives the live line being removed.

---

## Related

- [PurchaseOrderAPIDOCS.md](PurchaseOrderAPIDOCS.md) - buying the material this work is done on
- [MaterialRequirementAPIDOCS.md](MaterialRequirementAPIDOCS.md) - what a whole SR order needs
- [SROrderAPIDOCS.md](SROrderAPIDOCS.md) - the orders these are cut against
- [SKUMasterAPIDOCS.md](SKUMasterAPIDOCS.md) - where a SKU's production stages are set
- [BomAPIDOCS.md](BomAPIDOCS.md) - where a BOM line's stage is set

---

## Common errors (all APIs)

| Status | When | `message` |
|---|---|---|
| 400 | A line breaks one of the rules above | the message from the table in section 3 |
| 401 | Token missing, invalid or expired | `Authentication token is missing` / `Invalid or expired token` |
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | Wrong URL, or a uid that does not exist | `No API found for path: /api/v1/...` / `Production order not found with uid: ...` |
| 405 | Wrong HTTP method for the URL | `PUT method is not supported for this API` |
| 500 | Unexpected server error. Details are written to the server log, not returned | `Something went wrong` |

Errors use the same format as the other APIs: `status`, `message`, `errors` and `timestamp` (see [UserMasterAPIDOCS.md](UserMasterAPIDOCS.md#error-response-format)).
