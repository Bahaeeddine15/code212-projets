-- Une ligne par version soumise. V1 et V2 d'un même projet coexistent.
CREATE TABLE soumission (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    projet          TEXT        NOT NULL,
    revision        TEXT        NOT NULL,
    commit_sha      CHAR(40)    NOT NULL CHECK (commit_sha ~ '^[0-9a-f]{40}$'),
    commit_le       TIMESTAMPTZ NOT NULL,
    soumise_le      TIMESTAMPTZ NOT NULL,
    statut          TEXT        NOT NULL CHECK (statut IN
        ('VERIFYING', 'TO_FIX', 'VERIFIED', 'DEPLOYING', 'READY', 'DEPLOY_FAILED')),
    build_numero    INTEGER,
    digest_atteste  TEXT CHECK (digest_atteste ~ '^sha256:[0-9a-f]{64}$'),
    digest_approuve TEXT CHECK (digest_approuve = digest_atteste),
    CONSTRAINT soumission_projet_revision_unique UNIQUE (projet, revision),
    CONSTRAINT soumission_projet_commit_unique UNIQUE (projet, commit_sha),
    -- Dès qu'une version est vérifiée, son build et son digest sont connus.
    CONSTRAINT soumission_verifiee_tracee CHECK (
        statut IN ('VERIFYING', 'TO_FIX')
        OR (build_numero IS NOT NULL AND digest_atteste IS NOT NULL)),
    CONSTRAINT soumission_deployee_approuvee CHECK (
        statut IN ('VERIFYING', 'TO_FIX', 'VERIFIED') OR digest_approuve IS NOT NULL)
);
