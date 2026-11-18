# Mail Order API

Orders that arrive by email, read automatically, waiting for an admin to approve them into SR orders.

- **Base URL:** `https://erp-production-2e6f.up.railway.app/api/v1/mail-orders` - running it locally, the host is `http://localhost:8080` instead
- **Content-Type:** `application/json` (in Postman: Body → raw → **JSON**, not Text)
- **Authentication:** Required. Send `Authorization: Bearer <token>` on every request. Get the token from `POST /public/v1/auth/login` (see [AuthAPIDOCS.md](AuthAPIDOCS.md)).
- **Who can use it:** Only a logged-in `SUPER_ADMIN` or `ADMIN`. Every other role gets `403`.

## What this is for

SR orders used to be typed in by hand from whatever the buyer sent. This reads the mail instead, fills the form in, and leaves it for an admin to check and approve.

**Nothing here creates an SR order on its own.** Every mail ends as a row somebody has to look at. What the automation buys is not the decision - it is that the person is checking a filled-in form instead of typing one.

## The flow

```
Mail arrives at the order mailbox
   │
   ▼
Gmail publishes to Pub/Sub ──push──▶ POST /public/gmail/push   (not yours to call)
   │
   ▼
Subject carries "Reason: ORIGINAL"?  ── no ──▶  status NOT_AN_ORDER, and that is the end of it
   │ yes
   ▼
The order is found in the mail body, or in a PDF / Excel / Word attachment
   │
   ▼
Read into the fixed shape, matched against Buyer Master and SKU Master
   │
   ▼
status READY  or  NEEDS_REVIEW   ◀── this is where your screens start
   │
   ├── GET    /api/v1/mail-orders?status=READY          the approval queue
   ├── GET    /api/v1/mail-orders/{uid}                 one mail, in full
   ├── PATCH  /api/v1/mail-orders/{uid}                 fix the buyer, the dates, the order number
   ├── PATCH  /api/v1/mail-orders/{uid}/items/{itemUid} fix a line
   └── PATCH  /api/v1/mail-orders/{uid}/approve         ▶ the SR order is created
```

**Nothing polls.** Gmail tells the app the moment a mail arrives. There is no "check now" that a user has to remember to press - though `POST /sync` exists if you want one.

### Is the mailbox alright?

Gmail only promises to notify us for seven days at a time. The app renews that with three days to
spare, checks hourly, and retries every hour if a renewal fails - so the expiry itself is not
something to worry about, and an expired watch does not lose mail either: catching up reads
whatever arrived in the gap.

What is worth a corner of a screen is the case where renewing keeps failing - a withdrawn
consent, a permission removed from the Pub/Sub topic. The mailbox goes quiet, and **a quiet
mailbox looks exactly like a mailbox with no new orders in it.**

```
GET /api/v1/mail-orders/mailbox
```

```json
{
  "enabled": true,
  "emailAddress": "orders@shivalika.co",
  "healthy": true,
  "summary": "Mail is being watched. Gmail keeps notifying us for another 158 hours, and the watch renews itself well before that runs out.",
  "watchExpiry": "2026-11-20T04:05:11",
  "hoursUntilExpiry": 158,
  "lastWatchedAt": "2026-11-13T04:05:11",
  "lastNotifiedAt": "2026-11-13T10:42:12",
  "lastHistoryId": 884213,
  "lastWatchError": null
}
```

Show `summary` as it stands, and a red dot when `healthy` is false. Trouble reads like this:

```json
{
  "enabled": true,
  "emailAddress": "orders@shivalika.co",
  "healthy": false,
  "summary": "The watch runs until 2026-11-20T04:05:11, but renewing it is failing, so it will lapse unless this is fixed: Could not start the Gmail watch. Check that gmail-api-push@system.gserviceaccount.com has Publisher on projects/erp/topics/gmail-orders",
  "watchExpiry": "2026-11-20T04:05:11",
  "hoursUntilExpiry": 131,
  "lastWatchError": "Could not start the Gmail watch. Check that gmail-api-push@system.gserviceaccount.com has Publisher on projects/erp/topics/gmail-orders"
}
```

`lastNotifiedAt` is the plainest sign the whole chain works, end to end - Gmail, the topic, the
subscription and our webhook. Nothing else proves that last hop.

## Two things to understand before building the screens

### 1. Every field appears twice

The mail says `"ABC Textile"`. Our Buyer Master holds a row with a `uid`. The response carries **both**:

| Field | What it is |
|---|---|
| `buyerNameText` | what the mail said, word for word. Never changes. |
| `buyer`, `buyerUid` | the master record it was matched to. `null` when nothing matched. |
| `buyerMatched` | `true` when we hold that buyer, `false` when we do not. See below. |

Same on every line: `itemCode` / `itemName` are the buyer's words, `sku` / `skuUid` are our answer.

**Show both.** That is the whole point of the screen: an admin seeing `ABC Textile → ABC Textiles Pvt Ltd` can tell at a glance that the match is wrong. With only the match on screen, there is nothing to tell it against.

### `buyerMatched` is the one flag the screen turns on

`false` means the mail named a buyer we do not hold - or named none at all - and **the mail cannot
be approved** until somebody picks one. So on `false`, the screen offers two things:

1. pick an existing buyer, if the match simply failed on spelling, or
2. create the buyer through [BuyerMasterAPIDOCS.md](BuyerMasterAPIDOCS.md), then
   `PATCH /api/v1/mail-orders/{uid}` with the new `buyerUid`.

It is on the **list** as well as the detail, so "4 mails waiting for a buyer" needs no second call.

**A buyer is never created for you, and a SKU is.** That difference is deliberate, and it is
worth knowing before someone asks for it to be made consistent:

| | Created on approval? | Why |
|---|---|---|
| SKU | **yes** - `skuAutoCreated: true` on the line | a half-filled SKU is visible, flagged, and deleted in a second. The damage stops there |
| Buyer | **no** - approval is refused | a duplicate buyer splits one customer's orders in two, quietly. Nothing errors, nothing shows it, and in two months "what did Kmart order this year" is simply the wrong number. A buyer also carries currency, payment terms and an address that the mail cannot be trusted for |

`currency` has no flag of its own because it does not stop approval - a mail with an unmatched
currency still becomes an order, with the currency left empty. Check `currencyUid == null` if the
screen wants to show it.

### `lowConfidenceFields` - what to highlight for review

The reading scores itself on every field that becomes part of the SR order, 0 to 100. The ones
that came back **under 95** are listed here. Nothing else is: a field read with certainty needs
nothing said about it, and an empty list means nothing on this mail needs a second look.

```json
"lowConfidenceFields": [
  { "field": "deliveryBy", "line": null, "value": null,   "confidence": 40 },
  { "field": "qty",        "line": 2,    "value": "1500", "confidence": 71 }
]
```

| Field | What it is |
|---|---|
| `field` | the name of a field **in this same response** - `buyerName`, `deliveryBy`, `qty`. Highlight the input of that name |
| `line` | which item line it is on, counting from 1, or `null` for the order's own fields |
| `value` | what was read, so the list reads on its own without hunting for the field |
| `confidence` | 0 to 100 |

**A low score on a `null` is the most useful row on the list.** "The order gives no delivery
date" and "there is a delivery date and I could not read it" look identical on the row - both are
`null`. The score is the only thing that tells them apart. The first comes back 100 and is not
listed; the second comes back low and is.

`statusReason` also names them, cut off after the first four:

> `3 field(s) were read with low confidence and should be checked against the document: deliveryBy (40%), line 2 qty (71%).`

**The scale**, as the reading is told to use it:

| Score | What it means |
|---|---|
| 95 - 100 | stated plainly, under a heading that leaves no doubt |
| 70 - 94 | fairly sure, but something could be read another way - an unlabelled column judged by position, a number read across a page break |
| under 70 | worked out from the layout, or the text is faint, broken or garbled, or the document disagrees with itself |

**The threshold is a setting**, `erp.mail-order.ai.confidence-threshold`, 95 by default. Raise it
and more is checked by hand; lower it and more goes through unseen. Every score the model gave is
kept in `extractedJson` whichever way it is set, so changing it loses nothing - but it applies to
mails read **after** the change, not to ones already read.

### Colour and size become rows, not words

The buyer writes `GREEN` and `NO SIZE`. Those words are kept as `colour` and `size`, and they
are also matched against Colour Master and Size Master - the result is `colourUid` and
`sizeUid` on the line.

```json
"colour": "GREEN",   "colourUid": "01M5C1...",
"size":   "NO SIZE", "sizeUid":   null
```

**Why it matters:** a SKU created on approval is built from the **uids**, so a SKU born from a
mail holds an id exactly like one somebody typed in by hand. A uid of `null` beside a word means
that word is not in the master, and the new SKU will have no colour or size until it is added
and set. `statusReason` says so in words, on the lines that are about to make a SKU:

> `Line 1 (ABC-101): the colour "GREEN" is not in the Colour Master, so the new SKU will have none. Add it first if it should.`

**Correcting the word re-matches it.** PATCH the line with `{"colour": "Green"}` and the uid is
looked up again, so the row never keeps pointing at what the reading got wrong.

**On a line already matched to a SKU, these do nothing.** The SKU has its own colour and size,
and that is what the order is made from - the words are only there so a person can see the match
is right.

### 2. `statusReason` is written for the user

It is not a log line. It is a sentence meant to be shown as-is:

> `The buyer "ABC Textile" is not in the Buyer Master. Pick the right buyer, or add them first. Line 2 (ABC-102) has no quantity. Order number PO-2026-101 has already been approved from an earlier mail. Check this is a revision and not the same order arriving twice.`

Put it at the top of the detail screen. It says exactly what to fix.

## Status

| Status | What it means | What the screen does |
|---|---|---|
| `RECEIVED` | fetched, not read yet | nothing; it moves on in seconds |
| `NOT_AN_ORDER` | the subject did not carry `Reason: ORIGINAL` | a separate list, if you want one. Worth having - *"where did my order go?"* is usually answered here |
| `PROCESSING` | being read right now | a spinner |
| `NEEDS_REVIEW` | read, but something wants a person: no delivery date, an unmatched buyer, a new SKU, the document contradicting itself | the pile to work through. `statusReason` says what |
| `READY` | read, nothing missing | the approval queue |
| `APPROVED` | an SR order exists. `srNo` and `srUid` say which | read-only from here on; every edit returns `400` |
| `FAILED` | the file would not open, or the reading failed | `statusReason` says why |

`READY` and `NEEDS_REVIEW` are both approvable. The status is advice, not a gate - approve checks the four things it actually needs at the moment you press it, because an admin has been editing since the status was set.

## Endpoints

| Method | Path | What it does |
|---|---|---|
| `GET` | `/api/v1/mail-orders` | every mail |
| `GET` | `/api/v1/mail-orders?status=READY` | one queue |
| `GET` | `/api/v1/mail-orders/{uid}` | one mail, in full |
| `GET` | `/api/v1/mail-orders/{uid}/items` | just the lines |
| `GET` | `/api/v1/mail-orders/{uid}/attachments` | just the files |
| `GET` | `/api/v1/mail-orders/{uid}/attachments/{attachmentUid}/file` | the file itself |
| `PATCH` | `/api/v1/mail-orders/{uid}` | fix the order's own fields |
| `POST` | `/api/v1/mail-orders/{uid}/items` | add a line the reading missed |
| `PATCH` | `/api/v1/mail-orders/{uid}/items/{itemUid}` | fix a line |
| `DELETE` | `/api/v1/mail-orders/{uid}/items/{itemUid}` | drop a line that should not be there |
| `PATCH` | `/api/v1/mail-orders/{uid}/approve` | **create the SR order** |
| `DELETE` | `/api/v1/mail-orders/{uid}` | throw the mail away |
| `POST` | `/api/v1/mail-orders/sync` | read the mailbox now |

### The list is lighter than the detail

`GET /api/v1/mail-orders` leaves out `bodyText` and `extractedJson` - a page of fifty mails would otherwise carry fifty whole PDFs' worth of text that no list screen shows. Both arrive on `GET /{uid}`.

---

## 1. The approval queue

### Request

```
GET /api/v1/mail-orders?status=READY
Authorization: Bearer <token>
```

### Response `200 OK`

```json
[
  {
    "id": 7,
    "uid": "01M6T4PX9K2WBQ3V7H1ZC8NDR4",
    "gmailMessageId": "19a3f0c2d71b4e55",
    "gmailThreadId": "19a3f0c2d71b4e55",
    "subject": "New Purchase Order - Reason: ORIGINAL",
    "fromAddress": "purchasing@abctextile.com",
    "toAddress": "orders@shivalika.co",
    "receivedDate": "2026-11-13T10:42:11",
    "sourceType": "PDF",
    "status": "READY",
    "statusReason": null,
    "buyerNameText": "ABC Textile",
    "buyer": "ABC Textile",
    "buyerUid": "01M6862WR5F0EWFR5P3K1D8T7Y",
    "buyerMatched": true,
    "currencyText": "USD",
    "currency": "USD",
    "currencyUid": "01M6862WR5F0EWFR5P3K1D8T60",
    "buyerOrderNo": "PO-2026-101",
    "orderDate": "2026-11-12",
    "deliveryBy": "2026-12-25",
    "exFactory": null,
    "merchandiser": null,
    "merchandiserUid": null,
    "marketingHead": null,
    "marketingHeadUid": null,
    "productHead": null,
    "productHeadUid": null,
    "items": [
      {
        "id": 14,
        "uid": "01M6T4PX9K2WBQ3V7H1ZC8NDR5",
        "lineOrder": 1,
        "itemCode": "ABC-101",
        "itemName": "Cotton Rug 4x6",
        "size": "4x6 FT",
        "colour": "Natural",
        "unit": "PCS",
        "sku": "ABC-101",
        "skuUid": "01M6862X3QBT7VZVB1S0782G0Q",
        "styleName": "Cotton Rug 4x6",
        "imageUrl": "/api/v1/skus/01M6862X3QBT7VZVB1S0782G0Q/image/file",
        "skuAutoCreated": false,
        "qty": 500.000,
        "rate": 12.5000,
        "remarks": null,
        "evidence": "ABC-101  Cotton Rug 4x6  Natural  500 PCS  @ 12.50"
      }
    ],
    "attachments": [
      {
        "id": 9,
        "uid": "01M6T4PX9K2WBQ3V7H1ZC8NDR9",
        "fileName": "PO-2026-101.pdf",
        "contentType": "application/pdf",
        "sizeBytes": 48213,
        "downloadUrl": "/api/v1/mail-orders/01M6T4PX9K2WBQ3V7H1ZC8NDR4/attachments/01M6T4PX9K2WBQ3V7H1ZC8NDR9/file",
        "orderSource": true,
        "hasText": true,
        "skippedReason": null
      },
      {
        "id": 10,
        "uid": "01M6T4PX9K2WBQ3V7H1ZC8NDRA",
        "fileName": "signature.png",
        "contentType": "image/png",
        "sizeBytes": 1842,
        "downloadUrl": null,
        "orderSource": false,
        "hasText": false,
        "skippedReason": "Not an order document (signature.png); only PDF, Excel and Word files are read."
      }
    ],
    "srNo": null,
    "srUid": null,
    "bodyText": null,
    "extractedJson": null,
    "aiModel": "gpt-6.1-sol",
    "aiInputTokens": 3184,
    "aiOutputTokens": 742,
    "processedAt": "2026-11-13T10:42:19",
    "createdDate": "2026-11-13T10:42:14",
    "lastModifiedDate": null
  }
]
```

Note the second attachment. **Every file is listed, including the ones nothing was read out of** - a signature image, a calendar invite, a size chart in a format we do not open. An admin chasing an order that came out wrong needs to see there was a file nobody opened, and why. `downloadUrl` is `null` for those, because they are recorded but not kept.

`evidence` on the line is the text it was read from, quoted. Show it on hover, or in a column. It is the difference between *"the quantity is wrong"* and *"the quantity was read wrong"* - two problems with two different fixes.

---

## 2. One mail, in full

### Request

```
GET /api/v1/mail-orders/01M6T4PX9K2WBQ3V7H1ZC8NDR4
Authorization: Bearer <token>
```

### Response `200 OK`

Same shape as above, with two more fields filled in:

```json
{
  "uid": "01M6T4PX9K2WBQ3V7H1ZC8NDR4",
  "...": "everything from the list response",
  "bodyText": "Dear Sir,\n\nPlease find attached our purchase order PO-2026-101.\n\nRegards\nPurchasing\nABC Textile",
  "extractedJson": "{\"buyerName\":\"ABC Textile\",\"buyerOrderNo\":\"PO-2026-101\",\"currency\":\"USD\",\"orderDate\":\"2026-11-12\",\"deliveryBy\":\"2026-12-25\",\"exFactory\":null,\"merchandiserName\":null,\"marketingHeadName\":null,\"productHeadName\":null,\"items\":[{\"itemCode\":\"ABC-101\",\"itemName\":\"Cotton Rug 4x6\",\"size\":\"4x6 FT\",\"colour\":\"Natural\",\"unit\":\"PCS\",\"qty\":500,\"rate\":12.5,\"remarks\":null,\"evidence\":\"ABC-101  Cotton Rug 4x6  Natural  500 PCS  @ 12.50\"}],\"conflicts\":[],\"notes\":null}"
}
```

`extractedJson` is exactly what the reading returned, before anything was matched to a master. It is there so a wrong order can always be traced back to whether the **reading** was wrong or the **matching** was. You probably do not want it on screen; keep it behind a "show what was read" toggle for whoever is debugging.

---

## 3. A mail that needs looking at

The common case. Nothing failed - the reading just could not settle everything on its own.

### Response `200 OK`

```json
{
  "uid": "01M6T4PX9K2WBQ3V7H1ZC8NDS1",
  "subject": "Order Confirmation - Reason: ORIGINAL",
  "sourceType": "EXCEL",
  "status": "NEEDS_REVIEW",
  "statusReason": "The buyer \"ABC Textiles\" is not in the Buyer Master. Pick the right buyer, or add them first. The order has no delivery date, or the date could not be read unambiguously. An SR order cannot be created without one. Line 2 (XYZ-9) does not match any SKU, so approving this will create a new one. Check it is really new before you do.",
  "buyerNameText": "ABC Textiles",
  "buyer": null,
  "buyerUid": null,
  "buyerMatched": false,
  "buyerOrderNo": "PO-2026-102",
  "orderDate": "2026-11-12",
  "deliveryBy": null,
  "items": [
    {
      "uid": "01M6T4PX9K2WBQ3V7H1ZC8NDS2",
      "lineOrder": 1,
      "itemCode": "ABC-101",
      "itemName": "Cotton Rug 4x6",
      "sku": "ABC-101",
      "skuUid": "01M6862X3QBT7VZVB1S0782G0Q",
      "skuAutoCreated": false,
      "qty": 300.000,
      "rate": 12.5000,
      "evidence": "ABC-101\tCotton Rug 4x6\t300\tPCS\t12.50"
    },
    {
      "uid": "01M6T4PX9K2WBQ3V7H1ZC8NDS3",
      "lineOrder": 2,
      "itemCode": "XYZ-9",
      "itemName": "Jute Runner 2x8",
      "sku": null,
      "skuUid": null,
      "styleName": null,
      "imageUrl": null,
      "skuAutoCreated": false,
      "qty": 120.000,
      "rate": 8.0000,
      "evidence": "XYZ-9\tJute Runner 2x8\t120\tPCS\t8.00"
    }
  ],
  "srNo": null,
  "srUid": null
}
```

Three things to fix, and the screen can show all three without any guesswork:

1. `buyer` is `null` while `buyerNameText` says `"ABC Textiles"` → show a buyer picker beside the text.
2. `deliveryBy` is `null` → show a date field, marked required.
3. Line 2 has `sku: null` → show a SKU picker. **Leaving it empty is allowed**: approving creates the SKU. That is the designed behaviour for a new design, not a failure.

### Why `deliveryBy` is null

The reading is told never to guess at an ambiguous date. `03/04/2026` is 3 April to a buyer in London and 4 March to one in New York, and nothing in the document settles it. Rather than pick one, it returns `null` and says so. The order number and the quantities are in the response untouched; only the date is missing, and an admin fills it in once.

---

## 4. Fixing what the reading got wrong

### Fix the order's own fields

```
PATCH /api/v1/mail-orders/01M6T4PX9K2WBQ3V7H1ZC8NDS1
Authorization: Bearer <token>
Content-Type: application/json
```

```json
{
  "buyerUid": "01M6862WR5F0EWFR5P3K1D8T7Y",
  "buyerMatched": true,
  "deliveryBy": "2026-12-31"
}
```

Every field is optional, and only what you send is changed - so one field can be saved without sending the rest back.

| Field | |
|---|---|
| `buyerUid` | from `GET /api/v1/buyers` |
| `currencyUid` | from `GET /api/v1/currencies` |
| `buyerOrderNo` | |
| `orderDate`, `deliveryBy`, `exFactory` | `yyyy-MM-dd` |
| `merchandiserUid`, `marketingHeadUid`, `productHeadUid` | from `GET /api/v1/users`. A buyer's mail never names our own staff, so these always arrive `null`; set them here if the SR order should carry them |

**What you cannot change:** the subject, the sender, `bodyText`, `extractedJson`, and a line's `evidence`. Those are the record of what arrived. An order read wrong has to stay checkable against the thing it was read from.

Response `200 OK` - the whole mail, as in section 2.

### Fix a line

```
PATCH /api/v1/mail-orders/{uid}/items/01M6T4PX9K2WBQ3V7H1ZC8NDS3
```

```json
{
  "skuUid": "01M6862X3QBT7VZVB1S0782G1P",
  "qty": 125
}
```

| Field | |
|---|---|
| `skuUid` | the SKU this line is for. Sending it sets `skuAutoCreated` back to `false` - pointing a line at a real SKU undoes any earlier promise to make one |
| `prodHeadUid` | who is responsible for producing **this** SKU. See below |
| `itemCode`, `itemName`, `size`, `colour`, `unit` | the buyer's words, if they were read wrong |
| `qty`, `rate`, `remarks` | |

#### The product head is per line, not per order

An order of four SKUs can have four different people behind it, so each line carries its own
`prodHeadUid` and it goes straight onto the SR order's matching line when the mail is approved.
That is the same shape the SR order create API has - this was the one field of its line that the
mail flow could not set, and now it can.

```json
{ "prodHeadUid": "01M4U1PX9K2WBQ3V7H1ZC8NDR5" }
```

The response carries both sides, like every other matched field:

```json
"prodHead": "Kashyap",
"prodHeadUid": "01M4U1PX9K2WBQ3V7H1ZC8NDR5"
```

**The reading never fills it in.** A buyer's order does not name our staff, so every line arrives
with `prodHeadUid: null` and stays that way until somebody sets it. Null is a perfectly good
answer and does not stop approval.

**The order has one of its own**, `productHeadUid` on the order-level PATCH, and the two are
independent: setting the order's does not fill in the lines, and setting a line's does not fill
in the order's. That is deliberate - it is exactly how the SR order create API behaves, so the
same payload means the same thing whichever door it comes through. If a screen wants "set them
all to this person", it sends the value on each line.

### Add a line the reading missed

```
POST /api/v1/mail-orders/{uid}/items
```

```json
{
  "skuUid": "01M6862X3QBT7VZVB1S0782G0Q",
  "prodHeadUid": "01M4U1PX9K2WBQ3V7H1ZC8NDR5",
  "itemCode": "ABC-103",
  "itemName": "Wool Rug 3x5",
  "unit": "PCS",
  "qty": 60,
  "rate": 22.00
}
```

Response `201 Created`. The new line's `evidence` reads `"Added by hand, not read from the document"`, so it is obvious later which lines came from the buyer and which did not.

### Drop a line

```
DELETE /api/v1/mail-orders/{uid}/items/{itemUid}
```

For a subtotal row read as an item, which is the usual reason. The remaining lines **renumber**, so `lineOrder` stays 1, 2, 3 for whoever reads them next.

---

## 5. Approving - this is where the SR order is created

### Request

```
PATCH /api/v1/mail-orders/01M6T4PX9K2WBQ3V7H1ZC8NDS1/approve
Authorization: Bearer <token>
```

No body.

### Response `200 OK`

```json
{
  "uid": "01M6T4PX9K2WBQ3V7H1ZC8NDS1",
  "status": "APPROVED",
  "statusReason": "Approved; SR-48 created from this mail.",
  "buyerUid": "01M6862WR5F0EWFR5P3K1D8T7Y",
  "buyerMatched": true,
  "buyerOrderNo": "PO-2026-102",
  "deliveryBy": "2026-12-31",
  "items": [
    {
      "uid": "01M6T4PX9K2WBQ3V7H1ZC8NDS2",
      "lineOrder": 1,
      "itemCode": "ABC-101",
      "sku": "ABC-101",
      "skuUid": "01M6862X3QBT7VZVB1S0782G0Q",
      "skuAutoCreated": false,
      "qty": 300.000
    },
    {
      "uid": "01M6T4PX9K2WBQ3V7H1ZC8NDS3",
      "lineOrder": 2,
      "itemCode": "XYZ-9",
      "itemName": "Jute Runner 2x8",
      "sku": "XYZ-9",
      "skuUid": "01M6T4Q01N8PBVZQ2M5X7KHD30",
      "styleName": "Jute Runner 2x8",
      "skuAutoCreated": true,
      "qty": 120.000
    }
  ],
  "srNo": "SR-48",
  "srUid": "01M6T4Q01N8PBVZQ2M5X7KHD44"
}
```

Line 2 now has a `skuUid` it did not have before, and `skuAutoCreated: true`. That SKU was created by this approval.

From here, `srUid` is an ordinary SR order - `GET /api/v1/sr-orders/{srUid}` (see [SROrderAPIDOCS.md](SROrderAPIDOCS.md)). It is created **unapproved**, exactly like one typed in by hand, and still has to be approved on its own before anything is bought against it. Approving the mail creates the order; it does not approve it.

### Approving twice is safe

The second press returns the same response and makes no second order. Nothing else happens, nothing is written to the audit log.

### What approving refuses

`400 Bad Request`:

```json
{
  "status": 400,
  "message": "This mail cannot be approved yet; it still needs a buyer (the mail said \"ABC Textiles\", which matches no Buyer Master record), a delivery date. Fill it in and approve again.",
  "timestamp": "2026-11-13T11:04:22"
}
```

The four things it needs: a buyer, the buyer's order number, a delivery date, and at least one line. Everything else can be empty.

### SKUs made on approval

A line with no `skuUid` creates one. The code it gets:

| What the mail gave | The SKU's `itemCode` |
|---|---|
| a code the SKU Master does not hold | **that code**, so the same item matches next time this buyer orders it |
| no code at all | `AUTO-000001`, `AUTO-000002`, ... |
| a code that already belongs to a different SKU | the `AUTO-` series, because the column is unique |

The SKU carries only what the mail said: `styleName`, `buyerSkuName`, the buyer, and a `description` reading

> `Created from an order mail. Size as ordered: 2x8 FT. Colour as ordered: Natural. Unit as ordered: PCS. Size, colour, unit and the production stages still have to be filled in.`

**Size, colour, unit, GSM, weight and the production stages are all empty.** It cannot be made until somebody fills them in. `skuAutoCreated: true` on the line is how a screen flags that - a "new SKUs created by this order" list is worth having.

---

## 6. Reading the document the order came from

```
GET /api/v1/mail-orders/{uid}/attachments/{attachmentUid}/file
Authorization: Bearer <token>
```

Returns the file's bytes with its own content type, and `Content-Disposition: inline` - so a PDF opens in a viewer beside the order rather than downloading.

It needs the `Authorization` header like everything else, so fetch it and hand the browser a blob rather than pointing an `<iframe src>` straight at it:

```js
const res = await fetch(attachment.downloadUrl, { headers: { Authorization: `Bearer ${token}` } });
const url = URL.createObjectURL(await res.blob());
// <iframe src={url} />  - and URL.revokeObjectURL(url) when the panel closes
```

`404` when `downloadUrl` was `null` (the file was not an order document, so it was never kept), or when the row says there is a file and the bucket disagrees - a wiped volume, usually.

---

## 7. Throwing a mail away

```
DELETE /api/v1/mail-orders/{uid}
```

For spam that slipped through, or a mail read twice. The files it brought go with it.

`400` once it has been approved:

```json
{
  "status": 400,
  "message": "This mail cannot be deleted: it created SR-48, and that order's record of where it came from would go with it.",
  "timestamp": "2026-11-13T11:20:04"
}
```

---

## 8. Reading the mailbox by hand

```
POST /api/v1/mail-orders/sync
```

```json
{
  "status": 200,
  "message": "Checked the mailbox: 2 new mail(s), 2 read, 0 failed"
}
```

Not how mail normally arrives - Gmail pushes a notification the moment one does - but it is the way to prove the wiring works after setting it up, and the way to pick things up if a notification was ever missed.

---

## Which mails never reach the queue

A mail whose subject does not carry **`Reason: ORIGINAL`** is recorded as `NOT_AN_ORDER` and nothing else happens to it - no files kept, no reading, no cost.

| Subject | |
|---|---|
| `Order Confirmation - Reason: ORIGINAL` | read |
| `New Purchase Order - Reason: ORIGINAL - ABC` | read |
| `PO Received \| reason:original` | read - case and spacing do not matter |
| `Order Confirmation - Reason: DUPLICATE` | `NOT_AN_ORDER` |
| `Revised Order - Reason: CHANGE` | `NOT_AN_ORDER` |
| `Re: Reason: ORIGINALLY agreed terms` | `NOT_AN_ORDER` - `ORIGINAL` has to be the whole word |
| `General Inquiry` | `NOT_AN_ORDER` |

This is decided in Java before anything else happens, and it is never asked of the model. A model asked *"is this an order?"* will sometimes say yes about a duplicate, and everything downstream would believe it.

`GET /api/v1/mail-orders?status=NOT_AN_ORDER` is where to look when a buyer insists they sent an order. `statusReason` quotes the subject they actually used.

---

## What the reading will and will not do

This matters for what your screens should expect.

**It never invents a value.** A field the order does not mention comes back `null`. A `null` costs someone a minute of typing; a plausible guess costs them an order made wrong, and they have no way of knowing to check.

**It never works a value out.** It will not divide a total by a quantity to produce a rate, will not add lines up, and will not carry a quantity down from the line above.

**It never leaves out a line**, even two identical ones, even one missing its quantity. It does not add lines for totals, subtotals, tax or freight.

**It does not resolve contradictions.** Where a document says something twice and differently - a total that does not match the lines, a date in the mail disagreeing with the one in the PDF - it says so and leaves the field null. Those show up in `statusReason` as *"The document contradicts itself: ..."*.

**It ignores signatures, disclaimers, letterhead addresses, and quoted replies** underneath the message.

**No OCR, anywhere.** A scanned PDF with no text layer is `NEEDS_REVIEW` with `"...it is a scan or a picture. This order has to be entered by hand; text is never guessed from an image."` Running OCR would turn one uncertainty into two, and a misread digit in a quantity looks exactly like a correct one by the time it reaches the order.

### More than one readable document

A mail with an order PDF and a size chart PDF is read from the first and flagged:

> `This mail carried 2 readable documents (PO-2026-101.pdf, size-chart.pdf). The order was read from PO-2026-101.pdf - check the others are not a second order.`

Two order documents in one mail is either one order and a chart, or two orders, and only a person can tell which.

### The same order number twice

Said, not enforced:

> `Order number PO-2026-101 has already been approved from an earlier mail. Check this is a revision and not the same order arriving twice.`

A buyer really does send a revision under the number they used before. Refusing it would block a legitimate order; saying nothing would let the same one be made twice.

---

## Setting it up (server side, once)

Not your job as a frontend, but worth knowing what has to exist for any of this to happen. Full detail in [MIGRATIONS.md](../Database-Documention/MIGRATIONS.md).

In Google Cloud: enable the Gmail API and the Pub/Sub API, create a topic, give `gmail-api-push@system.gserviceaccount.com` the **Pub/Sub Publisher** role on that topic, and create a push subscription to `https://<app>/public/gmail/push?token=<secret>`.

On the server: `ERP_MAIL_ORDER_ENABLED=true`, the three Gmail OAuth values, the topic name, the push secret, and `OPENAI_API_KEY`.

With `ERP_MAIL_ORDER_ENABLED` unset or false the whole pipeline is off - no threads, no scheduled jobs, no mailbox - and these APIs still work on whatever has already been read.

## Errors

| Code | When |
|---|---|
| `400` | approving a mail still missing a buyer, order number, delivery date or lines; editing one already approved; deleting one that became an SR order |
| `401` | no token, or an expired one |
| `403` | logged in as anything other than `SUPER_ADMIN` or `ADMIN` |
| `404` | no mail, line or attachment with that `uid`; or the file is gone from the bucket |

A misspelt `?status=` is a `400` naming the ones that exist, not a 500:

```json
{
  "status": 400,
  "message": "Unknown status \"REDY\". It is one of: RECEIVED, NOT_AN_ORDER, PROCESSING, NEEDS_REVIEW, READY, APPROVED, FAILED",
  "timestamp": "2026-11-13T11:33:40"
}
```


```json
{
  "status": 404,
  "message": "Mail order not found with uid: 01M6T4PX9K2WBQ3V7H1ZC8NDXX",
  "timestamp": "2026-11-13T11:31:07"
}
```
