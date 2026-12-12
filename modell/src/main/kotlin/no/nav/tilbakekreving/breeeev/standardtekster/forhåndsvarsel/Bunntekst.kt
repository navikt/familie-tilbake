package no.nav.tilbakekreving.breeeev.standardtekster.forhåndsvarsel

import no.nav.tilbakekreving.fagsystem.Ytelse

enum class Bunntekst(
    val tittel: String,
    val avsnitt: (Ytelse, String) -> Array<String>,
    private val gjelderYtelser: Array<Ytelse> = emptyArray(),
) {
    VARSEL_OM_TILBAKEKREVING(
        tittel = "Varsel om tilbakekreving",
        avsnitt = { ytelse, dato ->
            arrayOf(
                "Dette er et varsel om at vi vurderer om du må betale tilbake beløpet. Før vi avgjør dette, kan du uttale deg i saken. Hvis du ønsker å uttale deg, må du gjøre det innen utløpet av $dato.",
                "Vi understreker at dette brevet ikke et et vedtak om tilbakebetaling.",
            )
        },
    ),
    DETTE_LEGGES_VEKT_PÅ(
        tittel = "Dette legger vi vekt på i vurderingen vår",
        avsnitt = { ytelse, dato ->
            arrayOf(
                "For å avgjøre om vi kan kreve tilbake beløpet, må vi vurdere\n" +
                    "   •  om du forstod eller burde ha forstått at beløpet du fikk utbetalt, var feil\n" +
                    "   •  om du forsettlig (med vilje) eller uaktsomt (uforsvarlig) har forårsaket utbetalingen ved å gi feil eller mangelfull informasjon\n",
                "Hvis resultatet blir at vi kan kreve tilbake beløpet, må vi vurdere om du skal betale tilbake hele eller deler av beløpet. Da legger vi blant annet vekt på\n" +
                    "   •  om det er du eller Nav som har skyld i feilutbetalingen\n" +
                    "   •  hvor lang tid det har gått siden ${ytelse.brevmeta().ubestemtEntall} ble feilutbetalt\n" +
                    "   •  hvor stort det feilutbetalte beløpet er\n",
            )
        },
    ),
    RENTE(
        tittel = "Rente",
        avsnitt = { ytelse, dato ->
            arrayOf(
                "Om du har handlet forsettlig eller grovt uaktsomt, kan vi kreve at du betaler et rentetillegg på ti prosent av beløpet som kreves tilbake.",
            )
        },
        gjelderYtelser = arrayOf(),
    ),
    HVORDAN_UTTALE_SEG(
        tittel = "Slik uttaler du deg",
        avsnitt = { ytelse, dato ->
            arrayOf(
                "Du kan sende uttalelsen din ved å logge deg inn på nav.no/skriv-til-oss og velge «Send beskjed til Nav». Du kan også sende uttalelsen din til oss i posten. Adressen finner du på nav.no/ettersendelser.",
            )
        },
    ),
    RETT_TIL_INNSYN(
        tittel = "Du har rett til innsyn",
        avsnitt = { ytelse, dato ->
            arrayOf("Du har rett til å se dokumentene i saken din. Dette følger av forvaltningsloven § 18. Kontakt oss om du vil se dokumentene i saken din. Ta kontakt på nav.no/kontakt eller på telefon 55 55 33 33. Du kan lese mer om innsynsretten på nav.no/personvernerklaering.")
        },
    ),
    PERSONVÆRN_ERKLÆRING(
        tittel = "Du har rettigheter knyttet til personopplysningene dine",
        avsnitt = { ytelse, dato ->
            arrayOf("Du finner informasjon om hvordan Nav behandler personopplysningene dine, og hvilke rettigheter du har, på nav.no/personvernerklaering. ")
        },
    ),
    SPØRSMÅL(
        tittel = "Har du spørsmål?",
        avsnitt = { ytelse, dato ->
            arrayOf(
                "Du finner mer informasjon på ${ytelse.brevmeta().url}. På nav.no/kontakt kan du chatte eller skrive til oss. Hvis du ikke finner svar på nav.no, kan du ringe oss på telefon 55 55 33 33 hverdager kl. 09:00—15:00.",
            )
        },
    ),
    ;

    fun gjelder(ytelse: Ytelse): Boolean {
        return ytelse in gjelderYtelser
    }

    companion object {
        fun hentRenteTekst(ytelse: Ytelse): String? =
            if (RENTE.gjelder(ytelse)) RENTE.avsnitt(ytelse, "").single() else null

        val STANDARD_BUNNTEKSTER =
            listOf(
                HVORDAN_UTTALE_SEG,
                RETT_TIL_INNSYN,
                PERSONVÆRN_ERKLÆRING,
                SPØRSMÅL,
            )
    }
}
