-- Run once per database (bones_wine, brg_wine, test_wine)

CREATE TABLE IF NOT EXISTS count_sessions (
    count_session_id    serial      PRIMARY KEY,
    inventory_id        integer     NOT NULL REFERENCES inventories(inventory_id),
    initiated_by        integer     NOT NULL REFERENCES users(id),
    major_category_id   integer     NOT NULL REFERENCES major_categories(major_category_id),
    started_at          timestamp   NOT NULL DEFAULT now(),
    status              varchar(20) NOT NULL DEFAULT 'active'
                            CHECK (status IN ('active', 'final')),
    finalized_at        timestamp,
    finalized_by        integer     REFERENCES users(id)
);

CREATE TABLE IF NOT EXISTS count_room_assignments (
    count_room_assignment_id    serial      PRIMARY KEY,
    count_session_id            integer     NOT NULL REFERENCES count_sessions(count_session_id),
    room_id                     integer     NOT NULL REFERENCES rooms(room_id),
    locked_by_user_id           integer     REFERENCES users(id),
    status                      varchar(20) NOT NULL DEFAULT 'available'
                                    CHECK (status IN ('available', 'locked', 'completed', 'admin_released')),
    locked_at                   timestamp,
    completed_at                timestamp,
    released_by_user_id         integer     REFERENCES users(id),
    released_at                 timestamp,
    release_reason              text
);

CREATE TABLE IF NOT EXISTS count_staging (
    count_staging_id                serial      PRIMARY KEY,
    count_room_assignment_id        integer     NOT NULL REFERENCES count_room_assignments(count_room_assignment_id),
    product_instance_location_id    integer     NOT NULL REFERENCES product_instance_location_associations(product_instance_location_id),
    quantity_counted                numeric     NOT NULL DEFAULT 0,
    updated_at                      timestamp   NOT NULL DEFAULT now(),
    UNIQUE (count_room_assignment_id, product_instance_location_id)
);

-- Unique constraint on inventory_details for upsert on room completion
ALTER TABLE inventory_details
    ADD CONSTRAINT IF NOT EXISTS uq_inventory_details_inv_loc
    UNIQUE (inventory_id, product_instance_location_id);
