package com.main.tancol.almacen.service;

import com.main.tancol.almacen.dto.response.WhitelistAccesoProductoResponseDTO;
import com.main.tancol.almacen.entities.AlmacenConfiguracionEntity;
import com.main.tancol.almacen.repositories.AlmacenConfiguracionRepository;
import com.main.tancol.almacen.repositories.WhitelistProductoEmpleadoRepository;
import com.main.tancol.common.exeptions.IDNotFound;
import com.main.tancol.empleados.repositories.DepartamentoRepository;
import com.main.tancol.empleados.repositories.EmpleadosRepository;
import com.main.tancol.producto.entities.insumos.ProductoBasicoEntity;
import com.main.tancol.producto.repositories.ProductoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WhitelistProductoServiceAccesoTest {

    private static final UUID ID_PRODUCTO = UUID.randomUUID();
    private static final UUID ID_PRODUCCION = UUID.randomUUID();
    private static final UUID ID_VENTAS = UUID.randomUUID();
    private static final UUID ID_EMP_1 = UUID.randomUUID();
    private static final UUID ID_EMP_2 = UUID.randomUUID();

    @Mock
    private WhitelistProductoEmpleadoRepository repository;
    @Mock
    private AlmacenConfiguracionRepository configuracionRepository;
    @Mock
    private EmpleadosRepository empleadosRepository;
    @Mock
    private DepartamentoRepository departamentoRepository;
    @Mock
    private ProductoRepository productoRepository;

    private WhitelistProductoService service;
    private ProductoBasicoEntity producto;

    @BeforeEach
    void preparar() {
        service = new WhitelistProductoService(repository, configuracionRepository, empleadosRepository,
                departamentoRepository, productoRepository);
        producto = new ProductoBasicoEntity();
        producto.setId(ID_PRODUCTO);
    }

    private void whitelist(boolean activa) {
        AlmacenConfiguracionEntity configuracion = AlmacenConfiguracionEntity.builder()
                .id(AlmacenConfiguracionEntity.ID_GLOBAL)
                .usarWhitelist(activa)
                .build();
        when(configuracionRepository.findById(AlmacenConfiguracionEntity.ID_GLOBAL)).thenReturn(Optional.of(configuracion));
    }

    @Test
    void agregaDepartamentosConConteosYEmpleados() {
        when(productoRepository.findById(ID_PRODUCTO)).thenReturn(Optional.of(producto));
        whitelist(true);
        when(repository.departamentosConAcceso(ID_PRODUCTO)).thenReturn(List.of(
                new Object[]{ID_PRODUCCION, "Producción ", 8L},
                new Object[]{ID_VENTAS, "Ventas", 1L}));
        when(repository.empleadosActivosPorDepartamento(List.of(ID_PRODUCCION, ID_VENTAS))).thenReturn(List.<Object[]>of(
                new Object[]{ID_PRODUCCION, 10L},
                new Object[]{ID_VENTAS, 3L}));
        when(repository.empleadosConAcceso(ID_PRODUCTO)).thenReturn(List.of(
                new Object[]{ID_EMP_1, "Juan ", "Pérez", "López", "Producción"},
                new Object[]{ID_EMP_2, "Ana", "Ruiz", null, null}));

        WhitelistAccesoProductoResponseDTO r = service.accesoPorProducto(ID_PRODUCTO);

        assertEquals(ID_PRODUCTO, r.idProducto());
        assertEquals(2, r.departamentos().size());
        WhitelistAccesoProductoResponseDTO.DepartamentoAcceso produccion = r.departamentos().get(0);
        assertEquals(ID_PRODUCCION, produccion.idDepartamento());
        assertEquals("Producción", produccion.nombre());
        assertEquals(8L, produccion.empleadosConAcceso());
        assertEquals(10L, produccion.empleadosTotales());
        assertEquals(3L, r.departamentos().get(1).empleadosTotales());

        assertEquals(2, r.empleados().size());
        assertEquals("Juan Pérez López", r.empleados().get(0).nombreCompleto());
        assertEquals("Producción", r.empleados().get(0).departamento());
        assertEquals("Ana Ruiz", r.empleados().get(1).nombreCompleto());
        assertNull(r.empleados().get(1).departamento());
    }

    @Test
    void sinDepartamentosNoConsultaTotales() {
        when(productoRepository.findById(ID_PRODUCTO)).thenReturn(Optional.of(producto));
        whitelist(true);
        when(repository.departamentosConAcceso(ID_PRODUCTO)).thenReturn(List.of());
        when(repository.empleadosConAcceso(ID_PRODUCTO)).thenReturn(List.of());

        WhitelistAccesoProductoResponseDTO r = service.accesoPorProducto(ID_PRODUCTO);

        assertTrue(r.departamentos().isEmpty());
        assertTrue(r.empleados().isEmpty());
        verify(repository, never()).empleadosActivosPorDepartamento(any());
    }

    @Test
    void whitelistApagadaRegresaListasVacias() {
        when(productoRepository.findById(ID_PRODUCTO)).thenReturn(Optional.of(producto));
        whitelist(false);

        WhitelistAccesoProductoResponseDTO r = service.accesoPorProducto(ID_PRODUCTO);

        assertEquals(ID_PRODUCTO, r.idProducto());
        assertTrue(r.departamentos().isEmpty());
        assertTrue(r.empleados().isEmpty());
        verify(repository, never()).departamentosConAcceso(any());
        verify(repository, never()).empleadosConAcceso(any());
    }

    @Test
    void sinConfiguracionSeTomaComoApagadaSinCrearla() {
        when(productoRepository.findById(ID_PRODUCTO)).thenReturn(Optional.of(producto));
        when(configuracionRepository.findById(AlmacenConfiguracionEntity.ID_GLOBAL)).thenReturn(Optional.empty());

        WhitelistAccesoProductoResponseDTO r = service.accesoPorProducto(ID_PRODUCTO);

        assertTrue(r.departamentos().isEmpty());
        verify(configuracionRepository, never()).save(any());
    }

    @Test
    void productoInexistenteOBorradoEs404() {
        when(productoRepository.findById(ID_PRODUCTO)).thenReturn(Optional.empty());
        assertThrows(IDNotFound.class, () -> service.accesoPorProducto(ID_PRODUCTO));

        producto.setDeleted(true);
        when(productoRepository.findById(ID_PRODUCTO)).thenReturn(Optional.of(producto));
        assertThrows(IDNotFound.class, () -> service.accesoPorProducto(ID_PRODUCTO));
    }
}
