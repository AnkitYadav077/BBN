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

## Checking it worked

```sql
select table_name, index_name, column_name
from information_schema.statistics
where table_schema = database() and non_unique = 0 and index_name <> 'PRIMARY'
  and table_name in ('size_master', 'buyer_master', 'sku_master', 'currency_master', 'user_master')
order by table_name, index_name, seq_in_index;
```

Every one of the five constraint names above should appear.
