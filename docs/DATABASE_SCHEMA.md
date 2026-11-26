# ROVELIA – Database Schema & Migration Design

## 1. Entities & Relationships

### `categories` (`CategoryEntity`)
- `id` (`INTEGER PRIMARY KEY AUTOINCREMENT`)
- `system_key` (`TEXT NOT NULL`, indexed) — Stable identifier (`PERSONAL`, `EDUCATION`, `WORK`, `HEALTH`, `SHOPPING`, `OTHER`, or `CUSTOM`) enabling dynamic English/Persian UI translation without mutating database identity.
- `name` (`TEXT NOT NULL`, unique index)
- `color` (`TEXT NOT NULL`)
- `icon` (`TEXT NOT NULL`)
- `is_default` (`INTEGER NOT NULL`)

### `tasks` (`TaskEntity`)
- `id` (`INTEGER PRIMARY KEY AUTOINCREMENT`)
- `title` (`TEXT NOT NULL`)
- `description` (`TEXT NOT NULL`)
- `category_id` (`INTEGER NULL`, FK -> `categories(id)` `ON DELETE SET NULL` `ON UPDATE CASCADE`, indexed)
- `priority` (`INTEGER NOT NULL`, indexed: `0=LOW`, `1=MEDIUM`, `2=HIGH`, `3=URGENT`)
- `status` (`INTEGER NOT NULL`, indexed: `0=PENDING`, `1=IN_PROGRESS`, `2=COMPLETED`, `3=OVERDUE`)
- `due_date_time` (`INTEGER NULL`, indexed, UTC epoch ms)
- `is_all_day` (`INTEGER NOT NULL`)
- `created_at` (`INTEGER NOT NULL`, indexed)
- `updated_at` (`INTEGER NOT NULL`)
- `completed_at` (`INTEGER NULL`)
- `reminder_enabled` (`INTEGER NOT NULL`)
- `reminder_offset_minutes` (`INTEGER NOT NULL`)

### `tags` (`TagEntity`) & `task_tag_cross_ref` (`TaskTagCrossRef`)
- `tags`: `id` (`PK`), `name` (`TEXT NOT NULL`, unique index).
- `task_tag_cross_ref`: Composite PK `(task_id, tag_id)`, cascading foreign keys to `tasks(id)` and `tags(id)`.

### `reminders` (`ReminderEntity`)
- `id` (`INTEGER PRIMARY KEY AUTOINCREMENT`)
- `task_id` (`INTEGER NOT NULL`, FK -> `tasks(id)` `ON DELETE CASCADE`, indexed)
- `trigger_at` (`INTEGER NOT NULL`, indexed)
- `offset_minutes` (`INTEGER NOT NULL`)
- `enabled` (`INTEGER NOT NULL`)
- `notification_id` (`INTEGER NOT NULL`, unique index)

## 2. Non-Destructive Migrations
- Room schema export is enabled (`app/schemas/com.smarttask.data.database.SmartTaskDatabase/1.json`).
- The schema remains at version 1. No migration is required for these fixes; existing version 1 databases reopen without destructive fallback. Future changes require a matching schema and tested non-destructive migration.
