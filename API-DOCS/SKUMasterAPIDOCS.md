# SKU Master API

Manages SKUs: create, list, read, update and delete.

- **Base URL:** `https://erp-production-2e6f.up.railway.app/api/v1/skus` - running it locally, the host is `http://localhost:8080` instead
- **Content-Type:** `application/json` (in Postman: Body -> raw -> **JSON**, not Text)
- **Authentication:** Required. Send `Authorization: Bearer <token>` on every request. Get the token from `POST /public/v1/auth/login` (see [AuthAPIDOCS.md](AuthAPIDOCS.md)).
- **Who can use it:** Only a logged-in `SUPER_ADMIN` or `ADMIN`. Every other role gets `403`.

## How it works

A SKU points at seven other masters. **All of them are chosen by `uid`, never by name**, and all seven are optional:

| Field | Comes from |
|---|---|
| `itemTypeUid` | [ItemTypeMasterAPIDOCS.md](ItemTypeMasterAPIDOCS.md) - `GET /api/v1/item-types` |
| `buyerUid` | [BuyerMasterAPIDOCS.md](BuyerMasterAPIDOCS.md) - `GET /api/v1/buyers` |
| `sizeUid` | [SizeMasterAPIDOCS.md](SizeMasterAPIDOCS.md) - `GET /api/v1/sizes` |
| `colourUid` | [ColourMasterAPIDOCS.md](ColourMasterAPIDOCS.md) - `GET /api/v1/colours` |
| `loomTypeUid` | [LoomTypeMasterAPIDOCS.md](LoomTypeMasterAPIDOCS.md) - `GET /api/v1/loom-types` |
| `shapeUid` | [ShapeMasterAPIDOCS.md](ShapeMasterAPIDOCS.md) - `GET /api/v1/shapes` |
| `unitUid` | [UnitMasterAPIDOCS.md](UnitMasterAPIDOCS.md) - `GET /api/v1/units` |

Responses give both the **name and the uid** for each of them, so a list can be shown without a second call.

Only `styleName` and `itemCode` are required. **`itemCode` is unique, ignoring case** - `SKU-1001` and `sku-1001` are the same code.

`status` is `true` unless you create the SKU with `false`. Use it to retire a SKU without deleting it; nothing in the API filters on it yet, so the frontend decides what to hide.

### Production stages

A SKU also carries the **production stages** it runs through, in order - Cutting, then Fabric Weaving, and so on. They come back as `pstages` on every SKU response, and they have their own endpoints under the SKU:

| What you want | Call |
|---|---|
| Get a SKU's stages | `GET /api/v1/skus/{uid}/pstages` |
| Add one stage | `POST /api/v1/skus/{uid}/pstages` |
| Change one stage | `PATCH /api/v1/skus/{uid}/pstages/{stageUid}` |
| Take one stage off | `DELETE /api/v1/skus/{uid}/pstages/{stageUid}` |

Each call touches only the stage it names. The full rules are in [PStageMasterAPIDOCS.md](PStageMasterAPIDOCS.md).

Every create, update and delete is written to the audit log (see [AuditLogAPIDOCS.md](AuditLogAPIDOCS.md)).

## Identifiers

| Field | Type | Example | Used by |
|---|---|---|---|
| `id` | Number | `1` | Internal database id (not used in any URL) |
| `uid` | String (ULID, 26 chars) | `01M5VJ1PRRG40XHDX59SHWDMDV` | GET by uid, PATCH, DELETE |

## Endpoints

| # | Method | Path | Purpose |
|---|---|---|---|
| 1 | POST | `/api/v1/skus` | Create a SKU |
| 2 | GET | `/api/v1/skus` | Get all SKUs |
| 3 | GET | `/api/v1/skus/{uid}` | Get one SKU |
| 4 | PATCH | `/api/v1/skus/{uid}` | Update a SKU |
| 5 | DELETE | `/api/v1/skus/{uid}` | Delete a SKU |

---

## SKU object (response)

```json
{
  "id": 1,
  "uid": "01M5VJ1PRRG40XHDX59SHWDMDV",
  "styleName": "Nordic Weave",
  "itemCode": "SKU-1001",
  "itemType": "Rug",
  "itemTypeUid": "01M5VHYP7701ERYP49H2WR8GG4",
  "buyerSkuName": "HM Nordic 120x180",
  "barcodeNo": "8901234567890",
  "buyer": "H and M",
  "buyerUid": "01M5VJ1PK6CZE6NGB0TJCWX3YS",
  "status": true,
  "size": "120 x 180 CM",
  "sizeUid": "01M5VJ13B76MV585X83Z57VMMW",
  "colour": "Ivory",
  "colourUid": "01M5VHYPD41W6H6JNBWX2EA059",
  "loomType": "Hand Loom",
  "loomTypeUid": "01M5VHYPJPNGRD0ZNMS71GE6QQ",
  "shape": "Rectangle",
  "shapeUid": "01M5VHYPQ0673NBSSH9W6NZB6C",
  "composition": "80% Wool, 20% Cotton",
  "gsm": 2400.000,
  "fgGsm": 2550.000,
  "weight": 5.184,
  "blankAreaSqFt": 23.250047,
  "unit": "CM",
  "unitUid": "01M5VHYPV3BMFH9CRNXYGYRCYW",
  "hsnCode": "57050090",
  "description": "Hand loomed wool rug",
  "pstages": [
    {
      "uid": "01M5Y3J7FFKE71N8EBCX22TGF5",
      "pstage": "Cutting",
      "pstageUid": "01M5Y3HK5C85MBNGDEETZ9CBVX",
      "sequence": 1
    },
    {
      "uid": "01M5Y3J7K2CYDX112V8H1KN0ZP",
      "pstage": "Fabric Weaving",
      "pstageUid": "01M5Y3HK95S1KHHFHESB40ERZC",
      "sequence": 2
    }
  ],
  "createdDate": "2026-10-26T13:03:24.376731",
  "lastModifiedDate": null
}
```

| Field | Type | Description |
|---|---|---|
| `id` | Number | Database id |
| `uid` | String | Unique public id, used in URLs |
| `styleName` | String | Style name |
| `itemCode` | String | Item code (unique, ignoring case) |
| `itemType` / `itemTypeUid` | String / null | Name and uid of the item type |
| `buyerSkuName` | String / null | The buyer's own name for this SKU |
| `barcodeNo` | String / null | Barcode number |
| `buyer` / `buyerUid` | String / null | Name and uid of the buyer |
| `status` | Boolean | `true` for an active SKU |
| `size` / `sizeUid` | String / null | Size name and uid |
| `colour` / `colourUid` | String / null | Colour name and uid |
| `loomType` / `loomTypeUid` | String / null | Loom type name and uid |
| `shape` / `shapeUid` | String / null | Shape name and uid |
| `composition` | String / null | What it is made of |
| `gsm` | Number / null | Grams per square metre |
| `fgGsm` | Number / null | GSM of the finished goods |
| `weight` | Number / null | Weight |
| `blankAreaSqFt` | Number / null | Blank area in square feet |
| `unit` / `unitUid` | String / null | Unit name and uid |
| `hsnCode` | String / null | HSN code |
| `description` | String / null | Free text |
| `pstages` | Array | The production stages this SKU runs through, in sequence order; `[]` when it has none. See [PStageMasterAPIDOCS.md](PStageMasterAPIDOCS.md) |
| `createdDate` | DateTime | When it was created |
| `lastModifiedDate` | DateTime / null | When it was last updated; `null` if never updated |

---

## 1. Create SKU

**Request**

```
POST /api/v1/skus
```

```json
{
  "styleName": "Nordic Weave",
  "itemCode": "SKU-1001",
  "itemTypeUid": "01M5VHYP7701ERYP49H2WR8GG4",
  "buyerSkuName": "HM Nordic 120x180",
  "barcodeNo": "8901234567890",
  "buyerUid": "01M5VJ1PK6CZE6NGB0TJCWX3YS",
  "status": true,
  "sizeUid": "01M5VJ13B76MV585X83Z57VMMW",
  "colourUid": "01M5VHYPD41W6H6JNBWX2EA059",
  "loomTypeUid": "01M5VHYPJPNGRD0ZNMS71GE6QQ",
  "shapeUid": "01M5VHYPQ0673NBSSH9W6NZB6C",
  "composition": "80% Wool, 20% Cotton",
  "gsm": 2400,
  "fgGsm": 2550,
  "weight": 5.184,
  "blankAreaSqFt": 23.250047,
  "unitUid": "01M5VHYPV3BMFH9CRNXYGYRCYW",
  "hsnCode": "57050090",
  "description": "Hand loomed wool rug"
}
```

| Field | Required | Rules |
|---|---|---|
| `styleName` | Yes | Max 150 characters |
| `itemCode` | Yes | Max 100 characters. Must not already exist, ignoring case |
| `itemTypeUid` | No | `uid` of an existing item type; `404` if it does not exist |
| `buyerSkuName` | No | Max 150 characters |
| `barcodeNo` | No | Max 100 characters. **Not checked for duplicates** |
| `buyerUid` | No | `uid` of an existing buyer; `404` if it does not exist |
| `status` | No | Defaults to `true` |
| `sizeUid` | No | `uid` of an existing size; `404` if it does not exist |
| `colourUid` | No | `uid` of an existing colour; `404` if it does not exist |
| `loomTypeUid` | No | `uid` of an existing loom type; `404` if it does not exist |
| `shapeUid` | No | `uid` of an existing shape; `404` if it does not exist |
| `composition` | No | Max 500 characters |
| `gsm` | No | 0 or more, up to 3 decimals |
| `fgGsm` | No | 0 or more, up to 3 decimals |
| `weight` | No | 0 or more, up to 3 decimals |
| `blankAreaSqFt` | No | 0 or more, up to 6 decimals |
| `unitUid` | No | `uid` of an existing unit; `404` if it does not exist |
| `hsnCode` | No | Max 20 characters |
| `description` | No | Max 1000 characters |

**Success: `201 Created`** - returns the [SKU object](#sku-object-response).

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | A required field is missing, or a value breaks its rules | `Validation failed` (details in `errors`) |
| 400 | Invalid JSON | `Malformed request body` |
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | One of the seven uids does not exist | `Colour not found with uid: NOPE123` |
| 409 | Item code already exists | `SKU already exists with itemCode: sku-1001` |
| 415 | Body not sent as JSON | `Content-Type must be application/json` |

---

## 2. Get all SKUs

**Request**

```
GET /api/v1/skus
```

**Success: `200 OK`** - an array of [SKU objects](#sku-object-response), or `[]` when none exist.

There is no filter or paging yet: every SKU comes back, active and inactive alike.

**Errors**

| Status | When | `message` |
|---|---|---|
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |

---

## 3. Get one SKU

**Request**

```
GET /api/v1/skus/01M5VJ1PRRG40XHDX59SHWDMDV
```

**Success: `200 OK`** - returns the [SKU object](#sku-object-response).

**Errors**

| Status | When | `message` |
|---|---|---|
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No SKU with this uid | `SKU not found with uid: 01M5VJ1PRRG40XHDX59SHWDMDV` |

---

## 4. Update SKU

Send only the fields you want to change. A field left out, or **sent as `null`, stays as it is** - this API cannot clear a value back to empty or unlink a master.

**Request**

```
PATCH /api/v1/skus/01M5VJ1PRRG40XHDX59SHWDMDV
```

```json
{
  "status": false,
  "colourUid": "01M5VHYQ2KPX8R4T6V8W0Y2A4C",
  "gsm": 2600
}
```

| Field | Required | Rules |
|---|---|---|
| every field | No | Same rules as create |

**Success: `200 OK`** - returns the updated [SKU object](#sku-object-response).

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | A value breaks its rules | `Validation failed` (details in `errors`) |
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No SKU with this uid | `SKU not found with uid: 01M5VJ1PRRG40XHDX59SHWDMDV` |
| 404 | One of the uids you sent does not exist | `Size not found with uid: NOPE123` |
| 409 | Another SKU already has this item code | `SKU already exists with itemCode: SKU-1002` |

---

## 5. Delete SKU

Permanently deletes the SKU. Nothing points at a SKU yet, so there is no dependency check.

**Request**

```
DELETE /api/v1/skus/01M5VJ1PRRG40XHDX59SHWDMDV
```

**Success: `200 OK`**

```json
{
  "status": 200,
  "message": "SKU deleted successfully with uid: 01M5VJ1PRRG40XHDX59SHWDMDV",
  "timestamp": "2026-10-26T13:06:15.696441"
}
```

Switching `status` to `false` is usually better than deleting: the SKU stays available for old records.

**Errors**

| Status | When | `message` |
|---|---|---|
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No SKU with this uid | `SKU not found with uid: 01M5VJ1PRRG40XHDX59SHWDMDV` |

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
