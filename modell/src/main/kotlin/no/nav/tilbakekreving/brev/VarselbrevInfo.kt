package no.nav.tilbakekreving.brev

import no.nav.tilbakekreving.behandling.Forhåndsvarselinfo
import no.nav.tilbakekreving.behov.DokumentBuilder
import no.nav.tilbakekreving.behov.SpesifikkeBrevdata
import no.nav.tilbakekreving.breeeev.Brevdata
import no.nav.tilbakekreving.breeeev.standardtekster.HjemmelForTilbakekreving
import no.nav.tilbakekreving.feil.Sporing
import no.nav.tilbakekreving.kontrakter.ytelse.YtelsestypeDTO
import java.time.LocalDate
import java.util.UUID

data class VarselbrevInfo(
    val id: UUID,
    val forhåndsvarselinfo: Forhåndsvarselinfo,
    val ytelseType: YtelsestypeDTO,
    val hjemlerForTilbakekreving: List<HjemmelForTilbakekreving>,
    val varsletDato: LocalDate,
    val opprinneligUttalelsesfrist: LocalDate,
    val tekstFraSaksbehandler: String,
) : SpesifikkeBrevdata<VarselbrevInfo> {
    override fun <R> byggDokument(brev: Brevdata<VarselbrevInfo>, behandlingId: UUID, builder: DokumentBuilder<R>, sporing: Sporing): R = builder.byggVarselbrev(brev, behandlingId, sporing)
}
