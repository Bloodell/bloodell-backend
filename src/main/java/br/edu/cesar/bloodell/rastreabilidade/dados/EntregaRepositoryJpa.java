package br.edu.cesar.bloodell.rastreabilidade.dados;

import br.edu.cesar.bloodell.rastreabilidade.dados.orm.Entrega;
import br.edu.cesar.bloodell.rastreabilidade.negocio.dominio.StatusEntrega;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EntregaRepositoryJpa extends JpaRepository<Entrega, Long> {

    List<Entrega> findByStatusOrderByIdDesc(StatusEntrega status);

    boolean existsByRequisicaoIdAndStatusIn(Long requisicaoId, List<StatusEntrega> status);
}
