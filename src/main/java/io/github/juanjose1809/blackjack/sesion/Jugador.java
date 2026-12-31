package io.github.juanjose1809.blackjack.sesion;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.Instant;

@Entity
class Jugador {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	Long id;

	String apodo;
	boolean aceptaDinero;
	Instant creadoEn = Instant.now();

	protected Jugador() {
	}

	Jugador(String apodo, boolean aceptaDinero) {
		this.apodo = apodo;
		this.aceptaDinero = aceptaDinero;
	}
}
