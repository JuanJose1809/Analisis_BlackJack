package io.github.juanjose1809.blackjack.sesion;

import io.github.juanjose1809.blackjack.mesa.TablaBasica;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Cuántas veces ha salido cada carta de un zapato. Basta con contarlas: no hay que leerlas una por una de la base. */
class CartasVistas {

	/** El palo puede ser null: es opcional. */
	private record Exacta(String figura, Palo palo) {
	}

	private final Map<Exacta, Integer> veces = new HashMap<>();
	private int total;

	void sumar(String figura, Palo palo, int cuantas) {
		veces.merge(new Exacta(figura, palo), cuantas, Integer::sum);
		total += cuantas;
	}

	int total() {
		return total;
	}

	/** El valor de cada carta para el motor, repetido tantas veces como salió. */
	List<Integer> valores() {
		List<Integer> valores = new ArrayList<>();
		veces.forEach((carta, cuantas) -> {
			for (int i = 0; i < cuantas; i++) {
				valores.add(valor(carta.figura));
			}
		});
		return valores;
	}

	/** El mínimo de mazos que explica lo que ya salió. Nunca baja de los configurados. */
	int mazosMinimos(int configurados) {
		int minimo = configurados;
		int[] porValor = new int[11];
		for (Map.Entry<Exacta, Integer> e : veces.entrySet()) {
			if (e.getKey().palo != null) {
				minimo = Math.max(minimo, e.getValue());
			}
			porValor[valor(e.getKey().figura)] += e.getValue();
		}
		for (int valor = 1; valor <= 10; valor++) {
			minimo = Math.max(minimo, Math.ceilDiv(porValor[valor], valor == 10 ? 16 : 4));
		}
		return minimo;
	}

	/** El as es 1; J, Q y K son 10. */
	static int valor(String figura) {
		String valor = TablaBasica.valor(figura);
		return valor.equals("A") ? 1 : Integer.parseInt(valor);
	}
}
