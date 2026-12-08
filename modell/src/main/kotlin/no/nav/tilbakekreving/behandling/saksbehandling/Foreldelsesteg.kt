package no.nav.tilbakekreving.behandling.saksbehandling

import no.nav.tilbakekreving.Klokke
import no.nav.tilbakekreving.api.v1.dto.VurdertForeldelseDto
import no.nav.tilbakekreving.api.v1.dto.VurdertForeldelsesperiodeDto
import no.nav.tilbakekreving.behandling.saksbehandling.Foreldelsesteg.Foreldelseperiode.Companion.erForeldet
import no.nav.tilbakekreving.behandling.saksbehandling.Foreldelsesteg.Foreldelseperiode.Companion.finnForeldetPerioder
import no.nav.tilbakekreving.behandling.saksbehandling.Foreldelsesteg.Foreldelseperiode.Companion.finnIdFor
import no.nav.tilbakekreving.behandlingslogg.Behandlingslogg
import no.nav.tilbakekreving.behandlingslogg.Behandlingsloggstype
import no.nav.tilbakekreving.behandlingslogg.LoggInnslag
import no.nav.tilbakekreving.behandlingslogg.Rolle
import no.nav.tilbakekreving.breeeev.standardtekster.HjemmelForTilbakekreving
import no.nav.tilbakekreving.eksternfagsak.EksternFagsakRevurdering
import no.nav.tilbakekreving.entities.DatoperiodeEntity
import no.nav.tilbakekreving.entities.ForeldelseperiodeEntity
import no.nav.tilbakekreving.entities.ForeldelsesstegEntity
import no.nav.tilbakekreving.entities.ForeldelsesvurderingEntity
import no.nav.tilbakekreving.entities.ForeldelsesvurderingType
import no.nav.tilbakekreving.hendelse.KravgrunnlagHendelse
import no.nav.tilbakekreving.kontrakter.behandlingskontroll.Behandlingssteg
import no.nav.tilbakekreving.kontrakter.foreldelse.Foreldelsesvurderingstype
import no.nav.tilbakekreving.kontrakter.frontend.models.VilkaarsvurderingDto
import no.nav.tilbakekreving.kontrakter.frontend.models.VilkaarsvurderingForeldetDto
import no.nav.tilbakekreving.kontrakter.periode.Datoperiode
import no.nav.tilbakekreving.kravgrunnlag.KravgrunnlagSammenligning
import no.nav.tilbakekreving.kravgrunnlag.KravgrunnlagSammenligning.OverordnetSammendrag
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

class Foreldelsesteg(
    private val id: UUID,
    private var vurdertePerioder: List<Foreldelseperiode>,
    private var tilbakeført: ÅrsakTilTilbakeføring?,
) : Saksbehandlingsteg {
    override val type: Behandlingssteg = Behandlingssteg.FORELDELSE

    override fun erFullstendig(klokke: Klokke): Boolean = vurdertePerioder.all { it.vurdering != Vurdering.IkkeVurdert }

    override fun erPåbegynt(): Boolean = vurdertePerioder.any {
        it.vurdering !is Vurdering.IkkeVurdert && it.vurdering !is Vurdering.AutomatiskIkkeForeldet
    }

    private fun erAutomatiskVurdert(): Boolean = vurdertePerioder.all { it.vurdering is Vurdering.AutomatiskIkkeForeldet }

    override fun trengerNyVurdering(): ÅrsakTilTilbakeføring? {
        return tilbakeført
    }

    override fun underkjennSteget() {
        tilbakeført = ÅrsakTilTilbakeføring.Underkjent
    }

    override fun nullstill(kravgrunnlag: KravgrunnlagHendelse, eksternFagsakRevurdering: EksternFagsakRevurdering) {
        vurdertePerioder = tomVurdering(eksternFagsakRevurdering, kravgrunnlag)
    }

    override fun automatiskVurder(
        kravgrunnlag: KravgrunnlagHendelse,
        klokke: Klokke,
        behandlingslogg: Behandlingslogg,
        behandlingId: UUID,
    ) {
        val førsteUtbetalingFom = kravgrunnlag.perioder().minOf { it.periode().fom }
        val vurderingsdato = klokke.dagensDato()
        val kanVæreForeldet = vurderingsdato > førsteUtbetalingFom.plusMonths(30)
        if (kanVæreForeldet && !erAutomatiskVurdert()) return

        vurdertePerioder
            .filter { it.vurdering.kanOverstyresAutomatisk() }
            .forEach {
                if (kanVæreForeldet) {
                    it.vurderForeldelse(Vurdering.IkkeVurdert)
                } else {
                    it.vurderForeldelse(
                        Vurdering.AutomatiskIkkeForeldet.opprett(
                            førsteUtbetalingFom = førsteUtbetalingFom,
                            vurderingsdato = vurderingsdato,
                        ),
                    )
                }
            }
        if (erAutomatiskVurdert()) {
            tilbakeført = null
        }
        behandlingslogg.lagre(
            LoggInnslag.opprett(
                behandlingId = behandlingId,
                opprettetTid = klokke.nå(),
                behandlingsloggstype = if (erAutomatiskVurdert()) {
                    Behandlingsloggstype.AUTOMATISK_FORELDELSE_VURDERT
                } else {
                    Behandlingsloggstype.AUTOMATISK_FORELDELSE_FJERNET
                },
                rolle = Rolle.VEDTAKSLØSNING,
                behandlerIdent = "VL",
                ekstraInfo = emptyMap(),
            ),
        )
    }

    internal fun vurderForeldelse(
        periode: Datoperiode,
        vurdering: Vurdering,
    ) {
        val periodeId = vurdertePerioder.finnIdFor(periode) // I fremtiden ønsker vi å sende inn id, ikke periode
        vurderForeldelse(periodeId, vurdering)
    }

    internal fun vurderForeldelse(
        periodeId: UUID,
        vurdering: Vurdering,
    ) {
        // TODO: Ordentlig feilhåndtering i stedet for NoSuchElementException ved ugyldig periode
        vurdertePerioder.single { it.id == periodeId }.vurderForeldelse(vurdering)
        tilbakeført = null
    }

    fun erForeldet(periode: Datoperiode): Boolean {
        return vurdertePerioder.erForeldet(periode)
    }

    fun hjemlerForTilbakekreving() = vurdertePerioder.flatMap { it.vurdering.hjemlerForTilbakekreving() }.distinct()

    fun harTilleggsfrist(): Boolean = vurdertePerioder.any { it.vurdering is Vurdering.Tilleggsfrist }

    override fun nyttKravgrunnlagMottatt(sammendrag: OverordnetSammendrag) {
        vurdertePerioder.forEach { it.nyttKravgrunnlagMottatt(sammendrag) }
    }

    override fun periodeEndret(forskjell: KravgrunnlagSammenligning.Forskjell.EndretPeriode) {
        tilbakeført = ÅrsakTilTilbakeføring.NyttKravgrunnlag
        vurdertePerioder
            .single { it.id == vurdertePerioder.finnIdFor(forskjell.periode) }
            .periodeEndret(forskjell)
    }

    override fun nyPeriode(periode: KravgrunnlagSammenligning.Forskjell.NyPeriode) {
        tilbakeført = ÅrsakTilTilbakeføring.NyttKravgrunnlag
        vurdertePerioder = (
            vurdertePerioder + Foreldelseperiode.opprett(
                periode = periode.periode,
                endringIKravgrunnlag = periode,
            )
        ).sorted()
    }

    override fun periodeFjernet(periode: KravgrunnlagSammenligning.Forskjell.FjernetPeriode) {
        tilbakeført = ÅrsakTilTilbakeføring.NyttKravgrunnlag
        val id = vurdertePerioder.finnIdFor(periode.periode)
        vurdertePerioder = vurdertePerioder.filterNot { it.id == id }
    }

    fun foreldetPerioder(): List<Datoperiode> = vurdertePerioder.finnForeldetPerioder()

    fun tilFrontendDto(
        kravgrunnlag: KravgrunnlagHendelse,
        revurdering: EksternFagsakRevurdering,
    ): VurdertForeldelseDto {
        return VurdertForeldelseDto(
            foreldetPerioder = vurdertePerioder.map { it.tilFrontendDto(kravgrunnlag, revurdering) },
        )
    }

    fun tilEntity(behandlingRef: UUID): ForeldelsesstegEntity {
        return ForeldelsesstegEntity(
            id = id,
            behandlingRef = behandlingRef,
            vurdertePerioder = vurdertePerioder.map { it.tilEntity(id) },
            tilbakeført = tilbakeført,
        )
    }

    internal fun foreldetPerioder(vilkårsvurdersperioder: List<Datoperiode>): List<VilkaarsvurderingDto> {
        return foreldetPerioder()
            .groupBy { foreldetPeriode ->
                vilkårsvurdersperioder.firstOrNull { foreldetPeriode.tom < it.fom }
            }
            .map { (_, perioder) ->
                VilkaarsvurderingDto(
                    id = UUID.randomUUID(),
                    fom = perioder.minOf { it.fom },
                    tom = perioder.maxOf { it.tom },
                    delbarePerioder = emptyList(),
                    valg = VilkaarsvurderingForeldetDto(),
                    endringIKravgrunnlag = null,
                    tilbakeført = null,
                )
            }
    }

    class Foreldelseperiode internal constructor(
        val id: UUID,
        private var periode: Datoperiode,
        private var _vurdering: Vurdering,
        private var endringIKravgrunnlag: KravgrunnlagSammenligning.Forskjell?,
    ) : Comparable<Foreldelseperiode> {
        val vurdering get() = _vurdering

        fun vurderForeldelse(vurdering: Vurdering) {
            this._vurdering = vurdering
        }

        fun tilEntity(foreldelsesvurderingRef: UUID): ForeldelseperiodeEntity {
            return ForeldelseperiodeEntity(
                id = id,
                foreldelsesvurderingRef = foreldelsesvurderingRef,
                periode = DatoperiodeEntity(periode.fom, periode.tom),
                foreldelsesvurdering = _vurdering.tilEntity(),
                endringIKravgrunnlag = endringIKravgrunnlag?.tilEntity(
                    faktavurderingPeriodeRef = null,
                    vilkårsvurderingPeriodeRef = null,
                    foreldelsesvurderingPeriodeRef = id,
                ),
            )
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

        override fun compareTo(other: Foreldelseperiode): Int = periode.compareTo(other.periode)

        fun tilFrontendDto(kravgrunnlag: KravgrunnlagHendelse, revurdering: EksternFagsakRevurdering) = VurdertForeldelsesperiodeDto(
            periode = periode,
            feilutbetaltBeløp = kravgrunnlag.totaltBeløpFor(periode, revurdering),
            begrunnelse = vurdering.begrunnelse,
            foreldelsesvurderingstype =
                when (vurdering) {
                    is Vurdering.IkkeForeldet -> Foreldelsesvurderingstype.IKKE_FORELDET
                    is Vurdering.AutomatiskIkkeForeldet -> Foreldelsesvurderingstype.AUTOMATISK_VURDERT_IKKE_FORELDET
                    is Vurdering.Foreldet -> Foreldelsesvurderingstype.FORELDET
                    is Vurdering.IkkeVurdert -> Foreldelsesvurderingstype.IKKE_VURDERT
                    is Vurdering.Tilleggsfrist -> Foreldelsesvurderingstype.TILLEGGSFRIST
                },
            foreldelsesfrist = vurdering.frist,
            oppdagelsesdato = (vurdering as? Vurdering.Tilleggsfrist)?.oppdaget,
        )

        fun klon(): Foreldelseperiode {
            return Foreldelseperiode(
                id = UUID.randomUUID(),
                periode = this.periode,
                _vurdering = this._vurdering,
                endringIKravgrunnlag = this.endringIKravgrunnlag,
            )
        }

        companion object {
            fun opprett(
                periode: Datoperiode,
                endringIKravgrunnlag: KravgrunnlagSammenligning.Forskjell? = null,
            ) =
                Foreldelseperiode(
                    id = UUID.randomUUID(),
                    periode = periode,
                    _vurdering = Vurdering.IkkeVurdert,
                    endringIKravgrunnlag = endringIKravgrunnlag,
                )

            fun List<Foreldelseperiode>.erForeldet(periode: Datoperiode) = filter { it.periode overlapper periode }.all { it.vurdering is Vurdering.Foreldet }

            fun List<Foreldelseperiode>.finnIdFor(periode: Datoperiode) = single { it.periode overlapper periode }.id

            fun List<Foreldelseperiode>.finnForeldetPerioder() = filter { it.vurdering is Vurdering.Foreldet }.map(Foreldelseperiode::periode)
        }
    }

    sealed interface Vurdering {
        val begrunnelse: String? get() = null
        val frist: LocalDate? get() = null

        fun tilEntity(): ForeldelsesvurderingEntity

        fun hjemlerForTilbakekreving(): List<HjemmelForTilbakekreving>

        fun kanOverstyresAutomatisk(): Boolean

        fun erForeldet(): Boolean

        fun tilForskjell(periode: Datoperiode, beløp: BigDecimal): KravgrunnlagSammenligning.Forskjell

        class IkkeForeldet(override val begrunnelse: String) : Vurdering {
            override fun kanOverstyresAutomatisk() = false

            override fun erForeldet() = false

            override fun tilForskjell(periode: Datoperiode, beløp: BigDecimal): KravgrunnlagSammenligning.Forskjell {
                return KravgrunnlagSammenligning.Forskjell.NyPeriode(
                    periode = periode,
                    nyttBeløp = beløp,
                )
            }

            override fun tilEntity(): ForeldelsesvurderingEntity {
                return ForeldelsesvurderingEntity(
                    type = ForeldelsesvurderingType.IKKE_FORELDET,
                    begrunnelse = begrunnelse,
                    frist = null,
                    oppdaget = null,
                )
            }

            override fun hjemlerForTilbakekreving(): List<HjemmelForTilbakekreving> = emptyList()
        }

        object IkkeVurdert : Vurdering {
            override fun kanOverstyresAutomatisk() = true

            override fun erForeldet() = false

            override fun tilForskjell(periode: Datoperiode, beløp: BigDecimal): KravgrunnlagSammenligning.Forskjell {
                return KravgrunnlagSammenligning.Forskjell.NyPeriode(
                    periode = periode,
                    nyttBeløp = beløp,
                )
            }

            override fun tilEntity(): ForeldelsesvurderingEntity {
                return ForeldelsesvurderingEntity(
                    type = ForeldelsesvurderingType.IKKE_VURDERT,
                    begrunnelse = null,
                    frist = null,
                    oppdaget = null,
                )
            }

            override fun hjemlerForTilbakekreving(): List<HjemmelForTilbakekreving> = emptyList()
        }

        class AutomatiskIkkeForeldet(
            override val begrunnelse: String,
        ) : Vurdering {
            override fun kanOverstyresAutomatisk() = true

            override fun erForeldet() = false

            override fun tilForskjell(periode: Datoperiode, beløp: BigDecimal): KravgrunnlagSammenligning.Forskjell {
                return KravgrunnlagSammenligning.Forskjell.NyPeriode(
                    periode = periode,
                    nyttBeløp = beløp,
                )
            }

            override fun tilEntity(): ForeldelsesvurderingEntity {
                return ForeldelsesvurderingEntity(
                    type = ForeldelsesvurderingType.AUTOMATISK_IKKE_FORELDET,
                    begrunnelse = begrunnelse,
                    frist = null,
                    oppdaget = null,
                )
            }

            override fun hjemlerForTilbakekreving(): List<HjemmelForTilbakekreving> = emptyList()

            companion object {
                private val SAKSBEHANDLER_FORMAT = DateTimeFormatter.ofPattern("d. MMMM yyyy", Locale.of("nb"))

                fun opprett(
                    førsteUtbetalingFom: LocalDate,
                    vurderingsdato: LocalDate,
                ): AutomatiskIkkeForeldet {
                    return AutomatiskIkkeForeldet(
                        begrunnelse = buildString {
                            appendLine("Ingen perioder er foreldet fordi det er mindre enn tre år siden første feilutbetaling fant sted. Dette følger av foreldelsesloven §§ 2 og 3.")
                            appendLine()
                            appendLine("Perioden er automatisk vurdert fordi det er mer enn 6 måneder til foreldelse inntreffer.")
                            appendLine()
                            appendLine("Ved den automatiske vurderingen av foreldelse er det tatt utgangspunkt i ${førsteUtbetalingFom.format(SAKSBEHANDLER_FORMAT)}, som er den første dagen i feilutbetalingsperioden.")
                            appendLine()
                            appendLine("Merk at foreldelse skal vurderes fra utbetalingstidspunktet, og at første dag i feilutbetalingsperioden har blitt valgt på grunn av automatiseringshensyn.")
                            appendLine()
                            append("Automatisk vurdering av foreldelse ble gjort ${vurderingsdato.format(SAKSBEHANDLER_FORMAT)}, som er den datoen saken ble sendt til beslutter")
                        },
                    )
                }
            }
        }

        class Tilleggsfrist(override val frist: LocalDate, val oppdaget: LocalDate) : Vurdering {
            override fun kanOverstyresAutomatisk() = false

            override fun erForeldet() = false

            override fun tilForskjell(periode: Datoperiode, beløp: BigDecimal): KravgrunnlagSammenligning.Forskjell {
                return KravgrunnlagSammenligning.Forskjell.NyPeriode(
                    periode = periode,
                    nyttBeløp = beløp,
                )
            }

            override fun tilEntity(): ForeldelsesvurderingEntity {
                return ForeldelsesvurderingEntity(
                    type = ForeldelsesvurderingType.TILLEGGSFRIST,
                    frist = frist,
                    oppdaget = oppdaget,
                    begrunnelse = null,
                )
            }

            override fun hjemlerForTilbakekreving(): List<HjemmelForTilbakekreving> = listOf(
                HjemmelForTilbakekreving.FORELDELSESLOVEN_2,
                HjemmelForTilbakekreving.FORELDELSESLOVEN_3,
                HjemmelForTilbakekreving.FORELDELSESLOVEN_10,
            )
        }

        class Foreldet(
            override val begrunnelse: String,
            override val frist: LocalDate?,
        ) : Vurdering {
            override fun kanOverstyresAutomatisk() = false

            override fun erForeldet() = true

            override fun tilForskjell(periode: Datoperiode, beløp: BigDecimal): KravgrunnlagSammenligning.Forskjell {
                return KravgrunnlagSammenligning.Forskjell.FjernetPeriode(
                    periode = periode,
                    beløp = beløp,
                )
            }

            override fun tilEntity(): ForeldelsesvurderingEntity {
                return ForeldelsesvurderingEntity(
                    type = ForeldelsesvurderingType.FORELDET,
                    begrunnelse = begrunnelse,
                    frist = frist,
                    oppdaget = null,
                )
            }

            override fun hjemlerForTilbakekreving(): List<HjemmelForTilbakekreving> = listOf(
                HjemmelForTilbakekreving.FORELDELSESLOVEN_2,
                HjemmelForTilbakekreving.FORELDELSESLOVEN_3,
            )
        }
    }

    fun klon(): Foreldelsesteg {
        return Foreldelsesteg(
            id = UUID.randomUUID(),
            vurdertePerioder = this.vurdertePerioder.map { it.klon() },
            tilbakeført = ÅrsakTilTilbakeføring.Revurdering,
        )
    }

    companion object {
        fun opprett(
            eksternFagsakRevurdering: EksternFagsakRevurdering,
            kravgrunnlag: KravgrunnlagHendelse,
        ): Foreldelsesteg {
            return Foreldelsesteg(
                id = UUID.randomUUID(),
                vurdertePerioder = tomVurdering(eksternFagsakRevurdering, kravgrunnlag),
                tilbakeført = null,
            )
        }

        private fun tomVurdering(
            eksternFagsakRevurdering: EksternFagsakRevurdering,
            kravgrunnlag: KravgrunnlagHendelse,
        ): List<Foreldelseperiode> {
            return kravgrunnlag.datoperioder(eksternFagsakRevurdering).map(Foreldelseperiode::opprett)
        }
    }
}
