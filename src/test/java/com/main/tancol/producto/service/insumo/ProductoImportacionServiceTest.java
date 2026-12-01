package com.main.tancol.producto.service.insumo;

import com.main.tancol.almacen.repositories.UnidadesMedidaRepository;
import com.main.tancol.common.exceptions.exeption.GenericExeption;
import com.main.tancol.common.importacion.EstadoImportacion;
import com.main.tancol.common.importacion.ImportacionFilaDTO;
import com.main.tancol.common.importacion.ImportacionLoteDTO;
import com.main.tancol.common.importacion.ImportacionResultadoDTO;
import com.main.tancol.notificacion.service.NotificacionService;
import com.main.tancol.producto.dto.request.insumo.ProductoRequestDTO;
import com.main.tancol.producto.entities.insumos.CategoriaProductoEntity;
import com.main.tancol.producto.entities.insumos.ProductoBasicoEntity;
import com.main.tancol.producto.repositories.CategoriaProductoRepository;
import com.main.tancol.producto.repositories.ProductoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductoImportacionServiceTest {

    private static final UUID ID_CATEGORIA = UUID.randomUUID();

    @Mock
    private ProductoRepository repository;
    @Mock
    private CategoriaProductoRepository categoriaRepository;
    @Mock
    private UnidadesMedidaRepository unidadesMedidaRepository;
    @Mock
    private NotificacionService notificacionService;

    private ProductoImportacionService service;
    private CategoriaProductoEntity categoria;

    @BeforeEach
    void preparar() {
        categoria = new CategoriaProductoEntity();
        categoria.setId(ID_CATEGORIA);
        categoria.setNombre("Químicos");

        // Sin BD: flush sin efecto.
        service = new ProductoImportacionService(repository, categoriaRepository, unidadesMedidaRepository,
                notificacionService) {
            @Override
            protected void sincronizar() {
            }
        };
    }

    @Test
    void creaNuevos() {
        when(categoriaRepository.findAllById(any())).thenReturn(List.of(categoria));
        when(repository.findPorNombresNormalizados(anyCollection())).thenReturn(List.of());
        simularSaveAll();

        List<ImportacionResultadoDTO> r = service.importar(lote(false,
                fila(2, alta(" Cloro ")),
                fila(3, alta("Sosa"))));

        assertEquals(2, r.size());
        assertEquals(2, r.get(0).fila());
        assertEquals(EstadoImportacion.CREADO, r.get(0).estado());
        assertNotNull(r.get(0).id());
        assertEquals(EstadoImportacion.CREADO, r.get(1).estado());
        verify(repository).saveAll(ArgumentMatchers.<Iterable<ProductoBasicoEntity>>argThat(lista -> {
            List<ProductoBasicoEntity> productos = new ArrayList<>();
            lista.forEach(productos::add);
            return productos.size() == 2
                    && productos.get(0).getNombre().equals("Cloro")
                    && productos.get(0).getCategoriaProductoEntity() == categoria
                    && productos.get(0).isEnabled();
        }));
    }

    @Test
    void existenteSeOmitePorDefecto() {
        ProductoBasicoEntity existente = existente("Cloro");
        when(categoriaRepository.findAllById(any())).thenReturn(List.of(categoria));
        when(repository.findPorNombresNormalizados(anyCollection())).thenReturn(List.of(existente));

        List<ImportacionResultadoDTO> r = service.importar(lote(false, fila(2, alta("  CLORO "))));

        assertEquals(EstadoImportacion.OMITIDO, r.get(0).estado());
        assertEquals(ProductoImportacionService.MSG_YA_EXISTE, r.get(0).motivo());
        assertEquals(existente.getId(), r.get(0).id());
        verify(repository, never()).saveAll(any());
    }

    @Test
    void existenteBorradoEsError() {
        ProductoBasicoEntity borrado = existente("Cloro");
        borrado.setDeleted(true);
        when(categoriaRepository.findAllById(any())).thenReturn(List.of(categoria));
        when(repository.findPorNombresNormalizados(anyCollection())).thenReturn(List.of(borrado));

        List<ImportacionResultadoDTO> r = service.importar(lote(true, fila(2, alta("cloro"))));

        assertEquals(EstadoImportacion.ERROR, r.get(0).estado());
        assertEquals(ProductoImportacionService.MSG_ELIMINADO, r.get(0).motivo());
        verify(repository, never()).saveAll(any());
    }

    @Test
    void existenteSeActualizaSinBorrarCamposVacios() {
        ProductoBasicoEntity existente = existente("Cloro");
        existente.setSku("SKU-1");
        existente.setAlias("Hipoclorito");
        existente.setStockMinimo(new BigDecimal("5"));
        existente.setNotificarStockMinimo(true);
        when(repository.findPorNombresNormalizados(anyCollection())).thenReturn(List.of(existente));
        simularSaveAll();

        ProductoRequestDTO dto = ProductoRequestDTO.builder()
                .nombre("CLORO")
                .sku("")
                .descripcion("Galón")
                .stockMaximo(new BigDecimal("20"))
                .notificarStockMinimo(false)
                .build();

        List<ImportacionResultadoDTO> r = service.importar(lote(true, fila(7, dto)));

        assertEquals(EstadoImportacion.ACTUALIZADO, r.get(0).estado());
        assertEquals(existente.getId(), r.get(0).id());
        assertEquals("Cloro", existente.getNombre());
        assertEquals("SKU-1", existente.getSku());
        assertEquals("Hipoclorito", existente.getAlias());
        assertEquals("Galón", existente.getDescripcion());
        assertEquals(new BigDecimal("5"), existente.getStockMinimo());
        assertEquals(new BigDecimal("20"), existente.getStockMaximo());
        assertEquals(categoria.getId(), existente.getCategoriaProductoEntity().getId());
        verify(notificacionService).desactivarStockMinimo(existente.getId());
    }

    @Test
    void repetidoEnElLote() {
        when(categoriaRepository.findAllById(any())).thenReturn(List.of(categoria));
        when(repository.findPorNombresNormalizados(anyCollection())).thenReturn(List.of());
        simularSaveAll();

        List<ImportacionResultadoDTO> r = service.importar(lote(false,
                fila(2, alta("Cloro")),
                fila(5, alta(" cloro"))));

        assertEquals(EstadoImportacion.CREADO, r.get(0).estado());
        assertEquals(EstadoImportacion.ERROR, r.get(1).estado());
        assertEquals("Repetido en el archivo: mismo nombre que la fila 2.", r.get(1).motivo());
        assertNull(r.get(1).id());
    }

    @Test
    void stockMaximoMenorAlMinimo() {
        when(categoriaRepository.findAllById(any())).thenReturn(List.of(categoria));
        when(repository.findPorNombresNormalizados(anyCollection())).thenReturn(List.of());

        ProductoRequestDTO dto = alta("Cloro");
        dto.setStockMinimo(new BigDecimal("10"));
        dto.setStockMaximo(new BigDecimal("2"));

        List<ImportacionResultadoDTO> r = service.importar(lote(false, fila(2, dto)));

        assertEquals(EstadoImportacion.ERROR, r.get(0).estado());
        assertTrue(r.get(0).motivo().contains("stock máximo"));
        verify(repository, never()).saveAll(any());
    }

    @Test
    void categoriaInexistenteOFaltante() {
        when(categoriaRepository.findAllById(any())).thenReturn(List.of());
        when(repository.findPorNombresNormalizados(anyCollection())).thenReturn(List.of());

        ProductoRequestDTO sinCategoria = alta("Sosa");
        sinCategoria.setCategoriaProductoId(null);

        List<ImportacionResultadoDTO> r = service.importar(lote(false,
                fila(2, alta("Cloro")),
                fila(3, sinCategoria)));

        assertEquals("No existe la categoría indicada.", r.get(0).motivo());
        assertEquals("La categoría es obligatoria para dar de alta.", r.get(1).motivo());
        verify(repository, never()).saveAll(any());
    }

    @Test
    void masDeMilFilasLanzaError() {
        List<ImportacionFilaDTO<ProductoRequestDTO>> filas = new ArrayList<>();
        for (int i = 0; i < 1001; i++) {
            filas.add(new ImportacionFilaDTO<>(i + 2, alta("Insumo " + i)));
        }

        GenericExeption ex = assertThrows(GenericExeption.class,
                () -> service.importar(new ImportacionLoteDTO<>(false, filas)));
        assertEquals("Máximo 1000 filas por lote.", ex.getMessage());
    }

    // --- utilidades ---

    private void simularSaveAll() {
        when(repository.saveAll(ArgumentMatchers.<ProductoBasicoEntity>anyIterable())).thenAnswer(inv -> {
            Iterable<ProductoBasicoEntity> lista = inv.getArgument(0);
            lista.forEach(p -> {
                if (p.getId() == null) {
                    p.setId(UUID.randomUUID());
                }
            });
            return lista;
        });
    }

    private static ProductoRequestDTO alta(String nombre) {
        return ProductoRequestDTO.builder()
                .nombre(nombre)
                .categoriaProductoId(ID_CATEGORIA)
                .build();
    }

    private ProductoBasicoEntity existente(String nombre) {
        ProductoBasicoEntity p = new ProductoBasicoEntity();
        p.setId(UUID.randomUUID());
        p.setNombre(nombre);
        p.setCategoriaProductoEntity(categoria);
        return p;
    }

    private static ImportacionFilaDTO<ProductoRequestDTO> fila(int numero, ProductoRequestDTO dto) {
        return new ImportacionFilaDTO<>(numero, dto);
    }

    @SafeVarargs
    private static ImportacionLoteDTO<ProductoRequestDTO> lote(boolean actualizar,
                                                              ImportacionFilaDTO<ProductoRequestDTO>... filas) {
        return new ImportacionLoteDTO<>(actualizar, List.of(filas));
    }
}
