package com.saborcasero.backend.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.saborcasero.backend.model.Devolucion;

@Repository
public interface DevolucionRepository extends JpaRepository<Devolucion, Long> {

    @Query("SELECT COALESCE(SUM(d.cantidad), 0) FROM Devolucion d WHERE d.detallePedido.id = :detalleId")
    long sumarCantidadDevuelta(@Param("detalleId") Long detalleId);

    List<Devolucion> findByPedidoIdOrderByFechaDesc(Long pedidoId);

    List<Devolucion> findByFechaGreaterThanEqualAndFechaLessThanOrderByFechaDesc(
            LocalDateTime desde,
            LocalDateTime hasta);
}
