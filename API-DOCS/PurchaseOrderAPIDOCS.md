# Purchase Order API

Buying what an SR order needs. Pass the order, see what is still to buy, and cut an order on a
vendor for some or all of it.

- **Base URL:** `https://erp-production-2e6f.up.railway.app/api/v1/purchase-orders` - running it locally, the host is `http://localhost:8080` instead
- **Authentication:** Required. Send `Authorization: Bearer <token>` on every request. Get the token from `POST /public/v1/auth/login` (see [AuthAPIDOCS.md](AuthAPIDOCS.md)).
- **Who can use it:** Only a logged-in `SUPER_ADMIN` or `ADMIN`. Every other role gets `403`.

| # | Method | Path | Purpose |
|---|---|---|---|
| 1 | GET | `/api/v1/purchase-orders/requirements/{srOrderUid}?materialType=YARN` | **Start here.** What is left to buy |
| 2 | POST | `/api/v1/purchase-orders` | **Cut an order - one SR order or several, the same call.** [Single](#single-one-sr-order-per-save) / [Multiple](#multiple-several-sr-orders-in-one-save) / [Several suppliers](#several-suppliers-one-save-one-order-each) |
| 3 | GET | `/api/v1/purchase-orders` | All of them |
| 4 | GET | `/api/v1/purchase-orders/approved` | The approved ones |
| 5 | GET | `/api/v1/purchase-orders/unapproved` | The ones still waiting |
| 6 | GET | `/api/v1/purchase-orders/by-sr-order/{srOrderUid}` | Every order cut against one SR |
| 7 | GET | `/api/v1/purchase-orders/{uid}` | One |
| 8 | PATCH | `/api/v1/purchase-orders/{uid}/approve` | Approve one |
| 9 | PATCH | `/api/v1/purchase-orders/{uid}` | Change its header |
| 10 | DELETE | `/api/v1/purchase-orders/{uid}` | Delete one |

**One API, three kinds of material.** `materialType` takes `YARN`, `SUB_ITEM` or
`ACCESSORIES`, and every call on this page works the same for all three - the same endpoints,
the same request, the same rules about the balance. There is nothing separate to build or
integrate for each: change the one parameter.

```
GET /api/v1/purchase-orders/requirements/{srUid}?materialType=YARN
GET /api/v1/purchase-orders/requirements/{srUid}?materialType=ACCESSORIES
GET /api/v1/purchase-orders/requirements/{srUid}?materialType=SUB_ITEM
```

Each call returns **only** that kind, and the balances are kept apart - ordering a carton takes
nothing off the yarn.

What differs between them is only what the materials themselves have:

| | `colour` | `size` | `subItemType` | `bom` |
|---|---|---|---|---|
| `YARN` | the colour the BOM asks for | always `null` - yarn has no size | not allowed | never |
| `SUB_ITEM` | its own colour | its own size | `JOB_WORK` or `PURCHASE` | with `withBom=true` |
| `ACCESSORIES` | **always `null`** - an accessory has no colour | its own size | not allowed | never |

`usedIn` is the SKUs that need it, for all three.

### Sub items: bought, or sent out to be made

A sub item is either bought ready made or sent out to be made from material we supply.
`subItemType` on the order line says which - `JOB_WORK` or `PURCHASE`.

It sits on the **order line, not on the sub item master**, because it is decided each time
something is bought: the same panel can be job worked this month, when the shop is full, and
bought the next. Two orders for the same sub item can say different things, and both come off
the one balance. It is refused on a yarn or accessory line, where the question does not arise.

**`JOB_WORK` carries the raw material.** Sending work out means sending material with it, so the
order also records what went: the sub item's own BOM, times how many are being made. That list
is written when the order is cut and **kept as it was** - revising the BOM afterwards does not
change what a job worker was already promised.

A sub item with **no approved BOM** cannot be job worked, because nothing says what to send:

```
Cannot send Piping out for job work: it has no approved BOM, so there is nothing to say what
material to send
```

It can still be bought. `bomApproved` on each requirement row is how a screen knows to grey the
option out, or label the row "No approved BOM".

### Asking for the BOM with the requirements

Call 1 takes `withBom`:

```
GET /api/v1/purchase-orders/requirements/{srOrderUid}?materialType=SUB_ITEM&withBom=true
```

Each sub item then carries `bom`, the materials it is made of **per one of it**, waste already
included. Multiply by the quantity being ordered to get what goes out:

```
canvas: 1.0000 of the cone, 0.2000 of the cotton, per one
ordering 34  ->  34.0000 and 6.8000 go out with it
```

`withBom` defaults to `false`, and is ignored for yarn and accessories, which have no BOM of
their own.

A column a screen has no use for can simply be left out of it - an accessories screen with no
Colour and no Used in column is fine, the fields are just ignored. What must still go back
unchanged when cutting the order is `materialUid`, `colour` and `unit`, whatever they are: for
an accessory that means sending no `colour` at all, because the requirement row has none.

## The purchase order number

`poNo` is **generated here and never sent in** - `PO/2627/000001`.

```
PO / 2627 / 000001
     |      |
     |      the count, six digits
     the financial year the PO date falls in, two years' last digits
```

The financial year turns on **1 April**: an order dated 3 November 2026 is in 2026-27, so
`2627`. When no `poDate` is given, today's is used.

**The count never starts again.** Not in April, not ever - it is one past the highest ever used,
so a count used once is never used again whatever year sits in front of it. The column carries a
unique index, so even two orders created in the same instant cannot end up sharing a number: the
second is refused rather than quietly repeating the first.

**Six digits is a minimum, not a limit.** The numbers cannot run out and leave an order unable to
be cut - the 999999th is followed by `PO/2627/1000000`, and they simply grow a digit:

```
PO/2627/999999
PO/2627/1000000     seven digits, and on from there
```

So treat `poNo` as a string of unknown length rather than parsing a fixed six digits out of it.

This is **not** the buyer's PO. That one comes from the SR order and is on the response as
`buyerOrderNo`, and on call 1 as `poNo` - which is the buyer's, because call 1 is describing the
SR order rather than a purchase order.

## How it fits together

```
SR order approved
  -> its SKUs' approved BOMs say what each needs
  -> call 1 adds that up per material and takes off what is already ordered
  -> call 2 cuts an order for some of what is left
  -> call 1 again shows the smaller balance
```

### Required, ordered, balance

None of the three is stored. They are worked out every time they are asked for:

| | Where it comes from |
|---|---|
| **Required** | The approved copies of the SKUs' BOMs, times the approved order quantities. The same figures the material requirements screen shows (see [MaterialRequirementAPIDOCS.md](MaterialRequirementAPIDOCS.md)) |
| **Ordered** | Every purchase order line already cut against this SR order, added up - whatever vendor, approved or not |
| **Balance** | Required minus ordered, never below zero |

Storing them would mean two answers to one question, and the stored one going wrong the moment a
BOM is approved.

### One row per material, colour and unit

The requirement is added up **across every SKU on the order**. Two SKUs needing the same yarn is
one row, with the two requirements summed and both SKUs named in `usedIn`:

```
SKU TEST-A  1.5 a piece x 100 = 150
SKU TEST-B  0.3 a piece x 100 =  30
                                ---
one row, 2/6 jute               180   usedIn: ["TEST-A", "TEST-B"]
```

The same yarn in **two colours stays two rows**, because they are bought apart. Same for two
units. So `materialUid`, `colour` and `unit` together are what identify a row - send all three
back when ordering.

A sub item that is made in the factory is opened into what it is made of, so yarn needed to make
a sub item is in this list too.

### Pending orders count

An order counts against the balance as soon as it is cut, before anyone approves it. If it did
not, the same 180 Kg could be ordered twice while both orders sat waiting. **Deleting** the order
is what gives the quantity back.

### What cannot be done

**More than the requirement.** A line is refused if it would take the ordered quantity past what
is required, counting every other order. Two lines of the same request asking for the same
material are added together first, so they cannot slip past one at a time.

**A material the order does not need.** There is no balance to take it from, so it is refused
rather than quietly saved.

### What can

- **Split by vendor.** One order goes to one vendor. Cut three orders to buy 180 Kg from three.
- **Split over time.** Order two of the five materials now and the other three later, or 80 of
  the 180 now and the rest later. Nothing has to be covered in one go.

Every create, update and delete is written to the audit log (see [AuditLogAPIDOCS.md](AuditLogAPIDOCS.md)).

---

## 1. What is left to buy

**Request**

```
GET /api/v1/purchase-orders/requirements/01M6863DZ2PPWRP53DJ3S9YPX8?materialType=YARN
```

The uid is the **SR order's**. `materialType` defaults to `YARN`.

**Success: `200 OK`**

```json
{
  "srUid": "01M6863DZ2PPWRP53DJ3S9YPX8",
  "srNo": "SR-1",
  "poNo": "PO777",
  "orderDate": "2026-11-02",
  "exFactory": "2026-12-24",
  "deliveryBy": "2026-12-17",
  "buyerCode": "KMAET",
  "buyer": "KMAET, Australia",
  "materialType": "YARN",
  "items": [
    {
      "material": "2/6 jute",
      "materialUid": "01M6862X3QBT7VZVB1S0782G0Q",
      "materialType": "YARN",
      "usedIn": ["GTFT"],
      "colour": "Black",
      "size": null,
      "unit": "KG",
      "required": 12.0000,
      "ordered": 0.0000,
      "balance": 12.0000
    }
  ]
}
```

The header is the SR order's own: `poNo` here is the **buyer's PO** given when the SR was
created. It is not a purchase order number - those are generated when an order is cut, and look
like `PO/2627/000001`.

| Field | Type | Description |
|---|---|---|
| `material` / `materialUid` | String | The yarn, sub item or accessory |
| `materialType` | String | `YARN`, `SUB_ITEM` or `ACCESSORIES` |
| `usedIn` | Array | The item codes of every SKU on the order that needs it |
| `colour` / `size` / `unit` | String / null | From the approved BOM. **Send `colour` and `unit` back unchanged when ordering** |
| `bomApproved` | Boolean | Whether this material has an approved BOM of its own. Only a sub item ever does; a `false` here is the screen's "No approved BOM" |
| `bom` | Array | What the sub item is made of, **per one of it**. Only when the call asked with `withBom=true` |
| `required` | Number | Added up across the order |
| `ordered` | Number | Already cut, on any vendor, approved or not |
| `balance` | Number | What is left. Never below zero |

`items` is `[]` when the order has no approved BOM to work from, or when nothing of that material
type is needed.

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | `materialType` is something else | `materialType must be YARN, SUB_ITEM or ACCESSORIES` |
| 404 | No SR order with this uid | `SR order not found with uid: NOPE123` |

---

## 2. Cut a purchase order

**There is only this one call, and it does both.** What decides which is simply how many SR
orders the lines name:

| You want to | Do this | Worked example |
|---|---|---|
| Cut for **one** SR order | every line carries the same `srOrderUid` | [Single](#single-one-sr-order-per-save) |
| Cut for **several** SR orders in one save | lines carry **different** `srOrderUid` values | [Multiple](#multiple-several-sr-orders-in-one-save) |
| Buy from **several suppliers** | one call each - an order carries one supplier | [Several suppliers](#several-suppliers-one-save-one-order-each) |

Either way it is one save, so one PO number. Both are written out in full, request and response,
in section 2a below.

**Request**

```
POST /api/v1/purchase-orders
```

```json
{
  "poDate": "2026-11-03",
  "purchaseConcernUid": "01M6862WR5F0EWFR5P3K1D8T80",
  "deliverToUid": "01M6862WR5F0EWFR5P3K1D8T81",
  "remarks": "Shade card with first lot",
  "items": [
    {
      "srOrderUid": "01M6863DZ2PPWRP53DJ3S9YPX8",
      "vendorUid": "01M6862WR5F0EWFR5P3K1D8T7Y",
      "deliveryStartDate": "2026-11-10",
      "deliveryEndDate": "2026-11-18",
      "materialUid": "01M6862X3QBT7VZVB1S0782G0Q",
      "colour": "Black",
      "unit": "KG",
      "pstageUid": "01M6862WR5F0EWFR5P3K1D8T82",
      "qty": 12,
      "rate": 100,
      "gstPercent": 18
    }
  ]
}
```

| Field | Required | Rules |
|---|---|---|
| `poDate` | No | `yyyy-MM-dd` |
| `purchaseConcernUid` | No | `uid` of a user - who in the office is placing it |
| `deliverToUid` | No | `uid` of a plant unit - where the goods go |
| `remarks` | No | Up to 500 characters |
| `items` | Yes | At least one |

### Item fields

| Field | Required | Rules |
|---|---|---|
| `srOrderUid` | Yes | The SR order **this line** buys for. Lines of one save may name different ones |
| `vendorUid` | Yes | The supplier **this line** buys from. Lines of one save may name different ones, and **one order comes back per supplier** (see [VendorMasterAPIDOCS.md](VendorMasterAPIDOCS.md)) |
| `deliveryStartDate` / `deliveryEndDate` | No | `yyyy-MM-dd`. Every line naming the same supplier must carry the **same pair**, since they become that order's dates. The end cannot be before the start |
| `materialUid` | Yes | From the requirement row |
| `colour` | No | **From the requirement row, unchanged.** Leave out when that row's colour was `null` |
| `unit` | No | **From the requirement row, unchanged.** Leave out when that row's unit was `null` |
| `pstageUid` | No | The stage the material is wanted for |
| `subItemType` | No | **Sub items only**: `JOB_WORK` or `PURCHASE`, in any case. Refused on a yarn or accessory line. `JOB_WORK` needs the sub item to have an approved BOM |
| `qty` | Yes | More than 0, up to 4 decimals. **Cannot take the ordered quantity past the requirement** |
| `rate` | No | 0 or more, up to 4 decimals |
| `gstPercent` | No | 0 to 100 |

`materialUid`, `colour` and `unit` together say which requirement row is being filled. Send them
back exactly as call 1 gave them - a different colour spelling is a different row, and the call
is refused rather than guessed at.

**Success: `201 Created`**

```json
{
  "id": 1,
  "uid": "01M6863E0HQ2WYQ1VHM4N2PX8D",
  "poNo": "PO777",
  "srUid": "01M6863DZ2PPWRP53DJ3S9YPX8",
  "srNo": "SR-1",
  "buyerOrderNo": "PO777",
  "vendor": "Acme Yarns",
  "vendorUid": "01M6862WR5F0EWFR5P3K1D8T7Y",
  "vendorCode": "V-001",
  "poDate": "2026-11-03",
  "deliveryStartDate": "2026-11-10",
  "deliveryEndDate": "2026-11-18",
  "purchaseConcern": "Kashyap",
  "purchaseConcernUid": "01M6862WR5F0EWFR5P3K1D8T80",
  "deliverTo": "The Shivalika Rugs - Head Office",
  "deliverToUid": "01M6862WR5F0EWFR5P3K1D8T81",
  "remarks": "Shade card with first lot",
  "isApprove": false,
  "items": [
    {
      "uid": "01M6863E0HQ2WYQ1VHM4N2PX8E",
      "material": "2/6 jute",
      "materialUid": "01M6862X3QBT7VZVB1S0782G0Q",
      "materialType": "YARN",
      "colour": "Black",
      "unit": "KG",
      "pstage": "Dyeing",
      "pstageUid": "01M6862WR5F0EWFR5P3K1D8T82",
      "subItemType": null,
      "qty": 12.0000,
      "rate": 100.0000,
      "gstPercent": 18.00,
      "amount": 1200.00,
      "gstAmount": 216.00,
      "totalAmount": 1416.00,
      "materials": []
    }
  ],
  "amount": 1200.00,
  "gstAmount": 216.00,
  "totalAmount": 1416.00,
  "createdDate": "2026-11-03T18:33:58",
  "lastModifiedDate": null
}
```

### The three amounts

Given on each line and added up on the order:

```
amount      = qty x rate              1200.00     what the goods cost
gstAmount   = amount x gst / 100       216.00     the tax on top
totalAmount = amount + gstAmount      1416.00     what is payable
```

All three are worked out from `qty`, `rate` and `gstPercent`, rounded to 2 decimals.

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | More than the requirement has left. The SR order is named, because one save can cover several | `Cannot order 181 of 2/6 jute (Black) KG on SR-1: only 180 left to order (required 180, already ordered 0)` |
| 400 | A material the order does not need | `This SR order does not need material 01M... in colour Black and unit KG. Send the materialUid, colour and unit exactly as the requirements call gave them.` |
| 400 | The SR order has no approved BOM | `SR order SR-1 has nothing to buy: it has no approved BOM to work from` |
| 400 | The end date is before the start | `deliveryEndDate cannot be before deliveryStartDate` |
| 404 | No SR order, vendor, user, plant unit or stage with that uid | `Vendor not found with uid: NOPE123` |

---

## 2a. Single and multiple, end to end

Both ways written out in full - request and response. The same call does both; what tells them
apart is only how many SR orders the lines name.

### Single: one SR order per save

**Use this when the screen is cutting for one SR order.** Every line carries the same
`srOrderUid`.

Buying 12 Kg of one yarn for SR-1, from one supplier.

**Request**

```
POST /api/v1/purchase-orders
```

```json
{
  "vendorUid": "01M6862WR5F0EWFR5P3K1D8T7Y",
  "poDate": "2026-11-12",
  "deliveryStartDate": "2026-11-18",
  "deliveryEndDate": "2026-11-25",
  "purchaseConcernUid": "01M6862WR5F0EWFR5P3K1D8T80",
  "deliverToUid": "01M6862WR5F0EWFR5P3K1D8T81",
  "remarks": "Shade card with first lot",
  "items": [
    {
      "srOrderUid": "01M6863DZ2PPWRP53DJ3S9YPX8",
      "materialUid": "01M6862X3QBT7VZVB1S0782G0Q",
      "colour": "Black",
      "unit": "KG",
      "qty": 12,
      "rate": 100,
      "gstPercent": 18
    }
  ]
}
```

**Response: `201 Created`**

```json
{
  "id": 1,
  "uid": "01M6863E0HQ2WYQ1VHM4N2PX8D",
  "poNo": "PO/2627/000001",
  "srNos": ["SR-1"],
  "vendor": "Acme Yarns",
  "vendorUid": "01M6862WR5F0EWFR5P3K1D8T7Y",
  "vendorCode": "V-001",
  "poDate": "2026-11-12",
  "deliveryStartDate": "2026-11-18",
  "deliveryEndDate": "2026-11-25",
  "purchaseConcern": "Kashyap",
  "purchaseConcernUid": "01M6862WR5F0EWFR5P3K1D8T80",
  "deliverTo": "The Shivalika Rugs - Head Office",
  "deliverToUid": "01M6862WR5F0EWFR5P3K1D8T81",
  "remarks": "Shade card with first lot",
  "isApprove": false,
  "items": [
    {
      "uid": "01M6863E0HQ2WYQ1VHM4N2PX8E",
      "srUid": "01M6863DZ2PPWRP53DJ3S9YPX8",
      "srNo": "SR-1",
      "buyerOrderNo": "201151",
      "material": "2/6 jute",
      "materialUid": "01M6862X3QBT7VZVB1S0782G0Q",
      "materialType": "YARN",
      "colour": "Black",
      "unit": "KG",
      "pstage": null,
      "pstageUid": null,
      "subItemType": null,
      "qty": 12.0000,
      "rate": 100.0000,
      "gstPercent": 18.00,
      "amount": 1200.00,
      "gstAmount": 216.00,
      "totalAmount": 1416.00,
      "materials": []
    }
  ],
  "amount": 1200.00,
  "gstAmount": 216.00,
  "totalAmount": 1416.00,
  "createdDate": "2026-11-12T18:33:58",
  "lastModifiedDate": null
}
```

`srNos` has one entry, because the save covered one SR order. Everything else reads as it always
did.

### Multiple: several SR orders in one save

**Use this when the screen has lines piled up across SR orders.** The lines carry **different**
`srOrderUid` values - that is the only difference from the single case.

Here the buyer worked through SR-1, then SR-2, then SR-3 without saving, and pressed save once.
Three SR orders, three different `srOrderUid` values, one request, one PO number.

**Request**

```
POST /api/v1/purchase-orders
```

```json
{
  "vendorUid": "01M6862WR5F0EWFR5P3K1D8T7Y",
  "poDate": "2026-11-12",
  "deliveryStartDate": "2026-11-18",
  "deliveryEndDate": "2026-11-25",
  "remarks": "Three orders, one lot",
  "items": [
    {
      "srOrderUid": "01M6863DZ2PPWRP53DJ3S9YPX8",
      "materialUid": "01M6862X3QBT7VZVB1S0782G0Q",
      "colour": "Black",
      "unit": "KG",
      "qty": 80,
      "rate": 100,
      "gstPercent": 18
    },
    {
      "srOrderUid": "01M6863DZ2PPWRP53DJ3S9YPX9",
      "materialUid": "01M6862X3QBT7VZVB1S0782G0Q",
      "colour": "Black",
      "unit": "KG",
      "qty": 100,
      "rate": 100,
      "gstPercent": 18
    },
    {
      "srOrderUid": "01M6863DZ2PPWRP53DJ3S9YPY0",
      "materialUid": "01M6862X3QBT7VZVB1S0782G1R",
      "colour": "Natural",
      "unit": "KG",
      "qty": 30,
      "rate": 90,
      "gstPercent": 18
    }
  ]
}
```

Note what is **not** repeated: the vendor, the dates, the remarks. Those are the order's, filled
in once. Only `srOrderUid` varies line by line.

**Response: `201 Created`**

```json
{
  "id": 2,
  "uid": "01M6863E0HQ2WYQ1VHM4N2PX9A",
  "poNo": "PO/2627/000002",
  "srNos": ["SR-1", "SR-2", "SR-3"],
  "vendor": "Acme Yarns",
  "vendorUid": "01M6862WR5F0EWFR5P3K1D8T7Y",
  "vendorCode": "V-001",
  "poDate": "2026-11-12",
  "deliveryStartDate": "2026-11-18",
  "deliveryEndDate": "2026-11-25",
  "purchaseConcern": null,
  "purchaseConcernUid": null,
  "deliverTo": null,
  "deliverToUid": null,
  "remarks": "Three orders, one lot",
  "isApprove": false,
  "items": [
    {
      "uid": "01M6863E0HQ2WYQ1VHM4N2PX9B",
      "srUid": "01M6863DZ2PPWRP53DJ3S9YPX8",
      "srNo": "SR-1",
      "buyerOrderNo": "201151",
      "material": "2/6 jute",
      "materialUid": "01M6862X3QBT7VZVB1S0782G0Q",
      "materialType": "YARN",
      "colour": "Black",
      "unit": "KG",
      "pstage": null,
      "pstageUid": null,
      "subItemType": null,
      "qty": 80.0000,
      "rate": 100.0000,
      "gstPercent": 18.00,
      "amount": 8000.00,
      "gstAmount": 1440.00,
      "totalAmount": 9440.00,
      "materials": []
    },
    {
      "uid": "01M6863E0HQ2WYQ1VHM4N2PX9C",
      "srUid": "01M6863DZ2PPWRP53DJ3S9YPX9",
      "srNo": "SR-2",
      "buyerOrderNo": "201152",
      "material": "2/6 jute",
      "materialUid": "01M6862X3QBT7VZVB1S0782G0Q",
      "materialType": "YARN",
      "colour": "Black",
      "unit": "KG",
      "pstage": null,
      "pstageUid": null,
      "subItemType": null,
      "qty": 100.0000,
      "rate": 100.0000,
      "gstPercent": 18.00,
      "amount": 10000.00,
      "gstAmount": 1800.00,
      "totalAmount": 11800.00,
      "materials": []
    },
    {
      "uid": "01M6863E0HQ2WYQ1VHM4N2PX9D",
      "srUid": "01M6863DZ2PPWRP53DJ3S9YPY0",
      "srNo": "SR-3",
      "buyerOrderNo": "201153",
      "material": "2/6 cotton",
      "materialUid": "01M6862X3QBT7VZVB1S0782G1R",
      "materialType": "YARN",
      "colour": "Natural",
      "unit": "KG",
      "pstage": null,
      "pstageUid": null,
      "subItemType": null,
      "qty": 30.0000,
      "rate": 90.0000,
      "gstPercent": 18.00,
      "amount": 2700.00,
      "gstAmount": 486.00,
      "totalAmount": 3186.00,
      "materials": []
    }
  ],
  "amount": 20700.00,
  "gstAmount": 3726.00,
  "totalAmount": 24426.00,
  "createdDate": "2026-11-12T18:40:12",
  "lastModifiedDate": null
}
```

**One number, `PO/2627/000002`, for all three.** `srNos` lists them in the order the lines first
name them, and every line carries its own `srUid`, `srNo` and `buyerOrderNo`. The three totals at
the bottom are the whole order's, across every SR order on it.

### Several suppliers: one save, one order each

**A purchase order carries one supplier** - it is a document that gets sent to that supplier, so
one number addressed to three of them would mean each receiving a paper with the other two's
lines on it.

That does not mean several calls. `vendorUid` is **on the line**, so one save can name as many
suppliers as it likes, and the server writes **one order per supplier**:

```
one save  ->  lines naming 2 suppliers  ->  2 orders, 2 numbers
              lines naming 1 supplier   ->  1 order,  1 number
```

So the rule is: **as many PO numbers as there are different suppliers in the save.** SR orders
and suppliers are independent - one order may cover five SR orders, and a save may split across
three suppliers.

`deliveryStartDate` and `deliveryEndDate` are on the line too, beside the supplier, because each
supplier may have been promised a different week. **Every line naming the same supplier has to
carry the same pair**, since they become that one order's dates:

```
Every line for Acme Yarns has to carry the same deliveryStartDate and deliveryEndDate,
because they become the one order's dates
```

#### The request

Three SR orders, two suppliers, two delivery windows.

```json
{
  "poDate": "2026-11-12",
  "purchaseConcernUid": "01M6862WR5F0EWFR5P3K1D8T80",
  "deliverToUid": "01M6862WR5F0EWFR5P3K1D8T81",
  "remarks": "Split between two mills",
  "items": [
    {
      "srOrderUid": "01M6863DZ2PPWRP53DJ3S9YPX8",
      "vendorUid": "01M6862WR5F0EWFR5P3K1D8T7Y",
      "deliveryStartDate": "2026-11-18",
      "deliveryEndDate": "2026-11-25",
      "materialUid": "01M6862X3QBT7VZVB1S0782G0Q",
      "colour": "Black",
      "unit": "KG",
      "qty": 80,
      "rate": 100,
      "gstPercent": 18
    },
    {
      "srOrderUid": "01M6863DZ2PPWRP53DJ3S9YPX9",
      "vendorUid": "01M6862WR5F0EWFR5P3K1D8T7Y",
      "deliveryStartDate": "2026-11-18",
      "deliveryEndDate": "2026-11-25",
      "materialUid": "01M6862X3QBT7VZVB1S0782G0Q",
      "colour": "Black",
      "unit": "KG",
      "qty": 100,
      "rate": 100,
      "gstPercent": 18
    },
    {
      "srOrderUid": "01M6863DZ2PPWRP53DJ3S9YPY0",
      "vendorUid": "01M6862WR5F0EWFR5P3K1D8T90",
      "deliveryStartDate": "2026-12-05",
      "deliveryEndDate": "2026-12-15",
      "materialUid": "01M6862X3QBT7VZVB1S0782G0Q",
      "colour": "Black",
      "unit": "KG",
      "qty": 30,
      "rate": 98,
      "gstPercent": 18
    }
  ]
}
```

The first two lines name Acme and share a window; the third names Bharat with a later one. Note
`poDate`, `purchaseConcernUid`, `deliverToUid` and `remarks` are still written once, at the top -
they are the same on every order the save writes.

#### The response

**`201 Created` with two orders**, in the order the lines first named their suppliers:

```json
[
  {
    "id": 5,
    "uid": "01M6863E0HQ2WYQ1VHM4N2PXC1",
    "poNo": "PO/2627/000005",
    "srNos": ["SR-1", "SR-2"],
    "vendor": "Acme Yarns",
    "vendorUid": "01M6862WR5F0EWFR5P3K1D8T7Y",
    "vendorCode": "V-001",
    "poDate": "2026-11-12",
    "deliveryStartDate": "2026-11-18",
    "deliveryEndDate": "2026-11-25",
    "purchaseConcern": "Kashyap",
    "purchaseConcernUid": "01M6862WR5F0EWFR5P3K1D8T80",
    "deliverTo": "The Shivalika Rugs - Head Office",
    "deliverToUid": "01M6862WR5F0EWFR5P3K1D8T81",
    "remarks": "Split between two mills",
    "isApprove": false,
    "items": [
      {
        "uid": "01M6863E0HQ2WYQ1VHM4N2PXC2",
        "srUid": "01M6863DZ2PPWRP53DJ3S9YPX8",
        "srNo": "SR-1",
        "buyerOrderNo": "201151",
        "material": "2/6 jute",
        "materialUid": "01M6862X3QBT7VZVB1S0782G0Q",
        "materialType": "YARN",
        "colour": "Black",
        "unit": "KG",
        "pstage": null,
        "pstageUid": null,
        "subItemType": null,
        "qty": 80.0000,
        "rate": 100.0000,
        "gstPercent": 18.00,
        "amount": 8000.00,
        "gstAmount": 1440.00,
        "totalAmount": 9440.00,
        "materials": []
      },
      {
        "uid": "01M6863E0HQ2WYQ1VHM4N2PXC3",
        "srUid": "01M6863DZ2PPWRP53DJ3S9YPX9",
        "srNo": "SR-2",
        "buyerOrderNo": "201152",
        "material": "2/6 jute",
        "materialUid": "01M6862X3QBT7VZVB1S0782G0Q",
        "materialType": "YARN",
        "colour": "Black",
        "unit": "KG",
        "pstage": null,
        "pstageUid": null,
        "subItemType": null,
        "qty": 100.0000,
        "rate": 100.0000,
        "gstPercent": 18.00,
        "amount": 10000.00,
        "gstAmount": 1800.00,
        "totalAmount": 11800.00,
        "materials": []
      }
    ],
    "amount": 18000.00,
    "gstAmount": 3240.00,
    "totalAmount": 21240.00,
    "createdDate": "2026-11-12T18:50:04",
    "lastModifiedDate": null
  },
  {
    "id": 6,
    "uid": "01M6863E0HQ2WYQ1VHM4N2PXD1",
    "poNo": "PO/2627/000006",
    "srNos": ["SR-3"],
    "vendor": "Bharat Fibres",
    "vendorUid": "01M6862WR5F0EWFR5P3K1D8T90",
    "vendorCode": "V-002",
    "poDate": "2026-11-12",
    "deliveryStartDate": "2026-12-05",
    "deliveryEndDate": "2026-12-15",
    "purchaseConcern": "Kashyap",
    "purchaseConcernUid": "01M6862WR5F0EWFR5P3K1D8T80",
    "deliverTo": "The Shivalika Rugs - Head Office",
    "deliverToUid": "01M6862WR5F0EWFR5P3K1D8T81",
    "remarks": "Split between two mills",
    "isApprove": false,
    "items": [
      {
        "uid": "01M6863E0HQ2WYQ1VHM4N2PXD2",
        "srUid": "01M6863DZ2PPWRP53DJ3S9YPY0",
        "srNo": "SR-3",
        "buyerOrderNo": "201153",
        "material": "2/6 jute",
        "materialUid": "01M6862X3QBT7VZVB1S0782G0Q",
        "materialType": "YARN",
        "colour": "Black",
        "unit": "KG",
        "pstage": null,
        "pstageUid": null,
        "subItemType": null,
        "qty": 30.0000,
        "rate": 98.0000,
        "gstPercent": 18.00,
        "amount": 2940.00,
        "gstAmount": 529.20,
        "totalAmount": 3469.20,
        "materials": []
      }
    ],
    "amount": 2940.00,
    "gstAmount": 529.20,
    "totalAmount": 3469.20,
    "createdDate": "2026-11-12T18:50:04",
    "lastModifiedDate": null
  }
]
```

Two numbers, `PO/2627/000005` and `PO/2627/000006`, one per supplier. Each has its own delivery
window and its own totals; the save has no total of its own, because it is two documents.

#### Still all or nothing

The whole save is one transaction. One line over its SR order's balance and **neither order is
written**, however many suppliers were involved:

```json
{
  "status": 400,
  "message": "Cannot order 301 of 2/6 jute (Black) KG on SR-2: only 300 left to order (required 300, already ordered 0)",
  "timestamp": "2026-11-12T18:41:02"
}
```

The balance belongs to the **SR order, not to the supplier**, so splitting a save between two
suppliers is no way past the limit - both their lines are added up against the one balance.

### The difference in one table

| | One SR order | Several |
|---|---|---|
| Suppliers | one, so one order back | as many as the lines name, **one order back each** |
| Endpoint | `POST /api/v1/purchase-orders` | the same |
| Header | vendor, dates, remarks - once | the same, still once |
| `srOrderUid` | the same on every line | different per line |
| `poNo` | one | **still one** |
| `srNos` | one entry | one per SR order covered |
| Balance | comes off that SR order | each line off its own |
| A refusal | nothing saved | **nothing saved, not even the good lines** |

Cutting three one at a time is three saves, so three numbers. Cutting them together is one save,
so one number. Nothing else changes.

### What a bulk refusal looks like

The check runs per SR order. One line too many and the whole save is refused, with the SR order
named so the screen can point at the row:

```json
{
  "status": 400,
  "message": "Cannot order 301 of 2/6 jute (Black) KG on SR-2: only 300 left to order (required 300, already ordered 0)",
  "timestamp": "2026-11-12T18:41:02"
}
```

SR-1's and SR-3's lines were fine, and they were not saved either. Fix the one the message names
and send the whole list again.

---

## 3-7. Read them

```
GET /api/v1/purchase-orders                      every order
GET /api/v1/purchase-orders/approved             isApprove true
GET /api/v1/purchase-orders/unapproved           isApprove false - the approval queue
GET /api/v1/purchase-orders/by-sr-order/{uid}    every order cut against one SR order
GET /api/v1/purchase-orders/{uid}                one
```

The first four return arrays in the shape above, `[]` when there are none. The last returns one,
or `404`.

`by-sr-order` is the one that answers "who have we already bought this order's material from" -
all the vendors, in the order they were cut.

---

## 8. Approve a purchase order

```
PATCH /api/v1/purchase-orders/{uid}/approve
```

No body. Returns the order with `isApprove: true`.

Approving does **not** change any balance - the quantity came off when the order was cut.
Approving one already approved changes nothing and writes no audit entry.

---

## 9. Change the header

```
PATCH /api/v1/purchase-orders/{uid}
```

```json
{ "deliveryEndDate": "2026-11-25", "remarks": "split delivery" }
```

Takes `vendorUid`, `poDate`, `deliveryStartDate`, `deliveryEndDate`, `purchaseConcernUid`,
`deliverToUid` and `remarks`, all optional. Only what is sent changes. `poNo` is not among them -
it is generated once and stays.

**The lines and the SR order cannot be changed here.** Which materials are being bought, and how
much of each, is what the balance is worked out from - changing it means deleting the order and
cutting it again, so the quantity goes back first and is checked again.

---

## 10. Delete a purchase order

```
DELETE /api/v1/purchase-orders/{uid}
```

Deletes the order and its lines, and **gives their quantities back** to the balance. This is how
an order cut by mistake is undone, and the only way to change what is on one.

```json
{
  "status": 200,
  "message": "Purchase order deleted successfully with uid: 01M6863E0HQ2WYQ1VHM4N2PX8D"
}
```

---

## A worked example

```
SR-1, approved, two SKUs, both made of 2/6 jute
  TEST-A  1.5 a piece x 100  = 150
  TEST-B  0.3 a piece x 100  =  30
  required                     180 Kg

call 1   ->  required 180   ordered   0   balance 180
cut 80 to vendor A
call 1   ->  required 180   ordered  80   balance 100
cut 60 to vendor B
call 1   ->  required 180   ordered 140   balance  40
cut 41 to vendor C   ->  400, only 40 left to order
cut 40 to vendor C
call 1   ->  required 180   ordered 180   balance   0

delete vendor B's order
call 1   ->  required 180   ordered 120   balance  60
```

---

## Related

- [ProductionOrderAPIDOCS.md](ProductionOrderAPIDOCS.md) - giving out the work this material is used on
- [MaterialRequirementAPIDOCS.md](MaterialRequirementAPIDOCS.md) - what a whole SR order needs

---

## Common errors (all APIs)

| Status | When | `message` |
|---|---|---|
| 401 | Token missing, invalid or expired | `Authentication token is missing` / `Invalid or expired token` |
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | Wrong URL, for example a typo in the path | `No API found for path: /api/v1/...` |
| 405 | Wrong HTTP method for the URL | `PUT method is not supported for this API` |
| 500 | Unexpected server error. Details are written to the server log, not returned | `Something went wrong` |

Errors use the same format as the other APIs: `status`, `message`, `errors` and `timestamp` (see [UserMasterAPIDOCS.md](UserMasterAPIDOCS.md#error-response-format)).
