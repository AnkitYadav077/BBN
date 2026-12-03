# Stock API

Manages how much of each item there is: enter the total, list, filter and read stock, get the tab counts and totals for the stock screen, change the total and delete it. The other figures (in stock, reserved, available, in use) are worked out by the server from the total, the approved rent orders (see [RentOrderAPIDOCS.md](RentOrderAPIDOCS.md)) the goods sent out on delivery challans (see [GoodsOutwardAPIDOCS.md](GoodsOutwardAPIDOCS.md)) and the goods back on return challans (see [GoodsInwardAPIDOCS.md](GoodsInwardAPIDOCS.md)).

- **Base URL:** `https://bbn-production-f421cfae.up.railway.app/api/v1/stocks` - running it locally, the host is `http://localhost:8080` instead
- **Content-Type:** `application/json` (in Postman: Body → raw → **JSON**, not Text)
- **Authentication:** Required. Send `Authorization: Bearer <token>` on every request. Get the token from `POST /public/v1/auth/login` (see [AuthAPIDOCS.md](AuthAPIDOCS.md)).
- **Who can use it:** Only a logged-in `SUPER_ADMIN` or `ADMIN`. Every other role gets `403`.

## How it works

**One stock row per item.** Stock is entered for an item (`itemUid` in [ItemMasterAPIDOCS.md](ItemMasterAPIDOCS.md)) once; entering it a second time for the same item returns `409`. Stock can be entered for any existing item, active or switched off.

**Only the total is entered.** `totalQty` is everything of the item the business owns, and it is the only figure you send — on create and on PATCH. The other four figures are worked out by the server, saved with the row, and returned in every response. There is no way to send them.

**The item's details come with it.** Every stock row also shows the item's status and what the item links to — item type, size, quality, color and unit (with the unit's code as the UOM) — by name and by uid. A link the item does not have is `null`. Renaming one of those records changes what the stock shows. These are what the [list filters](#2-get-all-stock) work on.

**When the figures are worked out again.** Each time one of these happens, the figures of the items it touches are worked out again and saved:

| What happens | Items worked out again |
|---|---|
| Stock is created | That item. Orders approved **before** the stock was entered already count as reserved |
| The total is changed (`PATCH`) | That item |
| A rent order request is approved — a new order or a change (see [RentOrderRequestAPIDOCS.md](RentOrderRequestAPIDOCS.md#6-approve-a-request)) | Every item on the request, and on a change every item the order had before (a line dropped frees its quantity) |
| An approved rent order is deleted (see [RentOrderAPIDOCS.md](RentOrderAPIDOCS.md#4-delete-rent-order)) | Every item on the order |
| A goods outward challan is made (see [GoodsOutwardAPIDOCS.md](GoodsOutwardAPIDOCS.md#3-make-a-challan)) | Every item sent on the challan |
| A goods inward return challan is made (see [GoodsInwardAPIDOCS.md](GoodsInwardAPIDOCS.md#3-make-a-return-challan)) | Every item returned on the challan |

A **pending** request reserves nothing; neither does a rejected or cancelled one. Only approved orders count.

**Edited by hand.** `edited` is `true` and `totalQtyEditedAt` is set once the total has been changed with PATCH after the stock was entered; until then `edited` is `false` and `totalQtyEditedAt` is `null`. Approvals, order deletes and challans never set it — they move `lastModifiedDate` instead. `lastUpdated` is when anything on the row last changed (an edit, a reservation or goods sent out), or when it was entered if nothing has changed since.

**What can be refused because of stock.**

- **Approving a request** is refused (`400`) if any item on it would end up with `available` below `0`, or if an item on it has no stock entered. The whole approval is rolled back: the order is not written or changed, and the request stays `PENDING`. See [Approve a request](RentOrderRequestAPIDOCS.md#6-approve-a-request).
- **The total** cannot be set below `reserved + inUse` (`400`), on create or on PATCH.
- **Stock** cannot be deleted while `reserved` or `inUse` is not `0` (`400`) — so not while any of it is out on a challan.
- **A challan** is checked against the order's lines (it cannot send more than a line has remaining), not against the stock: sending does not change `available`. See [GoodsOutwardAPIDOCS.md](GoodsOutwardAPIDOCS.md#3-make-a-challan).
- **A return challan** is never refused because of stock: it can only raise `inStock` and `available`. It is checked against what is with the customer on each line (see [GoodsInwardAPIDOCS.md](GoodsInwardAPIDOCS.md#3-make-a-return-challan)).
- **An item** that has stock cannot be deleted (`400`); delete its stock first, or switch the item off (see [ItemMasterAPIDOCS.md](ItemMasterAPIDOCS.md#5-delete-item)).

**Two approvals at once.** While an approval, a total change or a challan is working out an item's figures, that item's stock row is locked. A second approval of the same item waits for the first to finish and then sees what it reserved, so two approvals together can never promise more than there is.

Every create, total change and delete is written to the audit log with `entityType` `Stock` and the item's name as `entityName` (see [AuditLogAPIDOCS.md](AuditLogAPIDOCS.md) and [Audit log](#audit-log)). The automatic recalculations (after an approval, an order delete, a challan or a return challan) are not logged.

## How the figures are worked out

| Field | Formula | Meaning |
|---|---|---|
| `totalQty` | Entered | Everything of the item the business owns |
| `inUse` | Sum of `qty` of the item on every goods outward challan `−` sum on every goods inward (return) challan | Out at the customer and not yet back (see [GoodsOutwardAPIDOCS.md](GoodsOutwardAPIDOCS.md) and [GoodsInwardAPIDOCS.md](GoodsInwardAPIDOCS.md)) |
| `inStock` | `totalQty − inUse` | Physically here |
| `reserved` | Sum of `qty` of the item on every approved rent order line `−` `inUse` | Promised to customers but not yet sent out |
| `available` | `inStock − reserved` | What can still be promised. Sending goods out does not change it: `inStock` and `reserved` both drop by what is sent. Goods coming back raise it: `inStock` goes up and `reserved` does not move |

`reserved` and `inUse` are **counted afresh** from the approved rent order lines, the delivery challan lines and the return challan lines every time, never added to or taken from, so they always match the orders and challans they stand for. The same item on two lines of one order counts both lines.

**Worked example** — a road with a total of 100:

| Step | `totalQty` | `inUse` | `inStock` | `reserved` | `available` |
|---|---|---|---|---|---|
| Stock entered with a total of 100 | 100 | 0 | 100 | 0 | 100 |
| An order of 40 approved (`SR-3`) | 100 | 0 | 100 | 40 | 60 |
| A second order of 10 approved (`SR-4`) | 100 | 0 | 100 | 50 | 50 |
| Challan `OUT-1` sends 25 of the 40 on `SR-3` | 100 | 25 | 75 | 25 | 50 |
| Challan `OUT-2` sends 15 more on `SR-3` | 100 | 40 | 60 | 10 | 50 |
| Total changed to 120 | 120 | 40 | 80 | 10 | 70 |
| Return challan `IN-1` brings 15 back on `SR-3` | 120 | 25 | 95 | 10 | 85 |
| Return challan `IN-2` brings the other 25 back | 120 | 0 | 120 | 10 | 110 |

Approving an order only moves `reserved`; `inStock` stays 100 until the goods actually go out. Sending goods moves them from `reserved` to `inUse`, so `available` stays 50 through both challans. Goods coming back leave `inUse` and go back into `inStock` and `available`; `reserved` stays at `SR-4`'s 10. A third order of 60 at the third step would be refused: 50 is available, so the road would be short by 10. When the total was changed, it could not be set below 50 (`reserved` 10 + `inUse` 40); after both returns it could go down to 10. The challans themselves are in [GoodsOutwardAPIDOCS.md](GoodsOutwardAPIDOCS.md#how-it-works) and [GoodsInwardAPIDOCS.md](GoodsInwardAPIDOCS.md#how-it-works).

## Identifiers

| Field | Type | Example | Used by |
|---|---|---|---|
| `id` | Number | `1` | Internal database id (not used in any URL) |
| `uid` | String (ULID, 26 chars) | `01K6F2B4C6D8E0F2G4H6J8K0MP` | GET, PATCH, DELETE |
| `itemUid` | String (ULID, 26 chars) | `01K6C7R1STVWXYZABCDEFGHJKM` | Create, the `itemUid` filter, and `GET /api/v1/stocks/item/{itemUid}` — the item's `uid` from [ItemMasterAPIDOCS.md](ItemMasterAPIDOCS.md) |
| `itemTypeUid`, `sizeUid`, `qualityUid`, `colorUid`, `unitUid` | String (ULID, 26 chars) / null | `01K6C1T4V5W6X7Y8Z9A0BCDEFG` | The list filters — the `uid` of the item's type, size, quality, color and unit |

`id` and `uid` are generated by the server. Always use `uid`.

## Endpoints

| # | Method | Path | Purpose |
|---|---|---|---|
| 1 | POST | `/api/v1/stocks` | Enter the stock of an item |
| 2 | GET | `/api/v1/stocks` | Get stock, sorted by item name; optional filters |
| 3 | GET | `/api/v1/stocks/summary` | Tab counts and column totals, with the same filters |
| 4 | GET | `/api/v1/stocks/{uid}` | Get one stock row |
| 5 | GET | `/api/v1/stocks/item/{itemUid}` | Get the stock of one item, by the item's uid |
| 6 | PATCH | `/api/v1/stocks/{uid}` | Change the total |
| 7 | DELETE | `/api/v1/stocks/{uid}` | Delete stock (only if nothing is reserved or in use) |
| 8 | PATCH | `/api/v1/stocks/bulk` | Change the totals of many stock rows at once |

---

## Stock object (response)

POST, GET (except `/summary`) and PATCH return stock in this shape (DELETE returns a message).

```json
{
  "id": 2,
  "uid": "01K6F2B4C6D8E0F2G4H6J8K0MP",
  "item": "Durrie Floor Rug 10x14",
  "itemUid": "01K6C7R1STVWXYZABCDEFGHJKM",
  "itemStatus": true,
  "itemType": "Finished Goods",
  "itemTypeUid": "01K6C2A3B4C5D6E7F8G9H0JKMN",
  "size": "10x14 ft",
  "sizeUid": "01K6C5J7K8M9N0PQRSTVWXYZAB",
  "quality": "Handloom Cotton",
  "qualityUid": "01K6C3E5F6G7H8J9K0MNPQRSTV",
  "color": "Indigo Blue",
  "colorUid": "01K6C1S3T4V5W6X7Y8Z9A0BCDE",
  "unitCode": "PCS",
  "unit": "Pieces",
  "unitUid": "01K6C4K9M0NPQRSTVWXYZABCDE",
  "totalQty": 25.000,
  "inStock": 25.000,
  "reserved": 10.000,
  "available": 15.000,
  "inUse": 0.000,
  "edited": false,
  "totalQtyEditedAt": null,
  "lastUpdated": "2026-11-25T11:00:00",
  "createdDate": "2026-11-25T09:00:00",
  "lastModifiedDate": "2026-11-25T11:00:00"
}
```

This is the rug after `SR-1` was approved with a line of 10 rugs: 25 owned, all of them here, 10 promised, 15 still free. The total has not been changed by hand, so `edited` is `false`; `lastUpdated` is the approval that reserved the 10.

| Field | Type | Description |
|---|---|---|
| `id` | Number | Database id |
| `uid` | String | Unique public id of the stock row |
| `item` | String | Name of the item |
| `itemUid` | String | `uid` of that item |
| `itemStatus` | Boolean | The item's own status: `true` if active, `false` if switched off |
| `itemType` | String / null | Name of the item's type; `null` if the item has none |
| `itemTypeUid` | String / null | `uid` of that type |
| `size` | String / null | Name of the item's size; `null` if none |
| `sizeUid` | String / null | `uid` of that size |
| `quality` | String / null | Name of the item's quality; `null` if none |
| `qualityUid` | String / null | `uid` of that quality |
| `color` | String / null | Name of the item's color; `null` if none |
| `colorUid` | String / null | `uid` of that color |
| `unitCode` | String / null | The UOM: code of the item's unit, for example `PCS`; `null` if the item has no unit |
| `unit` | String / null | Name of that unit |
| `unitUid` | String / null | `uid` of that unit |
| `totalQty` | Number | Entered: everything of the item the business owns (3 decimal places) |
| `inStock` | Number | Worked out: `totalQty − inUse` |
| `reserved` | Number | Worked out: the item's qty on approved rent orders, less what has gone out on challans |
| `available` | Number | Worked out: `inStock − reserved` |
| `inUse` | Number | Worked out: the item's qty sent out on goods outward challans, less what came back on goods inward (return) challans |
| `edited` | Boolean | `true` once the total has been changed by hand since the stock was entered |
| `totalQtyEditedAt` | DateTime / null | When the total was last changed by hand; `null` if never |
| `lastUpdated` | DateTime | `lastModifiedDate` if set, otherwise `createdDate` |
| `createdDate` | DateTime | When the stock was entered |
| `lastModifiedDate` | DateTime / null | When any figure last changed — a total change, or a recalculation after an approval, an order delete or a challan; `null` if never changed |

The quantities are stored with 3 decimal places, so stock read back shows `25.000` even if you sent `25`. The response to the POST or PATCH itself can show the total as you sent it.

---

## 1. Enter stock

**Request**

```
POST /api/v1/stocks
```

```json
{
  "itemUid": "01K6C7R1STVWXYZABCDEFGHJKM",
  "totalQty": 25
}
```

| Field | Required | Rules |
|---|---|---|
| `itemUid` | Yes | `uid` of an existing item. Not blank. Max 64 characters. The item must not already have stock |
| `totalQty` | Yes | `0` or more. Up to 9 digits before the decimal point and 3 after. Must be at least what approved orders already reserve for the item |

**Success: `201 Created`**

```json
{
  "id": 2,
  "uid": "01K6F2B4C6D8E0F2G4H6J8K0MP",
  "item": "Durrie Floor Rug 10x14",
  "itemUid": "01K6C7R1STVWXYZABCDEFGHJKM",
  "itemStatus": true,
  "itemType": "Finished Goods",
  "itemTypeUid": "01K6C2A3B4C5D6E7F8G9H0JKMN",
  "size": "10x14 ft",
  "sizeUid": "01K6C5J7K8M9N0PQRSTVWXYZAB",
  "quality": "Handloom Cotton",
  "qualityUid": "01K6C3E5F6G7H8J9K0MNPQRSTV",
  "color": "Indigo Blue",
  "colorUid": "01K6C1S3T4V5W6X7Y8Z9A0BCDE",
  "unitCode": "PCS",
  "unit": "Pieces",
  "unitUid": "01K6C4K9M0NPQRSTVWXYZABCDE",
  "totalQty": 25,
  "inStock": 25,
  "reserved": 0,
  "available": 25,
  "inUse": 0,
  "edited": false,
  "totalQtyEditedAt": null,
  "lastUpdated": "2026-11-25T09:00:00",
  "createdDate": "2026-11-25T09:00:00",
  "lastModifiedDate": null
}
```

No order had the rug yet, so nothing is reserved. If approved orders already have the item, `reserved` counts them straight away — for example, entering 25 rugs after `SR-1` (10 rugs) was approved gives `reserved` `10.000` and `available` `15.000`. Entering the stock does not count as an edit: `edited` stays `false`.

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | `itemUid` or `totalQty` missing or invalid | `Validation failed` (details in `errors`, for example `"totalQty": "must be greater than or equal to 0"`, `"totalQty": "numeric value out of bounds (<9 digits>.<3 digits> expected)"`) |
| 400 | Invalid JSON, or `totalQty` not a number | `Malformed request body` |
| 400 | The total is less than what approved orders already reserve | `The total of Durrie Floor Rug 10x14 cannot be 8: 10.000 is reserved and 0 is in use, so it must be at least 10.000` |
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No item with this `itemUid` | `Item not found with uid: NOPE123` |
| 409 | The item already has stock | `Stock already exists with item: Durrie Floor Rug 10x14` |
| 415 | Body not sent as JSON | `Content-Type text/plain is not supported by this API` |

---

## 2. Get all stock

Returns stock rows **sorted by item name**, narrowed by any mix of the filters below. With no filters, it returns the stock of every **active** item; an item with no stock entered is never listed.

**Request**

```
GET /api/v1/stocks
GET /api/v1/stocks?view=available
GET /api/v1/stocks?colorUid=01K6C1T4V5W6X7Y8Z9A0BCDEFG
```

**Query parameters** — all optional:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `view` | String | `all` | Which tab: `all`, `available` (`available` > 0), `outOfStock` (`available` ≤ 0), `reserved` (`reserved` > 0) or `inUse` (`inUse` > 0). Case does not matter |
| `itemUid` | String, one or several | any | Only these items |
| `itemTypeUid` | String, one or several | any | Only items of these item types |
| `sizeUid` | String, one or several | any | Only items of these sizes |
| `qualityUid` | String, one or several | any | Only items of these qualities |
| `colorUid` | String, one or several | any | Only items of these colors |
| `unitUid` | String, one or several | any | Only items in these units |
| `itemStatus` | String | `active` | The **item's** status: `active`, `inactive` or `all`. Case does not matter. By default the stock of switched-off items is hidden |
| `editedOnly` | Boolean | `false` | `true`: only stock whose total has been changed by hand since it was entered (`edited` is `true`). `false` is the same as leaving it out |
| `search` | String | none | Part of the item, item type, size, quality or color name, ignoring case. Spaces at the ends are trimmed. `%` and `_` are matched as themselves, not as wildcards. Max 100 characters |

**How the filters combine.**

- Each uid filter takes **one value or several**, either repeated (`colorUid=A&colorUid=B`) or comma separated (`colorUid=A,B`). Up to 100 values per filter.
- Values of **one** filter are ORed: `colorUid=A,B` means color A **or** color B.
- **Different** filters are ANDed: `colorUid=A&sizeUid=C` means color A **and** size C.
- Blank values are ignored, so `?colorUid=` means any color.
- An item with no link of a kind (for example no color) still shows when that filter is not set, but never matches it when it is.
- A `search` matches if any of the five names contains it.

**Examples**

| What you want | URL |
|---|---|
| Everything that can still be promised | `GET /api/v1/stocks?view=available` |
| All white items (one value) | `GET /api/v1/stocks?colorUid=01K6C1T4V5W6X7Y8Z9A0BCDEFG` |
| White or indigo items (repeated) | `GET /api/v1/stocks?colorUid=01K6C1T4V5W6X7Y8Z9A0BCDEFG&colorUid=01K6C1S3T4V5W6X7Y8Z9A0BCDE` |
| White or indigo items (comma) | `GET /api/v1/stocks?colorUid=01K6C1T4V5W6X7Y8Z9A0BCDEFG,01K6C1S3T4V5W6X7Y8Z9A0BCDE` |
| White finished goods that are reserved | `GET /api/v1/stocks?view=reserved&colorUid=01K6C1T4V5W6X7Y8Z9A0BCDEFG&itemTypeUid=01K6C2A3B4C5D6E7F8G9H0JKMN` |
| Out of stock, among switched-off items too | `GET /api/v1/stocks?view=outOfStock&itemStatus=all` |
| Totals changed by hand, with "rug" in a name | `GET /api/v1/stocks?editedOnly=true&search=rug` |
| Two particular items | `GET /api/v1/stocks?itemUid=01K6C7Q0RSTVWXYZABCDEFGHJK,01K6C7R1STVWXYZABCDEFGHJKM` |

**Success: `200 OK`** — `GET /api/v1/stocks`:

```json
[
  {
    "id": 3,
    "uid": "01K6F2C5D7E9F1G3H5J7K9M1NQ",
    "item": "Banquet Chair White",
    "itemUid": "01K6C7S2TVWXYZABCDEFGHJKMN",
    "itemStatus": true,
    "itemType": "Finished Goods",
    "itemTypeUid": "01K6C2A3B4C5D6E7F8G9H0JKMN",
    "size": null,
    "sizeUid": null,
    "quality": null,
    "qualityUid": null,
    "color": "White",
    "colorUid": "01K6C1T4V5W6X7Y8Z9A0BCDEFG",
    "unitCode": "PCS",
    "unit": "Pieces",
    "unitUid": "01K6C4K9M0NPQRSTVWXYZABCDE",
    "totalQty": 200.000,
    "inStock": 200.000,
    "reserved": 50.000,
    "available": 150.000,
    "inUse": 0.000,
    "edited": false,
    "totalQtyEditedAt": null,
    "lastUpdated": "2026-11-26T12:40:00",
    "createdDate": "2026-11-25T09:05:00",
    "lastModifiedDate": "2026-11-26T12:40:00"
  },
  {
    "id": 2,
    "uid": "01K6F2B4C6D8E0F2G4H6J8K0MP",
    "item": "Durrie Floor Rug 10x14",
    "itemUid": "01K6C7R1STVWXYZABCDEFGHJKM",
    "itemStatus": true,
    "itemType": "Finished Goods",
    "itemTypeUid": "01K6C2A3B4C5D6E7F8G9H0JKMN",
    "size": "10x14 ft",
    "sizeUid": "01K6C5J7K8M9N0PQRSTVWXYZAB",
    "quality": "Handloom Cotton",
    "qualityUid": "01K6C3E5F6G7H8J9K0MNPQRSTV",
    "color": "Indigo Blue",
    "colorUid": "01K6C1S3T4V5W6X7Y8Z9A0BCDE",
    "unitCode": "PCS",
    "unit": "Pieces",
    "unitUid": "01K6C4K9M0NPQRSTVWXYZABCDE",
    "totalQty": 25.000,
    "inStock": 25.000,
    "reserved": 10.000,
    "available": 15.000,
    "inUse": 0.000,
    "edited": false,
    "totalQtyEditedAt": null,
    "lastUpdated": "2026-11-25T11:00:00",
    "createdDate": "2026-11-25T09:00:00",
    "lastModifiedDate": "2026-11-25T11:00:00"
  },
  {
    "id": 1,
    "uid": "01K6F2A3B4C5D6E7F8G9H0JKMN",
    "item": "Shamiana Tent 20x40",
    "itemUid": "01K6C7Q0RSTVWXYZABCDEFGHJK",
    "itemStatus": true,
    "itemType": "Finished Goods",
    "itemTypeUid": "01K6C2A3B4C5D6E7F8G9H0JKMN",
    "size": null,
    "sizeUid": null,
    "quality": null,
    "qualityUid": null,
    "color": "White",
    "colorUid": "01K6C1T4V5W6X7Y8Z9A0BCDEFG",
    "unitCode": "PCS",
    "unit": "Pieces",
    "unitUid": "01K6C4K9M0NPQRSTVWXYZABCDE",
    "totalQty": 4.000,
    "inStock": 4.000,
    "reserved": 3.000,
    "available": 1.000,
    "inUse": 0.000,
    "edited": false,
    "totalQtyEditedAt": null,
    "lastUpdated": "2026-11-26T12:40:00",
    "createdDate": "2026-11-25T09:00:00",
    "lastModifiedDate": "2026-11-26T12:40:00"
  }
]
```

This is after `RQ-2` changed `SR-1` to 3 tents, 10 rugs and 50 chairs (see [RentOrderRequestAPIDOCS.md](RentOrderRequestAPIDOCS.md#6-approve-a-request)). The tent and chair rows moved at that approval; the rug line did not change, so its row still shows the first approval's time. With `?colorUid=01K6C1T4V5W6X7Y8Z9A0BCDEFG` (White) only the chair and the tent come back; with `?search=indigo` only the rug.

Returns `[]` when nothing matches.

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | `view` or `itemStatus` not one of its values, `editedOnly` not `true`/`false`, more than 100 values in a filter, or `search` over 100 characters | `Validation failed` (details in `errors`, for example `"view": "must be one of all, available, outOfStock, reserved, inUse"`, `"itemStatus": "must be one of active, inactive, all"`) |
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |

A uid that matches nothing is not an error; it just matches no rows.

---

## 3. Get the summary

The tab badges and the footer of the stock screen, in one call. Takes **the same query parameters** as [Get all stock](#2-get-all-stock).

- `counts` — how many rows each tab would show under the filters. `view` is **ignored** here, so all five counts are always given. `available` + `outOfStock` always equals `all`.
- `totals` — the number of rows and the sum of each figure over the rows of the **requested** `view` (default `all`), so they match the list returned with the same parameters.

**Request**

```
GET /api/v1/stocks/summary
GET /api/v1/stocks/summary?view=reserved&colorUid=01K6C1T4V5W6X7Y8Z9A0BCDEFG
```

**Success: `200 OK`** — `GET /api/v1/stocks/summary`, for the three rows above:

```json
{
  "counts": {
    "all": 3,
    "available": 3,
    "outOfStock": 0,
    "reserved": 3,
    "inUse": 0
  },
  "totals": {
    "items": 3,
    "totalQty": 229.000,
    "inStock": 229.000,
    "reserved": 63.000,
    "available": 166.000,
    "inUse": 0.000
  }
}
```

200 chairs + 25 rugs + 4 tents = 229; reserved 50 + 10 + 3 = 63; available 150 + 15 + 1 = 166.

`GET /api/v1/stocks/summary?view=reserved&colorUid=01K6C1T4V5W6X7Y8Z9A0BCDEFG` (white items, reserved tab) gives the same tab counts for the white items only — `all` 2, `available` 2, `outOfStock` 0, `reserved` 2, `inUse` 0 — and `totals` over the chair and the tent: `items` 2, `totalQty` 204.000, `inStock` 204.000, `reserved` 53.000, `available` 151.000, `inUse` 0.000.

| Field | Type | Description |
|---|---|---|
| `counts.all` | Number | Rows matching the filters |
| `counts.available` | Number | … of which `available` > 0 |
| `counts.outOfStock` | Number | … of which `available` ≤ 0 |
| `counts.reserved` | Number | … of which `reserved` > 0 |
| `counts.inUse` | Number | … of which `inUse` > 0 |
| `totals.items` | Number | Rows in the requested view |
| `totals.totalQty` | Number | Sum of `totalQty` over those rows |
| `totals.inStock` | Number | Sum of `inStock` |
| `totals.reserved` | Number | Sum of `reserved` |
| `totals.available` | Number | Sum of `available` |
| `totals.inUse` | Number | Sum of `inUse` |

When nothing matches, every count is `0` and every total is `0`.

**Errors** — the same as [Get all stock](#2-get-all-stock).

---

## 4. Get one stock row

Returns the row whatever the item's status (the `itemStatus` filter applies to the list and summary only).

**Request**

```
GET /api/v1/stocks/01K6F2B4C6D8E0F2G4H6J8K0MP
```

**Success: `200 OK`** - returns the [stock object](#stock-object-response).

**Errors**

| Status | When | `message` |
|---|---|---|
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No stock with this uid | `Stock not found with uid: NOPE123` |

---

## 5. Get the stock of an item

Looks the stock up by the item rather than by the stock row — handy when you have an item and want to know how many are free. Works for switched-off items too.

**Request**

```
GET /api/v1/stocks/item/01K6C7R1STVWXYZABCDEFGHJKM
```

**Success: `200 OK`** - returns the [stock object](#stock-object-response) of that item.

**Errors**

| Status | When | `message` |
|---|---|---|
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | The item has no stock entered, or there is no item with this uid | `Stock not found with itemUid: 01K6C7R1STVWXYZABCDEFGHJKM` |

Both cases give the same `404`; use `GET /api/v1/items/{uid}` to tell them apart.

---

## 6. Change the total

The total is the only thing that can be changed. `inStock`, `reserved` and `available` are worked out again from it and saved, and the row is marked as edited (`edited` `true`, `totalQtyEditedAt` now).

**Request**

```
PATCH /api/v1/stocks/01K6F2B4C6D8E0F2G4H6J8K0MP
```

```json
{
  "totalQty": 30
}
```

| Field | Required | Rules |
|---|---|---|
| `totalQty` | Yes | `0` or more. Up to 9 digits before the decimal point and 3 after. Must be at least `reserved + inUse` |

**Success: `200 OK`**

```json
{
  "id": 2,
  "uid": "01K6F2B4C6D8E0F2G4H6J8K0MP",
  "item": "Durrie Floor Rug 10x14",
  "itemUid": "01K6C7R1STVWXYZABCDEFGHJKM",
  "itemStatus": true,
  "itemType": "Finished Goods",
  "itemTypeUid": "01K6C2A3B4C5D6E7F8G9H0JKMN",
  "size": "10x14 ft",
  "sizeUid": "01K6C5J7K8M9N0PQRSTVWXYZAB",
  "quality": "Handloom Cotton",
  "qualityUid": "01K6C3E5F6G7H8J9K0MNPQRSTV",
  "color": "Indigo Blue",
  "colorUid": "01K6C1S3T4V5W6X7Y8Z9A0BCDE",
  "unitCode": "PCS",
  "unit": "Pieces",
  "unitUid": "01K6C4K9M0NPQRSTVWXYZABCDE",
  "totalQty": 30,
  "inStock": 30.000,
  "reserved": 10.000,
  "available": 20.000,
  "inUse": 0.000,
  "edited": true,
  "totalQtyEditedAt": "2026-11-27T10:15:00",
  "lastUpdated": "2026-11-27T10:15:00",
  "createdDate": "2026-11-25T09:00:00",
  "lastModifiedDate": "2026-11-27T10:15:00"
}
```

Five more rugs bought: the total goes from 25 to 30, the 10 on `SR-1` stay reserved, and 20 are now free. The rug now shows up under `?editedOnly=true`.

If the total you send equals the current one (`30` when it is `30.000`), the stock is returned unchanged: nothing is worked out again, `edited`, `totalQtyEditedAt` and `lastModifiedDate` are not touched and no audit entry is written.

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | `totalQty` missing or invalid | `Validation failed` (details in `errors`, for example `"totalQty": "must not be null"`) |
| 400 | Invalid JSON, or `totalQty` not a number | `Malformed request body` |
| 400 | The total is less than `reserved + inUse` | `The total of Durrie Floor Rug 10x14 cannot be 8: 10.000 is reserved and 0.000 is in use, so it must be at least 10.000` |
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No stock with this uid | `Stock not found with uid: NOPE123` |
| 415 | Body not sent as JSON | `Content-Type text/plain is not supported by this API` |

To bring the total below what is reserved, first free some of it: change or delete the orders that reserve it.

---

## 7. Delete stock

Permanently deletes an item's stock row. Only allowed while nothing is reserved and nothing is in use, so stock that approved orders count on cannot disappear. Afterwards the item has no stock entered, so a request with that item cannot be approved until stock is entered again.

**Request**

```
DELETE /api/v1/stocks/01K6F2B4C6D8E0F2G4H6J8K0MP
```

**Success: `200 OK`**

```json
{
  "status": 200,
  "message": "Stock deleted successfully with uid: 01K6F2B4C6D8E0F2G4H6J8K0MP",
  "timestamp": "2026-11-27T10:30:00"
}
```

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | Something is reserved or in use | `Cannot delete the stock of Durrie Floor Rug 10x14 because 10.000 is reserved and 0.000 is in use` |
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No stock with this uid | `Stock not found with uid: 01K6F2B4C6D8E0F2G4H6J8K0MP` |

---

## 8. Bulk change totals

Changes the total of many stock rows in one request, for example after a stock count. Each row names a stock row by its `uid` and carries in `data` the same body that [change the total](#6-change-the-total) takes.

- **1 to 500 rows** per request. An empty list, or more than 500 rows, returns `400 Validation failed`.
- **Same rules as the single PATCH.** Every row goes through the very same change: the total cannot go below what is reserved plus what is in use, the figures are worked out again, and an audit log entry is written - one per row whose total actually changed. A row sent with its current total is accepted and changes nothing.
- **All or nothing.** The whole request is one transaction. The first bad row stops it, and nothing from the rows before it is kept. Fix that row and send the whole request again.
- **Row numbers.** A field that fails validation is reported in `errors` by its place in the list, counting from `0`: `items[2].data.totalQty` is the third row. Any other error is the one that row would get on its own, with the same status, and its message starts with the row number counting from `1`: `Row 3: The total of Base Plate cannot be 5: ...`.
- The same `uid` twice in one request is refused (`400`, `Row 2: uid ... is sent more than once`).

**Request**

```
PATCH /api/v1/stocks/bulk
```

```json
{
  "items": [
    { "uid": "01K6F2B4C6D8E0F2G4H6J8K0MP", "data": { "totalQty": 150 } },
    { "uid": "01K6F2C5D7E9F1G3H5J7K9M1NQ", "data": { "totalQty": 80 } }
  ]
}
```

| Field | Required | Rules |
|---|---|---|
| `items` | Yes | 1 to 500 rows |
| `items[].uid` | Yes | The stock row's `uid` (not the item's) |
| `items[].data.totalQty` | Yes | Same as [change the total](#6-change-the-total): 0 or more, up to 3 decimals, at least reserved + in use |

**Success: `200 OK`** - returns the [stock objects](#stock-object-response) after the change, in the same order as `items`.

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | `items` missing, empty or more than 500 rows; a row without `uid` or `data`; a `totalQty` missing or invalid | `Validation failed` (details in `errors`, for example `"items[1].data.totalQty": "must be greater than or equal to 0"`) |
| 400 | A row's total is below what is reserved plus in use | `Row 2: The total of Base Plate cannot be 5: 10.000 is reserved and 0 is in use, so it must be at least 10.000` |
| 400 | The same `uid` in two rows | `Row 3: uid 01K6F2B4C6D8E0F2G4H6J8K0MP is sent more than once` |
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | A row's `uid` is not a stock row | `Row 1: Stock not found with uid: NOPE123` |

---

## Audit log

Every entry has `entityType` `Stock`, the stock row's `uid` as `entityUid` and the item's name (`Durrie Floor Rug 10x14`) as `entityName`. The user shown is whoever made the call.

| Call | `action` | `changes` |
|---|---|---|
| Enter stock | `CREATE` | Empty |
| Change the total | `UPDATE` | `totalQty`: old → new, for example `25.000` → `30` |
| Delete stock | `DELETE` | Empty |

Only these three are logged. The recalculations after a rent order request is approved, a rent order is deleted, or a delivery or return challan is made change the worked-out figures but write no `Stock` entry; the approval, delete or challan itself is logged on the request, the order or the challan (`Goods outward` / `Goods inward`).

Look up a stock row's history with `GET /api/v1/audit-logs?entityUid=01K6F2B4C6D8E0F2G4H6J8K0MP`, or all stock with `GET /api/v1/audit-logs?entityType=Stock`.

---

## Common errors (all APIs)

| Status | When | `message` |
|---|---|---|
| 401 | Token missing, invalid or expired | `Authentication token is missing` / `Invalid or expired token` |
| 404 | Wrong URL, for example a typo in the path | `No API found for path: /api/v1/...` |
| 405 | Wrong HTTP method for the URL, for example `PUT` | `PUT method is not supported for this API` |
| 409 | The database rejected the save because of a duplicate unique value (rare, for example two creates for the same item at the same moment) | `Request conflicts with existing data` |
| 500 | Unexpected server error. Details are written to the server log, not returned | `Something went wrong` |

Errors use the same format as the other APIs: `status`, `message`, `errors` and `timestamp` (see [UserMasterAPIDOCS.md](UserMasterAPIDOCS.md#error-response-format)).
