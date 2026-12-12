package no.nav.tilbakekreving.brev.varselbrev

import no.nav.familie.tilbake.dokumentbestilling.felles.EksterneDataForBrevService
import no.nav.familie.tilbake.kontrakter.dokarkiv.v2.Dokument
import no.nav.familie.tilbake.kontrakter.dokarkiv.v2.Filtype
import no.nav.tilbakekreving.Klokke
import no.nav.tilbakekreving.breeeev.Brevdata
import no.nav.tilbakekreving.breeeev.VarselbrevInfo
import no.nav.tilbakekreving.breeeev.begrunnelse.Forklaringstekster
import no.nav.tilbakekreving.breeeev.begrunnelse.Forklaringstekster.OPPLYSNINGER_SOM_HAR_BETYDNING
import no.nav.tilbakekreving.breeeev.standardtekster.forhåndsvarsel.Bunntekst
import no.nav.tilbakekreving.breeeev.standardtekster.forhåndsvarsel.Bunntekst.DETTE_LEGGES_VEKT_PÅ
import no.nav.tilbakekreving.brev.entities.HovedavsnittEntity
import no.nav.tilbakekreving.brev.entities.UnderavsnittEntity
import no.nav.tilbakekreving.brev.entities.mapUnderavsnitt
import no.nav.tilbakekreving.brev.entities.tilEntity
import no.nav.tilbakekreving.brev.vedtaksbrev.BrevFormatterer
import no.nav.tilbakekreving.integrasjoner.pdfGen.PdfGenClient
import no.nav.tilbakekreving.kontrakter.bruker.Språkkode
import no.nav.tilbakekreving.kontrakter.frontend.models.AvsnittDto
import no.nav.tilbakekreving.kontrakter.frontend.models.HovedavsnittDto
import no.nav.tilbakekreving.kontrakter.frontend.models.NyVarselbrevDataDto
import no.nav.tilbakekreving.kontrakter.frontend.models.RentekstElementDto
import no.nav.tilbakekreving.kontrakter.frontend.models.SignaturDto
import no.nav.tilbakekreving.kontrakter.frontend.models.StandardtekstDto
import no.nav.tilbakekreving.kontrakter.frontend.models.VarselbrevRedigerbareDataDto
import no.nav.tilbakekreving.kontrakter.frontend.models.VarselbrevRedigerbareDataUpdateDto
import org.springframework.stereotype.Service
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID
import kotlin.collections.map

@Service
class NyVarselbrevService(
    private val varselbrevDataRepository: VarselbrevDataRepository,
    private val eksterneDataForBrevService: EksterneDataForBrevService,
    private val pdfGenClient: PdfGenClient,
) {
    fun hentVarselbrevData(behandlingId: UUID, dokumentInfo: Brevdata<VarselbrevInfo>): NyVarselbrevDataDto {
        val varselbrevInfo = dokumentInfo.data
        val hjemler = varselbrevInfo.hjemlerForTilbakekreving.takeIf { it.isNotEmpty() }

        val signatur = SignaturDto(
            enhetNavn = dokumentInfo.signatur.ansvarligEnhet,
            ansvarligSaksbehandler = eksterneDataForBrevService.hentSaksbehandlernavn(dokumentInfo.signatur.ansvarligSaksbehandlerIdent),
            besluttendeSaksbehandler = null,
        )

        val (sistOppdatert, lagredeData) = varselbrevDataRepository.hentVarselbrevData(behandlingId) ?: return NyVarselbrevDataDto(
            hovedavsnitt = HovedavsnittDto(
                tittel = varselbrevInfo.tittelForHovedavsnitt,
                forklaring = Forklaringstekster.VARSELBREV_HOVEDAVSNITT_FORKLARING,
                underavsnitt = standardHovedavsnitt(varselbrevInfo),
                hjemler = hjemler?.let { BrevFormatterer.lagForhåndsvarselHjemmelAvsnitt(it, Språkkode.NB) },
            ),
            avsnitt = detteLeggesVektPå(varselbrevInfo) + listOf(
                AvsnittDto(
                    tittel = varselbrevInfo.tittelAndreAvsnitt,
                    forklaring = OPPLYSNINGER_SOM_HAR_BETYDNING,
                    meldingerTilSaksbehandler = emptyList(),
                    id = UUID.randomUUID(),
                    underavsnitt = emptyList(),
                ),
            ),
            brevGjelder = dokumentInfo.bruker.tilBrevmottakerDto(),
            signatur = signatur,
            sendtDato = BrevFormatterer.norskDato(LocalDate.now()),
            saksnummer = varselbrevInfo.tilbakekrevingId,
            sistOppdatert = OffsetDateTime.now(),
            ytelse = varselbrevInfo.ytelse.brevmeta(),
            bunntekster = Bunntekst.STANDARD_BUNNTEKSTER.map { tilStandardtekst(it, varselbrevInfo) },
        )

        return NyVarselbrevDataDto(
            hovedavsnitt = mapHovedavsnitt(lagredeData.hovedavsnitt, varselbrevInfo),
            avsnitt = mapAvsnitt(lagredeData.avsnitt, varselbrevInfo),
            brevGjelder = dokumentInfo.bruker.tilBrevmottakerDto(),
            sendtDato = BrevFormatterer.norskDato(LocalDate.now()),
            sistOppdatert = sistOppdatert.atOffset(ZoneOffset.UTC),
            signatur = signatur,
            ytelse = varselbrevInfo.ytelse.brevmeta(),
            bunntekster = Bunntekst.STANDARD_BUNNTEKSTER.map { tilStandardtekst(it, varselbrevInfo) },
            saksnummer = varselbrevInfo.tilbakekrevingId,
        )
    }

    fun oppdaterVarselbrevData(
        behandlingId: UUID,
        data: VarselbrevRedigerbareDataUpdateDto,
        varselbrevinfo: VarselbrevInfo,
        klokke: Klokke,
    ): VarselbrevRedigerbareDataDto {
        val (sistOppdatert, oppdatertData) = varselbrevDataRepository.oppdaterVarselbrevData(
            behandlingId = behandlingId,
            data = VarselbrevDataRepository.VarselbrevEntity(
                hovedavsnitt = HovedavsnittEntity(
                    underavsnitt = data.hovedavsnitt.underavsnitt.mapNotNull(::tilEntity),
                ),
                avsnitt = data.avsnitt!!.map {
                    UnderavsnittEntity(
                        type = UnderavsnittEntity.Type.RENTEKST,
                        tittel = it.tittel,
                        tekst = null,
                        underavsnitt = it.underavsnitt.mapNotNull(::tilEntity),
                    )
                },
            ),
            klokke = klokke,
        )

        return VarselbrevRedigerbareDataDto(
            hovedavsnitt = mapHovedavsnitt(oppdatertData.hovedavsnitt, varselbrevinfo),
            avsnitt = mapAvsnitt(oppdatertData.avsnitt, varselbrevinfo),
            sistOppdatert = sistOppdatert.atOffset(ZoneOffset.UTC),
        )
    }

    private fun mapHovedavsnitt(
        data: HovedavsnittEntity,
        varselbrevInfo: VarselbrevInfo,
    ): HovedavsnittDto {
        val hjemler = varselbrevInfo.hjemlerForTilbakekreving.takeIf { it.isNotEmpty() }
        return HovedavsnittDto(
            tittel = varselbrevInfo.tittelForHovedavsnitt,
            forklaring = Forklaringstekster.VARSELBREV_HOVEDAVSNITT_FORKLARING,
            underavsnitt = data.underavsnitt.map {
                mapUnderavsnitt(it)
            } + standardHovedavsnitt(varselbrevInfo),
            hjemler = hjemler?.let { BrevFormatterer.lagForhåndsvarselHjemmelAvsnitt(it, Språkkode.NB) },
        )
    }

    private fun standardHovedavsnitt(varselbrevInfo: VarselbrevInfo) =
        Bunntekst.VARSEL_OM_TILBAKEKREVING.avsnitt(varselbrevInfo.ytelse, BrevFormatterer.norskDato(varselbrevInfo.opprinneligUttalelsesfrist)).map {
            RentekstElementDto(
                tekst = it,
            )
        }

    private fun mapAvsnitt(avsnitt: List<UnderavsnittEntity>, varselbrevinfo: VarselbrevInfo): List<AvsnittDto> =
        detteLeggesVektPå(varselbrevinfo) + avsnitt.map {
            AvsnittDto(
                tittel = it.tittel!!,
                forklaring = OPPLYSNINGER_SOM_HAR_BETYDNING,
                meldingerTilSaksbehandler = emptyList(),
                id = UUID.randomUUID(),
                underavsnitt = it.underavsnitt!!.map {
                    RentekstElementDto(
                        tekst = it.tekst!!,
                    )
                },
            )
        }

    private fun detteLeggesVektPå(varselbrevinfo: VarselbrevInfo) = listOf(
        AvsnittDto(
            tittel = DETTE_LEGGES_VEKT_PÅ.tittel,
            forklaring = "",
            meldingerTilSaksbehandler = emptyList(),
            id = UUID.randomUUID(),
            underavsnitt = DETTE_LEGGES_VEKT_PÅ.avsnitt(varselbrevinfo.ytelse, BrevFormatterer.norskDato(varselbrevinfo.opprinneligUttalelsesfrist)).map {
                RentekstElementDto(
                    tekst = it,
                )
            } + listOfNotNull(
                Bunntekst.hentRenteTekst(varselbrevinfo.ytelse)
                    ?.let(::RentekstElementDto),
                RentekstElementDto(
                    tekst = BrevFormatterer.lagForhåndsvarselHjemmelAvsnitt(varselbrevinfo.hjemlerForTilbakekreving, Språkkode.NB),
                ),
            ),
        ),
    )

    private fun tilStandardtekst(bunntekst: Bunntekst, varselbrevinfo: VarselbrevInfo) = StandardtekstDto(
        tittel = bunntekst.tittel,
        underavsnitt = bunntekst.avsnitt(varselbrevinfo.ytelse, BrevFormatterer.norskDato(varselbrevinfo.opprinneligUttalelsesfrist)).map(::RentekstElementDto),
    )

    fun lagVarselbrevDokument(brev: Brevdata<VarselbrevInfo>, behandlingId: UUID): Dokument {
        return Dokument(
            dokument = pdfGenClient.hentPdfForForhåndsvarsel(hentVarselbrevData(behandlingId, brev)),
            filtype = Filtype.PDFA,
            filnavn = "brev.pdf",
            tittel = brev.data.tittel,
            dokumenttype = null,
        )
    }
}
