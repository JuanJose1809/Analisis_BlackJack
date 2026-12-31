package io.github.juanjose1809.blackjack.motor;

/**
 * Cuánto vale una mano.
 *
 * @param total la suma de las cartas
 * @param suave true si hay un as que está valiendo 11. Ese as puede bajar a 1, así que una carta más no te pasa.
 */
public record Puntaje(int total, boolean suave) {

	/** Una mano sin cartas. */
	public static final Puntaje VACIO = new Puntaje(0, false);

	/** Suma los valores de varias cartas, una por una. */
	public static Puntaje de(int... valores) {
		Puntaje puntaje = VACIO;
		for (int valor : valores) {
			puntaje = puntaje.mas(valor);
		}
		return puntaje;
	}

	/** El puntaje después de recibir una carta más. No cambia este: crea uno nuevo. */
	public Puntaje mas(int valor) {
		int nuevo = total + valor;
		// Un as entra valiendo 1. Si subirlo a 11 no pasa de 21, conviene.
		if (valor == 1 && nuevo + 10 <= 21) {
			return new Puntaje(nuevo + 10, true);
		}
		// Se pasaría, pero hay un as en 11: baja a 1.
		if (nuevo > 21 && suave) {
			return new Puntaje(nuevo - 10, false);
		}
		return new Puntaje(nuevo, suave);
	}

	public boolean sePaso() {
		return total > 21;
	}
}
