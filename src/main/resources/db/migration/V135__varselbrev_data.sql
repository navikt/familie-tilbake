CREATE TABLE tilbakekreving_behandling_varselbrev
(
    behandling_ref UUID      NOT NULL UNIQUE REFERENCES tilbakekreving_behandling (id),
    sist_oppdatert TIMESTAMP NOT NULL,
    data           JSON      NOT NULL
);
