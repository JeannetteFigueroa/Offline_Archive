CREATE TABLE sesion_renovable (
    id uuid PRIMARY KEY,
    usuario_id bigint NOT NULL REFERENCES usuario (id) ON DELETE CASCADE,
    expira_en timestamptz NOT NULL
);

CREATE INDEX ix_sesion_renovable_expira ON sesion_renovable (expira_en);