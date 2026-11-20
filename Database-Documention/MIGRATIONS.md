# Migrations to run by hand

`spring.jpa.hibernate.ddl-auto=update` creates new tables and adds new columns on its own, but it
**does not change a column that already exists**. Adding `unique = true` to an entity field whose
column is already in the database therefore has no effect on the database: the application still
refuses the duplicate, because every one of these is also checked in the service before saving,
but the database itself would let two rows through if two requests raced.

So each change below has to be run once against every database that already has the table -
production included. Running one twice is harmless: it fails with "Duplicate key name" and
changes nothing.

## Before running: check for duplicates

A unique index cannot be added to a column that already holds duplicates; the `alter` fails and
nothing changes. Check first, and clean up anything it reports:

```sql
select lower(size_name)     v, count(*) n from size_master     where size_name     is not null group by v having n > 1;
select lower(buyer_name)    v, count(*) n from buyer_master    where buyer_name    is not null group by v having n > 1;
select lower(barcode_no)    v, count(*) n from sku_master      where barcode_no    is not null group by v having n > 1;
select lower(currency_name) v, count(*) n from currency_master where currency_name is not null group by v having n > 1;
select lower(username)      v, count(*) n from user_master     where username      is not null group by v having n > 1;
```

## 2026-10-31 (BOM approval) - nothing to run, but approve the BOMs again

One new table, `bom_approved_line`, which `ddl-auto=update` creates by itself.

It holds a copy of each BOM taken when it was approved, and that copy is what material
requirements read. A BOM approved before this release has no copy, so its live lines are used
instead - which is what was approved, and means nothing breaks on the day. The fallback only
lasts until someone edits that BOM: the edit sends it back for approval, and approving it writes
the copy properly.

Nothing has to be done. Re-approving the BOMs already in use just moves them onto the copy
sooner.

## 2026-10-31 (material requirements) - nothing to run

Three new nullable columns: `waste` on `bom_yarn`, `bom_sub_item` and `bom_accessory`.
`ddl-auto=update` adds those by itself. The material requirement APIs store nothing of their
own - they read the order and its BOMs and work the answer out each time - so there is no table
behind them.

## 2026-10-29 (BOM) - nothing to run

The BOM release adds four new tables - `bom`, `bom_yarn`, `bom_sub_item`, `bom_accessory` - and
one new nullable column, `ordered_item.bom_type`. `ddl-auto=update` does both of those by itself:
it only ever refuses to change a column that is already there, and none of these are.

Listed here so nobody goes looking for a migration that does not exist.

## 2026-10-29 (later) - new fields on three masters

Sub item, yarn and accessories each gained columns, and accessories' `quality` changed from a
typed-in string to a link to the new `quality_master`. `ddl-auto=update` adds the new columns but
**leaves the old `quality` column in place, still NOT NULL**, which makes every insert fail. It
also leaves each table's unique index listing the old set of columns.

These three tables were created the same day and were empty, so the simplest fix is to let
Hibernate build them again from scratch. **Check they are still empty first** - this throws away
whatever is in them:

```sql
select 'sub_item_master' t, count(*) n from sub_item_master
union all select 'yarn_master', count(*) from yarn_master
union all select 'accessories_master', count(*) from accessories_master;
```

All three at 0, then drop them and restart the service; Hibernate recreates them on boot:

```sql
set foreign_key_checks = 0;
drop table if exists sub_item_master;
drop table if exists yarn_master;
drop table if exists accessories_master;
set foreign_key_checks = 1;
```

If any of them does hold rows, do not drop it - say so and the columns can be moved over by hand
instead.

## 2026-10-29 - no master may hold a duplicate

Five columns became unique. The name masters (colour, item type, loom type, production stage,
plant unit, role, shape, department, unit) and the four new masters (sub item, yarn, accessories,
miscellaneous) already had their uniqueness from the start and need nothing.

```sql
alter table size_master     add constraint uk_size_master_size_name         unique (size_name);
alter table buyer_master    add constraint uk_buyer_master_buyer_name       unique (buyer_name);
alter table sku_master      add constraint uk_sku_master_barcode_no         unique (barcode_no);
alter table currency_master add constraint uk_currency_master_currency_name unique (currency_name);
alter table user_master     add constraint uk_user_master_username          unique (username);
```

`barcode_no` and `currency_name` are nullable, and MySQL lets a unique index hold any number of
NULLs, so SKUs without a barcode and currencies without a name are unaffected.

## 2026-11-02 (sub item BOMs) - nothing to run

Four new tables, all created by `ddl-auto=update` on its own:

| Table | Holds |
|---|---|
| `sub_item_bom` | One BOM per sub item - unique on `sub_item_id` |
| `sub_item_bom_yarn` | Its yarn lines |
| `sub_item_bom_sub_item` | Its sub item lines, which is what makes the BOMs a tree |
| `sub_item_bom_approved_line` | The copy taken when one is approved |

The unique index `uk_sub_item_bom_sub_item` **is** created here, unlike the ones above: Hibernate
writes the full `create table` for a table it is making for the first time, and only skips
constraints when altering a table that already exists. Verified against the live schema with
`show create table sub_item_bom`.

No existing table or column changed, so nothing has to be run by hand and no data has to be
migrated. Sub items that are bought in simply have no row here.

## 2026-11-02 (SR order approval copy) - one update to run

A new table and a new column, both created by `ddl-auto=update`:

| What | Holds |
|---|---|
| `sr_order_approved_item` | Each order line as it stood when the order was last approved - the whole line, so the approved order can be shown complete |
| `sr_order.ever_approved` | Whether the order has **ever** been approved, which is not the same as `is_approve` |

Material requirements read the copy instead of the live lines, and both they and
`GET /api/v1/sr-orders/approved` list orders by `ever_approved` instead of `is_approve`. So an
order edited after approval goes on showing what was signed off until the edit is approved too,
and appears on the pending list at the same time with what is being asked for.

Four line fields send an approved order back: `sku_id`, `qty`, `rate` and `bom_type`, plus a line
being added or removed. The rest of a line is copied so the approved order can be shown whole,
but editing it leaves the approval alone.

**This one needs a backfill.** `ddl-auto=update` adds `ever_approved` as `0` for every existing
row, so orders approved before this release would drop off the requirements list, and they have no
copy to read either. Run both of these once per database:

```sql
-- orders already approved have been approved at least once
update sr_order set ever_approved = true where is_approve = true;

-- and they need a copy to read; this builds it from their live lines
insert into sr_order_approved_item
    (uid, created_date, sr_order_id, sku_id, item_uid, bom_type, qty, rate, prod_head_id,
     order_percent, prod_percent, remarks, line_order)
select
    lower(hex(random_bytes(16))), now(6), i.sr_order_id, i.sku_id, i.uid, i.bom_type, i.qty,
    i.rate, i.prod_head_id, i.order_percent, i.prod_percent, i.remarks,
    row_number() over (partition by i.sr_order_id order by i.id) - 1
from ordered_item i
join sr_order o on o.id = i.sr_order_id
where o.ever_approved = true
  and not exists (select 1 from sr_order_approved_item a where a.sr_order_id = o.id);
```

The second statement takes the live lines as the approved ones, which is what they were before
this release - nothing else was ever recorded. It skips any order that already has a copy, so
running it twice is harmless.

Neither was needed on production in this case: every table except `user_master`, `role_master`
and `department_master` had just been emptied, so there were no orders to backfill.

### Checking the backfill

```sql
select o.id, concat('SR-', o.ion) sr, o.is_approve, o.ever_approved,
       (select count(*) from ordered_item i where i.sr_order_id = o.id) live_lines,
       (select count(*) from sr_order_approved_item a where a.sr_order_id = o.id) copied_lines
from sr_order o order by o.id;
```

Every row with `ever_approved = 1` should have `copied_lines` equal to `live_lines`.

## 2026-11-03 (vendors) - nothing to run

Two new tables, both created by `ddl-auto=update`:

| Table | Holds |
|---|---|
| `vendor_type_master` | What a vendor supplies - one name per row, unique |
| `vendor_master` | The suppliers themselves |

Every column on `vendor_master` is nullable but `uid` and `status`: a vendor is entered as a name
and filled in as the paperwork arrives, so nothing is forced.

Four of them still carry a unique index - `code`, `supplier_name`, `gst_number` and `pan_number`.
That works precisely because MySQL counts two NULLs as different: any number of vendors may have
no GST number yet, but no two may share one that is filled in. The service checks the same four
case-insensitively before saving, so the refusal names the field rather than surfacing as a bare
constraint error.

No existing table or column changed, so nothing has to be run by hand.

## 2026-11-03 (purchase orders) - nothing to run

Two new tables, both created by `ddl-auto=update`:

| Table | Holds |
|---|---|
| `purchase_order` | One order on one vendor, cut against an SR order |
| `purchase_order_item` | What is being bought on it, and at what rate |

Worth knowing about the shape of these two.

**Nothing about required, ordered or balance is stored.** Required is worked out from the
approved BOMs, ordered by adding up the lines of every purchase order already cut against the SR
order, and balance is the difference. A column would mean two answers to one question, and the
stored one going wrong the moment a BOM is approved.

**`purchase_order_item.colour` and `unit_name` are text, not links.** A requirement is one
material, in one colour, in one unit, and the approved copy of a BOM spells those out as text -
so matching an order line back to the requirement it fills compares the same text. Held as
links, renaming a colour would quietly break the match, the order would drop out of the ordered
total, and the same quantity could be bought twice.

**`po_no` is generated and unique** - see the entry below, which has the one statement that has
to be run by hand.

The item table already has `sub_item_id` and `accessories_id` beside `yarn_id`, though only yarn
can be ordered through the API today. They are there so the other two need no change to the table
when their turn comes.

No existing table or column changed, so nothing has to be run by hand.

## 2026-11-03 (purchase order numbers) - two statements to run

`po_no` started out as a plain column, saved as whatever was typed. It is now generated -
`PO/2627/000001`, the count never starting again - and has to be unique, or two orders could end
up sharing a number.

`ddl-auto=update` **will not do this**: the column already exists, and it never changes one that
does. Run both statements once per database that already has the table:

```sql
alter table purchase_order modify column po_no varchar(32) not null;
alter table purchase_order add unique key uk_purchase_order_po_no (po_no);
```

Both were run on the development database. **Production needs them too** - the table was created
there by an earlier deploy, with the old column.

### Before running: check what is there

The first statement fails if any row has no number, the second if two rows share one:

```sql
select count(*) total, count(po_no) with_number from purchase_order;
select po_no, count(*) n from purchase_order group by po_no having n > 1;
```

Clear anything they report first. An order saved under the old code carries whatever was typed -
usually the buyer's PO - which is left alone: the generator skips anything not in the
`PO/____/______` shape when working out the next count, so an old number cannot throw it off.

### Checking it worked

```sql
select column_name, column_type, is_nullable, column_key
from information_schema.columns
where table_schema = database() and table_name = 'purchase_order' and column_name = 'po_no';
```

It should read `varchar(32)`, `NO`, `UNI`.

## 2026-11-04 (optional buyer code, plant unit address) - one statement to run

`buyer_master.buyer_code` is now optional - a buyer is often entered before anyone has given it a
code. It stays unique where it is filled in, because MySQL counts two NULLs as different.

`ddl-auto=update` **will not drop the NOT NULL**: the column already exists, and it never changes
one that does. Run this once per database:

```sql
alter table buyer_master modify column buyer_code varchar(50) null;
```

Run on the development database. **Production needs it too.**

The five new columns on `plant_unit_master` - `address_line1`, `address_line2`, `city`,
`pin_code`, `state` - need nothing: they are new, and new columns are added on their own.

Nothing was needed for size either. `length`, `width` and `height` were already
`decimal(12,3)`, so `3.45` and `3.5` were always stored as sent; there was nothing to change.

### Checking it worked

```sql
select column_name, is_nullable, column_key from information_schema.columns
where table_schema = database() and table_name = 'buyer_master' and column_name = 'buyer_code';
```

It should read `YES` and `UNI`.

## 2026-11-05 (sub items bought or job worked) - nothing to run

One new column and one new table, both made by `ddl-auto=update`:

| What | Holds |
|---|---|
| `purchase_order_item.sub_item_type` | `JOB_WORK` or `PURCHASE`; null on a yarn or accessory line |
| `purchase_order_item_material` | The raw material sent out with a job work line |

The column is on the order line rather than on `sub_item_master` because the choice is made each
time something is bought - the same sub item can be job worked on one order and bought on the
next. On the master it could only ever have had one answer.

The table is written when a job work order is cut, from the sub item's BOM as it was last
approved, times how many are being made - and then left alone. What was promised to a job worker
does not change because the BOM was revised afterwards, which is why it is stored rather than
worked out again on every read.

No existing table or column changed, so nothing has to be run by hand.

## 2026-11-12 (sub items are filed under a material type) - two columns to swap

**This entry replaces an earlier one that had the two the wrong way round.** It was written as
though the SKU moved; it is the sub item that moves.

SKUs are filed under an **item type**, as they always were - nothing about them changed in the
end. **Sub items** used to be filed under an item type too, and are now filed under a
**material type**, a master of its own.

| What | How |
|---|---|
| `material_type_master` | New table, created by `ddl-auto=update` |
| `sub_item_master.material_type_id` | New column, `not null`, added by `ddl-auto=update` |
| `sub_item_master.item_type_id` | **Must be dropped by hand** - it is `not null` and nothing sets it any more, so every insert fails until it is gone |

A database that briefly had `sku_master.material_type_id` from the first version of this change
has to drop that too; one that never did can ignore it.

`ddl-auto` never drops a column, so both go by hand. Read each constraint's real name first -
Hibernate's names differ per database:

```sql
select table_name, constraint_name, column_name
from information_schema.key_column_usage
where table_schema = database() and referenced_table_name is not null
  and ((table_name = 'sub_item_master' and column_name = 'item_type_id')
    or (table_name = 'sku_master'      and column_name = 'material_type_id'));
```

Then, with those names:

```sql
alter table sub_item_master drop foreign key <its name>;
alter table sub_item_master drop column item_type_id;

-- only where the first version of this change had been applied
alter table sku_master drop foreign key <its name>;
alter table sku_master drop column material_type_id;
```

The new column on the sub item is `not null`, so `ddl-auto` can only add it to an **empty**
`sub_item_master`. On a table with rows the alter fails, and rightly: nothing can say which
material type those sub items were meant to be.

A database emptied and rebuilt **in one go** needs none of this. One that was emptied and then
deployed to more than once does, because each deploy builds from whatever code it is running and
the next can only add. That is what happened to production; these were run there on 12 November.

### Checking it worked

```sql
select table_name, column_name from information_schema.columns
where table_schema = database() and column_name like '%type_id'
  and table_name in ('sku_master', 'sub_item_master');
```

`sku_master` should have `item_type_id` and `loom_type_id`; `sub_item_master` should have
`material_type_id`. Neither should have the other's.

## 2026-11-12 (one save, one order per supplier) - nothing new to run

A save already covered several SR orders. It can now also cover several suppliers, and writes
**one purchase order per supplier** - as many numbers as there are different suppliers in it.

Nothing moved in the database for this. The supplier and the delivery window moved from the
request's header onto its lines, which is an API change, not a schema one: the order still
carries one supplier and one window, exactly as the columns always said.

A database that has not yet had the previous entries applied still needs them. Production had
not, and the purchase order screen was down with a `409 Request conflicts with existing data`
until `purchase_order.sr_order_id` was dropped on 12 November - see the warning below.

## 2026-11-13 (orders that arrive by mail) - nothing to run, but four settings to add

Four new tables - `mail_order`, `mail_order_item`, `mail_order_attachment` and
`gmail_watch_state` - and not one new column on a table that already exists. `ddl-auto=update`
creates new tables by itself and only ever refuses to **change** a column that is already there,
so there is no SQL to run here.

(`gmail_watch_state.last_watch_error` was added a few hours after the rest. It is a new, nullable
column, which `ddl-auto=update` also adds by itself - the rule it will not break is changing a
column that already exists, not adding one. A database that got the table before that column
simply gains it on the next start-up.)

Listed all the same, because "nothing to run" is a thing worth being able to look up. Check it
rather than take it on trust:

```sql
select table_name from information_schema.tables
where table_schema = 'erp'
  and table_name in ('mail_order', 'mail_order_item', 'mail_order_attachment', 'gmail_watch_state');
```

Four rows after the first start-up. None before it, and none if `erp.mail-order.enabled` is left
false - the tables are made by Hibernate from the entities, which exist either way, so they
appear regardless.

### What does have to be done

The pipeline stays switched off until a server says otherwise, and it refuses to start if it is
switched on with anything missing - naming the setting, at start-up, rather than failing on the
first mail. Set these on the server:

| Variable | What it is |
|---|---|
| `ERP_MAIL_ORDER_ENABLED` | `true` to read the mailbox at all |
| `GMAIL_CLIENT_ID`, `GMAIL_CLIENT_SECRET` | an OAuth client in the Google Cloud project |
| `GMAIL_REFRESH_TOKEN` | obtained once by consenting as the mailbox owner, scope `gmail.readonly` |
| `GMAIL_PUBSUB_TOPIC` | `projects/<project>/topics/<topic>` |
| `GMAIL_PUSH_TOKEN` | a secret of our own; the push subscription sends it back in the query string |
| `OPENAI_API_KEY` | the key that reads the orders |

And in Google Cloud, once:

1. Enable the **Gmail API** and the **Pub/Sub API**.
2. Create the topic.
3. Give `gmail-api-push@system.gserviceaccount.com` the **Pub/Sub Publisher** role **on that
   topic**. This is the step everyone misses, and without it the watch call fails with a
   permission error that does not say which permission.
4. Create a **push** subscription to
   `https://<app>/public/gmail/push?token=<GMAIL_PUSH_TOKEN>`.

The app starts the watch itself when it comes up and keeps it alive on its own, so there is
nothing to call by hand.

### The seven-day expiry, and why it will not bite

Gmail only promises to notify us for seven days at a time. That is Google's rule and there is no
setting for it, so the watch has to be renewed on a timer. What matters is the margin:

| | |
|---|---|
| Checked | every hour |
| Renewed | once fewer than three days of the seven are left |
| On failure | tried again the next hour, not the next day |
| Attempts before mail would stop | roughly seventy |

Renewing early costs one API call and resets the seven days, so the margin is free.

**An expired watch does not lose mail.** When it is renewed the app catches up from the history
id it last dealt with, so anything that arrived in the gap is read then. The expiry delays
orders; it does not drop them. If the app was down longer than the week or so of history Gmail
keeps, it falls back to reading the most recent few hundred messages instead - reading one twice
costs nothing, because the Gmail id is unique and the second insert is refused.

So the failure actually worth worrying about is not the expiry. It is **renewal failing over and
over without anyone noticing** - a withdrawn consent, or someone removing Gmail's Publisher role
from the topic. For that, the reason is written onto `gmail_watch_state.last_watch_error` and
reported by:

```
GET /api/v1/mail-orders/mailbox
```

which answers without calling Google, and carries a `summary` meant to be shown on a screen as it
stands. Put it somewhere a person sees. A log nobody reads is not a warning.

### Getting the refresh token, once

The one step with no button for it. Do it on a laptop, as the account that owns the order
mailbox.

1. In the Google Cloud project, create an **OAuth client ID** of type **Desktop app**. Note the
   client id and secret.
2. Open this in a browser, with your client id in it, and consent as the mailbox owner:

   ```
   https://accounts.google.com/o/oauth2/v2/auth
     ?client_id=<CLIENT_ID>
     &redirect_uri=http://localhost
     &response_type=code
     &scope=https://www.googleapis.com/auth/gmail.readonly
     &access_type=offline
     &prompt=consent
   ```

   `access_type=offline` is what makes Google hand back a refresh token at all, and
   `prompt=consent` is what makes it do so again for an account that has consented before -
   without it you get an access token that dies in an hour and no refresh token, which is the
   usual reason this goes wrong.

3. The browser lands on a `http://localhost/?code=...` page that will not load. That does not
   matter: copy the `code` out of the address bar. It is good for one use and a few minutes.
4. Swap it for the refresh token:

   ```bash
   curl -s https://oauth2.googleapis.com/token      -d client_id=<CLIENT_ID>      -d client_secret=<CLIENT_SECRET>      -d code=<CODE>      -d grant_type=authorization_code      -d redirect_uri=http://localhost
   ```

   The reply carries `refresh_token`. That is `GMAIL_REFRESH_TOKEN`, and it does not expire -
   unless the password changes, the consent is withdrawn, or it goes unused for six months.

#### The seven-day trap, before you do any of this

There are **two** seven-day limits in this integration and they are completely unrelated. The
watch expiring after seven days is handled by the app. This one is not, and nothing in the code
can handle it.

On the OAuth consent screen, **User type** and **Publishing status** decide whether the refresh
token above lives forever or dies in a week:

| Consent screen | Refresh token |
|---|---|
| User type **Internal** (a Google Workspace account on your own domain) | does not expire |
| User type **External**, publishing status **In production** | does not expire |
| User type **External**, publishing status **Testing** | **expires after 7 days** |

"Testing" is the default. An integration set up this way works beautifully for a week and then
stops, with `invalid_grant: Token has been expired or revoked` in the log and a mailbox that has
gone quiet - which, as section above says, looks exactly like a mailbox with no new orders in it.

**Use a Workspace account on the company domain and set User type to Internal.** It is the only
option with nothing to remember: no test-user list, no verification, no expiry, no warning screen.

If the mailbox has to be an ordinary `@gmail.com`, then after creating the OAuth client go back
to the consent screen and press **Publish app**, moving it from Testing to In production, and
only then get the refresh token. Publishing needs a homepage URL, a privacy policy URL and an
authorised domain filled in. The app stays unverified, so consenting shows a
"Google hasn't verified this app" screen - click **Advanced → Go to (unsafe)**. Unverified is
fine here: it caps the app at 100 users, and this app has one.

A token obtained *before* publishing stays on the seven-day clock. Publish first, then get the
token.

Ask for `gmail.readonly` and nothing wider. A token's scopes are fixed when it is granted, not
when it is used, so this is the moment that decides whether a bug in this app could ever delete
somebody's mail. Nothing in the pipeline sends, deletes or labels anything.

### Nothing polls

Worth saying plainly, because it is the question everyone asks of a mail integration. Gmail
publishes to the topic the moment a mail arrives and Pub/Sub pushes that to the webhook. The only
job on a timer looks at the watch, not at the mailbox: it renews the subscription and reads no
mail.

### Order documents go in the SKU image bucket

Under their own prefix, `erp.mail-order.attachment-dir`, which defaults to `Mail Order`. The
store underneath never cared what it was holding, so this needs no new bucket, no second set of
credentials and no change to `ERP_STORAGE_TYPE` - but it does mean the warning about `local`
storage applies to order documents too: on Railway with `ERP_STORAGE_TYPE=local`, every deploy
wipes them.

## 2026-11-17 (production orders) - nothing to run

Three new tables - `production_order`, `production_order_item` and
`production_order_item_material` - which `ddl-auto=update` creates by itself. Nothing existing
changes shape, so there is no statement to run.

Listed here so nobody goes looking for a migration that does not exist, and because two things
about the release are worth knowing before the first order is cut.

### The order numbers are their own series

A production order is numbered `PPO/2627/000001`, a purchase order `PO/2627/000001`. The counts
are separate and neither ever reads a number belonging to the other - the query behind each one
filters on its own prefix. So the first production order is `000001` however many purchase
orders already exist, and that is correct rather than a collision.

### What is stored, and what is not

The same split the purchase side uses, and for the same reason:

| | Stored? | Why |
|---|---|---|
| order qty, given, balance | **no** | worked out each time, from the approved SR order and the production orders already cut. A column would be a second answer to a question that already has one |
| the raw material that went out | **yes**, on `production_order_item_material` | a promise made to a vendor on a day. Revising the BOM afterwards must not change what was handed over |

So `production_order_item_material` fills up as orders are cut and is never recalculated. It
carries the material's name, colour, size, unit and stage as **text**, copied at the time,
alongside the link to the master - the row stays readable even if the material is later renamed
or deleted.

### Stages have to be on the SKU and on the BOM lines

Two things the data has to carry before this screen gives anything useful back, both of which
already exist and may simply be empty:

1. **`sku_pstage`** - which stages a SKU runs through, and in what order. A SKU with none comes
   back with an empty `pstages` list and no work can be given out for it. They are set through
   the SKU Master APIs.
2. **`bom_yarn.pstage_id`, `bom_sub_item.pstage_id`, `bom_accessory.pstage_id`** - which stage
   each BOM line is consumed at. A line with no stage belongs to no stage and appears under
   none, so the "Raw material required" panel comes back empty.

Neither is new and neither is required by the database. If the panel is empty when it should not
be, the BOM lines having no stage set is the thing to check first.

## 2026-11-17 (how sure the reading was) - nothing to run, one setting worth knowing

One new table, `mail_order_low_confidence`, which `ddl-auto=update` creates by itself. Nothing
existing changes shape.

The reading now scores itself on every field that becomes part of the SR order, 0 to 100, and the
ones under the threshold are written here for the approval screen to highlight. The threshold is
`erp.mail-order.ai.confidence-threshold`, 95 by default, settable through
`OPENAI_CONFIDENCE_THRESHOLD`.

### Only the doubtful ones are rows, and that is on purpose

A row per score would be six for the order plus seven per line - three hundred and fifty rows for
a fifty-line order, almost all of them saying "this was fine". These rows answer one question,
the one the screen asks constantly: what should a person look at.

Nothing is lost by it. The model's whole reply, every score included, is already kept on
`mail_order.extracted_json`. So a threshold changed later can still be answered for a mail read
under the old one - by reading that JSON, not by re-reading the mail.

### Mails read before this release have no scores

They come back with an empty `lowConfidenceFields`, which reads as "nothing to check" rather
than "not scored". That is worth knowing for about a week and then stops mattering, because the
queue turns over. Nothing has to be backfilled; re-reading an old mail through
`POST /api/v1/mail-orders/sync` would score it, but there is no reason to.

### If every field comes back 100

The model has been told not to do that, in so many words, because a score that is always 100
tells a person nothing and they stop looking at it. If it happens anyway, that is a prompt
problem rather than a data one - the scale lives in `OrderExtractionPrompt.SYSTEM`, rule 10.

## 2026-11-18 (a product head per mail line) - nothing to run

One new nullable column, `mail_order_item.prod_head_id`, which `ddl-auto=update` adds by itself.

An SR order's lines have carried a product head of their own since they were built -
`ordered_item.prod_head_id` - because an order of four SKUs can have four different people behind
it. The mail flow could set the order's one but not the lines', so a mail approved into an SR
order always produced lines with nobody on them, and somebody had to go back into the SR order
afterwards and fill them in one by one.

Now the mail's lines carry it too and it is passed straight through on approval.

### Mails already in the queue

They have the column and it is null, which is what a line with nobody assigned has always meant.
Nothing to backfill. Mails already **approved** are untouched: their SR order exists and its
lines are edited through the SR order APIs, not through this one.

### It is not defaulted from the order's product head

Setting the order's `productHeadUid` does not fill the lines in, and that is on purpose rather
than an omission. It is how the SR order create API already behaves, so the same payload means
the same thing whichever door it comes through, and a screen that wants them all the same can
send the value on each line. Defaulting it would also take away the ability to leave one line
deliberately unassigned, which is a real thing people do while they are still deciding.

## 2026-11-18 (the order no longer carries a currency) - THREE STATEMENTS TO RUN

An SR order no longer has a currency of its own, and nor does the mail an order is read from.
`CurrencyMaster` itself stays exactly as it is, and so does the buyer's currency - which is where
the answer now comes from, because a buyer is paid in one currency and an order is for one buyer.

`ddl-auto=update` **will not drop these columns**. It only ever adds. They would stay in the
database for ever, holding stale values, and `sr_order.currency_id` would keep a foreign key that
stops a currency being deleted for a reason that no longer exists.

```sql
alter table sr_order    drop foreign key fk_sr_order_currency;
alter table sr_order    drop column currency_id;

alter table mail_order  drop foreign key fk_mail_order_currency;
alter table mail_order  drop column currency_id;
alter table mail_order  drop column currency_text;
```

### Find the real constraint names first

Hibernate generates them, so they are **not** called `fk_sr_order_currency` on your database -
they look like `FKq1w2e3r4t5y6`. Ask for the real ones and use what comes back:

```sql
select table_name, constraint_name, referenced_table_name
from information_schema.key_column_usage
where table_schema = database()
  and table_name in ('sr_order', 'mail_order')
  and column_name = 'currency_id';
```

Drop the foreign key **before** the column. MySQL refuses to drop a column an index still points
at, and the error it gives names the constraint rather than the column, which reads like an
unrelated problem.

### What is lost

The currency recorded against every existing SR order, and the currency read off every mail.
Both are **gone for good** once this runs - there is no second copy. That is the right answer
only if the currency genuinely follows the buyer, which is the premise of the change. Take a dump
of the two columns first if there is any doubt:

```sql
create table sr_order_currency_backup as
  select id, uid, currency_id from sr_order where currency_id is not null;
```

It costs nothing to keep and can be dropped in a month.

### Run the code first, the SQL second

The application no longer reads or writes these columns, so it runs perfectly well while they are
still there. Deploy, check that orders load, then drop. The other way round - dropping while the
old code is still live - takes every SR order screen down with a missing-column error.

### What else changed, in case a screen breaks

| | |
|---|---|
| `POST /api/v1/sr-orders` | `currencyUid` is gone from the request. Sending it is ignored |
| `PATCH /api/v1/sr-orders/{uid}` | same |
| `GET /api/v1/sr-orders/...` | `currency` and `currencyUid` are gone from the response |
| `PATCH /api/v1/mail-orders/{uid}` | `currencyUid` is gone |
| mail order responses | `currencyText`, `currency` and `currencyUid` are gone |
| the reading | no longer extracts a currency at all, and no longer scores one |
| deleting a currency | now refused only when a **buyer** uses it, not when an order does |

A frontend still sending `currencyUid` is not an error - unknown fields are ignored - so the two
can be deployed in either order.

## Dropping a column is not optional, and "it was wiped" is not an answer

Twice a change here has been written up as "production needs nothing, its tables were dropped and
come back in the new shape". Twice that was wrong, and the second time it took the purchase order
screen down with a `409 Request conflicts with existing data` - which is what a `not null` column
nothing sets any more looks like once the error handler has been through it. Nothing was
duplicated; the message simply says that for every integrity violation.

Emptying a database only helps if **nothing is deployed to it in between**. A deploy builds the
tables from whatever code that deploy is running, and the next deploy can only add columns, never
drop them. A database emptied on Monday and deployed to on Tuesday and again on Thursday ends up
holding Tuesday's columns beside Thursday's.

So do not reason about whether a database needs the statements. Compare it with one that is known
good - every column, both ways:

```sql
select concat(table_name, '.', column_name, ' ', is_nullable)
from information_schema.columns where table_schema = database()
order by table_name, column_name;
```

Run it on both, diff the two lists, and drop whatever the stale one has that the clean one does
not. Production was brought back into line this way on 12 November, and now matches the
development database column for column.

## Checking it worked
## `sr_order.is_by_mail` - says which orders came from a mail

`ddl-auto=update` **adds** this column by itself, so nothing has to be run for the column to
exist. The note is here for what it contains afterwards.

Every row that already existed becomes `false`, because MySQL fills a new `NOT NULL` column with
zero. For an order somebody typed in that is correct and nothing needs doing. For an order that
really did come from a mail before this release, it is wrong - the flag says hand-typed when it
was not.

The mails themselves still know, so the rows can be put right:

```sql
update sr_order o
   set o.is_by_mail = true
 where exists (select 1 from mail_order m where m.sr_order_id = o.id);
```

Safe to run more than once, and safe to skip entirely on a database with no mail-made orders in
it yet.
