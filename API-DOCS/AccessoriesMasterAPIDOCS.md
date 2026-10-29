# Accessories Master API

Manages accessories: zips, labels, tags and the like, each in one size and one quality.

- **Base URL:** `https://erp-production-2e6f.up.railway.app/api/v1/accessories` - running it locally, the host is `http://localhost:8080` instead
- **Content-Type:** `application/json` (in Postman: Body -> raw -> **JSON**, not Text)
- **Authentication:** Required. Send `Authorization: Bearer <token>` on every request. Get the token from `POST /public/v1/auth/login` (see [AuthAPIDOCS.md](AuthAPIDOCS.md)).
- **Who can use it:** Only a logged-in `SUPER_ADMIN` or `ADMIN`. Every other role gets `403`.

## How it works

`accessoriesName` is **required**. `qualityUid` and `unitUid` are optional - leave them out and the row simply has none.

Leaving them out does not get round the duplicate rule: two rows with the same name and no quality or unit at all still count as the same row.

The links below are chosen by **`uid`, never by name**, and each must already exist:

| Field | Comes from | Required |
|---|---|---|
| `sizeUid` | [SizeMasterAPIDOCS.md](SizeMasterAPIDOCS.md) - `GET /api/v1/sizes` | Yes |
| `qualityUid` | [QualityMasterAPIDOCS.md](QualityMasterAPIDOCS.md) - `GET /api/v1/qualities` | No |
| `unitUid` | [UnitMasterAPIDOCS.md](UnitMasterAPIDOCS.md) - `GET /api/v1/units` | No |

Responses give both the **name and the uid** for each of them, so a list can be shown without a
second call.

### What counts as a duplicate

Unlike the simpler masters, **the name on its own may repeat**. What cannot repeat is the whole
combination of `accessoriesName + size + quality + unit`:

```
Zip + 120 x 180 CM + A grade + MTR         OK
Zip + 90 x 150 CM + A grade + MTR          OK   <- same accessoriesName, something else differs
Zip + 120 x 180 CM + A grade + MTR         409  <- exactly the same combination
```

Case is ignored, so `zip` and `Zip` are the same name. The error names every field
involved, not just the name:

```
Accessory already exists with accessoriesName + size + quality + unit: Zip / 120 x 180 CM / A grade / MTR
```

Every create, update and delete is written to the audit log (see [AuditLogAPIDOCS.md](AuditLogAPIDOCS.md)),
filed under the whole combination so one row can be told from another.

## Identifiers

| Field | Type | Example | Used by |
|---|---|---|---|
| `id` | Number | `1` | Internal database id (not used in any URL) |
| `uid` | String (ULID, 26 chars) | `01M63APGCMWKAJJCPNVSQVRSFW` | GET by uid, PATCH, DELETE |

## Endpoints

| # | Method | Path | Purpose |
|---|---|---|---|
| 1 | POST | `/api/v1/accessories` | Create |
| 2 | GET | `/api/v1/accessories` | Get all |
| 3 | GET | `/api/v1/accessories/{uid}` | Get one |
| 4 | PATCH | `/api/v1/accessories/{uid}` | Update |
| 5 | DELETE | `/api/v1/accessories/{uid}` | Delete |

---

## Accessory object (response)

```json
{
  "id": 1,
  "uid": "01M63APGCMWKAJJCPNVSQVRSFW",
  "accessoriesName": "Zip",
  "size": "120 x 180 CM",
  "sizeUid": "01M5VJ13B76MV585X83Z57VMMW",
  "quality": "A grade",
  "qualityUid": "01M63N067EG8SBAHQWK64HEV4J",
  "unit": "MTR",
  "unitUid": "01M5VHYPV3BMFH9CRNXYGYRCYW",
  "status": true,
  "createdDate": "2026-10-29T13:28:52.458758",
  "lastModifiedDate": null
}
```

| Field | Type | Description |
|---|---|---|
| `id` | Number | Database id |
| `uid` | String | Unique public id, used in URLs |
| `accessoriesName` | String | Accessory name |
| `size` / `sizeUid` | String | Name and uid of the size |
| `quality` / `qualityUid` | String | Name and uid of the quality |
| `unit` / `unitUid` | String | Name and uid of the unit |
| `status` | Boolean | `true` for an active row. Use it to retire one without deleting it |
| `createdDate` | DateTime | When it was created |
| `lastModifiedDate` | DateTime / null | When it was last updated; `null` if never updated |

---

## 1. Create

**Request**

```
POST /api/v1/accessories
```

```json
{
  "accessoriesName": "Zip",
  "sizeUid": "01M5VJ13B76MV585X83Z57VMMW"
}
```

| Field | Required | Rules |
|---|---|---|
| `accessoriesName` | Yes | Max 150 characters |
| `sizeUid` | Yes | `uid` of an existing size; `404` if it does not exist |
| `qualityUid` | No | `uid` of an existing quality; `404` if it does not exist |
| `unitUid` | No | `uid` of an existing unit; `404` if it does not exist |
| `status` | No | Defaults to `true`. It is not part of the duplicate rule: switching a row off does not free its name |

**Success: `201 Created`** - returns the [Accessory object](#accessory-object-response).

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | A required field is missing, or a value breaks its rules | `Validation failed` (details in `errors`) |
| 400 | Invalid JSON | `Malformed request body` |
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | One of the uids does not exist | `Size not found with uid: NOPE123` |
| 409 | This exact combination already exists | `Accessory already exists with accessoriesName + size + quality + unit: Zip / 120 x 180 CM / A grade / MTR` |

---

## 2. Get all

**Request**

```
GET /api/v1/accessories
```

**Success: `200 OK`** - an array of [Accessory objects](#accessory-object-response), or `[]` when none exist.

There is no filter or paging yet: every row comes back.

**Errors**

| Status | When | `message` |
|---|---|---|
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |

---

## 3. Get one

**Request**

```
GET /api/v1/accessories/01M63APGCMWKAJJCPNVSQVRSFW
```

**Success: `200 OK`** - returns the [Accessory object](#accessory-object-response).

**Errors**

| Status | When | `message` |
|---|---|---|
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No accessory with this uid | `Accessory not found with uid: 01M63APGCMWKAJJCPNVSQVRSFW` |

---

## 4. Update

Send only the fields you want to change. A field left out, or **sent as `null`, stays as it is** -
this API cannot clear a value or unlink a master.

The duplicate check runs on how the row will look **after** the change, so an edit that would
collide with another row is refused.

**Request**

```
PATCH /api/v1/accessories/01M63APGCMWKAJJCPNVSQVRSFW
```

```json
{
  "sizeUid": "01M5VJ13B76MV585X83Z57VMMW"
}
```

| Field | Required | Rules |
|---|---|---|
| every field | No | Same rules as create |

**Success: `200 OK`** - returns the updated [Accessory object](#accessory-object-response).

Sending values that are all the same as the current ones changes nothing: no audit entry is
written and `lastModifiedDate` stays as it was.

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | A value breaks its rules | `Validation failed` (details in `errors`) |
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No accessory with this uid | `Accessory not found with uid: 01M63APGCMWKAJJCPNVSQVRSFW` |
| 404 | One of the uids you sent does not exist | `Size not found with uid: NOPE123` |
| 409 | The change would make it a copy of another row | `Accessory already exists with accessoriesName + size + quality + unit: Zip / 120 x 180 CM / A grade / MTR` |

---

## 5. Delete

Permanently deletes the row. Nothing points at accessories yet, so there is no dependency check.

**Request**

```
DELETE /api/v1/accessories/01M63APGCMWKAJJCPNVSQVRSFW
```

**Success: `200 OK`**

```json
{
  "status": 200,
  "message": "Accessory deleted successfully with uid: 01M63APGCMWKAJJCPNVSQVRSFW",
  "timestamp": "2026-10-29T13:30:15.696441"
}
```

**Errors**

| Status | When | `message` |
|---|---|---|
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No accessory with this uid | `Accessory not found with uid: 01M63APGCMWKAJJCPNVSQVRSFW` |

---

## A note on deleting the masters this points at

A size that a accessory uses **cannot be deleted** until the
accessory is gone. Trying gives `400`:

```
Cannot delete size 120 x 180 CM because accessories use it
```

The same holds for every master listed in [How it works](#how-it-works).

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
