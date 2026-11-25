# Bitácora de decisiones

Formato del enunciado: cinco columnas. La quinta es la que se revisa primero: una decisión que no
se amarra a un requisito de calidad es una preferencia y no va aquí.

**Regla del equipo:** quien toma la decisión escribe su fila el mismo día, en el mismo PR que la implementa.

| Fecha | Decisión | Alternativas descartadas | Por qué se descartaron | Requisito |
| ----- | -------- | ------------------------ | ---------------------- | --------- |
| 2026-11-23 | El motor de marcado (`ReglaMarcado`, `Coincidencia`, `MotorMarcado`) vive en `dominio/marcado` como Java puro, sin anotaciones ni imports de Spring; la capa `aplicacion` lo instancia y lo envuelve. | Escribirlo como un `@Service` de Spring que lee las reglas del repositorio JPA y evalúa en el mismo método. | Un `@Service` acoplado a JPA solo se prueba levantando el contexto y una base de datos: pruebas lentas, que se corren menos, y una falla que se pierde entre la configuración. En Java puro cada regla se prueba con JUnit en milisegundos y la prueba que falla nombra la regla violada, que es lo que mide el escenario de mantenibilidad; además el umbral de JaCoCo se aplica justo sobre `dominio`. | RQ-02 Mantenibilidad |
| 2026-11-23 | El motor de marcado compara palabras completas, sin distinguir mayúsculas ni tildes, con una normalización carácter por carácter (1:1) que conserva las posiciones del texto original. | Buscar el término como subcadena simple (`texto.toLowerCase().contains(termino)`). | La subcadena produce falsos positivos sobre textos legítimos: la regla "puta" marcaría "computadora" y "disputa". Cada falso positivo expone a un autor ante un moderador como si hubiera escrito algo ofensivo y le carga revisiones inútiles al moderador. Con palabra completa la señal recae solo sobre lo que la persona escribió de verdad, y la posición exacta deja al moderador ver el fragmento antes de decidir. | RQ-01 Seguridad |
