package io.github.juanjose1809.blackjack.sesion;

import io.github.juanjose1809.blackjack.mesa.Jugada;
import io.github.juanjose1809.blackjack.mesa.ReglasMesa;
import io.github.juanjose1809.blackjack.mesa.TablaBasica;
import io.github.juanjose1809.blackjack.motor.Calculador;
import io.github.juanjose1809.blackjack.motor.Puntaje;
import io.github.juanjose1809.blackjack.sesion.Vistas.CalculoVista;
import io.github.juanjose1809.blackjack.sesion.Vistas.CartaVista;
import io.github.juanjose1809.blackjack.sesion.Vistas.CobrarVista;
import io.github.juanjose1809.blackjack.sesion.Vistas.DecisionVista;
import io.github.juanjose1809.blackjack.sesion.Vistas.JugadorVista;
import io.github.juanjose1809.blackjack.sesion.Vistas.ManoVista;
import io.github.juanjose1809.blackjack.sesion.Vistas.MesaVista;
import io.github.juanjose1809.blackjack.sesion.Vistas.OpcionVista;
import io.github.juanjose1809.blackjack.sesion.Vistas.ParticipanteVista;
import io.github.juanjose1809.blackjack.sesion.Vistas.RondaVista;
import io.github.juanjose1809.blackjack.sesion.Vistas.SesionVista;
import io.github.juanjose1809.blackjack.sesion.Vistas.TablaVista;
import io.github.juanjose1809.blackjack.sesion.Vistas.VentajaVista;
import io.github.juanjose1809.blackjack.sesion.Vistas.ZapatoVista;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class SesionService {

	private static final BigDecimal PAGO_BLACKJACK = new BigDecimal("1.5");
	/** Hasta ahí llega el motor. */
	private static final int MAZOS_MAXIMOS = 15;
	private static final BigDecimal DOS = BigDecimal.valueOf(2);
	private static final BigDecimal SALDO_DEMO = BigDecimal.valueOf(200_000);
	private static final BigDecimal MINIMO_DEMO = BigDecimal.valueOf(10_000);
	private static final String APODO_DEMO = "Demo";
	static final String APODO_EJEMPLO = "Partida de ejemplo";

	// La demo se usa sin clave: estos topes evitan que llene la base de datos.
	private static final int DEMOS_GUARDADAS = 200;
	private static final int CARTAS_DEMO = 600;
	private static final int RONDAS_DEMO = 150;
	private static final int ZAPATOS_DEMO = 20;

	public record NuevoParticipante(long jugadorId, BigDecimal saldoInicial, BigDecimal limitePerdida) {
	}

	private final JugadorRepository jugadores;
	private final SesionRepository sesiones;
	private final ParticipanteRepository participantes;
	private final ZapatoRepository zapatos;
	private final RondaRepository rondas;
	private final ManoRepository manos;
	private final DecisionRepository decisiones;
	private final CartaRepository cartas;

	SesionService(JugadorRepository jugadores, SesionRepository sesiones, ParticipanteRepository participantes,
			ZapatoRepository zapatos, RondaRepository rondas, ManoRepository manos, DecisionRepository decisiones,
			CartaRepository cartas) {
		this.jugadores = jugadores;
		this.sesiones = sesiones;
		this.participantes = participantes;
		this.zapatos = zapatos;
		this.rondas = rondas;
		this.manos = manos;
		this.decisiones = decisiones;
		this.cartas = cartas;
	}

	// Jugadores y sesiones

	public JugadorVista crearJugador(String apodo, boolean aceptaDinero) {
		String limpio = apodo.strip();
		exigir(!limpio.equalsIgnoreCase(APODO_DEMO) && !limpio.equalsIgnoreCase(APODO_EJEMPLO), "Ese apodo lo usa la demo. Elige otro.");
		return guardarJugador(limpio, aceptaDinero);
	}

	JugadorVista guardarJugador(String limpio, boolean aceptaDinero) {
		exigir(jugadores.findByApodoIgnoreCase(limpio).isEmpty(), "Ya existe un jugador con ese apodo.");
		return vista(jugadores.save(new Jugador(limpio, aceptaDinero)));
	}

	@Transactional(readOnly = true)
	public List<JugadorVista> listarJugadores() {
		return jugadores.findAllByOrderByApodo().stream()
				.filter(j -> !j.apodo.equals(APODO_DEMO) && !j.apodo.equals(APODO_EJEMPLO)).map(this::vista).toList();
	}

	public MesaVista crearSesion(Modo modo, BigDecimal apuestaMinima, boolean zapatoEmpezado, List<NuevoParticipante> nuevos) {
		exigir(nuevos.stream().map(NuevoParticipante::jugadorId).distinct().count() == nuevos.size(),
				"Un jugador no puede estar dos veces en la sesión.");
		Sesion sesion = sesiones.save(new Sesion(modo, ReglasMesa.RUSHBET.mazos(), apuestaMinima));
		for (NuevoParticipante nuevo : nuevos) {
			Jugador jugador = jugadores.findById(nuevo.jugadorId())
					.orElseThrow(() -> new ReglaIncumplidaException("Ese jugador no existe."));
			exigir(jugador.aceptaDinero || (nuevo.saldoInicial() == null && nuevo.limitePerdida() == null),
					jugador.apodo + " no aceptó registrar su dinero.");
			exigir(!jugador.aceptaDinero || nuevo.saldoInicial() != null, "Falta el saldo inicial de " + jugador.apodo + ".");
			participantes.save(new Participante(sesion, jugador, nuevo.saldoInicial(), nuevo.limitePerdida()));
		}
		zapatos.save(new Zapato(sesion, 1, zapatoEmpezado));
		return mesa(sesion);
	}

	public MesaVista crearDemo() {
		sesiones.borrarDemosViejas(DEMOS_GUARDADAS - 1, APODO_EJEMPLO);
		Jugador demo = jugadores.findByApodoIgnoreCase(APODO_DEMO).orElseGet(() -> jugadores.save(new Jugador(APODO_DEMO, true)));
		exigir(demo.aceptaDinero, "El apodo Demo ya lo usa un jugador que no registra dinero.");
		return crearSesion(Modo.DEMO, MINIMO_DEMO, false, List.of(new NuevoParticipante(demo.id, SALDO_DEMO, null)));
	}

	@Transactional(readOnly = true)
	public boolean esDemo(long sesionId) {
		return sesiones.existsByIdAndModo(sesionId, Modo.DEMO);
	}

	/** Sin las demos: cualquiera las puede crear y taparían las sesiones propias. */
	@Transactional(readOnly = true)
	public List<SesionVista> listarSesiones() {
		return sesiones.findByModoNotOrderByIdDesc(Modo.DEMO).stream().map(this::vista).toList();
	}

	@Transactional(readOnly = true)
	public MesaVista verMesa(long sesionId) {
		return mesa(sesion(sesionId));
	}

	public MesaVista terminarSesion(long sesionId) {
		Sesion sesion = sesionAbierta(sesionId);
		exigirSinRondaAbierta(sesion);
		sesion.terminadaEn = Instant.now();
		return mesa(sesion);
	}

	// Zapato

	public MesaVista cambiarZapato(long sesionId) {
		Sesion sesion = sesionAbierta(sesionId);
		exigirSinRondaAbierta(sesion);
		Zapato actual = zapatoActual(sesion);
		exigirCupoDemo(sesion, actual.numero, ZAPATOS_DEMO);
		actual.cartasJugadas = cartas.findByZapatoOrderByOrden(actual).size();
		zapatos.save(new Zapato(sesion, actual.numero + 1, false));
		return mesa(sesion);
	}

	// Rondas

	public MesaVista abrirRonda(long sesionId, Map<Long, BigDecimal> apuestas) {
		Sesion sesion = sesionAbierta(sesionId);
		exigirSinRondaAbierta(sesion);
		exigirCupoDemo(sesion, rondas.countByZapatoSesion(sesion), RONDAS_DEMO);
		List<Participante> deLaSesion = participantes.findBySesionOrderById(sesion);
		exigir(deLaSesion.stream().map(p -> p.id).toList().containsAll(apuestas.keySet()), "Ese jugador no está en la sesión.");
		Zapato zapato = zapatoActual(sesion);
		Ronda ronda = rondas.save(new Ronda(zapato, rondas.countByZapato(zapato) + 1));
		for (Participante p : deLaSesion) {
			if (!apuestas.containsKey(p.id)) {
				continue;
			}
			BigDecimal apuesta = apuestas.get(p.id);
			if (p.jugador.aceptaDinero) {
				exigir(apuesta != null, "Falta la apuesta de " + p.jugador.apodo + ".");
				exigir(apuesta.compareTo(sesion.apuestaMinima) >= 0, "La apuesta de " + p.jugador.apodo + " es menor que la mínima.");
			}
			else {
				exigir(apuesta == null, p.jugador.apodo + " no aceptó registrar su dinero.");
			}
			manos.save(new Mano(ronda, p, null, apuesta));
		}
		return mesa(sesion);
	}

	public MesaVista agregarCarta(long sesionId, Destino destino, Long manoId, String figura, Palo palo) {
		Sesion sesion = sesionAbierta(sesionId);
		Ronda ronda = rondaAbierta(sesion);
		Mano mano = null;
		if (destino == Destino.MANO) {
			exigir(manoId != null, "Elige a qué mano va la carta.");
			mano = mano(manoId);
			exigir(mano.ronda.id.equals(ronda.id), "Esa mano no es de esta ronda.");
			int permitidas = 2 + pedidas(decisiones.findByManoOrderByOrden(mano));
			exigir(cartas.findByManoOrderByOrden(mano).size() < permitidas, "Registra primero la jugada (pedir o doblar).");
		}
		exigirCupoDemo(sesion, cartas.countByZapatoSesion(sesion), CARTAS_DEMO);
		List<Carta> delZapato = cartas.findByZapatoOrderByOrden(ronda.zapato);
		int orden = delZapato.isEmpty() ? 1 : delZapato.getLast().orden + 1;
		Carta nueva = new Carta(ronda, mano, orden, destino, figura, palo);
		exigir(Analista.mazosMinimos(sesion.mazos, Stream.concat(delZapato.stream(), Stream.of(nueva)).toList()) <= MAZOS_MAXIMOS,
				"Esa carta ya salió demasiadas veces. Si barajaron, termina la ronda y cambia de zapato.");
		cartas.save(nueva);
		return mesa(sesion);
	}

	public MesaVista deshacerCarta(long sesionId) {
		Sesion sesion = sesionAbierta(sesionId);
		Ronda ronda = rondaAbierta(sesion);
		List<Carta> delZapato = cartas.findByZapatoOrderByOrden(ronda.zapato);
		exigir(!delZapato.isEmpty() && delZapato.getLast().ronda.id.equals(ronda.id), "No hay cartas para deshacer en esta ronda.");
		Carta ultima = delZapato.getLast();
		if (ultima.mano != null) {
			int quedan = cartas.findByManoOrderByOrden(ultima.mano).size() - 1;
			List<Decision> hechas = decisiones.findByManoOrderByOrden(ultima.mano);
			exigir(!esDividida(ultima.mano) || quedan >= 1, "Deshaz primero la división.");
			// Una jugada se decidió viendo las cartas anteriores: no se quitan mientras siga registrada.
			long posteriores = hechas.stream().filter(d -> d.jugada != Jugada.DIVIDIR).count();
			exigir(posteriores == 0 || quedan >= 1 + pedidas(hechas) + (hechas.getLast().jugada == Jugada.PLANTARSE ? 1 : 0),
					"Deshaz primero la última jugada de esa mano.");
		}
		if (ultima.destino == Destino.CRUPIER && delCrupier(delZapato, ronda).size() == 1) {
			// Las jugadas se evaluaron contra esa carta.
			exigir(manos.findByRondaOrderById(ronda).stream().allMatch(m -> decisiones.findByManoOrderByOrden(m).isEmpty()),
					"Deshaz primero las jugadas: se decidieron viendo esa carta del crupier.");
		}
		cartas.delete(ultima);
		return mesa(sesion);
	}

	public MesaVista decidir(long sesionId, long manoId, Jugada jugada) {
		Sesion sesion = sesionAbierta(sesionId);
		Mano mano = manoDeRondaAbierta(sesion, manoId);
		List<Decision> hechas = decisiones.findByManoOrderByOrden(mano);
		List<Carta> suyas = cartas.findByManoOrderByOrden(mano);
		boolean dividida = esDividida(mano);

		exigir(suyas.size() == 2 + pedidas(hechas), "Ingresa primero las cartas de esa mano.");
		exigir(hechas.stream().noneMatch(d -> d.jugada == Jugada.PLANTARSE || d.jugada == Jugada.DOBLAR), "Esa mano ya terminó.");
		String primera = TablaBasica.valor(suyas.get(0).figura);
		String segunda = TablaBasica.valor(suyas.get(1).figura);
		switch (jugada) {
			case PEDIR -> exigir(!dividida || !primera.equals("A"), "Cada as dividido recibe una sola carta.");
			case DOBLAR -> {
				exigir(!dividida, "En esta mesa no se dobla después de dividir.");
				exigir(hechas.isEmpty(), "Solo se dobla con las dos cartas iniciales.");
				exigir(!List.of(primera, segunda).containsAll(List.of("A", "10")), "Con 21 no se dobla.");
			}
			case DIVIDIR -> {
				exigir(!dividida, "En esta mesa solo se divide una vez.");
				exigir(hechas.isEmpty() && primera.equals(segunda), "Solo se dividen dos cartas iniciales del mismo valor.");
			}
			case PLANTARSE -> {
			}
		}
		exigir(delCrupier(cartas.findByZapatoOrderByOrden(mano.ronda.zapato), mano.ronda).size() < 2,
				"El crupier ya destapó sus cartas. Deshazlas para registrar una jugada.");
		Map<Jugada, Double> opciones = opciones(mano, suyas).orElseThrow(
				() -> new ReglaIncumplidaException("Esa mano ya está decidida: no hay nada que elegir."));
		exigir(opciones.containsKey(jugada), "Esa jugada no se puede con estas cartas.");
		Decision decision = new Decision(mano, hechas.size() + 1, jugada);
		decision.jugadaOptima = Analista.mejor(opciones);
		decision.veJugada = opciones.get(jugada);
		decision.veOptimo = opciones.get(decision.jugadaOptima);
		decisiones.save(decision);
		if (jugada == Jugada.DIVIDIR) {
			suyas.get(1).mano = manos.save(new Mano(mano.ronda, mano.participante, mano, mano.apuesta));
		}
		return mesa(sesion);
	}

	/** VE de cada opción con las cartas que se ven ahora. Vacío si es blackjack o si ya se pasó. */
	private Optional<Map<Jugada, Double>> opciones(Mano mano, List<Carta> suyas) {
		List<Carta> vistas = cartas.findByZapatoOrderByOrden(mano.ronda.zapato);
		List<Carta> delCrupier = delCrupier(vistas, mano.ronda);
		exigir(!delCrupier.isEmpty(), "Ingresa primero la carta visible del crupier.");
		Carta crupier = delCrupier.getFirst();
		boolean dividida = esDividida(mano);
		Puntaje puntaje = puntaje(suyas);
		if (puntaje.sePaso() || (puntaje.total() == 21 && suyas.size() == 2 && !dividida)) {
			return Optional.empty();
		}
		return Optional.of(Analista.analizar(mano.ronda.zapato.sesion.mazos, vistas, suyas, crupier, dividida));
	}

	private static List<Carta> delCrupier(List<Carta> delZapato, Ronda ronda) {
		return delZapato.stream().filter(c -> c.ronda.id.equals(ronda.id) && c.destino == Destino.CRUPIER).toList();
	}

	/** El resultado que se deduce de las cartas. Vacío si todavía faltan cartas del crupier para saberlo. */
	static Desenlace segunCartas(List<Carta> suyas, boolean dividida, List<Carta> delCrupier) {
		Puntaje jugador = puntaje(suyas);
		boolean blackjack = !dividida && suyas.size() == 2 && jugador.total() == 21;
		if (jugador.sePaso()) {
			return Desenlace.PIERDE;
		}
		Puntaje crupier = puntaje(delCrupier);
		if (delCrupier.size() < 2 || crupier.total() < 17) {
			boolean puedeEmpatar = delCrupier.isEmpty() || List.of(1, 10).contains(Analista.valor(delCrupier.getFirst()));
			return blackjack && !puedeEmpatar ? Desenlace.BLACKJACK : null;
		}
		boolean blackjackCrupier = delCrupier.size() == 2 && crupier.total() == 21;
		if (blackjack || blackjackCrupier) {
			return blackjack && blackjackCrupier ? Desenlace.EMPATA : blackjack ? Desenlace.BLACKJACK : Desenlace.PIERDE;
		}
		if (crupier.sePaso() || jugador.total() > crupier.total()) {
			return Desenlace.GANA;
		}
		return jugador.total() == crupier.total() ? Desenlace.EMPATA : Desenlace.PIERDE;
	}

	private static Puntaje puntaje(List<Carta> cartas) {
		return Puntaje.de(cartas.stream().mapToInt(Analista::valor).toArray());
	}

	private boolean tieneDecisionPendiente(List<Decision> hechas, List<Carta> suyas) {
		return suyas.size() == 2 + pedidas(hechas)
				&& hechas.stream().noneMatch(d -> d.jugada == Jugada.PLANTARSE || d.jugada == Jugada.DOBLAR);
	}

	@Transactional(readOnly = true)
	public CobrarVista evaluarCobrar(long sesionId, long manoId, BigDecimal ofrecido) {
		Sesion sesion = sesionAbierta(sesionId);
		exigir(sesion.modo != Modo.REAL, "Con dinero real no se calcula mientras se juega.");
		Mano mano = manoDeRondaAbierta(sesion, manoId);
		exigir(mano.apuesta != null, "Esa mano no tiene apuesta registrada.");
		exigir(ofrecido.signum() >= 0, "El valor ofrecido no puede ser negativo.");
		List<Carta> suyas = cartas.findByManoOrderByOrden(mano);
		exigir(tieneDecisionPendiente(decisiones.findByManoOrderByOrden(mano), suyas), "Esa mano no tiene una decisión pendiente.");
		Map<Jugada, Double> opciones = opciones(mano, suyas)
				.orElseThrow(() -> new ReglaIncumplidaException("Esa mano ya está decidida: no hay nada que elegir."));
		double cobrar = Calculador.cobrar(ofrecido.doubleValue(), mano.apuesta.doubleValue());
		double mejor = opciones.get(Analista.mejor(opciones));
		return new CobrarVista(cobrar, mejor, cobrar > mejor);
	}

	/** Recorre todas las manos posibles: tarda un par de segundos. */
	@Transactional(readOnly = true)
	public VentajaVista ventaja(long sesionId) {
		Sesion sesion = sesionAbierta(sesionId);
		exigir(sesion.modo != Modo.REAL, "Con dinero real no se calcula antes de apostar.");
		exigirSinRondaAbierta(sesion);
		Zapato actual = zapatoActual(sesion);
		return new VentajaVista(100 * Analista.ventaja(sesion.mazos, cartas.findByZapatoOrderByOrden(actual)), actual.incompleto);
	}

	public MesaVista deshacerDecision(long sesionId, long manoId) {
		Sesion sesion = sesionAbierta(sesionId);
		Mano mano = manoDeRondaAbierta(sesion, manoId);
		List<Decision> hechas = decisiones.findByManoOrderByOrden(mano);
		exigir(!hechas.isEmpty(), "Esa mano no tiene jugadas para deshacer.");
		Decision ultima = hechas.getLast();
		int suyas = cartas.findByManoOrderByOrden(mano).size();
		if (ultima.jugada == Jugada.DIVIDIR) {
			Mano otra = manos.findByDivididaDe(mano).orElseThrow();
			List<Carta> deLaOtra = cartas.findByManoOrderByOrden(otra);
			exigir(suyas == 1 && deLaOtra.size() == 1, "Deshaz primero las cartas que salieron después de dividir.");
			deLaOtra.getFirst().mano = mano;
			cartas.flush();
			manos.delete(otra);
		}
		else if (ultima.jugada != Jugada.PLANTARSE) {
			exigir(suyas < 2 + pedidas(hechas), "Deshaz primero la carta que salió después de esa jugada.");
		}
		decisiones.delete(ultima);
		return mesa(sesion);
	}

	public MesaVista terminarRonda(long sesionId, Map<Long, Desenlace> desenlaces) {
		Sesion sesion = sesionAbierta(sesionId);
		Ronda ronda = rondaAbierta(sesion);
		List<Mano> deLaRonda = manos.findByRondaOrderById(ronda);
		List<Carta> delCrupier = delCrupier(cartas.findByZapatoOrderByOrden(ronda.zapato), ronda);
		for (Mano mano : deLaRonda) {
			Desenlace desenlace = desenlaces.get(mano.id);
			exigir(desenlace != null, "Falta el resultado de una mano.");
			List<Decision> hechas = decisiones.findByManoOrderByOrden(mano);
			List<Carta> suyas = cartas.findByManoOrderByOrden(mano);
			exigir(suyas.size() == 2 + pedidas(hechas), "Faltan cartas en una mano.");
			if (desenlace == Desenlace.BLACKJACK) {
				exigir(!esDividida(mano), "Un 21 después de dividir no cuenta como blackjack.");
				exigir(suyas.size() == 2 && suyas.stream().map(c -> TablaBasica.valor(c.figura)).toList()
						.containsAll(List.of("A", "10")), "El blackjack es un as y una carta de valor 10.");
			}
			if (suyas.size() == 2 && !esDividida(mano) && puntaje(suyas).total() == 21) {
				exigir(desenlace == Desenlace.BLACKJACK || desenlace == Desenlace.EMPATA,
						"Un as y un 10 de entrada es blackjack: gana con blackjack o empata.");
			}
			Desenlace deducido = segunCartas(suyas, esDividida(mano), delCrupier);
			exigir(deducido == null || deducido == desenlace,
					"El resultado de " + mano.participante.jugador.apodo + " no coincide con las cartas. Revisa las cartas o el resultado.");
			if (mano.apuesta != null) {
				BigDecimal total = apostado(mano, hechas.stream().anyMatch(d -> d.jugada == Jugada.DOBLAR));
				mano.resultado = switch (desenlace) {
					case GANA -> total;
					case PIERDE -> total.negate();
					case EMPATA -> BigDecimal.ZERO;
					case BLACKJACK -> total.multiply(PAGO_BLACKJACK);
				};
			}
		}
		ronda.terminadaEn = Instant.now();
		return mesa(sesion);
	}

	// Vistas

	private JugadorVista vista(Jugador jugador) {
		return new JugadorVista(jugador.id, jugador.apodo, jugador.aceptaDinero);
	}

	private SesionVista vista(Sesion sesion) {
		return new SesionVista(sesion.id, sesion.modo, sesion.apuestaMinima, sesion.iniciadaEn, sesion.terminadaEn,
				participantes.findBySesionOrderById(sesion).stream().map(this::vista).toList());
	}

	private ParticipanteVista vista(Participante p) {
		List<Mano> jugadas = manos.findByParticipanteAndRondaTerminadaEnIsNotNullOrderById(p);
		if (!p.jugador.aceptaDinero) {
			return new ParticipanteVista(p.id, p.jugador.apodo, false, jugadas.size(), null, null, null, null, null, null);
		}
		List<Long> dobladas = decisiones.findByManoInAndJugada(jugadas, Jugada.DOBLAR).stream().map(d -> d.mano.id).toList();
		BigDecimal apostado = jugadas.stream().map(m -> apostado(m, dobladas.contains(m.id))).reduce(BigDecimal.ZERO, BigDecimal::add);
		BigDecimal neto = jugadas.stream().map(m -> m.resultado).reduce(BigDecimal.ZERO, BigDecimal::add);
		return new ParticipanteVista(p.id, p.jugador.apodo, true, jugadas.size(), p.saldoInicial, p.saldoInicial.add(neto),
				apostado, neto, p.limitePerdida, avisoLimite(neto, p.limitePerdida));
	}

	static Integer avisoLimite(BigDecimal neto, BigDecimal limite) {
		if (limite == null) {
			return null;
		}
		BigDecimal perdida = neto.negate();
		if (perdida.compareTo(limite) >= 0) {
			return 100;
		}
		return perdida.compareTo(limite.multiply(new BigDecimal("0.8"))) >= 0 ? 80 : null;
	}

	private MesaVista mesa(Sesion sesion) {
		cartas.flush();
		return new MesaVista(vista(sesion), vistaZapato(sesion),
				rondas.findTopByZapatoSesionOrderByIdDesc(sesion).map(r -> vista(sesion, r)).orElse(null));
	}

	private ZapatoVista vistaZapato(Sesion sesion) {
		List<Zapato> todos = zapatos.findBySesionOrderByNumero(sesion);
		Zapato actual = todos.getLast();
		List<Integer> medidos = todos.stream().filter(z -> !z.incompleto).map(z -> z.cartasJugadas).filter(Objects::nonNull).toList();
		Integer corte = medidos.size() < 2 ? null
				: (int) Math.round(medidos.stream().mapToInt(Integer::intValue).average().orElseThrow());
		int minimo = sesion.mazos;
		for (Zapato zapato : todos) {
			minimo = Analista.mazosMinimos(minimo, cartas.findByZapatoOrderByOrden(zapato));
		}
		return new ZapatoVista(actual.numero, actual.incompleto, cartas.findByZapatoOrderByOrden(actual).size(), sesion.mazos,
				minimo, corte, medidos.size());
	}

	private RondaVista vista(Sesion sesion, Ronda ronda) {
		boolean terminada = ronda.terminadaEn != null;
		boolean oculto = sesion.modo == Modo.REAL && !terminada;
		List<Carta> todas = cartas.findByZapatoOrderByOrden(ronda.zapato).stream().filter(c -> c.ronda.id.equals(ronda.id)).toList();
		List<CartaVista> crupier = deDestino(todas, Destino.CRUPIER);
		List<ManoVista> vistas = manos.findByRondaOrderById(ronda).stream()
				.map(m -> new ManoVista(m.id, m.participante.id, m.participante.jugador.apodo, esDividida(m), m.apuesta, m.resultado,
						todas.stream().filter(c -> c.mano != null && c.mano.id.equals(m.id)).map(SesionService::vista).toList(),
						decisiones.findByManoOrderByOrden(m).stream().map(d -> vista(d, oculto)).toList(),
						oculto || crupier.isEmpty() ? null : tabla(m, todas, crupier.getFirst().figura()),
						oculto || terminada || crupier.size() != 1 ? null : calculo(m),
						terminada ? null : deducido(m, todas, ronda)))
				.toList();
		return new RondaVista(ronda.numero, terminada, oculto, crupier, deDestino(todas, Destino.OTRO), vistas);
	}

	private Desenlace deducido(Mano mano, List<Carta> todas, Ronda ronda) {
		List<Carta> suyas = todas.stream().filter(c -> c.mano != null && c.mano.id.equals(mano.id)).toList();
		return suyas.size() < 2 ? null : segunCartas(suyas, esDividida(mano), delCrupier(todas, ronda));
	}

	private static DecisionVista vista(Decision d, boolean oculto) {
		return oculto ? new DecisionVista(d.jugada, null, null, null, null)
				: new DecisionVista(d.jugada, d.jugadaOptima, d.veJugada, d.veOptimo, d.costo());
	}

	private CalculoVista calculo(Mano mano) {
		List<Carta> suyas = cartas.findByManoOrderByOrden(mano);
		if (!tieneDecisionPendiente(decisiones.findByManoOrderByOrden(mano), suyas)) {
			return null;
		}
		return opciones(mano, suyas).map(opciones -> new CalculoVista(Analista.mejor(opciones), opciones.entrySet().stream()
				.sorted(Map.Entry.<Jugada, Double>comparingByValue().reversed())
				.map(e -> new OpcionVista(e.getKey(), e.getValue())).toList())).orElse(null);
	}

	/** Jugada de la tabla para la primera decisión de la mano. */
	private TablaVista tabla(Mano mano, List<Carta> todas, String crupier) {
		if (mano.divididaDe != null) {
			return null;
		}
		Long otra = manos.findByDivididaDe(mano).map(m -> m.id).orElse(null);
		List<Carta> suyas = todas.stream().filter(c -> c.mano != null && c.mano.id.equals(mano.id)).toList();
		String segunda = null;
		if (otra != null) {
			segunda = todas.stream().filter(c -> c.mano != null && c.mano.id.equals(otra)).findFirst().orElseThrow().figura;
		}
		else if (suyas.size() >= 2) {
			segunda = suyas.get(1).figura;
		}
		return segunda == null ? null
				: TablaBasica.buscar(suyas.getFirst().figura, segunda, crupier).map(c -> new TablaVista(c.jugada(), c.motivo())).orElse(null);
	}

	private static List<CartaVista> deDestino(List<Carta> todas, Destino destino) {
		return todas.stream().filter(c -> c.destino == destino).map(SesionService::vista).toList();
	}

	private static CartaVista vista(Carta carta) {
		return new CartaVista(carta.figura, carta.palo);
	}

	// Apoyo

	private static BigDecimal apostado(Mano mano, boolean doblada) {
		return doblada ? mano.apuesta.multiply(DOS) : mano.apuesta;
	}

	private static int pedidas(List<Decision> hechas) {
		return (int) hechas.stream().filter(d -> d.jugada == Jugada.PEDIR || d.jugada == Jugada.DOBLAR).count();
	}

	private boolean esDividida(Mano mano) {
		return mano.divididaDe != null || manos.findByDivididaDe(mano).isPresent();
	}

	private Sesion sesion(long id) {
		return sesiones.findById(id).orElseThrow(() -> new ReglaIncumplidaException("Esa sesión no existe."));
	}

	private Sesion sesionAbierta(long id) {
		Sesion sesion = sesion(id);
		exigir(sesion.terminadaEn == null, "Esa sesión ya terminó.");
		return sesion;
	}

	private static void exigirCupoDemo(Sesion sesion, long usados, int maximo) {
		exigir(sesion.modo != Modo.DEMO || usados < maximo, "Esta demo llegó a su límite. Abre otra desde el menú Demo.");
	}

	private Zapato zapatoActual(Sesion sesion) {
		return zapatos.findBySesionOrderByNumero(sesion).getLast();
	}

	private Ronda rondaAbierta(Sesion sesion) {
		return rondas.findTopByZapatoSesionOrderByIdDesc(sesion).filter(r -> r.terminadaEn == null)
				.orElseThrow(() -> new ReglaIncumplidaException("No hay una ronda en curso."));
	}

	private void exigirSinRondaAbierta(Sesion sesion) {
		exigir(rondas.findTopByZapatoSesionOrderByIdDesc(sesion).filter(r -> r.terminadaEn == null).isEmpty(),
				"Termina primero la ronda en curso.");
	}

	private Mano mano(long id) {
		return manos.findById(id).orElseThrow(() -> new ReglaIncumplidaException("Esa mano no existe."));
	}

	private Mano manoDeRondaAbierta(Sesion sesion, long manoId) {
		Mano mano = mano(manoId);
		exigir(mano.ronda.id.equals(rondaAbierta(sesion).id), "Esa mano no es de la ronda en curso.");
		return mano;
	}

	private static void exigir(boolean condicion, String mensaje) {
		if (!condicion) {
			throw new ReglaIncumplidaException(mensaje);
		}
	}
}
