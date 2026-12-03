package no.nav.tilbakekreving.behov

import no.nav.tilbakekreving.brev.Brevtype
import no.nav.tilbakekreving.fagsystem.Ytelse
import java.util.UUID

data class DistribuerJournalpostBehov(
    val brevId: UUID,
    val behandlingId: UUID,
    val fagsakId: String,
    val journalpostId: String,
    val dokumentInfoId: String,
    val ytelse: Ytelse,
    val brevtype: Brevtype,
) : Behov
