# Production Stage Master API

Manages production stages, and which stages each SKU runs through.

- **Base URL:** `https://erp-production-2e6f.up.railway.app/api/v1/pstages` - running it locally, the host is `http://localhost:8080` instead
- **Content-Type:** `application/json` (in Postman: Body -> raw -> **JSON**, not Text)
- **Authentication:** Required. Send `Authorization: Bearer <token>` on every request. Get the token from `POST /public/v1/auth/login` (see [AuthAPIDOCS.md](AuthAPIDOCS.md)).
- **Who can use it:** Only a logged-in `SUPER_ADMIN` or `ADMIN`. Every other role gets `403`.

## How it works

There are **two things** here:

1. **The list of stages** - `Cutting`, `Fabric Weaving`, `Stitching` and so on. One name each, managed at `/api/v1/pstages`.
2. **Which stages a SKU runs through, and in what order** - kept in its own table and reached through the SKU, at `/api/v1/skus/{uid}/pstages`.

A stage's name is saved exactly as typed with the extra spaces removed, and **names are unique ignoring case**: if `Cutting` exists, creating `cutting` returns `409`.

**A stage that any SKU uses cannot be deleted.** Take it off those SKUs first.

Every create, update and delete, on either side, is written to the audit log (see [AuditLogAPIDOCS.md](AuditLogAPIDOCS.md)). Changes to a SKU's stages are recorded against **the SKU**, so one SKU's history reads in one place.

## Endpoints

### The stage list

| # | Method | Path | Purpose |
|---|---|---|---|
| 1 | POST | `/api/v1/pstages` | Create a stage |
| 2 | GET | `/api/v1/pstages` | Get all stages |
| 3 | GET | `/api/v1/pstages/{uid}` | Get one stage |
| 4 | PATCH | `/api/v1/pstages/{uid}` | Rename a stage |
| 5 | DELETE | `/api/v1/pstages/{uid}` | Delete a stage (only if no SKU uses it) |

### A SKU's stages

| # | Method | Path | Purpose |
|---|---|---|---|
| 6 | GET | `/api/v1/skus/{uid}/pstages` | Get the stages of one SKU |
| 7 | POST | `/api/v1/skus/{uid}/pstages` | Add one stage to a SKU |
| 8 | PATCH | `/api/v1/skus/{uid}/pstages/{stageUid}` | Change one stage |
| 9 | DELETE | `/api/v1/skus/{uid}/pstages/{stageUid}` | Take one stage off a SKU |

**Each call touches only the stage it names.** Adding a fourth stage leaves the other three on their own rows; nothing is wiped and rewritten.

---

## Stage object (response)

```json
{
  "id": 1,
  "uid": "01M5Y3HK5C85MBNGDEETZ9CBVX",
  "pstageName": "Cutting",
  "createdDate": "2026-10-27T12:47:40.123456",
  "lastModifiedDate": null
}
```

| Field | Type | Description |
|---|---|---|
| `id` | Number | Database id |
| `uid` | String | Unique public id |
| `pstageName` | String | The name (unique, ignoring case) |
| `createdDate` | DateTime | When it was created |
| `lastModifiedDate` | DateTime / null | When it was last renamed; `null` if never renamed |

## SKU stage object (response)

```json
{
  "uid": "01M5Y3J7FFKE71N8EBCX22TGF5",
  "pstage": "Cutting",
  "pstageUid": "01M5Y3HK5C85MBNGDEETZ9CBVX",
  "sequence": 1
}
```

| Field | Type | Description |
|---|---|---|
| `uid` | String | Unique id of this stage **on this SKU**, used in the stage URLs |
| `pstage` | String | Name of the stage |
| `pstageUid` | String | `uid` of the stage in the stage list |
| `sequence` | Number | 1, 2, 3 ... the order the stages run in for this SKU |

Stages always come back **in sequence order**, lowest first.

---

## 1. Create stage

**Request**

```
POST /api/v1/pstages
```

```json
{
  "pstageName": "Cutting"
}
```

| Field | Required | Rules |
|---|---|---|
| `pstageName` | Yes | Max 100 characters. Must start with a letter or digit; only letters, digits, spaces and the symbols & ( ) . / ' and - . Must not already exist, ignoring case |

**Success: `201 Created`** - returns the [stage object](#stage-object-response).

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | `pstageName` missing or invalid | `Validation failed` (details in `errors`) |
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 409 | Name already exists | `Production stage already exists with pstageName: cutting` |

---

## 2. Get all stages

Use this to fill the stage dropdown on the SKU form.

**Request**

```
GET /api/v1/pstages
```

**Success: `200 OK`** - an array of [stage objects](#stage-object-response), or `[]` when none exist.

---

## 3. Get one stage

```
GET /api/v1/pstages/01M5Y3HK5C85MBNGDEETZ9CBVX
```

**Success: `200 OK`** - returns the [stage object](#stage-object-response).

**Errors**

| Status | When | `message` |
|---|---|---|
| 404 | Nothing with this uid | `Production stage not found with uid: NOPE123` |

---

## 4. Rename stage

```
PATCH /api/v1/pstages/01M5Y3HK5C85MBNGDEETZ9CBVX
```

```json
{
  "pstageName": "Cutting & Trimming"
}
```

**Success: `200 OK`** - returns the updated object. If the name does not change, it comes back unchanged and `lastModifiedDate` is not touched.

Renaming here changes what every SKU using the stage shows.

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | `pstageName` missing or invalid | `Validation failed` |
| 404 | Nothing with this uid | `Production stage not found with uid: NOPE123` |
| 409 | Another stage already has this name | `Production stage already exists with pstageName: Stitching` |

---

## 5. Delete stage

```
DELETE /api/v1/pstages/01M5Y3HK5C85MBNGDEETZ9CBVX
```

**Success: `200 OK`**

```json
{
  "status": 200,
  "message": "Production stage deleted successfully with uid: 01M5Y3HK5C85MBNGDEETZ9CBVX",
  "timestamp": "2026-10-27T12:50:42.024650"
}
```

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | SKUs use this stage | `Cannot delete production stage Cutting because SKUs use it` |
| 404 | Nothing with this uid | `Production stage not found with uid: NOPE123` |

---

## 6. Get the stages of one SKU

**Request**

```
GET /api/v1/skus/01M5Y3HKJ8P2R4T6V8X0Z2B4DF/pstages
```

**Success: `200 OK`**

```json
[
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
]
```

In sequence order. Returns `[]` when the SKU has no stages yet. The same list also comes back inside the SKU itself, as `pstages` (see [SKUMasterAPIDOCS.md](SKUMasterAPIDOCS.md)).

**Errors**

| Status | When | `message` |
|---|---|---|
| 404 | No SKU with this uid | `SKU not found with uid: NOPE123` |

---

## 7. Add one stage to a SKU

**Request**

```
POST /api/v1/skus/01M5Y3HKJ8P2R4T6V8X0Z2B4DF/pstages
```

```json
{
  "pstageUid": "01M5Y3HK5C85MBNGDEETZ9CBVX",
  "sequence": 1
}
```

| Field | Required | Rules |
|---|---|---|
| `pstageUid` | Yes | `uid` of an existing stage; `404` if it does not exist |
| `sequence` | No | 1 or more. **Left out means "put it at the end"** - the highest sequence on that SKU plus one |

**The same stage cannot be put on a SKU twice.**

**Success: `201 Created`** - returns the whole SKU, with its `pstages` list already back in order, so the table can be redrawn from one response.

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | `pstageUid` missing, or `sequence` is 0 or negative | `Validation failed` |
| 404 | No SKU, or no stage with that `pstageUid` | `SKU not found with uid: NOPE123` / `Production stage not found with uid: NOPE123` |
| 409 | This stage is already on the SKU | `SKU stage already exists with pstageName: Cutting` |

---

## 8. Change one stage on a SKU

Changes **only the stage named in the URL**, and only the fields sent. Use it to renumber a stage or swap it for a different one.

**Request**

```
PATCH /api/v1/skus/01M5Y3HKJ8P2R4T6V8X0Z2B4DF/pstages/01M5Y3J7FFKE71N8EBCX22TGF5
```

```json
{
  "sequence": 3
}
```

| Field | Required | Rules |
|---|---|---|
| `pstageUid` | No | Swaps the stage. Cannot be one the SKU already has |
| `sequence` | No | 1 or more |

**Success: `200 OK`** - returns the whole SKU, with `pstages` already reordered.

Sequences are **not** renumbered for you. Setting one stage to 3 does not push the others along; two stages may end up sharing a number, and then they fall back to the order they were added. Send the numbers you want.

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | A value breaks its rules | `Validation failed` |
| 404 | No SKU, or this SKU has no stage with that uid | `SKU stage not found with uid: NOPE123` |
| 409 | The SKU already has the stage you are swapping to | `SKU stage already exists with pstageName: Stitching` |

---

## 9. Take one stage off a SKU

Removes **only that stage**. The rest stay as they are, keeping their sequence numbers.

**Request**

```
DELETE /api/v1/skus/01M5Y3HKJ8P2R4T6V8X0Z2B4DF/pstages/01M5Y3J7FFKE71N8EBCX22TGF5
```

**Success: `200 OK`**

```json
{
  "status": 200,
  "message": "SKU stage deleted successfully with uid: 01M5Y3J7FFKE71N8EBCX22TGF5",
  "timestamp": "2026-10-27T12:48:20.341970"
}
```

The stage itself stays in the stage list; only the link to this SKU goes.

**Errors**

| Status | When | `message` |
|---|---|---|
| 404 | No SKU, or this SKU has no stage with that uid | `SKU stage not found with uid: NOPE123` |

---

## Common errors (all APIs)

| Status | When | `message` |
|---|---|---|
| 401 | Token missing, invalid or expired | `Authentication token is missing` / `Invalid or expired token` |
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | Wrong URL, for example a typo in the path | `No API found for path: /api/v1/...` |
| 405 | Wrong HTTP method for the URL, for example `PUT` | `PUT method is not supported for this API` |
| 409 | The database rejected the save because of a duplicate unique value | `Request conflicts with existing data` |
| 500 | Unexpected server error. Details are written to the server log, not returned | `Something went wrong` |

Errors use the same format as the other APIs: `status`, `message`, `errors` and `timestamp` (see [UserMasterAPIDOCS.md](UserMasterAPIDOCS.md#error-response-format)).
