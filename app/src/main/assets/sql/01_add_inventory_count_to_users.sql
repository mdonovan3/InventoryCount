-- Run once per database (bones_wine, brg_wine, test_wine)
ALTER TABLE users
    ADD COLUMN IF NOT EXISTS inventory_count boolean NOT NULL DEFAULT false;
