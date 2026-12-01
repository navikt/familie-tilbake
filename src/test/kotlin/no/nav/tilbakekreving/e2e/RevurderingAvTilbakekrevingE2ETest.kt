package no.nav.tilbakekreving.e2e

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.inspectors.forOne
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import no.nav.familie.tilbake.config.OppdragClientRestMock
import no.nav.familie.tilbake.kravgrunnlag.domain.Kravstatuskode
import no.nav.tilbakekreving.Testdata
import no.nav.tilbakekreving.api.v1.dto.BehandlerRolle
import no.nav.tilbakekreving.api.v1.dto.BehandlingsstegForeslåVedtaksstegDto
import no.nav.tilbakekreving.api.v1.dto.FritekstavsnittDto
import no.nav.tilbakekreving.breeeev.begrunnelse.Forklaringstekster.HOVEDAVSNITT_REVURDERING
import no.nav.tilbakekreving.brev.Vedtaksbrev
import no.nav.tilbakekreving.fagsystem.Ytelse
import no.nav.tilbakekreving.feil.ModellFeil
import no.nav.tilbakekreving.integrasjoner.oppdrag.kontrakter.DetaljerPeriodeDto
import no.nav.tilbakekreving.integrasjoner.oppdrag.kontrakter.DetaljerPosteringDto
import no.nav.tilbakekreving.kontrakter.behandling.Behandlingsstatus
import no.nav.tilbakekreving.kontrakter.behandling.Behandlingstype
import no.nav.tilbakekreving.kontrakter.frontend.models.EtterKlageDto
import no.nav.tilbakekreving.kontrakter.frontend.models.FeilutbetaltBelopEndretDto
import no.nav.tilbakekreving.kontrakter.frontend.models.NyPeriodeDto
import no.nav.tilbakekreving.kontrakter.frontend.models.RevurderingsinstansDto
import no.nav.tilbakekreving.kontrakter.frontend.models.TilbakekrevingRevurderingDto
import no.nav.tilbakekreving.kontrakter.frontend.models.TilbakekrevingRevurderingsarsakDto
import no.nav.tilbakekreving.kontrakter.frontend.models.UnntakDto
import no.nav.tilbakekreving.kontrakter.frontend.models.UtenKlageDto
import no.nav.tilbakekreving.kontrakter.frontend.models.VarslingsunntakDto
import no.nav.tilbakekreving.kontrakter.periode.til
import no.nav.tilbakekreving.kontrakter.ytelse.FagsystemDTO
import no.nav.tilbakekreving.saksbehandlerContext
import no.nav.tilbakekreving.test.FellesTestdata.BESLUTTER_IDENT
import no.nav.tilbakekreving.test.FellesTestdata.SAKSBEHANDLER_IDENT
import no.nav.tilbakekreving.test.februar
import no.nav.tilbakekreving.test.januar
import no.nav.tilbakekreving.util.kroner
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.test.context.TestPropertySource
import java.math.BigInteger
import java.time.format.DateTimeFormatter
import java.util.UUID

@TestPropertySource(
    properties = [
        "tilbakekreving.toggles.nyModell.EndretKravgrunnlagVisning=true",
        "tilbakekreving.toggles.nyModell.Revurdering=true",
    ],
)
class RevurderingAvTilbakekrevingE2ETest : TilbakekrevingE2EBase() {
    @Autowired
    private lateinit var oppdragRestClient: OppdragClientRestMock

    @Test
    fun `revurdering av vedtak med full utbetaling fører til ny behandling`() {
        val fagsystemId = KravgrunnlagGenerator.nextPaddedId(6)
        val behandlingId = gjørBehandlingKlarTilRevurdering(fagsystemId)

        val revurderingUrl = somSaksbehandler(SAKSBEHANDLER_IDENT) {
            behandlingApiController.behandlingOpprettRevurdering(
                behandlingId = behandlingId,
                revurderingDto = TilbakekrevingRevurderingDto(
                    revurderingsarsak = EtterKlageDto(
                        instans = RevurderingsinstansDto.Førsteinstansen,
                        begrunnelse = "Begrunnelse for revurdering",
                    ),
                ),
            )
        }.body!!.url

        val revurderingBehandlingId = behandlingIdFor(FagsystemDTO.TS, fagsystemId).shouldNotBeNull()

        revurderingUrl shouldContain (revurderingBehandlingId.toString())
        revurderingBehandlingId shouldNotBe behandlingId
        tilbakekreving(revurderingBehandlingId).frontendDtoForBehandling(revurderingBehandlingId, saksbehandlerContext(), false, BehandlerRolle.SAKSBEHANDLER) shouldNotBeNull {
            status shouldBe Behandlingsstatus.UTREDES
            type shouldBe Behandlingstype.REVURDERING_TILBAKEKREVING
            tilbakekrevingRevurdering shouldBe TilbakekrevingRevurderingDto(
                revurderingsarsak = EtterKlageDto(
                    instans = RevurderingsinstansDto.Førsteinstansen,
                    begrunnelse = "Begrunnelse for revurdering",
                ),
            )
        }
    }

    @Test
    fun `revurdering av avsluttet behandling med ny periode fra Oppdrag`() {
        val fagsystemId = KravgrunnlagGenerator.nextPaddedId(6)
        val opprinneligPeriode = 1.januar(2021) til 31.januar(2021)
        val februarPeriode = 1.februar(2021) til 28.februar(2021)
        val opprinneligBehandlingId = gjørBehandlingKlarTilRevurdering(
            fagsystemId = fagsystemId,
            ekstraPerioder = listOf(KravgrunnlagGenerator.standardPeriode(februarPeriode, feilutbetaltBeløp = 2000.kroner)),
        )

        somSaksbehandler(SAKSBEHANDLER_IDENT) {
            behandlingApiController.behandlingOpprettRevurdering(
                behandlingId = opprinneligBehandlingId,
                revurderingDto = TilbakekrevingRevurderingDto(
                    revurderingsarsak = FeilutbetaltBelopEndretDto(
                        instans = RevurderingsinstansDto.Førsteinstansen,
                        begrunnelse = "Ny periode i kravgrunnlaget",
                    ),
                ),
            )
        }

        val revurderingBehandlingId = behandlingIdFor(FagsystemDTO.TS, fagsystemId).shouldNotBeNull()

        somSaksbehandler(SAKSBEHANDLER_IDENT) {
            behandlingController.hentBehandling(revurderingBehandlingId).data.shouldNotBeNull {
                status shouldBe Behandlingsstatus.UTREDES
                type shouldBe Behandlingstype.REVURDERING_TILBAKEKREVING
                endretKravgrunnlag.shouldNotBeNull {
                    gammeltBeløp shouldBe 3000
                    nyttBeløp shouldBe 5000
                    gammelPeriode shouldBe opprinneligPeriode
                    nyPeriode shouldBe (opprinneligPeriode.fom til 28.februar(2021))
                    endringer.forOne {
                        it shouldBe NyPeriodeDto(februarPeriode.fom, februarPeriode.tom, 2000)
                    }
                }
            }
            behandlingController.hentBehandling(opprinneligBehandlingId).data.shouldNotBeNull {
                status shouldBe Behandlingsstatus.AVSLUTTET
                type shouldBe Behandlingstype.TILBAKEKREVING
                endretKravgrunnlag.shouldBeNull()
            }

            behandlingApiController.behandlingBenyttNyesteKravgrunnlag(revurderingBehandlingId)

            behandlingApiController.behandlingFakta(revurderingBehandlingId.toString()).body.shouldNotBeNull {
                feilutbetaling.beløp shouldBe 5000
                perioder shouldHaveSize 2
                perioder.forOne {
                    (it.fom til it.tom) shouldBe opprinneligPeriode
                    it.feilutbetaltBeløp shouldBe 3000
                }
                perioder.forOne {
                    (it.fom til it.tom) shouldBe februarPeriode
                    it.feilutbetaltBeløp shouldBe 2000
                }
            }
        }
    }

    @Test
    fun `opprinnelig behandling kan ikke oppdateres når revurdering er opprettet`() {
        val fagsystemId = KravgrunnlagGenerator.nextPaddedId(6)
        val opprinneligBehandlingId = gjørBehandlingKlarTilRevurdering(fagsystemId)

        somSaksbehandler(SAKSBEHANDLER_IDENT) {
            behandlingApiController.behandlingOpprettRevurdering(
                behandlingId = opprinneligBehandlingId,
                revurderingDto = TilbakekrevingRevurderingDto(
                    revurderingsarsak = EtterKlageDto(
                        instans = RevurderingsinstansDto.Førsteinstansen,
                        begrunnelse = "Begrunnelse for revurdering",
                    ),
                ),
            )
        }

        val revurderingBehandlingId = behandlingIdFor(FagsystemDTO.TS, fagsystemId).shouldNotBeNull()
        somSaksbehandler(SAKSBEHANDLER_IDENT) {
            behandlingController.hentBehandling(opprinneligBehandlingId).data!!.kanEndres shouldBe false
            behandlingController.hentBehandling(revurderingBehandlingId).data!!.kanEndres shouldBe true
        }

        shouldThrow<ModellFeil.UgyldigOperasjonException> {
            somSaksbehandler(SAKSBEHANDLER_IDENT) {
                behandlingApiController.behandlingOppdaterFakta(
                    behandlingId = opprinneligBehandlingId.toString(),
                    oppdaterFaktaOmFeilutbetalingDto = BehandlingsstegGenerator.lagFaktastegVurderingFritekst(allePeriodeIder(opprinneligBehandlingId)),
                )
            }
        }.message shouldBe "Det finnes allerede en revurdering for denne behandlingen."
    }

    @Test
    fun `kan ikke opprette to revurderinger på opprinnelig behandling`() {
        val fagsystemId = KravgrunnlagGenerator.nextPaddedId(6)
        val opprinneligBehandlingId = gjørBehandlingKlarTilRevurdering(fagsystemId)

        somSaksbehandler(SAKSBEHANDLER_IDENT) {
            behandlingApiController.behandlingOpprettRevurdering(
                behandlingId = opprinneligBehandlingId,
                revurderingDto = TilbakekrevingRevurderingDto(
                    revurderingsarsak = EtterKlageDto(
                        instans = RevurderingsinstansDto.Førsteinstansen,
                        begrunnelse = "Begrunnelse for revurdering",
                    ),
                ),
            )
        }

        shouldThrow<ModellFeil.UgyldigOperasjonException> {
            somSaksbehandler(SAKSBEHANDLER_IDENT) {
                behandlingApiController.behandlingOpprettRevurdering(
                    behandlingId = opprinneligBehandlingId,
                    revurderingDto = TilbakekrevingRevurderingDto(
                        revurderingsarsak = EtterKlageDto(
                            instans = RevurderingsinstansDto.Førsteinstansen,
                            begrunnelse = "Begrunnelse for revurdering",
                        ),
                    ),
                )
            }
        }.shouldNotBeNull {
            message shouldBe "Det finnes allerede en revurdering for denne behandlingen."
            tittel shouldBe "Kan ikke opprette revurderingen"
        }
    }

    @Test
    fun `revurdering vedtaksbrev blir opprettet med korrekt brevtype`() {
        val fagsystemId = KravgrunnlagGenerator.nextPaddedId(6)
        val vedtakId = KravgrunnlagGenerator.nextPaddedId(6)
        val opprinneligBehandlingId = gjørBehandlingKlarTilRevurdering(fagsystemId, vedtakId)

        tilbakekreving(opprinneligBehandlingId).brevHistorikk.sisteVedtaksbrev().shouldBeInstanceOf<Vedtaksbrev> {
            it.vedtaksbrevType shouldBe Vedtaksbrev.Vedtaksbrevtype.FØRSTEGANG
        }

        somSaksbehandler(SAKSBEHANDLER_IDENT) {
            behandlingApiController.behandlingOpprettRevurdering(
                behandlingId = opprinneligBehandlingId,
                revurderingDto = TilbakekrevingRevurderingDto(
                    revurderingsarsak = EtterKlageDto(
                        instans = RevurderingsinstansDto.Førsteinstansen,
                        begrunnelse = "Begrunnelse for revurdering",
                    ),
                ),
            )
        }

        val revurderingBehandlingId = behandlingIdFor(FagsystemDTO.TS, fagsystemId).shouldNotBeNull()

        somSaksbehandler(SAKSBEHANDLER_IDENT) {
            behandlingApiController.behandlingLagreForhaandsvarselUnntak(
                behandlingId = revurderingBehandlingId,
                unntakDto = UnntakDto(
                    begrunnelseForUnntak = VarslingsunntakDto.ÅPENBART_UNØDVENDIG,
                    beskrivelse = "Unntak beskrivelse",
                ),
            )
        }
        somSaksbehandler(SAKSBEHANDLER_IDENT) {
            behandlingApiController.behandlingOppdaterFakta(
                behandlingId = revurderingBehandlingId.toString(),
                oppdaterFaktaOmFeilutbetalingDto = BehandlingsstegGenerator.lagFaktastegVurderingFritekst(allePeriodeIder(revurderingBehandlingId)),
            )
        }
        utførSteg(revurderingBehandlingId, BehandlingsstegGenerator.lagIkkeForeldetVurdering())
        utførSteg(revurderingBehandlingId, BehandlingsstegGenerator.lagVilkårsvurderingFullTilbakekreving())
        utførSteg(
            revurderingBehandlingId,
            BehandlingsstegForeslåVedtaksstegDto(
                fritekstavsnitt = FritekstavsnittDto(
                    oppsummeringstekst = null,
                    perioderMedTekst = emptyList(),
                ),
            ),
        )

        utførSteg(
            ident = BESLUTTER_IDENT,
            behandlingId = revurderingBehandlingId,
            stegData = BehandlingsstegGenerator.lagGodkjennVedtakVurdering(),
        )
        tilbakekreving(revurderingBehandlingId).brevHistorikk.sisteVedtaksbrev().shouldBeInstanceOf<Vedtaksbrev> {
            it.vedtaksbrevType shouldBe Vedtaksbrev.Vedtaksbrevtype.REVURDERING
        }
    }

    @Test
    fun `riktig vedtaksbrevdata hentes for revurdering`() {
        val fagsystemId = KravgrunnlagGenerator.nextPaddedId(6)
        val vedtakId = KravgrunnlagGenerator.nextPaddedId(6)
        val opprinneligBehandlingId = gjørBehandlingKlarTilRevurdering(fagsystemId, vedtakId)

        tilbakekreving(opprinneligBehandlingId).brevHistorikk.sisteVedtaksbrev().shouldBeInstanceOf<Vedtaksbrev> {
            it.vedtaksbrevType shouldBe Vedtaksbrev.Vedtaksbrevtype.FØRSTEGANG
        }

        somSaksbehandler(SAKSBEHANDLER_IDENT) {
            behandlingApiController.behandlingOpprettRevurdering(
                behandlingId = opprinneligBehandlingId,
                revurderingDto = TilbakekrevingRevurderingDto(
                    revurderingsarsak = EtterKlageDto(
                        instans = RevurderingsinstansDto.Førsteinstansen,
                        begrunnelse = "Begrunnelse for revurdering",
                    ),
                ),
            )
        }

        val revurderingBehandlingId = behandlingIdFor(FagsystemDTO.TS, fagsystemId).shouldNotBeNull()

        somSaksbehandler(SAKSBEHANDLER_IDENT) {
            behandlingApiController.behandlingOppdaterFakta(
                behandlingId = revurderingBehandlingId.toString(),
                oppdaterFaktaOmFeilutbetalingDto = BehandlingsstegGenerator.lagFaktastegVurderingFritekst(allePeriodeIder(revurderingBehandlingId)),
            )
        }
        somSaksbehandler(SAKSBEHANDLER_IDENT) {
            behandlingApiController.behandlingLagreForhaandsvarselUnntak(
                behandlingId = revurderingBehandlingId,
                unntakDto = UnntakDto(
                    begrunnelseForUnntak = VarslingsunntakDto.ÅPENBART_UNØDVENDIG,
                    beskrivelse = "Unntak beskrivelse",
                ),
            )
        }
        utførSteg(revurderingBehandlingId, BehandlingsstegGenerator.lagIkkeForeldetVurdering())
        utførSteg(revurderingBehandlingId, BehandlingsstegGenerator.lagVilkårsvurderingFullTilbakekreving())
        utførSteg(
            revurderingBehandlingId,
            BehandlingsstegForeslåVedtaksstegDto(
                fritekstavsnitt = FritekstavsnittDto(
                    oppsummeringstekst = null,
                    perioderMedTekst = emptyList(),
                ),
            ),
        )

        utførSteg(
            ident = BESLUTTER_IDENT,
            behandlingId = revurderingBehandlingId,
            stegData = BehandlingsstegGenerator.lagGodkjennVedtakVurdering(),
        )

        val vedtaksbrevData = somSaksbehandler(SAKSBEHANDLER_IDENT) {
            behandlingApiController.behandlingHentVedtaksbrev(revurderingBehandlingId.toString()).body.shouldNotBeNull()
        }

        vedtaksbrevData.avsnitt.shouldBeNull()
        vedtaksbrevData.oppsummeringstabell.shouldBeNull()
        vedtaksbrevData.hovedavsnitt.hjemler.shouldBeNull()
        vedtaksbrevData.hovedavsnitt.tittel shouldBe "Vedtak om revurdering av tilbakekreving tilleggsstønad"
        vedtaksbrevData.hovedavsnitt.forklaring shouldBe HOVEDAVSNITT_REVURDERING
    }

    private fun gjørBehandlingKlarTilRevurdering(
        fagsystemId: String,
        vedtakId: String = KravgrunnlagGenerator.nextPaddedId(6),
        ekstraPerioder: List<KravgrunnlagGenerator.Tilbakekrevingsperiode> = emptyList(),
    ): UUID {
        val eksisterendePeriode = 1.januar(2021) til 31.januar(2021)
        val kravgrunnlagId = KravgrunnlagGenerator.nextPaddedId(6)
        val periode = KravgrunnlagGenerator.standardPeriode(eksisterendePeriode, feilutbetaltBeløp = 3000.kroner)
        sendKravgrunnlagOgAvventLesing(
            kravgrunnlag = KravgrunnlagGenerator.forTilleggsstønader(
                fagsystemId = fagsystemId,
                vedtakId = vedtakId,
                kravgrunnlagId = kravgrunnlagId,
                perioder = listOf(periode),
                kontrollfelt = 1.januar(2021).atTime(12, 0).format(DateTimeFormatter.ofPattern("YYYY-MM-dd-HH.mm.ss.SSSSSS")),
            ),
        )
        fagsystemIntegrasjonService.håndter(Ytelse.Tilleggsstønad, Testdata.fagsysteminfoSvar(fagsystemId, utvidPerioder = emptyList()))

        val behandlingId = behandlingIdFor(FagsystemDTO.TS, fagsystemId).shouldNotBeNull()
        lagreUttalelse(behandlingId)

        somSaksbehandler(SAKSBEHANDLER_IDENT) {
            behandlingApiController.behandlingOppdaterFakta(
                behandlingId = behandlingId.toString(),
                oppdaterFaktaOmFeilutbetalingDto = BehandlingsstegGenerator.lagFaktastegVurderingFritekst(allePeriodeIder(behandlingId)),
            )
        }
        utførSteg(behandlingId, BehandlingsstegGenerator.lagIkkeForeldetVurdering())
        utførSteg(behandlingId, BehandlingsstegGenerator.lagVilkårsvurderingFullTilbakekreving())
        utførSteg(behandlingId, BehandlingsstegGenerator.lagForeslåVedtakVurdering())
        utførSteg(
            ident = BESLUTTER_IDENT,
            behandlingId = behandlingId,
            stegData = BehandlingsstegGenerator.lagGodkjennVedtakVurdering(),
        )

        oppdragRestClient.shouldHaveIverksettelse(BigInteger(vedtakId)) { vedtak ->
            vedtak.perioder shouldHaveSize 1
            val tilbakekrevingsperiode = vedtak.perioder.single()
            tilbakekrevingsperiode.posteringer shouldHaveSize 2
            tilbakekrevingsperiode.posteringer.forOne { beløp ->
                beløp.kodeResultat shouldBe "FULL_TILBAKEKREV"
            }
        }
        oppdragRestClient.mockHentKravgrunnlag(
            kravgrunnlagId = kravgrunnlagId.toBigInteger(),
            perioder = (listOf(periode) + ekstraPerioder).map { periode ->
                DetaljerPeriodeDto(
                    periodeFom = periode.periode.fom,
                    periodeTom = periode.periode.tom,
                    belopSkattMnd = periode.beløpSkattMnd.setScale(2),
                    posteringer = periode.tilbakekrevingsbeløp.map { beløp ->
                        DetaljerPosteringDto(
                            kodeKlasse = beløp.klassekode.osNavn(),
                            typeKlasse = beløp.typeKlasse.name,
                            belopOpprinneligUtbetalt = beløp.beløpOpprinneligUtbetalt.setScale(2),
                            belopNy = beløp.beløpNy.setScale(2),
                            belopTilbakekreves = beløp.beløpTilbakekreves.setScale(2),
                            belopUinnkrevd = beløp.beløpUinnkrevd.setScale(2),
                            skattProsent = beløp.skattProsent.setScale(4),
                            kodeResultat = "",
                            kodeAarsak = "",
                            kodeSkyld = "",
                        )
                    },
                )
            },
            kravstatuskode = Kravstatuskode.BEHANDLET,
        )
        return behandlingId
    }

    @Test
    fun `oppdatere revurderingsårsak`() {
        val fagsystemId = KravgrunnlagGenerator.nextPaddedId(6)
        val behandlingId = gjørBehandlingKlarTilRevurdering(fagsystemId)

        somSaksbehandler(SAKSBEHANDLER_IDENT) {
            behandlingApiController.behandlingOpprettRevurdering(
                behandlingId = behandlingId,
                revurderingDto = TilbakekrevingRevurderingDto(
                    revurderingsarsak = EtterKlageDto(
                        instans = RevurderingsinstansDto.Førsteinstansen,
                        begrunnelse = "Begrunnelse for revurdering",
                    ),
                ),
            )
        }

        val revurderingBehandlingId = behandlingIdFor(FagsystemDTO.TS, fagsystemId).shouldNotBeNull()
        somSaksbehandler(SAKSBEHANDLER_IDENT) {
            behandlingApiController.behandlingOppdaterRevurderingsarsak(
                behandlingId = revurderingBehandlingId,
                revurderingDto = TilbakekrevingRevurderingDto(
                    revurderingsarsak = FeilutbetaltBelopEndretDto(
                        instans = RevurderingsinstansDto.Førsteinstansen,
                        begrunnelse = "Begrunnelse for revurdering",
                    ),
                ),
            )
        }

        tilbakekreving(revurderingBehandlingId).frontendDtoForBehandling(revurderingBehandlingId, saksbehandlerContext(), false, BehandlerRolle.SAKSBEHANDLER) shouldNotBeNull {
            tilbakekrevingRevurdering shouldBe TilbakekrevingRevurderingDto(
                revurderingsarsak = FeilutbetaltBelopEndretDto(
                    instans = RevurderingsinstansDto.Førsteinstansen,
                    begrunnelse = "Begrunnelse for revurdering",
                ),
            )
        }
    }

    @ParameterizedTest
    @MethodSource("revurderingsårsakerUtenforFørsteinstansen")
    fun `opprettelse av revurdering feiler når det ikke er fra førsteinstansen`(revurderingsarsak: TilbakekrevingRevurderingsarsakDto) {
        val fagsystemId = KravgrunnlagGenerator.nextPaddedId(6)
        val behandlingId = gjørBehandlingKlarTilRevurdering(fagsystemId)

        shouldThrow<ModellFeil.UtenforScopeException> {
            somSaksbehandler(SAKSBEHANDLER_IDENT) {
                behandlingApiController.behandlingOpprettRevurdering(
                    behandlingId = behandlingId,
                    revurderingDto = TilbakekrevingRevurderingDto(
                        revurderingsarsak = revurderingsarsak,
                    ),
                )
            }
        }.shouldNotBeNull {
            tittel shouldBe "Kunne ikke opprette eller oppdatere revurderingen"
            melding shouldBe "Vi har ikke støtte for revurdering fra klageinstansen, trygderetten eller domstolen."
        }
    }

    @ParameterizedTest
    @MethodSource("revurderingsårsakerUtenforFørsteinstansen")
    fun `oppdatering av revurderingsårsak feiler når det ikke er fra førsteinstansen`(revurderingsarsak: TilbakekrevingRevurderingsarsakDto) {
        val fagsystemId = KravgrunnlagGenerator.nextPaddedId(6)
        val behandlingId = gjørBehandlingKlarTilRevurdering(fagsystemId)

        somSaksbehandler(SAKSBEHANDLER_IDENT) {
            behandlingApiController.behandlingOpprettRevurdering(
                behandlingId = behandlingId,
                revurderingDto = TilbakekrevingRevurderingDto(
                    revurderingsarsak = EtterKlageDto(
                        instans = RevurderingsinstansDto.Førsteinstansen,
                        begrunnelse = "Begrunnelse for revurdering",
                    ),
                ),
            )
        }

        shouldThrow<ModellFeil.UtenforScopeException> {
            somSaksbehandler(SAKSBEHANDLER_IDENT) {
                behandlingApiController.behandlingOppdaterRevurderingsarsak(
                    behandlingId = behandlingId,
                    revurderingDto = TilbakekrevingRevurderingDto(
                        revurderingsarsak = revurderingsarsak,
                    ),
                )
            }
        }.shouldNotBeNull {
            tittel shouldBe "Kunne ikke opprette eller oppdatere revurderingen"
            melding shouldBe "Vi har ikke støtte for revurdering fra klageinstansen, trygderetten eller domstolen."
        }
    }

    companion object {
        @JvmStatic
        fun revurderingsårsakerUtenforFørsteinstansen(): List<TilbakekrevingRevurderingsarsakDto> {
            return RevurderingsinstansDto.entries
                .filter { it != RevurderingsinstansDto.Førsteinstansen }
                .flatMap { instans ->
                    listOf(
                        EtterKlageDto(
                            instans = instans,
                            begrunnelse = "Begrunnelse for revurdering",
                        ),
                        FeilutbetaltBelopEndretDto(
                            instans = instans,
                            begrunnelse = "Begrunnelse for revurdering",
                        ),
                    )
                } + UtenKlageDto.Instans.entries
                .filter { it != UtenKlageDto.Instans.Førsteinstansen }
                .map { instans ->
                    UtenKlageDto(
                        instans = instans,
                        begrunnelse = "Begrunnelse for revurdering",
                    )
                }
        }
    }
}
