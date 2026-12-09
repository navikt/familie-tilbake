package no.nav.tilbakekreving.brev.vedtaksbrev

import no.nav.familie.tilbake.dokumentbestilling.felles.EksterneDataForBrevService
import no.nav.familie.tilbake.kontrakter.dokarkiv.v2.Dokument
import no.nav.familie.tilbake.kontrakter.dokarkiv.v2.Filtype
import no.nav.familie.tilbake.log.SecureLog
import no.nav.familie.tilbake.log.TracedLogger
import no.nav.tilbakekreving.Klokke
import no.nav.tilbakekreving.breeeev.BegrunnetPeriode
import no.nav.tilbakekreving.breeeev.Brevdata
import no.nav.tilbakekreving.breeeev.VedtaksbrevInfo
import no.nav.tilbakekreving.breeeev.begrunnelse.Forklaringstekster
import no.nav.tilbakekreving.breeeev.begrunnelse.MeldingTilSaksbehandler
import no.nav.tilbakekreving.breeeev.begrunnelse.MeldingTilSaksbehandler.Companion.forPeriodeavsnitt
import no.nav.tilbakekreving.breeeev.begrunnelse.VilkårsvurderingBegrunnelse
import no.nav.tilbakekreving.breeeev.standardtekster.Bunntekst
import no.nav.tilbakekreving.brev.vedtaksbrev.BrevFormatterer.tilDto
import no.nav.tilbakekreving.integrasjoner.pdfGen.PdfGenClient
import no.nav.tilbakekreving.kontrakter.bruker.Språkkode
import no.nav.tilbakekreving.kontrakter.frontend.models.AvsnittDto
import no.nav.tilbakekreving.kontrakter.frontend.models.BeregningsresultatsperiodeDto
import no.nav.tilbakekreving.kontrakter.frontend.models.HovedavsnittDto
import no.nav.tilbakekreving.kontrakter.frontend.models.OppsummeringsdataDto
import no.nav.tilbakekreving.kontrakter.frontend.models.OppsummertPeriodeDto
import no.nav.tilbakekreving.kontrakter.frontend.models.PakrevdBegrunnelseDto
import no.nav.tilbakekreving.kontrakter.frontend.models.PakrevdBegrunnelseUpdateItemDto
import no.nav.tilbakekreving.kontrakter.frontend.models.RentekstElementDto
import no.nav.tilbakekreving.kontrakter.frontend.models.RotElementDto
import no.nav.tilbakekreving.kontrakter.frontend.models.RotElementUpdateItemDto
import no.nav.tilbakekreving.kontrakter.frontend.models.SignaturDto
import no.nav.tilbakekreving.kontrakter.frontend.models.StandardtekstDto
import no.nav.tilbakekreving.kontrakter.frontend.models.UnderavsnittElementDto
import no.nav.tilbakekreving.kontrakter.frontend.models.VedtaksbrevDataDto
import no.nav.tilbakekreving.kontrakter.frontend.models.VedtaksbrevRedigerbareDataDto
import no.nav.tilbakekreving.kontrakter.frontend.models.VedtaksbrevRedigerbareDataUpdateDto
import no.nav.tilbakekreving.saksbehandler.Behandler
import org.springframework.stereotype.Service
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID

@Service
class NyVedtaksbrevService(
    private val vedtaksbrevDataRepository: VedtaksbrevDataRepository,
    private val eksterneDataForBrevService: EksterneDataForBrevService,
    private val pdfGenClient: PdfGenClient,
) {
    private val log = TracedLogger.getLogger<NyVedtaksbrevService>()

    fun hentVedtaksbrevData(behandlingId: UUID, dokumentInfo: Brevdata<VedtaksbrevInfo>, beslutter: Behandler): VedtaksbrevDataDto {
        val vedtaksbrevInfo = dokumentInfo.data
        val beslutter = beslutter.takeIf { it.ident != dokumentInfo.signatur.ansvarligSaksbehandlerIdent }

        val signatur = SignaturDto(
            enhetNavn = dokumentInfo.signatur.ansvarligEnhet,
            ansvarligSaksbehandler = eksterneDataForBrevService.hentSaksbehandlernavn(dokumentInfo.signatur.ansvarligSaksbehandlerIdent),
            besluttendeSaksbehandler = beslutter?.let { eksterneDataForBrevService.hentSaksbehandlernavn(it.ident) },
        )

        val (sistOppdatert, lagredeData) = vedtaksbrevDataRepository.hentVedtaksbrevData(behandlingId) ?: return VedtaksbrevDataDto(
            hovedavsnitt = HovedavsnittDto(
                tittel = vedtaksbrevInfo.tittelForHovedavsnitt,
                forklaring = vedtaksbrevInfo.forklaringstekst,
                underavsnitt = listOf(RentekstElementDto("")),
                hjemler = vedtaksbrevInfo.hjemlerForTilbakekreving?.let { BrevFormatterer.lagVedtakHjemmelAvsnitt(it, Språkkode.NB) },
            ),
            avsnitt = vedtaksbrevInfo.perioder?.map {
                BrevFormatterer.lagAvsnitt(
                    periode = it,
                    flerePerioder = vedtaksbrevInfo.perioder!!.size > 1,
                )
            },
            sistOppdatert = OffsetDateTime.now(),
            brevGjelder = dokumentInfo.bruker.tilBrevmottakerDto(),
            sendtDato = BrevFormatterer.norskDato(LocalDate.now()),
            ytelse = vedtaksbrevInfo.ytelse,
            bunntekster = vedtaksbrevInfo.bunntekster.map(::tilStandardtekst),
            signatur = signatur,
            saksnummer = vedtaksbrevInfo.tilbakekrevingId,
            oppsummeringstabell = vedtaksbrevInfo.beregningsresultat?.let { oppsummeringstabell(vedtaksbrevInfo.beregnerSkatt, it) },
        )

        val lagredeIder = lagredeData.avsnitt.map { it.id }
        val behandlingIder = vedtaksbrevInfo.perioder?.map {
            it.id
        }
        if (lagredeIder != behandlingIder) {
            log.medContext(SecureLog.Context.medBehandling(null, behandlingId.toString())) {
                info("Behandling krever avsnitt for {}, det finnes lagrede avsnitt for {}", behandlingId, lagredeIder)
            }
        }

        return VedtaksbrevDataDto(
            hovedavsnitt = mapHovedavsnitt(lagredeData.hovedavsnitt, vedtaksbrevInfo),
            avsnitt = vedtaksbrevInfo.perioder?.map { mapAvsnitt(it, lagredeData.avsnitt) },
            brevGjelder = dokumentInfo.bruker.tilBrevmottakerDto(),
            ytelse = vedtaksbrevInfo.ytelse,
            sendtDato = BrevFormatterer.norskDato(LocalDate.now()),
            sistOppdatert = sistOppdatert.atOffset(ZoneOffset.UTC),
            bunntekster = vedtaksbrevInfo.bunntekster.map(::tilStandardtekst),
            signatur = signatur,
            saksnummer = vedtaksbrevInfo.tilbakekrevingId,
            oppsummeringstabell = vedtaksbrevInfo.beregningsresultat?.let { oppsummeringstabell(vedtaksbrevInfo.beregnerSkatt, it) },
        )
    }

    private fun oppsummeringstabell(beregnerSkatt: Boolean, beregningsresultat: List<BeregningsresultatsperiodeDto>): OppsummeringsdataDto {
        return OppsummeringsdataDto(
            beregnerSkatt = beregnerSkatt,
            perioder = mapOppsummeringsperioder(beregningsresultat),
            sumFeilutbetaltBeløp = BrevFormatterer.beløpString(beregningsresultat.sumOf { it.feilutbetaltBeløp }),
            sumTilbakekrevesBeløpEtterSkatt = BrevFormatterer.beløpString(beregningsresultat.sumOf { it.tilbakekrevingsbeløp }),
        )
    }

    private fun mapOppsummeringsperioder(beregningsresultat: List<BeregningsresultatsperiodeDto>): List<OppsummertPeriodeDto> {
        return beregningsresultat.map {
            OppsummertPeriodeDto(
                fom = BrevFormatterer.norskNumeriskDato(it.fom),
                tom = BrevFormatterer.norskNumeriskDato(it.tom),
                feilutbetaltBeløp = BrevFormatterer.beløpString(it.feilutbetaltBeløp),
                redusertBeløp = beløpMedFortegn(it.reduksjon ?: 0, "-"),
                rentebeløp = beløpMedFortegn(it.rentebeløp, "+"),
                skatt = beløpMedFortegn(it.skattebeløp, "-"),
                tilbakekrevingsbeløp = BrevFormatterer.beløpString(it.tilbakekrevingsbeløp),
                tilbakekrevesBeløpEtterSkatt = BrevFormatterer.beløpString(it.tilbakekrevingsbeløp),
            )
        }
    }

    private fun beløpMedFortegn(beløp: Int, fortegn: String): String {
        val formatertBeløp = BrevFormatterer.beløpString(beløp)
        return if (beløp > 0) "$fortegn$formatertBeløp" else formatertBeløp
    }

    fun oppdaterVedtaksbrevData(
        behandlingId: UUID,
        data: VedtaksbrevRedigerbareDataUpdateDto,
        info: VedtaksbrevInfo,
        klokke: Klokke,
    ): VedtaksbrevRedigerbareDataDto {
        val (sistOppdatert, data) = vedtaksbrevDataRepository.oppdaterVedtaksbrevData(
            behandlingId,
            VedtaksbrevDataRepository.VedtaksbrevEntity(
                hovedavsnitt = VedtaksbrevDataRepository.HovedavsnittEntity(
                    underavsnitt = data.hovedavsnitt.underavsnitt.mapNotNull(::tilEntity),
                ),
                avsnitt = data.avsnitt.orEmpty().map {
                    VedtaksbrevDataRepository.PeriodeavsnittEntity(
                        id = it.id,
                        underavsnitt = it.underavsnitt.mapNotNull(::tilEntity),
                        påkrevdBegrunnelser = it.underavsnitt.mapNotNull(::tilPåkrevdBegrunnelseEntities),
                    )
                },
            ),
            klokke,
        )
        return VedtaksbrevRedigerbareDataDto(
            hovedavsnitt = mapHovedavsnitt(data.hovedavsnitt, info),
            avsnitt = info.perioder?.map { mapAvsnitt(it, data.avsnitt) },
            sistOppdatert = sistOppdatert.atOffset(ZoneOffset.UTC),
        )
    }

    fun mapHovedavsnitt(
        data: VedtaksbrevDataRepository.HovedavsnittEntity,
        info: VedtaksbrevInfo,
    ): HovedavsnittDto {
        return HovedavsnittDto(
            tittel = info.tittelForHovedavsnitt,
            forklaring = Forklaringstekster.HOVEDAVSNITT,
            underavsnitt = data.underavsnitt.map {
                mapUnderavsnitt(it)
            },
            hjemler = info.hjemlerForTilbakekreving?.let { BrevFormatterer.lagVedtakHjemmelAvsnitt(it, Språkkode.NB) },
        )
    }

    fun mapAvsnitt(
        periode: BegrunnetPeriode,
        avsnitt: List<VedtaksbrevDataRepository.PeriodeavsnittEntity>,
    ): AvsnittDto {
        val lagretAvsnitt = avsnitt
            .firstOrNull { lagretAvsnitt -> lagretAvsnitt.id == periode.id }
            ?: return BrevFormatterer.lagAvsnitt(periode, flerePerioder = avsnitt.size > 1)
        return AvsnittDto(
            forklaring = Forklaringstekster.PERIODE_AVSNITT,
            id = lagretAvsnitt.id,
            meldingerTilSaksbehandler = periode.meldingerTilSaksbehandler
                .forPeriodeavsnitt()
                .map { it.melding },
            tittel = BrevFormatterer.lagPeriodeavsnittTittel(periode.periode, flerePerioder = avsnitt.size > 1),
            underavsnitt = lagretAvsnitt.underavsnitt.rentekst() + periode.påkrevdeVurderinger.map { påkrevd ->
                lagretAvsnitt.påkrevdBegrunnelser
                    .singleOrNull { it.type == påkrevd.name }
                    ?.let { mapPåkrevdBegrunnelse(it, periode.meldingerTilSaksbehandler.toList()) }
                    ?: påkrevd.tilDto(periode.meldingerTilSaksbehandler.toList())
            },
        )
    }

    fun List<VedtaksbrevDataRepository.UnderavsnittEntity>.rentekst(): List<RotElementDto> {
        return filter { it.type == VedtaksbrevDataRepository.UnderavsnittEntity.Type.RENTEKST }
            .map(::mapUnderavsnitt)
    }

    fun mapPåkrevdBegrunnelse(
        entity: VedtaksbrevDataRepository.PåkrevdBegrunnelse,
        meldingerTilSaksbehandler: List<MeldingTilSaksbehandler>,
    ): PakrevdBegrunnelseDto {
        return VilkårsvurderingBegrunnelse.valueOf(entity.type)
            .tilDto(meldingerTilSaksbehandler, entity.underavsnitt.map { RentekstElementDto(it) })
    }

    fun mapUnderavsnitt(
        avsnitt: VedtaksbrevDataRepository.UnderavsnittEntity,
    ): RotElementDto {
        return when (avsnitt.type) {
            VedtaksbrevDataRepository.UnderavsnittEntity.Type.RENTEKST -> RentekstElementDto(
                tekst = avsnitt.tekst!!,
            )

            VedtaksbrevDataRepository.UnderavsnittEntity.Type.UNDERAVSNITT -> UnderavsnittElementDto(
                tittel = avsnitt.tittel!!,
                underavsnitt = avsnitt.underavsnitt!!.map { RentekstElementDto(it.tekst!!) },
            )
        }
    }

    fun lagVedtaksbrevDokument(brev: Brevdata<VedtaksbrevInfo>, behandlingId: UUID): Dokument {
        return Dokument(
            dokument = pdfGenClient.hentPdfForVedtak(hentVedtaksbrevData(behandlingId, brev, brev.data.beslutter)),
            filtype = Filtype.PDFA,
            filnavn = "vedtak.pdf",
            tittel = brev.data.tittel,
            dokumenttype = null,
        )
    }

    private fun tilEntity(dto: RotElementUpdateItemDto): VedtaksbrevDataRepository.UnderavsnittEntity? {
        return when (dto) {
            is RentekstElementDto -> VedtaksbrevDataRepository.UnderavsnittEntity(
                type = VedtaksbrevDataRepository.UnderavsnittEntity.Type.RENTEKST,
                tittel = null,
                tekst = dto.tekst,
                underavsnitt = null,
            )

            is UnderavsnittElementDto -> VedtaksbrevDataRepository.UnderavsnittEntity(
                type = VedtaksbrevDataRepository.UnderavsnittEntity.Type.UNDERAVSNITT,
                tittel = dto.tittel,
                tekst = null,
                underavsnitt = dto.underavsnitt.mapNotNull(::tilEntity),
            )

            is PakrevdBegrunnelseDto, is PakrevdBegrunnelseUpdateItemDto -> null
        }
    }

    fun tilPåkrevdBegrunnelseEntities(dto: RotElementUpdateItemDto) = when (dto) {
        is PakrevdBegrunnelseUpdateItemDto -> VedtaksbrevDataRepository.PåkrevdBegrunnelse(
            dto.begrunnelseType,
            dto.underavsnitt.map { it.tekst },
        )
        else -> null
    }

    fun tilStandardtekst(bunntekst: Bunntekst) = StandardtekstDto(
        tittel = bunntekst.tittel,
        underavsnitt = bunntekst.avsnitt.map(::RentekstElementDto),
    )
}
