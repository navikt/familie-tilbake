package no.nav.tilbakekreving.behov

import no.nav.tilbakekreving.breeeev.Brevdata
import no.nav.tilbakekreving.breeeev.mottaker.Brevmottaker
import no.nav.tilbakekreving.brev.Brevtype
import no.nav.tilbakekreving.feil.Sporing
import java.util.UUID

class JournalførBrevBehov<T : SpesifikkeBrevdata<T>>(
    val brevId: UUID,
    val behandlingId: UUID,
    val journalførendeEnhet: String,
    val brevtype: Brevtype,
    val forsendelser: List<Forsendelse>,
    val brev: Brevdata<T>,
    val sporing: Sporing,
) : Behov {
    data class Forsendelse(
        val forsendelseId: UUID,
        val mottaker: Brevmottaker,
    )
}
