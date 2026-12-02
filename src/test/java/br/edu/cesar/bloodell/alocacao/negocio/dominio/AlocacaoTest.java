package br.edu.cesar.bloodell.alocacao.negocio.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.edu.cesar.bloodell.doacaoebolsa.negocio.dominio.EstadoBolsa;
import br.edu.cesar.bloodell.requisicao.negocio.dominio.StatusRequisicao;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AlocacaoTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 12, 2);
    private static final CriterioElegibilidade CRITERIO = new CriterioElegibilidade(
            new TipoSanguineo("A", "+"), new TipoComponente("CONCENTRADO_HEMACIAS"), 2);

    @Test
    void inv01RejeitaBolsaNaoDisponivelVencidaOuIncompativel() {
        Alocacao alocacao = novaAlocacao(StatusRequisicao.NA_FILA);

        assertThatThrownBy(() -> alocacao.reservar(bolsa(EstadoBolsa.RESERVADA, HOJE.plusDays(1), "A", "+", "CONCENTRADO_HEMACIAS"), HOJE))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> alocacao.reservar(bolsa(EstadoBolsa.DISPONIVEL, HOJE, "A", "+", "CONCENTRADO_HEMACIAS"), HOJE))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> alocacao.reservar(bolsa(EstadoBolsa.DISPONIVEL, HOJE.plusDays(1), "B", "+", "CONCENTRADO_HEMACIAS"), HOJE))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> alocacao.reservar(bolsa(EstadoBolsa.DISPONIVEL, HOJE.plusDays(1), "A", "+", "PLASMA"), HOJE))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void inv02RejeitaMesmaBolsaDuasVezes() {
        Alocacao alocacao = novaAlocacao(StatusRequisicao.NA_FILA);
        BolsaParaAlocacao bolsa = bolsa(EstadoBolsa.DISPONIVEL, HOJE.plusDays(1), "A", "+", "CONCENTRADO_HEMACIAS");

        alocacao.reservar(bolsa, HOJE);

        assertThatThrownBy(() -> alocacao.reservar(bolsa, HOJE))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void inv03RejeitaQuantidadeAcimaDoSolicitado() {
        Alocacao alocacao = novaAlocacao(StatusRequisicao.NA_FILA);
        alocacao.reservar(bolsa(EstadoBolsa.DISPONIVEL, HOJE.plusDays(1), "A", "+", "CONCENTRADO_HEMACIAS"), HOJE);
        alocacao.reservar(bolsa(EstadoBolsa.DISPONIVEL, HOJE.plusDays(2), "A", "+", "CONCENTRADO_HEMACIAS"), HOJE);

        assertThatThrownBy(() -> alocacao.reservar(bolsa(EstadoBolsa.DISPONIVEL, HOJE.plusDays(3), "A", "+", "CONCENTRADO_HEMACIAS"), HOJE))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void inv04NaoConfirmaSemReservaEFechaAgregadoDepoisDeConfirmadoOuCancelado() {
        Alocacao semItens = novaAlocacao(StatusRequisicao.NA_FILA);
        assertThatThrownBy(semItens::confirmar).isInstanceOf(IllegalStateException.class);

        Alocacao confirmada = novaAlocacao(StatusRequisicao.NA_FILA);
        confirmada.reservar(bolsa(EstadoBolsa.DISPONIVEL, HOJE.plusDays(1), "A", "+", "CONCENTRADO_HEMACIAS"), HOJE);
        confirmada.confirmar();
        assertThat(confirmada.status()).isEqualTo(StatusAlocacao.CONFIRMADA);
        assertThatThrownBy(() -> confirmada.reservar(bolsa(EstadoBolsa.DISPONIVEL, HOJE.plusDays(2), "A", "+", "CONCENTRADO_HEMACIAS"), HOJE))
                .isInstanceOf(IllegalStateException.class);

        Alocacao cancelada = novaAlocacao(StatusRequisicao.NA_FILA);
        cancelada.cancelar();
        assertThatThrownBy(() -> cancelada.reservar(bolsa(EstadoBolsa.DISPONIVEL, HOJE.plusDays(1), "A", "+", "CONCENTRADO_HEMACIAS"), HOJE))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void inv05ExigeRequisicaoNaFila() {
        assertThatThrownBy(() -> novaAlocacao(StatusRequisicao.EM_PROCESSAMENTO))
                .isInstanceOf(IllegalStateException.class);
    }

    private Alocacao novaAlocacao(StatusRequisicao statusRequisicao) {
        return new Alocacao(UUID.randomUUID(), statusRequisicao, CRITERIO);
    }

    private BolsaParaAlocacao bolsa(EstadoBolsa status, LocalDate validade, String abo, String rh, String componente) {
        return new BolsaParaAlocacao(UUID.randomUUID(), status, validade,
                new TipoSanguineo(abo, rh), new TipoComponente(componente));
    }
}
