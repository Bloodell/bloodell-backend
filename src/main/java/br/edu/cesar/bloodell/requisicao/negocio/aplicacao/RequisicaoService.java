package br.edu.cesar.bloodell.requisicao.negocio.aplicacao;

import br.edu.cesar.bloodell.suporte.negocio.aplicacao.AcessoUnidade;
import br.edu.cesar.bloodell.aed.contratos.RequisicaoAed;
import br.edu.cesar.bloodell.aed.u1.FilaRequisicoes;
import br.edu.cesar.bloodell.compartilhado.dominio.TipoSanguineo;
import br.edu.cesar.bloodell.compartilhado.excecao.RecursoNaoEncontradoException;
import br.edu.cesar.bloodell.compartilhado.excecao.RegraDeNegocioException;
import br.edu.cesar.bloodell.requisicao.apresentacao.RequisicaoDtos.ItemDaFilaResposta;
import br.edu.cesar.bloodell.requisicao.apresentacao.RequisicaoDtos.ItemRequisicaoEntrada;
import br.edu.cesar.bloodell.requisicao.apresentacao.RequisicaoDtos.ItemRequisicaoResposta;
import br.edu.cesar.bloodell.requisicao.apresentacao.RequisicaoDtos.RequisicaoEntrada;
import br.edu.cesar.bloodell.requisicao.apresentacao.RequisicaoDtos.AtualizacaoRequisicaoEntrada;
import br.edu.cesar.bloodell.requisicao.apresentacao.RequisicaoDtos.RequisicaoResposta;
import br.edu.cesar.bloodell.requisicao.dados.orm.ItemRequisicao;
import br.edu.cesar.bloodell.requisicao.negocio.dominio.Prioridade;
import br.edu.cesar.bloodell.requisicao.dados.orm.Requisicao;
import br.edu.cesar.bloodell.requisicao.negocio.dominio.StatusRequisicao;
import br.edu.cesar.bloodell.requisicao.dados.RequisicaoRepositoryJpa;
import br.edu.cesar.bloodell.suporte.negocio.aplicacao.UnidadeService;
import br.edu.cesar.bloodell.suporte.dados.orm.Unidade;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RequisicaoService {

    private final AcessoUnidade acesso;

    private static final Logger LOG = LoggerFactory.getLogger(RequisicaoService.class);

    private final RequisicaoRepositoryJpa requisicoes;
    private final UnidadeService unidadeService;

    public RequisicaoService(RequisicaoRepositoryJpa requisicoes, UnidadeService unidadeService, AcessoUnidade acesso) {
        this.acesso = acesso;
        this.requisicoes = requisicoes;
        this.unidadeService = unidadeService;
    }

    @Transactional
    public RequisicaoResposta criar(RequisicaoEntrada entrada) {
        Unidade hospital = unidadeService.buscarEntidade(entrada.hospitalId());
        if (!"HOSPITAL".equals(hospital.tipo())) {
            throw new RegraDeNegocioException("Requisicao so pode ser criada por um hospital. A unidade "
                    + hospital.getNome() + " e um " + hospital.tipo().toLowerCase() + ".");
        }

        Requisicao requisicao = new Requisicao(gerarCodigo(), hospital, entrada.prioridade());
        for (ItemRequisicaoEntrada item : entrada.itens()) {
            requisicao.adicionarItem(new ItemRequisicao(requisicao, item.componente(),
                    TipoSanguineo.doTextoCompacto(item.tipoSanguineo()), item.quantidade()));
        }
        requisicao.entrarNaFila();
        Requisicao salva = requisicoes.save(requisicao);

        LOG.info("Requisicao {} criada pelo hospital {} com prioridade {}.",
                salva.getCodigo(), hospital.getNome(), salva.getPrioridade());
        return paraResposta(salva);
    }

    @Transactional(readOnly = true)
    public Page<RequisicaoResposta> listar(StatusRequisicao status, Prioridade prioridade,
                                           Long hospitalId, Pageable paginacao) {
        var escopo = acesso.escopo();
        if (hospitalId != null) escopo.exigir(hospitalId);
        org.springframework.data.jpa.domain.Specification<Requisicao> filtro = escopo.especificacao("hospital.id");
        filtro = filtro.and((r, q, cb) -> {
            var condicoes = new java.util.ArrayList<jakarta.persistence.criteria.Predicate>();
            if (status != null) condicoes.add(cb.equal(r.get("status"), status));
            if (prioridade != null) condicoes.add(cb.equal(r.get("prioridade"), prioridade));
            if (hospitalId != null) condicoes.add(cb.equal(r.get("hospital").get("id"), hospitalId));
            q.orderBy(cb.asc(r.get("criadaEm")), cb.asc(r.get("id")));
            return cb.and(condicoes.toArray(jakarta.persistence.criteria.Predicate[]::new));
        });
        return requisicoes.findAll(filtro, paginacao)
                .map(RequisicaoService::paraResposta);
    }

    @Transactional(readOnly = true)
    public RequisicaoResposta detalhar(Long id) {
        return paraResposta(buscarEntidade(id));
    }

    @Transactional
    public RequisicaoResposta atualizar(Long id, AtualizacaoRequisicaoEntrada entrada) {
        Requisicao requisicao = buscarEntidade(id);
        requisicao.alterarPrioridade(entrada.prioridade());
        return paraResposta(requisicao);
    }

    @Transactional
    public void cancelar(Long id) {
        Requisicao requisicao = buscarEntidade(id);
        requisicao.mudarPara(StatusRequisicao.CANCELADA);
    }

    @Transactional(readOnly = true)
    public Requisicao buscarEntidade(Long id) {
        return acesso.exigirRecurso(requisicoes.findById(id)
                .orElseThrow(() -> RecursoNaoEncontradoException.de("Requisicao", id)));
    }

    @Transactional(readOnly = true)
    public List<ItemDaFilaResposta> estadoDaFila() {
        FilaRequisicoes fila = montarFilaAPartirDoBanco();
        RequisicaoAed[] ordenadas = fila.paraVetor();
        List<ItemDaFilaResposta> respostas = new ArrayList<>(ordenadas.length);
        for (int indice = 0; indice < ordenadas.length; indice++) {
            RequisicaoAed item = ordenadas[indice];
            respostas.add(criarItemDaFilaResposta(indice, item));
        }
        return respostas;
    }

    @Transactional(readOnly = true)
    public FilaRequisicoes montarFilaAPartirDoBanco() {
        FilaRequisicoes fila = new FilaRequisicoes();
        List<Requisicao> aguardando = acesso.filtrar(requisicoes.listarNaOrdemDeChegada(StatusRequisicao.NA_FILA));
        for (Requisicao requisicao : aguardando) {
            fila.enfileirar(new RequisicaoAed(
                    requisicao.getCodigo(),
                    requisicao.getHospital().getNome(),
                    requisicao.getPrioridade().name(),
                    requisicao.getId()));
        }
        return fila;
    }

    private String gerarCodigo() {
        long proximo = requisicoes.count() + 1;
        String codigo = String.format("REQ-%06d", proximo);
        while (requisicoes.findByCodigo(codigo).isPresent()) {
            proximo++;
            codigo = String.format("REQ-%06d", proximo);
        }
        return codigo;
    }

    public static RequisicaoResposta paraResposta(Requisicao requisicao) {
        List<ItemRequisicaoResposta> itens = requisicao.getItens().stream()
                .map(item -> new ItemRequisicaoResposta(
                    item.getId(),
                    item.getComponente().name(),
                    item.getTipoSolicitado().formatado(),
                    item.getQuantidade(),
                    item.getQuantidadeAlocada()))
                .toList();
        return new RequisicaoResposta(
                requisicao.getId(),
                requisicao.getCodigo(),
                requisicao.getHospital().getId(),
                requisicao.getHospital().getNome(),
                requisicao.getPrioridade().name(),
                requisicao.getStatus().name(),
                requisicao.getCriadaEm(),
                requisicao.getAtendidaEm(),
                itens);
    }

    private static ItemDaFilaResposta criarItemDaFilaResposta(int indice, RequisicaoAed item) {
        return new ItemDaFilaResposta(indice + 1, item.getCodigo(), item.getHospital(),
                item.getPrioridade(), item.getSequenciaChegada());
    }
}
