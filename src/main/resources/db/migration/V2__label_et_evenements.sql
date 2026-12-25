-- La clé étrangère composée lie la décision au commit ET au digest de la soumission.
ALTER TABLE soumission
    ADD CONSTRAINT soumission_identite UNIQUE (id, commit_sha, digest_approuve);

CREATE TABLE product_label (
    soumission_id BIGINT PRIMARY KEY,
    commit_sha    CHAR(40)    NOT NULL,
    digest        TEXT        NOT NULL,
    attribue_par  TEXT        NOT NULL,
    attribue_le   TIMESTAMPTZ NOT NULL,
    FOREIGN KEY (soumission_id, commit_sha, digest)
        REFERENCES soumission (id, commit_sha, digest_approuve)
);

-- Journal utilisé par le chantier 06.
CREATE TABLE evenement (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    soumission_id BIGINT      NOT NULL REFERENCES soumission (id),
    type          TEXT        NOT NULL,
    horodatage    TIMESTAMPTZ NOT NULL,
    detail        TEXT        NOT NULL
);
