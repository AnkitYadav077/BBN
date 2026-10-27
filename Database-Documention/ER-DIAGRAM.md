# Database ER Diagram

Drawn from the live MySQL schema, not from the entity classes, so this is what the database
actually holds: **19 tables, 208 columns**.

Every diagram is here twice - `.svg` (sharp at any zoom, opens in any browser) and `.png` (drop
straight into Word or PowerPoint). Both are in [diagrams/](diagrams/).

## Legend

| Marker | Meaning |
|---|---|
| `PK` | Primary key - the `id` column on every table, auto increment |
| `FK` | Foreign key - points at another table's `id` |
| `UK` | Unique - no two rows may share this value |

A line runs from the table that owns the key to the table that points at it, labelled with the
foreign key column. `||--o{` means one row on the left can have many rows on the right.

### The five columns every table has

| Column | What it is |
|---|---|
| `id` | Primary key |
| `uid` | 26 character ULID - the id the APIs use in URLs |
| `created_date` / `last_modified_date` | When the row was made and last changed |
| `created_by_id` / `last_modified_by_id` | FK to `user_master` - who made and last changed it |

Those last two are **listed inside each table but not drawn as lines**. Drawing them would add 34
arrows all landing on `user_master` and bury everything else. `audit_log` and `audit_log_change`
are the exception: they have no `created_by_id`, because who did it is kept as plain text there so
the trail survives that user being deleted.

---

## Everything at once

Table names and how they join. No fields, so the shape of the database is visible in one look.

![Overview](diagrams/00-overview.svg)

[Open the PNG](diagrams/00-overview.png)

---

## People and access

A user has one role and may sit in a department. A department sits in a plant unit and may be
headed by a user - which is why `user_master` and `department_master` point at each other.

![People and access](diagrams/01-people-and-access.svg)

[Open the PNG](diagrams/01-people-and-access.png)

---

## SKU and the masters it draws on

A SKU is the thing being made. Every master it points at is optional, so a SKU can be created with
nothing but a style name and an item code and filled in later. `size_master` is the only one that
points at another master itself: it needs a unit to work out its areas.

![SKU and masters](diagrams/02-sku-and-masters.svg)

[Open the PNG](diagrams/02-sku-and-masters.png)

---

## Production stages

Which stages a SKU runs through, and in what order. `sku_pstage` is the join between the two and
carries the `sequence`. It has a unique index on `(sku_id, pstage_id)`, so one stage cannot land on
the same SKU twice - that pair is unique together, which is why neither column alone is marked `UK`.

![Production stages](diagrams/03-production-stages.svg)

[Open the PNG](diagrams/03-production-stages.png)

---

## Orders

An SR order belongs to a buyer and holds one line per SKU being ordered. Deleting the order deletes
its lines. Three different people can be named on the order and a fourth on each line, which is why
four separate arrows run into `user_master`.

![Orders](diagrams/04-orders.svg)

[Open the PNG](diagrams/04-orders.png)

---

## Audit trail

Every create, update and delete on the masters lands in `audit_log`, with one `audit_log_change`
row per field that changed. Nothing here points at `user_master`.

![Audit trail](diagrams/05-audit-trail.svg)

[Open the PNG](diagrams/05-audit-trail.png)

---

## Redrawing these

The source of each diagram is the matching `.mmd` file in [diagrams/](diagrams/). After a schema
change, edit the `.mmd` and run:

```
npx -y @mermaid-js/mermaid-cli@11 -i diagrams/04-orders.mmd -o diagrams/04-orders.svg -b white -w 2400
npx -y @mermaid-js/mermaid-cli@11 -i diagrams/04-orders.mmd -o diagrams/04-orders.png -b white -s 2
```
