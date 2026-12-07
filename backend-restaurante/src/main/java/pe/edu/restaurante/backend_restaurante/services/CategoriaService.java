package pe.edu.restaurante.backend_restaurante.services;

import java.util.ArrayList;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import pe.edu.restaurante.backend_restaurante.repositories.ICategoriaRepository;
import pe.edu.restaurante.backend_restaurante.models.CategoriaModel;

@Service
public class CategoriaService {
    @Autowired
    ICategoriaRepository categoriaRepository;

    public ArrayList<CategoriaModel> listarCategorias() {
        return (ArrayList<CategoriaModel>) categoriaRepository.findAll();
    }

    public Optional<CategoriaModel> listarCategoriaPorId(Integer idcategoria) {
        return categoriaRepository.findById(idcategoria);
    }

    public CategoriaModel nuevaCategoria(CategoriaModel categoria) {
        return categoriaRepository.save(categoria);
    }

    public CategoriaModel actualizarCategoria(Integer idcategoria, CategoriaModel datos) {
        CategoriaModel categoria = categoriaRepository.findById(idcategoria).orElse(null);

        if (categoria != null) {
            categoria.setNombre(datos.getNombre());
            return categoriaRepository.save(categoria);
        }

        return null;
    }

    public void eliminarCategoria(Integer idcategoria) {
        categoriaRepository.deleteById(idcategoria);
    }

}
