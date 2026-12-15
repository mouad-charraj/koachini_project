CREATE EXTENSION IF NOT EXISTS pg_trgm;

CREATE TABLE foods (
    id         uuid PRIMARY KEY,
    source     varchar(16)  NOT NULL CHECK (source IN ('GENERIC', 'OFF', 'CUSTOM')),
    barcode    varchar(14)  UNIQUE,
    name       varchar(120) NOT NULL,
    brand      varchar(80),
    per        double precision NOT NULL CHECK (per > 0),
    unit       varchar(4)   NOT NULL CHECK (unit IN ('g', 'ml')),
    kcal       double precision NOT NULL CHECK (kcal >= 0),
    protein    double precision NOT NULL CHECK (protein >= 0),
    carbs      double precision NOT NULL CHECK (carbs >= 0),
    fat        double precision NOT NULL CHECK (fat >= 0),
    fiber      double precision,
    sugars     double precision,
    salt       double precision,
    nutri_score varchar(1),
    image_url  varchar(512),
    thumb_url  varchar(512),
    owner_id   uuid,
    created_at timestamptz NOT NULL,
    CHECK ((source = 'CUSTOM') = (owner_id IS NOT NULL))
);
-- Substring search on name and brand (ILIKE '%term%')
CREATE INDEX foods_name_trgm_idx ON foods USING gin (lower(name) gin_trgm_ops);
CREATE INDEX foods_brand_trgm_idx ON foods USING gin (lower(coalesce(brand, '')) gin_trgm_ops);
CREATE INDEX foods_owner_idx ON foods (owner_id) WHERE owner_id IS NOT NULL;

CREATE TABLE meal_entries (
    id         uuid PRIMARY KEY,
    owner_id   uuid        NOT NULL,
    date       date        NOT NULL,
    slot       varchar(16) NOT NULL CHECK (slot IN ('Breakfast', 'Lunch', 'Dinner', 'Snacks')),
    food_id    uuid        NOT NULL REFERENCES foods (id),
    qty        double precision NOT NULL CHECK (qty > 0),
    created_at timestamptz NOT NULL
);
CREATE INDEX meal_entries_owner_date_idx ON meal_entries (owner_id, date);

CREATE TABLE nutrition_goals (
    owner_id uuid PRIMARY KEY,
    kcal     integer NOT NULL,
    protein  integer NOT NULL,
    carbs    integer NOT NULL,
    fat      integer NOT NULL
);

-- Basic foods, so the diary works before (or without) the Open Food Facts import
INSERT INTO foods (id, source, name, brand, per, unit, kcal, protein, carbs, fat, created_at) VALUES
('3e1017ae-9e9d-511b-aeb2-005eef32be94', 'GENERIC', 'Rolled oats', NULL, 100, 'g', 379, 13, 68, 6.5, now()),
('7cb25a09-e9e9-5652-8b85-e570b0ad4e35', 'GENERIC', 'Greek yogurt 2%', 'Jaouda', 100, 'g', 73, 10, 3.9, 2, now()),
('6b84d8cd-e15b-50e7-b2bf-0deddd85e86a', 'GENERIC', 'Banana', NULL, 100, 'g', 89, 1.1, 23, 0.3, now()),
('cbc5d159-8dc0-5526-b8e0-708a2a136c3b', 'GENERIC', 'Chicken breast, grilled', NULL, 100, 'g', 165, 31, 0, 3.6, now()),
('155949cb-8c8c-54f9-ad30-e03f60a8b1ca', 'GENERIC', 'White rice, cooked', NULL, 100, 'g', 130, 2.7, 28, 0.3, now()),
('389d3c26-f1df-5d94-8d8f-a2989bd2cea8', 'GENERIC', 'Olive oil', NULL, 10, 'ml', 88, 0, 0, 10, now()),
('4fdd138d-e9c3-5af7-9611-7f884afe12a3', 'GENERIC', 'Lentils, cooked', NULL, 100, 'g', 116, 9, 20, 0.4, now()),
('69aa11c5-da73-512d-8526-63298178dc07', 'GENERIC', 'Egg, whole', NULL, 50, 'g', 72, 6.3, 0.4, 4.8, now()),
('df448292-7597-5905-a5d8-0fb55dfa3dbe', 'GENERIC', 'Whole wheat bread', NULL, 100, 'g', 247, 13, 41, 3.4, now()),
('f49f503f-a90c-5f53-89b6-ffaa65cb2bb0', 'GENERIC', 'Almonds', NULL, 30, 'g', 173, 6.3, 6.5, 15, now()),
('91bba3ee-e692-5b23-be57-10737771f48d', 'GENERIC', 'Salmon fillet', NULL, 100, 'g', 208, 20, 0, 13, now()),
('2b3abaa6-8300-57a2-93a5-18c24517822b', 'GENERIC', 'Whey protein', NULL, 30, 'g', 120, 24, 3, 1.5, now());
