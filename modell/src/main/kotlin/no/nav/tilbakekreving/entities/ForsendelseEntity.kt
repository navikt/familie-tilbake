package no.nav.tilbakekreving.entities

import no.nav.tilbakekreving.brev.Forsendelse
import java.util.UUID

data class ForsendelseEntity(
    val id: UUID,
    val mottakertype: Mottakertype,
    val journalpostId: String?,
    val dokumentInfoId: String?,
    val distribuert: Boolean,
) {
    fun fraEntity(): Forsendelse {
        val journalpost = when (journalpostId) {
            null -> null
            else -> Forsendelse.Journalpost(journalpostId, dokumentInfoId!!)
        }
        return when (mottakertype) {
            Mottakertype.BRUKER -> Forsendelse.TilBruker(id, journalpost, distribuert)
            Mottakertype.TILLEGGSMOTTAKER -> Forsendelse.TilTilleggsmottaker(id, journalpost, distribuert)
        }
    }

    enum class Mottakertype {
        BRUKER,
        TILLEGGSMOTTAKER,
    }
}
