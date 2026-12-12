package no.nav.tilbakekreving.brev.vedtaksbrev

import no.nav.tilbakekreving.aktør.Brukerinfo
import no.nav.tilbakekreving.behandling.Forhåndsvarselinfo
import no.nav.tilbakekreving.breeeev.BegrunnetPeriode
import no.nav.tilbakekreving.breeeev.Brevdata
import no.nav.tilbakekreving.breeeev.Signatur
import no.nav.tilbakekreving.breeeev.VarselbrevInfo
import no.nav.tilbakekreving.breeeev.VedtaksbrevInfo
import no.nav.tilbakekreving.breeeev.begrunnelse.Forklaringstekster.HOVEDAVSNITT
import no.nav.tilbakekreving.breeeev.begrunnelse.Forklaringstekster.HOVEDAVSNITT_REVURDERING
import no.nav.tilbakekreving.breeeev.begrunnelse.VilkårsvurderingBegrunnelse
import no.nav.tilbakekreving.breeeev.standardtekster.Bunntekst
import no.nav.tilbakekreving.breeeev.standardtekster.HjemmelForTilbakekreving
import no.nav.tilbakekreving.fagsystem.Ytelse
import no.nav.tilbakekreving.kontrakter.bruker.Språkkode
import no.nav.tilbakekreving.kontrakter.frontend.models.BeregningsresultatVurderingDto
import no.nav.tilbakekreving.kontrakter.frontend.models.BeregningsresultatsperiodeDto
import no.nav.tilbakekreving.kontrakter.periode.Datoperiode
import no.nav.tilbakekreving.kontrakter.periode.til
import no.nav.tilbakekreving.test.FellesTestdata.ANSVARLIG_BESLUTTER
import no.nav.tilbakekreving.test.FellesTestdata.ANSVARLIG_SAKSBEHANDLER
import no.nav.tilbakekreving.test.januar
import java.time.LocalDate
import java.util.UUID

private val brevmottaker = Brukerinfo(
    navn = "Toasty Testy",
    ident = "20046912345",
    språkkode = Språkkode.NB,
    dødsdato = null,
)

fun vedtaksbrevInfo(
    periodeId: UUID = UUID.randomUUID(),
    vararg påkrevdeBegrunnelser: VilkårsvurderingBegrunnelse = arrayOf(VilkårsvurderingBegrunnelse.IKKE_REDUSERT_SÆRLIGE_GRUNNER),
) = Brevdata(
    data = VedtaksbrevInfo(
        tittel = "",
        beslutter = ANSVARLIG_BESLUTTER,
        ytelse = Ytelse.Arbeidsavklaringspenger.brevmeta(),
        perioder = listOf(
            BegrunnetPeriode(
                id = periodeId,
                periode = 1.januar(2021) til 31.januar(2021),
                meldingerTilSaksbehandler = emptySet(),
                påkrevdeVurderinger = påkrevdeBegrunnelser.toSet(),
            ),
        ),
        bunntekster = emptySet(),
        tilbakekrevingId = UUID.randomUUID().toString(),
        beregningsresultat = listOf(
            BeregningsresultatsperiodeDto(
                fom = 1.januar(2021),
                tom = 31.januar(2021),
                vurdering = BeregningsresultatVurderingDto.GodTro,
                feilutbetaltBeløp = 4000,
                rentebeløp = 0,
                tilbakekrevingsbeløp = 4000,
                reduksjon = 0,
                beløpIBehold = null,
                skattebeløp = 0,
            ),
        ),
        hjemlerForTilbakekreving = listOf(HjemmelForTilbakekreving.FOLKETRYGDLOVEN_22_15),
        beregnerSkatt = true,
        tittelForHovedavsnitt = "Du må betale tilbake arbeidsavklaringspenger",
        forklaringstekst = HOVEDAVSNITT,
    ),
    fagsakId = "fagsakId",
    tilbakekrevingId = "12345",
    ytelse = Ytelse.Arbeidsavklaringspenger,
    bruker = brevmottaker,
    signatur = Signatur(
        ansvarligSaksbehandlerIdent = "Z999999",
        ansvarligBeslutterIdent = null,
        ansvarligEnhet = "NAV Arbeid og Ytelser",
    ),
)

fun vedtaksbrevInfoForRevurdering() = Brevdata(
    data = VedtaksbrevInfo(
        tittel = "",
        beslutter = ANSVARLIG_BESLUTTER,
        ytelse = Ytelse.Arbeidsavklaringspenger.brevmeta(),
        perioder = null,
        bunntekster = Bunntekst.REVURDERING_STANDARD_BUNNTEKSTER,
        tilbakekrevingId = UUID.randomUUID().toString(),
        beregningsresultat = null,
        hjemlerForTilbakekreving = null,
        beregnerSkatt = false,
        tittelForHovedavsnitt = "Vedtak om revurdering av tilbakekreving arbeidsavklaringspenger",
        forklaringstekst = HOVEDAVSNITT_REVURDERING,
    ),
    fagsakId = "fagsakId",
    tilbakekrevingId = "12345",
    ytelse = Ytelse.Arbeidsavklaringspenger,
    bruker = brevmottaker,
    signatur = Signatur(
        ansvarligSaksbehandlerIdent = "Z999999",
        ansvarligBeslutterIdent = null,
        ansvarligEnhet = "NAV Arbeid og Ytelser",
    ),
)

fun varselbrevInfo() = Brevdata(
    data = VarselbrevInfo(
        id = UUID.randomUUID(),
        tittel = "Varsel om tilbakebetaling av feilutbetalt ${Ytelse.Arbeidsavklaringspenger.hentYtelsesnavn(Språkkode.NB)}",
        forhåndsvarselinfo = Forhåndsvarselinfo(
            ansvarligSaksbehandler = ANSVARLIG_SAKSBEHANDLER,
            beløp = 5000,
            feilutbetaltePerioder = listOf(
                Datoperiode(
                    fom = 1.januar(2021),
                    tom = 31.januar(2021),
                ),
            ),
            revurderingsvedtaksdato = 1.januar(2022),
        ),
        tittelForHovedavsnitt = "Nav vurderer om du må betale tilbake ${Ytelse.Arbeidsavklaringspenger.brevmeta().ubestemtEntall}",
        tittelAndreAvsnitt = "Dette er opplysningene som har betydning for vurderingen",
        ytelse = Ytelse.Arbeidsavklaringspenger,
        hjemlerForTilbakekreving = HjemmelForTilbakekreving.standardForhåndsvarselHjemler(beregnerRenter = true),
        varsletDato = LocalDate.now(),
        opprinneligUttalelsesfrist = 20.januar(2022),
        tekstFraSaksbehandler = "tekst fra saksbehandler",
        tilbakekrevingId = "12345",
    ),
    fagsakId = "fagsakId",
    tilbakekrevingId = "12345",
    ytelse = Ytelse.Arbeidsavklaringspenger,
    bruker = brevmottaker,
    signatur = Signatur(
        ansvarligSaksbehandlerIdent = "Z999999",
        ansvarligBeslutterIdent = null,
        ansvarligEnhet = "NAV Arbeid og Ytelser",
    ),
)
