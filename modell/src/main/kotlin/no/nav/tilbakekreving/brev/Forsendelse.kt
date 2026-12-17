package no.nav.tilbakekreving.brev

import no.nav.tilbakekreving.behov.DistribuerJournalpostBehov
import no.nav.tilbakekreving.behov.JournalførBrevBehov
import no.nav.tilbakekreving.breeeev.mottaker.Brevmottaker
import no.nav.tilbakekreving.breeeev.mottaker.Brevmottakere
import no.nav.tilbakekreving.entities.ForsendelseEntity
import no.nav.tilbakekreving.feil.Sporing
import no.nav.tilbakekreving.kontrakter.frontend.models.DokumentInfoDto
import java.time.LocalDate
import java.util.UUID

sealed class Forsendelse(
    private val id: UUID,
    private var journalpost: Journalpost?,
    private var distribuert: Boolean,
) {
    protected abstract val mottakertype: ForsendelseEntity.Mottakertype

    protected abstract fun mottaker(brevmottakere: Brevmottakere, sporing: Sporing): Brevmottaker

    internal fun gjelder(forsendelseId: UUID): Boolean = id == forsendelseId

    internal fun journalført(journalpost: Journalpost) {
        this.journalpost = journalpost
    }

    internal fun distribuert() {
        distribuert = true
    }

    internal fun erJournalført(): Boolean = journalpost != null

    internal fun erDistribuert(): Boolean = distribuert

    internal fun tilJournalføring(brevmottakere: Brevmottakere, sporing: Sporing): JournalførBrevBehov.Forsendelse? {
        if (erJournalført()) return null
        return JournalførBrevBehov.Forsendelse(
            forsendelseId = id,
            mottaker = mottaker(brevmottakere, sporing),
        )
    }

    internal fun tilDistribusjon(brevmottakere: Brevmottakere, sporing: Sporing): DistribuerJournalpostBehov.Forsendelse? {
        if (distribuert) return null
        val journalpost = requireNotNull(journalpost) { "Journalpost kreves for distribusjon." }
        return DistribuerJournalpostBehov.Forsendelse(
            forsendelseId = id,
            journalpostId = journalpost.journalpostId,
            dokumentInfoId = journalpost.dokumentInfoId,
            mottaker = mottaker(brevmottakere, sporing),
        )
    }

    internal fun tilFrontendDto(sendtTid: LocalDate): DokumentInfoDto? = journalpost?.tilFrontendDto(sendtTid)

    fun tilEntity() = ForsendelseEntity(
        id = id,
        mottakertype = mottakertype,
        journalpostId = journalpost?.journalpostId,
        dokumentInfoId = journalpost?.dokumentInfoId,
        distribuert = distribuert,
    )

    class Journalpost(
        internal val journalpostId: String,
        internal val dokumentInfoId: String,
    ) {
        internal fun tilFrontendDto(sendtTid: LocalDate) = DokumentInfoDto(
            brevSendt = sendtTid,
            journalpostId = journalpostId,
            dokumentId = dokumentInfoId,
        )
    }

    class TilBruker(
        id: UUID,
        journalpost: Journalpost?,
        distribuert: Boolean,
    ) : Forsendelse(id, journalpost, distribuert) {
        override val mottakertype = ForsendelseEntity.Mottakertype.BRUKER

        override fun mottaker(brevmottakere: Brevmottakere, sporing: Sporing): Brevmottaker = brevmottakere.hovedmottaker()

        companion object {
            val MIDLERTIDIG_FORSENDELSE_ID = UUID.randomUUID()

            fun opprett() = TilBruker(
                id = MIDLERTIDIG_FORSENDELSE_ID,
                journalpost = null,
                distribuert = false,
            )
        }
    }

    class TilTilleggsmottaker(
        id: UUID,
        journalpost: Journalpost?,
        distribuert: Boolean,
    ) : Forsendelse(id, journalpost, distribuert) {
        override val mottakertype = ForsendelseEntity.Mottakertype.TILLEGGSMOTTAKER

        override fun mottaker(brevmottakere: Brevmottakere, sporing: Sporing): Brevmottaker = brevmottakere.tilleggsmottaker(sporing)

        companion object {
            fun opprett() = TilTilleggsmottaker(
                id = UUID.randomUUID(),
                journalpost = null,
                distribuert = false,
            )
        }
    }
}
