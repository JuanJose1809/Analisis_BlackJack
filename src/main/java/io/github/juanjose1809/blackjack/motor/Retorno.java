package io.github.juanjose1809.blackjack.motor;

import java.util.List;
import java.util.stream.IntStream;

/** Cuánto se gana o se pierde en promedio por mano, jugando siempre lo mejor, con las cartas que quedan. */
public final class Retorno {

	private static final double PAGO_BLACKJACK = 1.5;

	private Retorno() {
	}

	/**
	 * Recorre todas las formas de repartir tus dos cartas y la visible, y suma su VE por su probabilidad. Solo sirve
	 * para mesas donde el crupier no revisa. El retorno publicado por la mesa es 1 más este valor.
	 */
	public static double ventaja(int mazos, List<Integer> yaSalieron) {
		// Cada carta visible se calcula aparte, en paralelo y con su propio zapato, porque el cálculo lo modifica.
		return IntStream.rangeClosed(1, 10).parallel().mapToDouble(visible -> {
			Zapato zapato = new Zapato(mazos);
			yaSalieron.forEach(zapato::descontar);
			return conVisible(zapato, visible);
		}).sum();
	}

	private static double conVisible(Zapato zapato, int visible) {
		if (zapato.cuantasQuedan(visible) == 0) {
			return 0;
		}
		Calculador calculador = new Calculador(false);
		double suma = 0;
		double pVisible = zapato.probabilidad(visible);
		zapato.descontar(visible);
		for (int a = 1; a <= 10; a++) {
			if (zapato.cuantasQuedan(a) == 0) {
				continue;
			}
			double pA = zapato.probabilidad(a);
			zapato.descontar(a);
			for (int b = a; b <= 10; b++) {
				if (zapato.cuantasQuedan(b) == 0) {
					continue;
				}
				// a y b distintas pueden llegar en dos órdenes: 5 y 6, o 6 y 5.
				double p = pVisible * pA * zapato.probabilidad(b) * (a == b ? 1 : 2);
				zapato.descontar(b);
				suma += p * mano(calculador, zapato, a, b, visible);
				zapato.devolver(b);
			}
			zapato.devolver(a);
		}
		return suma;
	}

	private static double mano(Calculador calculador, Zapato zapato, int a, int b, int visible) {
		if (a == 1 && b == 10) {
			// Tu blackjack paga 3:2, salvo que el crupier también tenga: ahí es empate.
			int completa = visible == 1 ? 10 : visible == 10 ? 1 : 0;
			return PAGO_BLACKJACK * (completa == 0 ? 1 : 1 - zapato.probabilidad(completa));
		}
		return calculador.analizar(zapato, List.of(a, b), visible, false).values().stream()
				.mapToDouble(Double::doubleValue).max().orElseThrow();
	}
}
