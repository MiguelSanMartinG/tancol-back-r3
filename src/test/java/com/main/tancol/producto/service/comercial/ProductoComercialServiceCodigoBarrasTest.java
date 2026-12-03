package com.main.tancol.producto.service.comercial;

import com.main.tancol.almacen.repositories.UnidadesMedidaRepository;
import com.main.tancol.common.exceptions.exeption.GenericExeption;
import com.main.tancol.producto.dto.request.comercial.ProductoComercialRequestDTO;
import com.main.tancol.producto.entities.comerciales.CategoriaProductoComercialEntity;
import com.main.tancol.producto.entities.comerciales.ProductoComercialEntity;
import com.main.tancol.producto.repositories.CategoriaProductoComercialRepository;
import com.main.tancol.producto.repositories.ProductoComercialRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ProductoComercialServiceCodigoBarrasTest {

    private final ProductoComercialRepository repository = mock(ProductoComercialRepository.class);
    private final CategoriaProductoComercialRepository categorias = mock(CategoriaProductoComercialRepository.class);
    private final ProductoComercialService service =
            new ProductoComercialService(repository, categorias, mock(UnidadesMedidaRepository.class));
    private final UUID idCategoria = UUID.randomUUID();

    @Test
    void altaConCodigoRepetidoResponde409() {
        when(categorias.findById(idCategoria)).thenReturn(Optional.of(new CategoriaProductoComercialEntity()));
        when(repository.existsByCodigoBarrasAndDeletedFalse("7501")).thenReturn(true);

        GenericExeption error = assertThrows(GenericExeption.class, () -> service.create(dto(" 7501 ")));
        assertEquals("El código de barras 7501 ya está asignado a otro producto", error.getMessage());
        verify(repository, never()).save(any());
    }

    @Test
    void edicionGuardaElCodigoRecortadoYBlancoEsSinCodigo() {
        UUID id = UUID.randomUUID();
        ProductoComercialEntity producto = new ProductoComercialEntity();
        producto.setId(id);
        when(categorias.findById(idCategoria)).thenReturn(Optional.of(new CategoriaProductoComercialEntity()));
        when(repository.findById(id)).thenReturn(Optional.of(producto));
        when(repository.save(producto)).thenReturn(producto);

        assertEquals("7501", service.update(id, dto(" 7501 ")).getCodigoBarras());
        verify(repository).existsByCodigoBarrasAndDeletedFalseAndIdNot("7501", id);

        assertNull(service.update(id, dto("   ")).getCodigoBarras());
    }

    @Test
    void edicionConCodigoDeOtroProductoResponde409() {
        UUID id = UUID.randomUUID();
        ProductoComercialEntity producto = new ProductoComercialEntity();
        when(categorias.findById(idCategoria)).thenReturn(Optional.of(new CategoriaProductoComercialEntity()));
        when(repository.findById(id)).thenReturn(Optional.of(producto));
        when(repository.existsByCodigoBarrasAndDeletedFalseAndIdNot("7501", id)).thenReturn(true);

        assertThrows(GenericExeption.class, () -> service.update(id, dto("7501")));
        verify(repository, never()).save(any());
    }

    private ProductoComercialRequestDTO dto(String codigoBarras) {
        return new ProductoComercialRequestDTO("Liquido 20L", null, null, null, codigoBarras, idCategoria,
                null, new BigDecimal("30"), null, null, true);
    }
}
