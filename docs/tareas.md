# Tareas del analizador de blackjack

Sigue el orden de la sección 7 de `especificacion-blackjack.md`. Cada tarea cabe en una sesión corta y termina con algo que se puede comprobar.

**Regla de reparto:** Claude escribe lo que falta en todos los paquetes, también en `motor` (decisión de JuanJo, 30/12/2026). JuanJo escribió la tarea 1.1 del zapato y revisa el resto.

**Regla de pruebas:** los valores de la sección 4 no se cambian. Si una prueba falla, se corrige el código.

## Bloque 0. Base del proyecto (Claude)
| # | Tarea | Listo cuando |
|---|---|---|
| 0.1 | `.gitignore`, PostgreSQL en Docker Compose, configuración por variables de entorno | La app arranca contra la base local |
| 0.2 | Pruebas de `motor` separadas de las que usan base de datos | Las de `motor` corren sin Docker |

Estado: hecho el 30/12/2026. Comandos:
- `docker compose up -d`: levanta la base local.
- `./gradlew test`: pruebas rápidas, sin Docker. Aquí van las de `motor`.
- `./gradlew check`: todas, incluidas las marcadas con `@Tag("base-datos")`.
- `./gradlew bootRun`: arranca la app en el puerto 8080.

## Bloque 1. Zapato (JuanJo)
| # | Tarea | Listo cuando |
|---|---|---|
| 1.1 | Crear el zapato a partir del número de mazos | Con 8 mazos: 416 cartas, 32 de cada valor y 128 de valor 10 |
| 1.2 | Descontar una carta | Baja en 1 ese valor y el total |
| 1.3 | Rechazar una carta que ya no queda | Lanza error y el zapato no cambia |
| 1.4 | Devolver una carta (deshacer) | Descontar y devolver deja el zapato igual; no supera el máximo inicial |
| 1.5 | Probabilidad de cada valor | Las diez suman 1 |

Pistas:
- Los archivos vienen con un zapato que cambia: `descontar` lo modifica y `devolver` lo deja como estaba. En el bloque 2, la recursión prueba una carta y después tiene que devolverla siempre.
- Para memoizar vas a usar el zapato como parte de una clave. Mira qué hacen `equals` y `hashCode` con un arreglo dentro de un `record`.
- El zapato solo conoce valores. El palo (para estimar mazos) y el historial de cartas los guarda Claude en `sesion`.

Estado: hecho. 1.1 la escribió JuanJo; 1.2 a 1.5, Claude. Archivos: `motor/Zapato.java` y `motor/ZapatoTests.java`.

## Bloque 2. Crupier (JuanJo)
| # | Tarea | Listo cuando |
|---|---|---|
| 2.1 | Valor de una mano: total y si es suave | A+6 = 17 suave; A+6+10 = 17 duro; A+A = 12 suave |
| 2.2 | Resultados del crupier por recursión: 17, 18, 19, 20, 21, se pasa, blackjack | Suman 1 |
| 2.3 | Muestra 2 a 9 | Coincide con la fila "se pasa" de la sección 4 |
| 2.4 | Muestra 10 y as, sin revisar | 21.2% y 11.5%; el blackjack con as da 30.8% |
| 2.5 | Memoización | Mismos valores, menos tiempo |

Pistas:
- Escribe primero el caso base en papel. ¿Con qué datos se llama la función a sí misma?
- El blackjack del crupier es un resultado aparte del 21: le gana a tu 21 de tres cartas.
- Haz que "el crupier revisa" sea un dato que recibe tu cálculo: esta mesa no revisa, pero la 4.1 pide las dos formas. Si revisa, la restricción aplica solo a la carta tapada, no a las siguientes, y su probabilidad se reparte entre las cartas que sí son posibles.
- Haz 2.5 al final. Memoizar algo que todavía falla esconde el error.

Estado: hecho. Archivos: `motor/Puntaje.java`, `motor/Crupier.java` y `motor/ResultadosCrupier.java`.

## Bloque 3. Plantarse, pedir, doblar (JuanJo)
| # | Tarea | Listo cuando |
|---|---|---|
| 3.1 | VE de plantarse | Columna "Plantarse" de la sección 4 |
| 3.2 | VE de pedir | Columna "Pedir" |
| 3.3 | VE de doblar | Columna "Doblar" |
| 3.4 | Mejor jugada | 10+6, 6+5 y 10+2 dan la jugada esperada |
| 3.5 | Conteo | Los dos casos de 10+6 contra 10 con cartas ya salidas |

Pistas:
- Descuenta también tus dos cartas y la visible. Si no quitas las tuyas, 6+5 contra 6 al pedir da 0.335 en vez de 0.339 y la prueba falla.
- En pedir, la mano nueva elige lo mejor entre plantarse y pedir. Doblar ya no se puede con tres cartas.

Estado: hecho. Archivo: `motor/Calculador.java`.

## Bloque 4. Dividir, "Cobrar" y retorno total (JuanJo)
| # | Tarea | Listo cuando |
|---|---|---|
| 4.1 | VE de dividir | 8+8 contra 10: -0.611 en esta mesa y -0.494 si el crupier revisa |
| 4.2 | Ases divididos: una sola carta cada uno | A+A coincide con la tabla |
| 4.3 | VE de "Cobrar" | Ofrecen la mitad de la apuesta: -0.5 |
| 4.4 | Tabla completa | Todas las casillas de la sección 4 |
| 4.5 | Retorno total con zapato completo | 99.28% (99.285%) |

Pistas:
- La mano dividida no es una mano normal: no se dobla, no se vuelve a dividir y su 21 no paga 3:2.
- En 4.5, pondera cada combinación de tus dos cartas y la visible. Tu blackjack paga 3:2 salvo que el crupier también tenga. Si ambos tienen blackjack, es empate.

Estado: hecho. `motor/Calculador.java` para dividir y cobrar; `motor/Retorno.java` para el retorno total. Las pruebas de la sección 4 pasan.

## Bloque 5. Tabla de inicio (Claude)
| # | Tarea | Listo cuando |
|---|---|---|
| 5.1 | Reglas de la mesa y tabla básica en `mesa` | Una prueba compara cada casilla con la sección 4 |
| 5.2 | Página de inicio con la tabla | Se ve bien en celular y computador |
| 5.3 | Explicación al tocar una casilla | Todas las casillas tienen motivo |

Estado: hecho el 30/12/2026. La prueba lee la tabla directamente de la especificación.

## Bloque 6. Pantalla de mesa (Claude)
| # | Tarea | Listo cuando |
|---|---|---|
| 6.1 | Crear sesión con las reglas fijas de Rushbet y la apuesta mínima configurable | Se valida y se guarda |
| 6.2 | Ingreso de cartas y botón deshacer | Un clic por carta; deshacer revierte la última |
| 6.3 | Conectar con `motor` (necesita bloque 1) | Los conteos en pantalla son los del zapato |
| 6.4 | Botón "Barajaron", conteo incompleto y estimado de la carta de corte | Reinicia y guarda cuántas cartas se jugaron |
| 6.5 | Aviso de mínimo de mazos | La novena carta exacta sube el mínimo a 9 |
| 6.6 | Comparación tabla contra cálculo (necesita bloque 4) | Muestra diferencia y avisa si no coinciden |
| 6.7 | Evaluar "Cobrar" (necesita 4.3) | Recomienda solo si supera la mejor jugada |
| 6.8 | Límite de uso: modo "dinero real" y modo "demo u observación" | Con dinero real, el servidor no entrega el cálculo hasta que la mano termina |

Estado: hecho. En la 6.7 se supone que "Cobrar" muestra el total que recibes (P3), y todavía no se registra si alguien cobró.

## Bloque 7. Sesiones y dinero (Claude)
| # | Tarea | Listo cuando |
|---|---|---|
| 7.1 | Tablas con Flyway: jugadores, sesiones, manos, decisiones, cartas | La migración corre en una base vacía |
| 7.2 | Jugadores con apodo y aceptación | Sin aceptación no se guarda dinero |
| 7.3 | Registrar manos y resultado en pesos | El saldo cuadra con la suma de manos |
| 7.4 | Límite de pérdida | Avisa al 80% y al 100% |
| 7.5 | Costo del error (necesita bloque 4) | Se suma por decisión: una mano puede tener varias |
| 7.6 | Resumen: total apostado, manos por hora, pérdida esperada, apuesta después de perder, tamaño de muestra | Cifras probadas con una sesión de ejemplo |
| 7.7 | Gráfica real contra esperado | La última diferencia coincide con el resumen |
| 7.8 | Tamaño de apuesta (Kelly) | Los ejemplos de la sección 5; "no apostar" si el mínimo es mayor |

Estado: hecho. El resultado de cada mano lo elige la persona y la app calcula los pesos. El resultado esperado es la pérdida promedio de la mesa (0.715% de la apuesta inicial) menos el costo de los errores. Cuando la migración ya se haya usado en una base no se edita: los cambios van en `V2__...sql`.

## Bloque 8. Demo y despliegue (Claude)
| # | Tarea | Listo cuando |
|---|---|---|
| 8.1 | Partida de ejemplo cargada (hecho) | Se recorre sin ingresar datos |
| 8.2 | Dockerfile (hecho) | La imagen arranca en local |
| 8.3 | Clave para lo privado y topes para la demo (hecho) | Sin clave, la API no muestra ni cambia sesiones propias |
| 8.4 | Neon y Render | JuanJo crea las cuentas y despliega. Pasos en el README |

## Pregunta abierta
- P3. "Cobrar": falta ver si la mesa lo permite y si muestra el total que recibes. Mientras tanto es opcional y solo se evalúa; no se registra un cobro.

## Decisiones
- 30/12/2026: la v1 calcula solo con las reglas de Rushbet. Otras mesas quedan para la v2.
- 30/12/2026: el crupier no revisa con un as (confirmado por JuanJo en la mesa). Cambiaron A+A y 8+8 contra as, el porcentaje en que se pasa y el retorno total. También se pierde lo doblado o dividido.
- 30/12/2026: apuesta mínima $10.000, sin máxima.
- 31/12/2026: P2 cerrada. El seguro no se tiene en cuenta (decisión de JuanJo): no siempre aparece en la mesa.
- 31/12/2026: se publica con las sesiones guardadas. La tabla, la demo y la apuesta quedan abiertas; lo demás pide clave.
- 31/12/2026: el resultado de una ronda debe coincidir con las cartas ingresadas.
- 31/12/2026: la mesa pinta cada toque al instante y lo guarda por detrás, juntando varias acciones en un envío. La próxima ronda propone los mismos jugadores y apuestas de la anterior.
