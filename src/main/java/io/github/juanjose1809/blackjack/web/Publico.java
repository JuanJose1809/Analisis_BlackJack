package io.github.juanjose1809.blackjack.web;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Marca lo que se puede usar sin clave. Todo lo que no tenga esta marca la pide. */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@interface Publico {

	/** true: solo es público si la sesión de la ruta es una demo. */
	boolean soloDemo() default false;
}
