package br.edu.cesar.bloodell.rastreabilidade.negocio.aplicacao;

import br.edu.cesar.bloodell.doacaoebolsa.dados.orm.Bolsa;
import br.edu.cesar.bloodell.doacaoebolsa.negocio.dominio.EstadoBolsa;
import br.edu.cesar.bloodell.rastreabilidade.dados.orm.EventoRastreabilidade;
import br.edu.cesar.bloodell.rastreabilidade.dados.EventoRastreabilidadeRepositoryJpa;
import org.springframework.stereotype.Component;

@Component
public class RegistradorDeEventos {

    private final EventoRastreabilidadeRepositoryJpa eventos;

    public RegistradorDeEventos(EventoRastreabilidadeRepositoryJpa eventos) {
        this.eventos = eventos;
    }

    public EventoRastreabilidade registrar(Bolsa bolsa, EstadoBolsa anterior, EstadoBolsa novo,
                                           Long requisicaoId, String descricao) {
        return eventos.save(new EventoRastreabilidade(bolsa, anterior, novo, requisicaoId, descricao));
    }
}
