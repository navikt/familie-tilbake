package no.nav.tilbakekreving.behandling.saksbehandling

import no.nav.tilbakekreving.Klokke
import no.nav.tilbakekreving.api.v1.dto.FaktaFeilutbetalingDto
import no.nav.tilbakekreving.api.v1.dto.FeilutbetalingsperiodeDto
import no.nav.tilbakekreving.api.v1.dto.VurderingAvBrukersUttalelseDto
import no.nav.tilbakekreving.api.v2.Opprettelsesvalg
import no.nav.tilbakekreving.behandling.saksbehandling.Faktasteg.FaktaPeriode.Companion.finn
import no.nav.tilbakekreving.behandling.saksbehandling.Faktasteg.FaktaPeriode.Companion.fullstendigPeriode
import no.nav.tilbakekreving.behandling.saksbehandling.vilkårsvurdering.KanUnnlates4xRettsgebyr
import no.nav.tilbakekreving.brev.BrevHistorikk
import no.nav.tilbakekreving.brev.Varselbrev
import no.nav.tilbakekreving.eksternfagsak.EksternFagsakRevurdering
import no.nav.tilbakekreving.entities.DatoperiodeEntity
import no.nav.tilbakekreving.entities.FaktastegEntity
import no.nav.tilbakekreving.hendelse.KravgrunnlagHendelse
import no.nav.tilbakekreving.kontrakter.Faktainfo
import no.nav.tilbakekreving.kontrakter.Tilbakekrevingsvalg
import no.nav.tilbakekreving.kontrakter.behandlingskontroll.Behandlingssteg
import no.nav.tilbakekreving.kontrakter.faktaomfeilutbetaling.HarBrukerUttaltSeg
import no.nav.tilbakekreving.kontrakter.faktaomfeilutbetaling.Hendelsestype
import no.nav.tilbakekreving.kontrakter.faktaomfeilutbetaling.Hendelsesundertype
import no.nav.tilbakekreving.kontrakter.frontend.models.BestemmelseEllerGrunnlagDto
import no.nav.tilbakekreving.kontrakter.frontend.models.FaktaOmFeilutbetalingDto
import no.nav.tilbakekreving.kontrakter.frontend.models.FaktaPeriodeDto
import no.nav.tilbakekreving.kontrakter.frontend.models.FeilutbetalingDto
import no.nav.tilbakekreving.kontrakter.frontend.models.MuligeRettsligGrunnlagDto
import no.nav.tilbakekreving.kontrakter.frontend.models.OppdagetDto
import no.nav.tilbakekreving.kontrakter.frontend.models.OppdaterFaktaPeriodeDto
import no.nav.tilbakekreving.kontrakter.frontend.models.RettsligGrunnlagDto
import no.nav.tilbakekreving.kontrakter.frontend.models.VurderingDto
import no.nav.tilbakekreving.kontrakter.periode.Datoperiode
import no.nav.tilbakekreving.kontrakter.periode.Datoperiode.Companion.overordnet
import no.nav.tilbakekreving.kontrakter.periode.til
import no.nav.tilbakekreving.kravgrunnlag.KravgrunnlagSammenligning
import no.nav.tilbakekreving.kravgrunnlag.KravgrunnlagSammenligning.OverordnetSammendrag
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID

class Faktasteg(
    private val id: UUID,
    private val brevHistorikk: BrevHistorikk,
    private var vurdering: Vurdering,
    private var tilbakeført: ÅrsakTilTilbakeføring?,
    private var _rettsgebyrÅrFraSaksbehandler: Int?,
) : Saksbehandlingsteg {
    private val rettsgebyrÅrFraSaksbehandler: Int?
        get() = _rettsgebyrÅrFraSaksbehandler

    override val type: Behandlingssteg = Behandlingssteg.FAKTA

    override val behandlingsstatus: BehandlingsstatusModell get() = BehandlingsstatusModell.TIL_FORHÅNDSVARSEL

    override fun erFullstendig(klokke: Klokke): Boolean {
        return vurdering.erFullstendig()
    }

    override fun erPåbegynt(): Boolean {
        return vurdering.erPåbegynt()
    }

    override fun trengerNyVurdering(): ÅrsakTilTilbakeføring? {
        return tilbakeført
    }

    override fun underkjennSteget() {
        tilbakeført = ÅrsakTilTilbakeføring.Underkjent
    }

    override fun nullstill(
        kravgrunnlag: KravgrunnlagHendelse,
        eksternFagsakRevurdering: EksternFagsakRevurdering,
    ) {
        vurdering = tomVurdering(kravgrunnlag, eksternFagsakRevurdering)
    }

    internal fun vurder(vurdering: Vurdering) {
        this.vurdering = vurdering
        tilbakeført = null
    }

    internal fun vurder(perioder: List<OppdaterFaktaPeriodeDto>) {
        vurdering.vurder(perioder)
        tilbakeført = null
    }

    internal fun vurder(oppdaget: OppdagetDto) {
        vurdering.vurder(oppdaget)
        tilbakeført = null
    }

    internal fun vurder(årsak: String) {
        vurdering.vurder(årsak)
        tilbakeført = null
    }

    internal fun vurder(rettsgebyrÅr: Int) {
        _rettsgebyrÅrFraSaksbehandler = rettsgebyrÅr
    }

    fun nyTilFrontendDto(kravgrunnlag: KravgrunnlagHendelse, revurdering: EksternFagsakRevurdering, varselbrev: Varselbrev?, klokke: Klokke): FaktaOmFeilutbetalingDto {
        val beløpTilbakekreves = kravgrunnlag.feilutbetaltBeløpForAllePerioder().toInt()
        val fullstendigPeriode = vurdering.perioder.fullstendigPeriode()
        return FaktaOmFeilutbetalingDto(
            perioder = vurdering.perioder.map {
                it.tilFrontendDto(
                    kravgrunnlag = kravgrunnlag,
                    eksternFagsakRevurdering = revurdering,
                )
            },
            feilutbetaling = FeilutbetalingDto(
                beløp = beløpTilbakekreves,
                fom = fullstendigPeriode.fom,
                tom = fullstendigPeriode.tom,
                revurdering = revurdering.tilFrontendDto(),
            ),
            muligeRettsligGrunnlag = listOf(
                MuligeRettsligGrunnlagDto(
                    BestemmelseEllerGrunnlagDto(Hendelsestype.ANNET.name, Hendelsestype.ANNET.beskrivelse()),
                    listOf(BestemmelseEllerGrunnlagDto(Hendelsesundertype.ANNET_FRITEKST.name, Hendelsesundertype.ANNET_FRITEKST.beskrivelse())),
                ),
            ),
            vurdering = vurdering.tilFrontendDto(),
            tidligereVarsletBeløp = varselbrev?.hentVarsletBeløp()?.toInt()?.takeIf { it != beløpTilbakekreves },
            ferdigvurdert = erKlar(klokke),
            tilbakeført = trengerNyVurdering()?.frontendDto,
            status4xRettsgebyret = KanUnnlates4xRettsgebyr.kanUnnlates(
                fullstendigVedtaksperiode = kravgrunnlag.perioder().map { it.periode() }.overordnet(),
                // Siden dette bestemmer om valget skal vises eller ikke sender vi ikke med saksbehandlers valg av år her.
                årForRettsgebyr = null,
                beløp = kravgrunnlag.feilutbetaltBeløpForAllePerioder(),
            ).tilFrontendDto(),
            rettsgebyrÅrFraSaksbehandler = rettsgebyrÅrFraSaksbehandler,
        )
    }

    fun oppdagetAv(): Vurdering.Oppdaget.Av? = vurdering.oppdagetAv()

    fun erUnder4xRettsgebyr(kravgrunnlag: KravgrunnlagHendelse) = KanUnnlates4xRettsgebyr.kanUnnlates(
        fullstendigVedtaksperiode = kravgrunnlag.perioder().map { it.periode() }.overordnet(),
        årForRettsgebyr = rettsgebyrÅrFraSaksbehandler,
        beløp = kravgrunnlag.feilutbetaltBeløpForAllePerioder(),
    )

    fun tilFrontendDto(
        kravgrunnlag: KravgrunnlagHendelse,
        eksternFagsakRevurdering: EksternFagsakRevurdering,
        opprettelsesvalg: Opprettelsesvalg,
        tilbakekrevingOpprettet: LocalDateTime,
    ): FaktaFeilutbetalingDto {
        return FaktaFeilutbetalingDto(
            varsletBeløp = brevHistorikk.sisteAv<Varselbrev>()?.hentVarsletBeløp(),
            totalFeilutbetaltPeriode = vurdering.perioder.fullstendigPeriode(),
            totaltFeilutbetaltBeløp = kravgrunnlag.feilutbetaltBeløpForAllePerioder(),
            feilutbetaltePerioder = vurdering.perioder.map {
                it.nyTilFrontendDto(kravgrunnlag, eksternFagsakRevurdering)
            },
            revurderingsvedtaksdato = eksternFagsakRevurdering.vedtaksdato,
            begrunnelse = vurdering.årsakTilFeilutbetaling,
            faktainfo = Faktainfo(
                revurderingsårsak = eksternFagsakRevurdering.revurderingsårsak.beskrivelse,
                revurderingsresultat = eksternFagsakRevurdering.årsakTilFeilutbetaling,
                tilbakekrevingsvalg = when (opprettelsesvalg) {
                    Opprettelsesvalg.OPPRETT_TILBAKEKREVING_UTEN_VARSEL -> Tilbakekrevingsvalg.OPPRETT_TILBAKEKREVING_UTEN_VARSEL
                },
                konsekvensForYtelser = emptySet(),
            ),
            kravgrunnlagReferanse = kravgrunnlag.referanse,
            vurderingAvBrukersUttalelse = vurderingAvBrukersUttalelse(),
            opprettetTid = tilbakekrevingOpprettet,
        )
    }

    fun vurderingAvBrukersUttalelse(): VurderingAvBrukersUttalelseDto {
        return VurderingAvBrukersUttalelseDto(
            harBrukerUttaltSeg = when (vurdering.uttalelse) {
                is Uttalelse.Ja -> HarBrukerUttaltSeg.JA
                is Uttalelse.Nei -> HarBrukerUttaltSeg.NEI
                is Uttalelse.IkkeAktuelt -> HarBrukerUttaltSeg.IKKE_AKTUELT
                is Uttalelse.IkkeVurdert -> HarBrukerUttaltSeg.IKKE_VURDERT
            },
            beskrivelse = (vurdering.uttalelse as? Uttalelse.Ja)?.begrunnelse,
        )
    }

    override fun nyPeriode(periode: KravgrunnlagSammenligning.Forskjell.NyPeriode) {
        tilbakeført = ÅrsakTilTilbakeføring.NyttKravgrunnlag
        vurdering.nyPeriode(periode)
    }

    override fun nyttKravgrunnlagMottatt(sammendrag: OverordnetSammendrag) {
        vurdering.perioder.forEach { it.nyttKravgrunnlagMottatt(sammendrag) }
    }

    override fun periodeEndret(forskjell: KravgrunnlagSammenligning.Forskjell.EndretPeriode) {
        tilbakeført = ÅrsakTilTilbakeføring.NyttKravgrunnlag
        vurdering.perioder.finn(forskjell.periode).periodeEndret(forskjell)
    }

    override fun periodeFjernet(periode: KravgrunnlagSammenligning.Forskjell.FjernetPeriode) {
        tilbakeført = ÅrsakTilTilbakeføring.NyttKravgrunnlag
        vurdering.fjernPeriode(periode)
    }

    fun tilEntity(behandlingRef: UUID): FaktastegEntity {
        return vurdering.tilEntity(id, behandlingRef, tilbakeført, rettsgebyrÅrFraSaksbehandler)
    }

    fun klon(): Faktasteg {
        return Faktasteg(
            id = UUID.randomUUID(),
            brevHistorikk = brevHistorikk,
            vurdering = vurdering.klon(),
            tilbakeført = ÅrsakTilTilbakeføring.Revurdering,
            _rettsgebyrÅrFraSaksbehandler = _rettsgebyrÅrFraSaksbehandler,
        )
    }

    companion object {
        fun opprett(
            eksternFagsakRevurdering: EksternFagsakRevurdering,
            kravgrunnlag: KravgrunnlagHendelse,
            brevHistorikk: BrevHistorikk,
        ): Faktasteg {
            return Faktasteg(
                id = UUID.randomUUID(),
                brevHistorikk = brevHistorikk,
                vurdering = tomVurdering(kravgrunnlag, eksternFagsakRevurdering),
                tilbakeført = null,
                _rettsgebyrÅrFraSaksbehandler = null,
            )
        }

        private fun tomVurdering(kravgrunnlag: KravgrunnlagHendelse, eksternFagsakRevurdering: EksternFagsakRevurdering): Vurdering {
            return Vurdering(
                perioder = kravgrunnlag.datoperioder(eksternFagsakRevurdering).map {
                    FaktaPeriode(
                        id = UUID.randomUUID(),
                        periode = it,
                        rettsligGrunnlag = Hendelsestype.ANNET,
                        rettsligGrunnlagUnderkategori = Hendelsesundertype.ANNET_FRITEKST,
                        endringIKravgrunnlag = null,
                    )
                },
                årsakTilFeilutbetaling = eksternFagsakRevurdering.årsakTilFeilutbetaling,
                uttalelse = Uttalelse.IkkeVurdert,
                oppdaget = Vurdering.Oppdaget.IkkeVurdert,
            )
        }
    }

    class Vurdering(
        var perioder: List<FaktaPeriode>,
        var årsakTilFeilutbetaling: String,
        val uttalelse: Uttalelse,
        private var oppdaget: Oppdaget,
    ) {
        fun erFullstendig(): Boolean {
            return oppdaget.erFullstendig()
        }

        fun oppdagetAv(): Oppdaget.Av? = (oppdaget as? Oppdaget.Vurdering)?.av

        fun erPåbegynt(): Boolean = uttalelse !is Uttalelse.IkkeVurdert || oppdaget !is Oppdaget.IkkeVurdert

        fun tilFrontendDto(): VurderingDto {
            return VurderingDto(
                årsak = årsakTilFeilutbetaling,
                oppdaget = oppdaget.tilFrontendDto(),
            )
        }

        fun vurder(perioder: List<OppdaterFaktaPeriodeDto>) {
            perioder.forEach { oppdatering ->
                val periode = this.perioder.single { it.id.toString() == oppdatering.id }
                periode.vurder(oppdatering)
            }
        }

        fun vurder(oppdaget: OppdagetDto) {
            this.oppdaget = Oppdaget.Vurdering(
                id = (this.oppdaget as? Oppdaget.Vurdering)?.id ?: UUID.randomUUID(),
                dato = oppdaget.dato!!,
                beskrivelse = oppdaget.beskrivelse!!,
                av = when (oppdaget.av) {
                    OppdagetDto.Av.NAV -> Oppdaget.Av.Nav
                    OppdagetDto.Av.BRUKER -> Oppdaget.Av.Bruker
                    OppdagetDto.Av.IKKE_VURDERT -> throw IllegalArgumentException("Kan ikke vurdere oppdaget som IKKE_VURDERT")
                },
            )
        }

        fun vurder(årsak: String) {
            this.årsakTilFeilutbetaling = årsak
        }

        fun tilEntity(
            id: UUID,
            behandlingRef: UUID,
            tilbakeført: ÅrsakTilTilbakeføring?,
            rettsgebyrÅrFraSaksbehandler: Int?,
        ): FaktastegEntity {
            return FaktastegEntity(
                id = id,
                behandlingRef = behandlingRef,
                perioder = perioder.map { it.tilEntity(id) },
                uttalelse = when (uttalelse) {
                    is Uttalelse.Ja -> FaktastegEntity.Uttalelse.Ja
                    is Uttalelse.Nei -> FaktastegEntity.Uttalelse.Nei
                    is Uttalelse.IkkeAktuelt -> FaktastegEntity.Uttalelse.IkkeAktuelt
                    is Uttalelse.IkkeVurdert -> FaktastegEntity.Uttalelse.IkkeVurdert
                },
                årsakTilFeilutbetaling = årsakTilFeilutbetaling,
                vurderingAvBrukersUttalelse = (uttalelse as? Uttalelse.Ja)?.begrunnelse,
                oppdaget = oppdaget.tilEntity(id),
                tilbakeført = tilbakeført,
                rettsgebyrÅrFraSaksbehandler = rettsgebyrÅrFraSaksbehandler,
            )
        }

        fun nyPeriode(forskjell: KravgrunnlagSammenligning.Forskjell.NyPeriode) {
            perioder = (
                perioder + FaktaPeriode(
                    id = UUID.randomUUID(),
                    periode = forskjell.periode,
                    rettsligGrunnlag = Hendelsestype.ANNET,
                    rettsligGrunnlagUnderkategori = Hendelsesundertype.ANNET_FRITEKST,
                    endringIKravgrunnlag = forskjell,
                )
            ).sorted()
        }

        internal fun fjernPeriode(forskjell: KravgrunnlagSammenligning.Forskjell.FjernetPeriode) {
            val fjernet = perioder.finn(forskjell.periode)
            perioder = perioder.filterNot { it.id == fjernet.id }
        }

        fun klon(): Vurdering {
            return Vurdering(
                perioder = perioder.map { it.klon() },
                årsakTilFeilutbetaling = årsakTilFeilutbetaling,
                uttalelse = uttalelse,
                oppdaget = oppdaget.klon(),
            )
        }

        sealed interface Oppdaget {
            fun tilFrontendDto(): OppdagetDto

            fun tilEntity(faktavurderingRef: UUID): FaktastegEntity.OppdagetEntity?

            fun erFullstendig(): Boolean

            fun klon(): Oppdaget

            class Vurdering(
                val id: UUID,
                val dato: LocalDate,
                val beskrivelse: String,
                val av: Av,
            ) : Oppdaget {
                override fun tilFrontendDto(): OppdagetDto {
                    return OppdagetDto(
                        dato = dato,
                        av = when (av) {
                            Av.Nav -> OppdagetDto.Av.NAV
                            Av.Bruker -> OppdagetDto.Av.BRUKER
                        },
                        beskrivelse = beskrivelse,
                    )
                }

                override fun erFullstendig(): Boolean = beskrivelse.isNotBlank()

                override fun tilEntity(faktavurderingRef: UUID): FaktastegEntity.OppdagetEntity {
                    return FaktastegEntity.OppdagetEntity(
                        id = id,
                        av = when (av) {
                            Av.Nav -> FaktastegEntity.OppdagetAv.Nav
                            Av.Bruker -> FaktastegEntity.OppdagetAv.Bruker
                        },
                        dato = dato,
                        beskrivelse = beskrivelse,
                        faktavurderingRef = faktavurderingRef,
                    )
                }

                override fun klon(): Oppdaget {
                    return Vurdering(
                        id = UUID.randomUUID(),
                        dato = this.dato,
                        beskrivelse = this.beskrivelse,
                        av = this.av,
                    )
                }
            }

            data object IkkeVurdert : Oppdaget {
                override fun tilFrontendDto(): OppdagetDto {
                    return OppdagetDto(
                        dato = null,
                        av = OppdagetDto.Av.IKKE_VURDERT,
                        beskrivelse = null,
                    )
                }

                override fun erFullstendig(): Boolean = false

                override fun tilEntity(faktavurderingRef: UUID): FaktastegEntity.OppdagetEntity? {
                    return null
                }

                override fun klon(): Oppdaget {
                    return this
                }
            }

            enum class Av {
                Nav,
                Bruker,
            }
        }
    }

    class FaktaPeriode(
        val id: UUID,
        private var periode: Datoperiode,
        var rettsligGrunnlag: Hendelsestype,
        var rettsligGrunnlagUnderkategori: Hendelsesundertype,
        private var endringIKravgrunnlag: KravgrunnlagSammenligning.Forskjell?,
    ) : Comparable<FaktaPeriode> {
        fun tilEntity(faktavurderingRef: UUID): FaktastegEntity.FaktaPeriodeEntity {
            return FaktastegEntity.FaktaPeriodeEntity(
                id = id,
                faktavurderingRef = faktavurderingRef,
                periode = DatoperiodeEntity(fom = periode.fom, tom = periode.tom),
                rettsligGrunnlag = rettsligGrunnlag,
                rettsligGrunnlagUnderkategori = rettsligGrunnlagUnderkategori,
                endringIKravgrunnlag = endringIKravgrunnlag?.tilEntity(
                    faktavurderingPeriodeRef = id,
                    vilkårsvurderingPeriodeRef = null,
                    foreldelsesvurderingPeriodeRef = null,
                ),
            )
        }

        internal fun tilFrontendDto(kravgrunnlag: KravgrunnlagHendelse, eksternFagsakRevurdering: EksternFagsakRevurdering): FaktaPeriodeDto {
            return FaktaPeriodeDto(
                id = id,
                fom = periode.fom,
                tom = periode.tom,
                feilutbetaltBeløp = kravgrunnlag.totaltBeløpFor(periode, eksternFagsakRevurdering).toInt(),
                splittbarePerioder = emptyList(),
                rettsligGrunnlag = listOf(
                    RettsligGrunnlagDto(
                        bestemmelse = rettsligGrunnlag.name,
                        grunnlag = rettsligGrunnlagUnderkategori.name,
                    ),
                ),
                endringIKravgrunnlag = endringIKravgrunnlag?.tilDto(),
            )
        }

        internal fun nyTilFrontendDto(
            kravgrunnlag: KravgrunnlagHendelse,
            eksternFagsakRevurdering: EksternFagsakRevurdering,
        ) = FeilutbetalingsperiodeDto(
            periode = periode,
            feilutbetaltBeløp = kravgrunnlag.totaltBeløpFor(periode, eksternFagsakRevurdering),
            hendelsestype = rettsligGrunnlag,
            hendelsesundertype = rettsligGrunnlagUnderkategori,
        )

        fun vurder(oppdatering: OppdaterFaktaPeriodeDto) {
            rettsligGrunnlag = enumValueOf(oppdatering.rettsligGrunnlag.single().bestemmelse)
            rettsligGrunnlagUnderkategori = enumValueOf(oppdatering.rettsligGrunnlag.single().grunnlag)
        }

        fun nyttKravgrunnlagMottatt(sammendrag: OverordnetSammendrag) {
            endringIKravgrunnlag = null
        }

        fun periodeEndret(forskjell: KravgrunnlagSammenligning.Forskjell.EndretPeriode) {
            endringIKravgrunnlag = forskjell
            if (forskjell.nyPeriode != null) {
                periode = forskjell.nyPeriode
            }
        }

        override fun compareTo(other: FaktaPeriode): Int = periode.compareTo(other.periode)

        fun klon(): FaktaPeriode {
            return FaktaPeriode(
                id = UUID.randomUUID(),
                periode = this.periode,
                rettsligGrunnlag = this.rettsligGrunnlag,
                rettsligGrunnlagUnderkategori = this.rettsligGrunnlagUnderkategori,
                endringIKravgrunnlag = this.endringIKravgrunnlag,
            )
        }

        companion object {
            fun Collection<FaktaPeriode>.fullstendigPeriode() = minOf { it.periode.fom } til maxOf { it.periode.tom }

            fun Collection<FaktaPeriode>.finn(periode: Datoperiode) = single { it.periode == periode }
        }
    }

    sealed interface Uttalelse {
        fun erFullstendig(): Boolean

        class Ja(val begrunnelse: String) : Uttalelse {
            override fun erFullstendig(): Boolean = begrunnelse.isNotBlank()
        }

        data object Nei : Uttalelse {
            override fun erFullstendig(): Boolean = true
        }

        data object IkkeAktuelt : Uttalelse {
            override fun erFullstendig(): Boolean = true
        }

        data object IkkeVurdert : Uttalelse {
            override fun erFullstendig(): Boolean = false
        }
    }
}
