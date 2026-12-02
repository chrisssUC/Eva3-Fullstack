package com.saborcasero.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record ReporteVentasResponse(

        LocalDate desde,
        LocalDate hasta,
        long cantidadVentas,
        BigDecimal totalVentas,
        BigDecimal totalDevoluciones,
        BigDecimal totalNeto,
        List<VentaReporteResponse> ventas,
        List<DevolucionResponse> devoluciones

) {}
