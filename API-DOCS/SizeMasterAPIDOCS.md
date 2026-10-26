# Size Master API

Manages sizes: create, list, read, update and delete.

- **Base URL:** `https://erp-production-2e6f.up.railway.app/api/v1/sizes` - running it locally, the host is `http://localhost:8080` instead
- **Content-Type:** `application/json` (in Postman: Body -> raw -> **JSON**, not Text)
- **Authentication:** Required. Send `Authorization: Bearer <token>` on every request. Get the token from `POST /public/v1/auth/login` (see [AuthAPIDOCS.md](AuthAPIDOCS.md)).
- **Who can use it:** Only a logged-in `SUPER_ADMIN` or `ADMIN`. Every other role gets `403`.

## How it works

You send the **unit and the measurements**. The server works out the rest:

| Field | Who fills it |
|---|---|
| `unitUid`, `length`, `width`, `height`, `roundShape`, `shrinkPercent` | You |
| `sizeName`, `sqMeter`, `sqFt` | The server |

Sending `sizeName`, `sqMeter` or `sqFt` has no effect - those fields are not read from the request. They are worked out again from scratch on every update, so they can never drift away from the measurements.

The unit comes from [UnitMasterAPIDOCS.md](UnitMasterAPIDOCS.md) - `GET /api/v1/units`.

### How `sizeName` is built

| Measurements | `sizeName` |
|---|---|
| unit CM, L 120, W 180 | `120 x 180 CM` |
| unit CM, L 120, W 180, H 5 | `120 x 180 x 5 CM` |
| unit CM, L 90, round | `90 CM Round` |

The height is only added when it is more than 0. Trailing zeros are dropped, so `120.000` reads as `120`.

**The unit is written exactly as it is named in Unit Master.** A unit created as `cm` gives `120 x 180 cm`; create it as `CM` if you want capitals.

### How the areas are worked out

| Shape | `sqMeter` |
|---|---|
| Normal | length x width, converted to metres |
| Round | the area of a circle whose **diameter is the length**: pi x (length / 2)^2 |

`sqFt` is `sqMeter` divided by 0.09290304. Both are rounded to 6 decimal places.

Worked examples:

```
unit CM (0.01 m), L 120, W 180
  -> 1.2 m x 1.8 m = 2.160000 m2 = 23.250047 sq ft

unit CM, L 90, roundShape true
  -> radius 0.45 m, pi x 0.45^2 = 0.636173 m2 = 6.847709 sq ft
```

**Both areas come back `null` when the unit has no `metersPerUnit`**, because then there is nothing to convert with. Fix the unit first (see [UnitMasterAPIDOCS.md](UnitMasterAPIDOCS.md)).

`shrinkPercent` is stored as sent and is **not** used in any calculation.

**A size that any SKU uses cannot be deleted.**

Every create, update and delete is written to the audit log (see [AuditLogAPIDOCS.md](AuditLogAPIDOCS.md)).

## Identifiers

| Field | Type | Example | Used by |
|---|---|---|---|
| `id` | Number | `1` | Internal database id (not used in any URL) |
| `uid` | String (ULID, 26 chars) | `01M5VJ13B76MV585X83Z57VMMW` | GET by uid, PATCH, DELETE, and `sizeUid` in the SKU Master APIs |

## Endpoints

| # | Method | Path | Purpose |
|---|---|---|---|
| 1 | POST | `/api/v1/sizes` | Create a size |
| 2 | GET | `/api/v1/sizes` | Get all sizes |
| 3 | GET | `/api/v1/sizes/{uid}` | Get one size |
| 4 | PATCH | `/api/v1/sizes/{uid}` | Update a size |
| 5 | DELETE | `/api/v1/sizes/{uid}` | Delete a size (only if no SKU uses it) |

---

## Size object (response)

```json
{
  "id": 1,
  "uid": "01M5VJ13B76MV585X83Z57VMMW",
  "sizeName": "120 x 180 CM",
  "unit": "CM",
  "unitUid": "01M5VHYPV3BMFH9CRNXYGYRCYW",
  "length": 120.000,
  "width": 180.000,
  "height": null,
  "roundShape": false,
  "shrinkPercent": null,
  "sqMeter": 2.160000,
  "sqFt": 23.250047,
  "createdDate": "2026-10-26T13:03:04.488664",
  "lastModifiedDate": null
}
```

| Field | Type | Description |
|---|---|---|
| `id` | Number | Database id |
| `uid` | String | Unique public id |
| `sizeName` | String | Built by the server from the unit and the measurements |
| `unit` | String | Name of the unit |
| `unitUid` | String | `uid` of the unit |
| `length` | Number / null | Length in that unit; the diameter when the size is round |
| `width` | Number / null | Width in that unit |
| `height` | Number / null | Height in that unit |
| `roundShape` | Boolean | `true` for a round size |
| `shrinkPercent` | Number / null | Stored as sent; not used in any calculation |
| `sqMeter` | Number / null | Area in square metres; `null` when the unit has no `metersPerUnit` |
| `sqFt` | Number / null | The same area in square feet |
| `createdDate` | DateTime | When it was created |
| `lastModifiedDate` | DateTime / null | When it was last updated; `null` if never updated |

---

## 1. Create size

**Request**

```
POST /api/v1/sizes
```

```json
{
  "unitUid": "01M5VHYPV3BMFH9CRNXYGYRCYW",
  "length": 120,
  "width": 180,
  "height": 0,
  "roundShape": false,
  "shrinkPercent": 2.5
}
```

| Field | Required | Rules |
|---|---|---|
| `unitUid` | Yes | `uid` of an existing unit; `404` if it does not exist |
| `length` | No | 0 or more, up to 3 decimals. The diameter when `roundShape` is true |
| `width` | No | 0 or more, up to 3 decimals |
| `height` | No | 0 or more, up to 3 decimals. Added to the name only when above 0 |
| `roundShape` | No | Defaults to `false` |
| `shrinkPercent` | No | 0 or more, up to 2 decimals |

**Success: `201 Created`** - returns the [size object](#size-object-response).

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | `unitUid` missing, or a measurement is negative or has too many decimals | `Validation failed` (details in `errors`) |
| 400 | Invalid JSON | `Malformed request body` |
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No unit with this `unitUid` | `Unit not found with uid: NOPE123` |
| 415 | Body not sent as JSON | `Content-Type must be application/json` |

---

## 2. Get all sizes

Use this to fill the size dropdown on the SKU form.

**Request**

```
GET /api/v1/sizes
```

**Success: `200 OK`** - an array of [size objects](#size-object-response), or `[]` when none exist.

**Errors**

| Status | When | `message` |
|---|---|---|
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |

---

## 3. Get one size

**Request**

```
GET /api/v1/sizes/01M5VJ13B76MV585X83Z57VMMW
```

**Success: `200 OK`** - returns the [size object](#size-object-response).

**Errors**

| Status | When | `message` |
|---|---|---|
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No size with this uid | `Size not found with uid: 01M5VJ13B76MV585X83Z57VMMW` |

---

## 4. Update size

Send only what changes. A field left out, or sent as `null`, stays as it is.

**The name and both areas are rebuilt from whatever the size ends up with**, so changing a measurement updates them too.

**Request**

```
PATCH /api/v1/sizes/01M5VJ13B76MV585X83Z57VMMW
```

```json
{
  "width": 240
}
```

| Field | Required | Rules |
|---|---|---|
| every field | No | Same rules as create |

**Success: `200 OK`** - returns the updated size. If nothing actually changes, it comes back unchanged and `lastModifiedDate` is not touched.

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | A value breaks its rules | `Validation failed` (details in `errors`) |
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No size with this uid | `Size not found with uid: 01M5VJ13B76MV585X83Z57VMMW` |
| 404 | No unit with the `unitUid` you sent | `Unit not found with uid: NOPE123` |

---

## 5. Delete size

Permanently deletes the size. One that any SKU uses cannot be deleted; change those SKUs first.

**Request**

```
DELETE /api/v1/sizes/01M5VJ13B76MV585X83Z57VMMW
```

**Success: `200 OK`**

```json
{
  "status": 200,
  "message": "Size deleted successfully with uid: 01M5VJ13B76MV585X83Z57VMMW",
  "timestamp": "2026-10-26T13:06:15.696441"
}
```

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | SKUs use this size | `Cannot delete size 120 x 180 CM because SKUs use it` |
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No size with this uid | `Size not found with uid: 01M5VJ13B76MV585X83Z57VMMW` |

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
