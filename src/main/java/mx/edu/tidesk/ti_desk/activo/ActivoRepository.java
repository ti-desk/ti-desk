package mx.edu.tidesk.ti_desk.activo;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ActivoRepository extends JpaRepository<Activo, Long>, JpaSpecificationExecutor<Activo> {

    boolean existsByEtiquetaInventario(String etiquetaInventario);

    boolean existsByEtiquetaInventarioAndIdNot(String etiquetaInventario, Long id);

<<<<<<< HEAD
=======
    boolean existsByEtiquetaInventarioIgnoreCase(String etiquetaInventario);
>>>>>>> origin/main

    Optional<Activo> findByEtiquetaInventario(String etiquetaInventario);

    // Búsqueda por etiqueta o número de serie (RF-13, TID-119)
     @Query("""
           SELECT a FROM Activo a
           WHERE (CAST(:etiqueta AS string) IS NULL OR LOWER(a.etiquetaInventario) LIKE LOWER(CONCAT('%', CAST(:etiqueta AS string), '%')))
             AND (CAST(:serie AS string) IS NULL OR LOWER(a.numeroSerie) LIKE LOWER(CONCAT('%', CAST(:serie AS string), '%')))
           ORDER BY a.id ASC
           """)
    List<Activo> buscarPorFiltros(@Param("etiqueta") String etiqueta, @Param("serie") String serie);
}