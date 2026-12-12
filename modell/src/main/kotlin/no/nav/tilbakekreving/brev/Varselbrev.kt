package no.nav.tilbakekreving.brev

import no.nav.tilbakekreving.FeatureToggles
import no.nav.tilbakekreving.Klokke
import no.nav.tilbakekreving.Toggle
import no.nav.tilbakekreving.behandling.Forhåndsvarselinfo
import no.nav.tilbakekreving.breeeev.VarselbrevInfo
import no.nav.tilbakekreving.eksternfagsak.EksternFagsak
import no.nav.tilbakekreving.entities.BrevEntity
import no.nav.tilbakekreving.entities.BrevtypeEntity
import no.nav.tilbakekreving.entities.VarselbrevEntity
import no.nav.tilbakekreving.hendelse.KravgrunnlagHendelse
import no.nav.tilbakekreving.historikk.HistorikkReferanse
import no.nav.tilbakekreving.kontrakter.bruker.Språkkode
import no.nav.tilbakekreving.kontrakter.frontend.models.ForhaandsvarselInfoDto
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Period
import java.util.UUID
import kotlin.String

data class Varselbrev(
    override val id: UUID,
    override var journalpostId: String?,
    override var dokumentInfoId: String?,
    override var sendtTid: LocalDate,
    private val ansvarligSaksbehandlerIdent: String,
    private val kravgrunnlag: HistorikkReferanse<UUID, KravgrunnlagHendelse>,
    val fristForUttalelse: LocalDate,
    private var tekstFraSaksbehandler: String,
    override val opprettet: LocalDateTime,
) : Brev {
    override val type = Brevtype.VARSELBREV

    fun hentVarsletBeløp(): Long {
        return kravgrunnlag.entry.feilutbetaltBeløpForAllePerioder().toLong()
    }

    override fun brevSendt(journalpostId: String, dokumentInfoId: String) {
        this.journalpostId = journalpostId
        this.dokumentInfoId = dokumentInfoId
    }

    companion object {
        fun opprett(
            ansvarligSaksbehandlerIdent: String,
            kravgrunnlag: HistorikkReferanse<UUID, KravgrunnlagHendelse>,
            varseltekstFraSaksbehandler: String,
            features: FeatureToggles,
            klokke: Klokke,
        ): Varselbrev {
            val sendtTid = klokke.dagensDato()
            val frist = if (features[Toggle.FjernUttalelsesfrist]) {
                Period.ZERO
            } else {
                Period.ofWeeks(3)
            }
            return Varselbrev(
                id = UUID.randomUUID(),
                journalpostId = null,
                dokumentInfoId = null,
                sendtTid = sendtTid,
                ansvarligSaksbehandlerIdent = ansvarligSaksbehandlerIdent,
                kravgrunnlag = kravgrunnlag,
                fristForUttalelse = sendtTid.plus(frist),
                tekstFraSaksbehandler = varseltekstFraSaksbehandler,
                opprettet = klokke.nå(),
            )
        }
    }

    override fun tilEntity(tilbakekrevingId: String): BrevEntity {
        return BrevEntity(
            id = id,
            tilbakekrevingRef = tilbakekrevingId,
            brevtype = BrevtypeEntity.VARSELBREV,
            varselbrevEntity = VarselbrevEntity(
                id = id,
                kravgrunnlagRef = kravgrunnlag.tilEntity(),
                journalpostId = journalpostId,
                dokumentInfoId = dokumentInfoId,
                sendtTid = sendtTid,
                ansvarligSaksbehandlerIdent = ansvarligSaksbehandlerIdent,
                fristForUttalelse = fristForUttalelse,
                tekstFraSaksbehandler = tekstFraSaksbehandler,
            ),
            vedtaksbrevEntity = null,
            informasjonsbrevEntity = null,
            opprettet = opprettet,
        )
    }

    fun tilForhåndsvarselDto() = ForhaandsvarselInfoDto(
        tekstFraSaksbehandler = tekstFraSaksbehandler,
        varselbrevSendtTid = sendtTid,
    )

    fun tilVarselbrevInfo(
        forhåndsvarselinfo: Forhåndsvarselinfo,
        eksternFagsak: EksternFagsak,
        tilbakekrevingId: String,
    ) = VarselbrevInfo(
        id = id,
        tittel = "Varsel om tilbakebetaling av feilutbetalt ${eksternFagsak.ytelse.hentYtelsesnavn(Språkkode.NB)}",
        tittelForHovedavsnitt = "Nav vurderer om du må betale tilbake ${eksternFagsak.ytelse.brevmeta().ubestemtEntall}",
        tittelAndreAvsnitt = "Dette er opplysningene som har betydning for vurderingen",
        forhåndsvarselinfo = forhåndsvarselinfo,
        ytelse = eksternFagsak.ytelse,
        hjemlerForTilbakekreving = eksternFagsak.forhåndsvarselHjemlerForTilbakekreving(),
        varsletDato = sendtTid,
        opprinneligUttalelsesfrist = fristForUttalelse,
        tekstFraSaksbehandler = tekstFraSaksbehandler,
        tilbakekrevingId = tilbakekrevingId,
    )
}
