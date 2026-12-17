package no.nav.tilbakekreving.behandling

import io.kotest.assertions.throwables.shouldNotThrowAny
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import no.nav.tilbakekreving.LesContext
import no.nav.tilbakekreving.ModellTestdata.forårsaketAvNav
import no.nav.tilbakekreving.api.v1.dto.BehandlerRolle
import no.nav.tilbakekreving.api.v1.dto.Totrinnsstegsinfo
import no.nav.tilbakekreving.api.v2.Opprettelsesvalg
import no.nav.tilbakekreving.assertions.skalHaSteg
import no.nav.tilbakekreving.behandlerContext
import no.nav.tilbakekreving.behandling
import no.nav.tilbakekreving.behandling.saksbehandling.FatteVedtakSteg
import no.nav.tilbakekreving.behandling.saksbehandling.Foreldelsesteg
import no.nav.tilbakekreving.behandling.saksbehandling.vilkårsvurdering.NivåAvForståelse
import no.nav.tilbakekreving.beregning.BeregningTest.TestKravgrunnlagPeriode.Companion.kroner
import no.nav.tilbakekreving.beslutterContext
import no.nav.tilbakekreving.eksternFagsakBehandling
import no.nav.tilbakekreving.faktastegVurdering
import no.nav.tilbakekreving.fatteVedtakVurdering
import no.nav.tilbakekreving.feil.ModellFeil
import no.nav.tilbakekreving.foreldelseVurdering
import no.nav.tilbakekreving.kontrakter.behandlingskontroll.Behandlingssteg
import no.nav.tilbakekreving.kontrakter.behandlingskontroll.Behandlingsstegstatus
import no.nav.tilbakekreving.kontrakter.faktaomfeilutbetaling.HarBrukerUttaltSeg
import no.nav.tilbakekreving.kontrakter.frontend.models.GodTroDto
import no.nav.tilbakekreving.kontrakter.frontend.models.VilkaarsperiodeDto
import no.nav.tilbakekreving.kontrakter.frontend.models.VilkaarsvurderingForeldetDto
import no.nav.tilbakekreving.kontrakter.frontend.models.VilkaarsvurderingIkkeVurdertDto
import no.nav.tilbakekreving.kontrakter.periode.til
import no.nav.tilbakekreving.kravgrunnlag
import no.nav.tilbakekreving.kravgrunnlagPeriode
import no.nav.tilbakekreving.saksbehandler.Behandler
import no.nav.tilbakekreving.saksbehandlerContext
import no.nav.tilbakekreving.standardBrevmottakere
import no.nav.tilbakekreving.test.februar
import no.nav.tilbakekreving.test.forsettelig
import no.nav.tilbakekreving.test.januar
import no.nav.tilbakekreving.test.mars
import no.nav.tilbakekreving.tilstand.TilBehandling
import no.nav.tilbakekreving.ytelsesbeløp
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime

class BehandlingTest {
    val periode = 1.januar(2021) til 31.januar(2021)

    @Test
    fun `flytt behandling tilbake til fakta - nullstiller fakta`() {
        val behandling = behandling()

        behandling.faktastegFrontendDto(Opprettelsesvalg.OPPRETT_TILBAKEKREVING_UTEN_VARSEL, LocalDateTime.now()).vurderingAvBrukersUttalelse.beskrivelse shouldBe null
        behandling.faktastegFrontendDto(Opprettelsesvalg.OPPRETT_TILBAKEKREVING_UTEN_VARSEL, LocalDateTime.now()).vurderingAvBrukersUttalelse.harBrukerUttaltSeg shouldBe HarBrukerUttaltSeg.IKKE_VURDERT

        val faktasteg = faktastegVurdering(listOf(periode))
        behandling.medSaksbehandling(saksbehandlerContext()) {
            vurderFakta(faktasteg)
            behandling.faktastegFrontendDto(Opprettelsesvalg.OPPRETT_TILBAKEKREVING_UTEN_VARSEL, LocalDateTime.now()).vurderingAvBrukersUttalelse.beskrivelse shouldBe null
            behandling.faktastegFrontendDto(Opprettelsesvalg.OPPRETT_TILBAKEKREVING_UTEN_VARSEL, LocalDateTime.now()).vurderingAvBrukersUttalelse.harBrukerUttaltSeg shouldBe HarBrukerUttaltSeg.NEI
            behandling.tilFrontendDto(TilBehandling, saksbehandlerContext(), true, BehandlerRolle.BESLUTTER, true)
                .behandlingsstegsinfo.find { it.behandlingssteg == Behandlingssteg.FAKTA }
                .shouldNotBeNull()
                .behandlingsstegstatus shouldBe Behandlingsstegstatus.UTFØRT
            flyttTilbakeTilFakta()
        }

        behandling.faktastegFrontendDto(Opprettelsesvalg.OPPRETT_TILBAKEKREVING_UTEN_VARSEL, LocalDateTime.now()).vurderingAvBrukersUttalelse.beskrivelse shouldBe null
        behandling.faktastegFrontendDto(Opprettelsesvalg.OPPRETT_TILBAKEKREVING_UTEN_VARSEL, LocalDateTime.now()).vurderingAvBrukersUttalelse.harBrukerUttaltSeg shouldBe HarBrukerUttaltSeg.IKKE_VURDERT
    }

    @Test
    fun `flytt behandling tilbake til fakta - nullstiller foreldelse`() {
        val kravgrunnlag = kravgrunnlag()
        val revurdering = eksternFagsakBehandling()
        val behandling = behandling(kravgrunnlag, revurdering)
        behandling.medSaksbehandling(saksbehandlerContext()) {
            lagreForhåndsvarselUnntak(
                BegrunnelseForUnntak.ÅPENBART_UNØDVENDIG,
                "Forhåndsvarsel er ikke nødvendig i testen",
            )
            lagreUttalelse(UttalelseVurdering.JA, null, null)
            vurderFakta(faktastegVurdering(listOf(periode)))
            vurderForeldelse(periode, Foreldelsesteg.Vurdering.Foreldet("Begrunnelse", null))
            behandling.foreldelsesteg.tilFrontendDto(kravgrunnlag, revurdering).foreldetPerioder.first().begrunnelse shouldBe "Begrunnelse"
            flyttTilbakeTilFakta()
        }

        behandling.foreldelsesteg.tilFrontendDto(kravgrunnlag, revurdering).foreldetPerioder.first().begrunnelse shouldBe null
    }

    @Test
    fun `flytt behandling tilbake til fakta - nullstiller vilkårsvurderingen`() {
        val behandling = behandling()
        behandling.medSaksbehandling(saksbehandlerContext()) {
            lagreForhåndsvarselUnntak(
                BegrunnelseForUnntak.ÅPENBART_UNØDVENDIG,
                "Forhåndsvarsel er ikke nødvendig i testen",
            )
            lagreUttalelse(UttalelseVurdering.JA, null, null)
            vurderFakta(faktastegVurdering(listOf(periode)))
            vurderForeldelse(periode, Foreldelsesteg.Vurdering.IkkeForeldet("Begrunnelse"))
            vurderVilkår(periode, forårsaketAvNav().burdeForstått(aktsomhet = forsettelig()))
            behandling.vilkårsvurderingsstegDto.tilFrontendDto(saksbehandlerContext()).perioder.first().begrunnelse.shouldNotBeNull()
            flyttTilbakeTilFakta()
        }

        behandling.vilkårsvurderingsstegDto.tilFrontendDto(saksbehandlerContext()).perioder.first().begrunnelse shouldBe null
    }

    @Test
    fun `vedtak kan endres etter alle tilbakeførte vurderinger er gjennomgått`() {
        val behandling = behandling()
        behandling.medSaksbehandling(saksbehandlerContext()) {
            vurderFakta(faktastegVurdering())
            lagreForhåndsvarselUnntak(
                BegrunnelseForUnntak.ÅPENBART_UNØDVENDIG,
                "Forhåndsvarsel er ikke nødvendig i testen",
            )
            vurderForeldelse(periode, foreldelseVurdering())
            vurderVilkår(periode, forårsaketAvNav().godTro())
            behandling.tilFrontendDto(TilBehandling, saksbehandlerContext(), true, BehandlerRolle.BESLUTTER, true).kanEndres shouldBe true
            foreslåVedtak(standardBrevmottakere())
        }

        behandling.medSaksbehandling(beslutterContext()) {
            fatteVedtak(
                fatteVedtakVurdering(
                    Behandlingssteg.FAKTA to FatteVedtakSteg.Vurdering.Underkjent("Må vurderes på nytt"),
                ),
            )
        }
        behandling.tilFrontendDto(TilBehandling, saksbehandlerContext(), true, BehandlerRolle.BESLUTTER, true).kanEndres shouldBe true

        behandling.medSaksbehandling(saksbehandlerContext()) {
            vurderFakta(faktastegVurdering())
            behandling.tilFrontendDto(TilBehandling, saksbehandlerContext(), true, BehandlerRolle.BESLUTTER, true).kanEndres shouldBe true
            foreslåVedtak(standardBrevmottakere())
        }
        behandling.tilFrontendDto(TilBehandling, saksbehandlerContext(), true, BehandlerRolle.BESLUTTER, true).kanEndres shouldBe false

        behandling.medSaksbehandling(beslutterContext()) { fatteVedtak(fatteVedtakVurdering()) }
        behandling.tilFrontendDto(TilBehandling, saksbehandlerContext(), true, BehandlerRolle.BESLUTTER, true).kanEndres shouldBe false
    }

    @Test
    fun `andre saksbehandlere skal kunne gjøre vurderinger på vedtak som er underkjent`() {
        val behandling = behandling()
        behandling.medSaksbehandling(saksbehandlerContext()) {
            vurderFakta(faktastegVurdering())
            lagreForhåndsvarselUnntak(
                BegrunnelseForUnntak.ÅPENBART_UNØDVENDIG,
                "Forhåndsvarsel er ikke nødvendig i testen",
            )
            vurderForeldelse(periode, foreldelseVurdering())
            vurderVilkår(periode, forårsaketAvNav().godTro())
            behandling.tilFrontendDto(TilBehandling, saksbehandlerContext(), true, BehandlerRolle.BESLUTTER, true).kanEndres shouldBe true
            foreslåVedtak(standardBrevmottakere())
        }

        behandling.medSaksbehandling(beslutterContext()) {
            fatteVedtak(
                fatteVedtakVurdering(
                    Behandlingssteg.FAKTA to FatteVedtakSteg.Vurdering.Underkjent("Må vurderes på nytt"),
                ),
            )
        }
        behandling.tilFrontendDto(TilBehandling, behandlerContext(Behandler.Saksbehandler("Z222222")), true, BehandlerRolle.BESLUTTER, true).kanEndres shouldBe true
    }

    @Test
    fun `behandling sendt til godkjenning etter underkjenning skal ikke beholde vurdering`() {
        val behandling = behandling()
        behandling.medSaksbehandling(saksbehandlerContext()) {
            vurderFakta(faktastegVurdering())
            lagreForhåndsvarselUnntak(
                BegrunnelseForUnntak.ÅPENBART_UNØDVENDIG,
                "Forhåndsvarsel er ikke nødvendig i testen",
            )
            vurderForeldelse(periode, foreldelseVurdering())
            vurderVilkår(periode, forårsaketAvNav().godTro())
            behandling.tilFrontendDto(TilBehandling, saksbehandlerContext(), true, BehandlerRolle.BESLUTTER, true).kanEndres shouldBe true
            foreslåVedtak(standardBrevmottakere())
        }

        behandling.medSaksbehandling(beslutterContext()) {
            fatteVedtak(
                fatteVedtakVurdering(
                    Behandlingssteg.FAKTA to FatteVedtakSteg.Vurdering.Underkjent("Må vurderes på nytt"),
                ),
            )
        }

        behandling.medSaksbehandling(saksbehandlerContext()) {
            vurderFakta(faktastegVurdering())
            foreslåVedtak(standardBrevmottakere())
        }
        val frontendDto = behandling.tilFrontendDto(TilBehandling, saksbehandlerContext(), true, BehandlerRolle.BESLUTTER, true)

        val fatteVedtakSteg = frontendDto.behandlingsstegsinfo.skalHaSteg(Behandlingssteg.FATTE_VEDTAK)
        fatteVedtakSteg.behandlingsstegstatus shouldBe Behandlingsstegstatus.KLAR
        behandling.fatteVedtakStegDto.tilFrontendDto(saksbehandlerContext()).totrinnsstegsinfo shouldBe listOf(
            Totrinnsstegsinfo(
                behandlingssteg = Behandlingssteg.FAKTA,
                godkjent = null,
                begrunnelse = null,
            ),
            Totrinnsstegsinfo(
                behandlingssteg = Behandlingssteg.FORHÅNDSVARSEL,
                godkjent = null,
                begrunnelse = null,
            ),
            Totrinnsstegsinfo(
                behandlingssteg = Behandlingssteg.FORELDELSE,
                godkjent = null,
                begrunnelse = null,
            ),
            Totrinnsstegsinfo(
                behandlingssteg = Behandlingssteg.VILKÅRSVURDERING,
                godkjent = null,
                begrunnelse = null,
            ),
            Totrinnsstegsinfo(
                behandlingssteg = Behandlingssteg.FORESLÅ_VEDTAK,
                godkjent = null,
                begrunnelse = null,
            ),
        )
    }

    @Test
    fun `kan ikke sende tilbake til beslutter om en av vurderingene ikke er fullstendige`() {
        val behandling = behandling()
        behandling.medSaksbehandling(saksbehandlerContext()) {
            vurderFakta(faktastegVurdering())
            lagreForhåndsvarselUnntak(
                BegrunnelseForUnntak.ÅPENBART_UNØDVENDIG,
                "Forhåndsvarsel er ikke nødvendig i testen",
            )
            vurderForeldelse(periode, foreldelseVurdering())
            vurderVilkår(periode, forårsaketAvNav().godTro())
            foreslåVedtak(standardBrevmottakere())
        }

        behandling.medSaksbehandling(beslutterContext()) {
            fatteVedtak(
                fatteVedtakVurdering(
                    Behandlingssteg.FAKTA to FatteVedtakSteg.Vurdering.Underkjent("Må vurderes på nytt"),
                ),
            )
        }

        val exception = shouldThrow<ModellFeil.UgyldigOperasjonException> {
            behandling.medSaksbehandling(saksbehandlerContext()) { foreslåVedtak(standardBrevmottakere()) }
        }
        exception.message shouldBe "Du må gjøre en ny vurdering av fakta før du kan sende vedtaket til godkjenning hos beslutter"
    }

    @Test
    fun `kan ikke sende tilbake til beslutter om en av vurderingene ikke er fullstendige - flere steg`() {
        val behandling = behandling()
        behandling.medSaksbehandling(saksbehandlerContext()) {
            vurderFakta(faktastegVurdering())
            lagreForhåndsvarselUnntak(
                BegrunnelseForUnntak.ÅPENBART_UNØDVENDIG,
                "Forhåndsvarsel er ikke nødvendig i testen",
            )
            vurderForeldelse(periode, foreldelseVurdering())
            vurderVilkår(periode, forårsaketAvNav().godTro())
            foreslåVedtak(standardBrevmottakere())
        }

        behandling.medSaksbehandling(beslutterContext()) {
            fatteVedtak(
                fatteVedtakVurdering(
                    Behandlingssteg.FAKTA to FatteVedtakSteg.Vurdering.Underkjent("Må vurderes på nytt"),
                    Behandlingssteg.FORELDELSE to FatteVedtakSteg.Vurdering.Underkjent("Må vurderes på nytt"),
                    Behandlingssteg.VILKÅRSVURDERING to FatteVedtakSteg.Vurdering.Underkjent("Må vurderes på nytt"),
                ),
            )
        }

        val exception = shouldThrow<ModellFeil.UgyldigOperasjonException> {
            behandling.medSaksbehandling(saksbehandlerContext()) { foreslåVedtak(standardBrevmottakere()) }
        }
        exception.message shouldBe "Du må gjøre en ny vurdering av fakta, foreldelse og vilkår før du kan sende vedtaket til godkjenning hos beslutter"
    }

    @Test
    fun `henter riktig vilkårsvurdering når det ikke er vurdert enda gjennom ny DTO`() {
        val behandling = behandling()
        val saksbehandlerContext = saksbehandlerContext()
        behandling.medSaksbehandling(saksbehandlerContext) {
            vurderFakta(faktastegVurdering())
            lagreForhåndsvarselUnntak(
                BegrunnelseForUnntak.ÅPENBART_UNØDVENDIG,
                "Forhåndsvarsel er ikke nødvendig i testen",
            )
            vurderForeldelse(periode, foreldelseVurdering())
        }

        behandling.vilkårsvurderingDto(
            LesContext(
                behandler = saksbehandlerContext.behandler,
                features = saksbehandlerContext.features,
                klokke = saksbehandlerContext.klokke,
            ),
        ).shouldNotBeNull {
            ferdigvurdert shouldBe false
            erUnder4xRettsgebyr shouldBe true
            vilkårsperioder.size shouldBe 1
            vilkårsperioder.first().feilutbetaltBeløp shouldBe 2000
            vilkårsperioder.first().delresultat shouldBe VilkaarsperiodeDto.Delresultat.FULL_TILBAKEKREVING
            vilkårsperioder.first().fakta.rettsligGrunnlag.size shouldBe 0
            vilkårsperioder.first().simulertBeløp shouldBe 2000
            vilkårsperioder.first().vilkårsvurdering.valg.shouldBeInstanceOf<VilkaarsvurderingIkkeVurdertDto>()
        }
    }

    @Test
    fun `ny vilkårsvurdering, henter riktig delresultat`() {
        val behandling = behandling(kravgrunnlag = kravgrunnlag(perioder = listOf(kravgrunnlagPeriode(), kravgrunnlagPeriode(periode = 1.mars(2022) til 31.mars(2022)))))
        val saksbehandlerContext = saksbehandlerContext()
        behandling.medSaksbehandling(saksbehandlerContext) {
            vurderFakta(faktastegVurdering())
            lagreForhåndsvarselUnntak(
                BegrunnelseForUnntak.ÅPENBART_UNØDVENDIG,
                "Forhåndsvarsel er ikke nødvendig i testen",
            )
            vurderForeldelse(periode, foreldelseVurdering())
        }

        val vilkårsvurderingDto = behandling.vilkårsvurderingDto(
            LesContext(
                behandler = saksbehandlerContext.behandler,
                features = saksbehandlerContext.features,
                klokke = saksbehandlerContext.klokke,
            ),
        )

        val delbarPerioder = vilkårsvurderingDto?.vilkårsperioder?.first()?.vilkårsvurdering?.delbarePerioder
        delbarPerioder?.size shouldBe 2

        behandling.medSaksbehandling(saksbehandlerContext) { splittVilkårsvurdering(delbarPerioder!!.last().periodeId) }

        val vurdertFørstePeriode = behandling.medSaksbehandling(
            saksbehandlerContext,
        ) {
            lagreVilkårsvurdering(
                periodeId = delbarPerioder!!.last().periodeId,
                vurdering = NivåAvForståelse.GodTro(
                    beløpIBehold = NivåAvForståelse.GodTro.BeløpIBehold.Nei(
                        begrunnelse = "Begrunnelse for beløp ikke er i behold",
                    ),
                    begrunnelse = "Begrunnelse for god tro",
                    begrunnelseForGodTro = "Begrunnelse for god tro, ny",
                ),
            )
        }

        val deltVilkårsPeriode = behandling.vilkårsvurderingDto(
            LesContext(
                behandler = saksbehandlerContext.behandler,
                features = saksbehandlerContext.features,
                klokke = saksbehandlerContext.klokke,
            ),
        )

        deltVilkårsPeriode.vilkårsperioder.size shouldBe 2

        deltVilkårsPeriode.shouldNotBeNull {
            ferdigvurdert shouldBe false
            erUnder4xRettsgebyr shouldBe true
            vilkårsperioder.size shouldBe 2
            vilkårsperioder.first().vilkårsvurdering.delbarePerioder.size shouldBe 1
            vilkårsperioder.first().feilutbetaltBeløp shouldBe 2000
            vilkårsperioder.first().delresultat shouldBe VilkaarsperiodeDto.Delresultat.FULL_TILBAKEKREVING
            vilkårsperioder.first().fakta.rettsligGrunnlag.size shouldBe 0
            vilkårsperioder.first().simulertBeløp shouldBe 2000
            vilkårsperioder.first().vilkårsvurdering.valg.shouldBeInstanceOf<VilkaarsvurderingIkkeVurdertDto>()

            vilkårsperioder.last().vilkårsvurdering.delbarePerioder.size shouldBe 1
            vilkårsperioder.last().feilutbetaltBeløp shouldBe 2000
            vilkårsperioder.last().delresultat shouldBe VilkaarsperiodeDto.Delresultat.INGEN_TILBAKEKREVING
            vilkårsperioder.last().fakta.rettsligGrunnlag.size shouldBe 0
            vilkårsperioder.last().simulertBeløp shouldBe 0
            vilkårsperioder.last().vilkårsvurdering.valg.shouldBeInstanceOf<GodTroDto>()
        }
    }

    @Test
    fun `foreldet periode er fjernet fra vilkårsvurderissteg`() {
        val foreldetPeriode1 = 1.januar(2021) til 31.januar(2021)
        val ikkeForeldetPeriode = 1.februar(2025) til 28.februar(2025)

        val behandling = behandling(
            kravgrunnlag = kravgrunnlag(
                perioder = mutableListOf(
                    kravgrunnlagPeriode(periode = foreldetPeriode1),
                    kravgrunnlagPeriode(periode = ikkeForeldetPeriode),
                ),
            ),
        )

        behandling.medSaksbehandling(saksbehandlerContext()) {
            vurderFakta(faktastegVurdering())
            lagreForhåndsvarselUnntak(
                BegrunnelseForUnntak.ÅPENBART_UNØDVENDIG,
                "Forhåndsvarsel er ikke nødvendig i testen",
            )
            vurderForeldelse(foreldetPeriode1, Foreldelsesteg.Vurdering.Foreldet("Begrunnelse", LocalDate.now()))
            vurderForeldelse(ikkeForeldetPeriode, Foreldelsesteg.Vurdering.IkkeForeldet("Ikke foreldet"))
        }

        shouldThrow<ModellFeil.UgyldigOperasjonException> {
            behandling.medSaksbehandling(saksbehandlerContext()) {
                vurderVilkår(
                    periode = foreldetPeriode1,
                    vurdering = forårsaketAvNav().godTro(),
                )
            }
        }.melding shouldContain "Fant ingen Vilkårsvurderingsperiode for periode "
    }

    @Test
    fun `foreldet periode er med i VilkaarDto for frontend bruk`() {
        val foreldetPeriode1 = 1.januar(2021) til 31.januar(2021)
        val ikkeForeldetPeriode = 1.februar(2025) til 28.februar(2025)
        val saksbehandlerContext = saksbehandlerContext()

        val behandling = behandling(
            kravgrunnlag = kravgrunnlag(
                perioder = mutableListOf(
                    kravgrunnlagPeriode(periode = foreldetPeriode1),
                    kravgrunnlagPeriode(periode = ikkeForeldetPeriode),
                ),
            ),
        )

        behandling.medSaksbehandling(saksbehandlerContext) {
            vurderFakta(faktastegVurdering())
            lagreForhåndsvarselUnntak(
                BegrunnelseForUnntak.ÅPENBART_UNØDVENDIG,
                "Forhåndsvarsel er ikke nødvendig i testen",
            )
            vurderForeldelse(foreldetPeriode1, Foreldelsesteg.Vurdering.Foreldet("Begrunnelse", LocalDate.now()))
            vurderForeldelse(ikkeForeldetPeriode, Foreldelsesteg.Vurdering.IkkeForeldet("Ikke foreldet"))
        }

        behandling.vilkårsvurderingDto(
            LesContext(
                behandler = saksbehandlerContext.behandler,
                features = saksbehandlerContext.features,
                klokke = saksbehandlerContext.klokke,
            ),
        ).shouldNotBeNull {
            vilkårsperioder.size shouldBe 2
            vilkårsperioder.first().vilkårsvurdering.fom shouldBe 1.januar(2021)
            vilkårsperioder.first().vilkårsvurdering.tom shouldBe 31.januar(2021)
            vilkårsperioder.first().vilkårsvurdering.valg.shouldBeInstanceOf<VilkaarsvurderingForeldetDto>()
            vilkårsperioder.last().vilkårsvurdering.fom shouldBe 1.februar(2025)
            vilkårsperioder.last().vilkårsvurdering.tom shouldBe 28.februar(2025)
            vilkårsperioder.last().vilkårsvurdering.valg.shouldBeInstanceOf<VilkaarsvurderingIkkeVurdertDto>()
        }
    }

    @Test
    fun `blanding av foreldede og ikke foreldede perioder`() {
        val foreldetPeriode1 = 1.januar(2025) til 31.januar(2025)
        val ikkeForeldetPeriode = 1.februar(2025) til 28.februar(2025)
        val foreldetPeriode2 = 1.mars(2025) til 31.mars(2025)
        val saksbehandlerContext = saksbehandlerContext()

        val behandling = behandling(
            kravgrunnlag = kravgrunnlag(
                perioder = mutableListOf(
                    kravgrunnlagPeriode(periode = foreldetPeriode1),
                    kravgrunnlagPeriode(periode = ikkeForeldetPeriode),
                    kravgrunnlagPeriode(periode = foreldetPeriode2),
                ),
            ),
        )

        behandling.medSaksbehandling(saksbehandlerContext) {
            vurderFakta(faktastegVurdering())
            lagreForhåndsvarselUnntak(
                BegrunnelseForUnntak.ÅPENBART_UNØDVENDIG,
                "Forhåndsvarsel er ikke nødvendig i testen",
            )
            vurderForeldelse(foreldetPeriode1, Foreldelsesteg.Vurdering.Foreldet("Begrunnelse", LocalDate.now()))
            vurderForeldelse(ikkeForeldetPeriode, Foreldelsesteg.Vurdering.IkkeForeldet("Ikke foreldet"))
            vurderForeldelse(foreldetPeriode2, Foreldelsesteg.Vurdering.Foreldet("Begrunnelse", LocalDate.now()))
        }

        behandling.vilkårsvurderingDto(
            LesContext(
                behandler = saksbehandlerContext.behandler,
                features = saksbehandlerContext.features,
                klokke = saksbehandlerContext.klokke,
            ),
        ).shouldNotBeNull {
            vilkårsperioder.size shouldBe 3
            vilkårsperioder.first().vilkårsvurdering.valg.shouldBeInstanceOf<VilkaarsvurderingForeldetDto>()
            vilkårsperioder[1].vilkårsvurdering.valg.shouldBeInstanceOf<VilkaarsvurderingIkkeVurdertDto>()
            vilkårsperioder.last().vilkårsvurdering.valg.shouldBeInstanceOf<VilkaarsvurderingForeldetDto>()
        }
    }

    @Test
    fun `påfølgende forldede perioder blir slått sammen`() {
        val foreldetPeriode1 = 1.januar(2025) til 31.januar(2025)
        val foreldetPeriode2 = 1.februar(2025) til 28.februar(2025)
        val ikkeForeldetPeriode = 1.mars(2025) til 31.mars(2025)
        val saksbehandlerContext = saksbehandlerContext()

        val behandling = behandling(
            kravgrunnlag = kravgrunnlag(
                perioder = mutableListOf(
                    kravgrunnlagPeriode(periode = foreldetPeriode1),
                    kravgrunnlagPeriode(periode = foreldetPeriode2),
                    kravgrunnlagPeriode(periode = ikkeForeldetPeriode),
                ),
            ),
        )

        behandling.medSaksbehandling(saksbehandlerContext) {
            vurderFakta(faktastegVurdering())
            lagreForhåndsvarselUnntak(
                BegrunnelseForUnntak.ÅPENBART_UNØDVENDIG,
                "Forhåndsvarsel er ikke nødvendig i testen",
            )
            vurderForeldelse(foreldetPeriode1, Foreldelsesteg.Vurdering.Foreldet("Begrunnelse", LocalDate.now()))
            vurderForeldelse(foreldetPeriode2, Foreldelsesteg.Vurdering.Foreldet("Begrunnelse", LocalDate.now()))
            vurderForeldelse(ikkeForeldetPeriode, Foreldelsesteg.Vurdering.IkkeForeldet("Ikke foreldet"))
        }

        behandling.vilkårsvurderingDto(
            LesContext(
                behandler = saksbehandlerContext.behandler,
                features = saksbehandlerContext.features,
                klokke = saksbehandlerContext.klokke,
            ),
        ).shouldNotBeNull {
            vilkårsperioder.size shouldBe 2
            vilkårsperioder.first().vilkårsvurdering.valg.shouldBeInstanceOf<VilkaarsvurderingForeldetDto>()
            vilkårsperioder.first().vilkårsvurdering.fom shouldBe 1.januar(2025)
            vilkårsperioder.first().vilkårsvurdering.tom shouldBe 28.februar(2025)
            vilkårsperioder.last().vilkårsvurdering.valg.shouldBeInstanceOf<VilkaarsvurderingIkkeVurdertDto>()
            vilkårsperioder.last().vilkårsvurdering.fom shouldBe 1.mars(2025)
            vilkårsperioder.last().vilkårsvurdering.tom shouldBe 31.mars(2025)
        }
    }

    @Test
    fun `perioden som vurderes som tilleggsfrist etter foreldet legges til i vilkårsvurderissteg`() {
        val foreldetPeriode1 = 1.januar(2021) til 31.januar(2021)
        val foreldetPeriode2 = 1.mars(2021) til 31.mars(2021)
        val ikkeForeldetPeriode = 1.februar(2025) til 28.februar(2025)

        val behandling = behandling(
            kravgrunnlag = kravgrunnlag(
                perioder = mutableListOf(
                    kravgrunnlagPeriode(
                        periode = foreldetPeriode1,
                        ytelsesbeløp(2000.kroner, 3000.kroner),
                    ),
                    kravgrunnlagPeriode(
                        periode = foreldetPeriode2,
                        ytelsesbeløp(10000.kroner, 30000.kroner),
                    ),
                    kravgrunnlagPeriode(periode = ikkeForeldetPeriode),
                ),
            ),
        )
        val saksbehandlerContext = saksbehandlerContext()

        behandling.medSaksbehandling(saksbehandlerContext) {
            vurderFakta(faktastegVurdering())
            lagreForhåndsvarselUnntak(
                BegrunnelseForUnntak.ÅPENBART_UNØDVENDIG,
                "Forhåndsvarsel er ikke nødvendig i testen",
            )
            vurderForeldelse(foreldetPeriode1, Foreldelsesteg.Vurdering.Foreldet("Begrunnelse", LocalDate.now()))
            vurderForeldelse(foreldetPeriode2, Foreldelsesteg.Vurdering.Foreldet("Begrunnelse", LocalDate.now()))
            vurderForeldelse(ikkeForeldetPeriode, Foreldelsesteg.Vurdering.IkkeForeldet("Ikke foreldet"))
        }

        behandling.medSaksbehandling(saksbehandlerContext) {
            vurderForeldelse(foreldetPeriode2, Foreldelsesteg.Vurdering.Tilleggsfrist(LocalDate.now().plusMonths(2), LocalDate.now()))
        }

        val vilkårDtoEtterVurdertTilleggsfrist = behandling.vilkårsvurderingDto(
            LesContext(
                behandler = saksbehandlerContext.behandler,
                features = saksbehandlerContext.features,
                klokke = saksbehandlerContext.klokke,
            ),
        )

        vilkårDtoEtterVurdertTilleggsfrist.vilkårsperioder.shouldHaveSize(2)
        vilkårDtoEtterVurdertTilleggsfrist.vilkårsperioder[0].shouldNotBeNull {
            vilkårsvurdering.fom shouldBe 1.januar(2021)
            vilkårsvurdering.tom shouldBe 31.januar(2021)
            vilkårsvurdering.valg.shouldBeInstanceOf<VilkaarsvurderingForeldetDto>()
        }
        vilkårDtoEtterVurdertTilleggsfrist.vilkårsperioder[1].shouldNotBeNull {
            vilkårsvurdering.fom shouldBe 1.mars(2021)
            vilkårsvurdering.tom shouldBe 28.februar(2025)
            vilkårsvurdering.valg.shouldBeInstanceOf<VilkaarsvurderingIkkeVurdertDto>()
            vilkårsvurdering.delbarePerioder.shouldHaveSize(2)
        }
    }

    @Test
    fun `perioden som er vurdert foreldet, vurderes på nytt som foreldet`() {
        val foreldetPeriode = 1.januar(2021) til 31.januar(2021)

        val behandling = behandling(
            kravgrunnlag = kravgrunnlag(
                perioder = mutableListOf(
                    kravgrunnlagPeriode(periode = foreldetPeriode),
                ),
            ),
        )

        behandling.medSaksbehandling(saksbehandlerContext()) {
            vurderFakta(faktastegVurdering())
            lagreForhåndsvarselUnntak(
                BegrunnelseForUnntak.ÅPENBART_UNØDVENDIG,
                "Forhåndsvarsel er ikke nødvendig i testen",
            )
            vurderForeldelse(foreldetPeriode, Foreldelsesteg.Vurdering.Foreldet("Begrunnelse", LocalDate.now()))
        }

        shouldNotThrowAny {
            behandling.medSaksbehandling(saksbehandlerContext()) {
                vurderForeldelse(foreldetPeriode, Foreldelsesteg.Vurdering.Foreldet("Oppdatert begrunnelse", LocalDate.now()))
            }
        }
    }
}
