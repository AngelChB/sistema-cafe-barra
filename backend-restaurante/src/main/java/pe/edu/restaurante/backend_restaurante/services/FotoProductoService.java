package pe.edu.restaurante.backend_restaurante.services;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import javax.imageio.ImageIO;

import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

@Service
public class FotoProductoService {
    private static final String PREFIJO = "/productos/fotos/";
    private static final String ARCHIVO = "[0-9a-f-]{36}\\.(jpg|png)";
    private static final long MAX_BYTES = 5L * 1024 * 1024;
    private final Path carpeta;

    public FotoProductoService(@Value("${RESTAURANTE_FOTOS_PRODUCTOS:uploads/productos}") String carpeta) {
        this.carpeta = Path.of(carpeta).toAbsolutePath().normalize();
    }

    public String guardar(MultipartFile foto, String anterior) {
        if (foto.isEmpty() || foto.getSize() > MAX_BYTES) {
            throw new IllegalArgumentException("La foto debe pesar entre 1 byte y 5 MB.");
        }

        Path destino = null;
        try (var archivo = foto.getInputStream(); var entrada = ImageIO.createImageInputStream(archivo)) {
            var lectores = ImageIO.getImageReaders(entrada);
            if (!lectores.hasNext()) {
                throw new IllegalArgumentException("Selecciona una imagen JPG o PNG válida.");
            }
            var lector = lectores.next();
            try {
                lector.setInput(entrada);
                String formato = lector.getFormatName().toLowerCase(java.util.Locale.ROOT);
                if ((!formato.equals("jpeg") && !formato.equals("png"))
                        || lector.getWidth(0) > 5000 || lector.getHeight(0) > 5000) {
                    throw new IllegalArgumentException("Usa una imagen JPG o PNG de hasta 5000 × 5000 px.");
                }
                Files.createDirectories(carpeta);
                destino = carpeta.resolve(UUID.randomUUID() + (formato.equals("jpeg") ? ".jpg" : ".png"));
                if (!ImageIO.write(lector.read(0), formato, destino.toFile())) {
                    throw new IOException("No se pudo escribir la imagen.");
                }
            } finally {
                lector.dispose();
            }
        } catch (IOException e) {
            borrar(destino);
            throw new IllegalArgumentException("No se pudo procesar la imagen. Revisa el archivo e inténtalo de nuevo.", e);
        } catch (RuntimeException e) {
            borrar(destino);
            throw e;
        }

        Path archivoNuevo = destino;
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int estado) {
                if (estado == STATUS_ROLLED_BACK) {
                    borrar(archivoNuevo);
                } else if (estado == STATUS_COMMITTED && anterior != null && anterior.startsWith(PREFIJO)) {
                    String nombre = anterior.substring(PREFIJO.length());
                    if (nombre.matches(ARCHIVO)) {
                        borrar(carpeta.resolve(nombre));
                    }
                }
            }
        });
        return PREFIJO + destino.getFileName();
    }

    public ResponseEntity<FileSystemResource> consultar(String nombre) {
        if (!nombre.matches(ARCHIVO)) {
            return ResponseEntity.notFound().build();
        }
        Path ruta = carpeta.resolve(nombre);
        if (!Files.isRegularFile(ruta)) {
            return ResponseEntity.notFound().build();
        }
        var tipo = nombre.endsWith(".png") ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG;
        return ResponseEntity.ok().contentType(tipo).body(new FileSystemResource(ruta));
    }

    private void borrar(Path ruta) {
        if (ruta != null) {
            try {
                Files.deleteIfExists(ruta);
            } catch (IOException e) {
                LoggerFactory.getLogger(FotoProductoService.class).warn("No se pudo limpiar una foto de producto.", e);
            }
        }
    }
}
