package com.main.tancol.almacen.service;

import com.main.tancol.almacen.dto.request.AlmacenRequestDTO;
import com.main.tancol.almacen.entities.AlmacenEntity;
import com.main.tancol.almacen.repositories.AlmacenRepository;
import com.main.tancol.common.exceptions.exeption.GenericExeption;
import com.main.tancol.common.importacion.EstadoImportacion;
import com.main.tancol.common.importacion.ImportacionFilaDTO;
import com.main.tancol.common.importacion.ImportacionLoteDTO;
import com.main.tancol.common.importacion.ImportacionResultadoDTO;
import com.main.tancol.empleados.entities.EmpleadosEntity;
import com.main.tancol.empleados.repositories.EmpleadosRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AlmacenImportacionServiceTest {

    private static final UUID ID_EMPLEADO = UUID.randomUUID();

    @Mock
    private AlmacenRepository repository;
    @Mock
    private EmpleadosRepository empleadosRepository;

    private AlmacenImportacionService service;
    private EmpleadosEntity empleado;

    @BeforeEach
    void preparar() {
        service = new AlmacenImportacionService(repository, empleadosRepository);
        empleado = new EmpleadosEntity();
        empleado.setId(ID_EMPLEADO);
    }

    @Test
    void creaNuevos() {
        when(empleadosRepository.findAllById(any())).thenReturn(List.of(empleado));
        when(repository.findActivosPorNombres(anyCollection())).thenReturn(List.of());
        simularSaveAll();

        List<ImportacionResultadoDTO> r = service.importar(lote(false,
                fila(2, new AlmacenRequestDTO(" Almacén Central ", null, ID_EMPLEADO)),
                fila(3, new AlmacenRequestDTO("Bodega Norte", true, null))));

        assertEquals(2, r.size());
        assertEquals(EstadoImportacion.CREADO, r.get(0).estado());
        assertNotNull(r.get(0).id());
        assertEquals(EstadoImportacion.CREADO, r.get(1).estado());
        verify(repository).saveAll(ArgumentMatchers.<Iterable<AlmacenEntity>>argThat(lista -> {
            List<AlmacenEntity> almacenes = new ArrayList<>();
            lista.forEach(almacenes::add);
            return almacenes.size() == 2
                    && almacenes.get(0).getNombre().equals("Almacén Central")
                    && almacenes.get(0).getResponsable() == empleado
                    && almacenes.get(1).getResponsable() == null;
        }));
    }

    @Test
    void existenteSeOmitePorDefecto() {
        AlmacenEntity existente = existente("Almacén Central");
        when(repository.findActivosPorNombres(anyCollection())).thenReturn(List.of(existente));

        List<ImportacionResultadoDTO> r = service.importar(lote(false,
                fila(2, new AlmacenRequestDTO("  almacén CENTRAL ", null, null))));

        assertEquals(EstadoImportacion.OMITIDO, r.get(0).estado());
        assertEquals(AlmacenImportacionService.MSG_YA_EXISTE, r.get(0).motivo());
        assertEquals(existente.getId(), r.get(0).id());
        verify(repository, never()).saveAll(any());
    }

    @Test
    void existenteSeActualizaSinBorrarCamposVacios() {
        EmpleadosEntity anterior = new EmpleadosEntity();
        anterior.setId(UUID.randomUUID());
        AlmacenEntity central = existente("Almacén Central");
        central.setResponsable(anterior);
        central.setEnabled(true);
        AlmacenEntity norte = existente("Bodega Norte");
        norte.setResponsable(anterior);
        norte.setEnabled(true);
        when(empleadosRepository.findAllById(any())).thenReturn(List.of(empleado));
        when(repository.findActivosPorNombres(anyCollection())).thenReturn(List.of(central, norte));
        simularSaveAll();

        List<ImportacionResultadoDTO> r = service.importar(lote(true,
                fila(2, new AlmacenRequestDTO("ALMACÉN CENTRAL", null, ID_EMPLEADO)),
                fila(3, new AlmacenRequestDTO("bodega norte", false, null))));

        assertEquals(EstadoImportacion.ACTUALIZADO, r.get(0).estado());
        assertEquals(central.getId(), r.get(0).id());
        assertEquals("Almacén Central", central.getNombre());
        assertSame(empleado, central.getResponsable());
        assertTrue(central.isEnabled());
        assertEquals(EstadoImportacion.ACTUALIZADO, r.get(1).estado());
        assertSame(anterior, norte.getResponsable());
        assertFalse(norte.isEnabled());
    }

    @Test
    void repetidoEnElLote() {
        when(repository.findActivosPorNombres(anyCollection())).thenReturn(List.of());
        simularSaveAll();

        List<ImportacionResultadoDTO> r = service.importar(lote(false,
                fila(2, new AlmacenRequestDTO("Bodega Norte", null, null)),
                fila(6, new AlmacenRequestDTO("BODEGA NORTE ", null, null))));

        assertEquals(EstadoImportacion.CREADO, r.get(0).estado());
        assertEquals(EstadoImportacion.ERROR, r.get(1).estado());
        assertEquals("Repetido en el archivo: mismo nombre que la fila 2.", r.get(1).motivo());
        assertNull(r.get(1).id());
    }

    @Test
    void responsableInexistenteOBorrado() {
        EmpleadosEntity borrado = new EmpleadosEntity();
        borrado.setId(UUID.randomUUID());
        borrado.setDeleted(true);
        UUID inexistente = UUID.randomUUID();
        when(empleadosRepository.findAllById(any())).thenReturn(List.of(borrado));
        when(repository.findActivosPorNombres(anyCollection())).thenReturn(List.of());

        List<ImportacionResultadoDTO> r = service.importar(lote(false,
                fila(2, new AlmacenRequestDTO("Bodega Norte", null, inexistente)),
                fila(3, new AlmacenRequestDTO("Bodega Sur", null, borrado.getId()))));

        assertEquals(EstadoImportacion.ERROR, r.get(0).estado());
        assertEquals("No existe el empleado responsable indicado.", r.get(0).motivo());
        assertEquals(EstadoImportacion.ERROR, r.get(1).estado());
        verify(repository, never()).saveAll(any());
    }

    @Test
    void masDeMilFilasLanzaError() {
        List<ImportacionFilaDTO<AlmacenRequestDTO>> filas = new ArrayList<>();
        for (int i = 0; i < 1001; i++) {
            filas.add(new ImportacionFilaDTO<>(i + 2, new AlmacenRequestDTO("Almacén " + i, null, null)));
        }

        GenericExeption ex = assertThrows(GenericExeption.class,
                () -> service.importar(new ImportacionLoteDTO<>(false, filas)));
        assertEquals("Máximo 1000 filas por lote.", ex.getMessage());
    }

    // --- utilidades ---

    private void simularSaveAll() {
        when(repository.saveAll(ArgumentMatchers.<AlmacenEntity>anyIterable())).thenAnswer(inv -> {
            Iterable<AlmacenEntity> lista = inv.getArgument(0);
            lista.forEach(a -> {
                if (a.getId() == null) {
                    a.setId(UUID.randomUUID());
                }
            });
            return lista;
        });
    }

    private static AlmacenEntity existente(String nombre) {
        AlmacenEntity a = new AlmacenEntity();
        a.setId(UUID.randomUUID());
        a.setNombre(nombre);
        return a;
    }

    private static ImportacionFilaDTO<AlmacenRequestDTO> fila(int numero, AlmacenRequestDTO dto) {
        return new ImportacionFilaDTO<>(numero, dto);
    }

    @SafeVarargs
    private static ImportacionLoteDTO<AlmacenRequestDTO> lote(
            boolean actualizar, ImportacionFilaDTO<AlmacenRequestDTO>... filas) {
        return new ImportacionLoteDTO<>(actualizar, List.of(filas));
    }
}
