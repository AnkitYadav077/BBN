# Material Requirements API

What an SR order needs buying and issuing: every material on every SKU's bill of material,
multiplied by how many of that SKU were ordered, and then added up across the whole order.

- **Base URL:** `https://erp-production-2e6f.up.railway.app/api/v1/material-requirements` - running it locally, the host is `http://localhost:8080` instead
- **Authentication:** Required. Send `Authorization: Bearer <token>` on every request. Get the token from `POST /public/v1/auth/login` (see [AuthAPIDOCS.md](AuthAPIDOCS.md)).
- **Who can use it:** Only a logged-in `SUPER_ADMIN` or `ADMIN`. Every other role gets `403`.

## How it works

**Only approved work counts, and only as it was approved.** Two copies are read, never the live
rows:

| Read | Taken when | So an edit to |
|---|---|---|
| The order's lines - SKU, qty, BOM type | the order was last approved | qty or BOM type does not move the figures until the order is approved again |
| Each BOM's lines | that BOM was last approved | a BOM does not move them until that BOM is approved again |

Call 1 lists every order that has **ever** been approved. An order edited since is no longer
approved but still has a last approved state, so it stays on the list with the figures that were
signed off. One that has **never** been approved has nothing to show and is not listed at all; ask
call 2 for it and it comes back with no SKUs.

```
SR-627 approved, qty 1200          ->  listed, 1200 worth of materials
someone changes qty to 2000        ->  isApprove goes false
                                   ->  still listed, still 1200 worth
an admin approves again            ->  listed, 2000 worth
```

That second part matters. Changing anything a BOM is made of sends it back for approval, and
until an admin approves it the requirements go on showing the numbers that were signed off:

```
BOM A approved, carton 0.05 a piece, 5% waste   ->  order of 1200 needs 63 Pcs
someone changes it to 0.08                      ->  BOM status goes false
                                                ->  requirements still say 63 Pcs
an admin approves                               ->  requirements say 100.8 Pcs
```

Each SKU carries `bomApproved` so a screen can say "this BOM is being revised" while still
showing the approved figures. The order's own `isApprove` (see
[SROrderAPIDOCS.md](SROrderAPIDOCS.md)) says the same thing about the order.

Note what this means for the lines call 2 returns: they are the lines **as approved**. A line
added since the last approval is not there yet, and one removed since is still there - the order
still needs what was signed off. `itemUid` points at the live line it was copied from, which may
no longer exist.

Nothing else is stored: the arithmetic is done fresh on every call, so a change in order
quantity shows up straight away.

Two calls:

| # | Method | Path | Purpose |
|---|---|---|---|
| 1 | GET | `/api/v1/material-requirements` | Every **approved** SR order, enough of each to pick one from a list |
| 2 | GET | `/api/v1/material-requirements/{orderUid}` | One order: each SKU with its materials, then the whole order added up |

### The sum

For every material on a SKU's BOM:

```
Reqd. qty  =  Unit qty  x  how many of the parent  x  (1 + Waste / 100)
```

- **Unit qty** is the BOM line's quantity - how much of the material **one** of the thing it is
  listed on takes.
- **How many of the parent** is that SKU's quantity on the order line for a line off the SKU's own
  BOM. For a line inside a sub item it is that sub item's own `reqdQty`, so the sums compound down
  the tree.
- **Waste** is the BOM line's waste percentage, what is expected to be lost making it. No waste
  set counts as none.

So a carton at `0.05` per piece with `5%` waste, on an order line of `1200` pieces:

```
0.05 x 1200 x 1.05  =  63
```

Quantities come back with 4 decimal places.

### Which BOM a SKU is made to

The order line says, in its `bomType` (see [SROrderAPIDOCS.md](SROrderAPIDOCS.md)). A line is
given one when its order is approved, and can be moved to another of the SKU's types after that.
Nothing is chosen while the order is pending.

A SKU comes back with an empty `materials` list when its order is **still pending**, when the SKU
has **no BOM at all**, or when it has one that has **never been approved**. Any of those is the
signal that something has to happen before the order can be costed - it is not an error, and the
other SKUs on the order still work out normally.

A BOM approved before this release has no saved copy to read. Its live lines are used instead,
since those are what was approved, so nothing has to be re-approved after the upgrade.

### Sub items that are made here, not bought

A sub item on a BOM may be made in the factory rather than bought in, and then it has a
**BOM of its own** (see [SubItemBomAPIDOCS.md](SubItemBomAPIDOCS.md)). Where it does, that BOM is
opened too, and what it is made of comes back under the sub item - and again for any sub item on
that, as far down as it goes.

The sub item stays in the list. That many of it still have to be made, and making them is what
needs the materials below it, so both are requirements:

```
Duck Fabric   0.22 x 1200 x 1.05   =  277.2000 Kg    level 0
  Cotton 20s  1.1  x 277.2 x 1.10  =  335.4120 Kg    level 1
Carton        0.05 x 1200 x 1.05   =   63.0000 Pcs   level 0
```

Each line carries `level` and `parent`, so a screen can indent. A top level line has `level` 0
and `parent: null`; the yarn above has `level` 1 and `parent: "Duck Fabric"`.

Note what `unitQty` means one level in: `1.1` is per **one Kg of fabric**, not per cushion. The
multiplying is already done - `reqdQty` is always the real figure.

A sub item is left unopened, with nothing under it, when it has no BOM, or has one that has
**never been approved**. It still appears as a requirement.

Loops cannot happen - a sub item BOM that would close one is refused when it is saved - and the
walk stops at 10 levels whatever happens, so the screen cannot hang.

### How the totals are grouped

A material is one row of the totals when it is the **same material, in the same colour, in the
same unit**. Everything else splits:

- the same yarn in two colours is two rows, because they are bought apart;
- the same carton on two SKUs is one row, naming both SKUs in `usedIn`.

**Depth does not split a total.** A yarn needed straight off a SKU's BOM and the same yarn needed
inside a sub item on it are one row, added together - it is one yarn to buy either way. The totals
are flat and carry no `level`.

---

## 1. Every SR order

**Request**

```
GET /api/v1/material-requirements
```

Every order that has ever been approved, with the figures from its last approval.

**Success: `200 OK`**

```json
[
  {
    "srUid": "01M6863DZ2PPWRP53DJ3S9YPX8",
    "srNo": "SR-627",
    "orderDate": "2026-10-21",
    "buyerOrderNo": "201151",
    "buyerCode": "DUNELM",
    "buyer": "Dunelm, UK",
    "styles": 2,
    "orderQty": 2000.000
  }
]
```

| Field | Type | Description |
|---|---|---|
| `srUid` | String | The order's uid - pass this to call 2 |
| `srNo` | String | The internal order number, shown with its prefix, e.g. `SR-627` |
| `orderDate` | Date / null | `yyyy-MM-dd` |
| `buyerOrderNo` | String | The buyer's own order number - the PO number |
| `buyerCode` | String | The buyer's code |
| `buyer` | String | The buyer's name |
| `styles` | Number | How many **different** SKUs the order covers |
| `orderQty` | Number | Every line's quantity added together |

`[]` when no order has ever been approved. There is no filter or paging yet.

`styles` and `orderQty` are counted off the approved copy too, so the header always agrees
with the lines call 2 returns.

**Errors**

| Status | When | `message` |
|---|---|---|
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |

---

## 2. One order's requirements

**Request**

```
GET /api/v1/material-requirements/01M6863DZ2PPWRP53DJ3S9YPX8
```

The uid is the **SR order's** uid, the `srUid` from call 1. It works for any order, but what comes
back is the order **as last approved**:

- never approved - `skus` and `totals` are both `[]`. There is nothing signed off to work from;
- approved - the approved lines and their materials;
- approved and edited since - still the approved lines, not the edited ones.

**Success: `200 OK`**

```json
{
  "srUid": "01M6863DZ2PPWRP53DJ3S9YPX8",
  "srNo": "SR-627",
  "orderDate": "2026-10-21",
  "buyerOrderNo": "201151",
  "buyerCode": "DUNELM",
  "buyer": "Dunelm, UK",
  "styles": 2,
  "orderQty": 2000.000,
  "skus": [
    {
      "itemUid": "01M6863E0HQ2WYQ1VHM4N2PX8D",
      "sku": "CUS-4343",
      "skuUid": "01M6862X3QBT7VZVB1S0782G0Q",
      "styleName": "Jersey Bobble Cushion",
      "colour": "Ivory",
      "size": "45 X 45 Cms",
      "imagePath": null,
      "imageUrl": null,
      "orderQty": 1200.000,
      "bomType": "A",
      "bomApproved": true,
      "materials": [
        {
          "material": "Duck Fabric",
          "materialUid": "01M6862WR5F0EWFR5P3K1D8T90",
          "materialType": "SUB_ITEM",
          "colour": "Ivory",
          "size": "58 Inch",
          "stage": "Cutting",
          "dyed": false,
          "unitQty": 0.2200,
          "waste": 5.00,
          "reqdQty": 277.2000,
          "unit": "Kg",
          "level": 0,
          "parent": null,
          "parentUid": null
        },
        {
          "material": "Cotton 20s",
          "materialUid": "01M6862WR5F0EWFR5P3K1D8T91",
          "materialType": "YARN",
          "colour": "Ivory",
          "size": null,
          "stage": "Weaving",
          "dyed": true,
          "unitQty": 1.1000,
          "waste": 10.00,
          "reqdQty": 335.4120,
          "unit": "Kg",
          "level": 1,
          "parent": "Duck Fabric",
          "parentUid": "01M6862WR5F0EWFR5P3K1D8T90"
        },
        {
          "material": "Carton",
          "materialUid": "01M6862WR5F0EWFR5P3K1D8T7Y",
          "materialType": "ACCESSORIES",
          "colour": null,
          "size": "46X46X22 CM",
          "stage": "Packing",
          "dyed": false,
          "unitQty": 0.0500,
          "waste": 5.00,
          "reqdQty": 63.0000,
          "unit": "Pcs",
          "level": 0,
          "parent": null,
          "parentUid": null
        }
      ]
    }
  ],
  "totals": [
    {
      "material": "Carton",
      "materialUid": "01M6862WR5F0EWFR5P3K1D8T7Y",
      "materialType": "ACCESSORIES",
      "colour": null,
      "size": "46X46X22 CM",
      "usedIn": ["CUS-4343", "CUS-4545"],
      "totalReqdQty": 105.0000,
      "unit": "Pcs"
    }
  ],
  "materialStatus": [
    {
      "material": "Carton",
      "materialUid": "01M6862WR5F0EWFR5P3K1D8T7Y",
      "materialType": "ACCESSORIES",
      "colour": null,
      "unit": "Pcs",
      "reqdQty": 105.0000,
      "poNo": "PO/2627/000001",
      "vendor": "Acme Packaging",
      "vendorUid": "01M6862WR5F0EWFR5P3K1D8T7Z",
      "subItemType": null,
      "poDate": "2026-11-03",
      "poCreatedDate": "2026-11-03T18:33:58",
      "poApproved": false,
      "orderQty": 60.0000,
      "orderBalance": 45.0000
    }
  ]
}
```

The top of the response is the same as one row of call 1, so the header can be drawn from
either.

### `skus[]` - one per order line

| Field | Type | Description |
|---|---|---|
| `itemUid` | String | `uid` of the live order line this was copied from, for `PATCH /sr-orders/{uid}/items/{itemUid}`. A line removed since the last approval still appears here, and then this uid no longer exists |
| `sku` / `skuUid` | String | Item code and uid of the SKU |
| `styleName` | String | Style name of the SKU |
| `colour` / `size` | String / null | The SKU's own colour and size |
| `imagePath` / `imageUrl` | String / null | The SKU's picture; `null` when it has none (see [SKUMasterAPIDOCS.md](SKUMasterAPIDOCS.md#images)) |
| `orderQty` | Number / null | How many of this SKU were ordered - what every `reqdQty` below is multiplied by |
| `bomType` | String / null | Which BOM it was approved against; `null` when the SKU had no BOM at the time, and then the SKU's most recent BOM is used if one has been made since |
| `bomApproved` | Boolean | Whether that BOM is approved **right now**. `false` means someone is part way through changing it - the `materials` below are still the approved ones |
| `materials` | Array | What this SKU needs; `[]` when it has no BOM |

### `materials[]` - one per BOM line

| Field | Type | Description |
|---|---|---|
| `material` | String | The material's name - the **Pattern** column |
| `materialUid` | String | Its uid in the yarn, sub item or accessories master |
| `materialType` | String | `YARN`, `SUB_ITEM` or `ACCESSORIES` - which master `materialUid` belongs to |
| `colour` | String / null | For yarn, the colour the BOM asks for, or the one the yarn is filed under; for a sub item, its own colour; always `null` for an accessory, which has no colour |
| `size` | String / null | The sub item's or accessory's size; always `null` for yarn, which has no size |
| `stage` | String / null | The production stage the material is used at |
| `dyed` | Boolean | The yarn line's dyeing flag; always `false` for the other two |
| `unitQty` | Number | How much **one of what this line hangs off** takes - one piece of the SKU at `level` 0, one of the parent sub item below that |
| `waste` | Number | The waste percentage; `0.00` when none is set |
| `reqdQty` | Number | `unitQty x parent qty x (1 + waste / 100)`. At `level` 0 the parent qty is the SKU's order qty; below that it is the parent line's own `reqdQty` |
| `unit` | String / null | The unit the BOM line names, or the one the material is normally measured in |
| `level` | Number | How deep the line sits. `0` is straight off the SKU's BOM, `1` is inside a sub item on it, and so on |
| `parent` | String / null | The name of the material this line is needed for; `null` at `level` 0 |
| `parentUid` | String / null | That material's uid; `null` at `level` 0 |

### `totals[]` - the whole order added up

| Field | Type | Description |
|---|---|---|
| `material` / `materialUid` / `materialType` | String | As above |
| `colour` / `size` | String / null | As above |
| `usedIn` | Array | The item codes of every SKU that needs it, in the order they appear |
| `totalReqdQty` | Number | Every SKU's `reqdQty` for this material added together |
| `unit` | String / null | As above |

### `materialStatus[]` - what has been bought against each material

Below the totals, the same materials again - this time beside the purchase orders cut for them
(see [PurchaseOrderAPIDOCS.md](YarnPurchaseOrderAPIDOCS.md)).

**One row per purchase order, not per material.** 180 Kg bought from four vendors is four rows,
each naming its own order and what was bought on it, with the material and the required quantity
repeated on all four.

For a **sub item** the split goes one finer: a row per order *and per way it was bought*. One
order that job worked 120 and bought 80 of the same sub item gives two rows, both naming that
one order, because they are two different things being bought rather than one of 200. See
[YarnPurchaseOrderAPIDOCS.md](YarnPurchaseOrderAPIDOCS.md#sub-items-bought-or-sent-out-to-be-made).

```json
"materialStatus": [
  {
    "material": "2/6 jute",
    "materialUid": "01M6862X3QBT7VZVB1S0782G0Q",
    "materialType": "YARN",
    "colour": "Black",
    "unit": "KG",
    "reqdQty": 180.0000,
    "poNo": "PO/2627/000001",
    "vendor": "Acme Yarns",
    "vendorUid": "01M6862WR5F0EWFR5P3K1D8T7Y",
    "subItemType": null,
    "poDate": "2026-11-03",
    "poCreatedDate": "2026-11-03T18:33:58",
    "poApproved": false,
    "orderQty": 80.0000,
    "orderBalance": 40.0000
  },
  {
    "material": "2/6 jute",
    "materialUid": "01M6862X3QBT7VZVB1S0782G0Q",
    "materialType": "YARN",
    "colour": "Black",
    "unit": "KG",
    "reqdQty": 180.0000,
    "poNo": "PO/2627/000002",
    "vendor": "Bharat Fibres",
    "vendorUid": "01M6862WR5F0EWFR5P3K1D8T90",
    "subItemType": null,
    "poDate": "2026-11-04",
    "poCreatedDate": "2026-11-04T09:12:04",
    "poApproved": true,
    "orderQty": 60.0000,
    "orderBalance": 40.0000
  }
]
```

| Field | Type | Description |
|---|---|---|
| `material` / `materialUid` / `materialType` | String | The material, repeated on each of its rows |
| `colour` / `unit` | String / null | As on the totals |
| `reqdQty` | Number | What the whole order needs. The same on each of the material's rows |
| `poNo` | String / null | The purchase order this row is for; `null` when nothing has been ordered yet |
| `vendor` / `vendorUid` | String / null | Who it was ordered from; `null` with `poNo` |
| `subItemType` | String / null | For a **sub item**, whether that order job worked it or bought it - `JOB_WORK` or `PURCHASE`. Always `null` for yarn and accessories, and `null` on a sub item order where nobody said |
| `poDate` | Date / null | The date written on that purchase order, `yyyy-MM-dd`. Nobody has to fill it in, so it can be `null` even when there is an order |
| `poCreatedDate` | DateTime / null | When the order was actually cut here, `yyyy-MM-ddTHH:mm:ss`. Always there when there is an order - use it when `poDate` is empty |
| `poApproved` | Boolean | Whether **that** purchase order is approved. `false` on a row with no order |
| `orderQty` | Number | How much that one purchase order bought. `0` on a row with no order |
| `orderBalance` | Number | How much of the material is **still to order**. The same on each of its rows - it answers "how much more to buy", not "how much after this one" |

A material nothing has been ordered for yet gets **one** row, with `poNo`, `vendor` and
`vendorUid` all `null`, `orderQty` `0` and `orderBalance` equal to `reqdQty`. That way this is a
status of everything the order needs, not only of what has been started.

**An order counts before it is approved.** A quantity promised to a vendor is not available to
promise again, so `orderBalance` drops as soon as the order is cut. `poApproved` is there so a
screen can still tell a committed order from a signed-off one.

`materialStatus` is `[]` whenever `totals` is - there is nothing to report the status of.

**Errors**

| Status | When | `message` |
|---|---|---|
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No order with this uid | `SR order not found with uid: NOPE123` |

---

## A worked example

Two SKUs on one order, sharing a carton and a zip:

```
CUS-4343  Jersey Bobble Cushion   order qty 1200   BOM A
  Polysheet      0.005  x 1200 x 1.05  =     6.30  Kg
  Duck Fabric    0.22   x 1200 x 1.00  =   264.00  Kg
  Zipper 3No     1      x 1200 x 1.00  =  1200.00  Pcs
  Carton         0.05   x 1200 x 1.05  =    63.00  Pcs

CUS-4545  Plain Cushion           order qty 800    BOM A
  Polysheet      0.005  x  800 x 1.05  =     4.20  Kg
  Zipper 3No     1      x  800 x 1.00  =   800.00  Pcs
  Carton         0.05   x  800 x 1.05  =    42.00  Pcs

TOTAL REQUIRED MATERIALS
  Polysheet      CUS-4343, CUS-4545        10.50  Kg
  Duck Fabric    CUS-4343                 264.00  Kg
  Zipper 3No     CUS-4343, CUS-4545      2000.00  Pcs
  Carton         CUS-4343, CUS-4545       105.00  Pcs
```

Duck Fabric is on one SKU only, so its total names one SKU. The carton is on both, so its total
is `63 + 42` and names both.

---

## Common errors (all APIs)

| Status | When | `message` |
|---|---|---|
| 401 | Token missing, invalid or expired | `Authentication token is missing` / `Invalid or expired token` |
| 404 | Wrong URL, for example a typo in the path | `No API found for path: /api/v1/...` |
| 405 | Wrong HTTP method for the URL, for example `POST` | `POST method is not supported for this API` |
| 500 | Unexpected server error. Details are written to the server log, not returned | `Something went wrong` |

Errors use the same format as the other APIs: `status`, `message`, `errors` and `timestamp` (see [UserMasterAPIDOCS.md](UserMasterAPIDOCS.md#error-response-format)).
