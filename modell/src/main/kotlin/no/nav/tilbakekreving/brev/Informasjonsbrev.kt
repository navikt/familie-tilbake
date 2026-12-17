package no.nav.tilbakekreving.brev

import no.nav.tilbakekreving.Klokke
import no.nav.tilbakekreving.breeeev.mottaker.BrevmottakereForDistribusjon
import no.nav.tilbakekreving.entities.BrevEntity
import no.nav.tilbakekreving.entities.BrevtypeEntity
import no.nav.tilbakekreving.entities.InformasjonsbrevEntity
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID

data class Informasjonsbrev(
    override val id: UUID,
    val undertype: Informasjonsbrevtype,
    private val forsendelser: Forsendelser,
    override var sendtTid: LocalDate,
    override val opprettet: LocalDateTime,
) : Brev(forsendelser) {
    override val type = Brevtype.INFORMASJONSBREV

    override fun tilEntity(tilbakekrevingId: String): BrevEntity {
        return BrevEntity(
            id = id,
            tilbakekrevingRef = tilbakekrevingId,
            brevtype = BrevtypeEntity.INFORMASJONSBREV,
            varselbrevEntity = null,
            vedtaksbrevEntity = null,
            informasjonsbrevEntity = InformasjonsbrevEntity(
                id = id,
                type = undertype,
                forsendelser = forsendelser.tilEntity(),
                sendtTid = sendtTid,
            ),
            opprettet = opprettet,
        )
    }

    companion object {
        fun opprett(
            type: Informasjonsbrevtype,
            brevmottakere: BrevmottakereForDistribusjon,
            klokke: Klokke,
        ): Informasjonsbrev {
            return Informasjonsbrev(
                id = UUID.randomUUID(),
                undertype = type,
                forsendelser = brevmottakere.opprettForsendelser(),
                sendtTid = klokke.dagensDato(),
                opprettet = klokke.nå(),
            )
        }
    }
}
