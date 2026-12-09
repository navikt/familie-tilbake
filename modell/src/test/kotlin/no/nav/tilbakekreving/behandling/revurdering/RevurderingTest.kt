package no.nav.tilbakekreving.behandling.revurdering

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.inspectors.forOne
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import no.nav.tilbakekreving.ModellTestdata.forårsaketAvNav
import no.nav.tilbakekreving.SideeffektContext
import no.nav.tilbakekreving.Tilbakekreving
import no.nav.tilbakekreving.Toggle
import no.nav.tilbakekreving.api.v1.dto.BehandlerRolle
import no.nav.tilbakekreving.behandling.BegrunnelseForUnntak
import no.nav.tilbakekreving.behandling.BigQueryOppsamler
import no.nav.tilbakekreving.behandling.TilbakekrevingRevurderingsårsak
import no.nav.tilbakekreving.behandling.UttalelseVurdering
import no.nav.tilbakekreving.behandling.VedtakOmgjortAv
import no.nav.tilbakekreving.behandling.medBigQuery
import no.nav.tilbakekreving.behandling.saksbehandling.BehandlingsstatusModell
import no.nav.tilbakekreving.behandling.saksbehandling.FatteVedtakSteg
import no.nav.tilbakekreving.beslutterContext
import no.nav.tilbakekreving.breeeev.standardtekster.Bunntekst
import no.nav.tilbakekreving.brev.Brevtype
import no.nav.tilbakekreving.brev.Vedtaksbrev
import no.nav.tilbakekreving.defaultFeatures
import no.nav.tilbakekreving.faktastegVurdering
import no.nav.tilbakekreving.feil.ModellFeil
import no.nav.tilbakekreving.foreldelseVurdering
import no.nav.tilbakekreving.hendelse.DistribuerJournalpostHendelse
import no.nav.tilbakekreving.hendelse.IverksettelseHendelse
import no.nav.tilbakekreving.hendelse.JournalførBrevHendelse
import no.nav.tilbakekreving.hendelse.Kravstatuskode
import no.nav.tilbakekreving.hendelse.OpprettTilbakekrevingHendelse
import no.nav.tilbakekreving.kontrakter.behandling.Behandlingsstatus
import no.nav.tilbakekreving.kontrakter.behandling.Behandlingstype
import no.nav.tilbakekreving.kontrakter.behandlingskontroll.Behandlingssteg
import no.nav.tilbakekreving.kontrakter.behandlingskontroll.Behandlingsstegstatus
import no.nav.tilbakekreving.kontrakter.frontend.models.ArsakTilTilbakeforingDto
import no.nav.tilbakekreving.kontrakter.frontend.models.IkkeVurdertDto
import no.nav.tilbakekreving.kontrakter.frontend.models.TilbakekrevingRevurderingDto
import no.nav.tilbakekreving.kontrakter.frontend.models.UtenKlageDto
import no.nav.tilbakekreving.kontrakter.periode.til
import no.nav.tilbakekreving.kravgrunnlag
import no.nav.tilbakekreving.lesContext
import no.nav.tilbakekreving.nåværendeBehandlingId
import no.nav.tilbakekreving.opprettTilbakekrevingHendelse
import no.nav.tilbakekreving.saksbehandlerContext
import no.nav.tilbakekreving.standardBrevmottakere
import no.nav.tilbakekreving.test.ingenReduksjon
import no.nav.tilbakekreving.test.januar
import no.nav.tilbakekreving.test.skalIkkeUnnlates
import no.nav.tilbakekreving.test.uaktsomt
import no.nav.tilbakekreving.tilbakekrevingTilBehandling
import org.junit.jupiter.api.Test
import java.math.BigInteger
import java.util.UUID

class RevurderingTest {
    private val features = defaultFeatures(featureOverrides = arrayOf(Toggle.Revurdering to true))

    @Test
    fun `Revurdering opprettes riktig for avsluttet sak`() {
        val context = saksbehandlerContext(features = features)
        val tilbakekreving = tilbakekrevingTilAvsluttet(opprettTilbakekrevingHendelse(), context)
        val behandling = tilbakekreving.hentBehandling(tilbakekreving.nåværendeBehandlingId())
        val opprinneligFakta = tilbakekreving.tilFeilutbetalingFrontendDto(behandling.id, context.klokke)
        val opprinneligForhåndsvarsel = tilbakekreving.nyHentForhåndsvarselFrontendDto(behandling.id, context.klokke)
        val opprinneligForeldelse = behandling.foreldelsestegDto.tilFrontendDto(context)
        val opprinneligVilkår = behandling.vilkårsvurderingDto(context)

        tilbakekreving.tilstand.behandlingsstatus(behandling, context.klokke) shouldBe BehandlingsstatusModell.AVSLUTTET

        tilbakekreving.opprettRevurdering(
            TilbakekrevingRevurderingsårsak.EtterKlage(
                vedtakOmgjortAv = VedtakOmgjortAv.Klageinstansen,
                beskrivelse = "Begrunnelse fra klageinstansen",
            ),
            context,
        )
        tilbakekreving.håndter(
            kravgrunnlag(),
            TilbakekrevingRevurderingsårsak.EtterKlage(
                vedtakOmgjortAv = VedtakOmgjortAv.Klageinstansen,
                beskrivelse = "Begrunnelse fra klageinstansen",
            ),
            context,
        )

        val revurderingBehandling = tilbakekreving.hentBehandling(tilbakekreving.nåværendeBehandlingId())

        val revurderingFakta = tilbakekreving.tilFeilutbetalingFrontendDto(revurderingBehandling.id, context.klokke)
        val revurderingForhåndsvarsel = tilbakekreving.nyHentForhåndsvarselFrontendDto(revurderingBehandling.id, context.klokke)
        val revurderingForeldelse = revurderingBehandling.foreldelsestegDto.tilFrontendDto(context)
        val revurderingVilkår = revurderingBehandling.vilkårsvurderingDto(context)

        revurderingBehandling.id shouldNotBe behandling.id

        revurderingFakta shouldNotBeNull {
            feilutbetaling shouldBe opprinneligFakta.feilutbetaling
            tidligereVarsletBeløp shouldBe opprinneligFakta.tidligereVarsletBeløp
            muligeRettsligGrunnlag shouldBe opprinneligFakta.muligeRettsligGrunnlag
            perioder shouldNotBeNull {
                size shouldBe 1
                first().fom shouldBe opprinneligFakta.perioder.first().fom
                first().tom shouldBe opprinneligFakta.perioder.first().tom
                first().feilutbetaltBeløp shouldBe opprinneligFakta.perioder.first().feilutbetaltBeløp
                first().splittbarePerioder shouldBe opprinneligFakta.perioder.first().splittbarePerioder
                first().rettsligGrunnlag shouldBe opprinneligFakta.perioder.first().rettsligGrunnlag
                first().endringIKravgrunnlag shouldBe opprinneligFakta.perioder.first().endringIKravgrunnlag
            }
            vurdering shouldBe opprinneligFakta.vurdering
            rettsgebyrÅrFraSaksbehandler shouldBe opprinneligFakta.rettsgebyrÅrFraSaksbehandler
            status4xRettsgebyret shouldBe opprinneligFakta.status4xRettsgebyret
            tilbakeført shouldBe ArsakTilTilbakeforingDto.Revurdering
        }

        revurderingForhåndsvarsel shouldNotBeNull {
            forhaandsvarselSteg shouldBe IkkeVurdertDto
            brukeruttalelse shouldBe opprinneligForhåndsvarsel.brukeruttalelse
            sendtVarselbrev shouldBe opprinneligForhåndsvarsel.sendtVarselbrev
            uttalelsesfrist shouldBe opprinneligForhåndsvarsel.uttalelsesfrist
            tilbakeført shouldBe ArsakTilTilbakeforingDto.Revurdering
        }

        revurderingForeldelse shouldNotBeNull {
            foreldetPerioder shouldBe opprinneligForeldelse.foreldetPerioder
        }

        revurderingVilkår shouldNotBeNull {
            vilkårsperioder.size shouldBe opprinneligVilkår.vilkårsperioder.size
            vilkårsperioder.first().vilkårsvurdering.fom shouldBe opprinneligVilkår.vilkårsperioder.first().vilkårsvurdering.fom
            vilkårsperioder.first().vilkårsvurdering.tom shouldBe opprinneligVilkår.vilkårsperioder.first().vilkårsvurdering.tom
            vilkårsperioder.first().feilutbetaltBeløp shouldBe opprinneligVilkår.vilkårsperioder.first().feilutbetaltBeløp
            vilkårsperioder.first().vilkårsvurdering.valg shouldBe opprinneligVilkår.vilkårsperioder.first().vilkårsvurdering.valg
            tilbakeført shouldBe ArsakTilTilbakeforingDto.Revurdering
        }

        tilbakekreving.frontendDtoForBehandling(tilbakekreving.nåværendeBehandlingId(), context, true, BehandlerRolle.SAKSBEHANDLER) shouldNotBeNull {
            type shouldBe Behandlingstype.REVURDERING_TILBAKEKREVING
        }
    }

    @Test
    fun `opprettelse av revurdering for ikke avsluttet sak skal feile`() {
        val context = saksbehandlerContext(features = features)
        val tilbakekreving = tilbakekrevingTilBehandling(opprettTilbakekrevingHendelse())
        tilbakekreving.gjørSaksbehandling(tilbakekreving.nåværendeBehandlingId(), context) {
            vurderFakta(faktastegVurdering())
        }
        val behandling = tilbakekreving.hentBehandling(tilbakekreving.nåværendeBehandlingId())

        tilbakekreving.tilstand.behandlingsstatus(behandling, context.klokke) shouldBe BehandlingsstatusModell.TIL_FORHÅNDSVARSEL
        tilbakekreving.frontendDtoForBehandling(tilbakekreving.nåværendeBehandlingId(), context, true, BehandlerRolle.SAKSBEHANDLER).kanRevurderingOpprettes shouldBe false
        shouldThrow<ModellFeil.UgyldigOperasjonException> {
            tilbakekreving.opprettRevurdering(
                TilbakekrevingRevurderingsårsak.EtterKlage(
                    vedtakOmgjortAv = VedtakOmgjortAv.Klageinstansen,
                    beskrivelse = "Begrunnelse fra klageinstansen",
                ),
                context,
            )
        }.message shouldBe "Kan ikke hente kravgrunnlag for revurdering i TIL_BEHANDLING"
    }

    private fun tilbakekrevingTilAvsluttet(
        opprettTilbakekrevingHendelse: OpprettTilbakekrevingHendelse,
        saksbehandlerContext: SideeffektContext,
    ): Tilbakekreving {
        val tilbakekreving = tilbakekrevingTilBehandling(opprettTilbakekrevingHendelse).apply {
            gjørSaksbehandling(nåværendeBehandlingId(), saksbehandlerContext) {
                lagreForhåndsvarselUnntak(BegrunnelseForUnntak.ÅPENBART_UNØDVENDIG, "Forhåndsvarsel er ikke nødvendig i testen")
                lagreUttalelse(UttalelseVurdering.NEI, null, "")
                vurderFakta(faktastegVurdering())
                vurderForeldelse(1.januar(2021) til 31.januar(2021), foreldelseVurdering())
                vurderVilkår(
                    periode = 1.januar(2021) til 31.januar(2021),
                    vurdering = forårsaketAvNav().burdeForstått(aktsomhet = uaktsomt(skalIkkeUnnlates(), ingenReduksjon())),
                )
                foreslåVedtak(standardBrevmottakere())
            }
        }
        tilbakekreving.apply {
            gjørSaksbehandling(nåværendeBehandlingId(), beslutterContext(features = features)) {
                fatteVedtak(
                    listOf(
                        Behandlingssteg.FAKTA to FatteVedtakSteg.Vurdering.Godkjent,
                        Behandlingssteg.FORHÅNDSVARSEL to FatteVedtakSteg.Vurdering.Godkjent,
                        Behandlingssteg.FORELDELSE to FatteVedtakSteg.Vurdering.Godkjent,
                        Behandlingssteg.VILKÅRSVURDERING to FatteVedtakSteg.Vurdering.Godkjent,
                        Behandlingssteg.FORESLÅ_VEDTAK to FatteVedtakSteg.Vurdering.Godkjent,
                    ),
                )
            }
        }
        tilbakekreving.håndter(
            IverksettelseHendelse(
                iverksattVedtakId = UUID.randomUUID(),
                behandlingId = tilbakekreving.nåværendeBehandlingId(),
                vedtakId = BigInteger.valueOf(1L),
            ),
            saksbehandlerContext,
        )

        val brevId = tilbakekreving.brevHistorikk.sisteAv<Vedtaksbrev>()!!.id
        tilbakekreving.håndter(
            JournalførBrevHendelse(
                behandlingId = tilbakekreving.nåværendeBehandlingId(),
                brevId = brevId,
                journalpostId = "",
                dokumentInfoId = "",
                brevtype = Brevtype.VEDTAKSBREV,
            ),
            saksbehandlerContext,
        )

        tilbakekreving.håndter(
            DistribuerJournalpostHendelse(
                brevId = brevId,
                journalpostId = "",
                dokumentInfoId = "",
                brevtype = Brevtype.VEDTAKSBREV,
            ),
            saksbehandlerContext,
        )

        return tilbakekreving
    }

    @Test
    fun `oppdaterer revurderingsårsak for revurdering`() {
        val context = saksbehandlerContext(features = features)
        val tilbakekreving = tilbakekrevingTilAvsluttet(opprettTilbakekrevingHendelse(), context)
        tilbakekreving.opprettRevurdering(
            TilbakekrevingRevurderingsårsak.EtterKlage(
                vedtakOmgjortAv = VedtakOmgjortAv.Klageinstansen,
                beskrivelse = "Begrunnelse fra klageinstansen",
            ),
            context,
        )

        tilbakekreving.håndter(
            kravgrunnlag(),
            TilbakekrevingRevurderingsårsak.EtterKlage(
                vedtakOmgjortAv = VedtakOmgjortAv.Klageinstansen,
                beskrivelse = "Begrunnelse fra klageinstansen",
            ),
            context,
        )

        tilbakekreving.oppdaterRevurderingsårsak(
            tilbakekreving.nåværendeBehandlingId(),
            TilbakekrevingRevurderingsårsak.UtenKlage(
                vedtakOmgjortAv = VedtakOmgjortAv.Førsteinstansen,
                beskrivelse = "Begrunnelse fra Førsteinstansen",
            ),
            context,
        )

        tilbakekreving.frontendDtoForBehandling(tilbakekreving.nåværendeBehandlingId(), context, true, BehandlerRolle.SAKSBEHANDLER) shouldNotBeNull {
            type shouldBe Behandlingstype.REVURDERING_TILBAKEKREVING
            tilbakekrevingRevurdering shouldBe TilbakekrevingRevurderingDto(
                revurderingsarsak = UtenKlageDto(
                    instans = UtenKlageDto.Instans.Førsteinstansen,
                    begrunnelse = "Begrunnelse fra Førsteinstansen",
                ),
            )
        }
    }

    @Test
    fun `kan ikke oppdaterer revurderingsårsak når det ikke er revurdering`() {
        val context = saksbehandlerContext(features = features)
        val tilbakekreving = tilbakekrevingTilAvsluttet(opprettTilbakekrevingHendelse(), context)

        tilbakekreving.frontendDtoForBehandling(tilbakekreving.nåværendeBehandlingId(), context, true, BehandlerRolle.SAKSBEHANDLER) shouldNotBeNull {
            type shouldBe Behandlingstype.TILBAKEKREVING
        }
        shouldThrow<ModellFeil.UgyldigOperasjonException> {
            tilbakekreving.oppdaterRevurderingsårsak(
                tilbakekreving.nåværendeBehandlingId(),
                TilbakekrevingRevurderingsårsak.UtenKlage(
                    vedtakOmgjortAv = VedtakOmgjortAv.Førsteinstansen,
                    beskrivelse = "Begrunnelse fra Førsteinstansen",
                ),
                context,
            )
        }
    }

    @Test
    fun `oppdatering av revurderingsårsak sendes til BigQuery`() {
        val bigQuery = BigQueryOppsamler()
        val context = saksbehandlerContext(features = features).medBigQuery(bigQuery)
        val tilbakekreving = tilbakekrevingTilAvsluttet(opprettTilbakekrevingHendelse(), context)
        tilbakekreving.opprettRevurderingBehandling(
            TilbakekrevingRevurderingsårsak.EtterKlage(
                vedtakOmgjortAv = VedtakOmgjortAv.Klageinstansen,
                beskrivelse = "Begrunnelse fra klageinstansen",
            ),
            context,
        )
        val revurderingId = tilbakekreving.nåværendeBehandlingId()

        tilbakekreving.oppdaterRevurderingsårsak(
            revurderingId,
            TilbakekrevingRevurderingsårsak.UtenKlage(
                vedtakOmgjortAv = VedtakOmgjortAv.Førsteinstansen,
                beskrivelse = "Begrunnelse fra Førsteinstansen",
            ),
            context,
        )
        tilbakekreving.oppdaterRevurderingsårsak(
            revurderingId,
            TilbakekrevingRevurderingsårsak.Foreldelse(beskrivelse = "Foreldet"),
            context,
        )

        bigQuery.behandlinger.count { it.behandlingId == revurderingId.toString() } shouldBe 3
        bigQuery.behandlinger.forOne {
            it.behandlingId shouldBe revurderingId.toString()
            it.tilbakekrevingId shouldBe tilbakekreving.id
            it.revurderingsårsak shouldBe "ETTER_KLAGE"
            it.revurderingsinstans shouldBe "Klageinstansen"
        }
        bigQuery.behandlinger.forOne {
            it.behandlingId shouldBe revurderingId.toString()
            it.tilbakekrevingId shouldBe tilbakekreving.id
            it.revurderingsårsak shouldBe "UTEN_KLAGE"
            it.revurderingsinstans shouldBe "Førsteinstansen"
        }
        bigQuery.behandlinger.forOne {
            it.behandlingId shouldBe revurderingId.toString()
            it.tilbakekrevingId shouldBe tilbakekreving.id
            it.revurderingsårsak shouldBe "FORELDELSE"
            it.revurderingsinstans shouldBe null
        }
    }

    @Test
    fun `VedtaksbrevInfo for revurdering`() {
        val context = saksbehandlerContext(features = features)
        val tilbakekreving = tilbakekrevingTilAvsluttet(opprettTilbakekrevingHendelse(), context)
        tilbakekreving.opprettRevurdering(
            TilbakekrevingRevurderingsårsak.EtterKlage(
                vedtakOmgjortAv = VedtakOmgjortAv.Klageinstansen,
                beskrivelse = "Begrunnelse fra klageinstansen",
            ),
            context,
        )

        tilbakekreving.håndter(
            kravgrunnlag(),
            TilbakekrevingRevurderingsårsak.EtterKlage(
                vedtakOmgjortAv = VedtakOmgjortAv.Klageinstansen,
                beskrivelse = "Begrunnelse fra klageinstansen",
            ),
            context,
        )

        val brev = tilbakekreving.hentVedtaksbrev(tilbakekreving.nåværendeBehandlingId(), lesContext())
        brev.data.perioder.shouldBeNull()
        brev.data.bunntekster shouldBe Bunntekst.REVURDERING_STANDARD_BUNNTEKSTER
        brev.data.tittelForHovedavsnitt shouldBe "Vedtak om revurdering av tilbakekreving barnetrygd"
        brev.data.beregningsresultat.shouldBeNull()
        brev.data.hjemlerForTilbakekreving.shouldBeNull()
        brev.data.beregnerSkatt shouldBe false
    }

    @Test
    fun `VedtaksbrevInfo for opprinnelig behandling`() {
        val context = saksbehandlerContext(features = features)
        val tilbakekreving = tilbakekrevingTilAvsluttet(opprettTilbakekrevingHendelse(), context)

        val brev = tilbakekreving.hentVedtaksbrev(tilbakekreving.nåværendeBehandlingId(), lesContext())
        brev.data.perioder.shouldNotBeEmpty()
        brev.data.bunntekster shouldContain Bunntekst.SKATT
        brev.data.tittelForHovedavsnitt shouldBe "Du må betale tilbake barnetrygd"
        brev.data.beregningsresultat.shouldNotBeEmpty()
        brev.data.hjemlerForTilbakekreving.shouldNotBeEmpty()
        brev.data.beregnerSkatt shouldBe true
    }

    @Test
    fun `opprinnelig behandling og revurdering har riktig status i frontend`() {
        val context = saksbehandlerContext(features = features)
        val tilbakekreving = tilbakekrevingTilAvsluttet(opprettTilbakekrevingHendelse(), context)
        val opprinnelingBehandlingId = tilbakekreving.nåværendeBehandlingId()

        tilbakekreving.opprettRevurdering(
            TilbakekrevingRevurderingsårsak.EtterKlage(
                vedtakOmgjortAv = VedtakOmgjortAv.Klageinstansen,
                beskrivelse = "Begrunnelse fra klageinstansen",
            ),
            context,
        )

        tilbakekreving.håndter(
            kravgrunnlag(kravstatuskode = Kravstatuskode.BEHANDLET),
            TilbakekrevingRevurderingsårsak.EtterKlage(
                vedtakOmgjortAv = VedtakOmgjortAv.Klageinstansen,
                beskrivelse = "Begrunnelse fra klageinstansen",
            ),
            context,
        )

        tilbakekreving.frontendDtoForBehandling(tilbakekreving.nåværendeBehandlingId(), context, true, BehandlerRolle.SAKSBEHANDLER) shouldNotBeNull {
            status shouldBe Behandlingsstatus.UTREDES
        }

        tilbakekreving.frontendDtoForBehandling(opprinnelingBehandlingId, context, true, BehandlerRolle.SAKSBEHANDLER) shouldNotBeNull {
            status shouldBe Behandlingsstatus.AVSLUTTET
        }
    }

    @Test
    fun `fagsakDto har riktig status for alle behandlinger`() {
        val context = saksbehandlerContext(features = features)
        val tilbakekreving = tilbakekrevingTilAvsluttet(opprettTilbakekrevingHendelse(), context)
        val opprinnelingBehandlingId = tilbakekreving.nåværendeBehandlingId()

        tilbakekreving.opprettRevurdering(
            TilbakekrevingRevurderingsårsak.EtterKlage(
                vedtakOmgjortAv = VedtakOmgjortAv.Klageinstansen,
                beskrivelse = "Begrunnelse fra klageinstansen",
            ),
            context,
        )

        tilbakekreving.håndter(
            kravgrunnlag(kravstatuskode = Kravstatuskode.BEHANDLET),
            TilbakekrevingRevurderingsårsak.EtterKlage(
                vedtakOmgjortAv = VedtakOmgjortAv.Klageinstansen,
                beskrivelse = "Begrunnelse fra klageinstansen",
            ),
            context,
        )
        val revurderingBehandlingId = tilbakekreving.nåværendeBehandlingId()

        Tilbakekreving.tilFrontendDto(context.klokke, listOf(tilbakekreving)) shouldNotBeNull {
            behandlinger.shouldHaveSize(2)
            behandlinger.first().behandlingId shouldBe opprinnelingBehandlingId
            behandlinger.first().status shouldBe Behandlingsstatus.AVSLUTTET
            behandlinger.last().behandlingId shouldBe revurderingBehandlingId
            behandlinger.last().status shouldBe Behandlingsstatus.UTREDES
        }
    }

    @Test
    fun `behandlingssteginfo skal ikke inneholde FattevedtakSteg for nyopprettet revurdering`() {
        val context = saksbehandlerContext(features = features)
        val tilbakekreving = tilbakekrevingTilAvsluttet(opprettTilbakekrevingHendelse(), context)
        tilbakekreving.opprettRevurdering(
            TilbakekrevingRevurderingsårsak.EtterKlage(
                vedtakOmgjortAv = VedtakOmgjortAv.Førsteinstansen,
                beskrivelse = "Begrunnelse fra Førsteinstansen",
            ),
            context,
        )

        tilbakekreving.håndter(
            kravgrunnlag(),
            TilbakekrevingRevurderingsårsak.EtterKlage(
                vedtakOmgjortAv = VedtakOmgjortAv.Førsteinstansen,
                beskrivelse = "Begrunnelse fra Førsteinstansen",
            ),
            context,
        )

        tilbakekreving.frontendDtoForBehandling(tilbakekreving.nåværendeBehandlingId(), context, true, BehandlerRolle.SAKSBEHANDLER) shouldNotBeNull {
            behandlingsstegsinfo.shouldHaveSize(2)
            behandlingsstegsinfo.first().behandlingssteg shouldBe Behandlingssteg.GRUNNLAG
            behandlingsstegsinfo.first().behandlingsstegstatus shouldBe Behandlingsstegstatus.AUTOUTFØRT
            behandlingsstegsinfo.last().behandlingssteg shouldBe Behandlingssteg.FAKTA
            behandlingsstegsinfo.last().behandlingsstegstatus shouldBe Behandlingsstegstatus.TILBAKEFØRT
        }
    }

    @Test
    fun `oppretting av revurdering feiler når toggle er avslått`() {
        val context = saksbehandlerContext(features = defaultFeatures(featureOverrides = arrayOf(Toggle.Revurdering to false)))
        val tilbakekreving = tilbakekrevingTilAvsluttet(opprettTilbakekrevingHendelse(), context)
        shouldThrow<ModellFeil.UtenforScopeException> {
            tilbakekreving.opprettRevurdering(
                TilbakekrevingRevurderingsårsak.EtterKlage(
                    vedtakOmgjortAv = VedtakOmgjortAv.Klageinstansen,
                    beskrivelse = "Begrunnelse fra klageinstansen",
                ),
                context,
            )
        }.message shouldBe "Revurdering er ikke støttet"
    }
}
