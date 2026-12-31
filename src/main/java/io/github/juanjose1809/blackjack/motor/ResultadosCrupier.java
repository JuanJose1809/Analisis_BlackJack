package io.github.juanjose1809.blackjack.motor;

/**
 * Con qué probabilidad termina el crupier en cada resultado. Las siete suman 1.
 *
 * @param blackjack 21 con sus dos primeras cartas. Va aparte porque le gana a un 21 normal.
 */
public record ResultadosCrupier(double con17, double con18, double con19, double con20, double con21, double sePasa,
		double blackjack) {

	static final ResultadosCrupier NINGUNO = new ResultadosCrupier(0, 0, 0, 0, 0, 0, 0);
	static final ResultadosCrupier BLACKJACK = new ResultadosCrupier(0, 0, 0, 0, 0, 0, 1);

	/** El resultado de una mano que ya terminó: ese caso tiene probabilidad 1 y los demás 0. */
	static ResultadosCrupier seguro(int total) {
		return new ResultadosCrupier(total == 17 ? 1 : 0, total == 18 ? 1 : 0, total == 19 ? 1 : 0, total == 20 ? 1 : 0,
				total == 21 ? 1 : 0, total > 21 ? 1 : 0, 0);
	}

	/** Suma otro resultado, multiplicado por la probabilidad de llegar a él. */
	ResultadosCrupier mas(ResultadosCrupier otro, double p) {
		return new ResultadosCrupier(con17 + p * otro.con17, con18 + p * otro.con18, con19 + p * otro.con19,
				con20 + p * otro.con20, con21 + p * otro.con21, sePasa + p * otro.sePasa, blackjack + p * otro.blackjack);
	}

	/** Probabilidad de que termine en ese total, de 17 a 21. */
	public double con(int total) {
		return switch (total) {
			case 17 -> con17;
			case 18 -> con18;
			case 19 -> con19;
			case 20 -> con20;
			case 21 -> con21;
			default -> 0;
		};
	}

	public double suma() {
		return con17 + con18 + con19 + con20 + con21 + sePasa + blackjack;
	}
}
