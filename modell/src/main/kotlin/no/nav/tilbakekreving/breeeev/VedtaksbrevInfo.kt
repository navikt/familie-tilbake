package no.nav.tilbakekreving.breeeev

import no.nav.tilbakekreving.behov.DokumentBuilder
import no.nav.tilbakekreving.behov.SpesifikkeBrevdata
import no.nav.tilbakekreving.breeeev.standardtekster.Bunntekst
import no.nav.tilbakekreving.breeeev.standardtekster.HjemmelForTilbakekreving
import no.nav.tilbakekreving.feil.Sporing
import no.nav.tilbakekreving.kontrakter.frontend.models.BeregningsresultatsperiodeDto
import no.nav.tilbakekreving.kontrakter.frontend.models.YtelseDto
import no.nav.tilbakekreving.saksbehandler.Behandler
import java.time.LocalDate
import java.util.UUID

data class VedtaksbrevInfo(
    val tittel: String,
    val beslutter: Behandler,
    val tittelForHovedavsnitt: String,
    val ytelse: YtelseDto,
    val perioder: List<BegrunnetPeriode>?,
    val bunntekster: Set<Bunntekst>,
    val tilbakekrevingId: String,
    val beregningsresultat: List<BeregningsresultatsperiodeDto>?,
    val hjemlerForTilbakekreving: List<HjemmelForTilbakekreving>?,
    val beregnerSkatt: Boolean,
    val forklaringstekst: String,
) : SpesifikkeBrevdata<VedtaksbrevInfo> {
    override fun <R> byggDokument(brev: Brevdata<VedtaksbrevInfo>, behandlingId: UUID, builder: DokumentBuilder<R>, sporing: Sporing): R = builder.byggVedtaksbrev(brev, behandlingId, sporing)
}

data class InfobrevData(
    val tittel: String,
    val innhold: List<String>,
    val underavsnitt: List<Infobrevavsnitt>,
    val enhetNavn: String,
    val sendtDato: LocalDate,
    val tilbakekrevingId: String,
) : SpesifikkeBrevdata<InfobrevData> {
    override fun <R> byggDokument(brev: Brevdata<InfobrevData>, behandlingId: UUID, builder: DokumentBuilder<R>, sporing: Sporing): R = builder.byggInfobrev(brev, behandlingId, sporing)
}

data class Infobrevavsnitt(
    val tittel: String,
    val avsnitt: List<String>,
)
