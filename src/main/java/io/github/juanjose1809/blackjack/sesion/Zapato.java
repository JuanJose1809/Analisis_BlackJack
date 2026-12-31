package io.github.juanjose1809.blackjack.sesion;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
class Zapato {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	Long id;

	@ManyToOne
	Sesion sesion;

	@JdbcTypeCode(SqlTypes.SMALLINT)
	int numero;

	boolean incompleto;

	@JdbcTypeCode(SqlTypes.SMALLINT)
	Integer cartasJugadas;

	protected Zapato() {
	}

	Zapato(Sesion sesion, int numero, boolean incompleto) {
		this.sesion = sesion;
		this.numero = numero;
		this.incompleto = incompleto;
	}
}
