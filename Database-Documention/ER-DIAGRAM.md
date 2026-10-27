# Database ER Diagram

Generated from the live schema, not from the entity classes, so this is what MySQL actually holds.

- **19 tables**, 208 columns
- Diagrams are [Mermaid](https://mermaid.js.org/syntax/entityRelationshipDiagram.html) and render on GitHub, in VS Code with a Mermaid extension, and at [mermaid.live](https://mermaid.live)

## Legend

| Marker | Meaning |
|---|---|
| `PK` | Primary key - the `id` column on every table, auto increment |
| `FK` | Foreign key - points at another table's `id` |
| `UK` | Unique - no two rows may share this value |

**Every table carries the same five housekeeping columns**, so they are not drawn as lines anywhere:

| Column | What it is |
|---|---|
| `id` | Primary key |
| `uid` | 26 character ULID, the id the APIs use in URLs |
| `created_date` / `last_modified_date` | When the row was made and last changed |
| `created_by_id` / `last_modified_by_id` | FK to `user_master` - who made and last changed it |

Drawing those last two would add 34 lines all pointing at `user_master` and make every diagram
unreadable. They are listed as `FK` inside each table, just not joined up.

`audit_log` and `audit_log_change` are the exception: they have no `created_by_id` at all.

---

## Everything at once

Table names and how they join, without the fields.

```mermaid
erDiagram
    AUDIT_LOG ||--o{ AUDIT_LOG_CHANGE : "audit_log_id"
    CURRENCY_MASTER ||--o{ BUYER_MASTER : "currency_id"
    USER_MASTER ||--o{ DEPARTMENT_MASTER : "head_id"
    PLANT_UNIT_MASTER ||--o{ DEPARTMENT_MASTER : "plant_unit_id"
    USER_MASTER ||--o{ ORDERED_ITEM : "prod_head_id"
    SKU_MASTER ||--o{ ORDERED_ITEM : "sku_id"
    SR_ORDER ||--o{ ORDERED_ITEM : "sr_order_id"
    UNIT_MASTER ||--o{ SIZE_MASTER : "unit_id"
    BUYER_MASTER ||--o{ SKU_MASTER : "buyer_id"
    COLOUR_MASTER ||--o{ SKU_MASTER : "colour_id"
    ITEM_TYPE_MASTER ||--o{ SKU_MASTER : "item_type_id"
    LOOM_TYPE_MASTER ||--o{ SKU_MASTER : "loom_type_id"
    SHAPE_MASTER ||--o{ SKU_MASTER : "shape_id"
    SIZE_MASTER ||--o{ SKU_MASTER : "size_id"
    UNIT_MASTER ||--o{ SKU_MASTER : "unit_id"
    PSTAGE_MASTER ||--o{ SKU_PSTAGE : "pstage_id"
    SKU_MASTER ||--o{ SKU_PSTAGE : "sku_id"
    BUYER_MASTER ||--o{ SR_ORDER : "buyer_id"
    CURRENCY_MASTER ||--o{ SR_ORDER : "currency_id"
    USER_MASTER ||--o{ SR_ORDER : "marketing_head_id"
    USER_MASTER ||--o{ SR_ORDER : "merchandiser_id"
    USER_MASTER ||--o{ SR_ORDER : "product_head_id"
    DEPARTMENT_MASTER ||--o{ USER_MASTER : "department_id"
    ROLE_MASTER ||--o{ USER_MASTER : "role_id"

    AUDIT_LOG {
    }
    AUDIT_LOG_CHANGE {
    }
    BUYER_MASTER {
    }
    COLOUR_MASTER {
    }
    CURRENCY_MASTER {
    }
    DEPARTMENT_MASTER {
    }
    ITEM_TYPE_MASTER {
    }
    LOOM_TYPE_MASTER {
    }
    ORDERED_ITEM {
    }
    PLANT_UNIT_MASTER {
    }
    PSTAGE_MASTER {
    }
    ROLE_MASTER {
    }
    SHAPE_MASTER {
    }
    SIZE_MASTER {
    }
    SKU_MASTER {
    }
    SKU_PSTAGE {
    }
    SR_ORDER {
    }
    UNIT_MASTER {
    }
    USER_MASTER {
    }
```

---

## People and access

Who uses the system. A user has one role, and may sit in a department; a department sits in a plant unit and may be headed by a user.

```mermaid
erDiagram
    USER_MASTER ||--o{ DEPARTMENT_MASTER : "head_id"
    PLANT_UNIT_MASTER ||--o{ DEPARTMENT_MASTER : "plant_unit_id"
    DEPARTMENT_MASTER ||--o{ USER_MASTER : "department_id"
    ROLE_MASTER ||--o{ USER_MASTER : "role_id"

    USER_MASTER {
        bigint created_by_id FK
        datetime(6) created_date
        bigint id PK
        bigint last_modified_by_id FK
        datetime(6) last_modified_date
        datetime(6) password_changed_at
        bigint role_id FK
        varchar(15) phone_no UK
        varchar(64) login_id UK
        varchar(64) uid UK
        varchar(100) password_hash
        varchar(100) unit
        varchar(100) username
        varchar(128) email UK
        bigint department_id FK
    }
    ROLE_MASTER {
        bigint created_by_id FK
        datetime(6) created_date
        bigint id PK
        bigint last_modified_by_id FK
        datetime(6) last_modified_date
        varchar(50) role_name UK
        varchar(64) uid UK
    }
    DEPARTMENT_MASTER {
        bigint id PK
        datetime(6) created_date
        datetime(6) last_modified_date
        varchar(64) uid UK
        varchar(100) department_name UK
        bigint created_by_id FK
        bigint last_modified_by_id FK
        bigint head_id FK
        bigint plant_unit_id FK
    }
    PLANT_UNIT_MASTER {
        bigint id PK
        datetime(6) created_date
        datetime(6) last_modified_date
        varchar(64) uid UK
        varchar(100) plant_unit_name UK
        bigint created_by_id FK
        bigint last_modified_by_id FK
    }
```

---

## SKU and the masters it draws on

A SKU is the thing being made. Every master it points at is optional, so a SKU can be created with only a style name and an item code and filled in later.

```mermaid
erDiagram
    CURRENCY_MASTER ||--o{ BUYER_MASTER : "currency_id"
    UNIT_MASTER ||--o{ SIZE_MASTER : "unit_id"
    BUYER_MASTER ||--o{ SKU_MASTER : "buyer_id"
    COLOUR_MASTER ||--o{ SKU_MASTER : "colour_id"
    ITEM_TYPE_MASTER ||--o{ SKU_MASTER : "item_type_id"
    LOOM_TYPE_MASTER ||--o{ SKU_MASTER : "loom_type_id"
    SHAPE_MASTER ||--o{ SKU_MASTER : "shape_id"
    SIZE_MASTER ||--o{ SKU_MASTER : "size_id"
    UNIT_MASTER ||--o{ SKU_MASTER : "unit_id"

    SKU_MASTER {
        bigint id PK
        datetime(6) created_date
        datetime(6) last_modified_date
        varchar(64) uid UK
        varchar(100) barcode_no
        decimal blank_area_sq_ft
        varchar(150) buyer_sku_name
        varchar(500) composition
        varchar(1000) description
        decimal fg_gsm
        decimal gsm
        varchar(20) hsn_code
        varchar(100) item_code UK
        bit(1) status
        varchar(150) style_name
        decimal weight
        bigint created_by_id FK
        bigint last_modified_by_id FK
        bigint buyer_id FK
        bigint colour_id FK
        bigint item_type_id FK
        bigint loom_type_id FK
        bigint shape_id FK
        bigint size_id FK
        bigint unit_id FK
    }
    ITEM_TYPE_MASTER {
        bigint id PK
        datetime(6) created_date
        datetime(6) last_modified_date
        varchar(64) uid UK
        varchar(100) item_type_name UK
        bigint created_by_id FK
        bigint last_modified_by_id FK
    }
    COLOUR_MASTER {
        bigint id PK
        datetime(6) created_date
        datetime(6) last_modified_date
        varchar(64) uid UK
        varchar(100) colour_name UK
        bigint created_by_id FK
        bigint last_modified_by_id FK
    }
    LOOM_TYPE_MASTER {
        bigint id PK
        datetime(6) created_date
        datetime(6) last_modified_date
        varchar(64) uid UK
        varchar(100) loom_type_name UK
        bigint created_by_id FK
        bigint last_modified_by_id FK
    }
    SHAPE_MASTER {
        bigint id PK
        datetime(6) created_date
        datetime(6) last_modified_date
        varchar(64) uid UK
        varchar(100) shape_name UK
        bigint created_by_id FK
        bigint last_modified_by_id FK
    }
    SIZE_MASTER {
        bigint id PK
        datetime(6) created_date
        datetime(6) last_modified_date
        varchar(64) uid UK
        decimal height
        decimal length
        bit(1) round_shape
        decimal shrink_percent
        varchar(150) size_name
        decimal sq_ft
        decimal sq_meter
        decimal width
        bigint created_by_id FK
        bigint last_modified_by_id FK
        bigint unit_id FK
    }
    UNIT_MASTER {
        bigint id PK
        datetime(6) created_date
        datetime(6) last_modified_date
        varchar(64) uid UK
        decimal meters_per_unit
        varchar(50) unit_name UK
        bigint created_by_id FK
        bigint last_modified_by_id FK
    }
    BUYER_MASTER {
        bigint created_by_id FK
        datetime(6) created_date
        bigint id PK
        bigint last_modified_by_id FK
        datetime(6) last_modified_date
        varchar(50) buyer_code UK
        varchar(64) uid UK
        varchar(100) city
        varchar(100) contact_person
        varchar(100) country
        varchar(100) ecgc
        varchar(100) payment_term
        varchar(128) email
        varchar(150) bank_name
        varchar(150) buyer_name
        varchar(150) buying_house
        varchar(500) address
        varchar(500) bank_address
        bigint currency_id FK
        decimal credit_limit
        varchar(500) delivery_address
        varchar(50) gst_vat_no
        varchar(20) postal_code
        varchar(100) state
    }
    CURRENCY_MASTER {
        bigint id PK
        datetime(6) created_date
        datetime(6) last_modified_date
        varchar(64) uid UK
        varchar(3) currency_code UK
        varchar(50) currency_name
        bigint created_by_id FK
        bigint last_modified_by_id FK
    }
```

---

## Production stages

Which stages a SKU runs through, and in what order. `sku_pstage` is the join between the two, with a unique index on (sku_id, pstage_id) so one stage cannot land on a SKU twice.

```mermaid
erDiagram
    PSTAGE_MASTER ||--o{ SKU_PSTAGE : "pstage_id"
    SKU_MASTER ||--o{ SKU_PSTAGE : "sku_id"

    SKU_MASTER {
        bigint id PK
        datetime(6) created_date
        datetime(6) last_modified_date
        varchar(64) uid UK
        varchar(100) barcode_no
        decimal blank_area_sq_ft
        varchar(150) buyer_sku_name
        varchar(500) composition
        varchar(1000) description
        decimal fg_gsm
        decimal gsm
        varchar(20) hsn_code
        varchar(100) item_code UK
        bit(1) status
        varchar(150) style_name
        decimal weight
        bigint created_by_id FK
        bigint last_modified_by_id FK
        bigint buyer_id FK
        bigint colour_id FK
        bigint item_type_id FK
        bigint loom_type_id FK
        bigint shape_id FK
        bigint size_id FK
        bigint unit_id FK
    }
    PSTAGE_MASTER {
        bigint id PK
        datetime(6) created_date
        datetime(6) last_modified_date
        varchar(64) uid UK
        varchar(100) pstage_name UK
        bigint created_by_id FK
        bigint last_modified_by_id FK
    }
    SKU_PSTAGE {
        bigint id PK
        datetime(6) created_date
        datetime(6) last_modified_date
        varchar(64) uid UK
        int sequence
        bigint created_by_id FK
        bigint last_modified_by_id FK
        bigint pstage_id FK
        bigint sku_id FK
    }
```

---

## Orders

An SR order belongs to a buyer and holds one line per SKU being ordered. Deleting the order deletes its lines.

```mermaid
erDiagram
    CURRENCY_MASTER ||--o{ BUYER_MASTER : "currency_id"
    USER_MASTER ||--o{ ORDERED_ITEM : "prod_head_id"
    SKU_MASTER ||--o{ ORDERED_ITEM : "sku_id"
    SR_ORDER ||--o{ ORDERED_ITEM : "sr_order_id"
    BUYER_MASTER ||--o{ SKU_MASTER : "buyer_id"
    BUYER_MASTER ||--o{ SR_ORDER : "buyer_id"
    CURRENCY_MASTER ||--o{ SR_ORDER : "currency_id"
    USER_MASTER ||--o{ SR_ORDER : "marketing_head_id"
    USER_MASTER ||--o{ SR_ORDER : "merchandiser_id"
    USER_MASTER ||--o{ SR_ORDER : "product_head_id"

    SR_ORDER {
        bigint id PK
        datetime(6) created_date
        datetime(6) last_modified_date
        varchar(64) uid UK
        varchar(100) buyer_order_no
        date delivery_by
        date ex_factory
        date order_date
        bigint created_by_id FK
        bigint last_modified_by_id FK
        bigint buyer_id FK
        bigint marketing_head_id FK
        bigint merchandiser_id FK
        bigint product_head_id FK
        bigint currency_id FK
        bigint ion UK
        bit(1) is_approve
    }
    ORDERED_ITEM {
        bigint id PK
        datetime(6) created_date
        datetime(6) last_modified_date
        varchar(64) uid UK
        decimal order_percent
        decimal prod_percent
        decimal qty
        decimal rate
        varchar(500) remarks
        bigint created_by_id FK
        bigint last_modified_by_id FK
        bigint prod_head_id FK
        bigint sku_id FK
        bigint sr_order_id FK
    }
    SKU_MASTER {
        bigint id PK
        datetime(6) created_date
        datetime(6) last_modified_date
        varchar(64) uid UK
        varchar(100) barcode_no
        decimal blank_area_sq_ft
        varchar(150) buyer_sku_name
        varchar(500) composition
        varchar(1000) description
        decimal fg_gsm
        decimal gsm
        varchar(20) hsn_code
        varchar(100) item_code UK
        bit(1) status
        varchar(150) style_name
        decimal weight
        bigint created_by_id FK
        bigint last_modified_by_id FK
        bigint buyer_id FK
        bigint colour_id FK
        bigint item_type_id FK
        bigint loom_type_id FK
        bigint shape_id FK
        bigint size_id FK
        bigint unit_id FK
    }
    BUYER_MASTER {
        bigint created_by_id FK
        datetime(6) created_date
        bigint id PK
        bigint last_modified_by_id FK
        datetime(6) last_modified_date
        varchar(50) buyer_code UK
        varchar(64) uid UK
        varchar(100) city
        varchar(100) contact_person
        varchar(100) country
        varchar(100) ecgc
        varchar(100) payment_term
        varchar(128) email
        varchar(150) bank_name
        varchar(150) buyer_name
        varchar(150) buying_house
        varchar(500) address
        varchar(500) bank_address
        bigint currency_id FK
        decimal credit_limit
        varchar(500) delivery_address
        varchar(50) gst_vat_no
        varchar(20) postal_code
        varchar(100) state
    }
    CURRENCY_MASTER {
        bigint id PK
        datetime(6) created_date
        datetime(6) last_modified_date
        varchar(64) uid UK
        varchar(3) currency_code UK
        varchar(50) currency_name
        bigint created_by_id FK
        bigint last_modified_by_id FK
    }
    USER_MASTER {
        bigint created_by_id FK
        datetime(6) created_date
        bigint id PK
        bigint last_modified_by_id FK
        datetime(6) last_modified_date
        datetime(6) password_changed_at
        bigint role_id FK
        varchar(15) phone_no UK
        varchar(64) login_id UK
        varchar(64) uid UK
        varchar(100) password_hash
        varchar(100) unit
        varchar(100) username
        varchar(128) email UK
        bigint department_id FK
    }
```

---

## Audit trail

Every create, update and delete on the masters lands here. `audit_log` never points at `user_master`: who did it is kept as plain text, so the trail survives that user being renamed or deleted.

```mermaid
erDiagram
    AUDIT_LOG ||--o{ AUDIT_LOG_CHANGE : "audit_log_id"

    AUDIT_LOG {
        bigint id PK
        enum action
        varchar(200) entity_name
        varchar(50) entity_type
        varchar(64) entity_uid
        datetime(6) performed_at
        varchar(64) performed_by_login_id
        varchar(100) performed_by_name
        varchar(64) performed_by_uid
        enum status
        varchar(64) uid UK
    }
    AUDIT_LOG_CHANGE {
        bigint audit_log_id FK
        varchar(100) field_name
        varchar(500) new_value
        varchar(500) old_value
    }
```

---
