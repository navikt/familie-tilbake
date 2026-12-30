package no.nav.tilbakekreving.e2e.brev

import com.fasterxml.jackson.module.kotlin.convertValue
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldMatchEach
import io.kotest.matchers.equality.shouldBeEqualToIgnoringFields
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import no.nav.familie.tilbake.kontrakter.objectMapper
import no.nav.tilbakekreving.Testdata
import no.nav.tilbakekreving.api.v1.dto.VilkårsvurderingsperiodeDto
import no.nav.tilbakekreving.api.v2.PeriodeDto
import no.nav.tilbakekreving.api.v2.fagsystem.svar.FagsysteminfoSvarHendelse
import no.nav.tilbakekreving.breeeev.begrunnelse.Forklaringstekster
import no.nav.tilbakekreving.breeeev.begrunnelse.MeldingTilSaksbehandler
import no.nav.tilbakekreving.breeeev.begrunnelse.VilkårsvurderingBegrunnelse
import no.nav.tilbakekreving.brev.Vedtaksbrev
import no.nav.tilbakekreving.brev.vedtaksbrev.BrevFormatterer.tilDto
import no.nav.tilbakekreving.builders.VilkårsvurderingDtoBuilder.forårsaketAvBruker
import no.nav.tilbakekreving.builders.VilkårsvurderingDtoBuilder.forårsaketAvNav
import no.nav.tilbakekreving.e2e.BehandlingsstegGenerator
import no.nav.tilbakekreving.e2e.KravgrunnlagGenerator
import no.nav.tilbakekreving.e2e.KravgrunnlagGenerator.standardPeriode
import no.nav.tilbakekreving.e2e.TilbakekrevingE2EBase
import no.nav.tilbakekreving.fagsystem.Ytelse
import no.nav.tilbakekreving.kontrakter.frontend.models.AvsnittDto
import no.nav.tilbakekreving.kontrakter.frontend.models.DelerDto
import no.nav.tilbakekreving.kontrakter.frontend.models.GodTroDto
import no.nav.tilbakekreving.kontrakter.frontend.models.HeleDto
import no.nav.tilbakekreving.kontrakter.frontend.models.HovedavsnittDto
import no.nav.tilbakekreving.kontrakter.frontend.models.MomentDto
import no.nav.tilbakekreving.kontrakter.frontend.models.RentekstElementDto
import no.nav.tilbakekreving.kontrakter.frontend.models.SkalIkkeReduseresDto
import no.nav.tilbakekreving.kontrakter.frontend.models.SkalReduseresDto
import no.nav.tilbakekreving.kontrakter.frontend.models.SplittPeriodeDto
import no.nav.tilbakekreving.kontrakter.frontend.models.VedtaksbrevDataDto
import no.nav.tilbakekreving.kontrakter.frontend.models.VedtaksbrevRedigerbareDataUpdateDto
import no.nav.tilbakekreving.kontrakter.frontend.models.VilkaarsvurderingDto
import no.nav.tilbakekreving.kontrakter.periode.til
import no.nav.tilbakekreving.kontrakter.ytelse.FagsystemDTO
import no.nav.tilbakekreving.test.FellesTestdata.BESLUTTER_IDENT
import no.nav.tilbakekreving.test.FellesTestdata.SAKSBEHANDLER_IDENT
import no.nav.tilbakekreving.test.februar
import no.nav.tilbakekreving.test.hundreProsentReduksjon
import no.nav.tilbakekreving.test.ingenReduksjon
import no.nav.tilbakekreving.test.januar
import no.nav.tilbakekreving.test.mars
import no.nav.tilbakekreving.test.over4Rettsgebyr
import no.nav.tilbakekreving.test.skalIkkeUnnlates
import no.nav.tilbakekreving.util.kroner
import org.junit.jupiter.api.Disabled
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import java.util.UUID

class VedtaksbrevE2ETest : TilbakekrevingE2EBase() {
    @Test
    @Disabled
    fun `vedtaksbrev sendes og lagres riktig i DB`() {
        val fagsystemId = KravgrunnlagGenerator.nextPaddedId(6)
        sendKravgrunnlagOgAvventLesing(
            kravgrunnlag = KravgrunnlagGenerator.forTilleggsstønader(
                fagsystemId = fagsystemId,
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
        somSaksbehandler(SAKSBEHANDLER_IDENT) {
            behandlingApiController.behandlingForeslaaVedtak(behandlingId, BehandlingsstegGenerator.lagForeslåVedtakVurdering())
        }
        utførSteg(
            ident = BESLUTTER_IDENT,
            behandlingId = behandlingId,
            stegData = BehandlingsstegGenerator.lagGodkjennVedtakVurdering(),
        )

        tilbakekreving(behandlingId).shouldNotBeNull {
            brevHistorikk.nåværende().entry.shouldBeInstanceOf<Vedtaksbrev>()
        }
    }

    @MethodSource("lagreOgGjenopprett")
    @ParameterizedTest
    fun `opprettelse og gjenopprettelse gir samme data for brev`(
        vurdering: VilkårsvurderingsperiodeDto,
        assertions: AvsnittAssertions,
    ) {
        val fagsystemId = KravgrunnlagGenerator.nextPaddedId(6)
        sendKravgrunnlagOgAvventLesing(
            kravgrunnlag = KravgrunnlagGenerator.forTilleggsstønader(
                fagsystemId = fagsystemId,
            ),
        )
        fagsystemIntegrasjonService.håndter(
            ytelse = Ytelse.Tilleggsstønad,
            fagsysteminfo = Testdata.fagsysteminfoSvar(
                fagsystemId = fagsystemId,
                utvidPerioder = listOf(
                    FagsysteminfoSvarHendelse.UtvidetPeriodeDto(
                        kravgrunnlagPeriode = PeriodeDto(1.januar(2021), 1.januar(2021)),
                        vedtaksperiode = PeriodeDto(1.januar(2021), 31.januar(2021)),
                    ),
                ),
            ),
        )

        val behandlingId = behandlingIdFor(FagsystemDTO.TS, fagsystemId).shouldNotBeNull()
        lagreUttalelse(behandlingId, uttalelse = "Jeg svindlet NAV")

        somSaksbehandler(SAKSBEHANDLER_IDENT) {
            behandlingApiController.behandlingOppdaterFakta(
                behandlingId = behandlingId.toString(),
                oppdaterFaktaOmFeilutbetalingDto = BehandlingsstegGenerator.lagFaktastegVurderingFritekst(allePeriodeIder(behandlingId)),
            )
        }
        utførSteg(
            behandlingId = behandlingId,
            stegData = BehandlingsstegGenerator.lagIkkeForeldetVurdering(1.januar(2021) til 31.januar(2021)),
        )
        håndterVilkårsvurdering(
            ident = SAKSBEHANDLER_IDENT,
            behandlingId = behandlingId,
            vurderinger = arrayOf(vurdering),
        )
        val avsnittFørOppdatering = somSaksbehandler(SAKSBEHANDLER_IDENT) {
            behandlingApiController.behandlingHentVedtaksbrev(behandlingId.toString()).body.shouldNotBeNull()
        }
        avsnittFørOppdatering.hovedavsnitt shouldBe assertions.hovedavsnitt
        avsnittFørOppdatering.avsnitt!!.shouldMatchEach(assertions.periodeAvsnitt) { actual, expected ->
            actual.shouldBeEqualToIgnoringFields(expected, AvsnittDto::id, AvsnittDto::underavsnitt, AvsnittDto::meldingerTilSaksbehandler)
            actual.meldingerTilSaksbehandler shouldContainExactly expected.meldingerTilSaksbehandler
            actual.underavsnitt shouldContainExactly expected.underavsnitt
        }

        val avsnittEtterOppdatering = somSaksbehandler(SAKSBEHANDLER_IDENT) {
            behandlingApiController.behandlingOppdaterVedtaksbrev(
                behandlingId = behandlingId,
                vedtaksbrevRedigerbareDataUpdateDto = objectMapper.convertValue<VedtaksbrevRedigerbareDataUpdateDto>(avsnittFørOppdatering),
            )

            behandlingApiController.behandlingHentVedtaksbrev(behandlingId.toString()).body.shouldNotBeNull()
        }
        avsnittEtterOppdatering.shouldBeEqualToIgnoringFields(
            avsnittFørOppdatering,
            VedtaksbrevDataDto::sistOppdatert,
            VedtaksbrevDataDto::avsnitt,
        )
        avsnittEtterOppdatering.avsnitt!!.shouldMatchEach(avsnittFørOppdatering.avsnitt!!) { actual, expected ->
            actual.shouldBeEqualToIgnoringFields(expected, AvsnittDto::underavsnitt, AvsnittDto::meldingerTilSaksbehandler, AvsnittDto::id)
            actual.meldingerTilSaksbehandler shouldContainExactly expected.meldingerTilSaksbehandler
            actual.underavsnitt shouldContainExactly expected.underavsnitt
        }
    }

    @Test
    fun `beholder avsnitt-id ved endring av vilkårsvurdering`() {
        val fagsystemId = KravgrunnlagGenerator.nextPaddedId(6)
        sendKravgrunnlagOgAvventLesing(
            kravgrunnlag = KravgrunnlagGenerator.forTilleggsstønader(
                fagsystemId = fagsystemId,
            ),
        )
        fagsystemIntegrasjonService.håndter(
            ytelse = Ytelse.Tilleggsstønad,
            fagsysteminfo = Testdata.fagsysteminfoSvar(
                fagsystemId = fagsystemId,
                utvidPerioder = listOf(
                    FagsysteminfoSvarHendelse.UtvidetPeriodeDto(
                        kravgrunnlagPeriode = PeriodeDto(1.januar(2021), 1.januar(2021)),
                        vedtaksperiode = PeriodeDto(1.januar(2021), 31.januar(2021)),
                    ),
                ),
            ),
        )

        val behandlingId = behandlingIdFor(FagsystemDTO.TS, fagsystemId).shouldNotBeNull()
        lagreUttalelse(behandlingId, uttalelse = "Jeg svindlet NAV")

        somSaksbehandler(SAKSBEHANDLER_IDENT) {
            behandlingApiController.behandlingOppdaterFakta(
                behandlingId = behandlingId.toString(),
                oppdaterFaktaOmFeilutbetalingDto = BehandlingsstegGenerator.lagFaktastegVurderingFritekst(allePeriodeIder(behandlingId)),
            )
        }
        utførSteg(
            behandlingId = behandlingId,
            stegData = BehandlingsstegGenerator.lagIkkeForeldetVurdering(1.januar(2021) til 31.januar(2021)),
        )
        håndterVilkårsvurdering(
            ident = SAKSBEHANDLER_IDENT,
            behandlingId = behandlingId,
            vurderinger = arrayOf(forårsaketAvNav().godTro()),
        )
        val avsnittFørOppdatering = somSaksbehandler(SAKSBEHANDLER_IDENT) {
            behandlingApiController.behandlingHentVedtaksbrev(behandlingId.toString()).body.shouldNotBeNull().avsnitt!!.single()
        }

        håndterVilkårsvurdering(
            ident = SAKSBEHANDLER_IDENT,
            behandlingId = behandlingId,
            vurderinger = arrayOf(forårsaketAvNav().burdeForstått()),
        )

        val avsnittEtterOppdatering = somSaksbehandler(SAKSBEHANDLER_IDENT) {
            behandlingApiController.behandlingHentVedtaksbrev(behandlingId.toString()).body.shouldNotBeNull().avsnitt!!.single()
        }

        avsnittEtterOppdatering.id shouldBe avsnittFørOppdatering.id
    }

    @Test
    fun `flere perioder sammenslåes for MVP`() {
        val fagsystemId = KravgrunnlagGenerator.nextPaddedId(6)
        sendKravgrunnlagOgAvventLesing(
            kravgrunnlag = KravgrunnlagGenerator.forAAP(
                fagsystemId = fagsystemId,
                perioder = listOf(
                    standardPeriode(1.januar(2021) til 14.januar(2021)),
                    standardPeriode(15.januar(2021) til 28.januar(2021)),
                ),
            ),
        )
        fagsystemIntegrasjonService.håndter(
            ytelse = Ytelse.Arbeidsavklaringspenger,
            fagsysteminfo = Testdata.fagsysteminfoSvar(fagsystemId = fagsystemId),
        )

        val behandlingId = behandlingIdFor(FagsystemDTO.AAP, fagsystemId).shouldNotBeNull()
        lagreUttalelse(behandlingId, uttalelse = "Jeg svindlet NAV")

        somSaksbehandler(SAKSBEHANDLER_IDENT) {
            behandlingApiController.behandlingOppdaterFakta(
                behandlingId = behandlingId.toString(),
                oppdaterFaktaOmFeilutbetalingDto = BehandlingsstegGenerator.lagFaktastegVurderingFritekst(allePeriodeIder(behandlingId)),
            )
        }
        utførSteg(
            behandlingId = behandlingId,
            stegData = BehandlingsstegGenerator.lagIkkeForeldetVurdering(
                1.januar(2021) til 14.januar(2021),
                15.januar(2021) til 28.januar(2021),
            ),
        )
        håndterVilkårsvurdering(
            ident = SAKSBEHANDLER_IDENT,
            behandlingId = behandlingId,
            vurderinger = arrayOf(forårsaketAvNav().burdeForstått().copy(periode = 1.januar(2021) til 28.januar(2021))),
        )
        somSaksbehandler(SAKSBEHANDLER_IDENT) {
            behandlingApiController.behandlingHentVedtaksbrev(behandlingId.toString()).body.shouldNotBeNull().avsnitt!!.size shouldBe 1
        }
    }

    @Test
    fun `ulike vurderinger gir egne avsnitt i vedtaksbrevet`() {
        val fagsystemId = KravgrunnlagGenerator.nextPaddedId(6)
        sendKravgrunnlagOgAvventLesing(
            kravgrunnlag = KravgrunnlagGenerator.forTilleggsstønader(
                fagsystemId = fagsystemId,
                perioder = listOf(
                    standardPeriode(1.januar(2021) til 31.januar(2021)),
                    standardPeriode(1.februar(2021) til 28.februar(2021)),
                    standardPeriode(1.mars(2021) til 31.mars(2021)),
                ),
            ),
        )
        fagsystemIntegrasjonService.håndter(Ytelse.Tilleggsstønad, Testdata.fagsysteminfoSvar(fagsystemId, utvidPerioder = emptyList()))

        val behandlingId = behandlingIdFor(FagsystemDTO.TS, fagsystemId).shouldNotBeNull()
        lagreUttalelse(behandlingId, uttalelse = "")

        somSaksbehandler(SAKSBEHANDLER_IDENT) {
            behandlingApiController.behandlingOppdaterFakta(
                behandlingId = behandlingId.toString(),
                oppdaterFaktaOmFeilutbetalingDto = BehandlingsstegGenerator.lagFaktastegVurderingFritekst(allePeriodeIder(behandlingId)),
            )
        }
        utførSteg(
            behandlingId = behandlingId,
            stegData = BehandlingsstegGenerator.lagIkkeForeldetVurdering(
                1.januar(2021) til 31.januar(2021),
                1.februar(2021) til 28.februar(2021),
                1.mars(2021) til 31.mars(2021),
            ),
        )
        val perioder = tilbakekreving(behandlingId).hentBehandling(behandlingId).hentVilkårsvurderingsperioder()
        val januarId = perioder[0].periodeId
        val februarId = perioder[1].periodeId
        val marsId = perioder[2].periodeId
        somSaksbehandler(SAKSBEHANDLER_IDENT) {
            behandlingApiController.behandlingSplittPeriode(behandlingId, SplittPeriodeDto(februarId))
            behandlingApiController.behandlingSplittPeriode(behandlingId, SplittPeriodeDto(marsId))
        }
        håndterVilkårsvurdering(
            ident = SAKSBEHANDLER_IDENT,
            behandlingId = behandlingId,
            vurderinger = arrayOf(
                forårsaketAvBruker().uaktsomt(skalIkkeUnnlates(), ingenReduksjon()).copy(periode = 1.januar(2021) til 31.januar(2021)),
                forårsaketAvNav().godTro().copy(periode = 1.februar(2021) til 28.februar(2021)),
                forårsaketAvBruker().uaktsomt(over4Rettsgebyr(), hundreProsentReduksjon()).copy(periode = 1.mars(2021) til 31.mars(2021)),
            ),
        )

        val avsnitt = somSaksbehandler(SAKSBEHANDLER_IDENT) {
            behandlingApiController.behandlingHentVedtaksbrev(behandlingId.toString()).body.shouldNotBeNull().avsnitt
        }

        val meldinger = listOf(MeldingTilSaksbehandler.BEGRUNN_BRUKERS_UTTALELSE)
        avsnitt shouldBe listOf(
            AvsnittDto(
                tittel = "Dette er grunnen til at du har fått for mye utbetalt i perioden 1. januar 2021 til 31. januar 2021",
                forklaring = Forklaringstekster.PERIODE_AVSNITT,
                meldingerTilSaksbehandler = listOf(MeldingTilSaksbehandler.BEGRUNN_BRUKERS_UTTALELSE.melding),
                id = januarId,
                underavsnitt = listOf(
                    RentekstElementDto(tekst = ""),
                    VilkårsvurderingBegrunnelse.TILBAKEKREVES.tilDto(meldinger),
                    VilkårsvurderingBegrunnelse.SKAL_IKKE_UNNLATES_4_RETTSGEBYR.tilDto(meldinger),
                    VilkårsvurderingBegrunnelse.IKKE_REDUSERT_SÆRLIGE_GRUNNER.tilDto(meldinger),
                ),
            ),
            AvsnittDto(
                tittel = "Dette er grunnen til at du har fått for mye utbetalt i perioden 1. februar 2021 til 28. februar 2021",
                forklaring = Forklaringstekster.PERIODE_AVSNITT,
                meldingerTilSaksbehandler = listOf(MeldingTilSaksbehandler.BEGRUNN_BRUKERS_UTTALELSE.melding),
                id = februarId,
                underavsnitt = listOf(
                    RentekstElementDto(tekst = ""),
                    VilkårsvurderingBegrunnelse.GOD_TRO_BELØP_IKKE_I_BEHOLD.tilDto(meldinger),
                ),
            ),
            AvsnittDto(
                tittel = "Dette er grunnen til at du har fått for mye utbetalt i perioden 1. mars 2021 til 31. mars 2021",
                forklaring = Forklaringstekster.PERIODE_AVSNITT,
                meldingerTilSaksbehandler = listOf(MeldingTilSaksbehandler.BEGRUNN_BRUKERS_UTTALELSE.melding),
                id = marsId,
                underavsnitt = listOf(
                    RentekstElementDto(tekst = ""),
                    VilkårsvurderingBegrunnelse.INGEN_TILBAKEKREVING.tilDto(meldinger),
                    VilkårsvurderingBegrunnelse.REDUSERT_SÆRLIGE_GRUNNER.tilDto(meldinger),
                ),
            ),
        )
    }

    @ParameterizedTest
    @MethodSource("godTroMedBeløpIBehold")
    fun `hele eller delvis i behold gir riktig avsnitt`(
        feilutbetaltBeløp: Int,
        skalReduseres: Boolean,
        forventedeBegrunnelser: List<VilkårsvurderingBegrunnelse>,
    ) {
        val januar = 1.januar(2021) til 31.januar(2021)
        val februar = 1.februar(2021) til 28.februar(2021)
        val fagsystemId = KravgrunnlagGenerator.nextPaddedId(6)
        sendKravgrunnlagOgAvventLesing(
            kravgrunnlag = KravgrunnlagGenerator.forTilleggsstønader(
                fagsystemId = fagsystemId,
                perioder = listOf(
                    standardPeriode(januar, feilutbetaltBeløp = feilutbetaltBeløp.kroner),
                    standardPeriode(februar, feilutbetaltBeløp = feilutbetaltBeløp.kroner),
                ),
            ),
        )
        fagsystemIntegrasjonService.håndter(Ytelse.Tilleggsstønad, Testdata.fagsysteminfoSvar(fagsystemId, utvidPerioder = emptyList()))

        val behandlingId = behandlingIdFor(FagsystemDTO.TS, fagsystemId).shouldNotBeNull()
        lagreUttalelse(behandlingId, uttalelse = "")

        val perioder = tilbakekreving(behandlingId).hentBehandling(behandlingId).hentVilkårsvurderingsperioder()
        val januarId = perioder[0].periodeId
        val februarId = perioder[1].periodeId

        somSaksbehandler(SAKSBEHANDLER_IDENT) {
            behandlingApiController.behandlingOppdaterFakta(
                behandlingId = behandlingId.toString(),
                oppdaterFaktaOmFeilutbetalingDto = BehandlingsstegGenerator.lagFaktastegVurderingFritekst(allePeriodeIder(behandlingId)),
            )
        }
        utførSteg(
            behandlingId = behandlingId,
            stegData = BehandlingsstegGenerator.lagIkkeForeldetVurdering(januar, februar),
        )

        val relevans = listOf(MomentDto(moment = "ANNET", beskrivelse = "Annet"))
        val reduksjon = if (skalReduseres) {
            SkalReduseresDto(
                relevans = relevans,
                annetBegrunnelse = "Annet begrunnelse for relevante moment",
                begrunnelse = "Begrunnelse i Reduksjon",
                prosentReduksjon = 10,
            )
        } else {
            SkalIkkeReduseresDto(
                relevans = relevans,
                annetBegrunnelse = "Annet begrunnelse for relevante moment",
                begrunnelse = "Begrunnelse i Reduksjon",
            )
        }

        val vurderinger = listOf(
            VilkaarsvurderingDto(
                id = januarId,
                fom = 1.januar(2021),
                tom = 31.januar(2021),
                delbarePerioder = emptyList(),
                valg = GodTroDto(
                    beløpIBehold = HeleDto(
                        begrunnelse = "Begrunnelse for hele beløpet er i behold",
                        reduksjon = reduksjon,
                    ),
                    begrunnelse = "Begrunnelse i GodTro",
                ),
            ),
            VilkaarsvurderingDto(
                id = februarId,
                fom = 1.februar(2021),
                tom = 28.februar(2021),
                delbarePerioder = emptyList(),
                valg = GodTroDto(
                    beløpIBehold = DelerDto(
                        begrunnelse = "Begrunnelse for at deler av beløpet er i behold",
                        reduksjon = reduksjon,
                        beløp = 500,
                    ),
                    begrunnelse = "Begrunnelse i GodTro",
                ),
            ),
        )
        somSaksbehandler(SAKSBEHANDLER_IDENT) {
            behandlingApiController.behandlingSplittPeriode(behandlingId, SplittPeriodeDto(februarId))
        }
        somSaksbehandler(SAKSBEHANDLER_IDENT) {
            vurderinger.forEach { vurdering ->
                behandlingApiController.behandlingLagreVilkaarsvurdering(behandlingId, vurdering.id, vurdering)
            }
        }

        val avsnitt = somSaksbehandler(SAKSBEHANDLER_IDENT) {
            behandlingApiController.behandlingHentVedtaksbrev(behandlingId.toString()).body.shouldNotBeNull().avsnitt
        }

        val meldinger = listOf(MeldingTilSaksbehandler.BEGRUNN_BRUKERS_UTTALELSE)
        val forventedeUnderavsnitt = listOf(
            RentekstElementDto(tekst = ""),
            VilkårsvurderingBegrunnelse.GOD_TRO_BELØP_I_BEHOLD.tilDto(meldinger),
        ) + forventedeBegrunnelser.map { it.tilDto(meldinger) }
        avsnitt shouldBe listOf(
            AvsnittDto(
                tittel = "Dette er grunnen til at du har fått for mye utbetalt i perioden 1. januar 2021 til 31. januar 2021",
                forklaring = Forklaringstekster.PERIODE_AVSNITT,
                meldingerTilSaksbehandler = meldinger.map { it.melding },
                id = januarId,
                underavsnitt = forventedeUnderavsnitt,
            ),
            AvsnittDto(
                tittel = "Dette er grunnen til at du har fått for mye utbetalt i perioden 1. februar 2021 til 28. februar 2021",
                forklaring = Forklaringstekster.PERIODE_AVSNITT,
                meldingerTilSaksbehandler = meldinger.map { it.melding },
                id = februarId,
                underavsnitt = forventedeUnderavsnitt,
            ),
        )
    }

    companion object {
        @JvmStatic
        fun godTroMedBeløpIBehold(): List<Arguments> = listOf(
            Arguments.argumentSet(
                "over fire rettsgebyr, redusert",
                10_000,
                true,
                listOf(VilkårsvurderingBegrunnelse.REDUSERT_GOD_TRO),
            ),
            Arguments.argumentSet(
                "over fire rettsgebyr, ikke redusert",
                10_000,
                false,
                listOf(VilkårsvurderingBegrunnelse.IKKE_REDUSERT_GOD_TRO),
            ),
            Arguments.argumentSet(
                "under fire rettsgebyr, redusert",
                500,
                true,
                listOf(
                    VilkårsvurderingBegrunnelse.SKAL_IKKE_UNNLATES_4_RETTSGEBYR,
                    VilkårsvurderingBegrunnelse.REDUSERT_GOD_TRO,
                ),
            ),
            Arguments.argumentSet(
                "under fire rettsgebyr, ikke redusert",
                500,
                false,
                listOf(
                    VilkårsvurderingBegrunnelse.SKAL_IKKE_UNNLATES_4_RETTSGEBYR,
                    VilkårsvurderingBegrunnelse.IKKE_REDUSERT_GOD_TRO,
                ),
            ),
        )

        @JvmStatic
        fun lagreOgGjenopprett(): List<Arguments> {
            return listOf(
                Arguments.argumentSet(
                    "forårsaket av bruker, uaktsomt, bruker har uttalt seg",
                    forårsaketAvBruker()
                        .uaktsomt(skalIkkeUnnlates(), ingenReduksjon())
                        .copy(periode = 1.januar(2021) til 31.januar(2021)),
                    AvsnittAssertions(
                        hovedavsnitt = HovedavsnittDto(
                            tittel = "Du må betale tilbake tilleggsstønad",
                            forklaring = Forklaringstekster.HOVEDAVSNITT,
                            underavsnitt = listOf(RentekstElementDto(tekst = "")),
                            hjemler = "Vedtaket er gjort etter folketrygdloven § 22-15.",
                        ),
                        periodeAvsnitt = listOf(
                            AvsnittDto(
                                tittel = "Dette er grunnen til at du har fått for mye utbetalt",
                                forklaring = Forklaringstekster.PERIODE_AVSNITT,
                                meldingerTilSaksbehandler = listOf(MeldingTilSaksbehandler.BEGRUNN_BRUKERS_UTTALELSE.melding),
                                id = UUID.randomUUID(),
                                underavsnitt = listOf(
                                    RentekstElementDto(tekst = ""),
                                    VilkårsvurderingBegrunnelse.TILBAKEKREVES.tilDto(meldingerTilSaksbehandler = listOf(MeldingTilSaksbehandler.BEGRUNN_BRUKERS_UTTALELSE)),
                                    VilkårsvurderingBegrunnelse.SKAL_IKKE_UNNLATES_4_RETTSGEBYR.tilDto(),
                                    VilkårsvurderingBegrunnelse.IKKE_REDUSERT_SÆRLIGE_GRUNNER.tilDto(),
                                ),
                            ),
                        ),
                    ),
                ),
            )
        }

        data class AvsnittAssertions(
            val hovedavsnitt: HovedavsnittDto,
            val periodeAvsnitt: List<AvsnittDto>,
        )
    }
}
