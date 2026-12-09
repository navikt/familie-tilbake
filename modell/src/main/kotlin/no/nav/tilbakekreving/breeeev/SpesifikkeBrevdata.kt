package no.nav.tilbakekreving.behov

import no.nav.tilbakekreving.breeeev.Brevdata
import no.nav.tilbakekreving.feil.Sporing
import java.util.UUID

interface SpesifikkeBrevdata<T : SpesifikkeBrevdata<T>> {
    fun <R> byggDokument(brev: Brevdata<T>, behandlingId: UUID, builder: DokumentBuilder<R>, sporing: Sporing): R
}
