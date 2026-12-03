package com.main.tancol.liquidacion.dto.cuadre;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Cuadre en vivo de la ruta (Buzón 22.2): {@code {"productos": [{"idProducto", "nombre", "salida", "regreso", "mermas"}]}}.
 */
public record CuadreRutaResponseDTO(List<Producto> productos) {

    public record Producto(UUID idProducto, String nombre, BigDecimal salida, BigDecimal regreso, BigDecimal mermas) {
    }
}
