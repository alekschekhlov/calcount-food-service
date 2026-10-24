-- Calorie Bot: database schema (becomes calcount-food-service V1__init.sql)
-- PostgreSQL 17+ (needs 15+ for NULLS NOT DISTINCT, 14+ for SQL-standard function bodies).
-- Owner: food-service. Other services reach this data only through its REST API.
--
-- Supersedes the first draft. Changes:
--   * nutrient_source enum type -> text + CHECK (JPA mapping; see note on enums below)
--   * foods.search_tsv removed; names live in food_names, one row per language
--   * norm_name() also strips accents (unaccent) so "platano" finds "plátano"
--   * users: internal id; client accounts (Telegram today) live in user_identities
--   * users: language, country, share_off
--   * foods: kind (product/recipe), cooked_weight_g, pieces, verification, off_checked_at, countries
--   * barcode uniqueness is per owner: one shared record + optional personal overrides
--   * new tables: food_names, recipe_ingredients, recipe_drafts, food_submissions,
--     llm_usage_daily, idempotency_keys, replies_sent
--   * llm_calls removed (replaced by llm_usage_daily + Micrometer metrics)
--
-- Enum-like text columns hold lowercase values ('reference', 'unverified', ...).
-- Map them in JPA with an AttributeConverter. Plain @Enumerated(EnumType.STRING) would write
-- the Java constant name ('REFERENCE') and violate the CHECK constraints.

CREATE EXTENSION IF NOT EXISTS pg_trgm;
CREATE EXTENSION IF NOT EXISTS unaccent;

-- unaccent() is only STABLE (it reads a dictionary), so indexes and generated columns cannot
-- use it directly. This wrapper pins the dictionary and is safe to declare IMMUTABLE.
CREATE FUNCTION f_unaccent(text) RETURNS text
    LANGUAGE sql IMMUTABLE PARALLEL SAFE STRICT
    RETURN public.unaccent('public.unaccent'::regdictionary, $1);

-- Search normalization: ё -> е, accents stripped ("plátano" -> "platano"), lower case,
-- single spaces. Used on both stored names and queries; display keeps the original name.
-- Checked on PostgreSQL 16: unaccent leaves й untouched and maps ё to е.
CREATE FUNCTION norm_name(t text) RETURNS text
    LANGUAGE sql IMMUTABLE PARALLEL SAFE STRICT
    RETURN regexp_replace(lower(trim(f_unaccent(replace(replace(t, 'ё', 'е'), 'Ё', 'Е')))), '\s+', ' ', 'g');

-- ---------------------------------------------------------------------------
-- Users
-- ---------------------------------------------------------------------------
CREATE TABLE users (
    id              bigint      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,   -- internal, never shown
    timezone        text,                                                -- IANA zone; null = UTC (applied in code)
    language        text        CHECK (language IN ('ru', 'es', 'en')),  -- null = en (applied in code)
    country         text        CHECK (country ~ '^[A-Z]{2}$'),          -- ISO 3166-1 alpha-2
    daily_goal_kcal integer     CHECK (daily_goal_kcal > 0),
    share_off       boolean     NOT NULL DEFAULT false,                  -- /share_off opt-in
    created_at      timestamptz NOT NULL DEFAULT now()
);

-- Client accounts linked to a user. Telegram today; a web or WhatsApp client adds a provider
-- value, not a column. Only the client gateways ever see external ids.
CREATE TABLE user_identities (
    provider     text        NOT NULL CHECK (provider IN ('telegram')),
    external_id  text        NOT NULL,              -- Telegram user id, as text
    user_id      bigint      NOT NULL REFERENCES users ON DELETE CASCADE,
    created_at   timestamptz NOT NULL DEFAULT now(),
    last_seen_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (provider, external_id),
    CONSTRAINT user_identities_one_per_provider UNIQUE (user_id, provider)
);

-- ---------------------------------------------------------------------------
-- Foods: products and personal recipes, nutrients per 100 g
-- ---------------------------------------------------------------------------
CREATE TABLE foods (
    id              bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    kind            text         NOT NULL DEFAULT 'product' CHECK (kind IN ('product', 'recipe')),
    canonical_name  text         NOT NULL,          -- internal name; display names are in food_names
    brand           text,
    barcode         text         CHECK (barcode ~ '^[0-9]{8,14}$'),
    kcal_100g       numeric(5,1) NOT NULL CHECK (kcal_100g    BETWEEN 0 AND 900),
    protein_100g    numeric(4,1) NOT NULL CHECK (protein_100g BETWEEN 0 AND 100),
    fat_100g        numeric(4,1) NOT NULL CHECK (fat_100g     BETWEEN 0 AND 100),
    carbs_100g      numeric(4,1) NOT NULL CHECK (carbs_100g   BETWEEN 0 AND 100),
    serving_g       numeric(6,1) CHECK (serving_g > 0),          -- typical portion / one piece
    source          text         NOT NULL CHECK (source IN
                        ('reference', 'off', 'usda_branded', 'manual', 'llm_estimate', 'label_photo')),
    source_ref      text,                                        -- OFF code / USDA fdcId
    verification    text         NOT NULL DEFAULT 'verified' CHECK (verification IN
                        ('verified', 'unverified', 'confirmed', 'disputed')),
    off_checked_at  timestamptz,                                 -- last upgrade-path check in OFF
    countries       text[]       NOT NULL DEFAULT '{}',          -- {ES, PT} from OFF countries_tags
    owner_user_id   bigint       REFERENCES users ON DELETE CASCADE,   -- NULL = shared
    cooked_weight_g numeric(7,1) CHECK (cooked_weight_g > 0),    -- recipes only
    pieces          integer      CHECK (pieces > 0),             -- recipes only
    created_at      timestamptz  NOT NULL DEFAULT now(),
    updated_at      timestamptz  NOT NULL DEFAULT now(),

    -- Sanity check that rejects crowdsourced garbage (values per serving instead of per 100 g).
    -- food-service validates before inserting and answers 422, so this is a last line of defence.
    CONSTRAINT foods_macros_sane    CHECK (protein_100g + fat_100g + carbs_100g <= 100.5),
    CONSTRAINT foods_recipe_owned   CHECK (kind = 'product' OR owner_user_id IS NOT NULL),
    CONSTRAINT foods_recipe_fields  CHECK (kind = 'recipe' OR (cooked_weight_g IS NULL AND pieces IS NULL)),
    CONSTRAINT foods_label_shared   CHECK (source <> 'label_photo' OR barcode IS NOT NULL)
);

-- One shared record per barcode, plus at most one personal override per user.
-- Partial index: rows without a barcode are not constrained here.
CREATE UNIQUE INDEX foods_barcode_owner_uq
    ON foods (barcode, owner_user_id) NULLS NOT DISTINCT
    WHERE barcode IS NOT NULL;

-- One generic food (no barcode) per name + brand per owner.
CREATE UNIQUE INDEX foods_generic_uq
    ON foods (kind, norm_name(canonical_name), norm_name(coalesce(brand, '')), owner_user_id) NULLS NOT DISTINCT
    WHERE barcode IS NULL;

-- Caching an external lookup is an upsert on this key (idempotent GETs).
CREATE UNIQUE INDEX foods_external_ref_uq
    ON foods (source, source_ref)
    WHERE owner_user_id IS NULL AND source_ref IS NOT NULL;

CREATE INDEX foods_countries_idx ON foods USING gin (countries);
CREATE INDEX foods_owner_idx     ON foods (owner_user_id) WHERE owner_user_id IS NOT NULL;
CREATE INDEX foods_recheck_idx   ON foods (off_checked_at) WHERE verification IN ('unverified', 'disputed');

-- ---------------------------------------------------------------------------
-- Localized names; each row is searched with its own language rules
-- ---------------------------------------------------------------------------
CREATE TABLE food_names (
    food_id bigint NOT NULL REFERENCES foods ON DELETE CASCADE,
    lang    text   NOT NULL CHECK (lang IN ('ru', 'es', 'en')),
    name    text   NOT NULL,
    tsv     tsvector GENERATED ALWAYS AS (
                to_tsvector(
                    CASE lang WHEN 'ru' THEN 'russian'::regconfig
                              WHEN 'es' THEN 'spanish'::regconfig
                              ELSE 'english'::regconfig END,
                    norm_name(name))) STORED,
    PRIMARY KEY (food_id, lang, name)
);

CREATE INDEX food_names_tsv_idx  ON food_names USING gin (tsv);
CREATE INDEX food_names_trgm_idx ON food_names USING gin (norm_name(name) gin_trgm_ops);

-- ---------------------------------------------------------------------------
-- Aliases = cache of resolved text searches ("бананы", "бананчик", "platano" -> foods.id)
-- ---------------------------------------------------------------------------
CREATE TABLE food_aliases (
    alias         text        NOT NULL,                          -- always norm_name(...)
    food_id       bigint      NOT NULL REFERENCES foods ON DELETE CASCADE,
    owner_user_id bigint      REFERENCES users ON DELETE CASCADE, -- NULL = shared
    hits          integer     NOT NULL DEFAULT 1,
    created_at    timestamptz NOT NULL DEFAULT now(),
    last_used_at  timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT food_aliases_uq UNIQUE NULLS NOT DISTINCT (alias, owner_user_id),
    CONSTRAINT food_aliases_normalized CHECK (alias = norm_name(alias))
);

-- ---------------------------------------------------------------------------
-- Personal recipes
-- ---------------------------------------------------------------------------
CREATE TABLE recipe_ingredients (
    recipe_id     bigint       NOT NULL REFERENCES foods ON DELETE CASCADE,
    ingredient_id bigint       NOT NULL REFERENCES foods,   -- RESTRICT: an ingredient in use stays
    grams         numeric(7,1) NOT NULL CHECK (grams > 0),
    raw_text      text         NOT NULL,                     -- "2 eggs"
    PRIMARY KEY (recipe_id, ingredient_id),
    CONSTRAINT recipe_not_own_ingredient CHECK (recipe_id <> ingredient_id)
);
-- "A recipe is never an ingredient" (version 1) is enforced in food-service: a CHECK cannot
-- look at another row's kind.

CREATE TABLE recipe_drafts (
    id         uuid        PRIMARY KEY,                      -- UUIDv5(request_id)
    user_id    bigint      NOT NULL REFERENCES users ON DELETE CASCADE,
    payload    jsonb       NOT NULL,                         -- RecipeDraft + computed card
    status     text        NOT NULL DEFAULT 'draft' CHECK (status IN ('draft', 'confirmed', 'cancelled')),
    recipe_id  bigint      REFERENCES foods ON DELETE SET NULL,  -- set on confirm
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT recipe_drafts_confirmed_has_recipe CHECK (status <> 'confirmed' OR recipe_id IS NOT NULL)
);
CREATE INDEX recipe_drafts_cleanup_idx ON recipe_drafts (created_at) WHERE status = 'draft';

-- ---------------------------------------------------------------------------
-- Label photos: one vote per user per barcode record
-- ---------------------------------------------------------------------------
CREATE TABLE food_submissions (
    id            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    food_id       bigint       NOT NULL REFERENCES foods ON DELETE CASCADE,
    user_id       bigint       NOT NULL REFERENCES users ON DELETE CASCADE,
    kcal_100g     numeric(5,1) NOT NULL CHECK (kcal_100g    BETWEEN 0 AND 900),
    protein_100g  numeric(4,1) NOT NULL CHECK (protein_100g BETWEEN 0 AND 100),
    fat_100g      numeric(4,1) NOT NULL CHECK (fat_100g     BETWEEN 0 AND 100),
    carbs_100g    numeric(4,1) NOT NULL CHECK (carbs_100g   BETWEEN 0 AND 100),
    photo_provider text        NOT NULL CHECK (photo_provider IN ('telegram')),
    photo_ref     text         NOT NULL,                     -- client file reference (Telegram file_id)
    request_id    uuid         NOT NULL,
    rejected_at   timestamptz,                               -- set when admin resolution picks another
    created_at    timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT food_submissions_one_vote UNIQUE (food_id, user_id)
);
CREATE INDEX food_submissions_user_idx ON food_submissions (user_id) WHERE rejected_at IS NOT NULL;

-- ---------------------------------------------------------------------------
-- Diary entries. Nutrients are a snapshot: editing a food never rewrites history.
-- ---------------------------------------------------------------------------
CREATE TABLE meal_entries (
    id            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,   -- shown to the user
    user_id       bigint       NOT NULL REFERENCES users ON DELETE CASCADE,
    food_id       bigint       REFERENCES foods ON DELETE SET NULL,  -- NULL for llm_estimate items
    request_id    uuid         NOT NULL,
    item_index    smallint     NOT NULL DEFAULT 0,
    raw_text      text         NOT NULL,                             -- "banana 150 grams"
    display_name  text         NOT NULL,                             -- "Banana"
    grams         numeric(6,1) NOT NULL CHECK (grams > 0 AND grams <= 5000),
    pieces        numeric(5,1) CHECK (pieces > 0),                   -- when logged by pieces
    kcal          numeric(6,1) NOT NULL CHECK (kcal    >= 0),
    protein       numeric(5,1) NOT NULL CHECK (protein >= 0),
    fat           numeric(5,1) NOT NULL CHECK (fat     >= 0),
    carbs         numeric(5,1) NOT NULL CHECK (carbs   >= 0),
    source        text         NOT NULL CHECK (source IN
                      ('reference', 'off', 'usda_branded', 'manual', 'llm_estimate', 'label_photo')),
    eaten_at      timestamptz  NOT NULL DEFAULT now(),
    local_date    date         NOT NULL,                             -- in the user's time zone
    deleted_at    timestamptz,                                       -- soft delete for /del, /undo
    created_at    timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT meal_entries_idem_uq UNIQUE (request_id, item_index)
);

CREATE INDEX meal_entries_user_day_idx
    ON meal_entries (user_id, local_date)
    WHERE deleted_at IS NULL;

-- ---------------------------------------------------------------------------
-- Claude token usage per user and day (Prometheus gets aggregates without user labels)
-- ---------------------------------------------------------------------------
CREATE TABLE llm_usage_daily (
    user_id            bigint  NOT NULL REFERENCES users ON DELETE CASCADE,
    usage_date         date    NOT NULL,               -- in the user's time zone
    model              text    NOT NULL,
    requests           integer NOT NULL DEFAULT 0,
    input_tokens       bigint  NOT NULL DEFAULT 0,
    output_tokens      bigint  NOT NULL DEFAULT 0,
    cache_read_tokens  bigint  NOT NULL DEFAULT 0,
    cache_write_tokens bigint  NOT NULL DEFAULT 0,
    PRIMARY KEY (user_id, usage_date, model)
);

-- ---------------------------------------------------------------------------
-- Idempotency (spec section Idempotency). Rows older than 7 days are deleted by a job.
-- ---------------------------------------------------------------------------
CREATE TABLE idempotency_keys (
    key          text        NOT NULL,
    endpoint     text        NOT NULL,       -- "POST /entries"
    request_hash text        NOT NULL,       -- SHA-256 of the request body, hex
    http_status  integer     NOT NULL,
    response     jsonb,
    created_at   timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (key, endpoint)
);
CREATE INDEX idempotency_keys_cleanup_idx ON idempotency_keys (created_at);

CREATE TABLE replies_sent (
    request_id uuid        PRIMARY KEY,
    sent_at    timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX replies_sent_cleanup_idx ON replies_sent (sent_at);


-- ===========================================================================
-- Reference queries for the repositories ($n = bind parameters)
-- ===========================================================================

-- Get or create the user behind a client identity (PUT /identities/{provider}/{externalId}).
-- The advisory lock serializes two first messages from the same account, which would
-- otherwise both create a user.
-- BEGIN;
-- SELECT pg_advisory_xact_lock(hashtextextended($1 || ':' || $2, 0));
-- SELECT user_id FROM user_identities WHERE provider = $1 AND external_id = $2;
--   found     -> UPDATE user_identities SET last_seen_at = now() WHERE ...; return user_id
--   not found -> INSERT INTO users (timezone, language) VALUES ($3, $4) RETURNING id;
--                INSERT INTO user_identities (provider, external_id, user_id) VALUES ($1, $2, <id>);
-- COMMIT;

-- Search cascade, step 1: alias, the user's own before a shared one
-- SELECT f.* FROM food_aliases a JOIN foods f ON f.id = a.food_id
-- WHERE a.alias = norm_name($1) AND (a.owner_user_id = $2 OR a.owner_user_id IS NULL)
-- ORDER BY a.owner_user_id NULLS LAST LIMIT 1;

-- Step 2: full text in the user's language with a boost for products sold in the user's country
--   $1 query, $2 user id, $3 lang ('es'), $4 text-search config ('spanish'), $5 country ('ES')
-- SELECT f.id, fn.name,
--        ts_rank(fn.tsv, q) * CASE WHEN $5 = ANY (f.countries) THEN 1.5 ELSE 1 END AS score
-- FROM food_names fn
-- JOIN foods f ON f.id = fn.food_id
-- CROSS JOIN plainto_tsquery($4::regconfig, norm_name($1)) q
-- WHERE fn.lang = $3 AND fn.tsv @@ q
--   AND (f.owner_user_id = $2 OR f.owner_user_id IS NULL)
-- ORDER BY score DESC LIMIT 5;

-- Step 3: trigrams for typos ("bonana"); default pg_trgm.similarity_threshold = 0.3
-- SELECT f.id, fn.name, similarity(norm_name(fn.name), norm_name($1)) AS score
-- FROM food_names fn JOIN foods f ON f.id = fn.food_id
-- WHERE fn.lang = $3 AND norm_name(fn.name) % norm_name($1)
--   AND (f.owner_user_id = $2 OR f.owner_user_id IS NULL)
-- ORDER BY score DESC LIMIT 5;

-- Barcode: the user's personal override first, then the shared record
-- SELECT * FROM foods
-- WHERE barcode = $1 AND (owner_user_id = $2 OR owner_user_id IS NULL)
-- ORDER BY owner_user_id NULLS LAST LIMIT 1;

-- Idempotent entry insert; the no-op DO UPDATE makes RETURNING work on a repeat
-- INSERT INTO meal_entries (user_id, food_id, request_id, item_index, raw_text, display_name,
--                           grams, pieces, kcal, protein, fat, carbs, source, local_date)
-- SELECT $1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, $13,
--        (now() AT TIME ZONE coalesce(u.timezone, 'UTC'))::date
-- FROM users u WHERE u.id = $1
-- ON CONFLICT ON CONSTRAINT meal_entries_idem_uq
-- DO UPDATE SET request_id = EXCLUDED.request_id
-- RETURNING id;

-- Idempotency key, inside the business transaction (0 rows = key already exists)
-- INSERT INTO idempotency_keys (key, endpoint, request_hash, http_status)
-- VALUES ($1, $2, $3, 0)
-- ON CONFLICT DO NOTHING
-- RETURNING key;
-- ... business logic ..., then
-- UPDATE idempotency_keys SET http_status = $4, response = $5 WHERE key = $1 AND endpoint = $2;

-- Token usage upsert
-- INSERT INTO llm_usage_daily AS d (user_id, usage_date, model, requests, input_tokens,
--                                   output_tokens, cache_read_tokens, cache_write_tokens)
-- VALUES ($1, $2, $3, 1, $4, $5, $6, $7)
-- ON CONFLICT (user_id, usage_date, model) DO UPDATE SET
--     requests           = d.requests + 1,
--     input_tokens       = d.input_tokens + EXCLUDED.input_tokens,
--     output_tokens      = d.output_tokens + EXCLUDED.output_tokens,
--     cache_read_tokens  = d.cache_read_tokens + EXCLUDED.cache_read_tokens,
--     cache_write_tokens = d.cache_write_tokens + EXCLUDED.cache_write_tokens;

-- Day totals
-- SELECT count(*) AS entries, sum(kcal) AS kcal, sum(protein) AS protein,
--        sum(fat) AS fat, sum(carbs) AS carbs
-- FROM meal_entries m JOIN users u ON u.id = m.user_id
-- WHERE m.user_id = $1
--   AND m.local_date = (now() AT TIME ZONE coalesce(u.timezone, 'UTC'))::date
--   AND m.deleted_at IS NULL;
