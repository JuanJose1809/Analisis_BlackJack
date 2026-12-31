package io.github.juanjose1809.blackjack.sesion;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

interface CartaRepository extends JpaRepository<Carta, Long> {

	List<Carta> findByZapatoOrderByOrden(Zapato zapato);

	long countByZapatoSesion(Sesion sesion);

	List<Carta> findByManoOrderByOrden(Mano mano);
}
