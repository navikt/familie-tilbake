package no.nav.tilbakekreving.breeeev.mottaker

import no.nav.tilbakekreving.brev.Forsendelse
import no.nav.tilbakekreving.brev.Forsendelser

class BrevmottakereForDistribusjon(
    internal val sendesTilMottaker: Boolean,
    internal val sendesTilTilleggsmottaker: Boolean,
) {
    internal fun opprettForsendelser() = Forsendelser(
        hovedforsendelse = when {
            sendesTilMottaker -> Forsendelse.TilBruker.opprett()
            else -> Forsendelse.TilTilleggsmottaker.opprett()
        },
        tilleggsforsendelse = when {
            sendesTilMottaker && sendesTilTilleggsmottaker -> Forsendelse.TilTilleggsmottaker.opprett()
            else -> null
        },
    )
}
