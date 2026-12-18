package no.nav.tilbakekreving.entities

import no.nav.tilbakekreving.brev.Forsendelser

data class ForsendelserEntity(
    val hovedforsendelse: ForsendelseEntity,
    val tilleggsforsendelse: ForsendelseEntity?,
) {
    fun fraEntity() = Forsendelser(
        hovedforsendelse = hovedforsendelse.fraEntity(),
        tilleggsforsendelse = tilleggsforsendelse?.fraEntity(),
    )
}
