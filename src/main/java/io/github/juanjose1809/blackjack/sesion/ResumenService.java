package io.github.juanjose1809.blackjack.sesion;

import io.github.juanjose1809.blackjack.mesa.ReglasMesa;
import io.github.juanjose1809.blackjack.sesion.Resumen.Punto;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ResumenService {

	private final SesionRepository sesiones;
	private final ParticipanteRepository participantes;
	private final ManoRepository manos;
	private final DecisionRepository decisiones;

	ResumenService(SesionRepository sesiones, ParticipanteRepository participantes, ManoRepository manos,
			DecisionRepository decisiones) {
		this.sesiones = sesiones;
		this.participantes = participantes;
		this.manos = manos;
		this.decisiones = decisiones;
	}

	public List<Resumen> resumir(long sesionId) {
		Sesion sesion = sesiones.findById(sesionId).orElseThrow(() -> new ReglaIncumplidaException("Esa sesión no existe."));
		return participantes.findBySesionOrderById(sesion).stream()
				.filter(p -> p.jugador.aceptaDinero)
				.map(p -> {
					List<Mano> suyas = manos.findByParticipanteAndRondaTerminadaEnIsNotNullOrderById(p);
					return resumir(p.jugador.apodo, suyas, decisiones.findByManoIn(suyas));
				})
				.toList();
	}

	static Resumen resumir(String apodo, List<Mano> jugadas, List<Decision> decisiones) {
		// Al dividir hay dos manos en la misma ronda: cuentan juntas.
		Map<Long, List<Mano>> porRonda = new LinkedHashMap<>();
		jugadas.forEach(m -> porRonda.computeIfAbsent(m.ronda.id, id -> new ArrayList<>()).add(m));

		BigDecimal apostado = BigDecimal.ZERO;
		BigDecimal cuadrados = BigDecimal.ZERO;
		BigDecimal neto = BigDecimal.ZERO;
		BigDecimal costo = BigDecimal.ZERO;
		BigDecimal apuestaAnterior = null;
		boolean perdio = false;
		int trasPerder = 0;
		int subio = 0;
		List<Punto> puntos = new ArrayList<>();
		for (List<Mano> ronda : porRonda.values()) {
			BigDecimal apuesta = ronda.getFirst().apuesta;
			BigDecimal resultado = ronda.stream().map(m -> m.resultado).reduce(BigDecimal.ZERO, BigDecimal::add);
			if (perdio) {
				trasPerder++;
				subio += apuesta.compareTo(apuestaAnterior) > 0 ? 1 : 0;
			}
			apostado = apostado.add(apuesta);
			cuadrados = cuadrados.add(apuesta.multiply(apuesta));
			neto = neto.add(resultado);
			costo = costo.add(decisiones.stream().filter(d -> ronda.contains(d.mano) && d.costo() != null).map(Decision::costo)
					.reduce(BigDecimal.ZERO, BigDecimal::add));
			puntos.add(new Punto(puntos.size() + 1, neto, esperado(apostado).subtract(costo)));
			perdio = resultado.signum() < 0;
			apuestaAnterior = apuesta;
		}
		BigDecimal margen = BigDecimal.valueOf(2 * Math.sqrt(cuadrados.multiply(Kelly.VARIANZA).doubleValue()))
				.setScale(0, RoundingMode.HALF_UP);
		int errores = (int) decisiones.stream().filter(d -> d.jugadaOptima != null && d.jugada != d.jugadaOptima).count();
		return new Resumen(apodo, porRonda.size(), manosPorHora(porRonda), apostado, neto, errores, costo,
				esperado(apostado).subtract(costo), margen, trasPerder, subio, puntos);
	}

	private static BigDecimal esperado(BigDecimal apostado) {
		return apostado.multiply(ReglasMesa.VENTAJA_CASA).negate().setScale(0, RoundingMode.HALF_UP);
	}

	private static Integer manosPorHora(Map<Long, List<Mano>> porRonda) {
		if (porRonda.size() < 2) {
			return null;
		}
		List<Ronda> rondas = porRonda.values().stream().map(m -> m.getFirst().ronda).toList();
		long segundos = Duration.between(rondas.getFirst().iniciadaEn, rondas.getLast().terminadaEn).toSeconds();
		return segundos < 300 ? null : (int) Math.round(rondas.size() * 3600.0 / segundos);
	}
}
