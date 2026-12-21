--liquibase formatted sql

--changeset hamza:0025-01-extension-unaccent
--comment: accent-insensitive search (S21-00): the TV keyboard has no accented keys, so « ete » must find « Été »
CREATE EXTENSION IF NOT EXISTS unaccent;
--rollback DROP EXTENSION IF EXISTS unaccent;

--changeset hamza:0025-02-lumo-fold splitStatements:false
--comment: lower(unaccent(x)) as an IMMUTABLE function, so it can be indexed. The two-argument
--comment: unaccent with an explicit dictionary is what makes the IMMUTABLE claim true.
CREATE OR REPLACE FUNCTION lumo_fold(text) RETURNS text
    LANGUAGE sql IMMUTABLE PARALLEL SAFE STRICT
AS $$ SELECT lower(public.unaccent('public.unaccent'::regdictionary, $1)) $$;
--rollback DROP FUNCTION IF EXISTS lumo_fold(text);

--changeset hamza:0025-03-folded-trigram-indexes
--comment: the search now compares lumo_fold(name); the trigram indexes follow it
CREATE INDEX channel_name_fold_trgm_idx ON channel USING gin (lumo_fold(name) gin_trgm_ops);
CREATE INDEX vod_item_name_fold_trgm_idx ON vod_item USING gin (lumo_fold(name) gin_trgm_ops);
CREATE INDEX series_name_fold_trgm_idx ON series USING gin (lumo_fold(name) gin_trgm_ops);
DROP INDEX IF EXISTS channel_name_trgm_idx;
DROP INDEX IF EXISTS vod_item_name_trgm_idx;
DROP INDEX IF EXISTS series_name_trgm_idx;
--rollback CREATE INDEX channel_name_trgm_idx ON channel USING gin (name gin_trgm_ops);
--rollback CREATE INDEX vod_item_name_trgm_idx ON vod_item USING gin (name gin_trgm_ops);
--rollback CREATE INDEX series_name_trgm_idx ON series USING gin (name gin_trgm_ops);
--rollback DROP INDEX IF EXISTS channel_name_fold_trgm_idx;
--rollback DROP INDEX IF EXISTS vod_item_name_fold_trgm_idx;
--rollback DROP INDEX IF EXISTS series_name_fold_trgm_idx;
