package com.main.tancol.producto.util.comercial;


import com.main.tancol.producto.dto.request.comercial.CategoriaProductoComercialRequestDTO;
import com.main.tancol.producto.dto.response.comercial.CategoriaProductoComercialResponseDTO;
import com.main.tancol.producto.dto.response.comercial.CategoriaProductoComercialSimpleResponseDTO;
import com.main.tancol.producto.entities.comerciales.CategoriaProductoComercialEntity;
import com.main.tancol.producto.entities.comerciales.ProductoComercialEntity;

import java.util.ArrayList;
import java.util.Collection;

public class CategoriaProductoComercialValueMapper {

    public static CategoriaProductoComercialEntity CategoriaProductoComercialRequestToEntity(CategoriaProductoComercialRequestDTO dto) {
        return CategoriaProductoComercialEntity.builder()
                .nombre(dto.getNombre())
                .productosComerciales(new ArrayList<>())
                .build();

    }

    public static CategoriaProductoComercialResponseDTO CategoriaProductoComercialEntityToResponse(CategoriaProductoComercialEntity dto) {
        return CategoriaProductoComercialEntityToResponse(dto, null);
    }

    /** Con {@code productos} llena {@code productoList} (sin los borrados); con {@code null} queda en null como antes. */
    public static CategoriaProductoComercialResponseDTO CategoriaProductoComercialEntityToResponse(
            CategoriaProductoComercialEntity dto, Collection<ProductoComercialEntity> productos) {
        return CategoriaProductoComercialResponseDTO.builder()
                .idCategoriaComercial(dto.getId())
                .nombre(dto.getNombre())
                .productoList(productos == null ? null : productos.stream()
                        .filter(p -> p != null && !p.isDeleted())
                        .map(ProductoComercialValueMapper::ProductoComercialEntityToResponse)
                        .toList())
                .createdAt(dto.getCreatedAt())
                .updatedAt(dto.getUpdatedAt())
                .enabled(dto.isEnabled())
                .build();
    }

    public static CategoriaProductoComercialSimpleResponseDTO CategoriaProductoComercialEntityToSimpleResponse(CategoriaProductoComercialEntity dto) {
        return CategoriaProductoComercialSimpleResponseDTO.builder()
                .idCategoriaComercial(dto.getId())
                .nombre(dto.getNombre())
                .createdAt(dto.getCreatedAt())
                .updatedAt(dto.getUpdatedAt())
                .enabled(dto.isEnabled())
                .build();
    }
}



