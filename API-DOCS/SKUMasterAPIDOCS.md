# SKU Master API

Manages SKUs: create, list, read, update and delete.

- **Base URL:** `https://erp-production-2e6f.up.railway.app/api/v1/skus` - running it locally, the host is `http://localhost:8080` instead
- **Content-Type:** `application/json` (in Postman: Body -> raw -> **JSON**, not Text). The two APIs that take an image file use `multipart/form-data` instead - see [Images](#images)
- **Authentication:** Required. Send `Authorization: Bearer <token>` on every request. Get the token from `POST /public/v1/auth/login` (see [AuthAPIDOCS.md](AuthAPIDOCS.md)).
- **Who can use it:** Only a logged-in `SUPER_ADMIN` or `ADMIN`. Every other role gets `403`.

## How it works

A SKU points at seven other masters. **All of them are chosen by `uid`, never by name**, and all seven are optional:

| Field | Comes from |
|---|---|
| `materialTypeUid` | [MaterialTypeMasterAPIDOCS.md](MaterialTypeMasterAPIDOCS.md) - `GET /api/v1/material-types` |
| `buyerUid` | [BuyerMasterAPIDOCS.md](BuyerMasterAPIDOCS.md) - `GET /api/v1/buyers` |
| `sizeUid` | [SizeMasterAPIDOCS.md](SizeMasterAPIDOCS.md) - `GET /api/v1/sizes` |
| `colourUid` | [ColourMasterAPIDOCS.md](ColourMasterAPIDOCS.md) - `GET /api/v1/colours` |
| `loomTypeUid` | [LoomTypeMasterAPIDOCS.md](LoomTypeMasterAPIDOCS.md) - `GET /api/v1/loom-types` |
| `shapeUid` | [ShapeMasterAPIDOCS.md](ShapeMasterAPIDOCS.md) - `GET /api/v1/shapes` |
| `unitUid` | [UnitMasterAPIDOCS.md](UnitMasterAPIDOCS.md) - `GET /api/v1/units` |

Responses give both the **name and the uid** for each of them, so a list can be shown without a second call.

Only `styleName` and `itemCode` are required. **`itemCode` is unique, ignoring case** - `SKU-1001` and `sku-1001` are the same code.

`status` is `true` unless you create the SKU with `false`. Use it to retire a SKU without deleting it; nothing in the API filters on it yet, so the frontend decides what to hide.

### Bills of material

A SKU can have up to four, `A` to `D`. They sit under the SKU at
`GET /api/v1/skus/{uid}/boms`, but are created and changed through their own APIs - see
[BomAPIDOCS.md](BomAPIDOCS.md).

A SKU that has any BOM **cannot be deleted** until they are gone.

### Production stages

A SKU also carries the **production stages** it runs through, in order - Cutting, then Fabric Weaving, and so on. They come back as `pstages` on every SKU response, and they have their own endpoints under the SKU:

| What you want | Call |
|---|---|
| Get a SKU's stages | `GET /api/v1/skus/{uid}/pstages` |
| Add one stage | `POST /api/v1/skus/{uid}/pstages` |
| Change one stage | `PATCH /api/v1/skus/{uid}/pstages/{stageUid}` |
| Take one stage off | `DELETE /api/v1/skus/{uid}/pstages/{stageUid}` |

Each call touches only the stage it names. The full rules are in [PStageMasterAPIDOCS.md](PStageMasterAPIDOCS.md).

### Images

A SKU can carry **one picture**, and only one. Uploading a second replaces the first rather than adding to it.

Upload whatever you have - **JPG, JPEG, PNG or any other format the server can read** - up to **10 MB**. The server converts it to **WebP** and stores only that, which is typically less than half the size of the JPEG that went in. The original file is not kept; its name, format and size are recorded so you can still see what was uploaded.

There are two ways to get a picture onto a SKU:

| When | Call |
|---|---|
| While creating the SKU | `POST /api/v1/skus` as `multipart/form-data` - see [Create SKU with an image](#1b-create-sku-with-an-image) |
| Any time afterwards | `POST /api/v1/skus/{uid}/image` - see [Upload or replace a SKU image](#6-upload-or-replace-a-sku-image) |

Both are optional. A SKU created without a picture is perfectly valid; `imagePath` and `imageUrl` just come back `null`.

Every SKU response carries two image fields:

| Field | What it is |
|---|---|
| `imagePath` | Where the file sits in storage, relative to the storage folder, e.g. `01M5VJ1PRRG40XHDX59SHWDMDV/rugs.webp` |
| `imageUrl` | The API path that serves the picture itself, e.g. `/api/v1/skus/01M5VJ1PRRG40XHDX59SHWDMDV/image/file` |

**Use `imageUrl` to show the picture**, not `imagePath`: the storage folder is not reachable over HTTP. `imageUrl` needs the same `Authorization: Bearer <token>` header as every other API, so an `<img src>` pointing straight at it will not load - fetch it and show the result as a blob, or proxy it.

The same two fields appear on every SR order line, so an order's SKUs can be shown with their pictures without a second call per line (see [SROrderAPIDOCS.md](SROrderAPIDOCS.md)).

Where the files are kept is a server setting, not something the API exposes:

| Where | Kept in |
|---|---|
| Local | a `SKU Image` folder next to the app |
| Production (Railway) | the `SKU Image/` prefix of the S3 bucket |

`imagePath` is relative to whichever of those is in use, so the same rows read correctly against both and nothing already saved breaks when the storage moves.

The environment picks the backend. Locally nothing needs setting - it defaults to the folder. Production needs these, and the app **refuses to start** if the type is `s3` and any of the keys are missing, rather than failing on the first upload:

| Variable | Value | Needed |
|---|---|---|
| `ERP_STORAGE_TYPE` | `s3` | Yes - without it the app writes to disk, and a restart loses every image |
| `ERP_S3_ENDPOINT` | e.g. `https://t3.storageapi.dev` | Yes for Railway, R2 or MinIO; leave empty for AWS itself |
| `ERP_S3_REGION` | `auto` | Yes |
| `ERP_S3_BUCKET` | the bucket name | Yes |
| `ERP_S3_ACCESS_KEY_ID` | from the bucket's credentials panel | Yes |
| `ERP_S3_SECRET_ACCESS_KEY` | from the bucket's credentials panel | Yes |
| `ERP_SKU_IMAGE_DIR` | folder on disk, key prefix in the bucket | No - defaults to `SKU Image` |
| `ERP_S3_PATH_STYLE_ACCESS` | `true` or `false` | No - defaults to `true`, which is what a custom endpoint normally wants |

The keys live in the environment only; none of them have a default in `application.properties`.

Every create, update and delete is written to the audit log (see [AuditLogAPIDOCS.md](AuditLogAPIDOCS.md)). Uploading, replacing and deleting a picture are logged against the **SKU**, as `imageAdded`, `image` and `imageRemoved`, so one SKU's trail shows its picture coming and going next to everything else about it.

## Identifiers

| Field | Type | Example | Used by |
|---|---|---|---|
| `id` | Number | `1` | Internal database id (not used in any URL) |
| `uid` | String (ULID, 26 chars) | `01M5VJ1PRRG40XHDX59SHWDMDV` | GET by uid, PATCH, DELETE |

## Endpoints

| # | Method | Path | Purpose |
|---|---|---|---|
| 1 | POST | `/api/v1/skus` | Create a SKU (JSON) |
| 1b | POST | `/api/v1/skus` | Create a SKU with its image (multipart) |
| 2 | GET | `/api/v1/skus` | Get all SKUs |
| 3 | GET | `/api/v1/skus/{uid}` | Get one SKU |
| 4 | PATCH | `/api/v1/skus/{uid}` | Update a SKU |
| 5 | DELETE | `/api/v1/skus/{uid}` | Delete a SKU |
| 6 | POST | `/api/v1/skus/{uid}/image` | Upload or replace the SKU's image |
| 7 | GET | `/api/v1/skus/{uid}/image` | Get the image's details |
| 8 | GET | `/api/v1/skus/{uid}/image/file` | Get the picture itself |
| 9 | DELETE | `/api/v1/skus/{uid}/image` | Delete the SKU's image |
| 10 | GET | `/api/v1/skus/{uid}/boms` | Every bill of material of this SKU - see [BomAPIDOCS.md](BomAPIDOCS.md) |

---

## SKU object (response)

```json
{
  "id": 1,
  "uid": "01M5VJ1PRRG40XHDX59SHWDMDV",
  "styleName": "Nordic Weave",
  "itemCode": "SKU-1001",
  "materialType": "Rug",
  "materialTypeUid": "01M5VHYP7701ERYP49H2WR8GG4",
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
  "imagePath": "01M5VJ1PRRG40XHDX59SHWDMDV/rugs.webp",
  "imageUrl": "/api/v1/skus/01M5VJ1PRRG40XHDX59SHWDMDV/image/file",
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
| `materialType` / `materialTypeUid` | String / null | Name and uid of the material type |
| `buyerSkuName` | String / null | The buyer's own name for this SKU |
| `barcodeNo` | String / null | Barcode number (unique, ignoring case) |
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
| `imagePath` | String / null | Where the picture sits in storage; `null` when the SKU has none. See [Images](#images) |
| `imageUrl` | String / null | The API path that serves the picture; `null` when the SKU has none. **This is the one to show** |
| `pstages` | Array | The production stages this SKU runs through, in sequence order; `[]` when it has none. See [PStageMasterAPIDOCS.md](PStageMasterAPIDOCS.md) |
| `createdDate` | DateTime | When it was created |
| `lastModifiedDate` | DateTime / null | When it was last updated; `null` if never updated |

---

## 1. Create SKU

Creates a SKU from plain JSON, with no picture. To upload one at the same time, use
[1b](#1b-create-sku-with-an-image) instead; to add one later, use [6](#6-upload-or-replace-a-sku-image).

**Request**

```
POST /api/v1/skus
Content-Type: application/json
```

```json
{
  "styleName": "Nordic Weave",
  "itemCode": "SKU-1001",
  "materialTypeUid": "01M5VHYP7701ERYP49H2WR8GG4",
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
| `materialTypeUid` | No | `uid` of an existing material type; `404` if it does not exist |
| `buyerSkuName` | No | Max 150 characters |
| `barcodeNo` | No | Max 100 characters. **Unique, ignoring case** - no two SKUs may share a barcode. Leaving it out is fine, and any number of SKUs may have none |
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
| 409 | Another SKU already has this barcode | `SKU already exists with barcodeNo: 8901234567890` |
| 415 | Body sent as something other than JSON or `multipart/form-data` | `Content-Type text/plain is not supported by this API` |

---

## 1b. Create SKU with an image

The same create, sent as `multipart/form-data` so the picture can come with it. Two parts:

| Part | Type | Required | What |
|---|---|---|---|
| `sku` | JSON | Yes | Exactly the body [1. Create SKU](#1-create-sku) takes, with the same rules |
| `image` | File | No | The picture. Any format the server can read - JPG, JPEG, PNG and so on - up to 10 MB |

**Request**

```
POST /api/v1/skus
Content-Type: multipart/form-data
```

```
sku   = {"styleName":"Nordic Weave","itemCode":"SKU-1001","hsnCode":"57050090"}
image = rugs.jpg
```

**In Postman:** Body -> **form-data**. Add a row `sku`, leave its type as **Text**, paste the JSON in, and set that row's own **Content-Type** to `application/json` (the column appears when you hover the row). Add a second row `image`, switch its type to **File** and pick the file.

**With curl:**

```bash
curl -X POST https://erp-production-2e6f.up.railway.app/api/v1/skus   -H "Authorization: Bearer $TOKEN"   -F 'sku={"styleName":"Nordic Weave","itemCode":"SKU-1001"};type=application/json'   -F "image=@rugs.jpg"
```

**From a browser:**

```js
const body = new FormData();
body.append("sku", new Blob([JSON.stringify(sku)], { type: "application/json" }));
body.append("image", file);                     // optional
await fetch("/api/v1/skus", { method: "POST", headers: { Authorization: `Bearer ${token}` }, body });
```

Do **not** set `Content-Type` by hand when sending `FormData` - the browser adds it, with the boundary.

**Success: `201 Created`** - returns the [SKU object](#sku-object-response), with `imagePath` and `imageUrl` filled in when an image was sent.

Leaving the `image` part out creates the SKU without a picture, exactly like [1](#1-create-sku).

**Errors** - the same as [1. Create SKU](#1-create-sku), plus:

| Status | When | `message` |
|---|---|---|
| 400 | The `sku` part is missing | `Request is missing the "sku" part` |
| 400 | The file is not an image, or is in a format the server cannot read | `File rugs.txt is not an image, or is in a format this server cannot read` |
| 400 | The `sku` part was sent without `Content-Type: application/json` | `Content-Type ... is not supported by this API` |
| 413 | The file is over 10 MB | `Uploaded file is too large; the limit is 10 MB` |

If the image is rejected, **the SKU is not created either** - the whole call is rolled back, so you can fix the file and send it again unchanged.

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
| 409 | Another SKU already has this barcode | `SKU already exists with barcodeNo: 8901234567890` |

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

The SKU's picture goes with it - both the row and the stored file.

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | An SR order has this SKU on a line | `Cannot delete SKU SKU-1001 because SR orders have it on a line` |
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No SKU with this uid | `SKU not found with uid: 01M5VJ1PRRG40XHDX59SHWDMDV` |

---

## 6. Upload or replace a SKU image

This is the API for a SKU that was created without a picture, and for changing the picture of one that has it. Either way the SKU ends up with **exactly one** image: an upload onto a SKU that already has one **replaces it**, and the file it replaces is deleted.

**Request**

```
POST /api/v1/skus/01M5VJ1PRRG40XHDX59SHWDMDV/image
Content-Type: multipart/form-data
```

```
image = rugs.jpg
```

| Part | Type | Required | What |
|---|---|---|---|
| `image` | File | Yes | The picture. Any format the server can read - JPG, JPEG, PNG and so on - up to 10 MB |

**In Postman:** Body -> **form-data**, one row named `image`, type switched to **File**.

**With curl:**

```bash
curl -X POST https://erp-production-2e6f.up.railway.app/api/v1/skus/01M5VJ1PRRG40XHDX59SHWDMDV/image   -H "Authorization: Bearer $TOKEN" -F "image=@rugs.jpg"
```

**Success: `201 Created`**

```json
{
  "uid": "01M5Y4K8MMRE82P9FCDY33UHG6",
  "skuUid": "01M5VJ1PRRG40XHDX59SHWDMDV",
  "itemCode": "SKU-1001",
  "originalFileName": "rugs.jpg",
  "originalFormat": "jpg",
  "convertedFileName": "rugs.webp",
  "convertedFormat": "webp",
  "imagePath": "01M5VJ1PRRG40XHDX59SHWDMDV/rugs.webp",
  "imageUrl": "/api/v1/skus/01M5VJ1PRRG40XHDX59SHWDMDV/image/file",
  "originalSizeBytes": 741288,
  "convertedSizeBytes": 309060,
  "createdDate": "2026-10-28T12:42:45.177988",
  "lastModifiedDate": null
}
```

| Field | Type | Description |
|---|---|---|
| `uid` | String | Unique id of the image record |
| `skuUid` | String | The SKU it belongs to |
| `itemCode` | String | That SKU's item code |
| `originalFileName` | String | The name it was uploaded under, e.g. `rugs.jpg` |
| `originalFormat` | String | The format that was uploaded: `jpg`, `jpeg`, `png` ... |
| `convertedFileName` | String | The name it was stored under, always `.webp`, e.g. `rugs.webp` |
| `convertedFormat` | String | Always `webp` |
| `imagePath` | String | Where the file sits in storage, relative to the storage folder |
| `imageUrl` | String | The API path that serves the picture. **This is the one to show** |
| `originalSizeBytes` | Number | Size of the uploaded file |
| `convertedSizeBytes` | Number | Size after the conversion - usually well under half, though a noisy picture can come out bigger |
| `createdDate` | DateTime | When the picture was first uploaded |
| `lastModifiedDate` | DateTime / null | When it was last replaced; `null` if never |

Replacing keeps the same `uid` and `createdDate` and sets `lastModifiedDate`: it is the same record pointing at a new file.

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | The `image` part is missing | `Request is missing the "image" part` |
| 400 | The part is there but empty | `Image file is required` |
| 400 | The file is not an image, or is in a format the server cannot read | `File notes.txt is not an image, or is in a format this server cannot read` |
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No SKU with this uid | `SKU not found with uid: NOPE123` |
| 413 | The file is over 10 MB | `Uploaded file is too large; the limit is 10 MB` |
| 415 | Not sent as `multipart/form-data` | `Content-Type application/json is not supported by this API` |

---

## 7. Get a SKU image's details

The same object [6](#6-upload-or-replace-a-sku-image) returns, without uploading anything. Every SKU response already carries `imagePath` and `imageUrl`, so this is only needed for the formats and the sizes.

**Request**

```
GET /api/v1/skus/01M5VJ1PRRG40XHDX59SHWDMDV/image
```

**Success: `200 OK`** - the image object shown in [6](#6-upload-or-replace-a-sku-image).

**Errors**

| Status | When | `message` |
|---|---|---|
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No SKU with this uid | `SKU not found with uid: NOPE123` |
| 404 | The SKU has no image | `SKU image not found with skuUid: 01M5VJ1PRRG40XHDX59SHWDMDV` |

---

## 8. Get the picture itself

**Request**

```
GET /api/v1/skus/01M5VJ1PRRG40XHDX59SHWDMDV/image/file
```

This is what `imageUrl` points at. It returns the file, not JSON:

```
200 OK
Content-Type: image/webp
Content-Disposition: inline; filename="rugs.webp"
Content-Length: 309060
```

It needs the `Authorization` header like every other API, so `<img src="/api/v1/skus/.../image/file">` on its own will not load. Fetch it and hand the browser a blob:

```js
const res = await fetch(sku.imageUrl, { headers: { Authorization: `Bearer ${token}` } });
img.src = URL.createObjectURL(await res.blob());
```

**Errors**

| Status | When | `message` |
|---|---|---|
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No SKU with this uid | `SKU not found with uid: NOPE123` |
| 404 | The SKU has no image | `SKU image not found with skuUid: 01M5VJ1PRRG40XHDX59SHWDMDV` |
| 404 | There is a record but the file is gone from storage | `SKU image file not found with path: 01M5V.../rugs.webp` |

---

## 9. Delete a SKU image

Deletes the picture and leaves the SKU alone. The stored file goes too.

**Request**

```
DELETE /api/v1/skus/01M5VJ1PRRG40XHDX59SHWDMDV/image
```

**Success: `200 OK`**

```json
{
  "status": 200,
  "message": "SKU image deleted successfully for uid: 01M5VJ1PRRG40XHDX59SHWDMDV",
  "timestamp": "2026-10-28T12:43:10.512233"
}
```

To change a picture there is no need to delete it first - uploading again replaces it.

**Errors**

| Status | When | `message` |
|---|---|---|
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No SKU with this uid | `SKU not found with uid: NOPE123` |
| 404 | The SKU has no image | `SKU image not found with skuUid: 01M5VJ1PRRG40XHDX59SHWDMDV` |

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
