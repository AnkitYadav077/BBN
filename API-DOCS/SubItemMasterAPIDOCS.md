# Sub Item Master API

Manages sub items: the parts an item is made up of, each in one colour, one size and under one material type.

- **Base URL:** `https://erp-production-2e6f.up.railway.app/api/v1/sub-items` - running it locally, the host is `http://localhost:8080` instead
- **Content-Type:** `application/json` (in Postman: Body -> raw -> **JSON**, not Text)
- **Authentication:** Required. Send `Authorization: Bearer <token>` on every request. Get the token from `POST /public/v1/auth/login` (see [AuthAPIDOCS.md](AuthAPIDOCS.md)).
- **Who can use it:** Only a logged-in `SUPER_ADMIN` or `ADMIN`. Every other role gets `403`.

## How it works

`itemName` is **required**. `unitUid` is optional - leave it out and the row simply has none.

Leaving them out does not get round the duplicate rule: two rows with the same name and no unit at all still count as the same row.

The links below are chosen by **`uid`, never by name**, and each must already exist:

| Field | Comes from | Required |
|---|---|---|
| `colourUid` | [ColourMasterAPIDOCS.md](ColourMasterAPIDOCS.md) - `GET /api/v1/colours` | Yes |
| `sizeUid` | [SizeMasterAPIDOCS.md](SizeMasterAPIDOCS.md) - `GET /api/v1/sizes` | Yes |
| `materialTypeUid` | [MaterialTypeMasterAPIDOCS.md](MaterialTypeMasterAPIDOCS.md) - `GET /api/v1/material-types` | Yes |
| `unitUid` | [UnitMasterAPIDOCS.md](UnitMasterAPIDOCS.md) - `GET /api/v1/units` | No |

Responses give both the **name and the uid** for each of them, so a list can be shown without a
second call.

### What counts as a duplicate

Unlike the simpler masters, **the name on its own may repeat**. What cannot repeat is the whole
combination of `itemName + colour + size + materialType + unit`:

```
Cotton Tape + Ivory + 120 x 180 CM + Rug + MTR OK
Cotton Tape + Indigo + 120 x 180 CM + Rug + MTR OK   <- same itemName, something else differs
Cotton Tape + Ivory + 120 x 180 CM + Rug + MTR 409  <- exactly the same combination
```

Case is ignored, so `cotton tape` and `Cotton Tape` are the same name. The error names every field
involved, not just the name:

```
Sub item already exists with itemName + colour + size + materialType + unit: Cotton Tape / Ivory / 120 x 180 CM / Rug / MTR
```

Every create, update and delete is written to the audit log (see [AuditLogAPIDOCS.md](AuditLogAPIDOCS.md)),
filed under the whole combination so one row can be told from another.

## Identifiers

| Field | Type | Example | Used by |
|---|---|---|---|
| `id` | Number | `1` | Internal database id (not used in any URL) |
| `uid` | String (ULID, 26 chars) | `01M63APG1AQETTTGRG6BYHTXSY` | GET by uid, PATCH, DELETE |

## Endpoints

| # | Method | Path | Purpose |
|---|---|---|---|
| 1 | POST | `/api/v1/sub-items` | Create |
| 2 | GET | `/api/v1/sub-items` | Get all |
| 3 | GET | `/api/v1/sub-items/{uid}` | Get one |
| 4 | PATCH | `/api/v1/sub-items/{uid}` | Update |
| 5 | DELETE | `/api/v1/sub-items/{uid}` | Delete |

---

## Sub item object (response)

```json
{
  "id": 1,
  "uid": "01M63APG1AQETTTGRG6BYHTXSY",
  "itemName": "Cotton Tape",
  "colour": "Ivory",
  "colourUid": "01M5VHYPD41W6H6JNBWX2EA059",
  "size": "120 x 180 CM",
  "sizeUid": "01M5VJ13B76MV585X83Z57VMMW",
  "materialType": "Rug",
  "materialTypeUid": "01M5VHYP7701ERYP49H2WR8GG4",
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
| `itemName` | String | Item name |
| `colour` / `colourUid` | String | Name and uid of the colour |
| `size` / `sizeUid` | String | Name and uid of the size |
| `materialType` / `materialTypeUid` | String | Name and uid of the material type |
| `unit` / `unitUid` | String | Name and uid of the unit |
| `status` | Boolean | `true` for an active row. Use it to retire one without deleting it |
| `createdDate` | DateTime | When it was created |
| `lastModifiedDate` | DateTime / null | When it was last updated; `null` if never updated |

---

## 1. Create

**Request**

```
POST /api/v1/sub-items
```

```json
{
  "itemName": "Cotton Tape",
  "colourUid": "01M5VHYPD41W6H6JNBWX2EA059",
  "sizeUid": "01M5VJ13B76MV585X83Z57VMMW",
  "materialTypeUid": "01M5VHYP7701ERYP49H2WR8GG4"
}
```

| Field | Required | Rules |
|---|---|---|
| `itemName` | Yes | Max 150 characters |
| `colourUid` | Yes | `uid` of an existing colour; `404` if it does not exist |
| `sizeUid` | Yes | `uid` of an existing size; `404` if it does not exist |
| `materialTypeUid` | Yes | `uid` of an existing material type; `404` if it does not exist |
| `unitUid` | No | `uid` of an existing unit; `404` if it does not exist |
| `status` | No | Defaults to `true`. It is not part of the duplicate rule: switching a row off does not free its name |

**Success: `201 Created`** - returns the [Sub item object](#sub-item-object-response).

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | A required field is missing, or a value breaks its rules | `Validation failed` (details in `errors`) |
| 400 | Invalid JSON | `Malformed request body` |
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | One of the uids does not exist | `Colour not found with uid: NOPE123` |
| 409 | This exact combination already exists | `Sub item already exists with itemName + colour + size + materialType + unit: Cotton Tape / Ivory / 120 x 180 CM / Rug / MTR` |

---

## 2. Get all

**Request**

```
GET /api/v1/sub-items
```

**Success: `200 OK`** - an array of [Sub item objects](#sub-item-object-response), or `[]` when none exist.

There is no filter or paging yet: every row comes back.

**Errors**

| Status | When | `message` |
|---|---|---|
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |

---

## 3. Get one

**Request**

```
GET /api/v1/sub-items/01M63APG1AQETTTGRG6BYHTXSY
```

**Success: `200 OK`** - returns the [Sub item object](#sub-item-object-response).

**Errors**

| Status | When | `message` |
|---|---|---|
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No sub item with this uid | `Sub item not found with uid: 01M63APG1AQETTTGRG6BYHTXSY` |

---

## 4. Update

Send only the fields you want to change. A field left out, or **sent as `null`, stays as it is** -
this API cannot clear a value or unlink a master.

The duplicate check runs on how the row will look **after** the change, so an edit that would
collide with another row is refused.

**Request**

```
PATCH /api/v1/sub-items/01M63APG1AQETTTGRG6BYHTXSY
```

```json
{
  "colourUid": "01M5VHYPD41W6H6JNBWX2EA059"
}
```

| Field | Required | Rules |
|---|---|---|
| every field | No | Same rules as create |

**Success: `200 OK`** - returns the updated [Sub item object](#sub-item-object-response).

Sending values that are all the same as the current ones changes nothing: no audit entry is
written and `lastModifiedDate` stays as it was.

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | A value breaks its rules | `Validation failed` (details in `errors`) |
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No sub item with this uid | `Sub item not found with uid: 01M63APG1AQETTTGRG6BYHTXSY` |
| 404 | One of the uids you sent does not exist | `Colour not found with uid: NOPE123` |
| 409 | The change would make it a copy of another row | `Sub item already exists with itemName + colour + size + materialType + unit: Cotton Tape / Ivory / 120 x 180 CM / Rug / MTR` |

---

## 5. Delete

Permanently deletes the row. Nothing points at sub items yet, so there is no dependency check.

**Request**

```
DELETE /api/v1/sub-items/01M63APG1AQETTTGRG6BYHTXSY
```

**Success: `200 OK`**

```json
{
  "status": 200,
  "message": "Sub item deleted successfully with uid: 01M63APG1AQETTTGRG6BYHTXSY",
  "timestamp": "2026-10-29T13:30:15.696441"
}
```

**Errors**

| Status | When | `message` |
|---|---|---|
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No sub item with this uid | `Sub item not found with uid: 01M63APG1AQETTTGRG6BYHTXSY` |

---

## A note on deleting the masters this points at

A colour that a sub item uses **cannot be deleted** until the
sub item is gone. Trying gives `400`:

```
Cannot delete colour Ivory because sub items use it
```

The same holds for every master listed in [How it works](#how-it-works).

---

## It may have a BOM of its own

A sub item that is made in the factory rather than bought in has a BOM saying what it is made of.
That lives at [SubItemBomAPIDOCS.md](SubItemBomAPIDOCS.md), one per sub item.

This affects deleting. A sub item cannot be deleted while:

- a SKU's BOM or another sub item's BOM lists it - `Cannot delete sub item X because BOMs use it`;
- it has a BOM of its own - `Cannot delete sub item X because it has a BOM of its own; delete that BOM first`.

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
