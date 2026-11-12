# Sub Item BOM API

What a **sub item** is made of. Many sub items are not bought in - they are made in the factory
out of yarn and out of smaller sub items - and this is where that is written down.

- **Base URL:** `https://erp-production-2e6f.up.railway.app/api/v1/sub-item-boms` - running it locally, the host is `http://localhost:8080` instead
- **Authentication:** Required. Send `Authorization: Bearer <token>` on every request. Get the token from `POST /public/v1/auth/login` (see [AuthAPIDOCS.md](AuthAPIDOCS.md)).
- **Who can use it:** Only a logged-in `SUPER_ADMIN` or `ADMIN`. Every other role gets `403`.

## How it differs from a SKU's BOM

It is the same idea one level down, with three differences:

| | SKU BOM ([BomAPIDOCS.md](BomAPIDOCS.md)) | Sub item BOM |
|---|---|---|
| How many | Up to four, `A` to `D` | **One** |
| `type` field | Required, `A`-`D` | **Does not exist** |
| Kinds of line | Yarn, sub item, accessory | **Yarn and sub item only** |

There is no `type` because the letters on a SKU's BOM exist so an order line can pick between
ways of making the same SKU, and a sub item is not ordered. One sub item, one BOM. Asking for a
second gets `409`.

There are no accessories because accessories are packing and trim - they belong to the finished
SKU, not to a component of it.

## Why it matters

A SKU's BOM that lists a sub item is made of this in turn. Order 1200 cushions, each needing
`0.22` of duck fabric, and `264 Kg` of fabric is needed - and if that fabric has a BOM of its
own, the yarn to make those 264 Kg is needed too. Material requirements open the whole tree and
show every level (see [MaterialRequirementAPIDOCS.md](MaterialRequirementAPIDOCS.md)).

So a sub item BOM is not a record kept for its own sake. Approving one changes what every order
using that sub item needs.

### It is a tree, and it may not loop

A sub item BOM can name another sub item, which can name another again, as deep as it goes.

What it cannot do is come back round. A sub item cannot be in its own BOM, and A cannot be made
of B while B is made of A. Either is refused when the line is saved:

```
Sub item Duck Fabric cannot be part of its own BOM
Sub item Tape is already made from Panel, so it cannot be part of its BOM
```

The whole tree below the sub item being added is checked, not just the one line, so a loop three
or four levels round is caught as well.

### Approval

A new BOM starts **unapproved** (`status: false`). An admin or super admin approves it with
section 4.

**Approving takes a copy.** Material requirements read that copy, never the live lines, so
changing what a sub item is made of cannot move the numbers under a placed order until an admin
has approved the change. Anything that changes the lines - adding one, editing one, removing one -
sets `status` back to `false` automatically, and the requirements go on showing the approved
figures until it is approved again. Editing only the `remarks` does not, because a note about a
BOM does not change the BOM.

A BOM that has **never** been approved contributes nothing: the sub item still shows as a
requirement, but nothing appears under it.

Every create, update and delete is written to the audit log (see [AuditLogAPIDOCS.md](AuditLogAPIDOCS.md)).

## The APIs

| # | Method | Path | Purpose |
|---|---|---|---|
| 1 | POST | `/api/v1/sub-item-boms` | Create a BOM, with or without its lines |
| 2 | GET | `/api/v1/sub-item-boms` | Every sub item BOM |
| 3 | GET | `/api/v1/sub-item-boms/{uid}` | One BOM |
| 4 | PATCH | `/api/v1/sub-item-boms/{uid}/approve` | Approve it |
| 5 | GET | `/api/v1/sub-item-boms/approved` | The approved ones |
| 6 | GET | `/api/v1/sub-item-boms/unapproved` | The ones still waiting |
| 7 | GET | `/api/v1/sub-item-boms/by-sub-item/{subItemUid}` | The BOM of one sub item |
| 8 | PATCH | `/api/v1/sub-item-boms/{uid}` | Change remarks or status |
| 9 | DELETE | `/api/v1/sub-item-boms/{uid}` | Delete it and its lines |
| 10 | GET / POST | `/api/v1/sub-item-boms/{uid}/yarns` | List or add yarn lines |
| 11 | PATCH / DELETE | `/api/v1/sub-item-boms/{uid}/yarns/{lineUid}` | Change or remove one yarn line |
| 12 | GET / POST | `/api/v1/sub-item-boms/{uid}/sub-items` | List or add sub item lines |
| 13 | PATCH / DELETE | `/api/v1/sub-item-boms/{uid}/sub-items/{lineUid}` | Change or remove one sub item line |

---

## 1. Create a BOM

**Request**

```
POST /api/v1/sub-item-boms
```

```json
{
  "subItemUid": "01M6862WR5F0EWFR5P3K1D8T7Y",
  "remarks": "Standard weave",
  "yarns": [
    {
      "yarnUid": "01M6862X3QBT7VZVB1S0782G0Q",
      "qty": 1.1,
      "waste": 10,
      "unitUid": "01M6862WR5F0EWFR5P3K1D8T80",
      "pstageUid": "01M6862WR5F0EWFR5P3K1D8T81",
      "colourUid": "01M6862WR5F0EWFR5P3K1D8T82",
      "isDyeing": true,
      "isConing": false
    }
  ],
  "subItems": [
    {
      "subItemUid": "01M6862WR5F0EWFR5P3K1D8T83",
      "qty": 2,
      "waste": 0,
      "unitUid": "01M6862WR5F0EWFR5P3K1D8T80",
      "pstageUid": "01M6862WR5F0EWFR5P3K1D8T81"
    }
  ]
}
```

Both lists are optional and independent: send one, both or neither. A BOM with no lines at all is
still a BOM, and lines can be added afterwards through sections 10 to 13.

| Field | Required | Rules |
|---|---|---|
| `subItemUid` | Yes | `uid` of an existing sub item; `404` if it does not exist, `409` if it already has a BOM |
| `remarks` | No | Up to 500 characters |
| `yarns` | No | See the yarn line fields below |
| `subItems` | No | See the sub item line fields below |

`status` is not accepted here. A BOM always starts unapproved.

### Yarn line fields

These are the same fields as a yarn line on a SKU's BOM.

| Field | Required | Rules |
|---|---|---|
| `yarnUid` | Yes | `uid` of an existing yarn; `404` if it does not exist |
| `qty` | Yes | 0 or more, up to 4 decimals. How much of the yarn **one** of the sub item takes |
| `waste` | No | 0 to 100, up to 2 decimals. The percentage expected to be lost. Not sent counts as none |
| `unitUid` | No | The unit this line is measured in. Not sent, the yarn's own unit is used |
| `pstageUid` | No | The production stage the yarn is consumed at |
| `colourUid` | No | The colour this BOM needs the yarn in. Not sent, the yarn's own colour is used |
| `isDyeing` | No | Default `false` |
| `isConing` | No | Default `false` |

### Sub item line fields

| Field | Required | Rules |
|---|---|---|
| `subItemUid` | Yes | `uid` of an existing sub item; `404` if it does not exist. **Cannot be this BOM's own sub item, or anything that is already made from it** |
| `qty` | Yes | 0 or more, up to 4 decimals. How many of it **one** of the owning sub item takes |
| `waste` | No | 0 to 100, up to 2 decimals |
| `unitUid` | No | Not sent, the sub item's own unit is used |
| `pstageUid` | No | The production stage it is consumed at |

**Success: `201 Created`**

```json
{
  "id": 1,
  "uid": "01M6863DZ2PPWRP53DJ3S9YPX8",
  "subItem": "Duck Fabric",
  "subItemUid": "01M6862WR5F0EWFR5P3K1D8T7Y",
  "colour": "Ivory",
  "size": "58 Inch",
  "materialType": "Fabric",
  "unit": "Kg",
  "status": false,
  "remarks": "Standard weave",
  "yarns": [
    {
      "uid": "01M6863E0HQ2WYQ1VHM4N2PX8D",
      "yarn": "Cotton 20s",
      "yarnUid": "01M6862X3QBT7VZVB1S0782G0Q",
      "yarnCode": "CTN-20",
      "qty": 1.1000,
      "waste": 10.00,
      "unit": "Kg",
      "unitUid": "01M6862WR5F0EWFR5P3K1D8T80",
      "pstage": "Weaving",
      "pstageUid": "01M6862WR5F0EWFR5P3K1D8T81",
      "colour": "Ivory",
      "colourUid": "01M6862WR5F0EWFR5P3K1D8T82",
      "isDyeing": true,
      "isConing": false
    }
  ],
  "subItems": [],
  "createdDate": "2026-11-02T14:33:58",
  "lastModifiedDate": null
}
```

| Field | Type | Description |
|---|---|---|
| `uid` | String | Use this in every other URL on this page |
| `subItem` / `subItemUid` | String | The sub item this BOM is for |
| `colour` / `size` / `materialType` / `unit` | String / null | Copied from the sub item master, so a screen needs no second call |
| `status` | Boolean | `false` until an admin approves it |
| `yarns` / `subItems` | Array | The lines, in the order they were added |

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | A line would put a sub item inside its own BOM | `Sub item Duck Fabric cannot be part of its own BOM` |
| 400 | A line would close a longer loop | `Sub item Tape is already made from Panel, so it cannot be part of its BOM` |
| 404 | No sub item, yarn, unit, stage or colour with that uid | `Sub item not found with uid: NOPE123` |
| 409 | The sub item already has a BOM | `Sub item BOM already exists with subItem: Duck Fabric` |

---

## 2-3. Read them

```
GET /api/v1/sub-item-boms
GET /api/v1/sub-item-boms/{uid}
```

Section 2 returns an array in the same shape as section 1's response, `[]` when there are none.
Section 3 returns one, or `404`.

---

## 4. Approve a BOM

**Request**

```
PATCH /api/v1/sub-item-boms/01M6863DZ2PPWRP53DJ3S9YPX8/approve
```

No body. Returns the BOM with `status: true`.

Approving takes the copy the material requirements read. Approving one that is already approved
changes nothing and writes no audit entry, so the button can safely be pressed twice.

**Errors**

| Status | When | `message` |
|---|---|---|
| 404 | No BOM with this uid | `Sub item BOM not found with uid: NOPE123` |

---

## 5-6. By approval state

```
GET /api/v1/sub-item-boms/approved
GET /api/v1/sub-item-boms/unapproved
```

Arrays in the same shape as section 2. `/unapproved` is the queue an admin works through - it
holds both BOMs that have never been approved and ones sent back by an edit.

---

## 7. The BOM of one sub item

**Request**

```
GET /api/v1/sub-item-boms/by-sub-item/01M6862WR5F0EWFR5P3K1D8T7Y
```

The same single BOM as section 3, found by the **sub item's** uid rather than the BOM's - which
is what a screen showing a sub item has to hand.

**Errors**

| Status | When | `message` |
|---|---|---|
| 404 | The sub item has no BOM - it is bought in rather than made | `Sub item BOM not found with subItemUid: 01M...` |
| 404 | No sub item with that uid at all | `Sub item not found with uid: NOPE123` |

---

## 8. Change remarks or status

**Request**

```
PATCH /api/v1/sub-item-boms/01M6863DZ2PPWRP53DJ3S9YPX8
```

```json
{ "remarks": "Revised weave", "status": false }
```

Only the fields sent change. The sub item cannot be changed - a BOM belongs to the sub item it was
made for - and the lines are not accepted here; use sections 10 to 13.

| Field | Required | Rules |
|---|---|---|
| `remarks` | No | Up to 500 characters |
| `status` | No | `true` or `false`. Setting it `true` here marks it approved **without** taking a fresh copy, so use section 4 to approve |

---

## 9. Delete a BOM

```
DELETE /api/v1/sub-item-boms/01M6863DZ2PPWRP53DJ3S9YPX8
```

Deletes the BOM and every line on it. Orders already using the sub item keep needing the sub item
itself; they simply stop showing what it is made of.

```json
{
  "status": 200,
  "message": "Sub item BOM deleted successfully with uid: 01M6863DZ2PPWRP53DJ3S9YPX8"
}
```

---

## 10-13. The lines

The lines live under the BOM. Neither kind has a resource of its own.

```
GET    /api/v1/sub-item-boms/{uid}/yarns
POST   /api/v1/sub-item-boms/{uid}/yarns
PATCH  /api/v1/sub-item-boms/{uid}/yarns/{lineUid}
DELETE /api/v1/sub-item-boms/{uid}/yarns/{lineUid}

GET    /api/v1/sub-item-boms/{uid}/sub-items
POST   /api/v1/sub-item-boms/{uid}/sub-items
PATCH  /api/v1/sub-item-boms/{uid}/sub-items/{lineUid}
DELETE /api/v1/sub-item-boms/{uid}/sub-items/{lineUid}
```

- **GET** returns just that list of lines.
- **POST** takes one line, in the shape given in section 1, and returns the **whole BOM** so a
  screen can redraw from one response. `201`.
- **PATCH** takes the same fields, all optional - only what is sent changes - and returns the
  whole BOM.
- **DELETE** removes one line and returns a message.

**Every one of these except GET sets `status` back to `false`.** The BOM has changed, so it has to
be looked at again, and until it is the material requirements go on reading the last approved
copy.

A `PATCH` on a sub item line that changes `subItemUid` is checked for loops the same way a new
line is.

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | The line would make a loop | `Sub item Tape is already made from Panel, so it cannot be part of its BOM` |
| 404 | No line with that uid on this BOM | `Sub item BOM yarn line not found with uid: NOPE123` |
| 404 | No BOM with that uid | `Sub item BOM not found with uid: NOPE123` |

---

## A worked example

Duck Fabric is made here, out of yarn. A cushion is made out of the fabric.

```
SUB ITEM BOM: Duck Fabric            (approved)
  Cotton 20s      1.1 per Kg, 10% waste

SKU BOM A: CUS-4343 Jersey Bobble Cushion
  Duck Fabric     0.22 per piece, 5% waste
  Carton          0.05 per piece, 5% waste
```

An approved order for 1200 cushions then needs:

```
Duck Fabric   0.22 x 1200 x 1.05  =  277.2000  Kg
  Cotton 20s  1.1  x 277.2 x 1.10 =  335.4120  Kg
Carton        0.05 x 1200 x 1.05  =   63.0000  Pcs
```

The fabric is still a requirement - 277.2 Kg of it has to be made - and the yarn to make it is a
requirement too. Both appear, the yarn one level in.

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
