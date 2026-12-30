package no.nav.tilbakekreving.behandling.saksbehandling.vilkårsvurdering

import no.nav.tilbakekreving.Klokke
import no.nav.tilbakekreving.Rettsgebyr
import no.nav.tilbakekreving.api.v1.dto.BigQueryVilkårsvurderingsperiodeDto
import no.nav.tilbakekreving.api.v1.dto.VurdertVilkårsvurderingDto
import no.nav.tilbakekreving.api.v1.dto.VurdertVilkårsvurderingsperiodeDto
import no.nav.tilbakekreving.behandling.saksbehandling.Foreldelsesteg
import no.nav.tilbakekreving.behandling.saksbehandling.Saksbehandlingsteg
import no.nav.tilbakekreving.behandling.saksbehandling.vilkårsvurdering.Vilkårsvurderingsteg.Vilkårsvurderingsperiode.Companion.nullstillTilbakeført
import no.nav.tilbakekreving.behandling.saksbehandling.vilkårsvurdering.Vilkårsvurderingsteg.Vilkårsvurderingsperiode.Companion.tilFrontendDto
import no.nav.tilbakekreving.behandling.saksbehandling.vilkårsvurdering.Vilkårsvurderingsteg.Vilkårsvurderingsperiode.Companion.trengerNyVurdering
import no.nav.tilbakekreving.behandling.saksbehandling.ÅrsakTilTilbakeføring
import no.nav.tilbakekreving.beregning.Reduksjon
import no.nav.tilbakekreving.beregning.adapter.VilkårsvurderingAdapter
import no.nav.tilbakekreving.beregning.adapter.VilkårsvurdertPeriodeAdapter
import no.nav.tilbakekreving.bigquery.AktsomhetsgradMapper
import no.nav.tilbakekreving.breeeev.BegrunnetPeriode
import no.nav.tilbakekreving.breeeev.begrunnelse.MeldingTilSaksbehandler
import no.nav.tilbakekreving.breeeev.begrunnelse.VilkårsvurderingBegrunnelse
import no.nav.tilbakekreving.breeeev.standardtekster.HjemmelForTilbakekreving
import no.nav.tilbakekreving.eksternfagsak.EksternFagsakRevurdering
import no.nav.tilbakekreving.entities.DatoperiodeEntity
import no.nav.tilbakekreving.entities.VilkårsvurderingsperiodeEntity
import no.nav.tilbakekreving.entities.VilkårsvurderingstegEntity
import no.nav.tilbakekreving.feil.ModellFeil
import no.nav.tilbakekreving.feil.Sporing
import no.nav.tilbakekreving.hendelse.KravgrunnlagHendelse
import no.nav.tilbakekreving.kontrakter.behandlingskontroll.Behandlingssteg
import no.nav.tilbakekreving.kontrakter.faktaomfeilutbetaling.Hendelsestype
import no.nav.tilbakekreving.kontrakter.frontend.models.PeriodeDto
import no.nav.tilbakekreving.kontrakter.frontend.models.PeriodeInfoDto
import no.nav.tilbakekreving.kontrakter.frontend.models.SammenslaaingDto
import no.nav.tilbakekreving.kontrakter.frontend.models.VilkaarsvurderingDto
import no.nav.tilbakekreving.kontrakter.periode.Datoperiode
import no.nav.tilbakekreving.kontrakter.periode.Datoperiode.Companion.overordnet
import no.nav.tilbakekreving.kontrakter.periode.til
import no.nav.tilbakekreving.kontrakter.vilkårsvurdering.Vurdering
import no.nav.tilbakekreving.kravgrunnlag.KravgrunnlagSammenligning
import no.nav.tilbakekreving.kravgrunnlag.KravgrunnlagSammenligning.OverordnetSammendrag
import org.slf4j.LoggerFactory
import java.math.BigDecimal
import java.util.UUID
import kotlin.math.abs

class Vilkårsvurderingsteg(
    private val id: UUID,
    private var vurderinger: List<Vilkårsvurderingsperiode>,
    private var tilbakeført: ÅrsakTilTilbakeføring?,
) : Saksbehandlingsteg, VilkårsvurderingAdapter {
    override val type: Behandlingssteg = Behandlingssteg.VILKÅRSVURDERING

    fun klon(): Vilkårsvurderingsteg {
        var forrigeVurdering: Vilkårsvurderingsperiode? = null
        return Vilkårsvurderingsteg(
            id = UUID.randomUUID(),
            vurderinger = vurderinger.map {
                forrigeVurdering = it.klon(forrigeVurdering)
                forrigeVurdering
            },
            tilbakeført = ÅrsakTilTilbakeføring.Revurdering,
        )
    }

    override fun erFullstendig(klokke: Klokke): Boolean = vurderinger.none { it.vurdering is ForårsaketAvBruker.IkkeVurdert }

    override fun erPåbegynt(): Boolean = vurderinger.any { it.vurdering.underliggendeVurdering() !is ForårsaketAvBruker.IkkeVurdert }

    override fun trengerNyVurdering(): ÅrsakTilTilbakeføring? {
        return vurderinger.trengerNyVurdering() ?: tilbakeført
    }

    override fun underkjennSteget() {
        tilbakeført = ÅrsakTilTilbakeføring.Underkjent
    }

    fun tilEntity(behandlingRef: UUID): VilkårsvurderingstegEntity {
        return VilkårsvurderingstegEntity(
            id = id,
            behandlingRef = behandlingRef,
            vurderinger = vurderinger.map { it.tilEntity(id) },
            tilbakeført = tilbakeført,
        )
    }

    override fun nullstill(
        kravgrunnlag: KravgrunnlagHendelse,
        eksternFagsakRevurdering: EksternFagsakRevurdering,
    ) {
        this.vurderinger = tomVurdering(eksternFagsakRevurdering, kravgrunnlag)
    }

    internal fun vurder(
        periode: Datoperiode,
        vurdering: ForårsaketAvBruker,
        sporing: Sporing,
    ) {
        val funnetVurdering = vurderinger.singleOrNull { it.vurdering !is ForårsaketAvBruker.KopiertVurdering && it.periode().overlapper(periode) }
            ?: throw ModellFeil.UgyldigOperasjonException(
                melding = "Fant ingen Vilkårsvurderingsperiode for periode $periode. Perioden kan være foreldet",
                sporing = sporing,
            )
        vurder(funnetVurdering.id, vurdering)
    }

    internal fun vurder(
        id: UUID,
        vurdering: ForårsaketAvBruker,
    ) {
        // TODO: Ordentlig feilhåndtering i stedet for NoSuchElementException ved ugyldig periode
        val periode = vurderinger.single { it.id == id }
        periode.vurder(vurdering)
        vurderinger.nullstillTilbakeført(periode)
        tilbakeført = null
    }

    private fun finnIdForPeriode(periode: Datoperiode): UUID {
        // TODO: Ordentlig feilhåndtering i stedet for NoSuchElementException ved ugyldig periode
        return vurderinger.single { it.periode() == periode }.id
    }

    private fun finnPeriode(periode: Datoperiode): Vilkårsvurderingsperiode {
        val id = finnIdForPeriode(periode)
        return vurderinger.single { it.id == id }
    }

    private fun finnPeriodeMedId(id: UUID): Vilkårsvurderingsperiode {
        return vurderinger.single { it.id == id }
    }

    override fun nyttKravgrunnlagMottatt(sammendrag: OverordnetSammendrag) {
        vurderinger.forEach { it.nyttKravgrunnlagMottatt(sammendrag) }
    }

    override fun periodeEndret(forskjell: KravgrunnlagSammenligning.Forskjell.EndretPeriode) {
        finnPeriode(forskjell.periode).periodeEndret(forskjell)
    }

    override fun nyPeriode(periode: KravgrunnlagSammenligning.Forskjell.NyPeriode) {
        if (vurderinger.any { it.periode().overlapper(periode.periode) }) return

        val forrigePeriode = vurderinger
            .lastOrNull { it.periode() < periode.periode }
            ?.takeIf { it.vurdering.underliggendeVurdering() is ForårsaketAvBruker.IkkeVurdert }
        val nåværendeVurdering = Vilkårsvurderingsperiode.opprett(
            periode = periode.periode,
            forrigePeriode = forrigePeriode,
            endringIKravgrunnnlag = periode,
            tilbakeført = ÅrsakTilTilbakeføring.NyttKravgrunnlag,
        )

        val nestePeriode = vurderinger.firstOrNull { it.periode() > periode.periode }
        when {
            nestePeriode == null -> Unit
            nestePeriode.vurdering.underliggendeVurdering() is ForårsaketAvBruker.IkkeVurdert -> {
                nestePeriode.kopierVurdering(nåværendeVurdering)
            }
            nestePeriode.vurdering is ForårsaketAvBruker.KopiertVurdering -> {
                nestePeriode.vurder(ForårsaketAvBruker.IkkeVurdert())
            }
        }
        vurderinger = (vurderinger + nåværendeVurdering).sorted()
    }

    override fun periodeFjernet(periode: KravgrunnlagSammenligning.Forskjell.FjernetPeriode) {
        val fjernet = vurderinger.singleOrNull { periode.periode.overlapper(it.periode()) }
        if (fjernet != null) {
            vurderinger = vurderinger.filterNot { it == fjernet }
            val kopiert = vurderinger.singleOrNull { (it.vurdering as? ForårsaketAvBruker.KopiertVurdering)?.forrigePeriodeId == fjernet.id }
            if (kopiert != null) {
                when (fjernet.vurdering) {
                    // Hvis perioden som er fjernet kopierer tidligere perioder splitter vi opp vurderingen sånn at etterfølgende perioder må vurderes på nytt
                    is ForårsaketAvBruker.KopiertVurdering -> kopiert.vurder(ForårsaketAvBruker.IkkeVurdert())
                    // Hvis perioden som fjernes har vurdering tar neste perioden over denne vurderingen
                    else -> kopiert.vurder(fjernet.vurdering)
                }
            }
        }
    }

    fun oppsummer(periode: Datoperiode) = finnPeriode(periode).vurdering.oppsummerVurdering()

    fun hjemlerForTilbakekreving(): List<HjemmelForTilbakekreving> = if (vurderinger.any { it.renter() }) {
        listOf(HjemmelForTilbakekreving.FOLKETRYGDLOVEN_22_17A)
    } else {
        emptyList()
    }

    override fun perioder(): Set<VilkårsvurdertPeriodeAdapter> {
        return vurderinger.toSet()
    }

    internal fun bigqueryPerioder(): List<BigQueryVilkårsvurderingsperiodeDto> = vurderinger.mapNotNull { periode ->
        AktsomhetsgradMapper.fraVurdering(periode.vurdering.underliggendeVurdering().vurderingstype())?.let { aktsomhetsgrad ->
            BigQueryVilkårsvurderingsperiodeDto(
                periodeId = periode.id,
                periode = periode.periode(),
                aktsomhetsgrad = aktsomhetsgrad,
            )
        }
    }

    fun tilFrontendDto(
        kravgrunnlag: KravgrunnlagHendelse,
        revurdering: EksternFagsakRevurdering,
        foreldelsesteg: Foreldelsesteg,
        klokke: Klokke,
    ): VurdertVilkårsvurderingDto {
        return VurdertVilkårsvurderingDto(
            perioder = slåSammenPerioder(kravgrunnlag, revurdering, foreldelsesteg),
            // Datoen revurdering ble vedtatt er ikke riktig her, men fører til det høyeste rettsgebyret som kan være relevant.
            // Vi gir heller saksbehandler mulighet til å si at beløpet er under/over 4x rettsgebyr til vi klarer å finne datoen vi skal velge rettsgebyr for
            kanUnnlates4xRettsgebyr = KanUnnlates4xRettsgebyr.kanUnnlates(
                fullstendigVedtaksperiode = kravgrunnlag.perioder().map { it.periode() }.overordnet(),
                årForRettsgebyr = null,
                beløp = kravgrunnlag.feilutbetaltBeløpForAllePerioder(),
            ) != KanUnnlates4xRettsgebyr.KanUnnlates.Nei,
            rettsgebyr = Rettsgebyr.rettsgebyr, // Todo burde bruke rettsgebyret som var gjeldene ved utbetalingen. Oppdateres etter avklaring med jurist.
            opprettetTid = klokke.nå(),
        )
    }

    fun tilFrontendDto() = vurderinger.tilFrontendDto()

    private fun slåSammenPerioder(
        kravgrunnlag: KravgrunnlagHendelse,
        revurdering: EksternFagsakRevurdering,
        foreldelsesteg: Foreldelsesteg,
    ): List<VurdertVilkårsvurderingsperiodeDto> {
        return vurderinger
            .groupBy { it.vurdering.underliggendeVurdering() }
            .map { (_, gruppe) ->
                val første = gruppe.minBy { it.periode().fom }
                val siste = gruppe.maxBy { it.periode().tom }
                val totalPeriode = første.periode().fom til siste.periode().tom
                VurdertVilkårsvurderingsperiodeDto(
                    periode = totalPeriode,
                    feilutbetaltBeløp = kravgrunnlag.totaltBeløpFor(totalPeriode, revurdering),
                    hendelsestype = Hendelsestype.ANNET,
                    reduserteBeløper = listOf(),
                    aktiviteter = listOf(),
                    begrunnelse = første.vurdering.begrunnelse,
                    foreldet = foreldelsesteg.erForeldet(totalPeriode),
                    vilkårsvurderingsresultatInfo = første.vurdering.tilFrontendDto(),
                )
            }
    }

    fun splittVilkårsvurdering(vilkårsvurderingId: UUID) {
        vurder(vilkårsvurderingId, ForårsaketAvBruker.IkkeVurdert())
    }

    internal fun hentVilkårsvurderingsperioder(): List<PeriodeInfoDto> {
        return vurderinger.map { it.periodeInfo() }
    }

    fun kopierVurderingerForSammenslåing(sammenslaaingDto: SammenslaaingDto, sporing: Sporing) {
        validerPeriodeneErInntilHverandre(
            sammenslaaingDto.vilkårsvurderingId,
            sammenslaaingDto.slåesSammenMedId,
            sporing,
        )
        val periodeSomSlåesSammen = finnPeriodeMedId(sammenslaaingDto.vilkårsvurderingId)
        val kopierFraVurdering = finnPeriodeMedId(sammenslaaingDto.slåesSammenMedId)
        periodeSomSlåesSammen.kopierVurdering(kopierFraVurdering)
    }

    private fun validerPeriodeneErInntilHverandre(
        førstePeriodeId: UUID,
        andrePeriodeId: UUID,
        sporing: Sporing,
    ) {
        val førstePeriodeIndeks = vurderinger.indexOfFirst { it.id == førstePeriodeId }
        val andrePeriodeIndeks = vurderinger.indexOfFirst { it.id == andrePeriodeId }
        if (abs(førstePeriodeIndeks - andrePeriodeIndeks) != 1) {
            throw ModellFeil.UgyldigOperasjonException(
                melding = "Kun perioder som er inntil hverandre kan slås sammen. Periode med id ${vurderinger[førstePeriodeIndeks].id} og periode med id ${vurderinger[andrePeriodeIndeks].id} er ikke inntil hverandre.",
                sporing = sporing,
            )
        }
    }

    fun vurdertePerioderForBrev(
        meldingerTilSaksbehandler: Set<MeldingTilSaksbehandler>,
        kanUnnlates4xRettsgebyr: KanUnnlates4xRettsgebyr.KanUnnlates = KanUnnlates4xRettsgebyr.KanUnnlates.Usikkert,
    ): List<BegrunnetPeriode> {
        LoggerFactory.getLogger("vilkårsvurdering").info("Tilgjengelige periode id-er {}", vurderinger.map { "${it.id}=${it.periode().fom}-${it.periode().tom}" })
        return vurderinger
            .groupBy { it.vurdering.underliggendeVurdering() }
            .map { (vurdering, perioder) ->
                val sammenslåttPeriode = perioder.map { it.periode() }.overordnet()
                val påkrevdeVurderinger = vurdering.påkrevdeVurderinger()
                BegrunnetPeriode(
                    id = perioder.single { it.vurdering == vurdering }.id,
                    periode = sammenslåttPeriode,
                    påkrevdeVurderinger = if (vurdering is NivåAvForståelse.GodTro && kanUnnlates4xRettsgebyr == KanUnnlates4xRettsgebyr.KanUnnlates.Nei) {
                        påkrevdeVurderinger - VilkårsvurderingBegrunnelse.SKAL_IKKE_UNNLATES_4_RETTSGEBYR
                    } else {
                        påkrevdeVurderinger
                    },
                    meldingerTilSaksbehandler = meldingerTilSaksbehandler,
                )
            }
    }

    class Vilkårsvurderingsperiode(
        val id: UUID,
        private var periode: Datoperiode,
        val begrunnelseForTilbakekreving: String?,
        private var _vurdering: ForårsaketAvBruker,
        private var endringIKravgrunnnlag: KravgrunnlagSammenligning.Forskjell?,
        private var tilbakeført: ÅrsakTilTilbakeføring?,
    ) : VilkårsvurdertPeriodeAdapter, Comparable<Vilkårsvurderingsperiode> {
        val vurdering get() = _vurdering

        fun klon(forrigeVurdering: Vilkårsvurderingsperiode?): Vilkårsvurderingsperiode {
            return Vilkårsvurderingsperiode(
                id = UUID.randomUUID(),
                periode = periode,
                begrunnelseForTilbakekreving = begrunnelseForTilbakekreving,
                _vurdering = when (val vurdering = _vurdering) {
                    is ForårsaketAvBruker.KopiertVurdering -> vurdering.klon(
                        requireNotNull(forrigeVurdering) { "En kopiert vurdering må ha en forrige klonet periode" },
                    )
                    else -> vurdering
                },
                endringIKravgrunnnlag = endringIKravgrunnnlag,
                tilbakeført = null,
            )
        }

        fun vurder(vurdering: ForårsaketAvBruker) {
            tilbakeført = null
            _vurdering = vurdering
        }

        fun kopierVurdering(kopierFra: Vilkårsvurderingsperiode) {
            _vurdering = ForårsaketAvBruker.KopiertVurdering(
                forrigeVurdering = kopierFra,
                forrigePeriodeId = kopierFra.id,
            )
        }

        override fun periode(): Datoperiode = periode

        override fun reduksjon(): Reduksjon = vurdering.reduksjon()

        override fun renter(): Boolean = vurdering.renter()

        override fun vurdering(): Vurdering = vurdering.vurderingstype()

        override fun beløpIbehold(feilutbetaltBeløp: BigDecimal): BigDecimal? {
            return (vurdering.underliggendeVurdering() as? NivåAvForståelse.GodTro)?.beløpIBehold(feilutbetaltBeløp)
        }

        fun tilEntity(vurderingRef: UUID): VilkårsvurderingsperiodeEntity {
            return VilkårsvurderingsperiodeEntity(
                id = id,
                vurderingRef = vurderingRef,
                periode = DatoperiodeEntity(periode.fom, periode.tom),
                begrunnelseForTilbakekreving = begrunnelseForTilbakekreving,
                vurdering = _vurdering.tilEntity(id),
                endringIKravgrunnlag = endringIKravgrunnnlag?.tilEntity(
                    faktavurderingPeriodeRef = null,
                    vilkårsvurderingPeriodeRef = id,
                    foreldelsesvurderingPeriodeRef = null,
                ),
                tilbakeført = tilbakeført,
            )
        }

        fun nyttKravgrunnlagMottatt(sammendrag: OverordnetSammendrag) {
            tilbakeført = ÅrsakTilTilbakeføring.NyttKravgrunnlag
            endringIKravgrunnnlag = null
        }

        fun periodeEndret(endring: KravgrunnlagSammenligning.Forskjell.EndretPeriode) {
            endringIKravgrunnnlag = endring
            if (endring.nyPeriode != null) {
                periode = endring.nyPeriode
            }
        }

        override fun compareTo(other: Vilkårsvurderingsperiode): Int = periode.compareTo(other.periode)

        fun periodeInfo(): PeriodeInfoDto = PeriodeInfoDto(
            periodeId = id,
            periode = PeriodeDto(periode.fom, periode.tom),
        )

        companion object {
            fun opprett(
                periode: Datoperiode,
                forrigePeriode: Vilkårsvurderingsperiode?,
                endringIKravgrunnnlag: KravgrunnlagSammenligning.Forskjell? = null,
                tilbakeført: ÅrsakTilTilbakeføring?,
            ): Vilkårsvurderingsperiode {
                val id = UUID.randomUUID()
                return Vilkårsvurderingsperiode(
                    id = id,
                    periode = periode,
                    _vurdering = when (forrigePeriode) {
                        null -> ForårsaketAvBruker.IkkeVurdert()
                        else -> ForårsaketAvBruker.KopiertVurdering(
                            forrigeVurdering = forrigePeriode,
                            forrigePeriodeId = forrigePeriode.id,
                        )
                    },
                    begrunnelseForTilbakekreving = null,
                    endringIKravgrunnnlag = endringIKravgrunnnlag,
                    tilbakeført = tilbakeført,
                )
            }

            fun Iterable<Vilkårsvurderingsperiode>.tilFrontendDto(): List<VilkaarsvurderingDto> = groupBy { it.vurdering.underliggendeVurdering() }
                .map { (underliggendeVurdering, perioder) ->
                    val endringIKravgrunnnlag = perioder
                        .mapNotNull { it.endringIKravgrunnnlag }
                        .reduceOrNull { acc, forskjell -> acc.slåSammenForVisning(forskjell) }
                    VilkaarsvurderingDto(
                        id = perioder.first().id,
                        fom = perioder.minOf { it.periode.fom },
                        tom = perioder.maxOf { it.periode.tom },
                        delbarePerioder = perioder.map {
                            PeriodeInfoDto(
                                periodeId = it.id,
                                periode = PeriodeDto(it.periode.fom, it.periode.tom),
                            )
                        },
                        valg = underliggendeVurdering.tilNyFrontendDto(),
                        endringIKravgrunnlag = endringIKravgrunnnlag?.tilDto(),
                        tilbakeført = perioder[0].tilbakeført?.frontendDto,
                    )
                }

            fun Iterable<Vilkårsvurderingsperiode>.trengerNyVurdering() = firstNotNullOfOrNull { it.tilbakeført }

            fun Iterable<Vilkårsvurderingsperiode>.nullstillTilbakeført(hørerTil: Vilkårsvurderingsperiode) = this
                .filter { it.vurdering.underliggendeVurdering() == hørerTil.vurdering }
                .forEach { it.tilbakeført = null }
        }
    }

    companion object {
        fun opprett(
            eksternFagsakRevurdering: EksternFagsakRevurdering,
            kravgrunnlagHendelse: KravgrunnlagHendelse,
        ): Vilkårsvurderingsteg {
            return Vilkårsvurderingsteg(
                id = UUID.randomUUID(),
                vurderinger = tomVurdering(eksternFagsakRevurdering, kravgrunnlagHendelse),
                tilbakeført = null,
            )
        }

        private fun tomVurdering(
            eksternFagsakRevurdering: EksternFagsakRevurdering,
            kravgrunnlagHendelse: KravgrunnlagHendelse,
        ): List<Vilkårsvurderingsperiode> {
            val perioder = mutableListOf<Vilkårsvurderingsperiode>()
            kravgrunnlagHendelse.datoperioder(eksternFagsakRevurdering).forEach { periode ->
                val utvidetPeriode = eksternFagsakRevurdering.utvidPeriode(periode)
                val vurderingTilForrigePeriode = perioder.lastOrNull()
                perioder.add(
                    Vilkårsvurderingsperiode.opprett(
                        periode = utvidetPeriode,
                        forrigePeriode = vurderingTilForrigePeriode,
                        tilbakeført = null,
                    ),
                )
            }
            return perioder
        }
    }
}
