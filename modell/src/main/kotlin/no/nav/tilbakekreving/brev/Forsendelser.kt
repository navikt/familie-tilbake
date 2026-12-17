package no.nav.tilbakekreving.brev

import no.nav.tilbakekreving.behov.DistribuerJournalpostBehov
import no.nav.tilbakekreving.behov.JournalførBrevBehov
import no.nav.tilbakekreving.breeeev.mottaker.Brevmottakere
import no.nav.tilbakekreving.entities.ForsendelserEntity
import no.nav.tilbakekreving.feil.ModellFeil
import no.nav.tilbakekreving.feil.Sporing
import no.nav.tilbakekreving.hendelse.DistribuerJournalpostHendelse
import no.nav.tilbakekreving.hendelse.JournalførBrevHendelse
import no.nav.tilbakekreving.kontrakter.frontend.models.DokumentInfoDto
import java.time.LocalDate

class Forsendelser(
    private val hovedforsendelse: Forsendelse,
    private val tilleggsforsendelse: Forsendelse?,
) {
    internal fun gjenståendeJournalføringer(brevmottakere: Brevmottakere, sporing: Sporing): List<JournalførBrevBehov.Forsendelse> =
        alle().mapNotNull { it.tilJournalføring(brevmottakere, sporing) }

    internal fun gjenståendeDistribusjoner(brevmottakere: Brevmottakere, sporing: Sporing): List<DistribuerJournalpostBehov.Forsendelse> =
        alle().mapNotNull { it.tilDistribusjon(brevmottakere, sporing) }

    internal fun journalført(journalførBrevHendelse: JournalførBrevHendelse, sporing: Sporing): Boolean {
        journalførBrevHendelse.forsendelser.forEach {
            val forsendelse = when {
                hovedforsendelse.gjelder(it.forsendelseId) -> hovedforsendelse
                tilleggsforsendelse?.gjelder(it.forsendelseId) == true -> tilleggsforsendelse
                else -> throw ModellFeil.UgyldigOperasjonException("Fant ikke forsendelse med id ${it.forsendelseId}", sporing)
            }
            forsendelse.journalført(
                Forsendelse.Journalpost(
                    journalpostId = it.journalpostId,
                    dokumentInfoId = it.dokumentInfoId,
                ),
            )
        }
        return alle().all { it.erJournalført() }
    }

    internal fun distribuert(distribuerJournalpostHendelse: DistribuerJournalpostHendelse, sporing: Sporing): Boolean {
        distribuerJournalpostHendelse.forsendelser.forEach {
            val forsendelse = when {
                hovedforsendelse.gjelder(it.forsendelseId) -> hovedforsendelse
                tilleggsforsendelse?.gjelder(it.forsendelseId) == true -> tilleggsforsendelse
                else -> throw ModellFeil.UgyldigOperasjonException("Fant ikke forsendelse med id ${it.forsendelseId}", sporing)
            }
            forsendelse.distribuert()
        }
        return alle().all { it.erDistribuert() }
    }

    internal fun tilFrontendDto(sendtTid: LocalDate): DokumentInfoDto? = hovedforsendelse.tilFrontendDto(sendtTid)

    fun tilEntity() = ForsendelserEntity(
        hovedforsendelse = hovedforsendelse.tilEntity(),
        tilleggsforsendelse = tilleggsforsendelse?.tilEntity(),
    )

    private fun alle(): List<Forsendelse> = listOfNotNull(hovedforsendelse, tilleggsforsendelse)
}
