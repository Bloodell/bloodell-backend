package br.edu.cesar.bloodell.alocacao.negocio.dominio;

import br.edu.cesar.bloodell.requisicao.negocio.dominio.StatusRequisicao;
import java.time.OffsetDateTime;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Agregado raiz que protege as invariantes de uma alocação de hemocomponentes. */
public final class Alocacao {

    private final UUID alocacaoId;
    private final UUID requisicaoId;
    private final UUID hemocentroOrigemId;
    private final CriterioElegibilidade criterio;
    private final String politicaAplicada;
    private final OffsetDateTime criadaEm;
    private final List<ItemAlocado> itens = new ArrayList<>();
    private StatusAlocacao statusAlocacao;
    private long versao;

    public Alocacao(UUID requisicaoId, StatusRequisicao statusRequisicao, CriterioElegibilidade criterio) {
        this(UUID.randomUUID(), requisicaoId, null, statusRequisicao, criterio, "FEFO_COMPATIVEL", OffsetDateTime.now(), 0);
    }

    public Alocacao(UUID alocacaoId, UUID requisicaoId, UUID hemocentroOrigemId,
                    StatusRequisicao statusRequisicao, CriterioElegibilidade criterio,
                    String politicaAplicada, OffsetDateTime criadaEm, long versao) {
        if (statusRequisicao != StatusRequisicao.NA_FILA) {
            throw new IllegalStateException("INV-05: a requisição deve estar NA_FILA para iniciar a alocação.");
        }
        this.alocacaoId = Objects.requireNonNull(alocacaoId, "ID da alocação é obrigatório.");
        this.requisicaoId = Objects.requireNonNull(requisicaoId, "ID da requisição é obrigatório.");
        this.hemocentroOrigemId = hemocentroOrigemId;
        this.criterio = Objects.requireNonNull(criterio, "Critério de elegibilidade é obrigatório.");
        this.politicaAplicada = Objects.requireNonNull(politicaAplicada, "Política aplicada é obrigatória.");
        this.criadaEm = Objects.requireNonNull(criadaEm, "Data de criação é obrigatória.");
        this.versao = versao;
        this.statusAlocacao = StatusAlocacao.PENDENTE;
    }

    public void reservar(BolsaParaAlocacao bolsa, LocalDate dataAtual) {
        garantirAberta();
        Objects.requireNonNull(dataAtual, "Data atual é obrigatória.");
        if (!bolsa.elegivelPara(criterio, dataAtual)) {
            throw bolsa.status() != br.edu.cesar.bloodell.doacaoebolsa.negocio.dominio.EstadoBolsa.DISPONIVEL
                    ? new IllegalStateException("INV-01: a bolsa deve estar DISPONIVEL.")
                    : new IllegalArgumentException("INV-01: bolsa vencida ou incompatível com o critério.");
        }
        if (itens.stream().anyMatch(item -> item.bolsaId().equals(bolsa.bolsaId()))) {
            throw new IllegalStateException("INV-02: a mesma bolsa não pode ser reservada duas vezes.");
        }
        if (itens.size() >= criterio.quantidadeSolicitada()) {
            throw new IllegalStateException("INV-03: quantidade reservada excede a solicitada.");
        }
        itens.add(new ItemAlocado(bolsa));
        statusAlocacao = StatusAlocacao.RESERVADA;
        versao++;
    }

    public void confirmar() {
        garantirAberta();
        if (itens.isEmpty()) {
            throw new IllegalStateException("INV-04: não é possível confirmar uma alocação sem itens reservados.");
        }
        statusAlocacao = StatusAlocacao.CONFIRMADA;
        versao++;
    }

    public void cancelar() {
        garantirAberta();
        statusAlocacao = StatusAlocacao.CANCELADA;
        versao++;
    }

    private void garantirAberta() {
        if (statusAlocacao == StatusAlocacao.CONFIRMADA || statusAlocacao == StatusAlocacao.CANCELADA) {
            throw new IllegalStateException("INV-04: uma alocação confirmada ou cancelada não pode ser alterada.");
        }
    }

    public UUID alocacaoId() { return alocacaoId; }
    public UUID requisicaoId() { return requisicaoId; }
    public UUID hemocentroOrigemId() { return hemocentroOrigemId; }
    public StatusAlocacao status() { return statusAlocacao; }
    public String politicaAplicada() { return politicaAplicada; }
    public OffsetDateTime criadaEm() { return criadaEm; }
    public long versao() { return versao; }
    public List<ItemAlocado> itens() { return List.copyOf(itens); }
}
