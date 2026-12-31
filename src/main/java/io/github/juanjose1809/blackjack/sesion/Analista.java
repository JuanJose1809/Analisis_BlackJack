package io.github.juanjose1809.blackjack.sesion;

import io.github.juanjose1809.blackjack.mesa.Jugada;
import io.github.juanjose1809.blackjack.mesa.TablaBasica;
import io.github.juanjose1809.blackjack.motor.Calculador;
import io.github.juanjose1809.blackjack.motor.Retorno;
import io.github.juanjose1809.blackjack.motor.Zapato;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Traduce las cartas guardadas a lo que entiende el paquete motor. */
final class Analista {

	/** En la mesa de Rushbet el crupier no mira su carta tapada antes de que juegues. */
	private static final boolean CRUPIER_REVISA = false;

	private Analista() {
	}

	/** El valor de la carta para el motor: el as es 1; J, Q y K son 10. */
	static int valor(Carta carta) {
		String valor = TablaBasica.valor(carta.figura);
		return valor.equals("A") ? 1 : Integer.parseInt(valor);
	}

	/** El mínimo de mazos que explica lo que ya salió. Nunca baja de los configurados. */
	static int mazosMinimos(int configurados, List<Carta> delZapato) {
		int minimo = configurados;
		Map<String, Long> exactas = delZapato.stream().filter(c -> c.palo != null)
				.collect(Collectors.groupingBy(c -> c.figura + c.palo, Collectors.counting()));
		for (long veces : exactas.values()) {
			minimo = Math.max(minimo, (int) veces);
		}
		Map<Integer, Long> porValor = delZapato.stream().collect(Collectors.groupingBy(Analista::valor, Collectors.counting()));
		for (Map.Entry<Integer, Long> e : porValor.entrySet()) {
			int porMazo = e.getKey() == 10 ? 16 : 4;
			minimo = Math.max(minimo, Math.ceilDiv(e.getValue().intValue(), porMazo));
		}
		return minimo;
	}

	/** VE de cada jugada permitida. {@code vistas} son todas las cartas que ya salieron de este zapato. */
	static Map<Jugada, Double> analizar(int mazos, List<Carta> vistas, List<Carta> mano, Carta crupier, boolean dividida) {
		Zapato zapato = new Zapato(mazosMinimos(mazos, vistas));
		vistas.forEach(c -> zapato.descontar(valor(c)));
		Map<Jugada, Double> opciones = new EnumMap<>(Jugada.class);
		new Calculador(CRUPIER_REVISA).analizar(zapato, mano.stream().map(Analista::valor).toList(), valor(crupier), dividida)
				.forEach((accion, ve) -> opciones.put(Jugada.valueOf(accion.name()), ve));
		return opciones;
	}

	static Jugada mejor(Map<Jugada, Double> opciones) {
		return opciones.entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow().getKey();
	}

	/** Ventaja del jugador en la próxima ronda, como fracción. Lo normal es que sea negativa. */
	static double ventaja(int mazos, List<Carta> vistas) {
		return Retorno.ventaja(mazosMinimos(mazos, vistas), vistas.stream().map(Analista::valor).toList());
	}
}
