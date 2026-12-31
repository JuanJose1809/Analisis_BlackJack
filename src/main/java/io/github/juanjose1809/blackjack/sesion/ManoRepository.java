package io.github.juanjose1809.blackjack.sesion;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface ManoRepository extends JpaRepository<Mano, Long> {

	/** Lo jugado por alguien en una sesión. Los montos van vacíos si no registra dinero. */
	interface Cuenta {

		long getParticipante();

		int getManos();

		BigDecimal getApostado();

		BigDecimal getNeto();
	}

	List<Mano> findByRondaOrderById(Ronda ronda);

	List<Mano> findByParticipanteAndRondaTerminadaEnIsNotNullOrderById(Participante participante);

	@Query("""
			select m.participante.id as participante, count(m) as manos, sum(m.resultado) as neto,
			  sum(case when exists (select 1 from Decision d where d.mano = m and d.jugada = DOBLAR)
			    then m.apuesta * 2 else m.apuesta end) as apostado
			from Mano m where m.participante.sesion in :sesiones and m.ronda.terminadaEn is not null
			group by m.participante.id""")
	List<Cuenta> cuentas(Collection<Sesion> sesiones);
}
