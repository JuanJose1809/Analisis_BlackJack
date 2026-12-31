package io.github.juanjose1809.blackjack.motor;

import java.util.HashMap;
import java.util.Map;

/**
 * Calcula cómo puede terminar el crupier. Pide hasta llegar a 17 y ahí se queda, también con 17 suave.
 *
 * <p>Es recursivo: "¿cómo termina con 12?" se responde con "¿cómo termina con 13, 14, 15...?".
 */
public class Crupier {

	/** Lo que identifica un cálculo: las mismas cartas en el zapato y el mismo puntaje dan el mismo resultado. */
	private record Situacion(long zapato, Puntaje puntaje) {
	}

	private final boolean revisa;

	// Memoización: resultados ya calculados, para no repetirlos.
	private final Map<Situacion, ResultadosCrupier> guardados = new HashMap<>();
	private final Map<Situacion, ResultadosCrupier> iniciales = new HashMap<>();

	/**
	 * @param revisa si mira su carta tapada antes de que juegues. En la mesa de Rushbet es false. Si es true, cuando
	 * te toca jugar ya se sabe que no tiene blackjack.
	 */
	public Crupier(boolean revisa) {
		this.revisa = revisa;
	}

	/**
	 * @param zapato las cartas que quedan, ya sin la visible. Al terminar queda igual que al empezar.
	 * @param visible la carta que muestra el crupier, de 1 a 10
	 */
	public ResultadosCrupier resultados(Zapato zapato, int visible) {
		Situacion situacion = new Situacion(zapato.clave(), Puntaje.de(visible));
		ResultadosCrupier guardado = iniciales.get(situacion);
		if (guardado != null) {
			return guardado;
		}
		// La carta tapada que le daría blackjack: un 10 si muestra as, un as si muestra 10. Con las demás no hay.
		int completa = visible == 1 ? 10 : visible == 10 ? 1 : 0;
		// Si revisó, esa carta tapada es imposible y las otras se reparten el 100%.
		double posibles = revisa && completa != 0 ? 1 - zapato.probabilidad(completa) : 1;

		ResultadosCrupier suma = ResultadosCrupier.NINGUNO;
		for (int valor = 1; valor <= 10; valor++) {
			if (zapato.cuantasQuedan(valor) == 0 || (revisa && valor == completa)) {
				continue;
			}
			double p = zapato.probabilidad(valor) / posibles;
			if (valor == completa) {
				suma = suma.mas(ResultadosCrupier.BLACKJACK, p);
				continue;
			}
			zapato.descontar(valor);
			suma = suma.mas(seguir(zapato, situacion.puntaje().mas(valor)), p);
			zapato.devolver(valor);
		}
		iniciales.put(situacion, suma);
		return suma;
	}

	/** La parte recursiva: el crupier ya tiene dos cartas o más. */
	private ResultadosCrupier seguir(Zapato zapato, Puntaje puntaje) {
		// Caso base: con 17 o más se queda, y si pasó de 21 perdió.
		if (puntaje.total() >= 17) {
			return ResultadosCrupier.seguro(puntaje.total());
		}
		Situacion situacion = new Situacion(zapato.clave(), puntaje);
		ResultadosCrupier guardado = guardados.get(situacion);
		if (guardado != null) {
			return guardado;
		}
		// Caso recursivo: prueba cada carta posible, sigue desde ahí y devuelve la carta.
		ResultadosCrupier suma = ResultadosCrupier.NINGUNO;
		for (int valor = 1; valor <= 10; valor++) {
			if (zapato.cuantasQuedan(valor) == 0) {
				continue;
			}
			double p = zapato.probabilidad(valor);
			zapato.descontar(valor);
			suma = suma.mas(seguir(zapato, puntaje.mas(valor)), p);
			zapato.devolver(valor);
		}
		guardados.put(situacion, suma);
		return suma;
	}
}
