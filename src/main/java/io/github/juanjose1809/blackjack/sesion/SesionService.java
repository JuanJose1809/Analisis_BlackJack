package io.github.juanjose1809.blackjack.sesion;

import io.github.juanjose1809.blackjack.mesa.Jugada;
import io.github.juanjose1809.blackjack.mesa.ReglasMesa;
import io.github.juanjose1809.blackjack.mesa.TablaBasica;
import io.github.juanjose1809.blackjack.motor.Calculador;
import io.github.juanjose1809.blackjack.motor.Puntaje;
import io.github.juanjose1809.blackjack.sesion.ManoRepository.Cuenta;
import io.github.juanjose1809.blackjack.sesion.Vistas.AccionesVista;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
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
	private final boolean calcularVentaja;

	SesionService(JugadorRepository jugadores, SesionRepository sesiones, ParticipanteRepository participantes,
			ZapatoRepository zapatos, RondaRepository rondas, ManoRepository manos, DecisionRepository decisiones,
			CartaRepository cartas, @Value("${app.calcular-ventaja}") boolean calcularVentaja) {
		this.calcularVentaja = calcularVentaja;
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
		return mesa(cargar(sesion));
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
		List<Sesion> propias = sesiones.findByModoNotOrderByIdDesc(Modo.DEMO);
		if (propias.isEmpty()) {
			return List.of();
		}
		Map<Long, List<Participante>> deCada = participantes.deSesiones(propias).stream().collect(Collectors.groupingBy(p -> p.sesion.id));
		Map<Long, Cuenta> cuentas = cuentas(propias);
		return propias.stream().map(s -> vista(s, deCada.getOrDefault(s.id, List.of()), cuentas)).toList();
	}

	@Transactional(readOnly = true)
	public MesaVista verMesa(long sesionId) {
		return mesa(cargar(sesion(sesionId)));
	}

	public MesaVista terminarSesion(long sesionId) {
		Mesa mesa = cargarAbierta(sesionId);
		exigirSinRondaAbierta(mesa);
		mesa.sesion.terminadaEn = Instant.now();
		return mesa(mesa);
	}

	// Zapato

	public MesaVista cambiarZapato(long sesionId) {
		Mesa mesa = cargarAbierta(sesionId);
		exigirSinRondaAbierta(mesa);
		Zapato actual = mesa.zapato();
		exigirCupoDemo(mesa.sesion, actual.numero, ZAPATOS_DEMO);
		actual.cartasJugadas = mesa.vistas(actual).total();
		mesa.zapatos.add(zapatos.save(new Zapato(mesa.sesion, actual.numero + 1, false)));
		return mesa(mesa);
	}

	// Rondas

	public MesaVista abrirRonda(long sesionId, Map<Long, BigDecimal> apuestas) {
		Mesa mesa = cargarAbierta(sesionId);
		Sesion sesion = mesa.sesion;
		exigirSinRondaAbierta(mesa);
		exigirCupoDemo(sesion, sesion.modo == Modo.DEMO ? rondas.countByZapatoSesion(sesion) : 0, RONDAS_DEMO);
		exigir(mesa.participantes.stream().map(p -> p.id).toList().containsAll(apuestas.keySet()), "Ese jugador no está en la sesión.");
		Zapato zapato = mesa.zapato();
		boolean primera = mesa.ronda == null || mesa.ronda.zapato != zapato;
		mesa.ronda = rondas.save(new Ronda(zapato, primera ? 1 : mesa.ronda.numero + 1));
		mesa.manos = new ArrayList<>();
		mesa.cartas = new ArrayList<>();
		mesa.decisiones = new ArrayList<>();
		for (Participante p : mesa.participantes) {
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
			mesa.manos.add(manos.save(new Mano(mesa.ronda, p, null, apuesta)));
		}
		return mesa(mesa);
	}

	/** Algo que se registra mientras se juega. Según el tipo, algunos campos van vacíos. */
	public record Accion(Tipo tipo, Destino destino, Long manoId, String figura, Palo palo, Jugada jugada) {

		public enum Tipo {
			CARTA, DESHACER_CARTA, JUGADA, DESHACER_JUGADA
		}
	}

	/**
	 * Hace varias acciones en orden y responde una sola vez. Si una no se puede, se detiene ahí: las anteriores quedan
	 * guardadas y {@code error} dice por qué.
	 */
	public AccionesVista hacer(long sesionId, List<Accion> acciones) {
		Mesa mesa = cargarAbierta(sesionId);
		String error = null;
		try {
			acciones.forEach(a -> hacer(mesa, a));
		}
		catch (ReglaIncumplidaException e) {
			error = e.getMessage();
		}
		return new AccionesVista(mesa(mesa), error);
	}

	// Cada acción revisa todo antes de cambiar algo: si no se puede, la mesa queda como estaba.
	private void hacer(Mesa mesa, Accion a) {
		exigir(mesa.enCurso(), "No hay una ronda en curso.");
		switch (a.tipo()) {
			case CARTA -> agregarCarta(mesa, a.destino(), a.manoId(), a.figura(), a.palo());
			case DESHACER_CARTA -> deshacerCarta(mesa);
			case JUGADA -> decidir(mesa, mano(mesa, a.manoId()), a.jugada());
			case DESHACER_JUGADA -> deshacerDecision(mesa, mano(mesa, a.manoId()));
		}
	}

	private MesaVista hacerUna(long sesionId, Accion accion) {
		Mesa mesa = cargarAbierta(sesionId);
		hacer(mesa, accion);
		return mesa(mesa);
	}

	public MesaVista agregarCarta(long sesionId, Destino destino, Long manoId, String figura, Palo palo) {
		return hacerUna(sesionId, new Accion(Accion.Tipo.CARTA, destino, manoId, figura, palo, null));
	}

	public MesaVista deshacerCarta(long sesionId) {
		return hacerUna(sesionId, new Accion(Accion.Tipo.DESHACER_CARTA, null, null, null, null, null));
	}

	public MesaVista decidir(long sesionId, long manoId, Jugada jugada) {
		return hacerUna(sesionId, new Accion(Accion.Tipo.JUGADA, null, manoId, null, null, jugada));
	}

	public MesaVista deshacerDecision(long sesionId, long manoId) {
		return hacerUna(sesionId, new Accion(Accion.Tipo.DESHACER_JUGADA, null, manoId, null, null, null));
	}

	private void agregarCarta(Mesa mesa, Destino destino, Long manoId, String figura, Palo palo) {
		exigir(destino != null && figura != null, "Falta la carta o para quién es.");
		Mano mano = null;
		if (destino == Destino.MANO) {
			exigir(manoId != null, "Elige a qué mano va la carta.");
			mano = mano(mesa, manoId);
			int permitidas = 2 + pedidas(mesa.decisionesDe(mano));
			exigir(mesa.cartasDe(mano).size() < permitidas, "Registra primero la jugada (pedir o doblar).");
		}
		exigirCupoDemo(mesa.sesion, mesa.cartasEnTotal(), CARTAS_DEMO);
		CartasVistas vistas = mesa.vistas(mesa.zapato());
		vistas.sumar(figura, palo, 1);
		if (vistas.mazosMinimos(mesa.sesion.mazos) > MAZOS_MAXIMOS) {
			vistas.sumar(figura, palo, -1);
			throw new ReglaIncumplidaException("Esa carta ya salió demasiadas veces. Si barajaron, termina la ronda y cambia de zapato.");
		}
		// Solo se borra la última carta, así que el total siempre coincide con el orden de la última.
		mesa.cartas.add(cartas.save(new Carta(mesa.ronda, mano, vistas.total(), destino, figura, palo)));
	}

	private void deshacerCarta(Mesa mesa) {
		exigir(!mesa.cartas.isEmpty(), "No hay cartas para deshacer en esta ronda.");
		Carta ultima = mesa.cartas.getLast();
		if (ultima.mano != null) {
			int quedan = mesa.cartasDe(ultima.mano).size() - 1;
			List<Decision> hechas = mesa.decisionesDe(ultima.mano);
			exigir(!mesa.esDividida(ultima.mano) || quedan >= 1, "Deshaz primero la división.");
			// Una jugada se decidió viendo las cartas anteriores: no se quitan mientras siga registrada.
			long posteriores = hechas.stream().filter(d -> d.jugada != Jugada.DIVIDIR).count();
			exigir(posteriores == 0 || quedan >= 1 + pedidas(hechas) + (hechas.getLast().jugada == Jugada.PLANTARSE ? 1 : 0),
					"Deshaz primero la última jugada de esa mano.");
		}
		if (ultima.destino == Destino.CRUPIER && mesa.delCrupier().size() == 1) {
			exigir(mesa.decisiones.isEmpty(), "Deshaz primero las jugadas: se decidieron viendo esa carta del crupier.");
		}
		mesa.cartas.removeLast();
		mesa.vistas(mesa.zapato()).sumar(ultima.figura, ultima.palo, -1);
		cartas.delete(ultima);
		// Se borra ya: la próxima carta usa el mismo orden y la base no admite repetidos.
		cartas.flush();
	}

	private void decidir(Mesa mesa, Mano mano, Jugada jugada) {
		exigir(jugada != null, "Falta la jugada.");
		List<Decision> hechas = mesa.decisionesDe(mano);
		List<Carta> suyas = mesa.cartasDe(mano);
		boolean dividida = mesa.esDividida(mano);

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
		exigir(mesa.delCrupier().size() < 2, "El crupier ya destapó sus cartas. Deshazlas para registrar una jugada.");
		Map<Jugada, Double> opciones = opciones(mesa, mano).orElseThrow(
				() -> new ReglaIncumplidaException("Esa mano ya está decidida: no hay nada que elegir."));
		exigir(opciones.containsKey(jugada), "Esa jugada no se puede con estas cartas.");
		Decision decision = new Decision(mano, hechas.size() + 1, jugada);
		decision.jugadaOptima = Analista.mejor(opciones);
		decision.veJugada = opciones.get(jugada);
		decision.veOptimo = opciones.get(decision.jugadaOptima);
		mesa.decisiones.add(decisiones.save(decision));
		if (jugada == Jugada.DIVIDIR) {
			Mano otra = manos.save(new Mano(mano.ronda, mano.participante, mano, mano.apuesta));
			mesa.manos.add(otra);
			suyas.get(1).mano = otra;
		}
	}

	private void deshacerDecision(Mesa mesa, Mano mano) {
		List<Decision> hechas = mesa.decisionesDe(mano);
		exigir(!hechas.isEmpty(), "Esa mano no tiene jugadas para deshacer.");
		Decision ultima = hechas.getLast();
		int suyas = mesa.cartasDe(mano).size();
		if (ultima.jugada == Jugada.DIVIDIR) {
			Mano otra = mesa.hermana(mano);
			List<Carta> deLaOtra = mesa.cartasDe(otra);
			exigir(suyas == 1 && deLaOtra.size() == 1, "Deshaz primero las cartas que salieron después de dividir.");
			deLaOtra.getFirst().mano = mano;
			cartas.flush();
			mesa.manos.remove(otra);
			manos.delete(otra);
		}
		else if (ultima.jugada != Jugada.PLANTARSE) {
			exigir(suyas < 2 + pedidas(hechas), "Deshaz primero la carta que salió después de esa jugada.");
		}
		mesa.decisiones.remove(ultima);
		decisiones.delete(ultima);
		// Igual que con las cartas: la próxima jugada de esta mano usa el mismo orden.
		decisiones.flush();
	}

	/** VE de cada opción con las cartas que se ven ahora. Vacío si es blackjack o si ya se pasó. */
	private Optional<Map<Jugada, Double>> opciones(Mesa mesa, Mano mano) {
		List<Carta> delCrupier = mesa.delCrupier();
		exigir(!delCrupier.isEmpty(), "Ingresa primero la carta visible del crupier.");
		List<Carta> suyas = mesa.cartasDe(mano);
		boolean dividida = mesa.esDividida(mano);
		Puntaje puntaje = puntaje(suyas);
		if (puntaje.sePaso() || (puntaje.total() == 21 && suyas.size() == 2 && !dividida)) {
			return Optional.empty();
		}
		return Optional.of(Analista.analizar(mesa.sesion.mazos, mesa.vistas(mesa.zapato()), suyas, delCrupier.getFirst(), dividida));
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

	private static boolean tieneDecisionPendiente(List<Decision> hechas, List<Carta> suyas) {
		return suyas.size() == 2 + pedidas(hechas)
				&& hechas.stream().noneMatch(d -> d.jugada == Jugada.PLANTARSE || d.jugada == Jugada.DOBLAR);
	}

	@Transactional(readOnly = true)
	public CobrarVista evaluarCobrar(long sesionId, long manoId, BigDecimal ofrecido) {
		Mesa mesa = cargarAbierta(sesionId);
		exigir(mesa.sesion.modo != Modo.REAL, "Con dinero real no se calcula mientras se juega.");
		exigir(mesa.enCurso(), "No hay una ronda en curso.");
		Mano mano = mano(mesa, manoId);
		exigir(mano.apuesta != null, "Esa mano no tiene apuesta registrada.");
		exigir(ofrecido.signum() >= 0, "El valor ofrecido no puede ser negativo.");
		exigir(tieneDecisionPendiente(mesa.decisionesDe(mano), mesa.cartasDe(mano)), "Esa mano no tiene una decisión pendiente.");
		Map<Jugada, Double> opciones = opciones(mesa, mano)
				.orElseThrow(() -> new ReglaIncumplidaException("Esa mano ya está decidida: no hay nada que elegir."));
		double cobrar = Calculador.cobrar(ofrecido.doubleValue(), mano.apuesta.doubleValue());
		double mejor = opciones.get(Analista.mejor(opciones));
		return new CobrarVista(cobrar, mejor, cobrar > mejor);
	}

	/** Recorre todas las manos posibles: tarda un par de segundos. */
	@Transactional(readOnly = true)
	public VentajaVista ventaja(long sesionId) {
		Mesa mesa = cargarAbierta(sesionId);
		exigir(mesa.sesion.modo != Modo.REAL, "Con dinero real no se calcula antes de apostar.");
		exigirSinRondaAbierta(mesa);
		Zapato actual = mesa.zapato();
		return new VentajaVista(100 * Analista.ventaja(mesa.sesion.mazos, mesa.vistas(actual)), actual.incompleto);
	}

	public MesaVista terminarRonda(long sesionId, Map<Long, Desenlace> desenlaces) {
		Mesa mesa = cargarAbierta(sesionId);
		exigir(mesa.enCurso(), "No hay una ronda en curso.");
		List<Carta> delCrupier = mesa.delCrupier();
		for (Mano mano : mesa.manos) {
			Desenlace desenlace = desenlaces.get(mano.id);
			exigir(desenlace != null, "Falta el resultado de una mano.");
			List<Carta> suyas = mesa.cartasDe(mano);
			boolean dividida = mesa.esDividida(mano);
			exigir(suyas.size() == 2 + pedidas(mesa.decisionesDe(mano)), "Faltan cartas en una mano.");
			boolean blackjack = suyas.size() == 2 && puntaje(suyas).total() == 21;
			if (desenlace == Desenlace.BLACKJACK) {
				exigir(!dividida, "Un 21 después de dividir no cuenta como blackjack.");
				exigir(blackjack, "El blackjack es un as y una carta de valor 10.");
			}
			if (blackjack && !dividida) {
				exigir(desenlace == Desenlace.BLACKJACK || desenlace == Desenlace.EMPATA,
						"Un as y un 10 de entrada es blackjack: gana con blackjack o empata.");
			}
			Desenlace deducido = segunCartas(suyas, dividida, delCrupier);
			exigir(deducido == null || deducido == desenlace,
					"El resultado de " + mano.participante.jugador.apodo + " no coincide con las cartas. Revisa las cartas o el resultado.");
			if (mano.apuesta != null) {
				BigDecimal total = mesa.doblo(mano) ? mano.apuesta.multiply(DOS) : mano.apuesta;
				mano.resultado = switch (desenlace) {
					case GANA -> total;
					case PIERDE -> total.negate();
					case EMPATA -> BigDecimal.ZERO;
					case BLACKJACK -> total.multiply(PAGO_BLACKJACK);
				};
			}
		}
		mesa.ronda.terminadaEn = Instant.now();
		return mesa(mesa);
	}

	// Vistas

	private JugadorVista vista(Jugador jugador) {
		return new JugadorVista(jugador.id, jugador.apodo, jugador.aceptaDinero);
	}

	private Map<Long, Cuenta> cuentas(List<Sesion> deSesiones) {
		return manos.cuentas(deSesiones).stream().collect(Collectors.toMap(Cuenta::getParticipante, c -> c));
	}

	private static SesionVista vista(Sesion sesion, List<Participante> participantes, Map<Long, Cuenta> cuentas) {
		return new SesionVista(sesion.id, sesion.modo, sesion.apuestaMinima, sesion.iniciadaEn, sesion.terminadaEn,
				participantes.stream().map(p -> vista(p, cuentas.get(p.id))).toList());
	}

	private static ParticipanteVista vista(Participante p, Cuenta cuenta) {
		int jugadas = cuenta == null ? 0 : cuenta.getManos();
		if (!p.jugador.aceptaDinero) {
			return new ParticipanteVista(p.id, p.jugador.apodo, false, jugadas, null, null, null, null, null, null);
		}
		BigDecimal apostado = cuenta == null ? BigDecimal.ZERO : cuenta.getApostado();
		BigDecimal neto = cuenta == null ? BigDecimal.ZERO : cuenta.getNeto();
		return new ParticipanteVista(p.id, p.jugador.apodo, true, jugadas, p.saldoInicial, p.saldoInicial.add(neto),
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

	private MesaVista mesa(Mesa mesa) {
		SesionVista sesion = vista(mesa.sesion, mesa.participantes, cuentas(List.of(mesa.sesion)));
		return new MesaVista(sesion, vistaZapato(mesa), mesa.ronda == null ? null : vistaRonda(mesa), calcularVentaja && mesa.sesion.modo != Modo.REAL);
	}

	private static ZapatoVista vistaZapato(Mesa mesa) {
		Zapato actual = mesa.zapato();
		List<Integer> medidos = mesa.zapatos.stream().filter(z -> !z.incompleto).map(z -> z.cartasJugadas).filter(Objects::nonNull).toList();
		Integer corte = medidos.size() < 2 ? null
				: (int) Math.round(medidos.stream().mapToInt(Integer::intValue).average().orElseThrow());
		int minimo = mesa.sesion.mazos;
		for (Zapato zapato : mesa.zapatos) {
			minimo = mesa.vistas(zapato).mazosMinimos(minimo);
		}
		return new ZapatoVista(actual.numero, actual.incompleto, mesa.vistas(actual).total(), mesa.sesion.mazos, minimo, corte,
				medidos.size());
	}

	private RondaVista vistaRonda(Mesa mesa) {
		boolean terminada = !mesa.enCurso();
		boolean oculto = mesa.sesion.modo == Modo.REAL && !terminada;
		List<Carta> crupier = mesa.delCrupier();
		List<ManoVista> vistas = mesa.manos.stream()
				.map(m -> new ManoVista(m.id, m.participante.id, m.participante.jugador.apodo, mesa.esDividida(m), m.apuesta, m.resultado,
						vista(mesa.cartasDe(m)), mesa.decisionesDe(m).stream().map(d -> vista(d, oculto)).toList(),
						oculto || crupier.isEmpty() ? null : tabla(mesa, m, crupier.getFirst().figura),
						oculto || terminada || crupier.size() != 1 ? null : calculo(mesa, m),
						terminada || mesa.cartasDe(m).size() < 2 ? null : segunCartas(mesa.cartasDe(m), mesa.esDividida(m), crupier)))
				.toList();
		return new RondaVista(mesa.ronda.numero, terminada, oculto, vista(crupier),
				vista(mesa.cartas.stream().filter(c -> c.destino == Destino.OTRO).toList()), vistas);
	}

	private static DecisionVista vista(Decision d, boolean oculto) {
		return oculto ? new DecisionVista(d.jugada, null, null, null, null)
				: new DecisionVista(d.jugada, d.jugadaOptima, d.veJugada, d.veOptimo, d.costo());
	}

	private CalculoVista calculo(Mesa mesa, Mano mano) {
		if (!tieneDecisionPendiente(mesa.decisionesDe(mano), mesa.cartasDe(mano))) {
			return null;
		}
		return opciones(mesa, mano).map(opciones -> new CalculoVista(Analista.mejor(opciones), opciones.entrySet().stream()
				.sorted(Map.Entry.<Jugada, Double>comparingByValue().reversed())
				.map(e -> new OpcionVista(e.getKey(), e.getValue())).toList())).orElse(null);
	}

	/** Jugada de la tabla para la primera decisión de la mano. */
	private static TablaVista tabla(Mesa mesa, Mano mano, String crupier) {
		if (mano.divididaDe != null) {
			return null;
		}
		Mano hermana = mesa.hermana(mano);
		List<Carta> suyas = mesa.cartasDe(mano);
		if (hermana == null && suyas.size() < 2) {
			return null;
		}
		String segunda = hermana != null ? mesa.cartasDe(hermana).getFirst().figura : suyas.get(1).figura;
		return TablaBasica.buscar(suyas.getFirst().figura, segunda, crupier).map(c -> new TablaVista(c.jugada(), c.motivo())).orElse(null);
	}

	private static List<CartaVista> vista(List<Carta> cartas) {
		return cartas.stream().map(c -> new CartaVista(c.figura, c.palo, c.orden)).toList();
	}

	// Apoyo

	private static int pedidas(List<Decision> hechas) {
		return (int) hechas.stream().filter(d -> d.jugada == Jugada.PEDIR || d.jugada == Jugada.DOBLAR).count();
	}

	private Sesion sesion(long id) {
		return sesiones.findById(id).orElseThrow(() -> new ReglaIncumplidaException("Esa sesión no existe."));
	}

	private Mesa cargarAbierta(long id) {
		Sesion sesion = sesion(id);
		exigir(sesion.terminadaEn == null, "Esa sesión ya terminó.");
		return cargar(sesion);
	}

	private Mesa cargar(Sesion sesion) {
		Mesa mesa = new Mesa(sesion, participantes.findBySesionOrderById(sesion), new ArrayList<>(zapatos.findBySesionOrderByNumero(sesion)));
		cartas.contar(sesion).forEach(c -> mesa.contar(c.getZapato(), c.getFigura(), c.getPalo(), (int) c.getVeces()));
		mesa.ronda = rondas.findTopByZapatoSesionOrderByIdDesc(sesion).orElse(null);
		if (mesa.ronda != null) {
			mesa.manos = new ArrayList<>(manos.findByRondaOrderById(mesa.ronda));
			mesa.cartas = new ArrayList<>(cartas.findByRondaOrderByOrden(mesa.ronda));
			mesa.decisiones = mesa.manos.isEmpty() ? new ArrayList<>() : new ArrayList<>(decisiones.findByManoInOrderByOrden(mesa.manos));
		}
		return mesa;
	}

	private static void exigirCupoDemo(Sesion sesion, long usados, int maximo) {
		exigir(sesion.modo != Modo.DEMO || usados < maximo, "Esta demo llegó a su límite. Abre otra desde el menú Demo.");
	}

	private static void exigirSinRondaAbierta(Mesa mesa) {
		exigir(!mesa.enCurso(), "Termina primero la ronda en curso.");
	}

	private static Mano mano(Mesa mesa, Long id) {
		return mesa.manos.stream().filter(m -> m.id.equals(id)).findFirst()
				.orElseThrow(() -> new ReglaIncumplidaException("Esa mano no es de la ronda en curso."));
	}

	private static void exigir(boolean condicion, String mensaje) {
		if (!condicion) {
			throw new ReglaIncumplidaException(mensaje);
		}
	}
}
