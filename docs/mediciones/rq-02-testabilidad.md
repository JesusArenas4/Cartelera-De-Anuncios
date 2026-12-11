# RQ-02 Testabilidad

**Qué se mide:** que las reglas del dominio se comprueben sin base de datos, sin red y sin
contenedores; que la suite de dominio cubra al menos el 70 % de las instrucciones y termine en menos
de 60 s; y que, al invertir una condición del marcado, la prueba que falla nombre la regla violada y
el texto concreto.

## Resultados (2026-12-10)

| Meta | publicaciones-service | moderacion-service | Cumple |
| ---- | --------------------- | ------------------ | ------ |
| Cobertura de dominio ≥ 70 % (instrucciones) | 98,5 % (1.152 de 1.170) | 100 % (645 de 645) | Sí |
| Suite de dominio < 60 s | 11,0 a 12,0 s | 9,9 a 10,2 s | Sí |
| El defecto inyectado lo detecta una prueba que nombra regla y texto | — | 18 pruebas fallan | Sí |
| Resolución de casos: una prueba por decisión | — | Pendiente de HU-17 | No |

- **Tiempo:** tres corridas por servicio de `mvnw -o clean verify -Pdominio`. Es el tiempo total del
  comando, con compilación e informes. Las pruebas solas (126 y 77) tardan entre 1,0 y 1,3 s.
- **Cobertura:** antes de este cambio, la suite de dominio sola cubría 87,9 % y 98,6 %.
- **Aislamiento:** se midió con Docker apagado y Maven sin conexión (`-o`).
- **Equipo:** Intel Core i5-12500H, Windows 11, JDK 21.

## Cómo se separan las pruebas

| Suite | Qué incluye | Cuándo corre |
| ----- | ----------- | ------------ |
| Dominio | `**/dominio/**/*Test`: JUnit, sin contexto de Spring | `mvnw test`, primero |
| Servicio | El resto de `*Test` y `*Tests`: casos de uso, controladores, seguridad | `mvnw test`, después |
| Integración | `*IntegracionTest` e `*IT`: Spring con H2 o Testcontainers | `mvnw verify` |

`mvnw verify` (lo que corre el CI) ejecuta las tres y exige dos umbrales de JaCoCo:

1. El dominio completo, ≥ 70 % **solo con la suite de dominio** (`target/site/jacoco-dominio`).
2. Cada paquete de dominio, ≥ 70 % contando todas las pruebas (`target/site/jacoco`).

**El umbral sí detiene el build.** Quitando temporalmente las pruebas de `dominio/caso` y
`dominio/marcado` de moderacion-service:

```
Rule violated for bundle moderacion-service: instructions covered ratio is 0.18, but expected minimum is 0.70
BUILD FAILURE
```

## Defecto inyectado

En `MotorMarcado.evaluar` se invirtió la condición que ignora las reglas inactivas:

```diff
-            if (regla == null || !regla.activa()) {
+            if (regla == null || regla.activa()) {
```

Resultado: 77 pruebas, 18 fallan y el build se detiene en 4,6 s. Extracto:

```
MotorMarcadoNegativosTest.ignoraReglasInactivas   La regla inactiva 'estafa' no debía marcar nada en: Esto es una estafa
MotorMarcadoPositivosTest.marcaElTermino          La regla 'estafa' debía marcar ESTAFA en: ESTAFA garantizada
MotorMarcadoPositivosTest.marcaElTermino          La regla 'dinero fácil' debía marcar DINERO FACIL en: Gana DINERO FACIL hoy
MotorMarcadoPositivosTest.marcaEnLaPosicionExacta La regla 'estafa' debía marcar [17, 23) en: Ojo: esto es una estafa
```

Otros dos defectos, también detectados:

| Defecto | Pruebas que fallan |
| ------- | ------------------ |
| Invertir el límite de palabra completa en `MotorMarcado.patronDe` (`(?!` por `(?=`) | 18 |
| Invertir `Restriccion.vigenteEn` | 5 |

Los tres se revirtieron después de medir.

## Pendiente: resolución de casos

La resolución (HU-17) todavía no existe en el código: un caso solo tiene los estados `PENDIENTE` y
`RESUELTO`, sin decisiones del moderador que probar. Lo que ya se prueba es que, de todos los
estados, solo el pendiente sigue en la cola. Quien implemente HU-17 agrega en `dominio/caso` una
prueba por cada decisión; entra sola a esta suite.

## Cómo repetirlo

En cada servicio:

```bash
./mvnw clean verify -Pdominio
```

En PowerShell: `.\mvnw.cmd clean verify "-Pdominio"`. Para el defecto, invertir la condición de
arriba en `MotorMarcado.java`, repetir el comando y deshacer con `git restore`.
