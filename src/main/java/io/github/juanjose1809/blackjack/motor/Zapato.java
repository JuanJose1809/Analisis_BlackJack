package io.github.juanjose1809.blackjack.motor;

/** El zapato: guarda cuántas cartas quedan de cada valor. 1 es el as y 10 junta 10, J, Q y K. */
public class Zapato {

	// Posición 0 = as, posición 1 = el 2, ... posición 9 = 10, J, Q y K.
	private int[] values;

	// Cuántos mazos tenía al empezar: sirve para no devolver cartas de más.
	private int mazos;

	public Zapato(int mazos) {
		if (mazos < 1) {
			throw new IllegalArgumentException("Debe haber al menos 1 mazo");
		}

		this.mazos = mazos;
		values = new int[10];

		// 4 cartas de cada valor por mazo.
		for (int i = 0; i < values.length; i++) {
			values[i] = mazos * 4;
		}

		// El último grupo junta 10, J, Q y K: 16 por mazo.
		values[9] = 16 * mazos;
	}

	public int cuantasQuedan(int valor) {
		if (valor < 1 || valor > 10) {
			throw new IllegalArgumentException("El valor debe estar entre 1 y 10");
		}
		return values[valor - 1];
	}

	public int total() {
		int suma = 0;
		for (int i = 0; i < values.length; i++) {
			suma += values[i];
		}
		return suma;
	}

	/** Saca una carta. Primero revisa y después resta: si hay error, el zapato queda igual. */
	public void descontar(int valor) {
		if (cuantasQuedan(valor) == 0) {
			throw new IllegalStateException("Ya no quedan cartas de valor " + valor);
		}
		values[valor - 1]--;
	}

	/** Regresa una carta: es lo contrario de descontar. */
	public void devolver(int valor) {
		int maximo = (valor == 10 ? 16 : 4) * mazos;
		if (cuantasQuedan(valor) >= maximo) {
			throw new IllegalStateException("Ya están todas las cartas de valor " + valor);
		}
		values[valor - 1]++;
	}

	/** Probabilidad de que la próxima carta tenga ese valor: las que quedan de ese valor / las que quedan en total. */
	public double probabilidad(int valor) {
		int total = total();
		if (total == 0) {
			throw new IllegalStateException("El zapato está vacío");
		}
		// (double) evita la división entera, que botaría los decimales.
		return (double) cuantasQuedan(valor) / total;
	}

	/**
	 * Resume las 10 cantidades en un solo número. Dos zapatos con las mismas cartas dan la misma clave, y así
	 * se puede guardar y reutilizar un resultado ya calculado.
	 */
	long clave() {
		if (mazos > 15) {
			throw new IllegalStateException("El cálculo admite hasta 15 mazos");
		}
		// Con 15 mazos hay máximo 60 cartas de cada valor y 240 de valor 10: caben en 61 y 241 posibilidades.
		long clave = values[9];
		for (int i = 0; i < 9; i++) {
			clave = clave * 61 + values[i];
		}
		return clave;
	}
}
