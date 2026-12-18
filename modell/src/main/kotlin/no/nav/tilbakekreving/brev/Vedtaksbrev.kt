package no.nav.tilbakekreving.brev

import no.nav.tilbakekreving.Klokke
import no.nav.tilbakekreving.breeeev.mottaker.BrevmottakereForDistribusjon
import no.nav.tilbakekreving.entities.BrevEntity
import no.nav.tilbakekreving.entities.BrevtypeEntity
import no.nav.tilbakekreving.entities.VedtaksbrevEntity
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID

data class Vedtaksbrev(
    override val id: UUID,
    private val forsendelser: Forsendelser,
    override var sendtTid: LocalDate,
    override val opprettet: LocalDateTime,
    val vedtaksbrevType: Vedtaksbrevtype,
) : Brev(forsendelser) {
    override val type = Brevtype.VEDTAKSBREV

    override fun tilEntity(tilbakekrevingId: String): BrevEntity {
        return BrevEntity(
            id = id,
            tilbakekrevingRef = tilbakekrevingId,
            brevtype = BrevtypeEntity.VEDTAKSBREV,
            varselbrevEntity = null,
            vedtaksbrevEntity = VedtaksbrevEntity(
                id = id,
                forsendelser = forsendelser.tilEntity(),
                sendtTid = sendtTid,
                vedtaksbrevtype = vedtaksbrevType,
            ),
            informasjonsbrevEntity = null,
            opprettet = opprettet,
        )
    }

    companion object {
        fun opprett(
            klokke: Klokke,
            vedtaksbrevtype: Vedtaksbrevtype,
            brevmottakere: BrevmottakereForDistribusjon,
        ): Vedtaksbrev {
            return Vedtaksbrev(
                id = UUID.randomUUID(),
                forsendelser = brevmottakere.opprettForsendelser(),
                sendtTid = klokke.dagensDato(),
                opprettet = klokke.nå(),
                vedtaksbrevType = vedtaksbrevtype,
            )
        }
    }

    enum class Vedtaksbrevtype {
        FØRSTEGANG,
        REVURDERING,
    }
}
