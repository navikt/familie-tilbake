package no.nav.tilbakekreving.breeeev

import no.nav.tilbakekreving.aktør.Brukerinfo
import no.nav.tilbakekreving.fagsystem.Ytelse

class Brevdata<T>(
    val fagsakId: String,
    val tilbakekrevingId: String,
    val ytelse: Ytelse,
    val bruker: Brukerinfo,
    val data: T,
    val signatur: Signatur,
)
