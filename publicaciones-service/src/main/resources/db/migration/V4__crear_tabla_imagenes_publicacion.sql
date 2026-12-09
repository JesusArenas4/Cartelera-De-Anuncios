-- HU-09 (RF-01): la base de datos guarda únicamente las claves de los objetos en S3/MinIO,
-- nunca el contenido binario. Si se elimina la publicación, sus claves se borran en cascada.
CREATE TABLE publicacion_imagenes (
    publicacion_id BIGINT NOT NULL REFERENCES publicaciones (id) ON DELETE CASCADE,
    orden INT NOT NULL,
    clave_objeto VARCHAR(255) NOT NULL UNIQUE,
    PRIMARY KEY (publicacion_id, orden)
);