package no.nav.tilbakekreving.kontrakter.brev

enum class DokumentKlasse(
    private val beskrivelse: String,
) {
    B("Brev"),
    VB("Vedtaksbrev"),
    IB("Infobrev"),
    KA("Klage eller anke"),
}
