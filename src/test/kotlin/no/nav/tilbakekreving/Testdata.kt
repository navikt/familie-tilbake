package no.nav.tilbakekreving

import no.nav.familie.tilbake.data.Testdata
import no.nav.tilbakekreving.api.v2.PeriodeDto
import no.nav.tilbakekreving.api.v2.fagsystem.svar.FagsysteminfoSvarHendelse
import no.nav.tilbakekreving.kontrakter.frontend.models.BrevmottakereForDistribusjonDto
import no.nav.tilbakekreving.kontrakter.frontend.models.DokumentInfoDto
import no.nav.tilbakekreving.test.januar
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID

object Testdata {
    val TESTBRUKER = "20046912345"

    fun dokumentInfo(
        journalpostId: String,
        dokumentId: String,
        brevSendt: LocalDate,
    ) = DokumentInfoDto(
        brevSendt = brevSendt,
        journalpostId = journalpostId,
        dokumentId = dokumentId,
    )

    fun standardBrevmottakere() = BrevmottakereForDistribusjonDto(
        sendTilMottaker = true,
        sendTilTilleggsmottaker = false,
    )

    fun fagsysteminfoSvar(
        fagsystemId: String,
        eksternBehandlingId: String = UUID.randomUUID().toString(),
        utvidPerioder: List<FagsysteminfoSvarHendelse.UtvidetPeriodeDto> = listOf(
            FagsysteminfoSvarHendelse.UtvidetPeriodeDto(
                kravgrunnlagPeriode = PeriodeDto(fom = 1.januar(2021), tom = 1.januar(2021)),
                vedtaksperiode = PeriodeDto(fom = 1.januar(2021), tom = 31.januar(2021)),
            ),
        ),
        årsakTilFeilutbetaling: String? = "ingen",
    ) = FagsysteminfoSvarHendelse(
        eksternFagsakId = fagsystemId,
        overstyrtEksternFagsakId = null,
        hendelseOpprettet = LocalDateTime.now(),
        mottaker = FagsysteminfoSvarHendelse.MottakerDto(
            ident = Testdata.STANDARD_BRUKERIDENT,
            type = FagsysteminfoSvarHendelse.MottakerDto.MottakerType.PERSON,
        ),
        revurdering = FagsysteminfoSvarHendelse.RevurderingDto(
            behandlingId = eksternBehandlingId,
            årsak = FagsysteminfoSvarHendelse.RevurderingDto.Årsak.NYE_OPPLYSNINGER,
            årsakTilFeilutbetaling = årsakTilFeilutbetaling,
            vedtaksdato = LocalDate.now(),
            url = "http://localhost:8080",
            brukerInformertOmFeilutbetaling = null,
        ),
        utvidPerioder = utvidPerioder,
        behandlendeEnhet = "0425",
    )
}
