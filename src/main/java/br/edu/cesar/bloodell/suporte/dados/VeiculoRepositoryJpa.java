package br.edu.cesar.bloodell.suporte.dados;

import br.edu.cesar.bloodell.suporte.negocio.dominio.StatusVeiculo;
import br.edu.cesar.bloodell.suporte.dados.orm.Veiculo;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VeiculoRepositoryJpa extends JpaRepository<Veiculo, Long> {

    Optional<Veiculo> findByPlaca(String placa);

    List<Veiculo> findByStatusOrderByPlaca(StatusVeiculo status);

    List<Veiculo> findAllByOrderByPlaca();
}
