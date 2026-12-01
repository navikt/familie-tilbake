package no.nav.tilbakekreving.entities

import no.nav.tilbakekreving.behandling.saksbehandling.ForeslåVedtakSteg
import no.nav.tilbakekreving.behandling.saksbehandling.ÅrsakTilTilbakeføring
import no.nav.tilbakekreving.breeeev.mottaker.BrevmottakereForDistribusjon
import java.util.UUID

data class ForeslåVedtakStegEntity(
    val id: UUID,
    val behandlingRef: UUID,
    val vurdert: Boolean,
    val sendVedtaksbrevTilMottaker: Boolean?,
    val sendVedtaksbrevTilTilleggsmottaker: Boolean?,
    val tilbakeført: ÅrsakTilTilbakeføring?,
) {
    fun fraEntity(): ForeslåVedtakSteg {
        return ForeslåVedtakSteg(
            id = id,
            vurdert = vurdert,
            brevmottakere = sendVedtaksbrevTilMottaker?.let {
                BrevmottakereForDistribusjon(
                    sendesTilMottaker = sendVedtaksbrevTilMottaker,
                    sendesTilTilleggsmottaker = sendVedtaksbrevTilTilleggsmottaker!!,
                )
            },
            tilbakeført = tilbakeført,
        )
    }
}
