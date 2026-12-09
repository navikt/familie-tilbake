package no.nav.tilbakekreving.brev.varselbrev

import no.nav.familie.tilbake.dokumentbestilling.felles.EksterneDataForBrevService
import no.nav.familie.tilbake.dokumentbestilling.felles.pdf.PdfBrevService
import no.nav.familie.tilbake.dokumentbestilling.varsel.VarselbrevUtil
import no.nav.familie.tilbake.dokumentbestilling.varsel.VarselbrevUtil.Companion.TITTEL_VARSEL_TILBAKEBETALING
import no.nav.familie.tilbake.kontrakter.dokarkiv.v2.Dokument
import no.nav.familie.tilbake.kontrakter.dokarkiv.v2.Filtype
import no.nav.familie.tilbake.log.SecureLog
import no.nav.familie.tilbake.log.TracedLogger
import no.nav.tilbakekreving.FeatureToggles
import no.nav.tilbakekreving.LesContext
import no.nav.tilbakekreving.SideeffektContext
import no.nav.tilbakekreving.SystemKlokke
import no.nav.tilbakekreving.Tilbakekreving
import no.nav.tilbakekreving.Toggle
import no.nav.tilbakekreving.api.v1.dto.BestillBrevDto
import no.nav.tilbakekreving.behandling.UttalelseInfo
import no.nav.tilbakekreving.behandling.UttalelseVurdering
import no.nav.tilbakekreving.breeeev.Brevdata
import no.nav.tilbakekreving.breeeev.standardtekster.forhåndsvarsel.ForhåndsvarselTekster
import no.nav.tilbakekreving.brev.VarselbrevInfo
import no.nav.tilbakekreving.brev.vedtaksbrev.BrevFormatterer
import no.nav.tilbakekreving.fagsystem.Ytelse
import no.nav.tilbakekreving.feil.ModellFeil
import no.nav.tilbakekreving.integrasjoner.pdfGen.PdfGenClient
import no.nav.tilbakekreving.kontrakter.bruker.Språkkode
import no.nav.tilbakekreving.kontrakter.frontend.models.BrukeruttalelseDto
import no.nav.tilbakekreving.kontrakter.frontend.models.HovedavsnittVarselbrevDto
import no.nav.tilbakekreving.kontrakter.frontend.models.IngenUttalelseDto
import no.nav.tilbakekreving.kontrakter.frontend.models.RentekstElementDto
import no.nav.tilbakekreving.kontrakter.frontend.models.SectionDto
import no.nav.tilbakekreving.kontrakter.frontend.models.SignaturDto
import no.nav.tilbakekreving.kontrakter.frontend.models.UnderavsnittElementDto
import no.nav.tilbakekreving.kontrakter.frontend.models.UttalelseVurderingDto
import no.nav.tilbakekreving.kontrakter.frontend.models.VarselbrevDataDto
import no.nav.tilbakekreving.kontrakter.frontend.models.VarselbrevTekstDto
import no.nav.tilbakekreving.pdf.Dokumentvariant
import no.nav.tilbakekreving.pdf.PdfGenerator
import no.nav.tilbakekreving.pdf.dokumentbestilling.felles.Adresseinfo
import no.nav.tilbakekreving.pdf.dokumentbestilling.felles.Brevmetadata
import no.nav.tilbakekreving.pdf.dokumentbestilling.felles.Brevmottager
import no.nav.tilbakekreving.pdf.dokumentbestilling.felles.header.TekstformatererHeader
import no.nav.tilbakekreving.pdf.dokumentbestilling.felles.pdf.DokprodTilHtml
import no.nav.tilbakekreving.pdf.dokumentbestilling.varsel.TekstformatererVarselbrev
import no.nav.tilbakekreving.pdf.dokumentbestilling.varsel.handlebars.dto.Varselbrevsdokument
import org.springframework.stereotype.Service
import java.util.UUID
import no.nav.tilbakekreving.pdf.dokumentbestilling.felles.pdf.Brevdata as PdfBrevdata

@Service
class ForhåndsvarselService(
    private val pdfBrevService: PdfBrevService,
    private val varselbrevUtil: VarselbrevUtil,
    private val eksterneDataForBrevService: EksterneDataForBrevService,
    private val pdfGenClient: PdfGenClient,
    private val pdfFactory: () -> PdfGenerator = { PdfGenerator() },
) {
    private val logger = TracedLogger.getLogger<ForhåndsvarselService>()

    fun hentVarselbrevTekster(context: LesContext, behandlingId: UUID, tilbakekreving: Tilbakekreving): Varselbrevtekst {
        val varselbrevInfo = tilbakekreving.hentVarselbrevForhåndsvisning(behandlingId, context)
        val brevmetadata = opprettMetadata(varselbrevInfo)
        val overskrift = TekstformatererVarselbrev.lagVarselbrevsoverskrift(brevmetadata, false)
        val brevbody = TekstformatererVarselbrev.lagFritekst(opprettVarselbrevsdokument(varselbrevInfo, brevmetadata), false)

        val varselbrevAvsnitter = VarselbrevParser.parse(brevbody)
        val varselbrevtekst = Varselbrevtekst(overskrift = overskrift, avsnitter = varselbrevAvsnitter)
        return varselbrevtekst
    }

    fun forhåndsvisVarselbrev(
        context: LesContext,
        tilbakekreving: Tilbakekreving,
        bestillBrevDto: BestillBrevDto,
    ): ByteArray {
        val varselbrevInfo = tilbakekreving.hentVarselbrevForhåndsvisning(bestillBrevDto.behandlingId, context)
        val varselbrevsdokument = opprettVarselbrevsdokument(
            varselbrevInfo = varselbrevInfo,
            brevmetadata = opprettMetadata(varselbrevInfo),
        ).copy(varseltekstFraSaksbehandler = bestillBrevDto.fritekst)

        return pdfBrevService.genererForhåndsvisning(
            PdfBrevdata(
                mottager = Brevmottager.BRUKER,
                overskrift = TekstformatererVarselbrev.lagVarselbrevsoverskrift(varselbrevsdokument.brevmetadata, false),
                brevtekst = TekstformatererVarselbrev.lagFritekst(varselbrevsdokument, false),
                metadata = varselbrevsdokument.brevmetadata,
                vedleggHtml = hentVedlegg(varselbrevsdokument, varselbrevInfo.fagsakId, SecureLog.Context.fra(tilbakekreving)),
            ),
        )
    }

    fun nyLagreUttalelse(behandlingId: UUID, tilbakekreving: Tilbakekreving, uttalelseDto: UttalelseVurderingDto, sideeffektContext: SideeffektContext) {
        when (uttalelseDto) {
            is BrukeruttalelseDto -> {
                tilbakekreving.gjørSaksbehandling(behandlingId, sideeffektContext) {
                    lagreUttalelse(
                        uttalelseVurdering = UttalelseVurdering.JA,
                        uttalelseInfo = UttalelseInfo(
                            id = UUID.randomUUID(),
                            uttalelsesdato = requireNotNull(uttalelseDto.uttalelsesdato) { "Det kreves uttalelsesdato når brukeren har uttalet seg. uttalelsesdato var null" },
                            hvorBrukerenUttalteSeg = requireNotNull(uttalelseDto.hvorBrukerenUttalteSeg) {
                                "Det kreves hvorBrukerenUttalteSeg når brukeren har uttalet seg. hvorBrukerenUttalteSeg var null"
                            },
                            uttalelseBeskrivelse = requireNotNull(uttalelseDto.beskrivelse) {
                                "Det kreves beskrivelse når brukeren har uttalet seg. beskrivelse var null"
                            },
                        ),
                        kommentar = null,
                    )
                }
            }

            is IngenUttalelseDto -> {
                tilbakekreving.gjørSaksbehandling(behandlingId, sideeffektContext) {
                    lagreUttalelse(
                        uttalelseVurdering = UttalelseVurdering.NEI,
                        uttalelseInfo = null,
                        kommentar = requireNotNull(uttalelseDto.kommentar) {
                            "Det kreves kommentar/beskrivelse når brukeren ikke uttalte seg. beskrivelse var null"
                        },
                    )
                }
            }

            else -> throw ModellFeil.UgyldigOperasjonException(
                melding = "Kan ikke lagre vurdering av type ${uttalelseDto::class.simpleName}",
                sporing = tilbakekreving.sporingsinformasjon(),
            )
        }
    }

    private fun opprettMetadata(
        varselbrevInfo: Brevdata<VarselbrevInfo>,
    ): Brevmetadata {
        return Brevmetadata(
            sakspartId = varselbrevInfo.bruker.ident,
            sakspartsnavn = varselbrevInfo.bruker.navn,
            mottageradresse = Adresseinfo(varselbrevInfo.bruker.ident, varselbrevInfo.bruker.navn),
            behandlendeEnhetsNavn = varselbrevInfo.signatur.ansvarligEnhet,
            ansvarligSaksbehandler = eksterneDataForBrevService.hentSaksbehandlernavn(varselbrevInfo.signatur.ansvarligSaksbehandlerIdent),
            saksnummer = varselbrevInfo.fagsakId,
            språkkode = varselbrevInfo.bruker.språkkode,
            ytelsestype = varselbrevInfo.ytelse.tilYtelseDTO(),
            gjelderDødsfall = varselbrevInfo.bruker.dødsdato != null,
        )
    }

    private fun opprettVarselbrevsdokument(varselbrevInfo: Brevdata<VarselbrevInfo>, brevmetadata: Brevmetadata): Varselbrevsdokument {
        return Varselbrevsdokument(
            brevmetadata = brevmetadata,
            beløp = varselbrevInfo.data.forhåndsvarselinfo.beløp,
            revurderingsvedtaksdato = varselbrevInfo.data.forhåndsvarselinfo.revurderingsvedtaksdato,
            fristdatoForTilbakemelding = varselbrevInfo.data.opprinneligUttalelsesfrist,
            feilutbetaltePerioder = varselbrevInfo.data.forhåndsvarselinfo.feilutbetaltePerioder,
            varsletBeløp = varselbrevInfo.data.forhåndsvarselinfo.beløp,
            varsletDato = varselbrevInfo.data.varsletDato,
            hjemlerForTilbakekreving = BrevFormatterer.lagForhåndsvarselHjemmelAvsnitt(varselbrevInfo.data.hjemlerForTilbakekreving, Språkkode.NB),
            nyModell = true,
        )
    }

    fun lagForhåndsvarselDokument(
        brev: Brevdata<VarselbrevInfo>,
        logContext: SecureLog.Context,
        features: FeatureToggles,
    ): Dokument {
        val brevdata = hentBrevdata(brev, logContext)
        return Dokument(
            dokument = if (features[Toggle.ForhandsvarselTypst]) {
                pdfGenClient.hentPdfForForhåndsvarsel(
                    VarselbrevDataDto(
                        hovedavsnitt = HovedavsnittVarselbrevDto(
                            tittel = BrevFormatterer.lagForhåndsvarselOverskrift(brev.ytelse),
                            innhold = BrevFormatterer.forhåndsvarselInnledning(
                                beløp = brev.data.forhåndsvarselinfo.beløp.toString(),
                                periode = brev.data.forhåndsvarselinfo.feilutbetaltePerioder.first(),
                                frist = brev.data.opprinneligUttalelsesfrist,
                                ytelse = brev.ytelse,
                            ),
                        ),
                        underavsnitt = ForhåndsvarselTekster.STANDARD_BUNNTEKSTER.map {
                            UnderavsnittElementDto(it.tittel, it.avsnitt(brev.ytelse).map { underavsnitt -> RentekstElementDto(underavsnitt) })
                        },
                        brevGjelder = brev.bruker.tilBrevmottakerDto(),
                        signatur = SignaturDto(
                            enhetNavn = brev.signatur.ansvarligEnhet,
                            ansvarligSaksbehandler = eksterneDataForBrevService.hentSaksbehandlernavn(brev.signatur.ansvarligSaksbehandlerIdent),
                            besluttendeSaksbehandler = null,
                        ),
                        sendtDato = SystemKlokke.dagensDato(),
                        saksnummer = brev.tilbakekrevingId,
                    ),
                )
            } else {
                hentPdf(brevdata, logContext)
            },
            filtype = Filtype.PDFA,
            filnavn = "brev.pdf",
            tittel = brevdata.tittel,
            dokumenttype = null,
        )
    }

    private fun hentBrevdata(
        brev: Brevdata<VarselbrevInfo>,
        logContext: SecureLog.Context,
    ): PdfBrevdata {
        val data = brev.data
        val brevmetadata = hentBrevMetadata(brev)
        val varselbrevsdokument = Varselbrevsdokument(
            brevmetadata = brevmetadata,
            beløp = data.forhåndsvarselinfo.beløp,
            revurderingsvedtaksdato = data.forhåndsvarselinfo.revurderingsvedtaksdato,
            fristdatoForTilbakemelding = data.opprinneligUttalelsesfrist,
            varseltekstFraSaksbehandler = data.tekstFraSaksbehandler,
            feilutbetaltePerioder = data.forhåndsvarselinfo.feilutbetaltePerioder,
            hjemlerForTilbakekreving = BrevFormatterer.lagForhåndsvarselHjemmelAvsnitt(data.hjemlerForTilbakekreving, Språkkode.NB),
            nyModell = true,
        )

        return PdfBrevdata(
            mottager = Brevmottager.BRUKER,
            metadata = brevmetadata,
            tittel = brevmetadata.tittel,
            overskrift = TekstformatererVarselbrev.lagVarselbrevsoverskrift(brevmetadata, false),
            brevtekst = TekstformatererVarselbrev.lagFritekst(varselbrevsdokument, false),
            vedleggHtml = hentVedlegg(varselbrevsdokument, brev.fagsakId, logContext),
        )
    }

    private fun hentBrevMetadata(brev: Brevdata<*>): Brevmetadata {
        return Brevmetadata(
            sakspartId = brev.bruker.ident,
            sakspartsnavn = brev.bruker.navn,
            tittel = hentVarselbrevTittel(brev.ytelse),
            mottageradresse = Adresseinfo(brev.bruker.ident, brev.bruker.navn),
            behandlendeEnhetsNavn = brev.signatur.ansvarligEnhet,
            ansvarligSaksbehandler = eksterneDataForBrevService.hentSaksbehandlernavn(brev.signatur.ansvarligSaksbehandlerIdent),
            saksnummer = brev.fagsakId,
            språkkode = brev.bruker.språkkode,
            ytelsestype = brev.ytelse.tilYtelseDTO(),
            gjelderDødsfall = brev.bruker.dødsdato != null,
            institusjon = null, // Todo når vi skal håndtere institusjon
        )
    }

    private fun hentVedlegg(
        varselbrevsdokument: Varselbrevsdokument,
        eksternFagsakId: String,
        logContext: SecureLog.Context,
    ): String {
        return varselbrevUtil.lagVedlegg(
            varselbrevsdokument,
            eksternFagsakId,
            varselbrevsdokument.beløp,
            logContext,
        )
    }

    private fun hentPdf(brevdata: PdfBrevdata, logContext: SecureLog.Context): ByteArray {
        val pdfGenerator = pdfFactory()
        val html = lagHtml(brevdata)
        try {
            return pdfGenerator.genererPDFMedLogo(
                html = html,
                dokumentvariant = Dokumentvariant.ENDELIG,
                dokumenttittel = brevdata.overskrift,
            )
        } catch (e: Exception) {
            logger.medContext(logContext) {
                info("Feil ved generering av brev: brevData=$brevdata, html=$html", e)
            }
            throw e
        }
    }

    private fun lagHtml(data: PdfBrevdata): String {
        val header = TekstformatererHeader.lagHeader(
            brevmetadata = data.metadata,
            overskrift = data.overskrift,
        )
        val innholdHtml = DokprodTilHtml.dokprodInnholdTilHtml(data.brevtekst)
        return header + innholdHtml + data.vedleggHtml
    }

    private fun hentVarselbrevTittel(ytelse: Ytelse): String {
        return "$TITTEL_VARSEL_TILBAKEBETALING ${ytelse.hentYtelsesnavn(Språkkode.NB)}"
    }

    fun hentForhåndsvarselTekster(
        tilbakekreving: Tilbakekreving,
        lesContext: LesContext,
        behandlingId: UUID,
    ): VarselbrevTekstDto {
        val varselbrevInfo = tilbakekreving.hentVarselbrevForhåndsvisning(behandlingId, lesContext)
        val ytelse = tilbakekreving.eksternFagsak.hentYtelse()
        val innledning = BrevFormatterer.forhåndsvarselInnledning(
            beløp = varselbrevInfo.data.forhåndsvarselinfo.beløp.toString(),
            periode = varselbrevInfo.data.forhåndsvarselinfo.feilutbetaltePerioder.first(),
            frist = varselbrevInfo.data.opprinneligUttalelsesfrist,
            ytelse = ytelse,
        )
        return VarselbrevTekstDto(
            overskrift = BrevFormatterer.lagForhåndsvarselOverskrift(ytelse),
            avsnitter = listOf(SectionDto("", innledning)) +
                ForhåndsvarselTekster.STANDARD_BUNNTEKSTER.map {
                    SectionDto(it.tittel, it.avsnitt(ytelse).toList())
                },
        )
    }
}
