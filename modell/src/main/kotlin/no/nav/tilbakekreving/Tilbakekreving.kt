package no.nav.tilbakekreving

import io.ktor.http.URLBuilder
import io.ktor.http.appendPathSegments
import io.ktor.http.path
import no.nav.tilbakekreving.aktør.Aktør
import no.nav.tilbakekreving.aktør.Bruker
import no.nav.tilbakekreving.aktør.Bruker.Companion.tilNullableFrontendDto
import no.nav.tilbakekreving.api.v1.dto.BehandlerRolle
import no.nav.tilbakekreving.api.v1.dto.FagsakDto
import no.nav.tilbakekreving.api.v1.dto.FaktaFeilutbetalingDto
import no.nav.tilbakekreving.api.v2.Opprettelsesvalg
import no.nav.tilbakekreving.behandling.Behandling
import no.nav.tilbakekreving.behandling.BehandlingHistorikk
import no.nav.tilbakekreving.behandling.BehandlingObservatør
import no.nav.tilbakekreving.behandling.Behandlingsinformasjon
import no.nav.tilbakekreving.behandling.Enhet
import no.nav.tilbakekreving.behandling.TilbakekrevingRevurderingsårsak
import no.nav.tilbakekreving.behandling.VedtakOmgjortAv
import no.nav.tilbakekreving.behandling.saksbehandling.BehandlingsstatusModell
import no.nav.tilbakekreving.behandling.saksbehandling.Venter
import no.nav.tilbakekreving.behandlingslogg.Behandlingsloggstype
import no.nav.tilbakekreving.behandlingslogg.EkstraInfo
import no.nav.tilbakekreving.behandlingslogg.LoggInnslag
import no.nav.tilbakekreving.behov.KorrigertKravgrunnlagBehov
import no.nav.tilbakekreving.behov.KravgrunnlagForRevurderingBehov
import no.nav.tilbakekreving.breeeev.VedtaksbrevInfo
import no.nav.tilbakekreving.breeeev.mottaker.Brevmottakere
import no.nav.tilbakekreving.brev.BrevHistorikk
import no.nav.tilbakekreving.brev.Informasjonsbrev
import no.nav.tilbakekreving.brev.Informasjonsbrevtype
import no.nav.tilbakekreving.brev.VarselbrevInfo
import no.nav.tilbakekreving.eksternfagsak.EksternFagsak
import no.nav.tilbakekreving.eksternfagsak.EksternFagsakBehandlingHistorikk
import no.nav.tilbakekreving.eksternfagsak.EksternFagsakRevurdering
import no.nav.tilbakekreving.endring.EndringObservatør
import no.nav.tilbakekreving.entities.TilbakekrevingEntity
import no.nav.tilbakekreving.feil.ModellFeil
import no.nav.tilbakekreving.feil.Sporing
import no.nav.tilbakekreving.hendelse.AvsluttetStatusmeldingHendelse
import no.nav.tilbakekreving.hendelse.BrukerinfoHendelse
import no.nav.tilbakekreving.hendelse.DistribusjonHendelse
import no.nav.tilbakekreving.hendelse.EndretStatusmeldingHendelse
import no.nav.tilbakekreving.hendelse.FagsysteminfoHendelse
import no.nav.tilbakekreving.hendelse.Henteårsak
import no.nav.tilbakekreving.hendelse.InfobrevDistribusjonHendelse
import no.nav.tilbakekreving.hendelse.InfobrevJournalføringHendelse
import no.nav.tilbakekreving.hendelse.IverksettelseHendelse
import no.nav.tilbakekreving.hendelse.JournalføringHendelse
import no.nav.tilbakekreving.hendelse.KravgrunnlagHendelse
import no.nav.tilbakekreving.hendelse.OpprettTilbakekrevingHendelse
import no.nav.tilbakekreving.hendelse.Påminnelse
import no.nav.tilbakekreving.hendelse.SperretStatusmeldingHendelse
import no.nav.tilbakekreving.hendelse.VarselbrevDistribueringHendelse
import no.nav.tilbakekreving.hendelse.VarselbrevJournalføringHendelse
import no.nav.tilbakekreving.historikk.HistorikkReferanse
import no.nav.tilbakekreving.kontrakter.behandling.Behandlingstype
import no.nav.tilbakekreving.kontrakter.behandling.Behandlingsårsakstype
import no.nav.tilbakekreving.kontrakter.beregning.Vedtaksresultat
import no.nav.tilbakekreving.kontrakter.bruker.Språkkode
import no.nav.tilbakekreving.kontrakter.frontend.models.DokumentInfoDto
import no.nav.tilbakekreving.kontrakter.frontend.models.DokumentTypeDto
import no.nav.tilbakekreving.kontrakter.frontend.models.FaktaOmFeilutbetalingDto
import no.nav.tilbakekreving.kontrakter.frontend.models.ForhaandsvarselResponseDto
import no.nav.tilbakekreving.kontrakter.periode.Datoperiode
import no.nav.tilbakekreving.kontrakter.tilstand.TilbakekrevingTilstand
import no.nav.tilbakekreving.kravgrunnlag.KravgrunnlagHistorikk
import no.nav.tilbakekreving.saksbehandler.Behandler
import no.nav.tilbakekreving.tilstand.Avsluttet
import no.nav.tilbakekreving.tilstand.AvsluttetUtenVedtak
import no.nav.tilbakekreving.tilstand.AvventerBrukerinfo
import no.nav.tilbakekreving.tilstand.JournalførInfobrevForBortfaltKrav
import no.nav.tilbakekreving.tilstand.KravgrunnlagBortfalt
import no.nav.tilbakekreving.tilstand.SendVarselbrev
import no.nav.tilbakekreving.tilstand.Start
import no.nav.tilbakekreving.tilstand.TilBehandling
import no.nav.tilbakekreving.tilstand.Tilstand
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID

class Tilbakekreving internal constructor(
    val id: String,
    val eksternFagsak: EksternFagsak,
    private val behandlingHistorikk: BehandlingHistorikk,
    val kravgrunnlagHistorikk: KravgrunnlagHistorikk,
    val brevHistorikk: BrevHistorikk,
    val opprettet: LocalDateTime,
    private var nestePåminnelse: LocalDateTime?,
    val opprettelsesvalg: Opprettelsesvalg,
    var bruker: Bruker? = null,
    val brevmottakere: Brevmottakere,
    internal var tilstand: Tilstand,
) : BehandlingObservatør {
    internal fun byttTilstand(nyTilstand: Tilstand, sideeffektContext: SideeffektContext) {
        tilstand = nyTilstand
        oppdaterPåminnelsestidspunkt(sideeffektContext.klokke)
        tilstand.entering(this, sideeffektContext)
    }

    fun oppdaterPåminnelsestidspunkt(klokke: Klokke) {
        nestePåminnelse = tilstand.tidTilPåminnelse?.let(klokke.nå()::plus)
    }

    fun håndter(opprettTilbakekrevingEvent: OpprettTilbakekrevingHendelse, sideeffektContext: SideeffektContext) {
        tilstand.håndter(this, opprettTilbakekrevingEvent, sideeffektContext)
        sideeffektContext.logg(
            behandlingsloggstype = Behandlingsloggstype.TILBAKEKREVING_OPPRETTET,
            behandlingId = null,
        )
    }

    fun håndter(kravgrunnlag: KravgrunnlagHendelse, sideeffektContext: SideeffektContext) {
        if (kravgrunnlagHistorikk.lagreHvisEldreEnnNåværendeHendelse(kravgrunnlag)) {
            return
        }
        tilstand.håndter(this, kravgrunnlag, sideeffektContext)
        val behandlingsloggType = when (tilstand.tilbakekrevingTilstand) {
            TilbakekrevingTilstand.AVVENTER_FAGSYSTEMINFO -> Behandlingsloggstype.KRAVGRUNNLAG_MOTTATT
            else -> Behandlingsloggstype.NYTT_KRAVGRUNNLAG_MOTTATT
        }
        sideeffektContext.logg(
            behandlingsloggstype = behandlingsloggType,
            behandlingId = null,
        )
    }

    fun håndter(kravgrunnlag: KravgrunnlagHendelse, revurderingsårsak: TilbakekrevingRevurderingsårsak, sideeffektContext: SideeffektContext) {
        tilstand.håndter(this, kravgrunnlag, revurderingsårsak, sideeffektContext)
        sideeffektContext.logg(
            behandlingsloggstype = Behandlingsloggstype.KRAVGRUNNLAG_MOTTATT,
            behandlingId = null,
        )
    }

    fun håndter(fagsysteminfo: FagsysteminfoHendelse, sideeffektContext: SideeffektContext) {
        tilstand.håndter(this, fagsysteminfo, sideeffektContext)
    }

    fun håndter(brukerinfo: BrukerinfoHendelse, sideeffektContext: SideeffektContext) {
        tilstand.håndter(this@Tilbakekreving, brukerinfo, sideeffektContext)
        behandlingHistorikk.nåværende().entry.utførEndring(::tilstand, sideeffektContext, this, eksternFagsak.ytelse, tilbakekrevingId = id) {
            sideeffektContext.logg(
                behandlingsloggstype = Behandlingsloggstype.BRUKERINFO_OPPDATERT,
                behandlingId = null,
            )
        }
    }

    fun håndter(hendelse: VarselbrevJournalføringHendelse, sideeffektContext: SideeffektContext) {
        tilstand.håndter(this, hendelse, sideeffektContext)
        sideeffektContext.logg(
            behandlingsloggstype = Behandlingsloggstype.VARSELBREV_JOURNALFØRT,
            behandlingId = behandlingHistorikk.nåværende().entry.id,
            EkstraInfo.JOURNALPOST_ID to hendelse.journalpostId,
            EkstraInfo.DOKUMENTINFO_ID to hendelse.dokumentInfoId,
        )
    }

    fun håndter(hendelse: InfobrevJournalføringHendelse, sideeffektContext: SideeffektContext) {
        tilstand.håndter(this, hendelse, sideeffektContext)

        behandlingHistorikk.nåværende().entry.utførEndring(::tilstand, sideeffektContext, this, eksternFagsak.ytelse, tilbakekrevingId = id) {
            sideeffektContext.logg(
                behandlingsloggstype = Behandlingsloggstype.INFORMASJONSBREV_JOURNALFØRT,
                behandlingId = id,
                EkstraInfo.JOURNALPOST_ID to hendelse.journalpostId,
                EkstraInfo.DOKUMENTINFO_ID to hendelse.dokumentInfoId,
            )
        }
    }

    fun håndter(hendelse: InfobrevDistribusjonHendelse, sideeffektContext: SideeffektContext) {
        tilstand.håndter(this, hendelse, sideeffektContext)

        behandlingHistorikk.nåværende().entry.utførEndring(::tilstand, sideeffektContext, this, eksternFagsak.ytelse, tilbakekrevingId = id) {
            sideeffektContext.logg(
                behandlingsloggstype = Behandlingsloggstype.INFORMASJONSBREV_SENDT,
                behandlingId = id,
                EkstraInfo.JOURNALPOST_ID to hendelse.journalpostId,
                EkstraInfo.DOKUMENTINFO_ID to hendelse.dokumentInfoId,
            )
        }
    }

    fun håndter(hendelse: VarselbrevDistribueringHendelse, sideeffektContext: SideeffektContext) {
        tilstand.håndter(this, hendelse, sideeffektContext)
        behandlingHistorikk.nåværende().entry.utførEndring(::tilstand, sideeffektContext, this, eksternFagsak.ytelse, tilbakekrevingId = id) {
            sideeffektContext.logg(
                behandlingsloggstype = Behandlingsloggstype.FORHÅNDSVARSEL_SENDT,
                behandlingId = id,
                EkstraInfo.JOURNALPOST_ID to hendelse.journalpostId,
                EkstraInfo.DOKUMENTINFO_ID to hendelse.dokumentInfoId,
            )
        }
    }

    fun håndter(iverksettelseHendelse: IverksettelseHendelse, sideeffektContext: SideeffektContext) {
        tilstand.håndter(this, iverksettelseHendelse, sideeffektContext)
    }

    fun håndter(hendelse: JournalføringHendelse, sideeffektContext: SideeffektContext) {
        tilstand.håndter(this, hendelse, sideeffektContext)
        sideeffektContext.logg(
            behandlingsloggstype = Behandlingsloggstype.VEDTAKSBREV_JOURNALFØRT,
            behandlingId = hendelse.behandlingId,
            EkstraInfo.JOURNALPOST_ID to hendelse.journalpostId,
            EkstraInfo.DOKUMENTINFO_ID to hendelse.dokumentInfoId,
        )
    }

    fun håndter(hendelse: DistribusjonHendelse, sideeffektContext: SideeffektContext) {
        tilstand.håndter(this, hendelse, sideeffektContext)

        behandlingHistorikk.nåværende().entry.utførEndring(::tilstand, sideeffektContext, this, eksternFagsak.ytelse, tilbakekrevingId = id) {
            sideeffektContext.logg(
                behandlingsloggstype = Behandlingsloggstype.VEDTAKSBREV_SENDT,
                behandlingId = id,
                EkstraInfo.JOURNALPOST_ID to hendelse.journalpostId,
                EkstraInfo.DOKUMENTINFO_ID to hendelse.dokumentInfoId,
            )
        }
    }

    fun håndter(påminnelse: Påminnelse, sideeffektContext: SideeffektContext) {
        oppdaterPåminnelsestidspunkt(sideeffektContext.klokke)
        tilstand.håndter(this, påminnelse, sideeffektContext)
    }

    fun håndter(hendelse: AvsluttetStatusmeldingHendelse, sideeffektContext: SideeffektContext) {
        if (hendelse.opprettet.toLocalDate() == LocalDate.of(2026, 9, 1)) {
            val sisteHendelse = kravgrunnlagHistorikk.nåværende().entry.opprettet
            hendelse.opprettet = sisteHendelse.plusHours(12)
        }
        kravgrunnlagHistorikk.lagre(hendelse)
        tilstand.håndter(this, hendelse, sideeffektContext)
    }

    fun håndter(hendelse: EndretStatusmeldingHendelse, sideeffektContext: SideeffektContext) {
        if (kravgrunnlagHistorikk.lagreKronologisk(hendelse)) {
            tilstand.håndter(this, hendelse, sideeffektContext)
        }
    }

    fun håndter(hendelse: SperretStatusmeldingHendelse, sideeffektContext: SideeffektContext) {
        if (kravgrunnlagHistorikk.lagreKronologisk(hendelse)) {
            tilstand.håndter(this, hendelse, sideeffektContext)
        }
    }

    fun <T> gjørSaksbehandling(behandlingId: UUID, sideeffektContext: SideeffektContext, callback: Behandling.Saksbehandling.() -> T): T {
        return tilstand.gjørSaksbehandling(this, hentBehandling(behandlingId), sideeffektContext, callback)
    }

    internal fun håndterEndretKravgrunnlag(kravgrunnlagHendelse: KravgrunnlagHendelse, sideeffektContext: SideeffektContext) {
        behandlingHistorikk.nåværende().entry.utførEndring(::tilstand, sideeffektContext, this, eksternFagsak.ytelse, tilbakekrevingId = id) {
            val erUendret = kravgrunnlagHistorikk.nåværende().entry == kravgrunnlagHendelse

            if (erUendret) {
                if (kravgrunnlagHendelse.henteårsak == Henteårsak.KORRIGERING_AV_KRAV) {
                    throw ModellFeil.BehandlingIkkeEndretException(
                        "Hentet patchet kravgrunnlag som er likt gjeldende kravgrunnlag",
                        sporingsinformasjon(),
                    )
                }
                return@utførEndring
            }

            kravgrunnlagHistorikk.lagre(kravgrunnlagHendelse)
            oppdaterKravgrunnlag(
                kravgrunnlagHistorikk.nåværendeKravgrunnlagReferanse(),
                sideeffektContext,
            )
        }
    }

    fun oppdaterFagsysteminfo(fagsysteminfo: FagsysteminfoHendelse, sideeffektContext: SideeffektContext) {
        val behandling = behandlingHistorikk.nåværende().entry
        if (fagsysteminfo.behandlendeEnhet != null) {
            behandling.oppdaterBehandlendeEnhet(fagsysteminfo.behandlendeEnhet)
        }

        val eksternFagsak = eksternFagsak.lagre(fagsysteminfo, sideeffektContext.klokke)
        if (eksternFagsak != null) {
            behandling.oppdaterEksternFagsak(eksternFagsak, sideeffektContext)
            sideeffektContext.logg(
                behandlingsloggstype = Behandlingsloggstype.FAGSYSTEMINFO_OPPDATERT,
                behandlingId = null,
            )
        }
    }

    fun sporingsinformasjon(behandlingId: UUID? = null): Sporing {
        return Sporing(
            eksternFagsak.eksternId(),
            behandlingId?.toString() ?: if (behandlingHistorikk.harBehandling()) {
                behandlingHistorikk.nåværende().entry.id.toString()
            } else {
                null
            },
        )
    }

    fun hentBehandling(behandlingId: UUID): Behandling {
        return behandlingHistorikk.finn(behandlingId, Sporing(id, behandlingId.toString())).entry
    }

    fun opprettRevurdering(revurderingsårsak: TilbakekrevingRevurderingsårsak, sideeffektContext: SideeffektContext) {
        if (!sideeffektContext.features[Toggle.Revurdering]) {
            throw ModellFeil.UtenforScopeException(
                UtenforScope.Revurdering,
                sporingsinformasjon(),
            )
        }
        tilstand.trengerKravgrunnlagForRevurdering(
            tilbakekreving = this,
            sideeffektContext = sideeffektContext,
            revurderingsårsak = revurderingsårsak,
        )
    }

    fun oppdaterRevurderingsårsak(behandlingId: UUID, revurderingsårsak: TilbakekrevingRevurderingsårsak, sideeffektContext: SideeffektContext) {
        behandlingHistorikk.finn(behandlingId, sporingsinformasjon(behandlingId)).entry
            .utførEndring(::tilstand, sideeffektContext, this, eksternFagsak.ytelse, id) {
                oppdaterRevurderingsårsak(revurderingsårsak)
            }
    }

    fun opprettRevurderingBehandling(revurderingsårsak: TilbakekrevingRevurderingsårsak, sideeffektContext: SideeffektContext) {
        val opprinnegliBehandling = behandlingHistorikk.nåværende().entry
        val klonetBehandling = opprinnegliBehandling.klonBehandlingForRevurdering(
            revurderingsårsak = revurderingsårsak,
            klokke = sideeffektContext.klokke,
        )
        klonetBehandling.utførEndring(::tilstand, sideeffektContext, this, eksternFagsak.ytelse, tilbakekrevingId = id) {
            behandlingHistorikk.lagre(klonetBehandling)
            oppdaterKravgrunnlag(
                kravgrunnlagHistorikk.nåværendeKravgrunnlagReferanse(),
                sideeffektContext,
            )
            sideeffektContext.logg(
                behandlingsloggstype = Behandlingsloggstype.REVURDERING_OPPRETTET,
                behandlingId = klonetBehandling.id,
            )
        }
    }

    fun trengerKravgrunnlagForRevurdering(revurderingsårsak: TilbakekrevingRevurderingsårsak, sideeffektContext: SideeffektContext) {
        sideeffektContext.behovObservatør.håndter(
            KravgrunnlagForRevurderingBehov(
                kravgrunnlagId = kravgrunnlagHistorikk.nåværendeKravgrunnlagReferanse().entry.kravgrunnlagId,
                revurderingsårsak = revurderingsårsak,
            ),
        )
    }

    fun opprettBehandling(
        eksternFagsakRevurdering: HistorikkReferanse<UUID, EksternFagsakRevurdering>,
        sideeffektContext: SideeffektContext,
        behandlendeEnhet: String?,
        behandlingstype: Behandlingstype,
    ) {
        if (bruker == null) {
            opprettBruker(kravgrunnlagHistorikk.nåværende().entry.vedtakGjelder)
        }
        val behandlingId = UUID.randomUUID()
        val behandling = Behandling.nyBehandling(
            id = behandlingId,
            type = behandlingstype,
            enhet = behandlendeEnhet?.let(Enhet::forKode),
            ansvarligSaksbehandler = sideeffektContext.behandler,
            eksternFagsakRevurdering = eksternFagsakRevurdering,
            kravgrunnlag = kravgrunnlagHistorikk.nåværendeKravgrunnlagReferanse(),
            brevHistorikk = brevHistorikk,
            klokke = sideeffektContext.klokke,
        )
        behandling.utførEndring(::tilstand, sideeffektContext, this, eksternFagsak.ytelse, tilbakekrevingId = id) {
            behandlingHistorikk.lagre(behandling)
            sideeffektContext.logg(
                behandlingsloggstype = when (behandlingstype) {
                    Behandlingstype.TILBAKEKREVING -> Behandlingsloggstype.BEHANDLING_OPPRETTET
                    Behandlingstype.REVURDERING_TILBAKEKREVING -> Behandlingsloggstype.REVURDERING_OPPRETTET
                },
                behandlingId = behandlingId,
            )
        }
    }

    fun opprettBruker(aktør: Aktør) {
        this.bruker = Bruker(
            aktør = aktør,
        )
    }

    fun opprettBehandlingUtenIntegrasjon(sideeffektContext: SideeffektContext) {
        val kravgrunnlag = kravgrunnlagHistorikk.nåværendeKravgrunnlagReferanse().entry
        // Å bruke kravgrunnlagreferanse er nok ikke alltid riktig her, men de fleste fagsystem bruker behandlingsid som referanse i kravgrunnlaget.
        val eksternBehandling = eksternFagsak.lagreTomBehandling(kravgrunnlag.fagsystemVedtaksdato, kravgrunnlag.referanse, sideeffektContext.klokke)
        opprettBehandling(eksternBehandling, sideeffektContext, null, Behandlingstype.TILBAKEKREVING)
        opprettBruker(kravgrunnlag.vedtakGjelder)
        byttTilstand(AvventerBrukerinfo, sideeffektContext)
    }

    fun sendVarselbrev(behandlingId: UUID, varseltekstFraSaksbehandler: String, sideeffektContext: SideeffektContext) {
        hentBehandling(behandlingId).utførEndring(::tilstand, sideeffektContext, this, eksternFagsak.ytelse, tilbakekrevingId = id) {
            val varselbrev = opprettVarselbrev(varseltekstFraSaksbehandler, sideeffektContext)
            nullstillForhåndsvarselUnntakOgUttalelse()
            brevHistorikk.lagre(varselbrev)
            lagreOpprinneligFrist(varselbrev.fristForUttalelse)
            byttTilstand(SendVarselbrev, sideeffektContext)
        }
    }

    fun trengerVarselbrevJournalføring(sideeffektContext: SideeffektContext) {
        val behandling = behandlingHistorikk.nåværende().entry
        behandling.trengerVarselbrevJournalføring(
            sideeffektContext = sideeffektContext,
            eksternFagsak = eksternFagsak,
            brukerinfo = bruker!!.hentBrukerinfo(),
            varselbrevInfo = brevHistorikk.sisteVarselbrev()!!.tilVarselbrevInfo(bruker!!, behandling.hentForhåndsvarselinfo(), eksternFagsak),
            tilbakekrevingId = id,
        )
    }

    fun trengerBrukerinfo(sideeffektContext: SideeffektContext) {
        sideeffektContext.behovObservatør.håndter(bruker!!.brukerinfoBehov(eksternFagsak.ytelse))
    }

    fun trengerIverksettelse(sideeffektContext: SideeffektContext) {
        behandlingHistorikk.nåværende().entry.trengerIverksettelse(
            sideeffektContext = sideeffektContext,
            ytelse = eksternFagsak.ytelse,
            aktør = requireNotNull(bruker) { "Aktør kreves for Iverksettelse." }.aktør,
        )
    }

    fun opprettVedtaksbrev(klokke: Klokke) {
        brevHistorikk.lagre(behandlingHistorikk.nåværende().entry.opprettVedtaksbrev(klokke))
    }

    fun trengerVedtaksbrevJournalføring(sideeffektContext: SideeffektContext) {
        behandlingHistorikk.nåværende().entry.trengerVedtaksbrevJournalføring(
            sideeffektContext = sideeffektContext,
            brevId = brevHistorikk.nåværende().entry.id,
            ytelse = eksternFagsak.ytelse,
            bruker = requireNotNull(bruker) { "Bruker kreves for journalføring av vedtaksbrev." },
            fagsakId = eksternFagsak.eksternId(),
            tilbakekrevingId = id,
        )
    }

    internal fun kravgrunnlagBortfalt(sideeffektContext: SideeffektContext) {
        if (!sideeffektContext.features[Toggle.KravBortfalt]) {
            byttTilstand(KravgrunnlagBortfalt, sideeffektContext)
            return
        }
        val forhåndsvarselSendt = brevHistorikk.sisteVarselbrev() != null
        when {
            forhåndsvarselSendt -> byttTilstand(JournalførInfobrevForBortfaltKrav, sideeffektContext)
            eksternFagsak.kanAvsluttesUtenBrev() -> behandlingHistorikk.nåværende().entry.utførEndring(::tilstand, sideeffektContext, this, eksternFagsak.ytelse, tilbakekrevingId = id) {
                byttTilstand(AvsluttetUtenVedtak, sideeffektContext)
            }
            else -> byttTilstand(KravgrunnlagBortfalt, sideeffektContext)
        }
    }

    fun opprettInfobrev(klokke: Klokke) {
        brevHistorikk.lagre(Informasjonsbrev.opprett(Informasjonsbrevtype.BORTFALT_KRAV, klokke))
    }

    fun trengerInfobrevJournalføring(sideeffektContext: SideeffektContext) {
        val informasjonsbrev = brevHistorikk.nåværende().entry
        behandlingHistorikk.nåværende().entry.trengerInfobrevJournalføring(
            sideeffektContext = sideeffektContext,
            brevId = informasjonsbrev.id,
            ytelse = eksternFagsak.ytelse,
            bruker = requireNotNull(bruker) { "Bruker kreves for journalføring av informasjonsbrev." },
            fagsakId = eksternFagsak.eksternId(),
            tilbakekrevingId = id,
            varsletDato = requireNotNull(brevHistorikk.sisteVarselbrev()) { "Forhåndsvarsel kreves for journalføring av informasjonsbrev om bortfalt krav." }.sendtTid,
            sendtDato = informasjonsbrev.sendtTid,
        )
    }

    fun trengerInfobrevDistribusjon(sideeffektContext: SideeffektContext) {
        val informasjonsbrev = brevHistorikk.nåværende().entry
        sideeffektContext.behovObservatør.håndter(
            behandlingHistorikk.nåværende().entry.lagInfobrevDistribusjonBehov(
                brevId = informasjonsbrev.id,
                fagsakId = eksternFagsak.eksternId(),
                journalpostId = requireNotNull(informasjonsbrev.journalpostId) { "JournalpostId kreves for distribusjon av informasjonsbrev." },
                dokumentInfoId = requireNotNull(informasjonsbrev.dokumentInfoId) { "DokumentInfoId kreves for distribusjon av informasjonsbrev." },
                ytelse = eksternFagsak.ytelse,
            ),
        )
    }

    fun trengerVarselbrevDistribusjon(sideeffektContext: SideeffektContext) {
        sideeffektContext.behovObservatør.håndter(
            behandlingHistorikk.nåværende().entry.lagVarselbrevDistribusjonBehov(
                journalpostId = brevHistorikk.sisteVarselbrev()!!.journalpostId!!,
                ytelse = eksternFagsak.ytelse,
                brevId = brevHistorikk.sisteVarselbrev()!!.id,
                fagsakId = eksternFagsak.eksternId(),
                dokumentInfoId = brevHistorikk.sisteVarselbrev()!!.dokumentInfoId!!,
            ),
        )
    }

    fun trengerVedtaksbrevDistribusjon(sideeffektContext: SideeffektContext) {
        sideeffektContext.behovObservatør.håndter(
            behandlingHistorikk.nåværende().entry.lagVedtaksbrevDistribusjonBehov(
                journalpostId = brevHistorikk.nåværende().entry.journalpostId!!,
                brevId = brevHistorikk.nåværende().entry.id,
                fagsystem = eksternFagsak.ytelse.tilFagsystemDTO(),
                fagsakId = eksternFagsak.eksternId(),
                dokumentInfoId = brevHistorikk.nåværende().entry.dokumentInfoId!!,
            ),
        )
    }

    fun trengerFagsysteminfo(sideeffektContext: SideeffektContext) {
        val kravgrunnlag = kravgrunnlagHistorikk.nåværendeKravgrunnlagReferanse().entry
        sideeffektContext.behovObservatør.håndter(
            eksternFagsak.fagsysteminfoBehov(
                eksternBehandlingId = kravgrunnlag.referanse,
                vedtakGjelderId = kravgrunnlag.vedtakGjelder.ident,
            ),
        )
    }

    // Denne burde følge vanlig behov løype i stedet for å håndteres direkte når det skal skje automatisk.
    fun trengerKorrigertKravgrunnlag(): KorrigertKravgrunnlagBehov {
        return KorrigertKravgrunnlagBehov(
            kravgrunnlagHistorikk.nåværendeKravgrunnlagReferanse().entry.kravgrunnlagId,
        )
    }

    fun sendVedtakIverksatt(endringObservatør: EndringObservatør) {
        val nåværendeBehandling = behandlingHistorikk.nåværende().entry
        nåværendeBehandling.sendVedtakIverksatt(
            forrigeBehandlingId = behandlingHistorikk.forrige()?.entry?.id,
            eksternFagsystemId = eksternFagsak.eksternId(),
            ytelse = eksternFagsak.ytelse,
            endringObservatør = endringObservatør,
            ansvarligEnhet = nåværendeBehandling.hentBehandlingsinformasjon().enhet?.kode,
        )
    }

    fun hentBehandlingsinformasjon(): Behandlingsinformasjon = behandlingHistorikk.nåværende().entry.hentBehandlingsinformasjon()

    fun hentVedtaksbrevInfo(behandlingId: UUID): VedtaksbrevInfo {
        return behandlingHistorikk.entry(behandlingId).hentVedtaksbrevInfo(
            bruker = requireNotNull(bruker) { { "Bruker kreves for å hente vedtaksbrev informajson." } },
            ytelse = eksternFagsak.ytelse,
            tilbakekrevingId = id,
        )
    }

    fun faktastegFrontendDto(behandlingId: UUID): FaktaFeilutbetalingDto = hentBehandling(behandlingId).faktastegFrontendDto(opprettelsesvalg, opprettet)

    fun påminnNåværendePeriode(sideeffektContext: SideeffektContext) {
        behandlingHistorikk.nåværende().entry.håndterPåminnelse(tilstand, sideeffektContext, this)
    }

    fun erGjeldendeBehandling(behandlingId: UUID) = behandlingHistorikk.nåværende().entry.id == behandlingId

    fun frontendDtoForBehandling(
        behandlingId: UUID,
        sideeffektContext: LesContext,
        kanBeslutte: Boolean,
        behandlerRolle: BehandlerRolle,
    ) = behandlingHistorikk.finn(behandlingId, sporingsinformasjon(behandlingId)).entry.tilFrontendDto(
        tilstand = when {
            erGjeldendeBehandling(behandlingId) -> tilstand
            else -> Avsluttet
        },
        sideeffektContext,
        kanBeslutte,
        behandlerRolle,
        erGjeldendeBehandling(behandlingId),
    )

    fun tilEntity(): TilbakekrevingEntity {
        return TilbakekrevingEntity(
            nåværendeTilstand = tilstand.tilbakekrevingTilstand,
            id = this.id,
            eksternFagsak = this.eksternFagsak.tilEntity(id),
            behandlingHistorikkEntities = this.behandlingHistorikk.tilEntity(id),
            kravgrunnlagHistorikkEntities = this.kravgrunnlagHistorikk.tilEntity(id),
            brevHistorikkEntities = this.brevHistorikk.tilEntity(id),
            opprettet = this.opprettet,
            opprettelsesvalg = this.opprettelsesvalg,
            nestePåminnelse = nestePåminnelse,
            bruker = this.bruker?.tilEntity(id),
            brevmottakere = this.brevmottakere.tilEntity(id),
        )
    }

    private fun tilbakekrevingSakId(): String = when {
        eksternFagsak.ytelse.brukerEksternFagsakIdForUrl -> eksternFagsak.eksternId()
        else -> id
    }

    fun hentTilbakekrevingUrl(baseUrl: String): String {
        return URLBuilder(baseUrl).apply {
            path("fagsystem", eksternFagsak.ytelse.tilFagsystemDTO().toString(), "fagsak", tilbakekrevingSakId())
            if (behandlingHistorikk.harBehandling()) {
                appendPathSegments("behandling", behandlingHistorikk.nåværende().entry.id.toString())
            }
        }.buildString()
    }

    override fun behandlingOppdatert(
        sideeffektContext: SideeffektContext,
        behandlingId: UUID,
        eksternBehandlingId: String,
        vedtaksresultat: Vedtaksresultat?,
        behandlingsstatus: BehandlingsstatusModell,
        forrigeBehandlingsstatus: BehandlingsstatusModell?,
        venter: Venter?,
        ansvarligSaksbehandler: Behandler,
        ansvarligBeslutter: String?,
        totaltFeilutbetaltBeløp: BigDecimal,
        totalFeilutbetaltPeriode: Datoperiode,
        ansvarligEnhet: String?,
        behandlingstype: Behandlingstype,
        revurderingsårsak: TilbakekrevingRevurderingsårsak?,
    ) {
        val revurderingsårsak = revurderingsårsak?.let { årsak ->
            when (årsak) {
                is TilbakekrevingRevurderingsårsak.EtterKlage -> {
                    when (årsak.vedtakOmgjortAv) {
                        VedtakOmgjortAv.Førsteinstansen -> Behandlingsårsakstype.REVURDERING_KLAGE_NFP.name
                        VedtakOmgjortAv.Klageinstansen -> Behandlingsårsakstype.REVURDERING_KLAGE_KA.name
                        else -> årsak.type.name
                    }
                }
                is TilbakekrevingRevurderingsårsak.UtenKlage -> Behandlingsårsakstype.REVURDERING_OPPLYSNINGER_OM_VILKÅR.name
                is TilbakekrevingRevurderingsårsak.Foreldelse -> Behandlingsårsakstype.REVURDERING_OPPLYSNINGER_OM_FORELDELSE.name
                else -> årsak.type.name
            }
        }
        if (tilstand != TilBehandling || ansvarligSaksbehandler != Behandler.Vedtaksløsning) {
            sideeffektContext.endringObservatør.behandlingsstatusOppdatert(
                behandlingId = behandlingId,
                forrigeBehandlingId = behandlingHistorikk.forrige()?.entry?.id,
                eksternFagsystemId = eksternFagsak.eksternId(),
                eksternBehandlingId = eksternBehandlingId,
                ytelse = eksternFagsak.ytelse,
                tilstand = tilstand.tilbakekrevingTilstand,
                behandlingstatus = behandlingsstatus.gammelFrontendDTO,
                vedtaksresultat = vedtaksresultat,
                venterPåBruker = venter != null,
                ansvarligEnhet = ansvarligEnhet,
                ansvarligSaksbehandler = ansvarligSaksbehandler.ident,
                ansvarligBeslutter = ansvarligBeslutter,
                totaltFeilutbetaltBeløp = totaltFeilutbetaltBeløp,
                totalFeilutbetaltPeriode = totalFeilutbetaltPeriode,
                behandlingstype = behandlingstype,
                behandlingsårsakstype = revurderingsårsak,
            )
        }
        if (behandlingsstatus.relevantForFagsystem) {
            sideeffektContext.endringObservatør.behandlingEndret(
                EndringObservatør.BehandlingEndret(
                    behandlingId = behandlingId,
                    vedtakGjelderId = bruker?.aktør?.ident ?: "Ukjent",
                    eksternFagsakId = eksternFagsak.eksternIdFraOppdrag,
                    ytelse = eksternFagsak.ytelse,
                    eksternBehandlingId = eksternFagsak.behandlinger.nåværende().entry.behandlingId(),
                    sakOpprettet = opprettet,
                    varselSendt = brevHistorikk.sisteVarselbrev()?.sendtTid,
                    vedtaksdato = brevHistorikk.sisteVedtaksbrev()?.sendtTid,
                    venter = venter,
                    behandlingsstatus = behandlingsstatus.forenkletStatus(eksternFagsak.ytelse, sideeffektContext.features),
                    forrigeBehandlingsstatus = forrigeBehandlingsstatus?.forenkletStatus(eksternFagsak.ytelse, sideeffektContext.features),
                    totaltFeilutbetaltBeløp = totaltFeilutbetaltBeløp,
                    hentSaksbehandlingURL = ::hentTilbakekrevingUrl,
                    fullstendigPeriode = totalFeilutbetaltPeriode,
                ),
            )
        }
    }

    fun hentVarselbrevInfo(behandlingId: UUID, lesContext: LesContext): VarselbrevInfo {
        val behandling = hentBehandling(behandlingId)
        val varselbrev = behandling.opprettVarselbrev("", lesContext)
        return varselbrev.tilVarselbrevInfo(bruker!!, behandling.hentForhåndsvarselinfo(), eksternFagsak)
    }

    fun nyHentForhåndsvarselFrontendDto(behandlingId: UUID, klokke: Klokke): ForhaandsvarselResponseDto {
        return hentBehandling(behandlingId).nyForhåndsvarselTilFrontend(brevHistorikk.sisteVarselbrev(), klokke)
    }

    fun tilFeilutbetalingFrontendDto(behandlingId: UUID, klokke: Klokke): FaktaOmFeilutbetalingDto {
        return hentBehandling(behandlingId).nyFaktastegFrontendDto(
            varselbrev = brevHistorikk.sisteVarselbrev(),
            klokke = klokke,
        )
    }

    fun loggAvsluttning(sideeffektContext: SideeffektContext) {
        sideeffektContext.logg(
            behandlingsloggstype = Behandlingsloggstype.BEHANDLING_AVSLUTTET,
            behandlingId = behandlingHistorikk.nåværende().entry.id,
        )
    }

    fun SideeffektContext.logg(
        behandlingsloggstype: Behandlingsloggstype,
        behandlingId: UUID?,
        vararg ekstraInfo: Pair<EkstraInfo, Any>,
    ) {
        behandlingslogg.lagre(
            LoggInnslag.opprett(
                behandlingId = behandlingId,
                behandlingsloggstype = behandlingsloggstype,
                opprettetTid = klokke.nå(),
                rolle = behandler.rolle,
                behandlerIdent = behandler.ident,
                ekstraInfo = mapOf(*ekstraInfo),
            ),
        )
    }

    fun hentDokumentInfo(dokumentType: DokumentTypeDto): DokumentInfoDto? {
        return when (dokumentType) {
            DokumentTypeDto.VEDTAKSBREV -> brevHistorikk.sisteVedtaksbrev()
            DokumentTypeDto.VARSELBREV -> brevHistorikk.sisteVarselbrev()
        }?.tilFrontendDto()
    }

    fun validerInnenforScope(toggles: FeatureToggles) {
        tilstand.validerInnenforScope(this)
        if (behandlingHistorikk.harBehandling()) {
            behandlingHistorikk.nåværende().entry.validerInnenforScope(toggles)
        }
    }

    companion object {
        fun tilFrontendDto(klokke: Klokke, tilbakekrevinger: List<Tilbakekreving>): FagsakDto {
            val gjeldende = tilbakekrevinger.first()
            val eksternFagsakDto = gjeldende.eksternFagsak.tilFrontendDto()
            return FagsakDto(
                tilbakekrevingId = gjeldende.id,
                tilbakekrevingSakId = gjeldende.tilbakekrevingSakId(),
                eksternFagsakId = eksternFagsakDto.eksternId,
                ytelsestype = eksternFagsakDto.ytelsestype,
                fagsystem = eksternFagsakDto.fagsystem,
                språkkode = gjeldende.bruker?.språkkode ?: Språkkode.NB,
                bruker = gjeldende.bruker.tilNullableFrontendDto(),
                behandlinger = tilbakekrevinger.reversed().flatMap {
                    it.behandlingHistorikk.tilOppsummeringDto(it.tilstand, klokke)
                },
                brevmottakere = gjeldende.brevmottakere.tilFrontendDto(),
                fagsakBehandlingUrl = gjeldende.eksternFagsak.saksbehandlingUrl(),
            )
        }

        fun opprett(
            id: String,
            opprettTilbakekrevingEvent: OpprettTilbakekrevingHendelse,
            sideeffektContext: SideeffektContext,
        ): Tilbakekreving {
            val nå = sideeffektContext.klokke.nå()
            val tilbakekreving = Tilbakekreving(
                id = id,
                opprettet = nå,
                nestePåminnelse = nå.plus(Start.tidTilPåminnelse),
                opprettelsesvalg = opprettTilbakekrevingEvent.opprettelsesvalg,
                eksternFagsak = EksternFagsak(
                    id = UUID.randomUUID(),
                    eksternId = null,
                    eksternIdFraOppdrag = opprettTilbakekrevingEvent.eksternFagsak.eksternId,
                    ytelse = opprettTilbakekrevingEvent.eksternFagsak.ytelse,
                    behandlinger = EksternFagsakBehandlingHistorikk(mutableListOf()),
                ),
                behandlingHistorikk = BehandlingHistorikk(mutableListOf()),
                kravgrunnlagHistorikk = KravgrunnlagHistorikk(mutableListOf()),
                brevHistorikk = BrevHistorikk(mutableListOf()),
                brevmottakere = Brevmottakere.opprett(),
                tilstand = Start,
            )
            tilbakekreving.håndter(opprettTilbakekrevingEvent, sideeffektContext)
            return tilbakekreving
        }
    }
}
