package com.main.tancol.almacen.service;

import com.main.tancol.almacen.dto.request.InventarioRequestDTO;
import com.main.tancol.almacen.entities.AlmacenEntity;
import com.main.tancol.almacen.entities.InventarioEntity;
import com.main.tancol.almacen.repositories.AlmacenRepository;
import com.main.tancol.almacen.repositories.InventarioRepository;
import com.main.tancol.almacen.repositories.UnidadesMedidaRepository;
import com.main.tancol.common.exceptions.exeption.GenericExeption;
import com.main.tancol.common.importacion.EstadoImportacion;
import com.main.tancol.common.importacion.ImportacionFilaDTO;
import com.main.tancol.common.importacion.ImportacionLoteDTO;
import com.main.tancol.common.importacion.ImportacionResultadoDTO;
import com.main.tancol.producto.entities.PresentacionProductoBasico;
import com.main.tancol.producto.entities.insumos.ProductoBasicoEntity;
import com.main.tancol.producto.repositories.PrecioRepository;
import com.main.tancol.producto.repositories.ProductoRepository;
import com.main.tancol.proveedor.entity.ProveedorEntity;
import com.main.tancol.proveedor.repositories.ProveedorRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InventarioImportacionServiceTest {

    @Mock
    private InventarioRepository inventarioRepository;
    @Mock
    private AlmacenRepository almacenRepository;
    @Mock
    private ProductoRepository productoRepository;
    @Mock
    private UnidadesMedidaRepository unidadesMedidaRepository;
    @Mock
    private ProveedorRepository proveedorRepository;
    @Mock
    private PrecioRepository precioRepository;

    private InventarioImportacionService service;
    private AlmacenEntity almacen;
    private ProductoBasicoEntity producto;
    private ProductoBasicoEntity producto2;
    private ProveedorEntity proveedor;
    /** Precios que «ya hay» en BD (sustituye la consulta JPQL). */
    private final Map<String, PresentacionProductoBasico> preciosEnBd = new HashMap<>();

    @BeforeEach
    void preparar() {
        almacen = new AlmacenEntity();
        almacen.setId(UUID.randomUUID());
        producto = new ProductoBasicoEntity();
        producto.setId(UUID.randomUUID());
        producto2 = new ProductoBasicoEntity();
        producto2.setId(UUID.randomUUID());
        proveedor = new ProveedorEntity();
        proveedor.setId(UUID.randomUUID());

        service = new InventarioImportacionService(inventarioRepository, almacenRepository, productoRepository,
                unidadesMedidaRepository, proveedorRepository, precioRepository) {
            @Override
            protected Map<String, PresentacionProductoBasico> cargarPrecios(Set<UUID> idsProducto, Set<UUID> idsProveedor) {
                return preciosEnBd;
            }

            @Override
            protected void sincronizar() {
            }
        };
    }

    @Test
    void creaInventarioYRegistraPrecio() {
        when(almacenRepository.findAllById(any())).thenReturn(List.of(almacen));
        when(productoRepository.findAllById(any())).thenReturn(List.of(producto, producto2));
        when(proveedorRepository.findAllById(any())).thenReturn(List.of(proveedor));
        when(inventarioRepository.findByAlmacen_IdInAndProductoBasicoEntity_IdIn(anyCollection(), anyCollection()))
                .thenReturn(List.of());
        simularSaveAll();

        List<ImportacionResultadoDTO> r = service.importar(lote(false,
                fila(2, alta(almacen.getId(), producto.getId(), "10", proveedor.getId(), "25.5")),
                fila(3, alta(almacen.getId(), producto2.getId(), "0", null, null))));

        assertEquals(2, r.size());
        assertEquals(EstadoImportacion.CREADO, r.get(0).estado());
        assertEquals(2, r.get(0).fila());
        assertNotNull(r.get(0).id());
        assertEquals(EstadoImportacion.CREADO, r.get(1).estado());
        verify(inventarioRepository).saveAll(ArgumentMatchers.<Iterable<InventarioEntity>>argThat(lista -> {
            List<InventarioEntity> inv = new ArrayList<>();
            lista.forEach(inv::add);
            return inv.size() == 2
                    && inv.get(0).getCantidad().compareTo(new BigDecimal("10")) == 0
                    && inv.get(0).getAlmacen() == almacen
                    && inv.get(1).getProductoBasicoEntity() == producto2;
        }));
        verify(precioRepository).saveAll(ArgumentMatchers.<Iterable<PresentacionProductoBasico>>argThat(lista -> {
            List<PresentacionProductoBasico> precios = new ArrayList<>();
            lista.forEach(precios::add);
            return precios.size() == 1
                    && precios.get(0).getProveedorEntity() == proveedor
                    && precios.get(0).getPrecio().compareTo(new BigDecimal("25.5")) == 0;
        }));
    }

    @Test
    void precioExistenteSeActualizaSoloSiVieneConValor() {
        PresentacionProductoBasico actual = PresentacionProductoBasico.builder()
                .productoBasicoEntity(producto).proveedorEntity(proveedor).precio(new BigDecimal("5")).build();
        preciosEnBd.put(producto.getId() + "|" + proveedor.getId(), actual);
        when(almacenRepository.findAllById(any())).thenReturn(List.of(almacen));
        when(productoRepository.findAllById(any())).thenReturn(List.of(producto));
        when(proveedorRepository.findAllById(any())).thenReturn(List.of(proveedor));
        when(inventarioRepository.findByAlmacen_IdInAndProductoBasicoEntity_IdIn(anyCollection(), anyCollection()))
                .thenReturn(List.of());
        simularSaveAll();

        List<ImportacionResultadoDTO> r = service.importar(lote(false,
                fila(2, alta(almacen.getId(), producto.getId(), "3", proveedor.getId(), null))));

        assertEquals(EstadoImportacion.CREADO, r.get(0).estado());
        assertEquals(0, actual.getPrecio().compareTo(new BigDecimal("5")));
    }

    @Test
    void existenteSeOmiteSinTocarLaCantidad() {
        InventarioEntity existente = existente(new BigDecimal("7"));
        when(almacenRepository.findAllById(any())).thenReturn(List.of(almacen));
        when(productoRepository.findAllById(any())).thenReturn(List.of(producto));
        when(inventarioRepository.findByAlmacen_IdInAndProductoBasicoEntity_IdIn(anyCollection(), anyCollection()))
                .thenReturn(List.of(existente));

        List<ImportacionResultadoDTO> r = service.importar(lote(false,
                fila(4, alta(almacen.getId(), producto.getId(), "10", null, null))));

        assertEquals(EstadoImportacion.OMITIDO, r.get(0).estado());
        assertEquals(InventarioImportacionService.MSG_YA_EXISTE, r.get(0).motivo());
        assertEquals(existente.getId(), r.get(0).id());
        assertEquals(0, existente.getCantidad().compareTo(new BigDecimal("7")));
        verify(inventarioRepository, never()).saveAll(any());
    }

    /** «Actualizar existentes» no aplica al inventario inicial: el existente se sigue omitiendo. */
    @Test
    void conActualizarExistentesTambienSeOmite() {
        InventarioEntity existente = existente(new BigDecimal("7"));
        when(almacenRepository.findAllById(any())).thenReturn(List.of(almacen));
        when(productoRepository.findAllById(any())).thenReturn(List.of(producto));
        when(proveedorRepository.findAllById(any())).thenReturn(List.of(proveedor));
        when(inventarioRepository.findByAlmacen_IdInAndProductoBasicoEntity_IdIn(anyCollection(), anyCollection()))
                .thenReturn(List.of(existente));

        List<ImportacionResultadoDTO> r = service.importar(lote(true,
                fila(4, alta(almacen.getId(), producto.getId(), "10", proveedor.getId(), "99"))));

        assertEquals(EstadoImportacion.OMITIDO, r.get(0).estado());
        assertEquals(0, existente.getCantidad().compareTo(new BigDecimal("7")));
        verify(inventarioRepository, never()).saveAll(any());
        verify(precioRepository, never()).saveAll(any());
    }

    @Test
    void repetidoEnElLote() {
        when(almacenRepository.findAllById(any())).thenReturn(List.of(almacen));
        when(productoRepository.findAllById(any())).thenReturn(List.of(producto));
        when(inventarioRepository.findByAlmacen_IdInAndProductoBasicoEntity_IdIn(anyCollection(), anyCollection()))
                .thenReturn(List.of());
        simularSaveAll();

        List<ImportacionResultadoDTO> r = service.importar(lote(false,
                fila(2, alta(almacen.getId(), producto.getId(), "1", null, null)),
                fila(6, alta(almacen.getId(), producto.getId(), "2", null, null))));

        assertEquals(EstadoImportacion.CREADO, r.get(0).estado());
        assertEquals(EstadoImportacion.ERROR, r.get(1).estado());
        assertEquals("Repetido en el archivo: mismo almacén y producto que la fila 2.", r.get(1).motivo());
        assertNull(r.get(1).id());
    }

    @Test
    void almacenInexistenteYCantidadNegativa() {
        UUID otroAlmacen = UUID.randomUUID();
        when(almacenRepository.findAllById(any())).thenReturn(List.of(almacen));
        when(productoRepository.findAllById(any())).thenReturn(List.of(producto));
        when(inventarioRepository.findByAlmacen_IdInAndProductoBasicoEntity_IdIn(anyCollection(), anyCollection()))
                .thenReturn(List.of());

        List<ImportacionResultadoDTO> r = service.importar(lote(false,
                fila(2, alta(otroAlmacen, producto.getId(), "1", null, null)),
                fila(3, alta(almacen.getId(), producto.getId(), "-1", null, null)),
                fila(4, alta(almacen.getId(), null, "1", null, null))));

        assertEquals(EstadoImportacion.ERROR, r.get(0).estado());
        assertEquals("No existe el almacén indicado.", r.get(0).motivo());
        assertEquals(EstadoImportacion.ERROR, r.get(1).estado());
        assertEquals("La cantidad no puede ser negativa.", r.get(1).motivo());
        assertEquals("El producto es obligatorio.", r.get(2).motivo());
        verify(inventarioRepository, never()).saveAll(any());
    }

    @Test
    void masDeMilFilasLanzaError() {
        List<ImportacionFilaDTO<InventarioRequestDTO>> filas = new ArrayList<>();
        for (int i = 0; i < 1001; i++) {
            filas.add(new ImportacionFilaDTO<>(i + 2, alta(almacen.getId(), UUID.randomUUID(), "1", null, null)));
        }

        GenericExeption ex = assertThrows(GenericExeption.class,
                () -> service.importar(new ImportacionLoteDTO<>(false, filas)));
        assertEquals("Máximo 1000 filas por lote.", ex.getMessage());
    }

    // --- utilidades ---

    private void simularSaveAll() {
        when(inventarioRepository.saveAll(ArgumentMatchers.<InventarioEntity>anyIterable())).thenAnswer(inv -> {
            Iterable<InventarioEntity> lista = inv.getArgument(0);
            lista.forEach(e -> {
                if (e.getId() == null) {
                    e.setId(UUID.randomUUID());
                }
            });
            return lista;
        });
    }

    private InventarioEntity existente(BigDecimal cantidad) {
        return InventarioEntity.builder()
                .id(UUID.randomUUID())
                .almacen(almacen)
                .productoBasicoEntity(producto)
                .cantidad(cantidad)
                .build();
    }

    private static InventarioRequestDTO alta(UUID idAlmacen, UUID idProducto, String cantidad,
                                             UUID idProveedor, String precio) {
        return new InventarioRequestDTO(idAlmacen, idProducto, new BigDecimal(cantidad), null,
                precio == null ? null : new BigDecimal(precio), idProveedor);
    }

    private static ImportacionFilaDTO<InventarioRequestDTO> fila(int numero, InventarioRequestDTO dto) {
        return new ImportacionFilaDTO<>(numero, dto);
    }

    @SafeVarargs
    private static ImportacionLoteDTO<InventarioRequestDTO> lote(boolean actualizar,
                                                                ImportacionFilaDTO<InventarioRequestDTO>... filas) {
        return new ImportacionLoteDTO<>(actualizar, List.of(filas));
    }
}
