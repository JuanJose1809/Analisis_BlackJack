package io.github.juanjose1809.blackjack.sesion;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface ParticipanteRepository extends JpaRepository<Participante, Long> {

	List<Participante> findBySesionOrderById(Sesion sesion);

	Optional<Participante> findFirstByJugadorApodo(String apodo);
}
