package io.github.juanjose1809.blackjack.sesion;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import java.math.BigDecimal;

@Entity
class Mano {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	Long id;

	@ManyToOne
	Ronda ronda;

	@ManyToOne
	Participante participante;

	@ManyToOne
	@JoinColumn(name = "dividida_de")
	Mano divididaDe;

	/** Apuesta original. Si se dobló, el total es el doble. */
	BigDecimal apuesta;
	BigDecimal resultado;

	protected Mano() {
	}

	Mano(Ronda ronda, Participante participante, Mano divididaDe, BigDecimal apuesta) {
		this.ronda = ronda;
		this.participante = participante;
		this.divididaDe = divididaDe;
		this.apuesta = apuesta;
	}
}
