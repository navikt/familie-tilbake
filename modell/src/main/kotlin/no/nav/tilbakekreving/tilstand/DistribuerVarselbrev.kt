package no.nav.tilbakekreving.tilstand

import no.nav.tilbakekreving.Klokke
import no.nav.tilbakekreving.SideeffektContext
import no.nav.tilbakekreving.Tilbakekreving
import no.nav.tilbakekreving.behandling.Behandling
import no.nav.tilbakekreving.behandling.saksbehandling.BehandlingsstatusModell
import no.nav.tilbakekreving.behandlingslogg.Behandlingsloggstype
import no.nav.tilbakekreving.brev.Brevtype
import no.nav.tilbakekreving.brev.Varselbrev
import no.nav.tilbakekreving.feil.ModellFeil
import no.nav.tilbakekreving.hendelse.DistribuerJournalpostHendelse
import no.nav.tilbakekreving.hendelse.EndretStatusmeldingHendelse
import no.nav.tilbakekreving.hendelse.Påminnelse
import no.nav.tilbakekreving.kontrakter.tilstand.TilbakekrevingTilstand
import java.time.Duration

object DistribuerVarselbrev : Tilstand {
    override val tidTilPåminnelse: Duration? = Duration.ofHours(1)
    override val tilbakekrevingTilstand: TilbakekrevingTilstand = TilbakekrevingTilstand.DISTRIUBER_VARSELBREV

    override fun behandlingsstatus(behandling: Behandling, klokke: Klokke): BehandlingsstatusModell = BehandlingsstatusModell.TIL_BEHANDLING

    override fun entering(tilbakekreving: Tilbakekreving, sideeffektContext: SideeffektContext) {
        tilbakekreving.trengerDistribusjon<Varselbrev>(sideeffektContext)
    }

    override fun håndter(tilbakekreving: Tilbakekreving, påminnelse: Påminnelse, sideeffektContext: SideeffektContext) {
        tilbakekreving.trengerDistribusjon<Varselbrev>(sideeffektContext)
    }

    override fun håndter(
        tilbakekreving: Tilbakekreving,
        distribuerJournalpostHendelse: DistribuerJournalpostHendelse,
        sideeffektContext: SideeffektContext,
    ) {
        if (distribuerJournalpostHendelse.brevtype != Brevtype.VARSELBREV) {
            throw ModellFeil.UgyldigOperasjonException(
                "Forventet ikke distribusjon av ${distribuerJournalpostHendelse.brevtype} i $tilbakekrevingTilstand",
                tilbakekreving.sporingsinformasjon(),
            )
        }
        val alleDistribuert = tilbakekreving.brevHistorikk.entry(distribuerJournalpostHendelse.brevId).distribuert(distribuerJournalpostHendelse, tilbakekreving.sporingsinformasjon())
        if (alleDistribuert) {
            tilbakekreving.byttTilstand(TilBehandling, sideeffektContext)
        }
        distribuerJournalpostHendelse.logg(tilbakekreving, Behandlingsloggstype.FORHÅNDSVARSEL_SENDT, sideeffektContext)
    }

    override fun håndter(tilbakekreving: Tilbakekreving, statusmeldingHendelse: EndretStatusmeldingHendelse, sideeffektContext: SideeffektContext) {
    }
}
