package io.github.juanjose1809.blackjack.web;

import io.github.juanjose1809.blackjack.sesion.ReglaIncumplidaException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
class Errores {

	record Error(String mensaje) {
	}

	@ExceptionHandler
	@ResponseStatus(HttpStatus.CONFLICT)
	Error regla(ReglaIncumplidaException e) {
		return new Error(e.getMessage());
	}

	@ExceptionHandler
	@ResponseStatus(HttpStatus.UNAUTHORIZED)
	Error sinClave(SinClaveException e) {
		return new Error(e.getMessage());
	}

	/** Dos pantallas guardaron lo mismo a la vez: la base de datos solo acepta la primera. */
	@ExceptionHandler
	@ResponseStatus(HttpStatus.CONFLICT)
	Error choque(DataIntegrityViolationException e) {
		return new Error("No se pudo guardar: la mesa cambió en otra pantalla. Recarga la página.");
	}

	@ExceptionHandler
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	Error datos(MethodArgumentNotValidException e) {
		return new Error(e.getBindingResult().getAllErrors().getFirst().getDefaultMessage());
	}

	@ExceptionHandler({ HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
			MissingServletRequestParameterException.class })
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	Error ilegible(Exception e) {
		return new Error("Los datos enviados no son válidos.");
	}
}
