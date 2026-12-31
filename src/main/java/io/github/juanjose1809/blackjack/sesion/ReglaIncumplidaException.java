package io.github.juanjose1809.blackjack.sesion;

/** El mensaje se le muestra a la persona tal cual. */
public class ReglaIncumplidaException extends RuntimeException {

	public ReglaIncumplidaException(String mensaje) {
		super(mensaje);
	}
}
