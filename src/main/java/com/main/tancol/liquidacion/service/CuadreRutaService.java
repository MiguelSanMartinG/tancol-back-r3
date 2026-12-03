package com.main.tancol.liquidacion.service;

import com.main.tancol.common.exeptions.IDNotFound;
import com.main.tancol.liquidacion.dto.cuadre.CuadreRutaResponseDTO;
import com.main.tancol.liquidacion.repositories.CuadreRutaRepository;
import com.main.tancol.logistica.repositories.RutasRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Cuadre en vivo de la ruta para la caja (Buzón 22.2). Por producto, suma lo de todos los trayectos de la
 * bitácora de ventas de esa ruta en ese día: {@code salida} = cantidad_salida, {@code regreso} = cantidad_llegada,
 * {@code mermas} = mermas registradas en el trayecto. El front resta lo vendido en el carrito.
 */
@Service
@RequiredArgsConstructor
public class CuadreRutaService {

    private final CuadreRutaRepository repository;
    private final RutasRepository rutasRepository;

    @Transactional(readOnly = true)
    public CuadreRutaResponseDTO cuadre(UUID idRuta, LocalDate fecha) {
        if (idRuta == null || fecha == null) {
            throw new IDNotFound("Se necesitan idRuta y fecha para el cuadre");
        }
        if (!rutasRepository.existsById(idRuta)) {
            throw new IDNotFound("Ruta no encontrada");
        }
        return combinar(repository.salidasYRegresos(idRuta, fecha), repository.mermas(idRuta, fecha));
    }

    /**
     * Une las filas de {@link CuadreRutaRepository#salidasYRegresos} ([id, nombre, salida, regreso]) con las de
     * {@link CuadreRutaRepository#mermas} ([id, nombre, mermas]). Un producto con mermas pero sin fila de salida no
     * se pierde (sale con salida/regreso 0). Ordena por nombre.
     */
    static CuadreRutaResponseDTO combinar(List<Object[]> movimientos, List<Object[]> mermas) {
        Map<UUID, BigDecimal> mermasPorProducto = new LinkedHashMap<>();
        Map<UUID, String> nombresMermas = new HashMap<>();
        if (mermas != null) {
            for (Object[] fila : mermas) {
                if (fila == null || fila[0] == null) continue;
                mermasPorProducto.merge((UUID) fila[0], decimal(fila[2]), BigDecimal::add);
                nombresMermas.putIfAbsent((UUID) fila[0], (String) fila[1]);
            }
        }
        Map<UUID, CuadreRutaResponseDTO.Producto> productos = new LinkedHashMap<>();
        if (movimientos != null) {
            for (Object[] fila : movimientos) {
                if (fila == null || fila[0] == null) continue;
                UUID id = (UUID) fila[0];
                CuadreRutaResponseDTO.Producto previo = productos.get(id);
                BigDecimal salida = decimal(fila[2]).add(previo == null ? BigDecimal.ZERO : previo.salida());
                BigDecimal regreso = decimal(fila[3]).add(previo == null ? BigDecimal.ZERO : previo.regreso());
                productos.put(id, new CuadreRutaResponseDTO.Producto(id, (String) fila[1], salida, regreso,
                        mermasPorProducto.getOrDefault(id, BigDecimal.ZERO)));
            }
        }
        mermasPorProducto.forEach((id, cantidad) -> productos.putIfAbsent(id,
                new CuadreRutaResponseDTO.Producto(id, nombresMermas.get(id), BigDecimal.ZERO, BigDecimal.ZERO, cantidad)));

        List<CuadreRutaResponseDTO.Producto> lista = new ArrayList<>(productos.values());
        lista.sort(Comparator.comparing(CuadreRutaResponseDTO.Producto::nombre,
                Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)));
        return new CuadreRutaResponseDTO(lista);
    }

    private static BigDecimal decimal(Object valor) {
        if (valor == null) return BigDecimal.ZERO;
        if (valor instanceof BigDecimal decimal) return decimal;
        if (valor instanceof Number numero) return new BigDecimal(numero.toString());
        return new BigDecimal(valor.toString());
    }
}
