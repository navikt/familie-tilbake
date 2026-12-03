package no.nav.tilbakekreving

import no.nav.tilbakekreving.aktør.Aktør
import no.nav.tilbakekreving.api.v2.BrukerDto
import no.nav.tilbakekreving.api.v2.Opprettelsesvalg
import no.nav.tilbakekreving.behandling.Behandling
import no.nav.tilbakekreving.behandling.Enhet
import no.nav.tilbakekreving.behandling.saksbehandling.Faktasteg
import no.nav.tilbakekreving.behandling.saksbehandling.FatteVedtakSteg
import no.nav.tilbakekreving.behandling.saksbehandling.Foreldelsesteg
import no.nav.tilbakekreving.behandling.saksbehandling.vilkårsvurdering.Vilkårsvurderingsteg
import no.nav.tilbakekreving.beregning.BeregningTest.TestKravgrunnlagPeriode.Companion.kroner
import no.nav.tilbakekreving.breeeev.mottaker.BrevmottakereForDistribusjon
import no.nav.tilbakekreving.brev.BrevHistorikk
import no.nav.tilbakekreving.brev.Brevtype
import no.nav.tilbakekreving.eksternfagsak.EksternFagsakRevurdering
import no.nav.tilbakekreving.fagsystem.Ytelse
import no.nav.tilbakekreving.feil.Sporing
import no.nav.tilbakekreving.hendelse.AvsluttetStatusmeldingHendelse
import no.nav.tilbakekreving.hendelse.BrukerinfoHendelse
import no.nav.tilbakekreving.hendelse.DistribuerJournalpostHendelse
import no.nav.tilbakekreving.hendelse.EndretStatusmeldingHendelse
import no.nav.tilbakekreving.hendelse.FagsysteminfoHendelse
import no.nav.tilbakekreving.hendelse.Henteårsak
import no.nav.tilbakekreving.hendelse.IverksettelseHendelse
import no.nav.tilbakekreving.hendelse.JournalføringHendelse
import no.nav.tilbakekreving.hendelse.KravgrunnlagHendelse
import no.nav.tilbakekreving.hendelse.Kravstatuskode
import no.nav.tilbakekreving.hendelse.OpprettTilbakekrevingHendelse
import no.nav.tilbakekreving.hendelse.SperretStatusmeldingHendelse
import no.nav.tilbakekreving.kontrakter.behandling.Behandlingstype
import no.nav.tilbakekreving.kontrakter.behandlingskontroll.Behandlingssteg
import no.nav.tilbakekreving.kontrakter.bruker.Kjønn
import no.nav.tilbakekreving.kontrakter.bruker.Språkkode
import no.nav.tilbakekreving.kontrakter.faktaomfeilutbetaling.Hendelsestype
import no.nav.tilbakekreving.kontrakter.faktaomfeilutbetaling.Hendelsesundertype
import no.nav.tilbakekreving.kontrakter.frontend.models.PeriodeDto
import no.nav.tilbakekreving.kontrakter.periode.Datoperiode
import no.nav.tilbakekreving.kontrakter.periode.til
import no.nav.tilbakekreving.test.FellesTestdata
import no.nav.tilbakekreving.test.januar
import java.math.BigDecimal
import java.math.BigInteger
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Random
import java.util.UUID

fun eksternFagsak(
    eksternId: String = "101010",
    ytelse: Ytelse = Ytelse.Barnetrygd,
) = OpprettTilbakekrevingHendelse.EksternFagsak(
    eksternId = eksternId,
    ytelse = ytelse,
)

fun bruker() = BrukerDto(
    ident = "31126900011",
    språkkode = Språkkode.NB,
)

fun opprettTilbakekrevingHendelse(
    eksternFagsak: OpprettTilbakekrevingHendelse.EksternFagsak = eksternFagsak(),
    opprettelsesvalg: Opprettelsesvalg = Opprettelsesvalg.OPPRETT_TILBAKEKREVING_UTEN_VARSEL,
) = OpprettTilbakekrevingHendelse(
    eksternFagsak = eksternFagsak,
    opprettelsesvalg = opprettelsesvalg,
)

fun kravgrunnlag(
    vedtakGjelder: Aktør = Aktør.Person(bruker().ident),
    utbetalesTil: Aktør = Aktør.Person(bruker().ident),
    perioder: List<KravgrunnlagHendelse.Periode> = listOf(kravgrunnlagPeriode()),
    vedtakId: BigInteger = BigInteger(128, Random()),
    kravstatuskode: Kravstatuskode = Kravstatuskode.NY,
    kontrollfelt: String = UUID.randomUUID().toString(),
    referanse: String = UUID.randomUUID().toString(),
    kravgrunnlagId: String = UUID.randomUUID().toString(),
    opprettet: LocalDateTime = LocalDateTime.now(),
    henteårsak: Henteårsak? = null,
): KravgrunnlagHendelse {
    val kravgrunnlagHendelse = KravgrunnlagHendelse(
        id = UUID.randomUUID(),
        vedtakId = vedtakId,
        kravstatuskode = kravstatuskode,
        fagsystemVedtaksdato = LocalDate.now(),
        vedtakGjelder = vedtakGjelder,
        utbetalesTil = utbetalesTil,
        skalBeregneRenter = false,
        ansvarligEnhet = "0425",
        kontrollfelt = kontrollfelt,
        referanse = referanse,
        kravgrunnlagId = kravgrunnlagId,
        perioder = perioder,
        henteårsak = henteårsak,
        opprettet = opprettet,
    )
    kravgrunnlagHendelse.valider(Sporing(UUID.randomUUID().toString(), UUID.randomUUID().toString()))
    return kravgrunnlagHendelse
}

fun kravgrunnlagPeriode(
    periode: Datoperiode = 1.januar(2021) til 31.januar(2021),
    ytelsesbeløp: List<KravgrunnlagHendelse.Periode.Beløp> = ytelsesbeløp(),
) =
    KravgrunnlagHendelse.Periode(
        id = UUID.randomUUID(),
        periode = periode,
        månedligSkattebeløp = BigDecimal("0.0"),
        beløp = ytelsesbeløp + feilutbetalteBeløp(ytelsesbeløp),
    )

fun ytelsesbeløp(
    tilbakekrevesBeløp: BigDecimal = 2000.kroner,
    opprinneligBeløp: BigDecimal = 12000.kroner,
) =
    listOf(
        KravgrunnlagHendelse.Periode.Beløp(
            id = UUID.randomUUID(),
            klassekode = "",
            klassetype = "YTEL",
            opprinneligUtbetalingsbeløp = opprinneligBeløp,
            nyttBeløp = opprinneligBeløp - tilbakekrevesBeløp,
            tilbakekrevesBeløp = tilbakekrevesBeløp,
            skatteprosent = BigDecimal("0.0"),
        ),
    )

fun feilutbetalteBeløp(ytelsesbeløp: List<KravgrunnlagHendelse.Periode.Beløp>) = ytelsesbeløp.map {
    KravgrunnlagHendelse.Periode.Beløp(
        id = UUID.randomUUID(),
        klassekode = "",
        klassetype = "FEIL",
        opprinneligUtbetalingsbeløp = 0.kroner,
        nyttBeløp = it.tilbakekrevesBeløp,
        tilbakekrevesBeløp = 0.0.kroner,
        skatteprosent = BigDecimal("0.0"),
    )
}

fun fagsysteminfoHendelse(
    utvidPerioder: List<FagsysteminfoHendelse.UtvidetPeriode>? = null,
    behandlendeEnhet: String? = "0425",
    url: String? = "http://localhost:8080",
    overstyrtEksternFagsakId: String? = null,
    behandlingId: String = UUID.randomUUID().toString(),
    årsak: EksternFagsakRevurdering.Revurderingsårsak = EksternFagsakRevurdering.Revurderingsårsak.NYE_OPPLYSNINGER,
    årsakTilFeilutbetaling: String = "",
    vedtaksdato: LocalDate = LocalDate.now(),
    brukerInformertOmFeilutbetaling: Boolean? = null,
) = FagsysteminfoHendelse(
    aktør = Aktør.Person(bruker().ident),
    revurdering = FagsysteminfoHendelse.Revurdering(
        behandlingId = behandlingId,
        årsak = årsak,
        årsakTilFeilutbetaling = årsakTilFeilutbetaling,
        vedtaksdato = vedtaksdato,
        url = url,
        brukerInformertOmFeilutbetaling = brukerInformertOmFeilutbetaling,
    ),
    utvidPerioder = utvidPerioder,
    behandlendeEnhet = behandlendeEnhet,
    overstyrtEksternFagsakId = overstyrtEksternFagsakId,
)

fun brukerinfoHendelse() = BrukerinfoHendelse(
    ident = bruker().ident,
    navn = "test bruker",
    fødselsdato = LocalDate.now(),
    kjønn = Kjønn.MANN,
    dødsdato = null,
    språkkode = bruker().språkkode,
)

fun eksternFagsakBehandling(
    utvidPerioder: List<EksternFagsakRevurdering.UtvidetPeriode> = emptyList(),
    vedtaksdato: LocalDate = LocalDate.now(),
    opprettet: LocalDateTime = LocalDateTime.now(),
): EksternFagsakRevurdering {
    return EksternFagsakRevurdering.Revurdering(
        id = UUID.randomUUID(),
        eksternId = UUID.randomUUID().toString(),
        årsakTilFeilutbetaling = "",
        revurderingsårsak = EksternFagsakRevurdering.Revurderingsårsak.NYE_OPPLYSNINGER,
        vedtaksdato = vedtaksdato,
        utvidedePerioder = utvidPerioder,
        url = "http://localhost:8080",
        brukerInformertOmFeilutbetaling = null,
        opprettet = opprettet,
    )
}

fun behandling(
    kravgrunnlag: KravgrunnlagHendelse = kravgrunnlag(),
    eksternFagsakBehandling: EksternFagsakRevurdering = eksternFagsakBehandling(),
    klokke: Klokke = SystemKlokke,
): Behandling {
    val kravgrunnlagReferanse = HistorikkStub.fakeReferanse(kravgrunnlag)
    val eksternFagsakBehandlingReferanse = HistorikkStub.fakeReferanse(eksternFagsakBehandling)
    return Behandling.nyBehandling(
        id = UUID.randomUUID(),
        type = Behandlingstype.TILBAKEKREVING,
        enhet = Enhet("", ""),
        ansvarligSaksbehandler = FellesTestdata.ANSVARLIG_SAKSBEHANDLER,
        eksternFagsakRevurdering = eksternFagsakBehandlingReferanse,
        kravgrunnlag = kravgrunnlagReferanse,
        brevHistorikk = BrevHistorikk(mutableListOf()),
        klokke = klokke,
    )
}

fun faktastegVurdering(
    perioder: List<Datoperiode> = listOf(1.januar(2021) til 31.januar(2021)),
    årsak: String = "Årsak",
    uttalelse: Faktasteg.Uttalelse = Faktasteg.Uttalelse.Nei,
): Faktasteg.Vurdering {
    return Faktasteg.Vurdering(
        perioder = perioder.map { periode ->
            Faktasteg.FaktaPeriode(
                id = UUID.randomUUID(),
                periode = periode,
                rettsligGrunnlag = Hendelsestype.ANNET,
                rettsligGrunnlagUnderkategori = Hendelsesundertype.ANNET_FRITEKST,
                endringIKravgrunnlag = null,
            )
        },
        årsakTilFeilutbetaling = årsak,
        uttalelse = uttalelse,
        oppdaget = Faktasteg.Vurdering.Oppdaget.Vurdering(
            dato = LocalDate.now(),
            beskrivelse = "Hva som helst",
            av = Faktasteg.Vurdering.Oppdaget.Av.Nav,
            id = UUID.randomUUID(),
        ),
    )
}

fun foreldelseVurdering() = Foreldelsesteg.Vurdering.IkkeForeldet("")

fun standardBrevmottakere() = BrevmottakereForDistribusjon(
    sendesTilMottaker = true,
    sendesTilTilleggsmottaker = false,
)

fun godkjenning() = listOf(
    Behandlingssteg.FAKTA to FatteVedtakSteg.Vurdering.Godkjent,
    Behandlingssteg.FORHÅNDSVARSEL to FatteVedtakSteg.Vurdering.Godkjent,
    Behandlingssteg.FORELDELSE to FatteVedtakSteg.Vurdering.Godkjent,
    Behandlingssteg.VILKÅRSVURDERING to FatteVedtakSteg.Vurdering.Godkjent,
    Behandlingssteg.FORESLÅ_VEDTAK to FatteVedtakSteg.Vurdering.Godkjent,
)

fun fatteVedtakVurdering(
    vararg overrides: Pair<Behandlingssteg, FatteVedtakSteg.Vurdering>,
): List<Pair<Behandlingssteg, FatteVedtakSteg.Vurdering>> {
    val steg = mutableMapOf<Behandlingssteg, FatteVedtakSteg.Vurdering>(
        Behandlingssteg.FAKTA to FatteVedtakSteg.Vurdering.Godkjent,
        Behandlingssteg.FORHÅNDSVARSEL to FatteVedtakSteg.Vurdering.Godkjent,
        Behandlingssteg.FORELDELSE to FatteVedtakSteg.Vurdering.Godkjent,
        Behandlingssteg.VILKÅRSVURDERING to FatteVedtakSteg.Vurdering.Godkjent,
        Behandlingssteg.FORESLÅ_VEDTAK to FatteVedtakSteg.Vurdering.Godkjent,
    )
    steg.putAll(overrides)
    return steg.toList()
}

fun iverksettelse(): IverksettelseHendelse {
    return IverksettelseHendelse(
        iverksattVedtakId = UUID.randomUUID(),
        vedtakId = BigInteger.ZERO,
        behandlingId = UUID.randomUUID(),
    )
}

fun journalføring(brevId: UUID, fagsakId: String): JournalføringHendelse =
    JournalføringHendelse(
        brevId = brevId,
        journalpostId = "123",
        dokumentInfoId = "321",
        behandlingId = UUID.randomUUID(),
        fagsakId = fagsakId,
    )

fun distribusjon(brevId: UUID, brevtype: Brevtype = Brevtype.VEDTAKSBREV): DistribuerJournalpostHendelse = DistribuerJournalpostHendelse(
    brevId = brevId,
    journalpostId = "123",
    dokumentInfoId = "321",
    brevtype = brevtype,
)

fun sperrStatusmelding(): SperretStatusmeldingHendelse =
    SperretStatusmeldingHendelse(
        id = UUID.randomUUID(),
        opprettet = LocalDateTime.now(),
        vedtakId = 1234.toBigInteger(),
        kravstatuskode = Kravstatuskode.SPERRET,
        vedtakGjelder = Aktør.Person("12345678901"),
        referanse = "0",
        kodeFagomraade = "BA",
        fagsystemId = "123",
    )

fun bortfaltStatusmelding(): AvsluttetStatusmeldingHendelse =
    AvsluttetStatusmeldingHendelse(
        id = UUID.randomUUID(),
        opprettet = LocalDateTime.now(),
        vedtakId = 1234.toBigInteger(),
        kravstatuskode = Kravstatuskode.AVSLUTTET,
        vedtakGjelder = Aktør.Person("12345678901"),
        referanse = "0",
        kodeFagomraade = "BA",
        fagsystemId = "123",
    )

fun endretStatusmelding(): EndretStatusmeldingHendelse =
    EndretStatusmeldingHendelse(
        id = UUID.randomUUID(),
        opprettet = LocalDateTime.now(),
        vedtakId = 1234.toBigInteger(),
        kravstatuskode = Kravstatuskode.ENDRET,
        vedtakGjelder = Aktør.Person("12345678901"),
        referanse = "0",
        kodeFagomraade = "BA",
        fagsystemId = "123",
    )

fun Tilbakekreving.nåværendeBehandlingId() = hentBehandlingsinformasjon().behandlingId

fun Tilbakekreving.nåværendeBehandling() = hentBehandling(nåværendeBehandlingId())

fun Vilkårsvurderingsteg.vilkårsvurderingsperiodeId(periode: Datoperiode): UUID =
    hentVilkårsvurderingsperioder()
        .single { it.periode == PeriodeDto(periode.fom, periode.tom) }
        .periodeId

fun Tilbakekreving.vilkårsvurderingsperiodeId(periode: Datoperiode): UUID =
    nåværendeBehandling()
        .vilkårsvurderingDto(lesContext(klokke = SystemKlokke))
        .vilkårsperioder
        .flatMap { it.vilkårsvurdering.delbarePerioder }
        .single { (it.periode.fom til it.periode.tom) == periode }
        .periodeId
