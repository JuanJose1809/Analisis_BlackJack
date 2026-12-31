package io.github.juanjose1809.blackjack.sesion;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface JugadorRepository extends JpaRepository<Jugador, Long> {

	Optional<Jugador> findByApodoIgnoreCase(String apodo);

	List<Jugador> findAllByOrderByApodo();
}
