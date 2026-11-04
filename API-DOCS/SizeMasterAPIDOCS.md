# Size Master API

Manages sizes: create, list, read, update and delete.

- **Base URL:** `https://erp-production-2e6f.up.railway.app/api/v1/sizes` - running it locally, the host is `http://localhost:8080` instead
- **Content-Type:** `application/json` (in Postman: Body -> raw -> **JSON**, not Text)
- **Authentication:** Required. Send `Authorization: Bearer <token>` on every request. Get the token from `POST /public/v1/auth/login` (see [AuthAPIDOCS.md](AuthAPIDOCS.md)).
- **Who can use it:** Only a logged-in `SUPER_ADMIN` or `ADMIN`. Every other role gets `403`.

## How it works

**Every field is entered by hand and stored exactly as sent.** Nothing is worked out from anything else - the name is not built from the measurements, and the two areas are not calculated from the length and width. Whatever the form sends is what the database keeps.

The only fields the server fills in are the ones every table has: `id`, `uid`, `createdDate` and `lastModifiedDate`.

The unit comes from [UnitMasterAPIDOCS.md](UnitMasterAPIDOCS.md) - `GET /api/v1/units`.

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
| `sizeName` | String | The name, as entered (unique, ignoring case) |
| `unit` | String | Name of the unit |
| `unitUid` | String | `uid` of the unit |
| `length` | Number / null | Length in that unit. **Decimals are kept** - up to three places, so `3.45` and `3.5` are both stored as sent |
| `width` | Number / null | Width in that unit |
| `height` | Number / null | Height in that unit |
| `roundShape` | Boolean | `true` for a round size |
| `shrinkPercent` | Number / null | Shrink percentage |
| `sqMeter` | Number / null | Area in square metres, as entered |
| `sqFt` | Number / null | Area in square feet, as entered |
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
  "sizeName": "120 x 180 CM",
  "length": 120,
  "width": 180,
  "height": 0,
  "roundShape": false,
  "shrinkPercent": 2.5,
  "sqMeter": 2.16,
  "sqFt": 23.250047
}
```

| Field | Required | Rules |
|---|---|---|
| `unitUid` | Yes | `uid` of an existing unit; `404` if it does not exist |
| `sizeName` | Yes | Max 150 characters. **Unique, ignoring case** - `120 x 180 CM` and `120 X 180 cm` are the same name |
| `length` | No | 0 or more, up to 3 decimals |
| `width` | No | 0 or more, up to 3 decimals |
| `height` | No | 0 or more, up to 3 decimals |
| `roundShape` | No | Defaults to `false` |
| `shrinkPercent` | No | 0 or more, up to 2 decimals |
| `sqMeter` | No | 0 or more, up to 6 decimals |
| `sqFt` | No | 0 or more, up to 6 decimals |

**Success: `201 Created`** - returns the [size object](#size-object-response).

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | `unitUid` or `sizeName` missing, or a number is negative or has too many decimals | `Validation failed` (details in `errors`) |
| 400 | Invalid JSON | `Malformed request body` |
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No unit with this `unitUid` | `Unit not found with uid: NOPE123` |
| 409 | A size with this name already exists | `Size already exists with sizeName: 120 x 180 CM` |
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

**Changing a measurement does not touch the name or the areas.** They are separate fields; send them too if they should change.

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
| 409 | Another size already has this name | `Size already exists with sizeName: 90 x 150 CM` |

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
