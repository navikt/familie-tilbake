package no.nav.tilbakekreving.kontrakter.ytelse

enum class Tema(
    val fagsaksystem: String,
    val behandlingsnummer: String,
    val harTilgangTilKjønn: Boolean,
) {
    BAR("BA", "B284", true),
    ENF("EF", "B288", true),
    KON("KONT", "B278", true),
    AAP("AAP", "B287", false),
    OPP("OPP", "B288", true),
    TSO("TSO", "B289", false),
    IND("TILTAKSPENGER", "B470", false),
    DAG("DAGPENGER", "B286", true),
}
