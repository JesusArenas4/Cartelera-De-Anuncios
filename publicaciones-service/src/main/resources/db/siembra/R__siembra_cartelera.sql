-- CACM-22: 5.000 publicaciones y 20.000 comentarios ficticios pero coherentes, para medir el
-- desempeño real de la cartelera (RQ-03, CACM-57) desde el entorno local.
--
-- Solo se carga con el perfil "siembra" (application-siembra.properties), que activa el compose.
-- Las pruebas (H2) y "mvnw spring-boot:run" no la ven.
--
-- Es una migración repetible (R__) y no versionada: así no ocupa un número de versión que
-- choque con las migraciones de db/migration que se agreguen después. Se protege sola: si ya
-- hay publicaciones de los autores de la siembra no hace nada, así que volver a ejecutarla
-- (por ejemplo al cambiar este archivo) no duplica datos.
--
-- Determinista: no usa random(), así que dos máquinas tienen los mismos datos y las mediciones
-- se pueden comparar.
DO $$
DECLARE
    -- autor1 del realm (keycloak/import/cartelera-realm.json): así ve publicaciones propias.
    autor1 CONSTANT uuid := '1bc6c513-a64f-473d-9fda-30c1dcb6953b';
    autores uuid[];
    categorias text[] := ARRAY['ACADEMICO', 'EVENTOS', 'SERVICIOS', 'COMPRA_VENTA', 'GENERAL'];
    titulos text[][] := ARRAY[
        ARRAY['Busco grupo de estudio para Cálculo I', 'Vendo apuntes de Física mecánica',
              'Monitorías de Programación orientada a objetos', 'Intercambio libros de Química general',
              'Tutorías de inglés para el examen de suficiencia'],
        ARRAY['Concierto de la orquesta en el auditorio', 'Torneo relámpago de ajedrez',
              'Feria de emprendimiento estudiantil', 'Charla sobre inteligencia artificial',
              'Jornada de donación de sangre'],
        ARRAY['Clases de guitarra para principiantes', 'Reparación y mantenimiento de computadores',
              'Diseño de presentaciones para sustentaciones', 'Corrección de estilo de trabajos de grado',
              'Fotografía para eventos y grados'],
        ARRAY['Vendo bicicleta de montaña rin 26', 'Vendo calculadora científica Casio fx-991',
              'Compro libro de Álgebra lineal de Grossman', 'Vendo monitor de 24 pulgadas',
              'Vendo bata de laboratorio talla M'],
        ARRAY['Se perdió una chaqueta azul en la biblioteca', 'Busco compañero de apartamento cerca al campus',
              'Encontré unas llaves en la cafetería central', 'Recomendaciones de lugares para almorzar barato',
              'Grupo de caminata los sábados en la mañana']
    ];
    detalles text[] := ARRAY[
        'Nos reunimos en la biblioteca central, segundo piso.',
        'El lugar es el edificio de ingenierías, salón 204.',
        'Se puede coordinar la entrega en la entrada principal del campus.',
        'Respondo los mensajes en la tarde, después de clases.',
        'Cualquier duda, me escriben por aquí mismo.'
    ];
    textos_comentario text[] := ARRAY[
        '¿Sigue disponible?', 'Me interesa, te escribo por interno.', '¿Cuál sería el precio final?',
        '¿Dónde nos podemos encontrar?', 'Gracias por la información.', '¿Pueden ir estudiantes de primer semestre?',
        'Cuenten conmigo.', '¿Todavía hay cupos?', 'Excelente iniciativa.', '¿Se puede pagar por partes?',
        'Lo comparto con mi grupo.', '¿A qué hora empieza?'
    ];
    -- La publicación más reciente queda una hora antes de ahora y cada una 37 minutos antes que
    -- la siguiente: unos 128 días de cartelera, y los comentarios (hasta 4 × 7 min después de su
    -- publicación) nunca quedan en el futuro.
    inicio timestamp := date_trunc('second', localtimestamp) - interval '1 hour';
BEGIN
    SELECT array_agg(('00000000-0000-4000-8000-' || lpad(n::text, 12, '0'))::uuid ORDER BY n)
      INTO autores
      FROM generate_series(1, 20) AS n;

    IF EXISTS (SELECT 1 FROM publicaciones WHERE autor_id = ANY (autores) OR autor_id = autor1) THEN
        RAISE NOTICE 'Siembra omitida: ya hay publicaciones de los autores de la siembra.';
        RETURN;
    END IF;

    INSERT INTO publicaciones (titulo, cuerpo, categoria, autor_id, estado, fecha_creacion)
    SELECT titulos[(i % 5) + 1][((i / 5) % 5) + 1] || ' · ' || i,
           titulos[(i % 5) + 1][((i / 5) % 5) + 1] || '. ' || detalles[(i % 5) + 1]
               || ' Anuncio de prueba número ' || i || ' de la siembra de datos.',
           categorias[(i % 5) + 1],
           -- Uno de cada diez es de autor1; el resto se reparte entre los 20 autores ficticios.
           CASE WHEN i % 10 = 0 THEN autor1 ELSE autores[(i % 20) + 1] END,
           -- 1 de cada 50 está oculta por moderación: nunca debe aparecer en la cartelera.
           CASE WHEN i % 50 = 7 THEN 'OCULTA' ELSE 'VISIBLE' END,
           inicio - (i * interval '37 minutes')
      FROM generate_series(1, 5000) AS i;

    -- 4 comentarios por publicación sembrada: 20.000 en total.
    INSERT INTO comentarios (publicacion_id, autor_id, texto, fecha_creacion)
    SELECT p.id,
           autores[((p.id + k) % 20) + 1],
           textos_comentario[((p.id * 4 + k) % 12) + 1],
           p.fecha_creacion + (k * interval '7 minutes')
      FROM publicaciones p
     CROSS JOIN generate_series(1, 4) AS k
     WHERE p.autor_id = ANY (autores) OR p.autor_id = autor1;

    RAISE NOTICE 'Siembra cargada: 5000 publicaciones y 20000 comentarios.';
END
$$;
