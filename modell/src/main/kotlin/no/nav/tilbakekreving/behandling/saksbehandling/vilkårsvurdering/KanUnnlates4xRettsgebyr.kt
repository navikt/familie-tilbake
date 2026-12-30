package no.nav.tilbakekreving.behandling.saksbehandling.vilkårsvurdering

import no.nav.tilbakekreving.Rettsgebyr
import no.nav.tilbakekreving.api.v1.dto.SkalUnnlates
import no.nav.tilbakekreving.beregning.Reduksjon
import no.nav.tilbakekreving.breeeev.begrunnelse.VilkårsvurderingBegrunnelse
import no.nav.tilbakekreving.endring.VurdertUtbetaling
import no.nav.tilbakekreving.entities.KanUnnlatesEntity
import no.nav.tilbakekreving.kontrakter.frontend.models.FaktaOmFeilutbetalingDto
import no.nav.tilbakekreving.kontrakter.frontend.models.IkkeAktueltDto
import no.nav.tilbakekreving.kontrakter.frontend.models.NeiSaerligeGrunnerDto
import no.nav.tilbakekreving.kontrakter.frontend.models.SkalIkkeUnnlatesDto
import no.nav.tilbakekreving.kontrakter.frontend.models.SkalUnnlatesDto
import no.nav.tilbakekreving.kontrakter.frontend.models.UnnlatelseDto
import no.nav.tilbakekreving.kontrakter.periode.Datoperiode
import java.math.BigDecimal

// §22-15 6. ledd
sealed interface KanUnnlates4xRettsgebyr {
    fun reduksjon(): Reduksjon

    fun reduksjon(beløpIBehold: BigDecimal): Reduksjon

    fun oppsummering(): VurdertUtbetaling.JaNeiVurdering

    fun tilEntity(): KanUnnlatesEntity

    fun påkrevdeVurderinger(): Set<VilkårsvurderingBegrunnelse>

    fun påkrevdeVurderingerGodTro(): Set<VilkårsvurderingBegrunnelse>

    fun skalTilbakekreves(): Boolean

    fun tilFrontendDTO(): SkalUnnlates

    fun reduksjonMomenter(): ReduksjonMomenter? = null

    fun tilFrontendDto(): UnnlatelseDto

    fun begrunnelseForUnnlatelse(): String? = null

    class Unnlates(
        private val begrunnelseForUnnlatelse: String?,
    ) : KanUnnlates4xRettsgebyr {
        override fun reduksjon(): Reduksjon = Reduksjon.IngenTilbakekreving()

        override fun reduksjon(beløpIBehold: BigDecimal): Reduksjon = Reduksjon.IngenTilbakekreving()

        override fun oppsummering(): VurdertUtbetaling.JaNeiVurdering {
            return VurdertUtbetaling.JaNeiVurdering.Ja
        }

        private fun fellesVurderinger(): Set<VilkårsvurderingBegrunnelse> = setOf(VilkårsvurderingBegrunnelse.UNNLATES_4_RETTSGEBYR)

        override fun påkrevdeVurderinger(): Set<VilkårsvurderingBegrunnelse> = fellesVurderinger()

        override fun påkrevdeVurderingerGodTro(): Set<VilkårsvurderingBegrunnelse> = fellesVurderinger()

        override fun tilEntity(): KanUnnlatesEntity = KanUnnlatesEntity.UNNLATES

        override fun skalTilbakekreves(): Boolean = false

        override fun tilFrontendDTO(): SkalUnnlates = SkalUnnlates.UNNLATES

        override fun tilFrontendDto(): UnnlatelseDto {
            return SkalUnnlatesDto(
                begrunnelse = begrunnelseForUnnlatelse!!,
            )
        }

        override fun begrunnelseForUnnlatelse() = begrunnelseForUnnlatelse
    }

    class SkalIkkeUnnlates(
        private val reduksjonMomenter: ReduksjonMomenter,
    ) : KanUnnlates4xRettsgebyr {
        override fun reduksjon(): Reduksjon = reduksjonMomenter.reduksjon()

        override fun reduksjon(beløpIBehold: BigDecimal): Reduksjon = reduksjonMomenter.reduksjon(beløpIBehold)

        override fun oppsummering(): VurdertUtbetaling.JaNeiVurdering {
            return VurdertUtbetaling.JaNeiVurdering.Nei
        }

        private fun fellesVurderinger(): Set<VilkårsvurderingBegrunnelse> = setOf(VilkårsvurderingBegrunnelse.SKAL_IKKE_UNNLATES_4_RETTSGEBYR) + reduksjonMomenter.påkrevdeVurderinger()

        override fun påkrevdeVurderinger(): Set<VilkårsvurderingBegrunnelse> = setOf(reduksjon().tilbakekrevingsbegrunnelse()) + fellesVurderinger()

        override fun påkrevdeVurderingerGodTro(): Set<VilkårsvurderingBegrunnelse> = setOf(VilkårsvurderingBegrunnelse.GOD_TRO_BELØP_I_BEHOLD) + fellesVurderinger()

        override fun tilEntity(): KanUnnlatesEntity = KanUnnlatesEntity.SKAL_IKKE_UNNLATES

        override fun skalTilbakekreves(): Boolean = true

        override fun tilFrontendDTO(): SkalUnnlates = SkalUnnlates.TILBAKEKREVES

        override fun tilFrontendDto(): UnnlatelseDto {
            return SkalIkkeUnnlatesDto(
                begrunnelse = reduksjonMomenter.begrunnelse,
                erDetSærligeGrunner = reduksjonMomenter.tilFrontendDto(),
            )
        }

        override fun reduksjonMomenter(): ReduksjonMomenter {
            return reduksjonMomenter
        }
    }

    class ErOver4xRettsgebyr(
        private val reduksjon: ReduksjonMomenter,
    ) : KanUnnlates4xRettsgebyr {
        override fun reduksjon(): Reduksjon {
            return reduksjon.reduksjon()
        }

        override fun reduksjon(beløpIBehold: BigDecimal): Reduksjon = reduksjon.reduksjon()

        override fun oppsummering(): VurdertUtbetaling.JaNeiVurdering {
            return VurdertUtbetaling.JaNeiVurdering.Nei
        }

        private fun fellesVurderinger(): Set<VilkårsvurderingBegrunnelse> = reduksjon.påkrevdeVurderinger()

        override fun påkrevdeVurderinger(): Set<VilkårsvurderingBegrunnelse> = setOf(reduksjon().tilbakekrevingsbegrunnelse()) + fellesVurderinger()

        override fun påkrevdeVurderingerGodTro(): Set<VilkårsvurderingBegrunnelse> = setOf(VilkårsvurderingBegrunnelse.GOD_TRO_BELØP_I_BEHOLD) + fellesVurderinger()

        override fun tilEntity(): KanUnnlatesEntity = KanUnnlatesEntity.OVER_4_RETTSGEBYR

        override fun skalTilbakekreves(): Boolean = true

        override fun tilFrontendDTO(): SkalUnnlates = SkalUnnlates.OVER_4_RETTSGEBYR

        override fun tilFrontendDto(): UnnlatelseDto {
            return IkkeAktueltDto(reduksjon.tilFrontendDto())
        }

        override fun reduksjonMomenter(): ReduksjonMomenter {
            return reduksjon
        }
    }

    object IkkeVurdert : KanUnnlates4xRettsgebyr {
        override fun reduksjon(): Reduksjon {
            return Reduksjon.FullstendigTilbakekreving()
        }

        override fun reduksjon(beløpIBehold: BigDecimal): Reduksjon {
            return Reduksjon.FullstendigTilbakekreving()
        }

        override fun oppsummering(): VurdertUtbetaling.JaNeiVurdering {
            return VurdertUtbetaling.JaNeiVurdering.Nei
        }

        override fun tilEntity(): KanUnnlatesEntity {
            return KanUnnlatesEntity.IKKE_VURDERT
        }

        private fun fellesVurderinger(): Set<VilkårsvurderingBegrunnelse> = setOf(VilkårsvurderingBegrunnelse.SKAL_IKKE_UNNLATES_4_RETTSGEBYR)

        override fun påkrevdeVurderinger(): Set<VilkårsvurderingBegrunnelse> {
            return setOf(VilkårsvurderingBegrunnelse.TILBAKEKREVES, VilkårsvurderingBegrunnelse.IKKE_REDUSERT_SÆRLIGE_GRUNNER) + fellesVurderinger()
        }

        override fun påkrevdeVurderingerGodTro(): Set<VilkårsvurderingBegrunnelse> {
            return setOf(VilkårsvurderingBegrunnelse.GOD_TRO_BELØP_I_BEHOLD, VilkårsvurderingBegrunnelse.IKKE_REDUSERT_GOD_TRO) + fellesVurderinger()
        }

        override fun skalTilbakekreves(): Boolean {
            return true
        }

        override fun tilFrontendDTO(): SkalUnnlates {
            return SkalUnnlates.TILBAKEKREVES
        }

        override fun tilFrontendDto(): UnnlatelseDto {
            return IkkeAktueltDto(
                NeiSaerligeGrunnerDto(
                    særligeGrunnerMot = emptyList(),
                    begrunnelse = "Vurdering av særlige grunner har tidligere ikke vært mulig",
                    annetBegrunnelse = null,
                ),
            )
        }
    }

    companion object {
        fun kanUnnlates(fullstendigVedtaksperiode: Datoperiode, årForRettsgebyr: Int?, beløp: BigDecimal) = when {
            beløp < Rettsgebyr.fireRettsgebyrForÅr(fullstendigVedtaksperiode.fom.year).toBigDecimal() -> KanUnnlates.Ja
            beløp >= Rettsgebyr.fireRettsgebyrForÅr(fullstendigVedtaksperiode.tom.year).toBigDecimal() -> KanUnnlates.Nei
            årForRettsgebyr == null -> KanUnnlates.Usikkert
            beløp < Rettsgebyr.fireRettsgebyrForÅr(årForRettsgebyr).toBigDecimal() -> KanUnnlates.Ja
            else -> KanUnnlates.Nei
        }
    }

    enum class KanUnnlates {
        Ja,
        Nei,
        Usikkert,
        ;

        fun tilFrontendDto(): FaktaOmFeilutbetalingDto.Status4xRettsgebyret = when (this) {
            Ja -> FaktaOmFeilutbetalingDto.Status4xRettsgebyret.UNDER
            Nei -> FaktaOmFeilutbetalingDto.Status4xRettsgebyret.OVER
            Usikkert -> FaktaOmFeilutbetalingDto.Status4xRettsgebyret.USIKKER
        }
    }
}

private fun Reduksjon.tilbakekrevingsbegrunnelse(): VilkårsvurderingBegrunnelse = if (andelTilbakekreves?.signum() == 0) {
    VilkårsvurderingBegrunnelse.INGEN_TILBAKEKREVING
} else {
    VilkårsvurderingBegrunnelse.TILBAKEKREVES
}
