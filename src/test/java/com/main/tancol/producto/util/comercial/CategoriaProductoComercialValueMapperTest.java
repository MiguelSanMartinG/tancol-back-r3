package com.main.tancol.producto.util.comercial;

import com.main.tancol.producto.dto.response.comercial.CategoriaProductoComercialResponseDTO;
import com.main.tancol.producto.dto.response.comercial.ProductoComercialResponseDTO;
import com.main.tancol.producto.entities.comerciales.CategoriaProductoComercialEntity;
import com.main.tancol.producto.entities.comerciales.ProductoComercialEntity;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CategoriaProductoComercialValueMapperTest {

    private static ProductoComercialEntity producto(CategoriaProductoComercialEntity cat, String nombre, String alias, boolean enabled, boolean deleted) {
        ProductoComercialEntity p = new ProductoComercialEntity();
        p.setId(UUID.randomUUID());
        p.setNombre(nombre);
        p.setAlias(alias);
        p.setEnabled(enabled);
        p.setDeleted(deleted);
        p.setCategoriaProductoComercialEntity(cat);
        return p;
    }

    @Test
    void sinProductos_productoListQuedaNull() {
        CategoriaProductoComercialEntity cat = new CategoriaProductoComercialEntity();
        cat.setId(UUID.randomUUID());
        assertNull(CategoriaProductoComercialValueMapper.CategoriaProductoComercialEntityToResponse(cat).getProductoList());
    }

    @Test
    void conProductos_traeFormaMinima_yOmiteBorrados() {
        CategoriaProductoComercialEntity cat = new CategoriaProductoComercialEntity();
        cat.setId(UUID.randomUUID());
        cat.setNombre("Líquidos");
        ProductoComercialEntity l20 = producto(cat, "Líquido 20L", "L20", true, false);
        ProductoComercialEntity borrado = producto(cat, "Viejo", "V", false, true);

        CategoriaProductoComercialResponseDTO dto = CategoriaProductoComercialValueMapper
                .CategoriaProductoComercialEntityToResponse(cat, List.of(l20, borrado));

        assertEquals(1, dto.getProductoList().size());
        ProductoComercialResponseDTO p = dto.getProductoList().get(0);
        assertEquals(l20.getId(), p.getIdProductoComercial());
        assertEquals("Líquido 20L", p.getNombre());
        assertEquals("L20", p.getAlias());
        assertTrue(p.isEnabled());
    }
}
