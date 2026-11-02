# BOM API

Manages bills of material: everything that goes into making a SKU, in three lists - the yarns,
the sub items and the accessories.

- **Base URL:** `https://erp-production-2e6f.up.railway.app/api/v1/boms` - running it locally, the host is `http://localhost:8080` instead
- **Content-Type:** `application/json` (in Postman: Body -> raw -> **JSON**, not Text)
- **Authentication:** Required. Send `Authorization: Bearer <token>` on every request. Get the token from `POST /public/v1/auth/login` (see [AuthAPIDOCS.md](AuthAPIDOCS.md)).
- **Who can use it:** Only a logged-in `SUPER_ADMIN` or `ADMIN`. Every other role gets `403`.

## How it works

A BOM belongs to one SKU and has a **type**: `A`, `B`, `C` or `D`. A SKU may have one of each,
so **four BOMs at most**. There is no counter to keep in step - the four types are all there are,
and the same type cannot be used twice on one SKU.

```
8PK + A    OK
8PK + B    OK
8PK + C    OK
8PK + D    OK
8PK + A    409  <- that type is taken
8PK + E    400  <- there is no type E
```

Lower case works: `a` means `A`.

### The three lists

| List | Points at | Extra fields |
|---|---|---|
| `yarns` | [YarnMasterAPIDOCS.md](YarnMasterAPIDOCS.md) | `colourUid`, `isDyeing`, `isConing` |
| `subItems` | [SubItemMasterAPIDOCS.md](SubItemMasterAPIDOCS.md) | - |
| `accessories` | [AccessoriesMasterAPIDOCS.md](AccessoriesMasterAPIDOCS.md) | - |

**All three are optional and independent.** Send all three at once, send one, or send none and
fill them in afterwards through the line APIs. A BOM with only yarns is still one BOM, not a
third of one.

Every line needs its material and a `qty`. The unit, the production stage and (for yarn) the
colour can be left out and added later.

Each line also carries a **`waste`** percentage - how much of that material is expected to be
lost making the SKU. It is what turns a quantity per piece into a quantity to buy; see
[MaterialRequirementAPIDOCS.md](MaterialRequirementAPIDOCS.md).

The same material may appear **more than once** on one BOM - the same yarn can be used at two
stages, or in two colours - so lines are not checked for duplicates.

### Approval

A new BOM comes back with `status: false`. An admin or super admin approves it with
`PATCH /api/v1/boms/{uid}/approve`, which sets `status` to `true`. It can be switched back with
an ordinary `PATCH` if it needs more work.

**Approving is what makes a BOM count.** It takes a copy of the lines as they stand, and that
copy is what [material requirements](MaterialRequirementAPIDOCS.md) and
[SR order BOM views](SROrderAPIDOCS.md) read. So:

- changing anything the BOM is made of - adding, editing or removing a line, or changing its
  type - sets `status` back to `false` and sends it for approval again;
- until it is approved, orders already placed go on using the last approved copy, so an edit
  cannot quietly move the numbers under them;
- approving again replaces the copy with what the lines say now.

Changing only the `remarks` does not send it back: a note about a BOM is not a change to the BOM.

The APIs on this page always show the **live** lines, the ones being edited. That is what they
are for.

Every create, update and delete is written to the audit log (see [AuditLogAPIDOCS.md](AuditLogAPIDOCS.md)),
filed under the SKU and type, e.g. `8PK / A`.

### What a BOM holds on to

While a BOM lists a yarn, sub item or accessory, **that master row cannot be deleted**, and a SKU
with any BOM cannot be deleted either:

```
Cannot delete yarn Cotton 2/20 because BOMs use it
Cannot delete SKU 8PK because it has a BOM
```

Deleting the BOM deletes all of its lines with it.

## Identifiers

| Field | Type | Example | Used by |
|---|---|---|---|
| `id` | Number | `1` | Internal database id (not used in any URL) |
| `uid` | String (ULID, 26 chars) | `01M63RC8CAKYMB7PYNX8YY5F23` | GET by uid, PATCH, DELETE |

## Endpoints

| # | Method | Path | Purpose |
|---|---|---|---|
| 1 | POST | `/api/v1/boms` | Create a BOM, with or without lines |
| 2 | GET | `/api/v1/boms` | Get all BOMs |
| 3 | GET | `/api/v1/boms/{uid}` | Get one BOM |
| 4 | GET | `/api/v1/skus/{skuUid}/boms` | Get every BOM of one SKU |
| 5 | GET | `/api/v1/boms/approved` | Approved BOMs |
| 6 | GET | `/api/v1/boms/unapproved` | BOMs still waiting |
| 7 | PATCH | `/api/v1/boms/{uid}/approve` | Approve a BOM |
| 8 | PATCH | `/api/v1/boms/{uid}` | Change type, remarks or status |
| 9 | DELETE | `/api/v1/boms/{uid}` | Delete a BOM and its lines |
| 10 | GET / POST | `/api/v1/boms/{uid}/yarns` | List / add a yarn line |
| 11 | PATCH / DELETE | `/api/v1/boms/{uid}/yarns/{lineUid}` | Change / remove one yarn line |
| 12 | GET / POST | `/api/v1/boms/{uid}/sub-items` | List / add a sub item line |
| 13 | PATCH / DELETE | `/api/v1/boms/{uid}/sub-items/{lineUid}` | Change / remove one sub item line |
| 14 | GET / POST | `/api/v1/boms/{uid}/accessories` | List / add an accessory line |
| 15 | PATCH / DELETE | `/api/v1/boms/{uid}/accessories/{lineUid}` | Change / remove one accessory line |

---

## BOM object (response)

```json
{
  "id": 1,
  "uid": "01M63RC8CAKYMB7PYNX8YY5F23",
  "type": "A",
  "sku": "8PK",
  "skuUid": "01M63R9AGQDBTCEENKGYG5F8NP",
  "styleName": "Eight Pack",
  "imagePath": "01M63R9AGQDBTCEENKGYG5F8NP/rugs.webp",
  "imageUrl": "/api/v1/skus/01M63R9AGQDBTCEENKGYG5F8NP/image/file",
  "status": false,
  "remarks": "first bom",
  "yarns": [
    {
      "uid": "01M63RC8DQK44P1SDACMHQYKDE",
      "yarn": "Cotton 2/20",
      "yarnUid": "01M63R9AMYTF35MEY93272VGV4",
      "yarnCode": "YRN-001",
      "qty": 2.5,
      "waste": 5.00,
      "unit": "KG",
      "unitUid": "01M5VHYPV3BMFH9CRNXYGYRCYW",
      "pstage": "Weaving",
      "pstageUid": "01M63R99NE8FVYNYHPZKAGYEAJ",
      "colour": "Ivory",
      "colourUid": "01M5VHYPD41W6H6JNBWX2EA059",
      "isDyeing": true,
      "isConing": false
    }
  ],
  "subItems": [
    {
      "uid": "01M63RC8DFWCY1WW5M25WYY533",
      "subItem": "Cotton Tape",
      "subItemUid": "01M63R9AS226S4K82Y3NC64ZYN",
      "qty": 10,
      "waste": 0.00,
      "unit": "MTR",
      "unitUid": "01M5VHYPV3BMFH9CRNXYGYRCYW",
      "pstage": "Weaving",
      "pstageUid": "01M63R99NE8FVYNYHPZKAGYEAJ"
    }
  ],
  "accessories": [
    {
      "uid": "01M63RC8D628S5ZBRDH51F3EBN",
      "accessories": "Zip",
      "accessoriesUid": "01M63R9AWD2E7N0XE5074QSA2V",
      "qty": 4,
      "waste": null,
      "unit": "PCS",
      "unitUid": "01M5VHYPV3BMFH9CRNXYGYRCYW",
      "pstage": null,
      "pstageUid": null
    }
  ],
  "createdDate": "2026-10-29T17:27:57.002517",
  "lastModifiedDate": null
}
```

| Field | Type | Description |
|---|---|---|
| `id` | Number | Database id |
| `uid` | String | Unique public id, used in URLs |
| `type` | String | `A`, `B`, `C` or `D` |
| `sku` / `skuUid` | String | Item code and uid of the SKU |
| `styleName` | String | Style name of the SKU |
| `imagePath` / `imageUrl` | String / null | The SKU's picture; `null` when it has none (see [SKUMasterAPIDOCS.md](SKUMasterAPIDOCS.md#images)) |
| `status` | Boolean | `false` until an admin approves it |
| `remarks` | String / null | Free text |
| `yarns` | Array | The yarn lines; `[]` when there are none |
| `subItems` | Array | The sub item lines; `[]` when there are none |
| `accessories` | Array | The accessory lines; `[]` when there are none |
| `createdDate` | DateTime | When it was created |
| `lastModifiedDate` | DateTime / null | When it was last changed; `null` if never |

### Line fields

| Field | Required | Rules |
|---|---|---|
| `yarnUid` / `subItemUid` / `accessoriesUid` | Yes | `uid` of an existing row in that master; `404` if it does not exist |
| `qty` | Yes | 0 or more, up to 4 decimals. How much of the material one piece takes |
| `waste` | No | 0 to 100, up to 2 decimals. How much of the material is expected to be lost making the SKU. Left out, nothing is wasted. See [MaterialRequirementAPIDOCS.md](MaterialRequirementAPIDOCS.md) |
| `unitUid` | No | `uid` of an existing unit |
| `pstageUid` | No | `uid` of an existing production stage |
| `colourUid` | No | Yarn lines only. The colour this BOM needs the yarn in, which need not be the yarn's own colour |
| `isDyeing` | No | Yarn lines only. Defaults to `false` |
| `isConing` | No | Yarn lines only. Defaults to `false` |

---

## 1. Create a BOM

**Request**

```
POST /api/v1/boms
```

```json
{
  "skuUid": "01M63R9AGQDBTCEENKGYG5F8NP",
  "type": "A",
  "remarks": "first bom",
  "yarns": [
    { "yarnUid": "01M63R9AMYTF35MEY93272VGV4", "qty": 2.5, "waste": 5,
      "unitUid": "01M5VHYPV3BMFH9CRNXYGYRCYW",
      "pstageUid": "01M63R99NE8FVYNYHPZKAGYEAJ", "colourUid": "01M5VHYPD41W6H6JNBWX2EA059",
      "isDyeing": true }
  ],
  "subItems": [
    { "subItemUid": "01M63R9AS226S4K82Y3NC64ZYN", "qty": 10 }
  ],
  "accessories": [
    { "accessoriesUid": "01M63R9AWD2E7N0XE5074QSA2V", "qty": 4 }
  ]
}
```

| Field | Required | Rules |
|---|---|---|
| `skuUid` | Yes | `uid` of an existing SKU; `404` if it does not exist |
| `type` | Yes | `A`, `B`, `C` or `D`, upper or lower case |
| `remarks` | No | Max 500 characters |
| `yarns` / `subItems` / `accessories` | No | Each follows the [line fields](#line-fields). Leave any of them out for a BOM without that kind |

The smallest BOM there is:

```json
{ "skuUid": "01M63R9AGQDBTCEENKGYG5F8NP", "type": "A" }
```

**Success: `201 Created`** - returns the [BOM object](#bom-object-response), with `status: false`.
`status` is not accepted here; a BOM always starts unapproved.

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | A required field is missing, or a value breaks its rules | `Validation failed` (details in `errors`) |
| 400 | `type` is not A, B, C or D | `Validation failed` - `{"type": "must be one of A, B, C or D"}` |
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | The SKU, or any uid on a line, does not exist | `Yarn not found with uid: NOPE123` |
| 409 | This SKU already has a BOM of this type | `BOM already exists with sku + type: 8PK / A` |

---

## 2-4. Reading BOMs

```
GET /api/v1/boms                      every BOM
GET /api/v1/boms/{uid}                one BOM
GET /api/v1/skus/{skuUid}/boms        every BOM of one SKU, up to four
```

All three return the [BOM object](#bom-object-response) - a single one for `/{uid}`, an array
otherwise, `[]` when there are none.

**Errors**

| Status | When | `message` |
|---|---|---|
| 404 | No BOM with this uid | `BOM not found with uid: NOPE123` |
| 404 | No SKU with this uid | `SKU not found with uid: NOPE123` |

---

## 5-7. Approval

```
GET   /api/v1/boms/approved           status true
GET   /api/v1/boms/unapproved         status false
PATCH /api/v1/boms/{uid}/approve      set status to true
```

`approve` sends no body. Approving a BOM that is already approved changes nothing and writes no
audit entry, so the button can be pressed twice safely.

**Errors**

| Status | When | `message` |
|---|---|---|
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No BOM with this uid | `BOM not found with uid: NOPE123` |

---

## 8. Update a BOM

Only the BOM's own fields. **The SKU cannot be changed**, and the lists are not accepted here -
lines are added and removed one at a time through the line APIs.

**Request**

```
PATCH /api/v1/boms/01M63RC8CAKYMB7PYNX8YY5F23
```

```json
{ "type": "B", "remarks": "reworked", "status": false }
```

| Field | Required | Rules |
|---|---|---|
| `type` | No | `A`, `B`, `C` or `D`. `409` if that type is already taken on this SKU |
| `remarks` | No | Max 500 characters |
| `status` | No | `true` or `false`. This is how an approved BOM is sent back for rework |

Sending values that are all the same as the current ones changes nothing: no audit entry, and
`lastModifiedDate` stays as it was.

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | A value breaks its rules | `Validation failed` (details in `errors`) |
| 404 | No BOM with this uid | `BOM not found with uid: NOPE123` |
| 409 | The SKU already has a BOM of the new type | `BOM already exists with sku + type: 8PK / B` |

---

## 9. Delete a BOM

```
DELETE /api/v1/boms/01M63RC8CAKYMB7PYNX8YY5F23
```

Deletes the BOM and **all three lists with it**. The masters the lines pointed at are untouched.

**Success: `200 OK`**

```json
{
  "status": 200,
  "message": "BOM deleted successfully with uid: 01M63RC8CAKYMB7PYNX8YY5F23",
  "timestamp": "2026-10-29T17:40:15.696441"
}
```

---

## 10-15. The lines

The three kinds work identically, at three paths:

| Kind | Path |
|---|---|
| Yarn | `/api/v1/boms/{uid}/yarns` |
| Sub item | `/api/v1/boms/{uid}/sub-items` |
| Accessory | `/api/v1/boms/{uid}/accessories` |

**Each call touches only the line it names.** Adding a fourth yarn leaves the other three exactly
as they were, and changing one does not rewrite the rest.

### List

```
GET /api/v1/boms/{uid}/yarns
```

Returns just that list, without the rest of the BOM.

### Add

```
POST /api/v1/boms/{uid}/yarns
```

```json
{ "yarnUid": "01M63R9AMYTF35MEY93272VGV4", "qty": 3, "unitUid": "01M5VHYPV3BMFH9CRNXYGYRCYW",
  "isConing": true }
```

**Success: `201 Created`** - returns the whole [BOM object](#bom-object-response) with the new
line in place, so the screen can be redrawn from one response.

### Change

```
PATCH /api/v1/boms/{uid}/yarns/{lineUid}
```

```json
{ "qty": 5.75, "isDyeing": true }
```

Only the fields sent are changed. A field left out, or sent as `null`, stays as it is.

**Success: `200 OK`** - the whole BOM object.

### Remove

```
DELETE /api/v1/boms/{uid}/yarns/{lineUid}
```

```json
{
  "status": 200,
  "message": "BOM yarn line deleted successfully with uid: 01M63RC8DQK44P1SDACMHQYKDE",
  "timestamp": "2026-10-29T17:40:15.696441"
}
```

**Errors (all line APIs)**

| Status | When | `message` |
|---|---|---|
| 400 | The material uid or `qty` is missing, or `qty` is negative | `Validation failed` (details in `errors`) |
| 404 | No BOM with this uid | `BOM not found with uid: NOPE123` |
| 404 | No line with this uid on this BOM | `BOM yarn line not found with uid: NOPE123` |
| 404 | The material, unit, stage or colour uid does not exist | `Yarn not found with uid: NOPE123` |

---

## When a sub item is made here rather than bought

A sub item line points at the sub item master. If that sub item is made in the factory, it has a
**BOM of its own** - what the sub item itself is made of - and that is a separate resource:
[SubItemBomAPIDOCS.md](SubItemBomAPIDOCS.md).

Nothing on this page changes because of it. A sub item line is still just a sub item and a
quantity. But material requirements open that second BOM and show what it needs too, so changing
or approving it moves the figures for every order using the sub item.

---

## Common errors (all APIs)

| Status | When | `message` |
|---|---|---|
| 401 | Token missing, invalid or expired | `Authentication token is missing` / `Invalid or expired token` |
| 404 | Wrong URL, for example a typo in the path | `No API found for path: /api/v1/...` |
| 405 | Wrong HTTP method for the URL, for example `PUT` | `PUT method is not supported for this API` |
| 409 | The database rejected the save | `Request conflicts with existing data` |
| 500 | Unexpected server error. Details are written to the server log, not returned | `Something went wrong` |

Errors use the same format as the other APIs: `status`, `message`, `errors` and `timestamp` (see [UserMasterAPIDOCS.md](UserMasterAPIDOCS.md#error-response-format)).
