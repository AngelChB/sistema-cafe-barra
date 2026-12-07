package pe.edu.restaurante.backend_restaurante.services;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import pe.edu.restaurante.backend_restaurante.repositories.IProductoImagenRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IProductoRepository;
import pe.edu.restaurante.backend_restaurante.models.ProductoModel;
import pe.edu.restaurante.backend_restaurante.models.ProductoImagenModel;

@Service
public class ProductoService {
    @Autowired
    private IProductoRepository productoRepository;

    @Autowired
    private IProductoImagenRepository productoImagenRepository;

    @Autowired
    private FotoProductoService fotos;

    public ArrayList<ProductoModel> listarProductos() {
        var productos = new ArrayList<>(productoRepository.findAll());
        cargarImagenes(productos);
        return productos;
    }

    public Optional<ProductoModel> listarProductoPorId(Integer idproducto) {
        var producto = productoRepository.findById(idproducto);
        producto.ifPresent(encontrado -> cargarImagenes(List.of(encontrado)));
        return producto;
    }

    @Transactional
    public ProductoModel nuevoProducto(ProductoModel producto) {
        return nuevoProducto(producto, null);
    }

    @Transactional
    public ProductoModel nuevoProducto(ProductoModel producto, MultipartFile foto) {
        producto.setIdproducto(null);
        ProductoModel guardado = productoRepository.save(producto);
        if (foto != null) {
            guardarFoto(guardado, foto);
        }
        return guardado;
    }

    @Transactional
    public ProductoModel actualizarProducto(Integer idproducto, ProductoModel datos) {
        return actualizarProducto(idproducto, datos, null);
    }

    @Transactional
    public ProductoModel actualizarProducto(Integer idproducto, ProductoModel datos, MultipartFile foto) {
        ProductoModel producto = productoRepository.bloquearPorId(idproducto).orElse(null);

        if (producto != null) {
            producto.setNombre(datos.getNombre());
            producto.setDescripcion(datos.getDescripcion());
            producto.setPrecio(datos.getPrecio());
            producto.setDisponible(datos.getDisponible());
            producto.setCategoria(datos.getCategoria());

            ProductoModel guardado = productoRepository.save(producto);
            if (foto == null) {
                cargarImagenes(List.of(guardado));
            } else {
                guardarFoto(guardado, foto);
            }
            return guardado;
        }

        return null;
    }

    @Transactional
    public void eliminarProducto(Integer idproducto) {
        productoRepository.bloquearPorId(idproducto)
                .orElseThrow(() -> new java.util.NoSuchElementException("Producto no encontrado."));
        productoImagenRepository.deleteByProducto_Idproducto(idproducto);
        productoRepository.deleteById(idproducto);
    }

    private void guardarFoto(ProductoModel producto, MultipartFile foto) {
        var imagen = productoImagenRepository.findFirstByProducto_IdproductoOrderByIdAsc(producto.getIdproducto())
                .orElseGet(ProductoImagenModel::new);
        String ruta = fotos.guardar(foto, imagen.getUrlimg());
        imagen.setProducto(producto);
        imagen.setUrlimg(ruta);
        productoImagenRepository.save(imagen);
        producto.setUrlimg(ruta);
    }

    void cargarImagenes(List<ProductoModel> productos) {
        if (productos.isEmpty()) {
            return;
        }
        var ids = productos.stream().map(ProductoModel::getIdproducto).toList();
        var rutas = new HashMap<Integer, String>();
        for (var imagen : productoImagenRepository.buscarImagenesPrincipales(ids)) {
            rutas.put(imagen.getIdproducto(), imagen.getUrlimg());
        }
        for (var producto : productos) {
            producto.setUrlimg(rutas.get(producto.getIdproducto()));
        }
    }
}

