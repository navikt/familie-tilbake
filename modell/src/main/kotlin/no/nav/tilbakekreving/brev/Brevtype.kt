package no.nav.tilbakekreving.brev

import no.nav.tilbakekreving.kontrakter.brev.DokumentKlasse

enum class Brevtype(val referanseNavn: String, val dokumentklasse: DokumentKlasse) {
    VARSELBREV("varselbrev", DokumentKlasse.B),
    VEDTAKSBREV("vedtaksbrev", DokumentKlasse.VB),
    INFORMASJONSBREV("informasjonsbrev_bruker", DokumentKlasse.IB),
}
