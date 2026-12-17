package no.nav.tilbakekreving.api

import jakarta.validation.Valid
import no.nav.familie.tilbake.common.ContextService
import no.nav.familie.tilbake.log.SecureLog
import no.nav.familie.tilbake.sikkerhet.ValideringContext
import no.nav.security.token.support.core.api.ProtectedWithClaims
import no.nav.tilbakekreving.SystemKlokke
import no.nav.tilbakekreving.TilbakekrevingService
import no.nav.tilbakekreving.UtenforScope
import no.nav.tilbakekreving.behandling.BegrunnelseForUnntak
import no.nav.tilbakekreving.behandling.TilbakekrevingRevurderingsårsak
import no.nav.tilbakekreving.behandling.VedtakOmgjortAv
import no.nav.tilbakekreving.breeeev.mottaker.BrevmottakereForDistribusjon
import no.nav.tilbakekreving.brev.varselbrev.ForhåndsvarselService
import no.nav.tilbakekreving.brev.vedtaksbrev.NyVedtaksbrevService
import no.nav.tilbakekreving.config.ApplicationProperties
import no.nav.tilbakekreving.dokumentHåndtering.saf.SafService
import no.nav.tilbakekreving.feil.ModellFeil
import no.nav.tilbakekreving.feil.Sporing
import no.nav.tilbakekreving.kontrakter.frontend.apis.BehandlingApi
import no.nav.tilbakekreving.kontrakter.frontend.models.BeregningsresultatDto
import no.nav.tilbakekreving.kontrakter.frontend.models.DokumentInfoDto
import no.nav.tilbakekreving.kontrakter.frontend.models.DokumentTypeDto
import no.nav.tilbakekreving.kontrakter.frontend.models.EtterKlageDto
import no.nav.tilbakekreving.kontrakter.frontend.models.FaktaOmFeilutbetalingDto
import no.nav.tilbakekreving.kontrakter.frontend.models.FeilutbetaltBelopEndretDto
import no.nav.tilbakekreving.kontrakter.frontend.models.ForeldelseDto
import no.nav.tilbakekreving.kontrakter.frontend.models.ForeslaVedtakDto
import no.nav.tilbakekreving.kontrakter.frontend.models.ForhaandsvarselResponseDto
import no.nav.tilbakekreving.kontrakter.frontend.models.HendelseDto
import no.nav.tilbakekreving.kontrakter.frontend.models.LogginnslagDto
import no.nav.tilbakekreving.kontrakter.frontend.models.OppdaterFaktaOmFeilutbetalingDto
import no.nav.tilbakekreving.kontrakter.frontend.models.OpprettRevurderingResponseDto
import no.nav.tilbakekreving.kontrakter.frontend.models.PeriodeInfoDto
import no.nav.tilbakekreving.kontrakter.frontend.models.RevurderingsinstansDto
import no.nav.tilbakekreving.kontrakter.frontend.models.SammenslaaingDto
import no.nav.tilbakekreving.kontrakter.frontend.models.SendForhaandsvarselDto
import no.nav.tilbakekreving.kontrakter.frontend.models.SplittPeriodeDto
import no.nav.tilbakekreving.kontrakter.frontend.models.TilbakekrevingRevurderingDto
import no.nav.tilbakekreving.kontrakter.frontend.models.TilbakekrevingRevurderingsarsakDto
import no.nav.tilbakekreving.kontrakter.frontend.models.UnntakDto
import no.nav.tilbakekreving.kontrakter.frontend.models.UpdateUttalelsesfristDto
import no.nav.tilbakekreving.kontrakter.frontend.models.UtenKlageDto
import no.nav.tilbakekreving.kontrakter.frontend.models.UttalelseVurderingDto
import no.nav.tilbakekreving.kontrakter.frontend.models.UttalelsesfristDto
import no.nav.tilbakekreving.kontrakter.frontend.models.VarselbrevTekstDto
import no.nav.tilbakekreving.kontrakter.frontend.models.VarslingsunntakDto
import no.nav.tilbakekreving.kontrakter.frontend.models.VedtaksbrevDataDto
import no.nav.tilbakekreving.kontrakter.frontend.models.VedtaksbrevRedigerbareDataDto
import no.nav.tilbakekreving.kontrakter.frontend.models.VedtaksbrevRedigerbareDataUpdateDto
import no.nav.tilbakekreving.kontrakter.frontend.models.VilkaarDto
import no.nav.tilbakekreving.kontrakter.frontend.models.VilkaarsvurderingDto
import no.nav.tilbakekreving.mapper.ForårsaketAvBrukerMapper
import no.nav.tilbakekreving.repository.TilbakekrevingFilter
import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Component
import org.springframework.validation.annotation.Validated
import java.util.UUID

@Component
@ProtectedWithClaims(issuer = "azuread")
class BehandlingApiController(
    private val tilbakekrevingService: TilbakekrevingService,
    private val nyVedtaksbrevService: NyVedtaksbrevService,
    private val forhåndsvarselService: ForhåndsvarselService,
    private val safService: SafService,
    private val applicationProperties: ApplicationProperties,
) : BehandlingApi {
    override fun behandlingFakta(behandlingId: String): ResponseEntity<FaktaOmFeilutbetalingDto> {
        val tilbakekreving = tilbakekrevingService.lesTilbakekreving(
            filter = TilbakekrevingFilter.behandling(UUID.fromString(behandlingId)),
            valideringContext = ValideringContext.HentFaktaFeilutbetaling,
        ) ?: return ResponseEntity.notFound().build()

        return ResponseEntity.ok(tilbakekreving.tilFeilutbetalingFrontendDto(UUID.fromString(behandlingId), SystemKlokke))
    }

    @Validated
    override fun behandlingOppdaterFakta(
        behandlingId: String,
        @Valid oppdaterFaktaOmFeilutbetalingDto: OppdaterFaktaOmFeilutbetalingDto,
    ): ResponseEntity<FaktaOmFeilutbetalingDto> {
        return tilbakekrevingService.endreTilbakekreving(
            filter = TilbakekrevingFilter.behandling(UUID.fromString(behandlingId)),
            valideringContext = ValideringContext.OppdaterFakta,
        ) { tilbakekreving, context ->
            tilbakekreving.gjørSaksbehandling(UUID.fromString(behandlingId), context) {
                oppdaterFakta(
                    oppdaget = oppdaterFaktaOmFeilutbetalingDto.vurdering?.oppdaget,
                    årsak = oppdaterFaktaOmFeilutbetalingDto.vurdering?.årsak,
                    perioder = oppdaterFaktaOmFeilutbetalingDto.perioder,
                    rettsgebyrÅrFraSaksbehandler = oppdaterFaktaOmFeilutbetalingDto.rettsgebyrÅrFraSaksbehandler,
                )
            }
            ResponseEntity.ok(tilbakekreving.tilFeilutbetalingFrontendDto(UUID.fromString(behandlingId), SystemKlokke))
        } ?: ResponseEntity.notFound().build()
    }

    override fun behandlingHentVedtaksbrev(behandlingId: String): ResponseEntity<VedtaksbrevDataDto> {
        val tilbakekreving = tilbakekrevingService.lesTilbakekreving(
            filter = TilbakekrevingFilter.behandling(UUID.fromString(behandlingId)),
            valideringContext = ValideringContext.HentVedtaksbrevData,
        ) ?: return ResponseEntity.notFound().build()
        val beslutter = ContextService.hentBehandler(SecureLog.Context.fra(tilbakekreving))
        return ResponseEntity.ok(
            nyVedtaksbrevService.hentVedtaksbrevData(
                UUID.fromString(behandlingId),
                tilbakekreving.hentVedtaksbrev(UUID.fromString(behandlingId), tilbakekrevingService.lesecontext()),
                beslutter,
            ),
        )
    }

    override fun behandlingForeslaaVedtak(behandlingId: UUID, foreslaVedtakDto: ForeslaVedtakDto?): ResponseEntity<Unit> {
        return tilbakekrevingService.endreTilbakekreving(
            filter = TilbakekrevingFilter.behandling(behandlingId),
            valideringContext = ValideringContext.ForeslåVedtak,
        ) { tilbakekreving, context ->
            tilbakekreving.gjørSaksbehandling(behandlingId, context) {
                foreslåVedtak(
                    BrevmottakereForDistribusjon(
                        sendesTilMottaker = foreslaVedtakDto?.brevmottakere?.sendTilMottaker ?: true,
                        sendesTilTilleggsmottaker = foreslaVedtakDto?.brevmottakere?.sendTilTilleggsmottaker ?: false,
                    ),
                )
            }
            ResponseEntity.ok(Unit)
        } ?: ResponseEntity.notFound().build()
    }

    override fun behandlingOppdaterVedtaksbrev(behandlingId: UUID, vedtaksbrevRedigerbareDataUpdateDto: VedtaksbrevRedigerbareDataUpdateDto): ResponseEntity<VedtaksbrevRedigerbareDataDto> {
        val tilbakekreving = tilbakekrevingService.lesTilbakekreving(
            filter = TilbakekrevingFilter.behandling(behandlingId),
            valideringContext = ValideringContext.OppdaterVedtaksbrev,
        ) ?: return ResponseEntity.notFound().build()
        return ResponseEntity.ok(
            nyVedtaksbrevService.oppdaterVedtaksbrevData(
                behandlingId = behandlingId,
                data = vedtaksbrevRedigerbareDataUpdateDto,
                info = tilbakekreving.hentVedtaksbrev(behandlingId, tilbakekrevingService.lesecontext()).data,
                klokke = SystemKlokke,
            ),
        )
    }

    override fun behandlingHentVedtaksresultat(behandlingId: UUID): ResponseEntity<BeregningsresultatDto> {
        val tilbakekreving = tilbakekrevingService.lesTilbakekreving(
            filter = TilbakekrevingFilter.behandling(behandlingId),
            valideringContext = ValideringContext.HentVedtaksresultat,
        ) ?: return ResponseEntity.notFound().build()

        return ResponseEntity.ok(tilbakekreving.hentBehandling(behandlingId).hentVedtaksresultatForFrontend())
    }

    override fun behandlingBehandlingslogg(behandlingId: UUID): ResponseEntity<List<LogginnslagDto>> {
        val tilbakekreving = tilbakekrevingService.lesTilbakekreving(
            filter = TilbakekrevingFilter.behandling(behandlingId),
            valideringContext = ValideringContext.HentBehandlingslogg,
        ) ?: return ResponseEntity.notFound().build()

        return ResponseEntity.ok(tilbakekrevingService.hentHistorikk(tilbakekreving.id))
    }

    override fun behandlingHentHistorikk(behandlingId: UUID): ResponseEntity<List<HendelseDto>> {
        val tilbakekreving = tilbakekrevingService.lesTilbakekreving(
            filter = TilbakekrevingFilter.behandling(behandlingId),
            valideringContext = ValideringContext.HentHistorikk,
        ) ?: return ResponseEntity.notFound().build()

        return ResponseEntity.ok(tilbakekrevingService.hentHendelser(tilbakekreving.id))
    }

    override fun behandlingForhandsvarsel(behandlingId: UUID): ResponseEntity<ForhaandsvarselResponseDto> {
        val tilbakekreving = tilbakekrevingService.lesTilbakekreving(
            filter = TilbakekrevingFilter.behandling(behandlingId),
            valideringContext = ValideringContext.HentForhåndsvarsel,
        ) ?: return ResponseEntity.notFound().build()

        return ResponseEntity.ok(tilbakekreving.nyHentForhåndsvarselFrontendDto(behandlingId, SystemKlokke))
    }

    override fun behandlingSendVarselbrev(behandlingId: UUID, sendForhaandsvarselDto: SendForhaandsvarselDto): ResponseEntity<Unit> {
        return tilbakekrevingService.endreTilbakekreving(
            filter = TilbakekrevingFilter.behandling(behandlingId),
            valideringContext = ValideringContext.SendVarselbrev,
        ) { tilbakekreving, context ->
            ResponseEntity.ok(
                // body =
                tilbakekreving.sendVarselbrev(
                    behandlingId,
                    sendForhaandsvarselDto.tekstFraSaksbehandler,
                    brevmottakereForDistribusjon = BrevmottakereForDistribusjon(
                        sendesTilMottaker = true,
                        sendesTilTilleggsmottaker = false,
                    ),
                    context,
                ),
            )
        } ?: ResponseEntity.notFound().build()
    }

    override fun behandlingSplittPeriode(behandlingId: UUID, splittPeriode: SplittPeriodeDto): ResponseEntity<Unit> {
        return tilbakekrevingService.endreTilbakekreving(
            filter = TilbakekrevingFilter.behandling(behandlingId),
            valideringContext = ValideringContext.SplitteVilkårsvurderingsperiode,
        ) { tilbakekreving, context ->
            ResponseEntity.ok(
                tilbakekreving.gjørSaksbehandling(behandlingId, context) {
                    splittVilkårsvurdering(splittPeriode.vilkårsvurderingId)
                },
            )
        } ?: ResponseEntity.notFound().build()
    }

    override fun behandlingVilkaarsvurderingsperioder(behandlingId: UUID): ResponseEntity<List<PeriodeInfoDto>> {
        val tilbakekreving = tilbakekrevingService.lesTilbakekreving(
            filter = TilbakekrevingFilter.behandling(behandlingId),
            valideringContext = ValideringContext.Vilkårsvurderingsperioder,
        ) ?: return ResponseEntity.notFound().build()

        return ResponseEntity.ok(tilbakekreving.hentBehandling(behandlingId).hentVilkårsvurderingsperioder())
    }

    override fun behandlingSlaaSammenPerioder(behandlingId: UUID, sammenslåingDto: SammenslaaingDto): ResponseEntity<Unit> {
        return tilbakekrevingService.endreTilbakekreving(
            filter = TilbakekrevingFilter.behandling(behandlingId),
            valideringContext = ValideringContext.SlåSammenVilkårsvurderingsperiode,
        ) { tilbakekreving, context ->
            ResponseEntity.ok(
                tilbakekreving.gjørSaksbehandling(behandlingId, context) {
                    slåSammenPerioder(sammenslåingDto, tilbakekreving.sporingsinformasjon(behandlingId))
                },
            )
        } ?: ResponseEntity.notFound().build()
    }

    override fun behandlingLagreBrukersuttalelse(behandlingId: UUID, uttalelseVurderingDto: UttalelseVurderingDto): ResponseEntity<Unit> {
        return tilbakekrevingService.endreTilbakekreving(
            filter = TilbakekrevingFilter.behandling(behandlingId),
            valideringContext = ValideringContext.LagreBrukersuttalelse,
        ) { tilbakekreving, context ->
            ResponseEntity.ok(forhåndsvarselService.nyLagreUttalelse(behandlingId, tilbakekreving, uttalelseVurderingDto, context))
        } ?: ResponseEntity.notFound().build()
    }

    override fun behandlingUtsettUttalelsesfrist(behandlingId: UUID, updateUttalelsesfristDto: UpdateUttalelsesfristDto): ResponseEntity<UttalelsesfristDto> {
        return tilbakekrevingService.endreTilbakekreving(
            filter = TilbakekrevingFilter.behandling(behandlingId),
            valideringContext = ValideringContext.UtsettUttalelsesfrist,
        ) { tilbakekreving, context ->
            ResponseEntity.ok(
                tilbakekreving.gjørSaksbehandling(behandlingId, context) {
                    lagreFristUtsettelse(updateUttalelsesfristDto.nyFrist!!, updateUttalelsesfristDto.begrunnelse!!)
                },
            )
        } ?: ResponseEntity.notFound().build()
    }

    override fun behandlingLagreForhaandsvarselUnntak(behandlingId: UUID, unntakDto: UnntakDto): ResponseEntity<Unit> {
        return tilbakekrevingService.endreTilbakekreving(
            filter = TilbakekrevingFilter.behandling(behandlingId),
            valideringContext = ValideringContext.LagreForhåndsvarselUnntak,
        ) { tilbakekreving, context ->
            ResponseEntity.ok(
                tilbakekreving.gjørSaksbehandling(behandlingId, context) {
                    lagreForhåndsvarselUnntak(
                        begrunnelseForUnntak = when (unntakDto.begrunnelseForUnntak) {
                            VarslingsunntakDto.IKKE_PRAKTISK_MULIG -> BegrunnelseForUnntak.IKKE_PRAKTISK_MULIG
                            VarslingsunntakDto.UKJENT_ADRESSE_ELLER_URIMELIG_ETTERSPORING -> BegrunnelseForUnntak.UKJENT_ADRESSE_ELLER_URIMELIG_ETTERSPORING
                            VarslingsunntakDto.ÅPENBART_UNØDVENDIG -> BegrunnelseForUnntak.ÅPENBART_UNØDVENDIG
                            VarslingsunntakDto.ALLEREDE_UTTALET_SEG -> BegrunnelseForUnntak.ALLEREDE_UTTALET_SEG
                        },
                        beskrivelse = unntakDto.beskrivelse,
                    )
                },
            )
        } ?: ResponseEntity.notFound().build()
    }

    override fun behandlingHentDokumentInfo(behandlingId: UUID, dokumentType: DokumentTypeDto): ResponseEntity<DokumentInfoDto> {
        val tilbakekreving = tilbakekrevingService.lesTilbakekreving(
            filter = TilbakekrevingFilter.behandling(behandlingId),
            valideringContext = ValideringContext.HentDokumentInfo,
        ) ?: return ResponseEntity.notFound().build()

        return ResponseEntity.ok(tilbakekreving.hentDokumentInfo(dokumentType))
    }

    override fun behandlingVilkaarsvurdering(behandlingId: UUID): ResponseEntity<VilkaarDto> {
        val tilbakekreving = tilbakekrevingService.lesTilbakekreving(
            filter = TilbakekrevingFilter.behandling(behandlingId),
            valideringContext = ValideringContext.HentVilkårsvurdering,
        ) ?: return ResponseEntity.notFound().build()

        return ResponseEntity.ok(tilbakekreving.hentBehandling(behandlingId).vilkårsvurderingDto(tilbakekrevingService.lesecontext()))
    }

    override fun behandlingHentVarselbrevTekster(behandlingId: UUID): ResponseEntity<VarselbrevTekstDto> {
        val tilbakekreving = tilbakekrevingService.lesTilbakekreving(
            filter = TilbakekrevingFilter.behandling(behandlingId),
            valideringContext = ValideringContext.HentBehandlingslogg,
        ) ?: return ResponseEntity.notFound().build()
        return ResponseEntity.ok(
            forhåndsvarselService.hentForhåndsvarselTekster(
                tilbakekreving,
                tilbakekrevingService.lesecontext(),
                behandlingId,
            ),
        )
    }

    override fun behandlingLagreVilkaarsvurdering(
        behandlingId: UUID,
        periodeId: UUID,
        vilkaarsvurderingDto: VilkaarsvurderingDto,
    ): ResponseEntity<VilkaarsvurderingDto> {
        return tilbakekrevingService.endreTilbakekreving(
            filter = TilbakekrevingFilter.behandling(behandlingId),
            valideringContext = ValideringContext.LagreVilkårsvurdering,
        ) { tilbakekreving, context ->
            ResponseEntity.ok(
                tilbakekreving.gjørSaksbehandling(behandlingId, context) {
                    val vurdering = ForårsaketAvBrukerMapper.mapTilForårsaketAvBruker(vilkaarsvurderingDto, tilbakekreving)
                    lagreVilkårsvurdering(periodeId, vurdering)
                },
            )
        } ?: ResponseEntity.notFound().build()
    }

    override fun behandlingBenyttNyesteKravgrunnlag(behandlingId: UUID): ResponseEntity<Unit> {
        return tilbakekrevingService.endreTilbakekreving(
            filter = TilbakekrevingFilter.behandling(behandlingId),
            valideringContext = ValideringContext.OppdaterKravgrunnlag,
        ) { tilbakekreving, context ->
            ResponseEntity.ok(
                tilbakekreving.gjørSaksbehandling(behandlingId, context) {
                    brukNyesteKravgrunnlag()
                },
            )
        } ?: ResponseEntity.notFound().build()
    }

    override fun behandlingOpprettRevurdering(behandlingId: UUID, revurderingDto: TilbakekrevingRevurderingDto): ResponseEntity<OpprettRevurderingResponseDto> {
        sjekkStøttetInstans(behandlingId, revurderingDto)
        tilbakekrevingService.endreTilbakekreving(
            filter = TilbakekrevingFilter.behandling(behandlingId),
            valideringContext = ValideringContext.OpprettRevurdering,
        ) { tilbakekreving, context ->
            val revurderingsårsak = mapTilRevurderingsårsak(revurderingDto.revurderingsarsak)
            tilbakekreving.opprettRevurdering(revurderingsårsak, context)
            tilbakekreving
        } ?: return ResponseEntity.notFound().build()

        return ResponseEntity.ok(
            OpprettRevurderingResponseDto(tilbakekrevingService.hentTilbakekreving(TilbakekrevingFilter.behandling(behandlingId))!!.hentTilbakekrevingUrl(applicationProperties.frontendUrl)),
        )
    }

    override fun behandlingOppdaterRevurderingsarsak(behandlingId: UUID, revurderingDto: TilbakekrevingRevurderingDto): ResponseEntity<Unit> {
        sjekkStøttetInstans(behandlingId, revurderingDto)
        return tilbakekrevingService.endreTilbakekreving(
            filter = TilbakekrevingFilter.behandling(behandlingId),
            valideringContext = ValideringContext.OpprettRevurdering,
        ) { tilbakekreving, context ->
            val revurderingsårsak = mapTilRevurderingsårsak(revurderingDto.revurderingsarsak)

            ResponseEntity.ok(
                tilbakekreving.oppdaterRevurderingsårsak(behandlingId, revurderingsårsak, context),
            )
        } ?: ResponseEntity.notFound().build()
    }

    private fun mapTilRevurderingsårsak(
        dto: TilbakekrevingRevurderingsarsakDto,
    ): TilbakekrevingRevurderingsårsak = when (dto) {
        is EtterKlageDto -> TilbakekrevingRevurderingsårsak.EtterKlage(
            vedtakOmgjortAv = VedtakOmgjortAv.valueOf(dto.instans.name),
            beskrivelse = dto.begrunnelse,
        )

        is FeilutbetaltBelopEndretDto -> TilbakekrevingRevurderingsårsak.FeilutbetaltBelopEndret(
            vedtakOmgjortAv = VedtakOmgjortAv.valueOf(dto.instans.name),
            beskrivelse = dto.begrunnelse,
        )

        is ForeldelseDto -> TilbakekrevingRevurderingsårsak.Foreldelse(
            beskrivelse = dto.begrunnelse,
        )

        is UtenKlageDto -> TilbakekrevingRevurderingsårsak.UtenKlage(
            vedtakOmgjortAv = VedtakOmgjortAv.valueOf(dto.instans.name),
            beskrivelse = dto.begrunnelse,
        )
    }

    private fun sjekkStøttetInstans(behandlingId: UUID, revurderingDto: TilbakekrevingRevurderingDto) {
        val støttetInstans = when (val årsak = revurderingDto.revurderingsarsak) {
            is EtterKlageDto -> årsak.instans == RevurderingsinstansDto.Førsteinstansen
            is FeilutbetaltBelopEndretDto -> årsak.instans == RevurderingsinstansDto.Førsteinstansen
            is UtenKlageDto -> årsak.instans == UtenKlageDto.Instans.Førsteinstansen
            is ForeldelseDto -> true
        }
        if (!støttetInstans) {
            throw ModellFeil.UtenforScopeException(
                UtenforScope.IkkeStøttetRevurderingInstans,
                Sporing("Ukjent", behandlingId.toString()),
            )
        }
    }
}
