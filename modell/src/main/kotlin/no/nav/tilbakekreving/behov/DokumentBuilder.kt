package no.nav.tilbakekreving.behov

import no.nav.tilbakekreving.breeeev.Brevdata
import no.nav.tilbakekreving.breeeev.InfobrevData
import no.nav.tilbakekreving.breeeev.VarselbrevInfo
import no.nav.tilbakekreving.breeeev.VedtaksbrevInfo
import no.nav.tilbakekreving.feil.Sporing
import java.util.UUID

interface DokumentBuilder<R> {
    fun byggVarselbrev(brev: Brevdata<VarselbrevInfo>, behandlingId: UUID, sporing: Sporing): R

    fun byggVedtaksbrev(brev: Brevdata<VedtaksbrevInfo>, behandlingId: UUID, sporing: Sporing): R

    fun byggInfobrev(brev: Brevdata<InfobrevData>, behandlingId: UUID, sporing: Sporing): R
}
