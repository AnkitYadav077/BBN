# Plant Unit Master API

Manages factory units: create, list, read, update and delete.

- **Base URL:** `https://erp-production-2e6f.up.railway.app/api/v1/plant-units` - running it locally, the host is `http://localhost:8080` instead
- **Content-Type:** `application/json` (in Postman: Body -> raw -> **JSON**, not Text)
- **Authentication:** Required. Send `Authorization: Bearer <token>` on every request. Get the token from `POST /public/v1/auth/login` (see [AuthAPIDOCS.md](AuthAPIDOCS.md)).
- **Who can use it:** Only a logged-in `SUPER_ADMIN` or `ADMIN`. Every other role gets `403`.

## How it works

A plant unit is a **factory or site** - `Unit 1`, `Unit 2`, `Head Office`. It has one field: its name, saved exactly as typed with the extra spaces removed.

**Do not confuse this with [UnitMasterAPIDOCS.md](UnitMasterAPIDOCS.md).** That one is units of **measurement** - `CM`, `INCH`, `FT` - used by Size Master and SKU Master. This one is places.

**Names are unique, ignoring case.** If `Unit 1` exists, creating `unit 1` returns `409`.

Departments sit in a plant unit (see [DepartmentMasterAPIDOCS.md](DepartmentMasterAPIDOCS.md)), so renaming here changes what every department in it shows, and **a plant unit that any department is in cannot be deleted**.

Every create, update and delete is written to the audit log (see [AuditLogAPIDOCS.md](AuditLogAPIDOCS.md)).

## Identifiers

| Field | Type | Example | Used by |
|---|---|---|---|
| `id` | Number | `1` | Internal database id (not used in any URL) |
| `uid` | String (ULID, 26 chars) | `01M5VX0FH8XEGCFTV1K1H3E5XB` | GET by uid, PATCH, DELETE, and `plantUnitUid` in the Department Master APIs |

## Endpoints

| # | Method | Path | Purpose |
|---|---|---|---|
| 1 | POST | `/api/v1/plant-units` | Create a plant unit |
| 2 | GET | `/api/v1/plant-units` | Get all plant units |
| 3 | GET | `/api/v1/plant-units/{uid}` | Get one plant unit |
| 4 | PATCH | `/api/v1/plant-units/{uid}` | Rename a plant unit |
| 5 | DELETE | `/api/v1/plant-units/{uid}` | Delete a plant unit (only if no department is in it) |

---

## Plant unit object (response)

```json
{
  "id": 1,
  "uid": "01M5VX0FH8XEGCFTV1K1H3E5XB",
  "plantUnitName": "Unit 1",
  "addressLine1": "Plot 14, Industrial Area",
  "addressLine2": "Phase II",
  "city": "Panipat",
  "pinCode": "132103",
  "state": "Haryana",
  "createdDate": "2026-10-26T16:14:50.123456",
  "lastModifiedDate": null
}
```

| Field | Type | Description |
|---|---|---|
| `id` | Number | Database id |
| `uid` | String | Unique public id |
| `plantUnitName` | String | The name (unique, ignoring case) |
| `addressLine1` / `addressLine2` | String / null | Where the unit is |
| `city` / `state` | String / null | |
| `pinCode` | String / null | Six digits |
| `createdDate` | DateTime | When it was created |
| `lastModifiedDate` | DateTime / null | When it was last renamed; `null` if never renamed |

---

## 1. Create plant unit

**Request**

```
POST /api/v1/plant-units
```

```json
{
  "plantUnitName": "Unit 1",
  "addressLine1": "Plot 14, Industrial Area",
  "addressLine2": "Phase II",
  "city": "Panipat",
  "pinCode": "132103",
  "state": "Haryana"
}
```

| Field | Required | Rules |
|---|---|---|
| `plantUnitName` | Yes | Max 100 characters. Must start with a letter or digit; only letters, digits, spaces and the symbols & ( ) . / ' and - . Must not already exist, ignoring case |
| `addressLine1` / `addressLine2` | No | Up to 500 characters each |
| `city` / `state` | No | Up to 100 characters each |
| `pinCode` | No | **Exactly 6 digits** when given |

The address is optional, all of it. On a `PATCH` only what is sent changes - leaving a field out
means "do not touch it", not "clear it".

**Success: `201 Created`** - returns the [plant unit object](#plant-unit-object-response).

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | `plantUnitName` missing or invalid | `Validation failed` (details in `errors`) |
| 400 | Invalid JSON | `Malformed request body` |
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 409 | Name already exists | `Plant unit already exists with plantUnitName: unit 1` |
| 415 | Body not sent as JSON | `Content-Type must be application/json` |

---

## 2. Get all plant units

Use this to fill the unit dropdown on the Department form.

**Request**

```
GET /api/v1/plant-units
```

**Success: `200 OK`**

```json
[
  {
    "id": 1,
    "uid": "01M5VX0FH8XEGCFTV1K1H3E5XB",
    "plantUnitName": "Unit 1",
    "createdDate": "2026-10-26T16:14:50.123456",
    "lastModifiedDate": null
  },
  {
    "id": 2,
    "uid": "01M5VX1BQ4R6T8V0X2Z4A6C8EG",
    "plantUnitName": "Head Office",
    "createdDate": "2026-10-26T16:15:10.654321",
    "lastModifiedDate": null
  }
]
```

Returns `[]` when none exist.

**Errors**

| Status | When | `message` |
|---|---|---|
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |

---

## 3. Get one plant unit

**Request**

```
GET /api/v1/plant-units/01M5VX0FH8XEGCFTV1K1H3E5XB
```

**Success: `200 OK`** - returns the [plant unit object](#plant-unit-object-response).

**Errors**

| Status | When | `message` |
|---|---|---|
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | Nothing with this uid | `Plant unit not found with uid: NOPE123` |

---

## 4. Update plant unit

**Request**

```
PATCH /api/v1/plant-units/01M5VX0FH8XEGCFTV1K1H3E5XB
```

```json
{
  "plantUnitName": "Unit 1 - Weaving"
}
```

| Field | Required | Rules |
|---|---|---|
| `plantUnitName` | Yes | Same rules as create |

**Success: `200 OK`** - returns the updated object. If the name does not actually change, it comes back unchanged and `lastModifiedDate` is not touched.

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | `plantUnitName` missing or invalid | `Validation failed` (details in `errors`) |
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | Nothing with this uid | `Plant unit not found with uid: NOPE123` |
| 409 | Another plant unit already has this name | `Plant unit already exists with plantUnitName: Head Office` |

---

## 5. Delete plant unit

Permanently deletes it. One that any department is in cannot be deleted; move those departments first.

**Request**

```
DELETE /api/v1/plant-units/01M5VX0FH8XEGCFTV1K1H3E5XB
```

**Success: `200 OK`**

```json
{
  "status": 200,
  "message": "Plant unit deleted successfully with uid: 01M5VX0FH8XEGCFTV1K1H3E5XB",
  "timestamp": "2026-10-26T16:16:02.112233"
}
```

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | Departments are in this plant unit | `Cannot delete plant unit Unit 1 because departments are in it` |
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | Nothing with this uid | `Plant unit not found with uid: NOPE123` |

---

## Common errors (all APIs)

| Status | When | `message` |
|---|---|---|
| 401 | Token missing, invalid or expired | `Authentication token is missing` / `Invalid or expired token` |
| 404 | Wrong URL, for example a typo in the path | `No API found for path: /api/v1/...` |
| 405 | Wrong HTTP method for the URL, for example `PUT` | `PUT method is not supported for this API` |
| 409 | The database rejected the save because of a duplicate unique value | `Request conflicts with existing data` |
| 500 | Unexpected server error. Details are written to the server log, not returned | `Something went wrong` |

Errors use the same format as the other APIs: `status`, `message`, `errors` and `timestamp` (see [UserMasterAPIDOCS.md](UserMasterAPIDOCS.md#error-response-format)).
