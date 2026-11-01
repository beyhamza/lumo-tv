--liquibase formatted sql

--changeset hamza:0025-01-legal-version-requires-acceptance
--comment Whether a published version of the terms asks accounts to accept again (ADR 0016).
--
-- Fixed by publishing, like the rest of the row. Only the terms of use take it:
-- nobody accepts a privacy policy, and the terms of sale have no purchase yet.
ALTER TABLE legal_document_version
    ADD COLUMN requires_acceptance boolean NOT NULL DEFAULT false,
    ADD CONSTRAINT legal_document_version_acceptance_check
        CHECK (NOT requires_acceptance OR document_type = 'TERMS_OF_USE');

--rollback ALTER TABLE legal_document_version DROP CONSTRAINT legal_document_version_acceptance_check, DROP COLUMN requires_acceptance;

--changeset hamza:0025-02-legal-acceptance
--comment Who accepted which version, and when (ADR 0016). No device, no address.
--
-- CASCADE on the account: an account deleted is erased (ADR 0014), this included.
-- RESTRICT on the version: a text someone accepted is a record, and the API only
-- ever deletes drafts, which nobody can accept.
CREATE TABLE legal_acceptance (
    user_id     uuid        NOT NULL REFERENCES "user"(id) ON DELETE CASCADE,
    version_id  uuid        NOT NULL REFERENCES legal_document_version(id) ON DELETE RESTRICT,
    accepted_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, version_id)
);

--rollback DROP TABLE legal_acceptance;
