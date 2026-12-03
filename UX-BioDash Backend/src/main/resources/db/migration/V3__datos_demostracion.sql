-- Ajustes internos del sistema (clave/valor).
-- 'demo_sembrada' marca que los proyectos de demostracion ya se crearon una vez, para que no vuelvan
-- a aparecer si el usuario los elimina.

CREATE TABLE ajuste_sistema (
    clave VARCHAR(50) PRIMARY KEY,
    valor VARCHAR(255) NOT NULL,
    actualizado_en TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
