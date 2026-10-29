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

## Checking it worked

```sql
select table_name, index_name, column_name
from information_schema.statistics
where table_schema = database() and non_unique = 0 and index_name <> 'PRIMARY'
  and table_name in ('size_master', 'buyer_master', 'sku_master', 'currency_master', 'user_master')
order by table_name, index_name, seq_in_index;
```

Every one of the five constraint names above should appear.
