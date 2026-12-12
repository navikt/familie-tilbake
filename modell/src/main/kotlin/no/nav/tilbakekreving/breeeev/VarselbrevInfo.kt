package no.nav.tilbakekreving.breeeev

import no.nav.tilbakekreving.behandling.Forhåndsvarselinfo
import no.nav.tilbakekreving.behov.DokumentBuilder
import no.nav.tilbakekreving.behov.SpesifikkeBrevdata
import no.nav.tilbakekreving.breeeev.standardtekster.HjemmelForTilbakekreving
import no.nav.tilbakekreving.fagsystem.Ytelse
import no.nav.tilbakekreving.feil.Sporing
import java.time.LocalDate
import java.util.UUID

data class VarselbrevInfo(
    val id: UUID,
    val tittel: String,
    val forhåndsvarselinfo: Forhåndsvarselinfo,
    val tittelForHovedavsnitt: String,
    val tittelAndreAvsnitt: String,
    val ytelse: Ytelse,
    val hjemlerForTilbakekreving: List<HjemmelForTilbakekreving>,
    val varsletDato: LocalDate,
    val opprinneligUttalelsesfrist: LocalDate,
    val tekstFraSaksbehandler: String, // det her må endres til andre fritekst felt
    val tilbakekrevingId: String,
) : SpesifikkeBrevdata<VarselbrevInfo> {
    override fun <R> byggDokument(brev: Brevdata<VarselbrevInfo>, behandlingId: UUID, builder: DokumentBuilder<R>, sporing: Sporing): R = builder.byggVarselbrev(brev, behandlingId, sporing)
}
