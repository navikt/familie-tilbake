package no.nav.tilbakekreving.brev

import no.nav.tilbakekreving.behov.DistribuerJournalpostBehov
import no.nav.tilbakekreving.behov.JournalførBrevBehov
import no.nav.tilbakekreving.behov.SpesifikkeBrevdata
import no.nav.tilbakekreving.breeeev.Brevdata
import no.nav.tilbakekreving.breeeev.mottaker.Brevmottakere
import no.nav.tilbakekreving.entities.BrevEntity
import no.nav.tilbakekreving.fagsystem.Ytelse
import no.nav.tilbakekreving.feil.Sporing
import no.nav.tilbakekreving.hendelse.DistribuerJournalpostHendelse
import no.nav.tilbakekreving.hendelse.JournalførBrevHendelse
import no.nav.tilbakekreving.historikk.Historikk
import no.nav.tilbakekreving.kontrakter.frontend.models.DokumentInfoDto
import java.time.LocalDate
import java.util.UUID

sealed class Brev(
    private val forsendelser: Forsendelser,
) : Historikk.HistorikkInnslag<UUID> {
    abstract val type: Brevtype
    abstract var sendtTid: LocalDate

    abstract fun tilEntity(tilbakekrevingId: String): BrevEntity

    fun tilFrontendDto(): DokumentInfoDto? = forsendelser.tilFrontendDto(sendtTid)

    internal fun <T : SpesifikkeBrevdata<T>> journalføringsbehov(
        behandlingId: UUID,
        journalførendeEnhet: String,
        brevdata: Brevdata<T>,
        brevmottakere: Brevmottakere,
        sporing: Sporing,
    ): JournalførBrevBehov<T>? {
        val gjenstående = forsendelser.gjenståendeJournalføringer(brevmottakere, sporing)
        if (gjenstående.isEmpty()) return null
        return JournalførBrevBehov(
            brevId = id,
            behandlingId = behandlingId,
            journalførendeEnhet = journalførendeEnhet,
            brevtype = type,
            forsendelser = gjenstående,
            brev = brevdata,
            sporing = sporing,
        )
    }

    internal fun distribusjonsbehov(
        behandlingId: UUID,
        fagsakId: String,
        ytelse: Ytelse,
        brevmottakere: Brevmottakere,
        sporing: Sporing,
    ): DistribuerJournalpostBehov? {
        val gjenstående = forsendelser.gjenståendeDistribusjoner(brevmottakere, sporing)
        if (gjenstående.isEmpty()) return null
        return DistribuerJournalpostBehov(
            brevId = id,
            behandlingId = behandlingId,
            fagsakId = fagsakId,
            ytelse = ytelse,
            brevtype = type,
            forsendelser = gjenstående,
        )
    }

    internal fun journalført(journalførBrevHendelse: JournalførBrevHendelse, sporing: Sporing): Boolean =
        forsendelser.journalført(journalførBrevHendelse, sporing)

    internal fun distribuert(distribuerJournalpostHendelse: DistribuerJournalpostHendelse, sporing: Sporing): Boolean =
        forsendelser.distribuert(distribuerJournalpostHendelse, sporing)
}
