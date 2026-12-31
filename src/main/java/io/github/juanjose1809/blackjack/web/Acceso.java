package io.github.juanjose1809.blackjack.web;

import io.github.juanjose1809.blackjack.sesion.SesionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Revisa cada petición antes de que llegue al controlador. La clave viene en la cabecera X-Clave.
 * Sin clave configurada, lo privado solo responde al mismo computador donde corre la app.
 */
@Configuration
class Acceso implements WebMvcConfigurer, HandlerInterceptor {

	private final byte[] clave;
	private final SesionService servicio;

	Acceso(@Value("${app.clave}") String clave, SesionService servicio) {
		if (!clave.isEmpty() && !clave.matches("[A-Za-z0-9_-]{16,}")) {
			throw new IllegalStateException("CLAVE debe tener 16 caracteres o más: letras sin tilde, números, guion o guion bajo.");
		}
		this.clave = clave.getBytes(StandardCharsets.UTF_8);
		this.servicio = servicio;
	}

	@Override
	public void addInterceptors(InterceptorRegistry registro) {
		registro.addInterceptor(this);
	}

	@Override
	public boolean preHandle(HttpServletRequest peticion, HttpServletResponse respuesta, Object destino) {
		respuesta.setHeader("Content-Security-Policy",
				"default-src 'self'; img-src 'self' data:; style-src 'self' 'unsafe-inline'; frame-ancestors 'none'; base-uri 'none'");
		respuesta.setHeader("X-Content-Type-Options", "nosniff");
		respuesta.setHeader("Referrer-Policy", "same-origin");

		// Las páginas y la respuesta de error de Spring no llevan datos: solo se protege lo que está en este paquete.
		if (!(destino instanceof HandlerMethod metodo) || !metodo.getBeanType().getPackage().equals(Acceso.class.getPackage())) {
			return true;
		}
		Publico publico = metodo.getMethodAnnotation(Publico.class);
		if (publico != null && !publico.soloDemo() || autorizado(peticion) || publico != null && esDemo(peticion)) {
			return true;
		}
		if (clave.length == 0) {
			throw new SinClaveException("Falta configurar la clave en el servidor.");
		}
		throw new SinClaveException(peticion.getHeader("X-Clave") == null ? "Esta parte es privada. Escribe la clave." : "La clave no es correcta.");
	}

	private boolean autorizado(HttpServletRequest peticion) {
		if (clave.length == 0) {
			return esEsteEquipo(peticion);
		}
		String recibida = peticion.getHeader("X-Clave");
		// isEqual tarda lo mismo acierte o no, para no dar pistas.
		return recibida != null && MessageDigest.isEqual(clave, recibida.getBytes(StandardCharsets.UTF_8));
	}

	private static boolean esEsteEquipo(HttpServletRequest peticion) {
		try {
			return peticion.getHeader("X-Forwarded-For") == null && InetAddress.getByName(peticion.getRemoteAddr()).isLoopbackAddress();
		}
		catch (UnknownHostException e) {
			return false;
		}
	}

	private boolean esDemo(HttpServletRequest peticion) {
		Map<?, ?> variables = (Map<?, ?>) peticion.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
		String id = String.valueOf(variables.get("id"));
		return id.matches("\\d{1,18}") && servicio.esDemo(Long.parseLong(id));
	}
}
