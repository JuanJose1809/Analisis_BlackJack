package io.github.juanjose1809.blackjack.sesion;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.math.BigDecimal;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
class Sesion {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	Long id;

	@Enumerated(EnumType.STRING)
	Modo modo;

	@JdbcTypeCode(SqlTypes.SMALLINT)
	int mazos;

	BigDecimal apuestaMinima;
	Instant iniciadaEn = Instant.now();
	Instant terminadaEn;

	protected Sesion() {
	}

	Sesion(Modo modo, int mazos, BigDecimal apuestaMinima) {
		this.modo = modo;
		this.mazos = mazos;
		this.apuestaMinima = apuestaMinima;
	}
}
