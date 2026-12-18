package no.nav.tilbakekreving.hendelse

import no.nav.tilbakekreving.SideeffektContext
import no.nav.tilbakekreving.Tilbakekreving
import no.nav.tilbakekreving.behandlingslogg.Behandlingsloggstype
import no.nav.tilbakekreving.behandlingslogg.EkstraInfo
import no.nav.tilbakekreving.brev.Brevtype
import java.util.UUID

data class DistribuerJournalpostHendelse(
    val brevId: UUID,
    val brevtype: Brevtype,
    val forsendelser: List<Forsendelse>,
) {
    fun logg(
        tilbakekreving: Tilbakekreving,
        behandlingsloggstype: Behandlingsloggstype,
        sideeffektContext: SideeffektContext,
    ) {
        with(tilbakekreving) {
            forsendelser.forEach {
                sideeffektContext.logg(
                    behandlingsloggstype = behandlingsloggstype,
                    behandlingId = hentBehandlingsinformasjon().behandlingId,
                    EkstraInfo.JOURNALPOST_ID to it.journalpostId,
                    EkstraInfo.DOKUMENTINFO_ID to it.dokumentInfoId,
                )
            }
        }
    }

    data class Forsendelse(
        val forsendelseId: UUID,
        val journalpostId: String,
        val dokumentInfoId: String,
    )
}
