package br.edu.cesar.bloodell.alocacao.negocio.aplicacao;

import br.edu.cesar.bloodell.suporte.negocio.aplicacao.AcessoUnidade;
import br.edu.cesar.bloodell.aed.contratos.BolsaAed;
import br.edu.cesar.bloodell.aed.u1.ListaEstoque;
import br.edu.cesar.bloodell.alocacao.apresentacao.AlocacaoDtos.BolsaAlocadaResposta;
import br.edu.cesar.bloodell.alocacao.apresentacao.AlocacaoDtos.PassoDaDecisao;
import br.edu.cesar.bloodell.alocacao.apresentacao.AlocacaoDtos.ResultadoAlocacaoResposta;
import br.edu.cesar.bloodell.alocacao.negocio.dominio.DiarioDaDecisao;
import br.edu.cesar.bloodell.alocacao.negocio.dominio.Alocacao;
import br.edu.cesar.bloodell.alocacao.negocio.dominio.BolsaParaAlocacao;
import br.edu.cesar.bloodell.alocacao.negocio.dominio.CriterioElegibilidade;
import br.edu.cesar.bloodell.alocacao.negocio.dominio.PoliticaDeAlocacao;
import br.edu.cesar.bloodell.doacaoebolsa.dados.orm.Bolsa;
import br.edu.cesar.bloodell.doacaoebolsa.negocio.dominio.EstadoBolsa;
import br.edu.cesar.bloodell.doacaoebolsa.dados.BolsaRepositoryJpa;
import br.edu.cesar.bloodell.compartilhado.excecao.ConflitoException;
import br.edu.cesar.bloodell.compartilhado.excecao.RegraDeNegocioException;
import br.edu.cesar.bloodell.estoque.negocio.aplicacao.SincronizadorDeEstoque;
import br.edu.cesar.bloodell.rastreabilidade.negocio.aplicacao.RegistradorDeEventos;
import br.edu.cesar.bloodell.requisicao.negocio.aplicacao.RequisicaoService;
import br.edu.cesar.bloodell.requisicao.dados.orm.ItemRequisicao;
import br.edu.cesar.bloodell.requisicao.dados.orm.Requisicao;
import br.edu.cesar.bloodell.requisicao.negocio.dominio.StatusRequisicao;
import br.edu.cesar.bloodell.requisicao.dados.RequisicaoRepositoryJpa;
import br.edu.cesar.bloodell.suporte.dados.UnidadeRepositoryJpa;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AlocacaoService {

    private final AcessoUnidade acesso;

    private static final Logger LOG = LoggerFactory.getLogger(AlocacaoService.class);

    private final RequisicaoRepositoryJpa requisicoes;
    private final RequisicaoService requisicaoService;
    private final BolsaRepositoryJpa bolsas;
    private final UnidadeRepositoryJpa unidades;
    private final PoliticaDeAlocacao politica;
    private final SincronizadorDeEstoque sincronizador;
    private final RegistradorDeEventos registrador;

    public AlocacaoService(RequisicaoRepositoryJpa requisicoes,
                           RequisicaoService requisicaoService,
                           BolsaRepositoryJpa bolsas,
                           UnidadeRepositoryJpa unidades,
                           PoliticaDeAlocacao politica,
                           SincronizadorDeEstoque sincronizador,
                           RegistradorDeEventos registrador, AcessoUnidade acesso) {
        this.acesso = acesso;
        this.requisicoes = requisicoes;
        this.requisicaoService = requisicaoService;
        this.bolsas = bolsas;
        this.unidades = unidades;
        this.politica = politica;
        this.sincronizador = sincronizador;
        this.registrador = registrador;
    }

    @Transactional
    public ResultadoAlocacaoResposta processar(Long requisicaoId) {
        return processar(requisicaoId, LocalDate.now());
    }

    /**
     * Executa a alocação contra uma data de referência explícita. A sobrecarga é
     * usada por cenários determinísticos; a API pública segue delegando para hoje.
     */
    @Transactional
    public ResultadoAlocacaoResposta processar(Long requisicaoId, LocalDate dataAtual) {
        if (dataAtual == null) {
            throw new IllegalArgumentException("Data atual é obrigatória para processar a alocação.");
        }
        Requisicao requisicao = requisicaoService.buscarEntidade(requisicaoId);
        DiarioDaDecisao diario = new DiarioDaDecisao();

        if (requisicao.getStatus() != StatusRequisicao.NA_FILA) {
            throw new RegraDeNegocioException("A requisicao " + requisicao.getCodigo()
                    + " esta em " + requisicao.getStatus() + " e nao pode ser processada agora.");
        }

        var fila = requisicaoService.montarFilaAPartirDoBanco();
        var proxima = fila.espiar();
        diario.anotar("fila",
                "Fila da AED-U1 montada com " + fila.tamanho() + " requisicao(oes) aguardando. "
                        + "Proxima por prioridade e chegada: "
                        + (proxima == null ? "nenhuma" : proxima.getCodigo()),
                requisicao.getCodigo().equals(proxima == null ? null : proxima.getCodigo())
                        ? "esta requisicao e a proxima da fila"
                        : "processamento fora da ordem da fila (permitido, mas registrado)");

        requisicao.mudarPara(StatusRequisicao.EM_PROCESSAMENTO);

        var hemocentros = unidades.listarHemocentros();
        if (hemocentros.isEmpty()) {
            throw new RegraDeNegocioException("Nao ha hemocentro cadastrado para atender a requisicao.");
        }
        Long hemocentroId = hemocentros.get(0).getId();
        // Preserva a escolha de origem existente, mas nunca consome estoque sem vinculo.
        acesso.exigir(hemocentroId);
        diario.anotar("origem",
                "Hemocentro de origem: " + hemocentros.get(0).getNome(),
                "escolha simples da U1 -- roteirizacao geografica existe, mas ainda nao seleciona a origem da alocacao");

        ListaEstoque estoque = montarListaDeEstoque(hemocentroId);

        LocalDate hoje = dataAtual;
        List<BolsaAlocadaResposta> alocadas = new ArrayList<>();
        int solicitado = 0;

        for (ItemRequisicao item : requisicao.getItens()) {
            solicitado += item.getQuantidade();
            String tipoPedido = item.getTipoSolicitado().formatado();
            String componente = item.getComponente().name();
            Alocacao alocacao = new Alocacao(
                    UUID.nameUUIDFromBytes(("requisicao-" + requisicao.getId() + "-item-" + item.getId()).getBytes()),
                    StatusRequisicao.NA_FILA,
                    new CriterioElegibilidade(
                            tipoDe(item.getTipoSolicitado().formatado()),
                            new br.edu.cesar.bloodell.alocacao.negocio.dominio.TipoComponente(componente),
                            item.faltando()));

            while (!item.totalmenteAtendido()) {
                BolsaAed candidata = politica.escolher(estoque, tipoPedido, componente, diario, hoje);
                if (candidata == null) {
                    break;
                }

                Bolsa bolsa = bolsas.findByCodigo(candidata.getCodigo())
                        .orElseThrow(() -> new ConflitoException(
                                "A bolsa " + candidata.getCodigo() + " saiu do estoque durante o processamento."));

                if (!bolsa.podeSerAlocada(hoje)) {
                    diario.anotar("validade",
                            "Bolsa " + bolsa.getCodigo() + " descartada da selecao (status "
                                    + bolsa.getStatus() + ", validade " + bolsa.getDataValidade() + ")",
                            "bolsa ignorada");
                    estoque.removerPorCodigo(bolsa.getCodigo());
                    continue;
                }

                alocacao.reservar(new BolsaParaAlocacao(
                        UUID.nameUUIDFromBytes(("bolsa-" + bolsa.getId()).getBytes()),
                        bolsa.getStatus(), bolsa.getDataValidade(),
                        tipoDe(bolsa.getTipoSanguineo().formatado()),
                        new br.edu.cesar.bloodell.alocacao.negocio.dominio.TipoComponente(bolsa.getComponente().name())), hoje);

                acesso.exigirRecurso(bolsa);
                EstadoBolsa anterior = bolsa.getStatus();
                bolsa.reservarPara(hoje);
                registrador.registrar(bolsa, anterior, bolsa.getStatus(), requisicao.getId(),
                        "Reservada para a requisicao " + requisicao.getCodigo());

                bolsa.confirmarAlocacao();
                registrador.registrar(bolsa, EstadoBolsa.RESERVADA, bolsa.getStatus(), requisicao.getId(),
                        "Alocada pela politica " + politica.nome());

                sincronizador.registrarSaida(bolsa);
                item.registrarAlocacao(1);
                estoque.removerPorCodigo(bolsa.getCodigo());

                alocadas.add(new BolsaAlocadaResposta(bolsa.getId(), bolsa.getCodigo(),
                        bolsa.getTipoSanguineo().formatado(), bolsa.getComponente().name(),
                        bolsa.getDataValidade().toString(), bolsa.getSequenciaEntrada()));
            }

            if (!alocacao.itens().isEmpty()) {
                alocacao.confirmar();
            }
        }

        if (alocadas.isEmpty()) {
            requisicao.mudarPara(StatusRequisicao.REJEITADA);
            requisicao.mudarPara(StatusRequisicao.NA_FILA);
            requisicoes.save(requisicao);
            LOG.info("Requisicao {} sem bolsa elegivel; devolvida a fila.", requisicao.getCodigo());
            throw new ConflitoException("Nao ha bolsa disponivel compativel com a requisicao "
                    + requisicao.getCodigo() + " neste momento. O pedido continua na fila.");
        }

        requisicao.mudarPara(StatusRequisicao.ALOCADA);
        requisicoes.save(requisicao);

        int quantidadeAlocada = alocadas.size();
        LOG.info("Requisicao {} alocada com {} bolsa(s) pela politica {}.",
                requisicao.getCodigo(), quantidadeAlocada, politica.nome());

        return new ResultadoAlocacaoResposta(
                requisicao.getId(),
                requisicao.getCodigo(),
                requisicao.getStatus().name(),
                politica.nome(),
                politica.aviso(),
                solicitado,
                quantidadeAlocada,
                alocadas,
                diario.getPassos().stream()
                        .map(passo -> new PassoDaDecisao(passo.ordem(), passo.etapa(), passo.detalhe(), passo.resultado()))
                        .toList());
    }

    private ListaEstoque montarListaDeEstoque(Long unidadeId) {
        ListaEstoque lista = new ListaEstoque();
        for (Bolsa bolsa : bolsas.listarPorUnidadeNaOrdemDeChegada(unidadeId)) {
            lista.inserir(new BolsaAed(
                    bolsa.getCodigo(),
                    bolsa.getTipoSanguineo().formatado(),
                    bolsa.getComponente().name(),
                    bolsa.getDataValidade().toString(),
                    bolsa.getSequenciaEntrada(),
                    bolsa.getStatus().name()));
        }
        return lista;
    }

    private br.edu.cesar.bloodell.alocacao.negocio.dominio.TipoSanguineo tipoDe(String compacto) {
        String texto = compacto.trim();
        return new br.edu.cesar.bloodell.alocacao.negocio.dominio.TipoSanguineo(
                texto.substring(0, texto.length() - 1), texto.substring(texto.length() - 1));
    }
}
