package io.github.juanjose1809.blackjack.sesion;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface ParticipanteRepository extends JpaRepository<Participante, Long> {

	@Query("select p from Participante p join fetch p.jugador where p.sesion in :sesiones order by p.id")
	List<Participante> deSesiones(Collection<Sesion> sesiones);

	@EntityGraph(attributePaths = "jugador")
	List<Participante> findBySesionOrderById(Sesion sesion);

	Optional<Participante> findFirstByJugadorApodo(String apodo);
}
