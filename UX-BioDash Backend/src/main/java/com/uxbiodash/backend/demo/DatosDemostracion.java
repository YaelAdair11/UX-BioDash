package com.uxbiodash.backend.demo;

import com.uxbiodash.backend.domain.FormaGeometrica;
import com.uxbiodash.backend.metricas.CoordenadasAoi;
import com.uxbiodash.backend.repository.ProyectoRepository;
import com.uxbiodash.backend.service.AoiService;
import com.uxbiodash.backend.service.DatasetService;
import com.uxbiodash.backend.service.ProyectoService;
import com.uxbiodash.backend.web.dto.ApiDtos.AoiRequest;
import com.uxbiodash.backend.web.dto.ApiDtos.ProyectoRequest;
import com.uxbiodash.backend.web.dto.ApiDtos.ResumenIngesta;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

/**
 * Proyectos de demostracion con datos reales de UEyes (Jiang et al., CHI 2023, CC BY 4.0).
 *
 * <p>Se crean una sola vez, al arrancar con la base de datos vacia, para que quien instala UX-BioDash pueda
 * explorar el dashboard sin tener datos propios. Son proyectos normales: se pueden editar o eliminar, y la
 * marca {@code demo_sembrada} en {@code ajuste_sistema} evita que vuelvan a crearse. Si la base ya tenia
 * proyectos (una instalacion en uso) no se agrega nada. Se desactiva con {@code DEMO_DATA=false}.
 */
@Component
@ConditionalOnProperty(name = "uxbiodash.demo.habilitada", havingValue = "true", matchIfMissing = true)
public class DatosDemostracion implements ApplicationRunner {

    static final String MARCA = "demo_sembrada";
    public static final String PREFIJO = "Demo UEyes · ";
    private static final String DISPOSITIVO = "Gazepoint GP3";
    private static final String CITA = " Datos reales de UEyes: 22 participantes, vista libre de 7 s, Gazepoint GP3 a 60 Hz "
            + "(Jiang et al., CHI 2023, CC BY 4.0). Proyecto de demostración: puede eliminarlo cuando quiera.";

    private static final Logger LOG = LoggerFactory.getLogger(DatosDemostracion.class);

    record Area(String etiqueta, double x, double y, double ancho, double alto, String color) {
    }

    record Estudio(String nombre, String pregunta, String imagen, String csv, List<Area> areas) {
    }

    /** En orden de aparicion en la lista de proyectos (la lista se ordena del mas reciente al mas antiguo). */
    static final List<Estudio> ESTUDIOS = List.of(
            new Estudio("Sitio web de una universidad",
                    "¿Encuentran los visitantes el botón de inscripción «Apply now» de la página de inicio?",
                    "web_de022a.png", "web_de022a_fijaciones.csv", List.of(
                            new Area("Logotipo", 0.10, 0.01, 0.20, 0.08, "#EF4444"),
                            new Area("Banner Apply now", 0.10, 0.345, 0.80, 0.155, "#10B981"),
                            new Area("Menú de accesos", 0.00, 0.505, 1.00, 0.07, "#0284C7"),
                            new Area("Texto Higher Education", 0.11, 0.63, 0.39, 0.19, "#EAB308"))),
            new Estudio("Póster publicitario Keurig",
                    "¿Qué atrae primero la mirada: el título, la cafetera o la lista de características?",
                    "poster_4d0fc2.jpg", "poster_4d0fc2_fijaciones.csv", List.of(
                            new Area("Título Keurig 2.0", 0.02, 0.10, 0.44, 0.26, "#EF4444"),
                            new Area("Cafetera", 0.48, 0.15, 0.39, 0.78, "#10B981"),
                            new Area("Lista de características", 0.02, 0.66, 0.38, 0.29, "#0284C7"))),
            new Estudio("App móvil de lectura de cómics",
                    "¿Se fijan los usuarios en las miniaturas o en los títulos de los capítulos? ¿Distrae el anuncio inferior?",
                    "mobile_3d29ac.jpg", "mobile_3d29ac_fijaciones.csv", List.of(
                            new Area("Barra de título", 0.00, 0.033, 1.00, 0.077, "#EF4444"),
                            new Area("Miniaturas de capítulos", 0.065, 0.205, 0.20, 0.662, "#10B981"),
                            new Area("Títulos de capítulos", 0.31, 0.22, 0.523, 0.64, "#0284C7"),
                            new Area("Anuncio", 0.11, 0.867, 0.78, 0.068, "#EAB308"))),
            new Estudio("Aplicación de escritorio OneQuick",
                    "¿Cómo se reparte la atención entre la tabla de atajos y el menú desplegable abierto?",
                    "desktop_8ed8ac.png", "desktop_8ed8ac_fijaciones.csv", List.of(
                            new Area("Barra de herramientas y pestañas", 0.00, 0.09, 0.69, 0.098, "#EF4444"),
                            new Area("Tabla de atajos", 0.005, 0.19, 0.66, 0.185, "#10B981"),
                            new Area("Atajo seleccionado", 0.675, 0.225, 0.31, 0.09, "#0284C7"),
                            new Area("Menú de operaciones", 0.675, 0.315, 0.31, 0.678, "#EAB308"))));

    private final JdbcTemplate jdbc;
    private final TransactionTemplate transaccion;
    private final ProyectoRepository repositorio;
    private final ProyectoService proyectos;
    private final DatasetService datasets;
    private final AoiService aois;

    public DatosDemostracion(JdbcTemplate jdbc, TransactionTemplate transaccion, ProyectoRepository repositorio,
                             ProyectoService proyectos, DatasetService datasets, AoiService aois) {
        this.jdbc = jdbc;
        this.transaccion = transaccion;
        this.repositorio = repositorio;
        this.proyectos = proyectos;
        this.datasets = datasets;
        this.aois = aois;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            int creados = sembrarSiCorresponde();
            if (creados > 0) {
                LOG.info("Se crearon {} proyectos de demostración con datos de UEyes.", creados);
            }
        } catch (RuntimeException e) {
            // La aplicacion debe arrancar aunque falle la demo; se reintentara en el siguiente arranque.
            LOG.warn("No se pudieron crear los proyectos de demostración: {}", e.getMessage());
        }
    }

    /** Devuelve cuantos proyectos creo (0 si ya se habia sembrado o si la base tenia proyectos). */
    public int sembrarSiCorresponde() {
        Integer creados = transaccion.execute(estado -> {
            Integer marcas = jdbc.queryForObject("SELECT COUNT(*) FROM ajuste_sistema WHERE clave = ?",
                    Integer.class, MARCA);
            if (marcas != null && marcas > 0) {
                return 0;
            }
            int n = 0;
            if (repositorio.count() == 0) {
                // Al reves, para que el primero de la lista sea el mas reciente
                for (int i = ESTUDIOS.size() - 1; i >= 0; i--) {
                    crear(ESTUDIOS.get(i));
                    n++;
                }
            }
            jdbc.update("INSERT INTO ajuste_sistema (clave, valor) VALUES (?, ?)", MARCA, n > 0 ? "si" : "omitida");
            return n;
        });
        return creados == null ? 0 : creados;
    }

    private void crear(Estudio e) {
        Long id = proyectos.crear(new ProyectoRequest(PREFIJO + e.nombre(), e.pregunta() + CITA, DISPOSITIVO)).id();
        ResumenIngesta r = datasets.ingestar(id, recurso(e.csv(), "text/csv"),
                recurso(e.imagen(), e.imagen().endsWith(".png") ? "image/png" : "image/jpeg"));
        for (Area a : e.areas()) {
            aois.crear(r.estimuloId(), new AoiRequest(a.etiqueta(), FormaGeometrica.RECTANGULO,
                    CoordenadasAoi.rectangulo(a.x(), a.y(), a.ancho(), a.alto()), a.color()));
        }
    }

    private static MultipartFile recurso(String nombre, String tipo) {
        try (InputStream in = new ClassPathResource("demo/" + nombre).getInputStream()) {
            return new ArchivoEnMemoria(nombre, tipo, in.readAllBytes());
        } catch (IOException ex) {
            throw new UncheckedIOException("Falta el recurso de demostración " + nombre, ex);
        }
    }

    /** Archivo del classpath presentado a los servicios igual que una carga desde el frontend. */
    private record ArchivoEnMemoria(String nombre, String tipo, byte[] contenido) implements MultipartFile {
        @Override public String getName() { return "archivo"; }
        @Override public String getOriginalFilename() { return nombre; }
        @Override public String getContentType() { return tipo; }
        @Override public boolean isEmpty() { return contenido.length == 0; }
        @Override public long getSize() { return contenido.length; }
        @Override public byte[] getBytes() { return contenido; }
        @Override public InputStream getInputStream() { return new ByteArrayInputStream(contenido); }
        @Override public void transferTo(File destino) throws IOException { Files.write(destino.toPath(), contenido); }
    }
}
